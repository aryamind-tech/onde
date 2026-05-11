# Scenario 06 — Replication catch-up after follower restart mid-stream

Validates that a restarted Onde Store follower catches up from the
leader without data loss or out-of-order replay, across a sustained
load window.

> **NOTE — v0.1.0 scope.** Onde Store ships single-node in v0.1.0;
> multi-node replication is a v0.2.0 capability per the spec deferred-
> features queue. This scenario is **DORMANT in v0.1.0**; the
> infrastructure is staged so the scenario fires once multi-node
> support lands.

## Goal

Once multi-node Store is available:

1. Two Store nodes running as leader + follower against a shared
   producer stream.
2. SIGKILL the follower mid-stream.
3. Restart the follower after a delay (60s, 5min, 30min — covers the
   common operator-recovery time bands).
4. Observe follower catch-up: speed, byte count, end-of-catch-up
   convergence with leader.
5. Run `onde-verify` on both nodes' data directories; both should
   produce byte-identical evidence summaries for the events received
   while the follower was down.

## Setup (when v0.2.0 lands)

- Two Store nodes on the same host (different ports + data dirs) OR
  on two hosts with low-latency network between them.
- Observability stack scraping both.
- Load generator targeting only the leader.

## Parameters (placeholder for v0.2.0)

| Parameter | Value |
|---|---|
| `--scenario` | replication-catchup |
| `--rate` | 1000 events/sec |
| `--follower-down-durations` | 60,300,1800 (seconds) |
| `--leader-host` | localhost:9090 |
| `--follower-host` | localhost:9091 |

## Run (when v0.2.0 lands)

```bash
./driver.sh \
    --scenario replication-catchup \
    --target store \
    --rate 1000 \
    --follower-down-durations 60,300,1800
```

## Success criteria (when v0.2.0 lands)

| Metric | Acceptance |
|---|---|
| Catch-up rate | ≥ 2× steady-state rate (drains backlog faster than it grows) |
| Catch-up convergence (follower offset = leader offset) | within 2× `down_duration` |
| Verify on leader vs follower | byte-identical evidence summaries for the affected window |
| Out-of-order events on follower | 0 |
| Duplicate events on follower | 0 |

## Dormant state in v0.1.0

This file ships in v0.1.0 for two reasons:

1. **Documentation of the test plan shape** — operator knows the
   scenario exists for v0.2.0 design discussions.
2. **Scaffold for future Stage C extension** — when multi-node Store
   ships, this scenario can light up without re-deriving the
   structure.

Operator action for v0.1.0: confirm during pilot scoping that the
customer's deployment is single-node Onde Store (per the spec
deferred-features disclosure), so the replication question never
comes up during the pilot.
