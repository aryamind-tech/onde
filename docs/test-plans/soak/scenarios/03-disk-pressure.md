# Scenario 03 — Disk pressure at 80% / 90% / 95% fill

Validates Onde's behaviour as the data partition fills toward
exhaustion. Goal: graceful degradation + clear operator-actionable
errors, not silent corruption.

## Goal

At each fill level (80%, 90%, 95%), measure:

1. Does the Witness/Store keep writing successfully?
2. Are slow-down / backpressure signals emitted to the producer?
3. At what fill level does the process stop accepting writes
   (configured threshold) vs. attempt and fail (kernel `ENOSPC`)?
4. Do the segment-rotation + TSA-anchor paths handle near-full disk
   without leaving partial files behind?

## Setup

Same as scenario 01, plus:

- A **dedicated partition** for `/var/lib/onde` whose total size is
  documented and small enough to fill within scenario time
  (recommended: 10 GiB partition; fill rate at 1000 ev/s × 1 KiB ≈
  ~1 MiB/s → ~10000 s ≈ 2.8 h to fill from empty).
- Or use a sparse file mounted via loopback for the data partition so
  the test is reproducible on any host.

## Parameters

| Parameter | Value |
|---|---|
| `--scenario` | disk-pressure |
| `--rate` | 1000 events/sec |
| `--payload-bytes` | 1024 |
| `--target-fills` | 80,90,95 (percent) |
| `--data-partition` | (operator's dedicated path) |

## Run

```bash
./driver.sh \
    --scenario disk-pressure \
    --target witness \
    --rate 1000 \
    --payload-bytes 1024 \
    --target-fills 80,90,95 \
    --data-partition /var/lib/onde
```

Per checkpoint (80%, 90%, 95%):

1. Continue load until `df` reports the checkpoint fill percentage on
   the data partition.
2. Pause the load generator for 30 s; snapshot:
   - Witness/Store metrics
   - Disk usage breakdown (`du -sh /var/lib/onde/{segments,anchors,...}`)
   - Last 100 lines of Onde process logs
3. Resume load.

After 95% checkpoint:

1. Continue load until Onde refuses writes OR `ENOSPC` from kernel.
2. Capture the rejection error message (must be operator-actionable,
   not a generic stacktrace).
3. Stop load generator; free ~20% disk; restart Onde if needed.
4. Verify Onde recovers and resumes writing without data loss.

## Success criteria

| Fill level | Acceptance |
|---|---|
| 80% | Throughput unchanged; no warnings |
| 90% | Operator-visible WARN log entry naming the partition and fill % |
| 95% | Throughput unchanged OR explicit slow-down with backpressure signal; INFO/WARN logs about approaching write refusal |
| ENOSPC / refusal | Clean rejection with customer-actionable message naming the partition. No partial-segment files; no corrupted Merkle state |
| Post-recovery | Onde resumes writing; verify of pre-ENOSPC events passes 100% |

## What indicates a problem

- **No log signal at 90% / 95%** → operator has no advance warning of
  impending stop. Launch-blocker (operations runbook gap).
- **Partial-segment files after ENOSPC** → integrity risk on recovery.
  Launch-blocker.
- **Verify FAIL on post-recovery events** → segment-rotation cleanup
  not idempotent under disk pressure. Launch-blocker.
- **Generic stacktrace at refusal** → fix the error path to surface a
  customer-actionable message.
