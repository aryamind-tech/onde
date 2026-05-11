# Scenario 02 — Restart recovery at 128 MiB segment upper bound

Validates the **F-7 deferral premise**: that producer restart cost is
acceptable at the configured upper-bound segment size.

## Goal

Per `docs/SPEC_DECISIONS.md` D43.4, producer-restart Merkle replay is
O(N) per active segment, with the documented expectation of ~100 ms at
128 MiB segments + 1 KiB events. This scenario measures the actual
recovery time and confirms the documented bound.

If recovery exceeds the documented bound, the F-7 customer-signal
trigger is hit; mitigation (Merkle checkpointing per D43.4 future
work) becomes a priority for v0.1.1.

## Setup

Same as scenario 01, plus:

- Onde Witness configured with **128 MiB Chronicle segment size**
  (configure via `chronicle.queue.blockSize` or the witness equivalent).
- Pre-load a single segment to ~120 MiB (just below rotation) by
  running the load generator until the segment reaches that size.
  Approximately:
  ```
  120 MiB / 1 KiB per event ≈ 122,880 events
  At 1000 ev/s: ≈ 123 seconds of warmup
  ```

## Parameters

| Parameter | Value |
|---|---|
| `--scenario` | restart-recovery-128mib |
| `--rate` | 1000 events/sec (warmup); 0 (during restart) |
| `--payload-bytes` | 1024 |
| `--segment-size` | 128 MiB (upper bound) |
| `--restart-iterations` | 10 (statistical sample) |

## Run

```bash
./driver.sh \
    --scenario restart-recovery-128mib \
    --target witness \
    --rate 1000 \
    --payload-bytes 1024 \
    --segment-size-mib 128 \
    --restart-iterations 10
```

Per iteration:

1. Drive load until current segment reaches ~120 MiB.
2. Halt the load generator.
3. `failure-injector.sh sigkill <witness-pid>` to simulate the
   ungraceful exit case (matches the F-7 deferral framing).
4. Start a timer. Restart the Onde process. Stop the timer when the
   process emits its "ready" log line (or when `/metrics` endpoint
   responds 200).
5. Record the wall-clock recovery time.
6. Run a verify pass over the segment to confirm Merkle integrity is
   preserved across the restart.
7. Truncate the data directory; loop.

## Success criteria

| Metric | Acceptance |
|---|---|
| Recovery wall-clock (10-iteration p50) | ≤ 100 ms |
| Recovery wall-clock (10-iteration p99) | ≤ 200 ms |
| Recovery wall-clock max | ≤ 500 ms (any single outlier above triggers F-7 priority discussion) |
| Merkle verify post-restart | 100% PASS |
| Event-count post-restart | equals event-count pre-restart (no truncation) |

## What indicates a problem

- **p99 above 200 ms** — F-7 priority increases; document for
  customer disclosure but launch-blocking decision goes to operator.
- **Any verify FAIL** — much worse than slow recovery. Indicates the
  ungraceful-exit + Merkle-replay path has a correctness bug.
  Launch-blocker.
- **Event-count loss** — same, launch-blocker.

## F-7 mitigation trigger reference

D43.4 documents the mitigation as "customer-signal-driven." If a pilot
customer reports a restart-time concern, OR this scenario's p99
exceeds 200 ms on representative hardware, the v0.1.1 roadmap should
include Merkle checkpointing per the deferred-work plan in
`onde/docs/architectures/`.
