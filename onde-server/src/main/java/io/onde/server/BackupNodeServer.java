/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.onde.core.producer.ProducerContext;
import io.onde.core.time.HybridLogicalClock;
import io.onde.server.read.PullHandler;
import io.onde.server.read.ReadCache;
import java.io.IOException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * gRPC node server in the backup role (T6 §11.1). Owns one follower {@link ProducerContext} (no
 * client appends — only replicated events from the primary's {@link
 * io.onde.server.replication.ReplicationStreamClient}) and exposes a {@link BackupNodeServiceImpl}
 * on {@link #port()}.
 *
 * <p>Mirrors {@link OndeNodeServer}'s lifecycle: virtual-thread executor, graceful shutdown within
 * the configured timeout, AutoCloseable. The split into two server classes is deliberate — the role
 * transition is easier to reason about with two distinct types than with a runtime {@code Mode}
 * flag. After {@link #promote()} (driven by {@link io.onde.server.coordination.BackupPromoter} on
 * CAS win), the service flips its append/pull paths into primary-mode and, if a {@link
 * io.onde.server.replication.MultiBackupReplicationManager} has been attached via {@link
 * #attachMultiBackup}, fans subsequent writes out to the remaining backups (T6 §11.1, prompt
 * 02.07).
 */
public final class BackupNodeServer implements AutoCloseable {

    /** Default graceful-shutdown timeout. Matches the prompt's 5-second SLO. */
    public static final Duration DEFAULT_SHUTDOWN_TIMEOUT = Duration.ofSeconds(5);

    private final OndeNodeServerConfig config;
    private final ProducerContext follower;
    private final HybridLogicalClock clock;
    private final BackupNodeServiceImpl service;
    private final ReadCache readCache;
    private final ExecutorService handlerExecutor;
    private final Server grpcServer;
    private volatile boolean closed;

    private BackupNodeServer(
            OndeNodeServerConfig config,
            ProducerContext follower,
            HybridLogicalClock clock,
            BackupNodeServiceImpl service,
            ReadCache readCache,
            ExecutorService handlerExecutor,
            Server grpcServer) {
        this.config = config;
        this.follower = follower;
        this.clock = clock;
        this.service = service;
        this.readCache = readCache;
        this.handlerExecutor = handlerExecutor;
        this.grpcServer = grpcServer;
    }

    /** Flip this backup into primary mode — accepts client appends from now on. */
    public void promote() {
        service.promote();
    }

    /** Whether this backup has been promoted to primary. */
    public boolean isPromoted() {
        return service.isPromoted();
    }

    /**
     * Attach a {@link io.onde.server.replication.MultiBackupReplicationManager} that takes effect
     * once this node has been {@link #promote() promoted}. Wired by the cluster-aware promotion
     * callback so the just-promoted primary can fan-out subsequent writes to the remaining backups
     * (T6 §11.1, prompt 02.07).
     */
    public io.onde.server.replication.MultiBackupReplicationManager attachMultiBackup(
            io.onde.server.replication.MultiBackupReplicationManager mbrm) {
        return service.attachMultiBackup(mbrm);
    }

    /** The multi-backup replication manager currently attached, or {@code null}. */
    public io.onde.server.replication.MultiBackupReplicationManager multiBackup() {
        return service.multiBackup();
    }

    public static BackupNodeServer start(OndeNodeServerConfig config) throws IOException {
        Objects.requireNonNull(config, "config");
        if (config.tlsEnabled()) {
            throw new IllegalStateException(
                    "TLS support is not yet wired up — set tlsEnabled=false for dev or wait"
                            + " for the mTLS prompt");
        }

        // Same producer wiring as the primary — but the gRPC layer above will only feed it
        // events via appendReplicatedEvent, never via writeEvent.
        ProducerContext follower =
                ProducerContext.open(
                        config.dataDir(),
                        config.producerId(),
                        config.shardId(),
                        config.segmentSize(),
                        config.keyPair());

        HybridLogicalClock clock = new HybridLogicalClock();
        // Reads served by the backup (post-promotion) go through the same read cache as the
        // primary's. Built up-front so the moment promote() flips the role flag, pulls are
        // already cache-warmable.
        ReadCache readCache =
                ReadCache.create(
                        follower.segments(), follower.cas(), config.producerId(), config.shardId());
        PullHandler pullHandler = new PullHandler(follower, readCache);
        BackupNodeServiceImpl service =
                new BackupNodeServiceImpl(follower, clock, config.nodeId(), pullHandler);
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
            try {
                follower.close();
            } catch (IOException closeFail) {
                e.addSuppressed(closeFail);
            }
            throw e;
        }
        return new BackupNodeServer(
                config, follower, clock, service, readCache, handlerExecutor, grpcServer);
    }

    /** The read cache backing this backup's pull handler (used post-promotion). */
    public ReadCache readCache() {
        return readCache;
    }

    public int port() {
        return grpcServer.getPort();
    }

    public OndeNodeServerConfig config() {
        return config;
    }

    /** The follower's ProducerContext — exposed for tests that read backup state directly. */
    public ProducerContext follower() {
        return follower;
    }

    public HybridLogicalClock clock() {
        return clock;
    }

    public void awaitTermination() throws InterruptedException {
        grpcServer.awaitTermination();
    }

    public synchronized void shutdownGracefully(Duration timeout)
            throws InterruptedException, IOException {
        if (closed) {
            return;
        }
        closed = true;
        Objects.requireNonNull(timeout, "timeout");

        IOException firstFailure = null;
        grpcServer.shutdown();
        boolean drained = grpcServer.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!drained) {
            grpcServer.shutdownNow();
            grpcServer.awaitTermination(1, TimeUnit.SECONDS);
        }
        handlerExecutor.shutdown();
        if (!handlerExecutor.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            handlerExecutor.shutdownNow();
        }
        if (readCache != null) {
            try {
                readCache.close();
            } catch (RuntimeException e) {
                if (firstFailure == null) {
                    firstFailure = new IOException("ReadCache close failed", e);
                }
            }
        }
        try {
            follower.close();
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
