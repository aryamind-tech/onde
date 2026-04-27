/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.detection;

import io.grpc.Deadline;
import io.grpc.ManagedChannel;
import io.onde.proto.HeartbeatRequest;
import io.onde.proto.OndeNodeServiceGrpc;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Periodic outbound heartbeat task — sends a unary {@code Heartbeat} RPC to a remote node and
 * records each successful reply on a {@link PhiAccrualDetector}. Used by the primary to watch its
 * backup (T6 §10.1) and, in a future prompt, by the backup to watch its primary for promotion.
 *
 * <p>Failures are deliberately silent at the call site: a missed heartbeat must NOT cause an
 * exception to escape — the detector's growing phi value is the failure signal that drives the
 * {@link io.onde.server.replication.GracePeriodManager} state machine.
 *
 * <h2>Lifecycle</h2>
 *
 * <ol>
 *   <li>{@link #start()} — schedules the periodic task at the configured interval
 *   <li>{@link #close()} — cancels the task and shuts down the internal scheduler
 * </ol>
 */
public final class HeartbeatService implements AutoCloseable {

    /** Default heartbeat interval — 100ms per prompt 02.04. */
    public static final Duration DEFAULT_INTERVAL = Duration.ofMillis(100);

    /** Default per-RPC deadline — short enough to fail fast on a partition. */
    public static final Duration DEFAULT_RPC_DEADLINE = Duration.ofMillis(500);

    private final OndeNodeServiceGrpc.OndeNodeServiceFutureStub stub;
    private final PhiAccrualDetector detector;
    private final String nodeId;
    private final Duration interval;
    private final Duration rpcDeadline;
    private final LongSupplier hlcSupplier;
    private final ScheduledExecutorService scheduler;
    private final boolean ownsScheduler;
    private final Runnable onSuccessHook;

    private ScheduledFuture<?> task;
    private volatile boolean closed;

    public static Builder builder() {
        return new Builder();
    }

    private HeartbeatService(
            OndeNodeServiceGrpc.OndeNodeServiceFutureStub stub,
            PhiAccrualDetector detector,
            String nodeId,
            Duration interval,
            Duration rpcDeadline,
            LongSupplier hlcSupplier,
            ScheduledExecutorService scheduler,
            boolean ownsScheduler,
            Runnable onSuccessHook) {
        this.stub = stub;
        this.detector = detector;
        this.nodeId = nodeId;
        this.interval = interval;
        this.rpcDeadline = rpcDeadline;
        this.hlcSupplier = hlcSupplier;
        this.scheduler = scheduler;
        this.ownsScheduler = ownsScheduler;
        this.onSuccessHook = onSuccessHook != null ? onSuccessHook : () -> {};
    }

    /** Begin the periodic heartbeat task. */
    public void start() {
        if (closed) {
            throw new IllegalStateException("HeartbeatService is closed");
        }
        if (task != null) {
            return;
        }
        task =
                scheduler.scheduleAtFixedRate(
                        this::pulse, 0L, interval.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void pulse() {
        if (closed) {
            return;
        }
        long hlc = hlcSupplier.getAsLong();
        HeartbeatRequest req = HeartbeatRequest.newBuilder().setNodeId(nodeId).setHlc(hlc).build();
        // Single synchronous round-trip on the scheduler thread. With virtual threads on the
        // server side and a 100ms interval, this completes in well under interval. Failures
        // are deliberately silent — the growing gap drives phi up, which is the whole point
        // of Phi Accrual.
        try {
            stub.withDeadline(Deadline.after(rpcDeadline.toMillis(), TimeUnit.MILLISECONDS))
                    .heartbeat(req)
                    .get(rpcDeadline.toMillis(), TimeUnit.MILLISECONDS);
            detector.recordHeartbeat();
            onSuccessHook.run();
        } catch (Throwable ignored) {
            // Heartbeat failed (timeout, channel down, peer error). Do not record.
        }
    }

    @Override
    public void close() {
        closed = true;
        if (task != null) {
            task.cancel(false);
        }
        if (ownsScheduler) {
            scheduler.shutdownNow();
        }
    }

    /** Builder pattern for the heartbeat task. */
    public static final class Builder {
        private ManagedChannel channel;
        private PhiAccrualDetector detector;
        private String nodeId = "node-0";
        private Duration interval = DEFAULT_INTERVAL;
        private Duration rpcDeadline = DEFAULT_RPC_DEADLINE;
        private LongSupplier hlcSupplier = System::currentTimeMillis;
        private ScheduledExecutorService scheduler;
        private Runnable onSuccessHook;

        public Builder channel(ManagedChannel channel) {
            this.channel = channel;
            return this;
        }

        public Builder detector(PhiAccrualDetector detector) {
            this.detector = detector;
            return this;
        }

        public Builder nodeId(String nodeId) {
            this.nodeId = nodeId;
            return this;
        }

        public Builder interval(Duration interval) {
            this.interval = interval;
            return this;
        }

        public Builder rpcDeadline(Duration deadline) {
            this.rpcDeadline = deadline;
            return this;
        }

        public Builder hlcSupplier(LongSupplier hlcSupplier) {
            this.hlcSupplier = hlcSupplier;
            return this;
        }

        public Builder scheduler(ScheduledExecutorService scheduler) {
            this.scheduler = scheduler;
            return this;
        }

        public Builder onSuccess(Runnable hook) {
            this.onSuccessHook = hook;
            return this;
        }

        public HeartbeatService build() {
            Objects.requireNonNull(channel, "channel");
            Objects.requireNonNull(detector, "detector");
            ScheduledExecutorService sched = scheduler;
            boolean owns = false;
            if (sched == null) {
                sched =
                        Executors.newSingleThreadScheduledExecutor(
                                r -> {
                                    Thread t = new Thread(r, "onde-heartbeat-" + nodeId);
                                    t.setDaemon(true);
                                    return t;
                                });
                owns = true;
            }
            return new HeartbeatService(
                    OndeNodeServiceGrpc.newFutureStub(channel),
                    detector,
                    nodeId,
                    interval,
                    rpcDeadline,
                    hlcSupplier,
                    sched,
                    owns,
                    onSuccessHook);
        }
    }
}
