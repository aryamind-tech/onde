# Scenario 07 — Multi-node cluster coordination

Adds the existing 3-node coordination coverage in
`onde-store/store-server/src/test/java/io/onde/store/cluster/ThreeNodeClusterIntegrationTest`
to the Stage C gate alongside the six pipeline-shape scenarios.
**Does not duplicate** that test — the e2e/ harness invokes it.

## Why this is e2e/ rather than a duplicate

`ThreeNodeClusterIntegrationTest` is already the canonical multi-node
coordination test:

- Test 1: primary fails → backup-2 promotes via etcd CAS, picks up
  backup-3, cluster returns HEALTHY in under 5s with zero operator
  intervention.
- Test 2: one of two backups fails → cluster reports DEGRADED, writes
  still succeed.
- Test 3: both backups fail → WRITE_BLOCKED, healthy-backup gauge
  reads 0.
- Test 4: chain integrity holds across failover (`ChainVerifier`
  VERIFIED for 400 events).
- LAUNCH.06 Item 7: in-JVM throughput baseline @
  `target/cluster-coordination-baseline.json`.

The harness uses real `OndeNodeServer` + real `BackupNodeServer` +
real etcd Testcontainer + real `MultiBackupReplicationManager`. There
is no value in re-implementing this at the bash-harness level; the
right move is to invoke the existing test from scenario 07's `run.sh`
so multi-node coordination becomes part of the Stage C gate cadence.

## Acceptance assertions

| Check | Acceptance |
|---|---|
| Maven build | BUILD SUCCESS for `mvn -Dtest=ThreeNodeClusterIntegrationTest test` against `onde-store` |
| All cluster integration tests | every `@Test` in the class passes |
| `cluster-coordination-baseline.json` | written to `onde-store/store-server/target/` after the Item 7 method runs |

## Out of scope for this scenario

- **Cluster-wide trust propagation.** LAUNCH.06 Item 2 surfaced this
  as deferred — trust events live on the local `node-trust/log.dat`
  per D46.3 and never enter the producer-chain replication path.
  Cluster-wide trust convergence is a v0.1.x deliverable (see the
  D46.4 status note in `SPEC_DECISIONS.md`).
- **Cert rotation under traffic.** D46.5 retire-TTL flow is exercised
  by `onde-store/store-server/src/test/java/io/onde/store/internal/crypto/`
  unit tests; a full E2E walkthrough is v0.1.x.
- **Region failure recovery.** Explicit out-of-scope per
  `onde-store/docs/deployment.md` (single-region v0.1.0).

## Run

```bash
./run.sh
```

Wall-clock: ~3-4 minutes — dominated by Testcontainer etcd boot per
test method (the suite has 8 tests, each spinning up its own etcd
container scope via `scopeForTest()`). Acceptable for Stage C gate;
not for per-commit CI.
