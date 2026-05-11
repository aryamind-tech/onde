# Scenario 05 — Segment rotation under sustained load

Validates Chronicle Queue segment rotation behaviour over a 24h window
at sustained load: rotation triggers cleanly, no partial files, no
out-of-order segment indices.

## Goal

Under continuous load, Chronicle Queue rotates segments as they fill.
This scenario measures:

1. Segment rotation cadence (events per segment, time per segment)
   matches the configured `blockSize`.
2. Each rotation emits a clean cut-over: previous segment closed +
   fsynced + made read-only; new segment opened and ready before any
   write blocks.
3. No partial segment files remain across the full window.
4. Segment indices are monotonically increasing and gap-free.

## Setup

Same as scenario 01. This scenario overlaps with 01; the data
captured here is mostly the segment-rotation slice of 01's broader
metrics. Run standalone only if 01 already produced ambiguous segment
data.

## Parameters

| Parameter | Value |
|---|---|
| `--scenario` | segment-rotation |
| `--rate` | 1000 events/sec |
| `--payload-bytes` | 1024 |
| `--segment-size-mib` | 64 (smaller than upper bound — rotates more frequently within the 24h window, better data) |
| `--duration` | 86400 (24h) |

## Run

```bash
./driver.sh \
    --scenario segment-rotation \
    --target witness \
    --rate 1000 \
    --payload-bytes 1024 \
    --segment-size-mib 64 \
    --duration 86400
```

Driver behaviour:

1. Standard load + observability setup.
2. Tail `/var/lib/onde/segments/` and log:
   - Every new segment file appearing (mtime + size at appearance)
   - Every segment file becoming read-only (permissions / xattr change)
3. Hourly: snapshot the segment directory listing into a per-hour file
   under `/tmp/soak-segments-<scenario>-<hour>.txt`.
4. At end-of-run, compute:
   - Number of rotations
   - Mean / min / max segment lifetime (open → read-only)
   - Mean / min / max events-per-segment

## Success criteria

| Metric | Acceptance |
|---|---|
| Rotations per 24h at 1000 ev/s × 1 KiB / 64 MiB | ~1320 ± 5% (based on `1000 × 86400 / (64×1024)` events) |
| Mean events-per-segment | within 5% of `64 MiB / 1 KiB` ≈ 65,536 |
| Segment lifetime (open → read-only) variance | std-dev < 10% of mean |
| Partial segment files at end-of-run | 0 (except current active segment) |
| Segment index gaps | 0 |
| Write-blocked-on-rotation events | ≤ 1 per rotation, blocking < 100 ms |

## What indicates a problem

- **High variance in segment lifetime** → backpressure / GC pause
  spillover; check JVM heap trace for that window.
- **Partial files** → fsync ordering bug; integrity risk.
  Launch-blocker.
- **Segment index gap** → rotation lost a segment; integrity risk.
  Launch-blocker.
- **Write blocks > 100 ms during rotation** → producer-perceived
  hiccup; document for pilot customer.
