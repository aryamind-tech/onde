# Scenario 03 — Aggregation runtime (pipeline-shape harness)

Real aggregator runtime: two upstream Onde producers writing real
chain events, an `AggregationProducerProcessor` consuming both streams,
`aggregation.partial` lifecycle events and aggregated outputs landing
on the aggregator's output chain. Output chain is re-opened post-run
and every event is walked: chain integrity asserted (parentHash
linkage), partial / data event counts checked.

## What runs

```
producer-A.write().payload(key).send()     ─► chain-A      Chronicle Queue
producer-B.write().payload(key).send()     ─► chain-B      Chronicle Queue
                                                  │
                              AggregationProducerProcessor.onInputEvent(...)
                                                  │
                                                  ▼
                              chain-output   (Chronicle Queue)
                              ├─ aggregation.partial lifecycle events
                              │   (DefaultPartialAggregationEmitter →
                              │    ctxOutput.writeLifecycleEvent)
                              └─ aggregated data events
                                  (outputProducer.write().payload().send())
```

For every correlation key:
1. `producer-A.send()` writes a real `OndeEvent` to chain-A.
2. `processor.onInputEvent("chain-A", a)` fires
   `aggregation.partial(waiting_for=[chain-B])` on chain-output.
3. `producer-B.send()` writes a real `OndeEvent` to chain-B.
4. `processor.onInputEvent("chain-B", b)` fires
   `aggregation.partial(waiting_for=[])` AND the aggregated output
   event — both on chain-output, partial-before-output per D44.8.

100 correlation windows × (2 partials + 1 aggregated) = 300 events on
chain-output, in a single linear chain.

## Two test classes invoked

1. **`AggregationRuntimeE2ETest`** *(new, LAUNCH.05 fix-on-the-spot
   re-attempt)* — the pipeline-shape harness above. Single test
   method: `aggregatorInPipelineShape`. Verifies:
   - chain integrity across the full mixed stream (300 events)
   - 200 `aggregation.partial` events (schema-hash match)
   - 100 aggregated data events (non-partial schema-hash)
2. **`AggregationPartialEmissionTest`** *(pre-existing, F-18 closure
   unit-level tests)* — kept on the scenario so the F-18 invariants
   (per-checkpoint emission, completion ordering, D44.9 replay
   byte-determinism, D44.8 store-then-emit ordering) are re-checked
   alongside the harness. 4 test methods.

## Why the initial LAUNCH.05 run reduced scope (resolved)

The first pass invoked only the unit-level
`AggregationPartialEmissionTest` and called it scenario 03. That was
not a pipeline exercise — it was a re-run of F-18's unit tests, which
verify the SDK contract without exercising upstream producer chains.

**Finding F-E2E-2** flagged that gap. Re-attempting with the harness
above closes it: real `ProducerContext`s, real `EventProducer.send()`,
real Chronicle Queue persistence, real `DefaultPartialAggregationEmitter`
writing through the production `LifecycleEmitterFn` seam. The Kafka
roundtrip + Witness archival of the aggregator's output remains the
v0.1.x `onde-aggregator-cli` deliverable — that scope reduction is
defensible (matches the v0.1.0 release shape: aggregation is a
library, not a standalone container).

## Success criteria

| Check | Acceptance |
|---|---|
| Maven build | BUILD SUCCESS |
| `AggregationRuntimeE2ETest.aggregatorInPipelineShape` | PASS |
| `AggregationPartialEmissionTest.*` (4 methods) | all PASS |
| Total test methods | 5 / 5 |
| Chain integrity on aggregator output | every event's `parentHash` linked correctly |
| Partial event count | 200 (2 per window × 100 windows) |
| Aggregated event count | 100 |

## Run

```bash
./run.sh
```
