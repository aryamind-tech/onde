/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import io.onde.proto.coordination.PrimaryRecord;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Test double for {@link CoordinationStore}. Holds a {@link ConcurrentHashMap} keyed by producerId;
 * supports atomic CAS via {@link Map#compute}. Mirrors the etcd Txn semantics tightly enough for
 * unit tests of {@link PrimarySelfCheck} and {@link BackupPromoter}.
 *
 * <p>{@link #setUnavailable} flips the store into "etcd is down" mode where every read/write throws
 * {@link EtcdUnavailableException} — used to verify the open-on-unavailable policy.
 */
class InMemoryCoordinationStore implements CoordinationStore {

    private final Map<String, PrimaryRecord> records = new ConcurrentHashMap<>();
    private final AtomicBoolean unavailable = new AtomicBoolean(false);

    void setUnavailable(boolean unavailable) {
        this.unavailable.set(unavailable);
    }

    @Override
    public boolean tryBecomePrimary(
            String producerId, long expectedGeneration, long newGeneration, String thisNodeId) {
        if (unavailable.get()) {
            throw new EtcdUnavailableException("simulated outage", new RuntimeException());
        }
        // ConcurrentHashMap.compute gives us atomic compare-and-swap semantics scoped to the
        // single key — equivalent to etcd's Txn for our purposes.
        boolean[] won = new boolean[1];
        records.compute(
                producerId,
                (k, current) -> {
                    long currentGen = current == null ? 0L : current.getGeneration();
                    if (currentGen != expectedGeneration) {
                        won[0] = false;
                        return current;
                    }
                    won[0] = true;
                    return PrimaryRecord.newBuilder()
                            .setNodeId(thisNodeId)
                            .setGeneration(newGeneration)
                            .build();
                });
        return won[0];
    }

    @Override
    public Optional<PrimaryRecord> getCurrentPrimary(String producerId) {
        if (unavailable.get()) {
            throw new EtcdUnavailableException("simulated outage", new RuntimeException());
        }
        return Optional.ofNullable(records.get(producerId));
    }
}
