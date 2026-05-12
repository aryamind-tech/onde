# Scenario 02 — Multi-anchor Store-side time anchoring

End-to-end validation of RFC 3161 external time anchor emission on a
Store-side producer chain at configured wall-clock cadence.

## Architectural framing — why this rewrite

The original LAUNCH.05 scenario 02 was wrong-shaped: it asked for
Witness-side time anchors and was "scope-reduced" to a multi-day HLC
range test when that surface turned out absent. The deferral missed
the real architecture:

- **D50.7–D50.12 (09.07.1.2):** Time anchors are emitted **Store-side**
  via `DefaultStoreAnchorEmitter` wired into `OndeNodeServer.start(...)`
  with FreeTSA + DigiCert bundled defaults at a 24h cadence.
- **F-19 (09.07.6):** Witness-side anchor scaffolding was deliberately
  deleted because the `.owp` file format has no per-leaf
  `schema_hash`, making anchor leaves undiscoverable by verifiers from
  a Witness archive.

So Witness-side anchors *can't* be added without regressing F-19 or
making a breaking `.owp` format change. The right move was to exercise
the existing Store-side path. This rewrite does that.

## What the test exercises

`onde-store/store-server/src/test/java/io/onde/store/anchor/AnchorRuntimeE2ETest.java`
boots a real `OndeNodeServer`, points it at a 127.0.0.1 BC-TSP
`MockTsaServer`, configures a short test cadence (3 seconds) on top of
the existing public `StoreTimeAnchoringConfig` (the API already
supports arbitrary positive `Duration` — no test-only override needed),
and lets the wall-clock scheduler fire.

```
              ┌────────────────────────┐
              │ OndeNodeServer         │
              │   ├ ProducerContext    │  data event writes
              │   │                    │     │
              │   │                    │     ▼
              │   ├ Producer chain ◄──┼──── Chronicle Queue
              │   │  (data + anchor   │     │
              │   │   leaves          │     │
              │   │   interleaved)    │     │
              │   │                    │     ▲
              │   │                    │     │
              │   └ StoreTimeAnchorScheduler │
              │      (every 3s)       │      │
              └──────────────┼────────┘      │
                             │               │
                             ▼               │
              ┌─────────────────────────┐    │
              │ HttpStoreTsaClient ─►   │    │
              │ MockTsaServer (BC TSP)  │ ───┘
              │ 127.0.0.1:<random>      │
              └─────────────────────────┘
```

Per cadence tick:
1. `StoreTimeAnchorScheduler` iterates producers with non-null chain
   head.
2. For each, requests an RFC 3161 token from the configured TSA (real
   HTTP roundtrip against `MockTsaServer`).
3. `DefaultStoreAnchorEmitter` encodes the response via
   `ExternalTimeAnchorCodec` and emits an `external.time.anchor`
   lifecycle leaf on the producer's chain.

## Acceptance assertions

After ~11 seconds wall-clock with 3s cadence (so 3–4 ticks fit):

| Check | Acceptance |
|---|---|
| Maven build | BUILD SUCCESS |
| `AnchorRuntimeE2ETest.anchorSchedulerAtWallClockCadence` | PASS |
| Scheduler `ticksFired()` | 3 ≤ x ≤ 5 (cadence × wait-window arithmetic) |
| Scheduler `anchorsEmitted()` | equals `ticksFired()` (every tick produced one anchor) |
| `MockTsaServer.requestCount()` | equals `anchorsEmitted()` (no cached tokens) |
| Anchor count on chain (via `schemaHash == EXTERNAL_TIME_ANCHOR`) | equals scheduler counter |
| Data event count on chain | ≥ 30 (10 initial + 20 during the wait) |
| Chain integrity | every event's `parentHash` linked correctly across the full mixed stream |
| Each anchor's payload | decodes via `ExternalTimeAnchorCodec`, `tsaIdentity == "MockTSA"`, non-empty RFC 3161 token, 32-byte anchored chain hash, positive anchored HLC |

## v0.1.0 limitations documented

What this scenario does NOT validate:
- TSA certificate-chain validation back to a trust root (verifier
  treats valid TSP token as authentic; F-15-PARTIAL framework; lands
  per customer signal in v0.1.x).
- Per-producer cadence (cadence is per-Store-instance in v0.1.0).
- Anchor-on-segment-boundary mode (current implementation is
  fixed-cadence per D50.8).
- Real-TSA endpoint integration (FreeTSA, DigiCert) — `MockTsaServer`
  is the test surface; real endpoints are operator runtime config.

## Run

```bash
./run.sh
```

The scenario invokes `mvn -Dtest=AnchorRuntimeE2ETest test` inside
`onde-store`. Total wall-clock ~25s including Maven startup; the
actual scheduler exercise is ~13s. Acceptable for a Stage C gate;
not for per-commit CI.
