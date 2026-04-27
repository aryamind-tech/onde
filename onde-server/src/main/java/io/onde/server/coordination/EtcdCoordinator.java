/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.kv.TxnResponse;
import io.etcd.jetcd.op.Cmp;
import io.etcd.jetcd.op.CmpTarget;
import io.etcd.jetcd.op.Op;
import io.onde.proto.coordination.PrimaryRecord;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * etcd-backed coordinator for primary/backup fencing — the mechanism behind invariant I4 ("no
 * double primary per shard"). See T6 §11.1 (Fenced Handover Protocol) and T29 (etcd —
 * Infrastructure Coordination Only).
 *
 * <h2>Key layout</h2>
 *
 * <pre>
 *   /onde/producers/{producerId}/primary  →  PrimaryRecord{nodeId, generation}
 * </pre>
 *
 * <h2>Operations</h2>
 *
 * <ul>
 *   <li>{@link #tryBecomePrimary} — atomic CAS via etcd Txn: succeeds only when the stored
 *       generation equals the caller's expected value. Used by the backup promoter.
 *   <li>{@link #getCurrentPrimary} — reads the current owner. Used by the primary's self-check and
 *       by clients that need to discover routing.
 * </ul>
 *
 * <h2>Failure model</h2>
 *
 * <p>Per T29: "If etcd is down, existing producers write and replicate normally. Only new joins and
 * ring changes are affected." Reads and writes here throw {@link EtcdUnavailableException} on
 * connection failure or RPC timeout. Callers that want to proceed despite an etcd outage (the
 * primary's self-check is the canonical example) must catch this and apply their own
 * "allow-on-unavailable" policy.
 */
public final class EtcdCoordinator implements CoordinationStore, AutoCloseable {

    /** Default per-RPC deadline. etcd is on the LAN; 2s is a generous failure budget. */
    public static final Duration DEFAULT_RPC_TIMEOUT = Duration.ofSeconds(2);

    private final Client client;
    private final boolean ownsClient;
    private final Duration rpcTimeout;

    private EtcdCoordinator(Client client, boolean ownsClient, Duration rpcTimeout) {
        this.client = client;
        this.ownsClient = ownsClient;
        this.rpcTimeout = rpcTimeout;
    }

    /** Connect to a single etcd endpoint, e.g. {@code "http://127.0.0.1:2379"}. */
    public static EtcdCoordinator connect(String endpoint) {
        return connect(endpoint, DEFAULT_RPC_TIMEOUT);
    }

    public static EtcdCoordinator connect(String endpoint, Duration rpcTimeout) {
        Objects.requireNonNull(endpoint, "endpoint");
        Client c = Client.builder().endpoints(endpoint).build();
        return new EtcdCoordinator(c, true, rpcTimeout);
    }

    /** Test seam — wrap an externally-managed jetcd client. */
    public static EtcdCoordinator wrap(Client client, Duration rpcTimeout) {
        return new EtcdCoordinator(Objects.requireNonNull(client, "client"), false, rpcTimeout);
    }

    /**
     * Atomically claim primary ownership. The CAS condition is {@code stored.generation ==
     * expectedGeneration}: succeeds (and writes the new {@code (thisNodeId, newGeneration)} pair)
     * only if no other promotion has raced ahead of us.
     *
     * <p>{@code expectedGeneration == 0} matches the absent-key case — the very first primary on a
     * fresh cluster.
     *
     * @return {@code true} on successful CAS; {@code false} if the stored generation differs
     * @throws EtcdUnavailableException if etcd is unreachable or the RPC times out
     */
    @Override
    public boolean tryBecomePrimary(
            String producerId, long expectedGeneration, long newGeneration, String thisNodeId) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(thisNodeId, "thisNodeId");
        if (expectedGeneration < 0 || newGeneration <= expectedGeneration) {
            throw new IllegalArgumentException(
                    "newGeneration must be > expectedGeneration ≥ 0; got expected="
                            + expectedGeneration
                            + ", new="
                            + newGeneration);
        }
        ByteSequence key = primaryKey(producerId);
        ByteSequence value = encode(thisNodeId, newGeneration);
        KV kv = client.getKVClient();
        try {
            // We can't compare PrimaryRecord.generation directly via etcd predicates — etcd's
            // Txn comparisons operate on bytes, not application semantics. Instead, encode the
            // expected value byte-for-byte and compare via Cmp.Op.EQUAL on the value.
            //
            // For the absent-key case (expectedGeneration == 0 with no prior owner), we use
            // the etcd modRevision == 0 condition — that is the documented way to check
            // "key does not exist" in a Txn.
            TxnResponse response;
            if (expectedGeneration == 0) {
                response =
                        kv.txn()
                                .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.modRevision(0)))
                                .Then(Op.put(key, value, io.etcd.jetcd.options.PutOption.DEFAULT))
                                .commit()
                                .get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
                return response.isSucceeded();
            }
            ByteSequence expectedValue = encodeAny(expectedGeneration);
            // Two-step approach: first read, validate generation, then CAS by exact value
            // match. We could also use modRevision-based optimistic concurrency, but the
            // value-compare path is robust to manual etcd edits and matches the prompt's
            // "atomic CAS via etcd txn" wording.
            Optional<PrimaryRecord> current = readCurrent(kv, key);
            if (current.isEmpty() || current.get().getGeneration() != expectedGeneration) {
                return false;
            }
            ByteSequence currentEncoded =
                    encode(current.get().getNodeId(), current.get().getGeneration());
            response =
                    kv.txn()
                            .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.value(currentEncoded)))
                            .Then(Op.put(key, value, io.etcd.jetcd.options.PutOption.DEFAULT))
                            .commit()
                            .get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
            return response.isSucceeded();
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "etcd CAS failed for " + producerId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during etcd CAS", e);
        }
    }

    /**
     * @return the current primary record, or {@link Optional#empty()} if none has been elected yet
     *     (fresh cluster)
     * @throws EtcdUnavailableException on etcd failure
     */
    @Override
    public Optional<PrimaryRecord> getCurrentPrimary(String producerId) {
        Objects.requireNonNull(producerId, "producerId");
        try {
            return readCurrent(client.getKVClient(), primaryKey(producerId));
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "etcd read failed for " + producerId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during etcd read", e);
        }
    }

    /**
     * @return the current generation, or {@code 0} if no primary has ever been elected.
     */
    @Override
    public long getCurrentGeneration(String producerId) {
        return CoordinationStore.super.getCurrentGeneration(producerId);
    }

    @Override
    public void close() {
        if (ownsClient) {
            client.close();
        }
    }

    private Optional<PrimaryRecord> readCurrent(KV kv, ByteSequence key)
            throws InterruptedException, ExecutionException, TimeoutException {
        GetResponse response = kv.get(key).get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
        if (response.getCount() == 0) {
            return Optional.empty();
        }
        byte[] valueBytes = response.getKvs().get(0).getValue().getBytes();
        try {
            return Optional.of(PrimaryRecord.parseFrom(valueBytes));
        } catch (InvalidProtocolBufferException e) {
            throw new EtcdUnavailableException(
                    "corrupt PrimaryRecord at " + key.toString(StandardCharsets.UTF_8), e);
        }
    }

    private static ByteSequence primaryKey(String producerId) {
        return ByteSequence.from(
                ("/onde/producers/" + producerId + "/primary").getBytes(StandardCharsets.UTF_8));
    }

    private static ByteSequence encode(String nodeId, long generation) {
        PrimaryRecord record =
                PrimaryRecord.newBuilder().setNodeId(nodeId).setGeneration(generation).build();
        return ByteSequence.from(record.toByteArray());
    }

    /** Used only for the absent-key CAS — the value is decorative since modRevision==0 wins. */
    private static ByteSequence encodeAny(long generation) {
        return ByteSequence.from(ByteString.copyFromUtf8(Long.toString(generation)));
    }
}
