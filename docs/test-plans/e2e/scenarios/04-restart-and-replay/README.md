# Scenario 04 — Restart and replay

Validates Witness behaviour across an ungraceful restart. This is the
**pipeline-shape F-7 deferral validation** — the soak `scenario 02`
covers the per-segment recovery time; this one covers cross-restart
chain continuity at the Witness level.

## Steps

1. Bring up Compose stack (project `onde-e2e-04`).
2. Publish 500 events. With `max_event_count: 100`, Witness rotates
   5 `.owp` files (events 1–500) to disk before any restart hits.
3. **SIGKILL the Witness container** via
   `docker compose kill -s KILL witness`.
4. Restart the Witness container; same config, same data dir.
   Witness re-attaches its Kafka consumer group and resumes from
   the last committed offset.
5. Publish 500 more events. Witness rotates 5 more `.owp` files
   (events 501–1000) — total of 10.
6. Verify every `.owp` file with the CLI. Each must PASS.
7. Sum `Events covered: N` across all files. Must equal exactly
   **1000** — any duplicate event would push the sum above 1000;
   any lost event would push it below.

## Success criteria

| Check | Acceptance |
|---|---|
| `.owp` file count | exactly 10 (5 pre-restart + 5 post-restart) |
| Per-file verify verdict | every file `Result: VERIFIED` |
| Total events across files | exactly 1000 (no duplicates, no gaps) |
| Witness log post-restart | "Witness server starting" line appears twice (one per JVM lifetime) |

## What this proves

- Witness's Kafka consumer-group offset semantics survive an
  ungraceful exit: events committed-to-Kafka-but-not-to-disk get
  re-consumed; events already written to a rotated `.owp` file stay
  on disk and are NOT duplicated.
- Chain continuity holds across the restart — there is no
  "phantom event" or missing-event window.

## Failure modes to investigate

- **Total events > 1000** → duplicate events. Witness is committing
  Kafka offsets before flushing to disk. Real bug.
- **Total events < 1000** → lost events. Witness is committing
  Kafka offsets too early (before the events durably land in the
  rotated `.owp` file). Real bug.
- **Per-file verify FAIL after restart** → integrity bug in restart
  recovery. Real bug.
- **.owp file count != 10** → rotation count is off; investigate
  whether the pre-restart half had partial rotation.

## Run

```bash
./run.sh
```
