# E2E Pipeline Scenarios — Final 2026-05-11 run (LAUNCH.05 + LAUNCH.05.02)

After LAUNCH.05.02 closed scenario 02's wrong-shaped framing, all
four scenarios PASS as full pipeline exercises (no scope reductions
left).

## Summary

| # | Scenario | Status | Wall-clock | Coverage |
|---|---|---|---|---|
| 01 | single-producer-happy-path | **PASS** | ~21s | 1000 events / 1 `.owp` / VERIFIED |
| 02 | multi-anchor-store-side | **PASS** | ~22s | 3+ anchors emitted on chain at 3s wall-clock cadence, decoded via ExternalTimeAnchorCodec, MockTsaServer roundtrip, chain integrity across data + anchor leaves |
| 03 | aggregation-runtime | **PASS** | ~6s | 100 windows × 2 inputs → 200 partials + 100 aggregated outputs, chain integrity across full stream; plus 4 unit invariants |
| 04 | restart-and-replay | **PASS** | ~70s | 1000 events / 10 `.owp` / SIGKILL'd / 0 dups / 0 gaps |

## Findings index

| # | Disposition | Closed by |
|---|---|---|
| F-E2E-0 | RESOLVED | inline harness fix (verify-output parse regex) |
| F-E2E-1 | RESOLVED | scenario 02 rewrite against Store-side anchor architecture (LAUNCH.05.02) |
| F-E2E-2 | RESOLVED | scenario 03 rewrite with `AggregationRuntimeE2ETest` |

No scope reductions remain. The Kafka-roundtrip aggregator container
(packaging, not correctness) and the post-MVP Witness `.owp` format
bump remain v0.1.x customer-driven deliverables — both correctly
framed as packaging/format work, not as gaps in v0.1.0 correctness
evidence.

## Disposition

All four E2E scenarios PASS as full pipeline exercises:

- **Single-producer happy path** — 1000 events through Kafka →
  Witness → `.owp` → verify CLI.
- **Store-side multi-anchor** — real `OndeNodeServer` boots with
  real `MockTsaServer` BC-TSP endpoint + real wall-clock 3s cadence.
  Scheduler ticks fire, emit anchors via real `HttpStoreTsaClient`
  HTTP roundtrip + real `DefaultStoreAnchorEmitter`. Chain walked
  end-to-end post-run: anchor decode, anchor + data event counts,
  chain integrity.
- **Aggregation runtime** — two upstream `EventProducer`s producing
  real chains; `AggregationProducerProcessor` consuming both;
  `DefaultPartialAggregationEmitter` writing `aggregation.partial`
  lifecycle events through the production seam. Output chain
  re-opened and walked for chain integrity + partial/data counts.
- **Restart and replay** — Witness SIGKILL'd mid-stream; consumer-
  group offset semantics validated end-to-end across 1000 events with
  zero duplicates and zero gaps.

**Pipeline correctness as a system is now genuinely earned across all
four scenarios.** Pre-launch evidence claim: "Onde's full pipeline is
validated end-to-end against four realistic shapes — single-producer
flow, RFC 3161 time anchoring, multi-input aggregation runtime, and
ungraceful-restart recovery."
