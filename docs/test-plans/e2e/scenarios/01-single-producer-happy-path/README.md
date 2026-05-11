# Scenario 01 — Single-producer happy path

Smallest viable end-to-end. Validates the basic pipeline shape:
**Kafka producer → Witness → .owp archive → verify CLI → VERIFIED**.

## Steps

1. Bring up the per-scenario Compose stack (Kafka + Witness, project
   `onde-e2e-01`).
2. Publish 1000 deterministic JSON events to the `e2e-01-events`
   topic via Kafka's bundled `kafka-console-producer`.
3. Wait for Witness to consume + rotate. Witness is configured with
   `rotation.max_event_count: 1000`, so all 1000 events fold into
   exactly one `.owp` file under `output/`.
4. Run `onde-verify` (the open-source Apache 2.0 CLI shipped in
   `../../lib/onde-verify.jar`) against every `.owp` file. Each must
   report `Result: VERIFIED`.
5. Spot-check the per-file `Events: N` totals to confirm the verifier
   sees exactly 1000 events.
6. Write `results/<timestamp>/summary.yml` with the verdict.

## Success criteria

| Check | Acceptance |
|---|---|
| `.owp` file count | exactly 1 (rotation == event count) |
| verify CLI verdict | `Result: VERIFIED` |
| Total events across `.owp` files | exactly 1000 |
| Witness log ERROR / FATAL count | 0 |

## Failure modes to investigate

If verification fails, suspects in order of likelihood:

- **Kafka consumer offset reset.** Witness reads from `earliest`;
  confirm the consumer-group offset is honoured across the run.
- **Rotation policy off-by-one.** `max_event_count: 1000` triggers
  rotation AFTER the 1000th event lands. If the test sees 0 .owp
  files but Witness has 999 events queued, rotation is gated on a
  ≥-vs-> comparison bug.
- **Producer flush.** `kafka-console-producer` flushes on EOF; if
  the publish step exits early, some events may be lost.
- **Signing key path.** Witness expects the key at
  `/etc/onde-witness/witness.key`; the lib mount path must match.

## Run

```bash
./run.sh
```

Inspect `results/<timestamp>/` for the per-run artifacts.
