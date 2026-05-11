# Scenario 03 — Aggregation runtime

Exercises the `AggregationProducerProcessor` runtime end-to-end at the
SDK level: two input chains, one aggregated output chain, with
`aggregation.partial` lifecycle events fired per the F-18 closure
(D44.8 + D44.9).

## Original prompt scope vs current scope

LAUNCH.05 originally called for a full Kafka roundtrip: two Kafka
topics → aggregator JVM → third Kafka topic → Witness → `.owp`.
**v0.1.0 does NOT ship a runnable aggregator JVM image** — the
`AggregationProducerProcessor` is a library, used by customers
wiring it into their own JVM process. There is no `aggregator-main`
class in `onde-sdk-java-pro` or `onde-store`.

Building a runnable aggregator container (consumer + processor +
producer wiring, Dockerfile, integration with the lib compose
stack) is a 3–6 hour lift — outside the ≤2h fix-on-the-spot bound.

This is **finding F-E2E-2** (logged in `findings.md` under LAUNCH.05).
Resolution: ship a runnable `onde-aggregator-cli` JAR + Docker image
as a v0.1.x roadmap item driven by the first pilot customer that
needs aggregation. Until then, the SDK-level integration tests in
`onde-sdk-java-pro/src/test/java/.../aggregation/` are the canonical
proof of correctness.

Reduced scenario 03 invokes the existing
`AggregationPartialEmissionTest` (4 test methods covering F-18
invariants) as the validation surface. The test exercises:

- `AggregationProducerProcessor` with real `EventProducer` +
  `ProducerContext` (no mocking; on-disk Chronicle Queue store)
- Real `AggregationPartialCodec` encoding the lifecycle payload
- Real `DefaultPartialAggregationEmitter` writing
  `aggregation.partial` events into the chain
- Replay through `AggregationProducerProcessor.recover()` —
  D44.9 byte-determinism

It does NOT exercise: Kafka roundtrip, Witness archival of the
aggregator output, `.owp` verification of the aggregated chain. Those
land with the v0.1.x aggregator image.

## Steps

1. `cd onde-sdk-java-pro`
2. `mvn -B -ntp -Dtest=AggregationPartialEmissionTest test`
3. Confirm BUILD SUCCESS + 4 tests passed.

## Success criteria

| Check | Acceptance |
|---|---|
| Maven build | BUILD SUCCESS |
| Test methods passed | 4 / 4 |
| `aggregation.partial` events emitted on checkpoint | per test 1 |
| Final partial before aggregated output | per test 2 |
| Partial state cleared post-emission | per test 2 |
| Replay byte-identical (D44.9) | per test 3 |

## Run

```bash
./run.sh
```
