/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import io.onde.proto.coordination.PrimaryRecord;
import java.util.Optional;

/**
 * Abstract coordination store — the surface that {@link PrimarySelfCheck} and {@link
 * BackupPromoter} actually need. {@link EtcdCoordinator} is the production implementation; tests
 * can wire an in-memory fake (see {@code InMemoryCoordinationStore} in the test sources) without
 * spinning up a real etcd container.
 */
public interface CoordinationStore {

    /**
     * Atomically claim primary ownership iff the stored generation equals {@code
     * expectedGeneration}.
     *
     * @return {@code true} on success, {@code false} if the current generation differs
     * @throws EtcdUnavailableException if the store is unreachable
     */
    boolean tryBecomePrimary(
            String producerId, long expectedGeneration, long newGeneration, String thisNodeId);

    /** Read the current primary record. */
    Optional<PrimaryRecord> getCurrentPrimary(String producerId);

    /** Convenience wrapper — returns 0 when no primary has been elected yet. */
    default long getCurrentGeneration(String producerId) {
        return getCurrentPrimary(producerId).map(PrimaryRecord::getGeneration).orElse(0L);
    }
}
