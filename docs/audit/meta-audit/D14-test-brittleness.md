---
name: Meta-Audit D14 — Test infrastructure brittleness
description: Disabled tests, timing-dependent sleeps, environment requirements, CI flake patterns
type: audit
---

# Meta-Audit Dimension 14 — Test infrastructure brittleness

## Recon performed

Time spent: ~20 min.

Commands:
- `grep -rn "@Disabled|@Ignore"` across all repo test sources
- `grep -rn "Thread.sleep|TimeUnit.SECONDS.sleep"` count in test sources
- `grep -rln "@Testcontainers|@Container|GenericContainer"` test usages
- Counted Thread.sleep sites per file
- `grep -rln "Awaitility|untilAsserted|await\\(\\)\\.until"` for proper polling
- Counted test files per repo
- `grep -rln "@EnabledOnOs|@DisabledOnOs|@EnabledIfEnvironmentVariable"` for env-dependent tests

## Shipped state

- **No `@Disabled` or `@Ignore` tests in shipped code paths.** Two source files in `onde-sdk-java-pro-spring-boot-starter` mention "the @Disabled tests added in 09.07.1 are now re-enabled" — these are historical comments, not active disables.
- **Test counts:** Store 65, Witness 18, Protocol 19, Verify 18, SDK 6, SDK-pro 24, CLI 14. Total ~164+ test files.
- **Testcontainers usage** is bounded to 3 specific test classes (etcd coordinator, three-process-failover, three-node-cluster) — sane scope.
- **Test isolation:** `ThreeNodeClusterIntegrationTest` explicitly documents `@TestInstance(PER_METHOD)` for clean state between tests.
- **No env-gated tests** (`@EnabledOnOs`, `@EnabledIfEnvironmentVariable`): tests run on all platforms or skip nothing.

## Gaps surfaced

### Gap 14.1: 48 `Thread.sleep` sites in tests; zero Awaitility/polling usage

**Location:** Distribution across Store test suite:

| File | Thread.sleep count |
|---|---|
| `cluster/ThreeNodeClusterIntegrationTest.java` | 14 |
| `coordination/BackupPromoterTest.java` | 11 |
| `replication/GracePeriodIntegrationTest.java` | 6 |
| `internal/segment/SegmentManagerTest.java` | 2 |
| `coordination/ThreeProcessFailoverIntegrationTest.java` | 2 |
| `coordination/EtcdCoordinatorTest.java` | 2 |
| `replication/MultiBackupReplicationManagerTest.java` | 1 |
| `anchor/AnchorRuntimeE2ETest.java` | 1 |
| Other test sleeps | ~9 |

**Sample usage** (representative):
```java
Thread.sleep(1_500);  // Let phi build healthy data for the backups' detectors.
...
while (...condition... && System.currentTimeMillis() < deadline) {
    Thread.sleep(50);  // Hand-rolled polling
}
...
Thread.sleep(3_000);  // past grace period
```

Two patterns:
1. **Fixed-duration sleeps** before assertions (`Thread.sleep(1_500)`) — brittle under CI load, slower CPUs, or shared-runner contention.
2. **Hand-rolled polling** (`while (!cond && System.currentTimeMillis() < deadline) Thread.sleep(50)`) — correct in principle but verbose and missing the `untilAsserted` discipline that surfaces actual assertion failure instead of just timeout.

Zero `Awaitility` usage despite it being the standard JVM polling library. The hand-rolled polling is reinventing it.

**Severity:** **Medium.** Real flake risk on CI under load. The 114s wall-clock for ThreeNodeClusterIntegrationTest (per LAUNCH.06 measurement) suggests the suite is already paced; on a slower runner or under GH Actions resource contention, the fixed-duration sleeps may not be enough and the suite goes red intermittently.

**Customer-impact:** Internal-only. CI flakes erode operator trust ("the test was red yesterday but is green today — is the code or the test broken?"), slow down release-day signing-off, and create a false-positive culture where flakes get retried without diagnosis.

**Effort to close:**
- A (4-8h): Migrate the hand-rolled polling loops to `Awaitility` (`await().atMost(...).untilAsserted(...)`). Tighten the fixed-duration sleeps to "wait for X observable condition, then assert" patterns. ~30min × ~20 sites.
- B (1-2h): Add an `Awaitility` dep to `store-server/pom.xml` test scope; migrate the two highest-flake test files (cluster + backup-promoter — 25 sleeps) only.
- C (defer): Document the timing-budget contract for each fixed sleep in a comment, raise the budget conservatively (1500ms → 5000ms; 3000ms → 10000ms). Cheap; doesn't migrate to Awaitility.

**Proposed disposition:**
- Option 1 (close, B): Cheapest meaningful migration. Realistic v0.1.0.
- Option 2 (close, A): The right shape. ~half-day budget.
- Option 3 (close, C): Stop-gap. Acceptable but tech-debt-locking.

---

### Gap 14.2: No documented CI flake-rate baseline

**Location:** No `tests/flake-stats.md` or equivalent.

**Reality:** With 48 sleep sites and 164+ test files, the actual flake rate is unknown. CI runs (if observable via `gh run list`) would establish baseline but weren't queried during recon. Re-runs in CI history would reveal "X% of CI runs require a retry."

**Severity:** **Low-Medium.** Without a baseline, Gap 14.1's migration is harder to prioritize.

**Effort to close:**
- A (1h): Pull last 50 CI runs for each repo via `gh run list --json conclusion`, compute pass/fail/cancelled rates. Document in `tests/flake-baseline.md` per repo.
- B (defer): Acceptable.

**Proposed disposition:**
- Option 1 (close, A): Cheap data-gathering.
- Option 2 (defer): Acceptable.

---

### Gap 14.3: Testcontainers tests require Docker — not documented as a prerequisite for first-time contributors

**Location:** 3 test classes use `@Testcontainers` (etcd-based coordination tests, three-node cluster). These will fail with `IllegalStateException: Could not find a valid Docker environment` on a contributor's laptop without Docker.

**Severity:** **Low.** Per-repo CONTRIBUTING.md / README.md should mention this, but didn't see explicit Docker prereq for tests in recon.

**Effort to close:**
- A (15 min): Add a "Testing prerequisites" section to `onde-store/CONTRIBUTING.md` (or `EXECUTION_NOTES.md`) listing: JDK 21, Maven 3.9+, Docker (for Testcontainers-based integration tests).

**Proposed disposition:**
- Option 1 (close, A): Cheap. Surfaces a real first-time-contributor surprise.
- Option 2 (defer): Acceptable.
- Option 3 (document only): A.

---

### Gap 14.4: No JUnit `@Timeout` annotations on long-running tests

**Location:** Recon-only. ThreeNodeClusterIntegrationTest takes 114s wall-clock for 9 methods (~12s per test on average). With timing-dependent sleeps, a runner stall could deadlock a single test indefinitely. JUnit 5's `@Timeout(value=30, unit=TimeUnit.SECONDS)` would convert deadlock to timely failure.

**Severity:** **Low.** No actual incident reported. Defense-in-depth only.

**Effort to close:**
- A (30 min): Annotate the cluster + coordination + replication integration tests with `@Timeout(60)` at class level.

**Proposed disposition:**
- Option 1 (close, A): Cheap defensive-depth.
- Option 2 (defer): Acceptable.
- Option 3 (document only): N/A.

## Dimensions not audited within D14

Within 20-min budget: did NOT inspect:
- `mvn -fae test` actually-passing rate across all 7 buildable repos right now (would require running each suite)
- Per-test resource usage (memory pressure, disk-fill behavior under parallel test execution)
- Whether the Witness test suite has similar Thread.sleep density (didn't grep witness/*/src/test specifically)
- Spotless / checkstyle / format failures that block CI on otherwise-passing tests

## Summary

D14 surfaces **1 Medium gap (14.1 — 48 Thread.sleep sites with zero Awaitility coverage)** that's a real CI-flake risk on slower runners, **1 Low-Medium gap (14.2 — no CI flake baseline)** that's data-gathering, and **2 Low gaps (14.3 Docker prereq, 14.4 @Timeout coverage)**.

Gap 14.1 is the dimension's standout finding. ~half-day of Awaitility migration would meaningfully harden the suite. The pattern is unevenly distributed: cluster + coordination tests carry most of the sleep weight. A targeted migration of those two suites alone (~25 of 48 sites) covers the high-flake risk.

Notable positive observations: zero `@Disabled` tests, sane Testcontainers scope (3 classes), explicit `@TestInstance(PER_METHOD)` for cluster tests, no env-gated tests that quietly skip on a contributor's laptop.
