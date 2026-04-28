/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.replication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.ByteString;
import io.grpc.ManagedChannel;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.onde.core.crypto.KeyManager;
import io.onde.proto.AppendRequest;
import io.onde.proto.AppendResponse;
import io.onde.proto.OndeNodeServiceGrpc;
import io.onde.server.BackupNodeServer;
import io.onde.server.OndeNodeServer;
import io.onde.server.OndeNodeServerConfig;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.security.KeyPair;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit-ish coverage of {@link MultiBackupReplicationManager} composition rules — invariants I-3N-1
 * (REGIONAL = all backups ack) and I-3N-2 (each backup an independent GPM). Uses real {@link
 * BackupNodeServer} processes on loopback rather than mocking the replication stream; etcd is not
 * involved.
 */
class MultiBackupReplicationManagerTest {

    private static final String PRODUCER_ID = "payments";
    private static final int SHARD_ID = 0;
    private static final long SEGMENT_SIZE = 64L * 1024 * 1024;

    private static OndeNodeServerConfig configFor(Path dir, String nodeId, KeyPair kp, int port) {
        return OndeNodeServerConfig.builder()
                .port(port)
                .dataDir(dir)
                .nodeId(nodeId)
                .producerId(PRODUCER_ID)
                .shardId(SHARD_ID)
                .segmentSize(SEGMENT_SIZE)
                .keyPair(kp)
                .tlsEnabled(false)
                .build();
    }

    private static ManagedChannel channelTo(int port) {
        return NettyChannelBuilder.forAddress("127.0.0.1", port).usePlaintext().build();
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    @Test
    @DisplayName("two healthy backups → REGIONAL on each ack (invariant I-3N-1)")
    void twoHealthyBackupsAckEveryWrite(@TempDir Path tmp) throws Exception {
        KeyPair kp = new KeyManager().generateKeyPair();
        int p2 = findFreePort();
        int p3 = findFreePort();
        BackupNodeServer node2 =
                BackupNodeServer.start(configFor(tmp.resolve("node-2"), "node-2", kp, p2));
        BackupNodeServer node3 =
                BackupNodeServer.start(configFor(tmp.resolve("node-3"), "node-3", kp, p3));
        OndeNodeServer primary =
                OndeNodeServer.startWithMultiBackup(
                        configFor(tmp.resolve("node-1"), "node-1", kp, 0),
                        producer ->
                                MultiBackupReplicationManager.builder()
                                        .cas(producer.cas())
                                        .producerId(PRODUCER_ID)
                                        .shardId(SHARD_ID)
                                        .gracePeriod(Duration.ofSeconds(2))
                                        .replicationTimeout(Duration.ofMillis(500))
                                        .build());
        primary.multiBackup().addBackup("node-2", "127.0.0.1:" + p2);
        primary.multiBackup().addBackup("node-3", "127.0.0.1:" + p3);

        ManagedChannel client = channelTo(primary.port());
        try {
            OndeNodeServiceGrpc.OndeNodeServiceBlockingStub stub =
                    OndeNodeServiceGrpc.newBlockingStub(client);
            for (int i = 0; i < 20; i++) {
                AppendResponse resp =
                        stub.append(
                                AppendRequest.newBuilder()
                                        .setPayload(ByteString.copyFromUtf8("e-" + i))
                                        .build());
                assertThat(resp.getDurability())
                        .as("event %d must be REGIONAL — both backups acked", i)
                        .isEqualTo(AppendResponse.Durability.REGIONAL);
            }
            assertThat(primary.multiBackup().healthyBackupCount()).isEqualTo(2);
            assertThat(primary.multiBackup().activeBackupCount()).isEqualTo(2);
        } finally {
            client.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
            primary.close();
            node2.close();
            node3.close();
        }
    }

    @Test
    @DisplayName("kill one of two backups → cluster reports DEGRADED (not WRITE_BLOCKED)")
    void singleBackupFailureProducesDegraded(@TempDir Path tmp) throws Exception {
        KeyPair kp = new KeyManager().generateKeyPair();
        int p2 = findFreePort();
        int p3 = findFreePort();
        BackupNodeServer node2 =
                BackupNodeServer.start(configFor(tmp.resolve("node-2"), "node-2", kp, p2));
        BackupNodeServer node3 =
                BackupNodeServer.start(configFor(tmp.resolve("node-3"), "node-3", kp, p3));
        OndeNodeServer primary =
                OndeNodeServer.startWithMultiBackup(
                        configFor(tmp.resolve("node-1"), "node-1", kp, 0),
                        producer ->
                                MultiBackupReplicationManager.builder()
                                        .cas(producer.cas())
                                        .producerId(PRODUCER_ID)
                                        .shardId(SHARD_ID)
                                        .gracePeriod(Duration.ofSeconds(5))
                                        .replicationTimeout(Duration.ofMillis(500))
                                        .build());
        primary.multiBackup().addBackup("node-2", "127.0.0.1:" + p2);
        primary.multiBackup().addBackup("node-3", "127.0.0.1:" + p3);

        ManagedChannel client = channelTo(primary.port());
        try {
            OndeNodeServiceGrpc.OndeNodeServiceBlockingStub stub =
                    OndeNodeServiceGrpc.newBlockingStub(client);
            stub.append(
                    AppendRequest.newBuilder()
                            .setPayload(ByteString.copyFromUtf8("warm-up"))
                            .build());

            // Kill node-2; node-3 still healthy.
            node2.close();
            node2 = null;

            // First post-kill write times out for node-2 and trips its GPM into DEGRADED;
            // node-3 still acks, so the composite durability is DEGRADED.
            AppendResponse degraded =
                    stub.append(
                            AppendRequest.newBuilder()
                                    .setPayload(ByteString.copyFromUtf8("after-kill"))
                                    .build());
            assertThat(degraded.getDurability()).isEqualTo(AppendResponse.Durability.DEGRADED);
            assertThat(primary.multiBackup().healthyBackupCount()).isEqualTo(1);
            assertThat(primary.multiBackup().activeBackupCount()).isEqualTo(2);
        } finally {
            client.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
            primary.close();
            if (node2 != null) {
                node2.close();
            }
            node3.close();
        }
    }

    @Test
    @DisplayName(
            "kill both backups; after grace period writes throw UNAVAILABLE (cluster WRITE_BLOCKED)")
    void allBackupsBlockedThrowsUnavailable(@TempDir Path tmp) throws Exception {
        KeyPair kp = new KeyManager().generateKeyPair();
        int p2 = findFreePort();
        int p3 = findFreePort();
        BackupNodeServer node2 =
                BackupNodeServer.start(configFor(tmp.resolve("node-2"), "node-2", kp, p2));
        BackupNodeServer node3 =
                BackupNodeServer.start(configFor(tmp.resolve("node-3"), "node-3", kp, p3));
        // Short grace so the test runs in seconds not minutes.
        OndeNodeServer primary =
                OndeNodeServer.startWithMultiBackup(
                        configFor(tmp.resolve("node-1"), "node-1", kp, 0),
                        producer ->
                                MultiBackupReplicationManager.builder()
                                        .cas(producer.cas())
                                        .producerId(PRODUCER_ID)
                                        .shardId(SHARD_ID)
                                        .gracePeriod(Duration.ofSeconds(2))
                                        .replicationTimeout(Duration.ofMillis(300))
                                        .build());
        primary.multiBackup().addBackup("node-2", "127.0.0.1:" + p2);
        primary.multiBackup().addBackup("node-3", "127.0.0.1:" + p3);

        ManagedChannel client = channelTo(primary.port());
        try {
            OndeNodeServiceGrpc.OndeNodeServiceBlockingStub stub =
                    OndeNodeServiceGrpc.newBlockingStub(client);
            stub.append(
                    AppendRequest.newBuilder()
                            .setPayload(ByteString.copyFromUtf8("warm-up"))
                            .build());

            node2.close();
            node3.close();
            node2 = null;
            node3 = null;

            // First write after both die: both backups will time out and transition to
            // DEGRADED. Cluster reports DEGRADED for now.
            AppendResponse first =
                    stub.append(
                            AppendRequest.newBuilder()
                                    .setPayload(ByteString.copyFromUtf8("d-1"))
                                    .build());
            assertThat(first.getDurability()).isEqualTo(AppendResponse.Durability.DEGRADED);

            // Wait past the grace period (2s) plus jitter — both per-backup GPMs flip into
            // WRITE_BLOCKED, and the cluster therefore refuses subsequent writes.
            Thread.sleep(3_000);

            assertThatThrownBy(
                            () ->
                                    stub.append(
                                            AppendRequest.newBuilder()
                                                    .setPayload(ByteString.copyFromUtf8("blocked"))
                                                    .build()))
                    .isInstanceOf(io.grpc.StatusRuntimeException.class)
                    .hasMessageContaining("UNAVAILABLE");
            assertThat(primary.multiBackup().healthyBackupCount()).isZero();
        } finally {
            client.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
            primary.close();
            if (node2 != null) {
                node2.close();
            }
            if (node3 != null) {
                node3.close();
            }
        }
    }

    @Test
    @DisplayName("zero backups configured → first write throws UNAVAILABLE (no quorum trick)")
    void zeroBackupsRefusesWrites(@TempDir Path tmp) throws Exception {
        KeyPair kp = new KeyManager().generateKeyPair();
        OndeNodeServer primary =
                OndeNodeServer.startWithMultiBackup(
                        configFor(tmp.resolve("node-1"), "node-1", kp, 0),
                        producer ->
                                MultiBackupReplicationManager.builder()
                                        .cas(producer.cas())
                                        .producerId(PRODUCER_ID)
                                        .shardId(SHARD_ID)
                                        .build());

        ManagedChannel client = channelTo(primary.port());
        try {
            OndeNodeServiceGrpc.OndeNodeServiceBlockingStub stub =
                    OndeNodeServiceGrpc.newBlockingStub(client);
            assertThatThrownBy(
                            () ->
                                    stub.append(
                                            AppendRequest.newBuilder()
                                                    .setPayload(ByteString.copyFromUtf8("x"))
                                                    .build()))
                    .isInstanceOf(io.grpc.StatusRuntimeException.class)
                    .hasMessageContaining("UNAVAILABLE");
        } finally {
            client.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
            primary.close();
        }
    }
}
