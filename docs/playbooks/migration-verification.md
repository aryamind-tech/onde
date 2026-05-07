# Migration Verification Deployment Playbook

How to use Onde modules to verify a system migration is complete and
faithful.

## Use case

You're migrating data from system A (legacy, on-prem) to system B
(cloud, modern). You need cryptographic evidence that:

- Every event in A made it to B (completeness).
- Events weren't transformed in transit (integrity).
- Time-window endpoints align (no late-arrival surprise).

The deliverable is an audit-committee-ready evidence package: a stack
of dated `.owp` files from both sides + a daily `comparison-report.json`
attesting equivalence + a final consolidated proof package signed off
at migration cutover.

## Architecture

```
[Source System] ──→ [Witness instance 1] ──→ source-{date}.owp ──┐
                                                                 │
                                                       ┌─────────┴───→ [onde compare] ──→ comparison-report-{date}.json
                                                       │
[Target System] ──→ [Witness instance 2] ──→ target-{date}.owp ──┘
```

Both Witness instances run continuously over the migration window,
emitting daily proofs. The comparison runs offline against the two
files; it requires no infrastructure beyond the `onde-cli` binary
(or `onde-verify-wasm` for browser-side double-checks).

## Setup

1. **Deploy Witness instance 1** against the source system, using the
   adapter flavor that matches the source's event interface
   (`aryamind/onde-witness:0.1.0-kafka` for Kafka, `…-postgres-cdc`
   for Postgres, etc. per `SPEC_DECISIONS.md` D25).
2. **Deploy Witness instance 2** against the target system, same drill.
   The two Witness deployments are independent; they share no
   cryptographic material — each signs with its own producer key.
3. **Configure daily emission.** Both Witness instances emit
   `.owp` for the prior 24 hours (UTC midnight to UTC midnight).
4. **Run daily comparison.**

   ```bash
   onde compare \
     --source /var/witness-source/source-2026-05-01.owp \
     --target /var/witness-target/target-2026-05-01.owp \
     --report  /var/migration-evidence/comparison-2026-05-01.json
   ```

   The CLI exits `0` if the comparison reports `EQUIVALENT`, `1` for
   any non-equivalent outcome (`SOURCE_HAS_MORE`, `TARGET_HAS_MORE`,
   `EVENTS_DIFFER`, `ORDERING_VIOLATED`, `INTEGRITY_FAILED`,
   `MULTIPLE_ISSUES`).

5. **Audit auditing.** The comparison report itself is JSON — auditors
   can re-run `onde compare` against the two `.owp` files independently
   to reproduce the verdict, or use `onde-verify-wasm` (drop the
   `.owp` files into a browser tab, see green/red).

## What the v1 comparison checks

Per `SPEC_DECISIONS.md` D30 the v1 schema does not transport individual
events — it transports Merkle roots and aggregates. The comparison
therefore checks:

- `subject.event_count` source vs target.
- `subject.to_hash` (the Merkle root) source vs target.
- `subject.{from_hlc, to_hlc}` time window alignment.
- `OwpVerifier` on each side (cryptographic integrity).

Two Merkle roots that agree imply byte-for-byte agreement on every
event in the proof — that's the property a Merkle commitment buys
you. Disagreement attributes to which dimension caught it: count,
content, or window.

Per-event drill-down (which specific event in the source did NOT
make it to the target) ships in v2 once the schema variant carrying
leaves lands. For v1 the daily diff is sufficient because the
Witness instances themselves can dump the underlying events on
demand for forensic analysis.

## Sales motion

**Customer pain.** Auditor / board / regulator needs cryptographic
proof a migration was clean. "Trust me, we ran a script and counts
matched" is not evidence.

**Pricing.** Project-based engagement, €50–200K depending on:

- Migration scale (event volume).
- Duration (3-month migration vs 18-month migration).
- Number of source systems.
- Compliance requirements (SOC 2 evidence, ISO 27001 evidence,
  regulator-specific deliverables).

**Deliverables.**

- Two Witness deployments (commercial, BUSL 1.1).
- Daily verification reports for the migration window.
- Final consolidated proof package for audit committee.
- Sign-off documentation.
- Onsite or remote support during the cutover window.

**License composition.**

- Witness deployments: BUSL 1.1 (commercial) — the
  `aryamind/onde-witness:{version}-{flavor}` images.
- `onde-verify` with comparison module: Apache 2.0 (open source) —
  auditors run this themselves; we charge for the Witness
  deployments, not the verification.
- `onde-verify-wasm` browser verifier: Apache 2.0 — auditors who
  want to spot-check `.owp` files can do so without installing
  anything (drop into `verify.onde.io`).

## Failure modes & response

| Comparison outcome | Likely cause | Operator response |
|---|---|---|
| `EQUIVALENT` | Migration is faithful for that day. | File the report; no action. |
| `SOURCE_HAS_MORE` | Target Witness is behind, or events were lost. | Verify Witness 2's adapter is healthy; if healthy, audit the migration tool. |
| `TARGET_HAS_MORE` | Target system received events not present in source — typically late-arrival or test data leaked into prod. | Investigate target's event source for unexpected writers. |
| `EVENTS_DIFFER` | Counts match but Merkle roots disagree → events were transformed in transit (intentionally or not). | If transformation is intentional (e.g. ID remapping), the migration is not a 1-to-1 copy and a different verification model is needed. |
| `ORDERING_VIOLATED` | Time windows do not align. | Either Witness misconfigured or one side runs ahead/behind. Check Witness clocks. |
| `INTEGRITY_FAILED` | One of the `.owp` files is tampered or corrupt. | Re-fetch from the originating Witness instance; investigate the file-handling pipeline. |
| `MULTIPLE_ISSUES` | More than one category fired. | Read the per-category detail in the JSON report; address each in turn. |

## Cutover sign-off

At migration cutover, the consolidated package contains:

1. The full set of daily `.owp` files from both sides.
2. The full set of daily `comparison-report.json` files.
3. A summary document signed by the migration owner: per-day
   `EQUIVALENT` outcome, total event volume, time-window coverage.
4. The producer public keys for both Witness instances.
5. (Optional) An auditor's independent re-verification using the
   open-source verifier — the reproducible part of the proof package.

The signed-off package goes to the audit committee. If a regulator
later challenges the migration, the package is self-contained
evidence — the regulator can re-verify with no help from us.

## Operational notes

- **Time alignment.** Both Witness instances should emit `.owp` over
  identical UTC windows. A drift of even 1 minute will make
  `subject.{from_hlc, to_hlc}` disagree and the comparison will report
  `ORDERING_VIOLATED` even though the events are identical. Use NTP.
- **Schema alignment.** Both Witness instances should observe the
  same producer schema. If schemas diverge (e.g. target system uses
  v3 of the order schema while source still uses v2), event hashes
  will differ and the comparison will report `EVENTS_DIFFER`. This
  is correct — divergent schemas mean the events are not byte-for-byte
  identical.
- **Comparison frequency.** Daily is the default; for high-stakes
  migrations consider hourly. The `onde compare` cost is O(1) per
  comparison regardless of event volume (the v1 algorithm reads two
  ~600-byte protobuf messages and compares a handful of fields).
- **Storage.** A year of daily `.owp` files for one Witness deployment
  is on the order of 300 KB raw. Storage cost is negligible.

## Related documentation

- `OWP_SPECIFICATION.md` (in `onde-verify`) — `.owp` file format.
- `SPEC_DECISIONS.md` D25 — Witness distribution model (Option B,
  per-adapter Docker images).
- `SPEC_DECISIONS.md` D30 — comparison granularity decision and v2
  path.
- `onde-verify/README.md` — library API for the comparison engine.
