# Soak scenarios

Six scenarios, run sequentially or in overlapping pairs (notes per
file). Scenarios 01 + 02 are the pre-launch acceptance bar per
`../README.md`.

| # | Scenario | Wall-clock | Pre-pilot? | Pre-paid-customer? |
|---|---|---|---|---|
| 01 | [Baseline 24h sustained load](./01-baseline-24h.md) | 24h | required | extended to 72h |
| 02 | [Restart recovery at 128 MiB upper bound](./02-restart-recovery-128mib.md) | ~2h | required | required |
| 03 | [Disk pressure at 80/90/95% fill](./03-disk-pressure.md) | ~3h | recommended | required |
| 04 | [TSA anchor cadence verification](./04-tsa-anchor-cadence.md) | 24-72h | recommended (overlap with 01) | required |
| 05 | [Segment rotation under sustained load](./05-segment-rotation.md) | 24h (overlap with 01) | covered by 01 | required |
| 06 | [Replication catch-up after follower restart](./06-replication-catchup.md) | dormant (v0.2.0) | n/a | n/a (single-node v0.1.0) |

## Ordering

Recommended sequence for the first soak campaign:

1. Wire up observability + Onde target on the dedicated host (per
   `../observability/README.md`).
2. **Scenarios 01 + 04 + 05 in parallel** — they share the same load
   profile and metrics; the 24h+ window covers all three.
3. Capture `expected-metrics/baseline-24h.yml` from 01's metrics-out.
4. **Scenario 02** — restart recovery; ~2h dedicated.
5. **Scenario 03** — disk pressure; ~3h dedicated.
6. (Stage B is closed after pre-launch acceptance bar is hit;
   scenarios beyond that are continuous-improvement work, not
   blocking.)

Operator total wall-clock with parallel scheduling: ~30 hours
minimum. Sequential: ~72 hours.
