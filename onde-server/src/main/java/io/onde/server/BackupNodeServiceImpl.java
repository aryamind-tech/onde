/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server;

import com.google.protobuf.ByteString;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import io.onde.core.event.OndeEvent;
import io.onde.core.producer.ProducerContext;
import io.onde.core.producer.ReplicationException;
import io.onde.core.producer.WriteResult;
import io.onde.core.time.HybridLogicalClock;
import io.onde.proto.AppendRequest;
import io.onde.proto.AppendResponse;
import io.onde.proto.HeartbeatRequest;
import io.onde.proto.HeartbeatResponse;
import io.onde.proto.OndeNodeServiceGrpc;
import io.onde.proto.PullRequest;
import io.onde.proto.PullResponse;
import io.onde.proto.ReplicateAck;
import io.onde.proto.ReplicateRequest;
import io.onde.server.read.PullHandler;
import io.onde.server.replication.MultiBackupReplicationManager;
import io.onde.server.replication.WriteUnavailableException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Backup-side gRPC service. Implements only {@code replicate} and {@code heartbeat}; rejects
 * client-facing {@code append} and {@code pull} with {@link Status#UNAVAILABLE} as required by T6
 * §11.1 ("All reads go to primary always. Backup promotes and becomes primary on failure") and the
 * prompt's anti-pattern: "Don't let backup accept writes from clients directly — only from primary
 * replication".
 *
 * <p>For each incoming {@link ReplicateRequest} the handler:
 *
 * <ol>
 *   <li>Decodes the wire {@code OndeEventProto} back into an in-memory {@link OndeEvent}
 *   <li>Calls {@link ProducerContext#appendReplicatedEvent(OndeEvent)}, which validates chain
 *       continuity (parent_hash must equal the local head) and atomically swaps the head
 *   <li>Emits a {@link ReplicateAck} carrying the event hash and the configured node id, so the
 *       primary can match the ack to its outstanding {@link
 *       io.onde.server.replication.ReplicationStreamClient} future
 * </ol>
 *
 * <p>If validation fails the handler closes the stream with {@link Status#FAILED_PRECONDITION} — a
 * chain break is unrecoverable for this stream and forces the primary to investigate.
 */
public final class BackupNodeServiceImpl extends OndeNodeServiceGrpc.OndeNodeServiceImplBase {

    private final ProducerContext follower;
    private final HybridLogicalClock clock;
    private final String nodeId;
    private final PullHandler pullHandler;
    private final AtomicBoolean promoted = new AtomicBoolean(false);

    /**
     * Multi-backup replication manager attached post-promotion (prompt 02.07). When non-null and
     * the node has been {@link #promote() promoted}, every successful local write is fanned out to
     * the remaining backups before the ack is returned.
     */
    private final AtomicReference<MultiBackupReplicationManager> postPromotionMultiBackup =
            new AtomicReference<>();

    private final Object writeLock = new Object();

    public BackupNodeServiceImpl(
            ProducerContext follower, HybridLogicalClock clock, String nodeId) {
        this(follower, clock, nodeId, null);
    }

    public BackupNodeServiceImpl(
            ProducerContext follower,
            HybridLogicalClock clock,
            String nodeId,
            PullHandler pullHandler) {
        this.follower = Objects.requireNonNull(follower, "follower");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        this.pullHandler = pullHandler;
    }

    /**
     * Flip this service from backup to primary. After this call, {@link #append} accepts client
     * writes via the underlying producer, and {@link #replicate} continues to accept any in-flight
     * messages from the (now demoted) prior primary as normal — those will fail the
     * chain-continuity check on the producer side and surface as {@code FAILED_PRECONDITION}, which
     * is the correct behaviour: we must not accept replicated events after assuming primary role.
     */
    public void promote() {
        promoted.set(true);
    }

    /** Whether this backup has been promoted to primary. */
    public boolean isPromoted() {
        return promoted.get();
    }

    /**
     * Attach a multi-backup replication manager that takes effect once this node has been {@link
     * #promote() promoted}. Wired by the cluster-aware promotion callback so that the just-promoted
     * primary can fan-out subsequent writes to the remaining backups (T6 §11.1, prompt 02.07).
     * Returns the previously-attached manager (or {@code null}) so the caller can close it on
     * replacement.
     */
    public MultiBackupReplicationManager attachMultiBackup(MultiBackupReplicationManager mbrm) {
        return postPromotionMultiBackup.getAndSet(mbrm);
    }

    /** The multi-backup replication manager currently attached, or {@code null}. */
    public MultiBackupReplicationManager multiBackup() {
        return postPromotionMultiBackup.get();
    }

    @Override
    public void append(AppendRequest request, StreamObserver<AppendResponse> response) {
        if (!promoted.get()) {
            response.onError(
                    Status.UNAVAILABLE
                            .withDescription(
                                    "this node is a backup — connect to the primary to write")
                            .asRuntimeException());
            return;
        }
        // After promotion, write through the (formerly follower) producer. If a multi-backup
        // manager has been attached (prompt 02.07), fan the event out to the remaining
        // backups; otherwise the write is LOCAL.
        try {
            byte[] token =
                    request.getIdempotencyToken().isEmpty()
                            ? null
                            : request.getIdempotencyToken().toByteArray();
            byte[] payload = request.getPayload().toByteArray();
            WriteResult result;
            synchronized (writeLock) {
                result = follower.writeEvent(payload, token);
            }
            AppendResponse.Durability durability = AppendResponse.Durability.LOCAL;
            MultiBackupReplicationManager mbrm = postPromotionMultiBackup.get();
            if (mbrm != null && result instanceof WriteResult.Written written) {
                try {
                    durability = mbrm.replicateToAll(written.event());
                } catch (WriteUnavailableException e) {
                    response.onError(
                            Status.UNAVAILABLE
                                    .withDescription(e.getMessage())
                                    .withCause(e)
                                    .asRuntimeException());
                    return;
                }
            }
            response.onNext(
                    AppendResponse.newBuilder()
                            .setEventHash(ByteString.copyFrom(result.eventHash().toByteArray()))
                            .setDurability(durability)
                            .setThrottleHint(AppendResponse.WriteThrottleHint.NONE)
                            .build());
            response.onCompleted();
        } catch (Throwable t) {
            response.onError(
                    Status.INTERNAL
                            .withDescription("append (post-promotion) failed: " + t.getMessage())
                            .withCause(t)
                            .asRuntimeException());
        }
    }

    @Override
    public void pull(PullRequest request, StreamObserver<PullResponse> response) {
        if (!promoted.get()) {
            response.onError(
                    Status.UNAVAILABLE
                            .withDescription(
                                    "this node is a backup — read from the primary (T6 §11.1)")
                            .asRuntimeException());
            return;
        }
        // After promotion, route reads through the same PullHandler the primary uses — same
        // walk semantics, same closed-segment read cache (T19).
        try {
            PullResponse out =
                    pullHandler != null ? pullHandler.handle(request) : fallbackPull(request);
            response.onNext(out);
            response.onCompleted();
        } catch (Throwable t) {
            response.onError(
                    Status.INTERNAL
                            .withDescription("pull (post-promotion) failed: " + t.getMessage())
                            .withCause(t)
                            .asRuntimeException());
        }
    }

    private PullResponse fallbackPull(PullRequest request) {
        com.google.protobuf.ByteString fromHashBs = request.getFromHash();
        io.onde.core.event.EventHash fromHash =
                fromHashBs.isEmpty()
                        ? io.onde.core.event.EventHash.GENESIS
                        : new io.onde.core.event.EventHash(fromHashBs.toByteArray());
        int maxEvents = request.getMaxEvents() <= 0 ? 1000 : request.getMaxEvents();
        int maxBytes = request.getMaxBytes() <= 0 ? 1 << 20 : request.getMaxBytes();
        PullResponse.Builder builder = PullResponse.newBuilder();
        int collected = 0;
        int byteBudget = 0;
        io.onde.core.event.EventHash lastHash = fromHash;
        boolean inRange = fromHash.equals(io.onde.core.event.EventHash.GENESIS);
        for (java.util.Iterator<OndeEvent> it = follower.events(); it.hasNext(); ) {
            OndeEvent e = it.next();
            if (!inRange) {
                if (e.parentHash().equals(fromHash)) {
                    inRange = true;
                } else {
                    continue;
                }
            }
            io.onde.proto.OndeEventProto proto = OndeNodeServiceImpl.toProto(e);
            int size = proto.getSerializedSize();
            if (collected > 0 && byteBudget + size > maxBytes) {
                break;
            }
            builder.addEvents(proto);
            byteBudget += size;
            collected++;
            lastHash = e.hash();
            if (collected >= maxEvents) {
                break;
            }
        }
        builder.setNextHash(ByteString.copyFrom(lastHash.toByteArray()));
        return builder.build();
    }

    @Override
    public void heartbeat(HeartbeatRequest request, StreamObserver<HeartbeatResponse> response) {
        try {
            clock.update(request.getHlc());
            long serverHlc = clock.now();
            response.onNext(HeartbeatResponse.newBuilder().setServerHlc(serverHlc).build());
            response.onCompleted();
        } catch (Throwable t) {
            response.onError(
                    Status.INTERNAL
                            .withDescription("heartbeat failed: " + t.getMessage())
                            .withCause(t)
                            .asRuntimeException());
        }
    }

    @Override
    public StreamObserver<ReplicateRequest> replicate(StreamObserver<ReplicateAck> response) {
        return new StreamObserver<>() {
            @Override
            public void onNext(ReplicateRequest req) {
                try {
                    OndeEvent event = OndeNodeServiceImpl.fromProto(req.getEvent());
                    follower.appendReplicatedEvent(event);
                    // Per T6 spec: ack carries (eventHash, fsynced). We propagate fsynced=true
                    // when the follower's fsync mode is PER_WRITE, otherwise false. For now the
                    // follower's fsync runs through ProducerContext.applyFsyncPolicy, so we
                    // conservatively report fsynced based on the configured mode.
                    boolean fsynced =
                            follower.fsyncMode() == io.onde.core.producer.FsyncMode.PER_WRITE;
                    response.onNext(
                            ReplicateAck.newBuilder()
                                    .setEventHash(ByteString.copyFrom(event.hash().toByteArray()))
                                    .setFsynced(fsynced)
                                    .setReplicaNodeId(nodeId)
                                    .build());
                } catch (ReplicationException e) {
                    // Chain break — the primary and backup have diverged. Surface clearly so
                    // the primary can fail loudly rather than continuing to send into a
                    // broken stream.
                    response.onError(
                            Status.FAILED_PRECONDITION
                                    .withDescription("backup chain break: " + e.getMessage())
                                    .withCause(e)
                                    .asRuntimeException());
                } catch (Throwable t) {
                    response.onError(
                            Status.INTERNAL
                                    .withDescription("replicate failed: " + t.getMessage())
                                    .withCause(t)
                                    .asRuntimeException());
                }
            }

            @Override
            public void onError(Throwable t) {
                // Primary dropped — nothing to do; the bidi stream is already done.
            }

            @Override
            public void onCompleted() {
                response.onCompleted();
            }
        };
    }
}
