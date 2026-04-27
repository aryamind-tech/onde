/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import io.onde.proto.coordination.PrimaryRecord;
import io.onde.server.detection.PhiAccrualDetector;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Backup-side primary-promotion driver (T6 §11.1 Fenced Handover Protocol). Watches a {@link
 * PhiAccrualDetector} fed by heartbeats from the current primary; once phi crosses threshold the
 * promoter races to atomically claim primary ownership in etcd via {@link
 * EtcdCoordinator#tryBecomePrimary}. A successful CAS triggers the promotion callback which the
 * {@code BackupNodeServer} uses to flip its role from "follower" to "primary".
 *
 * <h2>Lifecycle</h2>
 *
 * <ol>
 *   <li>{@link #start()} — schedules a periodic poll every {@code pollInterval} (default 100ms)
 *   <li>Promotion is attempted at most once: after success the poller cancels itself and never
 *       fires again — the backup is now the primary, and a future demotion would be a fresh
 *       lifecycle event handled elsewhere
 *   <li>{@link #close()} — stops the poller, releases the internal scheduler
 * </ol>
 *
 * <h2>Failure modes</h2>
 *
 * <ul>
 *   <li><strong>etcd unreachable</strong>: poll continues firing — the backup retries until etcd is
 *       back. Without etcd we cannot safely promote (would risk split-brain).
 *   <li><strong>CAS lost to another claimant</strong>: another node beat us. We don't retry — a
 *       third node has already taken over. We log and stay as backup. (Future prompt may add
 *       re-discovery.)
 * </ul>
 */
public final class BackupPromoter implements AutoCloseable {

    /** Default cadence at which phi is checked. */
    public static final Duration DEFAULT_POLL_INTERVAL = Duration.ofMillis(100);

    private final CoordinationStore coordinator;
    private final PhiAccrualDetector detector;
    private final String producerId;
    private final String thisNodeId;
    private final double phiThreshold;
    private final Duration pollInterval;
    private final PromotionCallback onPromoted;
    private final ScheduledExecutorService scheduler;
    private final boolean ownsScheduler;
    private final AtomicBoolean promoted = new AtomicBoolean(false);
    private final AtomicBoolean stopped = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private ScheduledFuture<?> task;

    public static Builder builder() {
        return new Builder();
    }

    private BackupPromoter(
            CoordinationStore coordinator,
            PhiAccrualDetector detector,
            String producerId,
            String thisNodeId,
            double phiThreshold,
            Duration pollInterval,
            PromotionCallback onPromoted,
            ScheduledExecutorService scheduler,
            boolean ownsScheduler) {
        this.coordinator = coordinator;
        this.detector = detector;
        this.producerId = producerId;
        this.thisNodeId = thisNodeId;
        this.phiThreshold = phiThreshold;
        this.pollInterval = pollInterval;
        this.onPromoted = onPromoted;
        this.scheduler = scheduler;
        this.ownsScheduler = ownsScheduler;
    }

    /** Start polling. Idempotent. */
    public void start() {
        if (closed.get()) {
            throw new IllegalStateException("BackupPromoter is closed");
        }
        if (task != null) {
            return;
        }
        task =
                scheduler.scheduleAtFixedRate(
                        this::tryPromote,
                        pollInterval.toMillis(),
                        pollInterval.toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    /** True after a successful etcd CAS — this node is now the primary. */
    public boolean isPromoted() {
        return promoted.get();
    }

    private void tryPromote() {
        if (stopped.get() || closed.get()) {
            return;
        }
        if (!detector.isLikelyFailed(phiThreshold)) {
            return;
        }
        // Read the current generation, attempt to claim it+1. If etcd is down we'll come
        // back next tick.
        Optional<PrimaryRecord> current;
        try {
            current = coordinator.getCurrentPrimary(producerId);
        } catch (EtcdUnavailableException e) {
            return;
        }
        long expectedGen = current.map(PrimaryRecord::getGeneration).orElse(0L);
        long newGen = expectedGen + 1;
        boolean won;
        try {
            won = coordinator.tryBecomePrimary(producerId, expectedGen, newGen, thisNodeId);
        } catch (EtcdUnavailableException e) {
            return;
        }
        if (!won) {
            // Another node won the CAS race between our read and our write. Per the spec
            // anti-pattern "Don't fight over primary role — losing side always yields", we
            // stop polling. The peer that won is the rightful primary; if it later fails,
            // a fresh promoter (built by the operator) can try again.
            stopped.set(true);
            cancelTask();
            return;
        }
        promoted.set(true);
        stopped.set(true);
        cancelTask();
        if (onPromoted != null) {
            try {
                onPromoted.onPromoted(producerId, newGen);
            } catch (RuntimeException e) {
                // Caller's failure to handle the callback should not crash the scheduler.
            }
        }
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel(false);
        }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        cancelTask();
        if (ownsScheduler) {
            scheduler.shutdownNow();
        }
    }

    /** Hook fired exactly once when this backup becomes primary in etcd. */
    @FunctionalInterface
    public interface PromotionCallback {
        void onPromoted(String producerId, long newGeneration);
    }

    /** Builder so the long parameter list doesn't poison the constructor. */
    public static final class Builder {
        private CoordinationStore coordinator;
        private PhiAccrualDetector detector;
        private String producerId;
        private String thisNodeId;
        private double phiThreshold = PhiAccrualDetector.DEFAULT_THRESHOLD;
        private Duration pollInterval = DEFAULT_POLL_INTERVAL;
        private PromotionCallback onPromoted;
        private ScheduledExecutorService scheduler;

        public Builder coordinator(CoordinationStore coordinator) {
            this.coordinator = coordinator;
            return this;
        }

        public Builder detector(PhiAccrualDetector detector) {
            this.detector = detector;
            return this;
        }

        public Builder producerId(String producerId) {
            this.producerId = producerId;
            return this;
        }

        public Builder thisNodeId(String thisNodeId) {
            this.thisNodeId = thisNodeId;
            return this;
        }

        public Builder phiThreshold(double threshold) {
            this.phiThreshold = threshold;
            return this;
        }

        public Builder pollInterval(Duration interval) {
            this.pollInterval = interval;
            return this;
        }

        public Builder onPromoted(PromotionCallback callback) {
            this.onPromoted = callback;
            return this;
        }

        public Builder scheduler(ScheduledExecutorService scheduler) {
            this.scheduler = scheduler;
            return this;
        }

        public BackupPromoter build() {
            Objects.requireNonNull(coordinator, "coordinator");
            Objects.requireNonNull(detector, "detector");
            Objects.requireNonNull(producerId, "producerId");
            Objects.requireNonNull(thisNodeId, "thisNodeId");
            ScheduledExecutorService sched = scheduler;
            boolean owns = false;
            if (sched == null) {
                sched =
                        Executors.newSingleThreadScheduledExecutor(
                                r -> {
                                    Thread t = new Thread(r, "onde-backup-promoter-" + thisNodeId);
                                    t.setDaemon(true);
                                    return t;
                                });
                owns = true;
            }
            return new BackupPromoter(
                    coordinator,
                    detector,
                    producerId,
                    thisNodeId,
                    phiThreshold,
                    pollInterval,
                    onPromoted,
                    sched,
                    owns);
        }
    }
}
