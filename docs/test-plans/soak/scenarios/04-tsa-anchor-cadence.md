# Scenario 04 — TSA anchor cadence verification

Validates that the production TSA anchor scheduler fires at the
configured cadence across multi-day windows, against real TSA
endpoints, with no missed cycles.

## Goal

Per F-17 closure (LAUNCH.01 v2, see `findings.md`),
`DefaultStoreAnchorEmitter` is wired into `OndeNodeServer.start(...)`
with a 24h cadence using FreeTSA primary + DigiCert fallback. This
scenario confirms that:

1. The first anchor fires within ~1 minute of process start (warmup).
2. Subsequent anchors fire on the 24h schedule with low drift.
3. Failover from FreeTSA to DigiCert works when the primary fails
   (intermittent or sustained).
4. Anchor verification (downstream by `onde-verify`) passes on every
   anchor produced.

## Setup

- Single Onde node (Witness or Store) running for ≥ 72 hours.
- TSA URLs configured to real endpoints (`https://freetsa.org/tsr`
  primary, `http://timestamp.digicert.com` fallback).
- Network egress to the TSA endpoints allowed.
- Observability stack scraping anchor-emission metrics.

## Parameters

| Parameter | Value |
|---|---|
| `--scenario` | tsa-anchor-cadence |
| `--rate` | 100 events/sec (low — TSA anchors are time-scheduled, not load-driven) |
| `--duration` | 259200 (72h) |
| `--anchor-cadence-hours` | 24 |

## Run

This scenario is designed to overlap with scenario 01 (baseline 24h)
to save wall-clock time. If running standalone:

```bash
./driver.sh \
    --scenario tsa-anchor-cadence \
    --target store \
    --rate 100 \
    --duration 259200
```

Driver behaviour:

1. Start Onde process; record start time.
2. Poll for the first anchor file in `/var/lib/onde/anchors/`; record
   its mtime.
3. Every 5 minutes, list anchor files and their mtimes. Compute
   inter-anchor intervals.
4. Periodically simulate FreeTSA failure (block the egress with
   `iptables -A OUTPUT -d freetsa.org -j REJECT` for 5 minutes,
   then unblock) — once at +12h and once at +48h.
5. At end-of-run, run `onde-verify` on each anchor; record verdict.

## Success criteria

| Metric | Acceptance |
|---|---|
| First anchor t-from-start | ≤ 60 s (warmup) |
| Inter-anchor interval | 24h ± 5 min (drift bound; jitter from network) |
| Anchor count over 72h | ≥ 3 (one per 24h window after warmup) |
| Failover during FreeTSA outage | Falls through to DigiCert; anchor for the affected window is still produced; WARN log mentions the failover |
| `onde-verify` on every anchor | 100% PASS |
| Operator-visible anchor metrics | Counter exposed at `/metrics` (anchor_total) increases monotonically |

## What indicates a problem

- **No anchor produced in 24h window** → scheduler not firing; F-17
  regression. Launch-blocker.
- **Anchor produced but `onde-verify` fails** → integrity bug between
  anchor-emit and verify; launch-blocker.
- **Drift > 5 min** → scheduler jitter unacceptable for evidence-grade
  positioning; investigate before pilot.
- **Failover not triggered when primary blocked** → fallback config
  not wired through; treat as launch-blocker for any customer whose
  jurisdiction mandates a specific TSA.
