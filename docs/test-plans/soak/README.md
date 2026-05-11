# Sustained-Load Soak Test Plan

A multi-day soak test environment for Onde Witness and Onde Store. The
plan exists to answer the evidence-grade question:

> "How long have you run this continuously?"

Short-burst integration tests (the 10.06 K8s plan) and JMH/component
benchmarks (10.03) cover correctness + peak throughput, but neither
catches:

- Memory leaks that accumulate over hours
- File descriptor leaks
- Chronicle Queue segment count + rotation timing under sustained load
- TSA anchor cadence across days
- Disk fill behaviour at upper-bound segment sizes
- Restart recovery O(N) cost at 128 MiB segment upper bound (F-7
  deferral validation)
- Replication catch-up after follower restart mid-stream

This plan stages the infrastructure operator-side; the operator's first
real soak run produces the baseline numbers that subsequent runs
compare against.

## Audience

- **Aryamind operator** running a soak before first pilot
- **Pilot customer ops engineer** verifying the platform under their
  own representative load before going to production

## Topology

```
┌──────────────────┐    Kafka topic      ┌─────────────────────┐
│ load-generator   ├────────────────────►│ Kafka StatefulSet   │
│ (configurable    │                      └──────────┬──────────┘
│  rate + payload) │                                  │
└──────┬───────────┘                                  ▼
       │                                  ┌─────────────────────┐
       │  also direct → store HTTP API    │ Onde Witness OR     │
       └─────────────────────────────────►│ Onde Store          │
                                           └──────────┬──────────┘
                                                      │
                                                      ▼
                                           ┌─────────────────────┐
                                           │ /var/lib/onde/      │
                                           │ Chronicle segments  │
                                           │ + TSA anchors       │
                                           └─────────────────────┘

┌──────────────────┐                       ┌─────────────────────┐
│ failure-injector ├──────────────────────►│ Onde process        │
│ (kill -9,        │                       │ (SIGKILL + restart) │
│  fill disk,      │                       └─────────────────────┘
│  partition net)  │
└──────────────────┘

┌──────────────────────────────────────────────────────────────┐
│ Prometheus (scrape :9090) ──► Grafana (dashboard :3000)      │
│   targets: onde-witness :9090 /metrics                       │
│            onde-store   :9091 /metrics                       │
│            node-exporter :9100 (host FDs, disk, mem)         │
└──────────────────────────────────────────────────────────────┘
```

Runs on a single dedicated host. For multi-node scenarios (replication
catch-up), see scenario 06 — uses two compose stacks on the same host.

## Scope

| In scope | Out of scope |
|---|---|
| 24h / 72h / 7d sustained load on a single Onde node | Multi-region soak |
| Single failure-mode injection per scenario | Combined-failure scenarios (chaos-engineering-grade) |
| Local Prometheus + Grafana stack | Production observability pipeline (customer's stack) |
| JVM heap + GC, file descriptors, disk, Chronicle segments, TSA anchors | Application-level functional correctness (covered by K8s plan) |
| F-7 restart-recovery validation at 128 MiB upper bound | Beyond-upper-bound segment sizes (out of v0.1.0 scope) |

## Estimated operator time

| Phase | Time |
|---|---|
| Host preparation (Docker, disk space, host metrics) | 30 min |
| Observability stack bring-up | 15 min |
| Scenario 01 baseline 24h | 24h (mostly unattended) |
| Scenario 02 restart recovery | 2 h |
| Scenario 03 disk pressure | 3 h |
| Scenario 04 TSA cadence verification | 24 h (parallelisable with 01) |
| Scenario 05 segment rotation | overlaps with 01 |
| Scenario 06 replication catch-up | 3 h |
| Baseline-metrics capture + commit | 1 h |
| **Total operator wall clock** | **~72 h with scenarios run sequentially; ~30 h with parallel** |

## Pre-launch acceptance bar

Before first pilot, operator MUST complete:

- [ ] Scenario 01 — 24h baseline on dedicated host. Capture
      `expected-metrics/baseline-24h.yml` and commit.
- [ ] Scenario 02 — restart recovery at 128 MiB segment upper bound.
      Verify recovery completes within ~100 ms (F-7 deferral premise).

Ideally before first paid (non-pilot) customer:

- [ ] Scenario 01 extended to 72h
- [ ] Scenarios 03 — 06 all green

## Directory layout

```
soak/
├── README.md                          # this file
├── scenarios/                         # one .md per scenario
│   ├── 01-baseline-24h.md
│   ├── 02-restart-recovery-128mib.md
│   ├── 03-disk-pressure.md
│   ├── 04-tsa-anchor-cadence.md
│   ├── 05-segment-rotation.md
│   └── 06-replication-catchup.md
├── orchestration/                     # operator-runnable scripts
│   ├── README.md
│   ├── driver.sh                      # top-level entry point
│   ├── load-generator.py              # configurable rate + payload
│   └── failure-injector.sh            # SIGKILL / disk-fill / netpart
├── observability/                     # docker-compose stack
│   ├── README.md
│   ├── docker-compose.yml             # Prometheus + Grafana + node_exporter
│   ├── prometheus/prometheus.yml      # scrape config
│   ├── grafana/dashboards/            # provisioned dashboards
│   └── grafana/provisioning/          # datasource + dashboard provisioning
└── expected-metrics/                  # placeholder fixture shapes
    ├── README.md
    ├── baseline-24h.yml               # operator first-run fills in
    └── thresholds.yml                 # alerting thresholds
```

## Reference

- `onde-witness/docs/test-plans/k8s-rancher/` — short-burst K8s
  integration plan (sibling test plan)
- `onde-protocol/src/jmh/java/io/onde/protocol/bench/` — JMH
  microbenchmarks (peak-throughput sibling)
- `onde/docs/performance.md` — customer-facing performance reference
  (target numbers; soak validates sustainability of those numbers)
- `docs/SPEC_DECISIONS.md` D43.4 — F-7 producer-restart O(N) Merkle
  replay deferral; scenario 02 validates the deferral premise
