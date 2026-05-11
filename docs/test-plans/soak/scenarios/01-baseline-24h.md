# Scenario 01 — Baseline 24h sustained load

The reference scenario. Establishes the operator's first soak baseline
that subsequent runs compare against.

## Goal

Run Onde Witness (or Store) at a steady representative load for 24
hours uninterrupted. At the end, all metrics should be flat or
trending in a recoverable direction. Anything trending toward
exhaustion (heap, file descriptors, disk) is a launch-blocker.

## Setup

- Dedicated host, Linux, ≥ 8 GiB RAM, ≥ 100 GiB free disk on the data
  partition (`/var/lib/onde`).
- Observability stack up (`observability/docker-compose.yml` running).
- Onde target running (Witness against a local Kafka, OR Store
  receiving direct HTTP writes).
- Load generator targeting the configured rate.

## Parameters

| Parameter | Value | Rationale |
|---|---|---|
| `--rate` | 1000 events/sec | Representative pilot rate; scale via the strategy `events_per_month` bracket the pilot tier targets |
| `--payload-bytes` | 1024 | Typical financial event size after compression |
| `--duration` | 86400 (24h) | Pilot evidence-grade ask |
| `--topic-count` | 1 | Single-topic baseline; multi-topic scenarios in 05 |

## Run

```bash
cd onde/docs/test-plans/soak/orchestration

# 1. Bring up Prometheus + Grafana + node_exporter
( cd ../observability && docker compose up -d )

# 2. Start the soak driver (foreground; nohup or systemd for unattended)
./driver.sh \
    --scenario baseline-24h \
    --target witness \
    --rate 1000 \
    --payload-bytes 1024 \
    --duration 86400 \
    --metrics-out /tmp/soak-baseline-$(date +%Y%m%dT%H%M%SZ).yml
```

Driver behaviour:

1. Snapshots host state (disk free, FDs open, memory) at t=0.
2. Spawns `load-generator.py` in the background.
3. Polls the Prometheus endpoint every minute and writes a row to the
   metrics-out file.
4. At end-of-run, computes summary stats (min/p50/p99/max for each
   metric) and writes them to the same file.
5. SIGTERM the load generator; verify graceful shutdown of Onde
   process; capture final state.

## Success criteria

Defined as deltas (end-of-run vs t=0) and trend shapes.

| Metric | Acceptance | Notes |
|---|---|---|
| JVM heap (after GC) | end ≤ 1.25× start, no upward trend in last 4h | Linear growth = leak |
| GC pause p99 | ≤ 100 ms throughout | Spikes during segment rotation OK if <500 ms and recover |
| File descriptors open | end ≤ 1.10× start | Hard fail above 1.5× |
| Disk used `/var/lib/onde` | linear with event count × payload + headers (within 5%) | Non-linear growth = anchor/segment leak |
| Chronicle segment count | bounded by `(disk_used / 128 MiB) + 2` | +2 accounts for current + just-rotated |
| TSA anchor count | `floor(duration / 24h) + 1` ≈ 1 (configured cadence) | Scenario 04 checks cadence interval, not count |
| Producer-perceived latency p99 | ≤ documented v0.1.0 target | See `onde/docs/performance.md` |
| Witness output rate (events/sec) | ≥ 0.95 × input rate, sustained | Drift = backpressure not absorbed |
| Error count (warning-level + above) | 0 unique error signatures repeating | One-off network blips on TSA fetch acceptable |

## What indicates a problem

- **Heap monotonically rising** for 4+ hours → memory leak; treat as
  launch-blocker. Capture heap dump (`jcmd <pid> GC.heap_dump`) and
  triage.
- **File descriptors monotonically rising** → FD leak; check for
  unclosed Chronicle queue handles or HTTP TSA client connections.
- **Disk growth diverges from event-count expectation** → segment
  rotation not freeing space OR anchor file accumulation.
- **Throughput drops below 0.95× input** sustained → producer-side
  backpressure not absorbing; risk of event loss in downstream system.
- **TSA anchor count is zero after 24h** → anchor scheduler not
  firing; F-17 production wiring regression.

## Capture + commit

At end-of-run:

```bash
# Copy the metrics-out into the expected-metrics directory and commit.
cp /tmp/soak-baseline-*.yml \
   ../expected-metrics/baseline-24h.yml

# Replace the placeholder shapes with the real summary numbers,
# leaving the schema intact. The next soak run will diff against this.
```

The `expected-metrics/baseline-24h.yml` becomes the canonical
"this is what 24h on healthy v0.1.0 looks like" reference. Subsequent
regression CI (a follow-up) can compare new runs against it.
