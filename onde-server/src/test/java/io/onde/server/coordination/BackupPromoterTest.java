/*
 * Copyright (c) 2026 The Onde Authors.
 * Licensed under the Business Source License 1.1.
 */
package io.onde.server.coordination;

import static org.assertj.core.api.Assertions.assertThat;

import io.onde.proto.coordination.PrimaryRecord;
import io.onde.server.detection.PhiAccrualDetector;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class BackupPromoterTest {

    private static final String PRODUCER = "payments";

    private static PhiAccrualDetector detectorWithHealthyWindow(AtomicLong nowMs) {
        PhiAccrualDetector det =
                new PhiAccrualDetector(
                        100,
                        Duration.ofMillis(50),
                        PhiAccrualDetector.TimeSource.fromMillisCounter(nowMs));
        for (int i = 0; i < 100; i++) {
            nowMs.addAndGet(100);
            det.recordHeartbeat();
        }
        return det;
    }

    @Test
    void promotesViaCasWhenPhiCrossesThreshold() throws Exception {
        AtomicLong nowMs = new AtomicLong(0);
        PhiAccrualDetector det = detectorWithHealthyWindow(nowMs);
        InMemoryCoordinationStore store = new InMemoryCoordinationStore();
        // Existing primary at generation 1.
        store.tryBecomePrimary(PRODUCER, 0L, 1L, "node-primary");

        AtomicReference<Long> promotedGen = new AtomicReference<>();
        try (BackupPromoter promoter =
                BackupPromoter.builder()
                        .coordinator(store)
                        .detector(det)
                        .producerId(PRODUCER)
                        .thisNodeId("node-backup")
                        .pollInterval(Duration.ofMillis(50))
                        .onPromoted((p, gen) -> promotedGen.set(gen))
                        .build()) {
            promoter.start();

            // Drive phi up — 2s of silence on a 100ms heartbeat.
            nowMs.addAndGet(2_000);
            assertThat(det.phi()).isGreaterThan(PhiAccrualDetector.DEFAULT_THRESHOLD);

            long deadline = System.currentTimeMillis() + 2_000L;
            while (!promoter.isPromoted() && System.currentTimeMillis() < deadline) {
                Thread.sleep(25);
            }
            assertThat(promoter.isPromoted()).isTrue();
            assertThat(promotedGen.get()).isEqualTo(2L);

            PrimaryRecord rec = store.getCurrentPrimary(PRODUCER).orElseThrow();
            assertThat(rec.getNodeId()).isEqualTo("node-backup");
            assertThat(rec.getGeneration()).isEqualTo(2L);
        }
    }

    @Test
    void doesNotPromoteWhenPhiStaysBelowThreshold() throws Exception {
        AtomicLong nowMs = new AtomicLong(0);
        PhiAccrualDetector det = detectorWithHealthyWindow(nowMs);
        InMemoryCoordinationStore store = new InMemoryCoordinationStore();
        store.tryBecomePrimary(PRODUCER, 0L, 1L, "node-primary");

        try (BackupPromoter promoter =
                BackupPromoter.builder()
                        .coordinator(store)
                        .detector(det)
                        .producerId(PRODUCER)
                        .thisNodeId("node-backup")
                        .pollInterval(Duration.ofMillis(25))
                        .build()) {
            promoter.start();
            // Keep recording heartbeats so phi stays small.
            for (int i = 0; i < 20; i++) {
                nowMs.addAndGet(100);
                det.recordHeartbeat();
                Thread.sleep(30);
            }
            assertThat(promoter.isPromoted()).isFalse();
            // Generation should still be 1 — primary unchanged.
            assertThat(store.getCurrentPrimary(PRODUCER).orElseThrow().getGeneration())
                    .isEqualTo(1L);
        }
    }

    @Test
    void retriesWhenEtcdIsTransientlyUnavailable() throws Exception {
        AtomicLong nowMs = new AtomicLong(0);
        PhiAccrualDetector det = detectorWithHealthyWindow(nowMs);
        InMemoryCoordinationStore store = new InMemoryCoordinationStore();
        store.tryBecomePrimary(PRODUCER, 0L, 1L, "node-primary");
        store.setUnavailable(true);

        try (BackupPromoter promoter =
                BackupPromoter.builder()
                        .coordinator(store)
                        .detector(det)
                        .producerId(PRODUCER)
                        .thisNodeId("node-backup")
                        .pollInterval(Duration.ofMillis(50))
                        .build()) {
            promoter.start();
            // Phi crosses threshold while etcd is unreachable — promoter must NOT crash.
            nowMs.addAndGet(2_000);
            Thread.sleep(300);
            assertThat(promoter.isPromoted()).isFalse();

            // etcd recovers — promoter retries on the next tick and succeeds.
            store.setUnavailable(false);
            long deadline = System.currentTimeMillis() + 2_000L;
            while (!promoter.isPromoted() && System.currentTimeMillis() < deadline) {
                Thread.sleep(25);
            }
            assertThat(promoter.isPromoted()).isTrue();
            assertThat(store.getCurrentPrimary(PRODUCER).orElseThrow().getNodeId())
                    .isEqualTo("node-backup");
        }
    }

    @Test
    void losingTheCasRaceLeavesUsAsBackup() throws Exception {
        // Race scenario: between the promoter's read of generation=1 and its CAS write,
        // another node sneaks in and bumps the generation to 2. Our promoter's CAS now
        // expects gen=1 — so it fails. Per the spec anti-pattern "losing side always
        // yields", the promoter must stop and we must remain a backup.
        AtomicLong nowMs = new AtomicLong(0);
        PhiAccrualDetector det = detectorWithHealthyWindow(nowMs);
        InMemoryCoordinationStore store = new InMemoryCoordinationStore();
        store.tryBecomePrimary(PRODUCER, 0L, 1L, "node-primary");

        // Wrap the store so we can interpose between read and CAS.
        CoordinationStore racingStore =
                new CoordinationStore() {
                    @Override
                    public boolean tryBecomePrimary(
                            String producerId,
                            long expectedGeneration,
                            long newGeneration,
                            String thisNodeId) {
                        // Sneak a third-party promotion in just before our CAS commits.
                        store.tryBecomePrimary(producerId, 1L, 2L, "node-other-backup");
                        return store.tryBecomePrimary(
                                producerId, expectedGeneration, newGeneration, thisNodeId);
                    }

                    @Override
                    public java.util.Optional<PrimaryRecord> getCurrentPrimary(String producerId) {
                        return store.getCurrentPrimary(producerId);
                    }
                };

        try (BackupPromoter promoter =
                BackupPromoter.builder()
                        .coordinator(racingStore)
                        .detector(det)
                        .producerId(PRODUCER)
                        .thisNodeId("node-backup")
                        .pollInterval(Duration.ofMillis(50))
                        .build()) {
            promoter.start();
            nowMs.addAndGet(2_000);
            // Wait long enough for the promoter to attempt CAS and lose the race.
            Thread.sleep(300);

            assertThat(promoter.isPromoted())
                    .as("losing side must NOT mark itself promoted")
                    .isFalse();
            assertThat(store.getCurrentPrimary(PRODUCER).orElseThrow().getNodeId())
                    .as("the third party that beat us to the CAS keeps primary role")
                    .isEqualTo("node-other-backup");
        }
    }
}
