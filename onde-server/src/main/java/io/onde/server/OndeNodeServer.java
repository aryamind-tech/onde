/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.onde.core.producer.ProducerContext;
import io.onde.core.time.HybridLogicalClock;
import io.onde.server.coordination.PrimarySelfCheck;
import io.onde.server.read.PullHandler;
import io.onde.server.read.ReadCache;
import io.onde.server.replication.GracePeriodManager;
import io.onde.server.replication.MultiBackupReplicationManager;
import io.onde.server.replication.ReplicationStreamClient;
import java.io.IOException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * gRPC node server. Owns one {@link ProducerContext} (single-shard for now), exposes the {@link
 * OndeNodeServiceImpl} on {@link #port()}, and runs every request handler on a virtual thread (Java
 * 21 {@code Executors.newVirtualThreadPerTaskExecutor}).
 *
 * <h2>Lifecycle</h2>
 *
 * <ol>
 *   <li>{@link #start(OndeNodeServerConfig)} — opens the producer, builds the Netty gRPC server,
 *       binds to the configured port (0 = auto), starts accepting requests.
 *   <li>{@link #shutdownGracefully(Duration)} (or {@link #close()}) — refuses new requests, waits
 *       up to {@code timeout} for in-flight handlers to finish, flushes the producer and CAS WAL,
 *       releases native resources.
 * </ol>
 *
 * <h2>TLS</h2>
 *
 * <p>If {@link OndeNodeServerConfig#tlsEnabled()} is {@code true} this constructor refuses to start
 * until mTLS wiring lands in a later prompt. Plaintext is dev-only; production configs should set
 * the flag to {@code true} so the absence of certificates is loud rather than silent.
 */
public final class OndeNodeServer implements AutoCloseable {

    /** Default graceful-shutdown timeout. Matches the prompt's 5-second SLO. */
    public static final Duration DEFAULT_SHUTDOWN_TIMEOUT = Duration.ofSeconds(5);

    private final OndeNodeServerConfig config;
    private final ProducerContext producer;
    private final HybridLogicalClock clock;
    private final GracePeriodManager gracePeriod;
    private final MultiBackupReplicationManager multiBackup;
    private final ReadCache readCache;
    private final ExecutorService handlerExecutor;
    private final Server grpcServer;
    private volatile boolean closed;

    private OndeNodeServer(
            OndeNodeServerConfig config,
            ProducerContext producer,
            HybridLogicalClock clock,
            GracePeriodManager gracePeriod,
            MultiBackupReplicationManager multiBackup,
            ReadCache readCache,
            ExecutorService handlerExecutor,
            Server grpcServer) {
        this.config = config;
        this.producer = producer;
        this.clock = clock;
        this.gracePeriod = gracePeriod;
        this.multiBackup = multiBackup;
        this.readCache = readCache;
        this.handlerExecutor = handlerExecutor;
        this.grpcServer = grpcServer;
    }

    /**
     * Build, start, and return a running node server. The returned instance is responsible for the
     * {@link ProducerContext} it opened — closing the server closes the producer.
     */
    public static OndeNodeServer start(OndeNodeServerConfig config) throws IOException {
        return start(config, null, null, null, null);
    }

    /**
     * Start a primary with a simple SYNC replication client (no DEGRADED handling). Pass {@code
     * null} for single-node deployments. For full T6 §11.1 grace-period semantics, use {@link
     * #startWithGracePeriod(OndeNodeServerConfig, Function)} instead.
     */
    public static OndeNodeServer start(
            OndeNodeServerConfig config, ReplicationStreamClient replication) throws IOException {
        return start(config, replication, null, null, null);
    }

    /**
     * Start a primary backed by the full {@link GracePeriodManager} state machine. The factory is
     * invoked once with the just-opened {@link ProducerContext} so the manager can grab the
     * producer's CasStore (needed for cf_degradation writes) without RocksDB lock contention. The
     * manager is owned by the returned server — closing the server closes it.
     */
    public static OndeNodeServer startWithGracePeriod(
            OndeNodeServerConfig config,
            Function<ProducerContext, GracePeriodManager> managerFactory)
            throws IOException {
        return start(
                config, null, Objects.requireNonNull(managerFactory, "managerFactory"), null, null);
    }

    /**
     * Start a primary with the etcd-backed fencing-token self-check (T6 §10.2). Refuses writes when
     * etcd shows a generation newer than {@code selfCheck.expectedGeneration}.
     */
    public static OndeNodeServer startWithSelfCheck(
            OndeNodeServerConfig config,
            ReplicationStreamClient replication,
            PrimarySelfCheck selfCheck)
            throws IOException {
        return start(config, replication, null, null, selfCheck);
    }

    /**
     * Start a primary backed by a {@link MultiBackupReplicationManager} — the prompt-02.07
     * three-active-node wiring. The factory is invoked once with the just-opened {@link
     * ProducerContext} so the manager can grab the producer's {@link io.onde.core.cas.CasStore} for
     * per-backup degradation tracking. The MBRM is owned by the returned server (closed on
     * shutdown).
     */
    public static OndeNodeServer startWithMultiBackup(
            OndeNodeServerConfig config,
            Function<ProducerContext, MultiBackupReplicationManager> managerFactory)
            throws IOException {
        return startWithMultiBackup(config, managerFactory, null);
    }

    /**
     * Variant of {@link #startWithMultiBackup(OndeNodeServerConfig, Function)} that also wires the
     * etcd fencing-token self-check.
     */
    public static OndeNodeServer startWithMultiBackup(
            OndeNodeServerConfig config,
            Function<ProducerContext, MultiBackupReplicationManager> managerFactory,
            PrimarySelfCheck selfCheck)
            throws IOException {
        return start(
                config,
                null,
                null,
                Objects.requireNonNull(managerFactory, "managerFactory"),
                selfCheck);
    }

    private static OndeNodeServer start(
            OndeNodeServerConfig config,
            ReplicationStreamClient replication,
            Function<ProducerContext, GracePeriodManager> gpmFactory,
            Function<ProducerContext, MultiBackupReplicationManager> mbrmFactory,
            PrimarySelfCheck selfCheck)
            throws IOException {
        Objects.requireNonNull(config, "config");
        if (config.tlsEnabled()) {
            throw new IllegalStateException(
                    "TLS support is not yet wired up — set tlsEnabled=false for dev or wait"
                            + " for the mTLS prompt");
        }

        ProducerContext producer =
                ProducerContext.open(
                        config.dataDir(),
                        config.producerId(),
                        config.shardId(),
                        config.segmentSize(),
                        config.keyPair());

        HybridLogicalClock clock = new HybridLogicalClock();
        GracePeriodManager gracePeriod = null;
        if (gpmFactory != null) {
            try {
                gracePeriod = gpmFactory.apply(producer);
            } catch (RuntimeException e) {
                try {
                    producer.close();
                } catch (IOException closeFail) {
                    e.addSuppressed(closeFail);
                }
                throw e;
            }
        }
        MultiBackupReplicationManager multiBackup = null;
        if (mbrmFactory != null) {
            try {
                multiBackup = mbrmFactory.apply(producer);
            } catch (RuntimeException e) {
                if (gracePeriod != null) {
                    try {
                        gracePeriod.close();
                    } catch (RuntimeException ignored) {
                        // best-effort during a failure-cleanup path
                    }
                }
                try {
                    producer.close();
                } catch (IOException closeFail) {
                    e.addSuppressed(closeFail);
                }
                throw e;
            }
        }
        // Per-node read cache for closed segments — T19. Default 2 GiB. Open segments are
        // never cached; PullHandler reads them from the live mmap each time.
        ReadCache readCache =
                ReadCache.create(
                        producer.segments(), producer.cas(), config.producerId(), config.shardId());
        PullHandler pullHandler = new PullHandler(producer, readCache);
        OndeNodeServiceImpl service =
                new OndeNodeServiceImpl(
                        producer,
                        clock,
                        replication,
                        gracePeriod,
                        multiBackup,
                        selfCheck,
                        OndeNodeServiceImpl.DEFAULT_REPLICATION_TIMEOUT,
                        pullHandler);

        // One virtual thread per request — scales to thousands of concurrent calls without a
        // platform-thread cap. Blocking inside a handler (e.g. on the producer write lock or
        // on disk fsync) merely unmounts the VT; it never starves the carrier pool.
        ExecutorService handlerExecutor = Executors.newVirtualThreadPerTaskExecutor();

        Server grpcServer;
        try {
            grpcServer =
                    NettyServerBuilder.forPort(config.port())
                            .addService(service)
                            .executor(handlerExecutor)
                            .build()
                            .start();
        } catch (IOException | RuntimeException e) {
            handlerExecutor.shutdownNow();
            if (multiBackup != null) {
                try {
                    multiBackup.close();
                } catch (RuntimeException closeFail) {
                    e.addSuppressed(closeFail);
                }
            }
            if (gracePeriod != null) {
                try {
                    gracePeriod.close();
                } catch (RuntimeException closeFail) {
                    e.addSuppressed(closeFail);
                }
            }
            try {
                producer.close();
            } catch (IOException closeFail) {
                e.addSuppressed(closeFail);
            }
            throw e;
        }
        return new OndeNodeServer(
                config,
                producer,
                clock,
                gracePeriod,
                multiBackup,
                readCache,
                handlerExecutor,
                grpcServer);
    }

    /** The multi-backup replication manager wired into this server, or {@code null}. */
    public MultiBackupReplicationManager multiBackup() {
        return multiBackup;
    }

    /** The grace-period manager wired into this server, or {@code null}. */
    public GracePeriodManager gracePeriod() {
        return gracePeriod;
    }

    /** The read cache backing this server's pull handler. */
    public ReadCache readCache() {
        return readCache;
    }

    /** Bound port, useful when {@code port=0} was passed (auto-assign during tests). */
    public int port() {
        return grpcServer.getPort();
    }

    public OndeNodeServerConfig config() {
        return config;
    }

    public ProducerContext producer() {
        return producer;
    }

    public HybridLogicalClock clock() {
        return clock;
    }

    /** Block the caller until the server stops accepting requests. */
    public void awaitTermination() throws InterruptedException {
        grpcServer.awaitTermination();
    }

    /**
     * Stop accepting new requests, drain in-flight handlers (up to {@code timeout}), then flush +
     * close the producer and release the handler executor. After this returns the server cannot be
     * restarted — open a fresh instance instead.
     */
    public synchronized void shutdownGracefully(Duration timeout)
            throws InterruptedException, IOException {
        if (closed) {
            return;
        }
        closed = true;
        Objects.requireNonNull(timeout, "timeout");

        IOException firstFailure = null;

        // Refuse new requests and let in-flight handlers finish.
        grpcServer.shutdown();
        boolean drained = grpcServer.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!drained) {
            grpcServer.shutdownNow();
            grpcServer.awaitTermination(1, TimeUnit.SECONDS);
        }

        // Stop the handler executor. Virtual threads exit when their task ends — shutdown()
        // waits for in-flight tasks; the gRPC server above already stopped feeding new ones.
        handlerExecutor.shutdown();
        if (!handlerExecutor.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            handlerExecutor.shutdownNow();
        }

        // Stop the multi-backup manager (if wired) BEFORE the producer — same rationale as
        // the single-backup grace period manager: in-flight per-backup recovery should see a
        // stable producer state.
        if (multiBackup != null) {
            try {
                multiBackup.close();
            } catch (RuntimeException e) {
                if (firstFailure == null) {
                    firstFailure = new IOException("MultiBackupReplicationManager close failed", e);
                }
            }
        }
        // Stop the grace-period manager BEFORE closing the producer, so any in-flight
        // recovery sees a stable producer state.
        if (gracePeriod != null) {
            try {
                gracePeriod.close();
            } catch (RuntimeException e) {
                if (firstFailure == null) {
                    firstFailure = new IOException("GracePeriodManager close failed", e);
                }
            }
        }
        // Drop the read cache BEFORE the producer — its loader holds the SegmentManager.
        if (readCache != null) {
            try {
                readCache.close();
            } catch (RuntimeException e) {
                if (firstFailure == null) {
                    firstFailure = new IOException("ReadCache close failed", e);
                }
            }
        }
        // Flush + close the producer last so any work the handlers committed is durable
        // before we let the JVM exit.
        try {
            producer.close();
        } catch (IOException e) {
            if (firstFailure == null) {
                firstFailure = e;
            }
        }
        if (firstFailure != null) {
            throw firstFailure;
        }
    }

    @Override
    public void close() throws IOException {
        try {
            shutdownGracefully(DEFAULT_SHUTDOWN_TIMEOUT);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while shutting down", e);
        }
    }
}
