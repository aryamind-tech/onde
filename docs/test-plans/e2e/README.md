# E2E Pipeline Scenarios

Four scripted end-to-end scenarios that exercise the Onde pipeline as
a system — not as components — against realistic shapes. Sibling test
plans (K8s integration, JMH benchmarks, soak) cover deployment +
peak-throughput + sustained-load; these scenarios close the
"pipeline correctness as a whole" gap.

## Scenarios

| # | Name | What it proves |
|---|---|---|
| 01 | [Single-producer happy path](./scenarios/01-single-producer-happy-path/) | Kafka → Witness → `.owp` → verify CLI → VERIFIED, at 1000 events |
| 02 | [Multi-anchor Store-side](./scenarios/02-multi-anchor-store-side/) | `OndeNodeServer` + `MockTsaServer` + real wall-clock scheduler at 3s cadence emit `external.time.anchor` lifecycle leaves on the producer chain; anchor decode + chain integrity validated end-to-end |
| 03 | [Aggregation runtime](./scenarios/03-aggregation-runtime/) | `AggregationProducerProcessor` F-18 closure path (`aggregation.partial` lifecycle events, replay byte-determinism); plus pipeline-shape harness over 100 windows × 2 inputs |
| 04 | [Restart and replay](./scenarios/04-restart-and-replay/) | Witness survives SIGKILL mid-stream + resumes Kafka consumption + zero duplicates + zero gaps across 1000 events |
| 05 | [Multi-party signing](./scenarios/05-multi-party-signing/) | `MultiPartyProducerInvoker` at scale — 100 events × 3 signers (REQUIRED_ALL), real ECDSA P-256, real chain head store, every event verified via `MultiPartySignatureVerifier` with chain integrity walked end-to-end |
| 06 | [Long-archive forensic replay](./scenarios/06-long-archive-replay/) | 200-event Witness `.owp` re-verified three ways — immediate / clock-drift (+6 months via `ONDE_VERIFY_NOW_OVERRIDE`) / cold-storage path — all three produce identical `Result: VERIFIED` + identical chain length, demonstrating verifier time + location independence |
| 07 | [Multi-node cluster coordination](./scenarios/07-multi-node-cluster/) | Invokes the canonical `ThreeNodeClusterIntegrationTest` in `onde-store` — primary failover via etcd CAS, DEGRADED, WRITE_BLOCKED, chain integrity across failover, plus the LAUNCH.06 Item 7 in-JVM throughput baseline (`cluster-coordination-baseline.json`) |

## Run

Each scenario is self-contained:

```bash
cd /home/othman/projects/onde/docs/test-plans/e2e
./scenarios/01-single-producer-happy-path/run.sh
./scenarios/02-multi-anchor-store-side/run.sh
./scenarios/03-aggregation-runtime/run.sh
./scenarios/04-restart-and-replay/run.sh
./scenarios/05-multi-party-signing/run.sh
./scenarios/06-long-archive-replay/run.sh
./scenarios/07-multi-node-cluster/run.sh
```

Each run takes ~30–60 seconds (scenario 04 is longer due to the
restart phase: ~90s). Results land in
`scenarios/<scenario>/results/<timestamp>/`.

A "run all" loop is intentional simplicity — each scenario brings up
its own per-scenario Compose project (`onde-e2e-01`, `…-02`, etc.) so
serial execution is safe; for parallel execution, run from separate
shells.

## Prerequisites

- Docker + `docker compose`
- The Witness Docker image `aryamind/onde-witness:0.1.0-kafka`
  available locally (built from `onde-witness/docker/Dockerfile`).
  Confirm with `docker image ls aryamind/onde-witness`.
- Maven + JDK 21 (scenario 03 invokes `mvn test` against the SDK
  module).

## Fix-on-the-spot policy (LAUNCH.05)

If any scenario fails on a real run, fix the root cause in the same
session — production code, harness, or scenario scope. **No
deferrals, no `@Disabled`, no "documented for follow-up."**

See LAUNCH.05 prompt + `onde-verify-python/findings.md` F-E2E-N
entries for the closures applied during the initial build.

## Re-run before each pre-GA validation pass

Stage C gate per `onde/docs/pre-launch-checklist.md` §6.0. Run all
four scenarios green before clicking Publish on the Sonatype Central
Portal.

## Directory layout

```
e2e/
├── README.md                          # this file
├── lib/
│   ├── common.sh                      # shared bash helpers
│   ├── docker-compose.yml             # parameterized Kafka + Witness stack
│   ├── onde-verify.jar                # Apache 2.0 verifier CLI (reused from sales-demo)
│   └── witness-key/                   # test signing key (NOT for production)
│       ├── README.md
│       ├── witness.key
│       └── witness.pub
├── scenarios/
│   ├── 01-single-producer-happy-path/
│   │   ├── README.md
│   │   ├── run.sh
│   │   ├── expected.yml
│   │   ├── witness-config.yaml
│   │   ├── output/                    # .owp files appear here (gitignored)
│   │   └── results/                   # per-run logs + summary (gitignored)
│   ├── 02-multi-anchor-store-side/
│   ├── 03-aggregation-runtime/
│   ├── 04-restart-and-replay/
│   ├── 05-multi-party-signing/
│   ├── 06-long-archive-replay/
│   └── 07-multi-node-cluster/
└── results/
    └── e2e-run-*.md                   # aggregate run summaries
```
