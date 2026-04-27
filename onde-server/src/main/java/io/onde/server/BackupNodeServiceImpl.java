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
import java.util.Objects;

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

    public BackupNodeServiceImpl(
            ProducerContext follower, HybridLogicalClock clock, String nodeId) {
        this.follower = Objects.requireNonNull(follower, "follower");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
    }

    @Override
    public void append(AppendRequest request, StreamObserver<AppendResponse> response) {
        response.onError(
                Status.UNAVAILABLE
                        .withDescription("this node is a backup — connect to the primary to write")
                        .asRuntimeException());
    }

    @Override
    public void pull(PullRequest request, StreamObserver<PullResponse> response) {
        response.onError(
                Status.UNAVAILABLE
                        .withDescription("this node is a backup — read from the primary (T6 §11.1)")
                        .asRuntimeException());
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
