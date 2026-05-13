# Point-in-Time Forensic Replay

For audit scenarios where you need to verify the state of evidence as
of a specific moment in time, Onde supports HLC-range queries that
replay the chain up to a target point. The chain itself is immutable;
replay reads back the events that occurred within a hybrid-logical-
clock window and re-runs the same verification pipeline that produced
them originally.

## When to use this

- Forensic investigation: "what events were on the chain between
  09:00 and 17:00 UTC on March 15, 2026?"
- Compliance audit: "show me all customer-bound transactions for the
  audit period and re-verify each one's signature + chain integrity."
- Incident reconstruction: "replay the chain to the moment before a
  reported anomaly to establish the baseline state."
- Cross-impl verification: hand the same range to three independent
  verifiers (Java, Python, WASM) and confirm byte-identical PASS
  verdicts — evidence-grade proof that the records haven't been
  altered.

## Pre-requisites

- v0.1.0 cluster running (single Store node or 3-node cluster — both
  support HLC-range queries identically).
- `onde-cli` available on a workstation with mTLS access to the
  cluster (or on a node within the cluster).
- The HLC range you want to replay. HLC values are 64-bit composite
  timestamps; the cluster's metrics expose `onde.hlc.now` and the
  chain's events embed their HLC in the standard `OndeEvent.hlc`
  field. For a wall-clock-driven scope (e.g. "between 09:00 and 17:00
  on March 15"), convert each boundary to UTC epoch microseconds and
  use that as a lower-bound HLC. The exact mapping between HLC and
  wall-clock is documented in `onde-protocol/.../time/HybridLogicalClock.java`.

## Workflow

### 1. Identify the HLC range

```bash
# Examples — convert wall-clock to HLC epoch microseconds.
# (HLC ≈ epoch_us << 16 | logical_counter; for query bounds the
# logical counter can be zeroed.)

START_HLC=$(( $(date -u -d '2026-03-15 09:00:00' +%s) * 1000000 << 16 ))
END_HLC=$(  ( $(date -u -d '2026-03-15 17:00:00' +%s) * 1000000 << 16 ))
echo "from=$START_HLC to=$END_HLC"
```

### 2. Replay the range via `onde query`

```bash
onde query \
    --data-dir=/var/onde \
    --producer=payments \
    --from=$START_HLC \
    --to=$END_HLC \
    --json > /tmp/audit-march-15.jsonl
```

> `--data-dir` is required (the producer-local index root). `--shard-id`
> is set per-node at daemon startup, not on the query CLI. To narrow a
> query by event type or schema, use `--type` / `--schema`; see
> `onde query --help` for the full option set.

The output is one event per line in JSON envelope shape (event hash,
parent hash, HLC, payload hex, signatures, additional signers if
multi-party). Read-only — the original chain is not modified.

### 3. Verify the replayed range

Export the range to an `.owp` archive (Witness-pipeline route) and run
each verifier against it:

```bash
# Java verifier (canonical, ships in onde-verify CLI)
java -jar onde-verify.jar /tmp/audit-march-15.owp
# Expect: Result: VERIFIED

# WASM verifier (drop into browser at verify.aryamind.ma)
# Expect: green badge with same event count

# Python verifier (cross-impl agreement — library API at v0.1.0;
# a python -m onde_verify CLI wrapper ships in v0.1.x. For now,
# the Python reference is exercised via the cross-impl harness
# in onde-verify-python/tools/run_cross_impl.py, which is what
# enforces three-way byte-identical PASS verdicts in CI.)
```

Three independent implementations producing byte-identical PASS
verdicts is the evidence-grade proof customers can hand to auditors:
the chain hasn't been altered and the records are reproducible from
the cryptographic primitives, independent of vendor infrastructure.

### 4. Generate evidence summary for the audit pack (recommended customer deliverable)

```bash
java -jar onde-verify.jar /tmp/audit-march-15.owp \
    --summary pdf --summary-out /tmp/audit-march-15-evidence.pdf
```

The PDF includes verifier identity, build version, verification
timestamp, chain length, signature counts, and the cryptographic
checks pass/fail breakdown — this is the primary customer-facing
artefact handed to the auditor. The plain-text verifier output in
step 3 is for developer/CI workflows; the PDF is what goes into the
audit deliverable.

## Capabilities and scope

| Capability | v0.1.0 status |
|---|---|
| HLC-range query via `onde query` | shipped |
| Read-only replay (chain unmodified) | shipped |
| Three-way cross-impl agreement (Java + Python + WASM) | shipped, 28/28 fixture corpus |
| `.owp` archive export for the replayed range | shipped (Witness-pipeline path) |
| Evidence-summary PDF + HTML | shipped (`onde-verify --summary {pdf,html}`) |
| Verifier time + location independence | shipped (LAUNCH.05.03 scenario 06: same archive bytes re-verified under +6mo clock-drift, cold-storage path, immediate — all three produce identical PASS verdicts) |
| Real-elapsed long-archive replay (years) | bounded — verifier is architecturally time-independent for v0.1.0 archives; see scenario 06 README for the limitations (TSA cert-chain validation is F-15-PARTIAL deferred). |

## Explicit out of scope for v0.1.0

- **Per-event audit annotation.** v0.1.0 does not surface a "this
  event is tagged for audit X" overlay; the chain is the audit. If
  customers need annotation overlays, that's a v0.1.x customer-
  signal-driven follow-up.
- **Replay across geographic regions.** Single-region deployment only
  per `onde-store/docs/deployment.md` (multi-region is v0.2.0+).
- **Real-time elapsed forensic replay.** Months don't actually pass
  during validation; the verifier is demonstrated time-independent
  via the LAUNCH.05.03 scenario 06 mechanism (clock-drift simulation,
  cold-storage path) rather than literal waiting.
- **TSA certificate-chain validation across cert expiry.** F-15-PARTIAL
  framework deferred this to v0.1.x customer-signal-driven. v0.1.0
  verifier bounds anchor cert validity to the TSP token's `genTime`,
  not verifier-side wall-clock — meaning aged archives verify
  cleanly without false negatives on expired TSA chains.

## How operators integrate this with audit workflows

A typical audit engagement looks like:

1. Auditor requests evidence for a specific time window.
2. Operator runs the HLC-range workflow above against the production
   cluster's chain.
3. The `.owp` export + the evidence summary PDF are handed to the
   auditor.
4. Auditor independently verifies the archive on their own
   workstation using `onde-verify` (Apache-2.0 licensed; no Onde
   infrastructure required).
5. Auditor's verdict is byte-identical to the operator's — the chain
   itself is the proof.

This is the "verify your records years later" claim in customer-
visible form: the auditor doesn't trust Onde, doesn't trust the
operator, doesn't trust anything except the cryptographic primitives
in their own verifier copy. Onde's role is producing tamper-evident
records; the audit trail outlives any vendor.

## Related documentation

- `onde-store/docs/operations.md` §1-§2 (Backup + Restore) — keeping
  archives available for long-elapsed audits
- `onde-store/docs/operations.md` §14.5 (Total cluster recovery) —
  what if the cluster itself is gone before the audit lands
- `onde-store/benchmarks/in-jvm-baseline.md` — multi-node coordination
  performance baseline (LAUNCH.06 Item 7)
- `onde/docs/test-plans/e2e/scenarios/06-long-archive-replay/` —
  E2E validation that this workflow PASSES under three replay
  conditions (immediate / clock-drift / cold-storage)
