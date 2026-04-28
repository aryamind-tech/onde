/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import com.google.protobuf.InvalidProtocolBufferException;
import io.etcd.jetcd.ByteSequence;
import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.KeyValue;
import io.etcd.jetcd.Watch;
import io.etcd.jetcd.kv.GetResponse;
import io.etcd.jetcd.kv.TxnResponse;
import io.etcd.jetcd.op.Cmp;
import io.etcd.jetcd.op.CmpTarget;
import io.etcd.jetcd.op.Op;
import io.etcd.jetcd.options.PutOption;
import io.etcd.jetcd.watch.WatchEvent;
import io.onde.proto.coordination.ActiveSetRecord;
import io.onde.proto.coordination.PrimaryRecord;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * etcd-backed coordinator for primary fencing AND multi-backup membership (T6 §11.1, T29, prompt
 * 02.07). See the {@link CoordinationStore} javadoc for the three address spaces.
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

    /**
     * Virtual-thread pool for watch callbacks. jetcd dispatches Watch.Listener.onNext on its own
     * executor; we hop to a virtual thread before invoking user code so a slow consumer doesn't
     * block the watch event loop.
     */
    private final ExecutorService watchDispatcher = Executors.newVirtualThreadPerTaskExecutor();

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

    // -------------------------------------------------------------------------
    // Primary election
    // -------------------------------------------------------------------------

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
            TxnResponse response;
            if (expectedGeneration == 0) {
                response =
                        kv.txn()
                                .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.modRevision(0)))
                                .Then(Op.put(key, value, PutOption.DEFAULT))
                                .commit()
                                .get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
                return response.isSucceeded();
            }
            Optional<PrimaryRecord> current = readCurrent(kv, key);
            if (current.isEmpty() || current.get().getGeneration() != expectedGeneration) {
                return false;
            }
            ByteSequence currentEncoded =
                    encode(current.get().getNodeId(), current.get().getGeneration());
            response =
                    kv.txn()
                            .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.value(currentEncoded)))
                            .Then(Op.put(key, value, PutOption.DEFAULT))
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

    @Override
    public long getCurrentGeneration(String producerId) {
        return CoordinationStore.super.getCurrentGeneration(producerId);
    }

    // -------------------------------------------------------------------------
    // Backup membership (prompt 02.07)
    // -------------------------------------------------------------------------

    /**
     * Atomically mutate the backup list under {@code /onde/cluster/backups/{producerId}} via an
     * etcd Txn keyed on {@code modRevision}. We retry the transaction on conflict — the list grows
     * and shrinks slowly, so unbounded retries are not a concern.
     */
    private void mutateBackupList(
            String producerId, java.util.function.UnaryOperator<List<String>> op) {
        ByteSequence key = backupKey(producerId);
        KV kv = client.getKVClient();
        try {
            for (int attempt = 0; attempt < 16; attempt++) {
                GetResponse get = kv.get(key).get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
                long modRev;
                List<String> current;
                if (get.getCount() == 0) {
                    modRev = 0L;
                    current = List.of();
                } else {
                    KeyValue kvEntry = get.getKvs().get(0);
                    modRev = kvEntry.getModRevision();
                    current =
                            JsonStrings.decodeArray(
                                    kvEntry.getValue().toString(StandardCharsets.UTF_8));
                }
                List<String> next = op.apply(current);
                if (next.equals(current)) {
                    return;
                }
                ByteSequence nextValue =
                        ByteSequence.from(
                                JsonStrings.encodeArray(next).getBytes(StandardCharsets.UTF_8));
                TxnResponse txn =
                        kv.txn()
                                .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.modRevision(modRev)))
                                .Then(Op.put(key, nextValue, PutOption.DEFAULT))
                                .commit()
                                .get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
                if (txn.isSucceeded()) {
                    return;
                }
                // Lost the race; re-read and try again.
            }
            throw new EtcdUnavailableException(
                    "exhausted CAS retries mutating backup list for " + producerId,
                    new IllegalStateException("16 attempts"));
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "backup-list mutation failed for " + producerId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during backup-list mutation", e);
        }
    }

    @Override
    public void registerBackup(String producerId, String nodeId) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(nodeId, "nodeId");
        mutateBackupList(
                producerId,
                current -> {
                    LinkedHashSet<String> set = new LinkedHashSet<>(current);
                    set.add(nodeId);
                    return new ArrayList<>(set);
                });
    }

    @Override
    public void deregisterBackup(String producerId, String nodeId) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(nodeId, "nodeId");
        mutateBackupList(
                producerId,
                current -> {
                    if (!current.contains(nodeId)) {
                        return current;
                    }
                    List<String> next = new ArrayList<>(current);
                    next.remove(nodeId);
                    return next;
                });
    }

    @Override
    public List<String> listBackups(String producerId) {
        Objects.requireNonNull(producerId, "producerId");
        ByteSequence key = backupKey(producerId);
        try {
            GetResponse response =
                    client.getKVClient().get(key).get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response.getCount() == 0) {
                return List.of();
            }
            String json = response.getKvs().get(0).getValue().toString(StandardCharsets.UTF_8);
            return JsonStrings.decodeArray(json);
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "backup list read failed for " + producerId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during backup list read", e);
        }
    }

    @Override
    public AutoCloseable watchBackups(String producerId, Consumer<List<String>> onChange) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(onChange, "onChange");
        ByteSequence key = backupKey(producerId);
        Watch.Watcher watcher =
                client.getWatchClient()
                        .watch(
                                key,
                                response ->
                                        watchDispatcher.execute(
                                                () ->
                                                        dispatchBackupEvents(
                                                                response.getEvents(), onChange)));
        return watcher::close;
    }

    private void dispatchBackupEvents(List<WatchEvent> events, Consumer<List<String>> onChange) {
        for (WatchEvent event : events) {
            try {
                List<String> next;
                if (event.getEventType() == WatchEvent.EventType.DELETE) {
                    next = List.of();
                } else {
                    String json = event.getKeyValue().getValue().toString(StandardCharsets.UTF_8);
                    next = JsonStrings.decodeArray(json);
                }
                onChange.accept(next);
            } catch (RuntimeException ignored) {
                // The user's callback is responsible for its own exceptions; never crash the
                // watch dispatcher on a single bad payload.
            }
        }
    }

    @Override
    public AutoCloseable watchPrimary(String producerId, Consumer<PrimaryRecord> onChange) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(onChange, "onChange");
        ByteSequence key = primaryKey(producerId);
        Watch.Watcher watcher =
                client.getWatchClient()
                        .watch(
                                key,
                                response ->
                                        watchDispatcher.execute(
                                                () ->
                                                        dispatchPrimaryEvents(
                                                                response.getEvents(), onChange)));
        return watcher::close;
    }

    private void dispatchPrimaryEvents(List<WatchEvent> events, Consumer<PrimaryRecord> onChange) {
        for (WatchEvent event : events) {
            if (event.getEventType() == WatchEvent.EventType.DELETE) {
                continue;
            }
            try {
                byte[] bytes = event.getKeyValue().getValue().getBytes();
                PrimaryRecord record = PrimaryRecord.parseFrom(bytes);
                onChange.accept(record);
            } catch (InvalidProtocolBufferException | RuntimeException ignored) {
                // ignore corrupt payloads — same rationale as dispatchBackupEvents
            }
        }
    }

    // -------------------------------------------------------------------------
    // Node endpoints (prompt 02.07)
    // -------------------------------------------------------------------------

    @Override
    public void registerNodeEndpoint(String nodeId, String endpoint) {
        Objects.requireNonNull(nodeId, "nodeId");
        Objects.requireNonNull(endpoint, "endpoint");
        ByteSequence key = nodeKey(nodeId);
        ByteSequence value = ByteSequence.from(endpoint.getBytes(StandardCharsets.UTF_8));
        try {
            client.getKVClient().put(key, value).get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "registerNodeEndpoint failed for " + nodeId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during registerNodeEndpoint", e);
        }
    }

    @Override
    public Optional<String> getNodeEndpoint(String nodeId) {
        Objects.requireNonNull(nodeId, "nodeId");
        ByteSequence key = nodeKey(nodeId);
        try {
            GetResponse response =
                    client.getKVClient().get(key).get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response.getCount() == 0) {
                return Optional.empty();
            }
            return Optional.of(
                    response.getKvs().get(0).getValue().toString(StandardCharsets.UTF_8));
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "getNodeEndpoint failed for " + nodeId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during getNodeEndpoint", e);
        }
    }

    // -------------------------------------------------------------------------
    // Active set (prompt 02.07b)
    // -------------------------------------------------------------------------

    @Override
    public Optional<ActiveSet> getActiveSet(String producerId) {
        Objects.requireNonNull(producerId, "producerId");
        ByteSequence key = activeSetKey(producerId);
        try {
            GetResponse response =
                    client.getKVClient().get(key).get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response.getCount() == 0) {
                return Optional.empty();
            }
            byte[] valueBytes = response.getKvs().get(0).getValue().getBytes();
            try {
                return Optional.of(ActiveSet.fromProto(ActiveSetRecord.parseFrom(valueBytes)));
            } catch (InvalidProtocolBufferException e) {
                throw new EtcdUnavailableException(
                        "corrupt ActiveSetRecord at " + key.toString(StandardCharsets.UTF_8), e);
            }
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "active-set read failed for " + producerId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during active-set read", e);
        }
    }

    @Override
    public boolean compareAndSwapActiveSet(
            String producerId, long expectedGeneration, ActiveSet next) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(next, "next");
        if (expectedGeneration < 0) {
            throw new IllegalArgumentException(
                    "expectedGeneration must be non-negative: " + expectedGeneration);
        }
        if (next.generation() <= expectedGeneration) {
            throw new IllegalArgumentException(
                    "next generation "
                            + next.generation()
                            + " must be > expected "
                            + expectedGeneration);
        }
        ByteSequence key = activeSetKey(producerId);
        ByteSequence value = ByteSequence.from(next.toProto().toByteArray());
        KV kv = client.getKVClient();
        try {
            TxnResponse response;
            if (expectedGeneration == 0) {
                // Initial write — succeed only if the key is currently absent.
                response =
                        kv.txn()
                                .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.modRevision(0)))
                                .Then(Op.put(key, value, PutOption.DEFAULT))
                                .commit()
                                .get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
                return response.isSucceeded();
            }
            // CAS path — read the current value, verify generation matches what we expect, then
            // commit the new value comparing against the exact bytes we just read. Same pattern
            // as tryBecomePrimary so behaviour is uniform across the two CAS paths.
            Optional<ActiveSet> current = getActiveSet(producerId);
            if (current.isEmpty() || current.get().generation() != expectedGeneration) {
                return false;
            }
            ByteSequence currentBytes = ByteSequence.from(current.get().toProto().toByteArray());
            response =
                    kv.txn()
                            .If(new Cmp(key, Cmp.Op.EQUAL, CmpTarget.value(currentBytes)))
                            .Then(Op.put(key, value, PutOption.DEFAULT))
                            .commit()
                            .get(rpcTimeout.toMillis(), TimeUnit.MILLISECONDS);
            return response.isSucceeded();
        } catch (TimeoutException | ExecutionException e) {
            throw new EtcdUnavailableException(
                    "active-set CAS failed for " + producerId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EtcdUnavailableException("interrupted during active-set CAS", e);
        }
    }

    @Override
    public AutoCloseable watchActiveSet(String producerId, Consumer<ActiveSet> onChange) {
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(onChange, "onChange");
        ByteSequence key = activeSetKey(producerId);
        Watch.Watcher watcher =
                client.getWatchClient()
                        .watch(
                                key,
                                response ->
                                        watchDispatcher.execute(
                                                () ->
                                                        dispatchActiveSetEvents(
                                                                response.getEvents(), onChange)));
        return watcher::close;
    }

    private void dispatchActiveSetEvents(List<WatchEvent> events, Consumer<ActiveSet> onChange) {
        for (WatchEvent event : events) {
            if (event.getEventType() == WatchEvent.EventType.DELETE) {
                continue;
            }
            try {
                byte[] bytes = event.getKeyValue().getValue().getBytes();
                ActiveSet record = ActiveSet.fromProto(ActiveSetRecord.parseFrom(bytes));
                onChange.accept(record);
            } catch (InvalidProtocolBufferException | RuntimeException ignored) {
                // ignore corrupt payloads — same rationale as dispatchBackupEvents
            }
        }
    }

    // -------------------------------------------------------------------------
    // Lifecycle / helpers
    // -------------------------------------------------------------------------

    @Override
    public void close() {
        watchDispatcher.shutdownNow();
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

    private static ByteSequence backupKey(String producerId) {
        return ByteSequence.from(
                ("/onde/cluster/backups/" + producerId).getBytes(StandardCharsets.UTF_8));
    }

    private static ByteSequence nodeKey(String nodeId) {
        return ByteSequence.from(
                ("/onde/cluster/nodes/" + nodeId).getBytes(StandardCharsets.UTF_8));
    }

    private static ByteSequence activeSetKey(String producerId) {
        return ByteSequence.from(
                ("/onde/cluster/active-set/" + producerId).getBytes(StandardCharsets.UTF_8));
    }

    private static ByteSequence encode(String nodeId, long generation) {
        PrimaryRecord record =
                PrimaryRecord.newBuilder().setNodeId(nodeId).setGeneration(generation).build();
        return ByteSequence.from(record.toByteArray());
    }
}
