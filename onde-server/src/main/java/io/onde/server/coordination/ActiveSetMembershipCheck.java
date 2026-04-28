/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import java.util.Objects;
import java.util.Optional;

/**
 * Self-fencing helper for prompt 02.07b. A node returning to the cluster after a crash MUST verify
 * that it is still in the etcd active set before resuming any traffic — otherwise it could rejoin
 * as a stale primary or accept replicated events that subsequent reconfigurations have moved past.
 *
 * <p>Usage at startup:
 *
 * <pre>{@code
 * Outcome outcome = ActiveSetMembershipCheck.verify(etcd, producerId, nodeId);
 * if (outcome == Outcome.FENCED) {
 *     server.enterFencedMode();   // refuse all operations
 * }
 * }</pre>
 *
 * <p>A node escapes FENCED mode only via an explicit operator action (the {@code onde cluster
 * add-backup} CLI, which calls {@link ActiveSetManager#addBackupToActiveSet} and increments the
 * active-set generation — invariant I-AS-3).
 */
public final class ActiveSetMembershipCheck {

    private ActiveSetMembershipCheck() {}

    /** Outcome of {@link #verify(CoordinationStore, String, String)}. */
    public enum Outcome {
        /** The node is the current primary or one of the active backups. Resume normally. */
        IN_SET,
        /**
         * The active set has not been initialised in etcd yet. The caller may still be in cluster
         * bootstrap; treat as IN_SET only if the bootstrap path is responsible for initialising the
         * set.
         */
        NOT_INITIALIZED,
        /**
         * The active set exists but does not contain this node — a previous reconfiguration removed
         * it. The node MUST refuse traffic until the operator re-adds it.
         */
        FENCED
    }

    /** Read the current active set and check whether {@code nodeId} is still in it. */
    public static Outcome verify(CoordinationStore coordinator, String producerId, String nodeId) {
        Objects.requireNonNull(coordinator, "coordinator");
        Objects.requireNonNull(producerId, "producerId");
        Objects.requireNonNull(nodeId, "nodeId");
        Optional<ActiveSet> set = coordinator.getActiveSet(producerId);
        if (set.isEmpty()) {
            return Outcome.NOT_INITIALIZED;
        }
        return set.get().contains(nodeId) ? Outcome.IN_SET : Outcome.FENCED;
    }
}
