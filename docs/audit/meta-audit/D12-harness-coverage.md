---
name: Meta-Audit D12 — Cross-impl harness coverage gaps
description: What's NOT in the cross-impl verification corpus
type: audit
---

# Meta-Audit Dimension 12 — Cross-impl harness coverage gaps

## Recon performed

Time spent: ~25 min.

Commands:
- `ls onde-verify-python/tests/corpus/{valid,tampered}/` — enumerated 9 valid + 19 tampered fixtures
- Read `corpus/tampering-procedures.md` (the source-of-truth tampering catalog)
- Read `corpus/cross_impl_report.json` (28 fixtures, 28 full-agreements, 0 disagreements — the 28/28 claim)
- Read `corpus/expected.json` (per-fixture expected verdict + first-failure step)
- Counted step IDs exercised by tampering fixtures vs. step IDs in the axis-mapping
- Read `test_anchor_vectors.py` header for RFC 3161 cross-impl scope

## Shipped state

- **28 fixtures: 9 valid + 19 tampered** — all three-way agreement (Java + Python + WASM, except RFC 3161 which is Java + Python only).
- **Tampering corpus covers 8 distinct step IDs** out of 16 documented step IDs in the verifier pipeline:
  - Covered: `01_MAGIC_BYTES`, `02_CBOR_HEADER_PARSE`, `03_HEADER_FIELD_SET`, `04_PAYLOAD_LENGTH`, `05_PAYLOAD_HASH`, `08_PRODUCER_FINGERPRINT`, `14_SUBJECT_ENDPOINTS`, `16_SIGNATURE_VERIFY`.
  - NOT covered by tampering fixtures: `06_PROTOBUF_PARSE`, `07_VERSION`, `09_TRUST` (axis is null per cross_impl_report.json), `10_SCHEMA_HASHES`, `11_CHAIN_ALGORITHM`, `12_ANCHOR_PATH_COUNTS`, `13_MERKLE_RECONSTRUCT_*`, `15_SIGNATURE_RECONSTRUCT`.
- **T10 is missing** from the tampering procedures (numbering jumps T09 → T11).
- **Anchor-vector conformance** is exercised separately (`test_anchor_vectors.py`, Java + Python; WASM skipped because v0.1 doesn't ship RFC 3161).

## Gaps surfaced

### Gap 12.1: 8 of 16 verifier-pipeline step IDs have no tampering fixture

**Location:** `corpus/cross_impl_report.json` axis-mapping vs. tampering-procedures.md fixture inventory.

Specifically uncovered:
- `06_PROTOBUF_PARSE` — what happens when the protobuf payload is structurally invalid but passes the SHA-256 + length checks? (Today: the verifier would fail at step 6 but no fixture proves this.)
- `07_VERSION` — what happens when the .owp claims a future version (v2 in a v1-only verifier)?
- `09_TRUST` — verifier's trust-store rejection path is untested in the harness. (axis_mapping has `09_TRUST: null` — the test field is dead.)
- `10_SCHEMA_HASHES` — schema_hash spoofing (payload claims schema X but bytes are schema Y).
- `11_CHAIN_ALGORITHM` — T11 fixture exists (`chain-algorithm-wrong`) but surfaces at step 3 due to header.alg shadowing the chain.algorithm check. The post-step-3 chain.algorithm check is unexercised.
- `12_ANCHOR_PATH_COUNTS` — anchor path count mismatch.
- `13_MERKLE_RECONSTRUCT_*` — Merkle path inclusion proof manipulation (alter a sibling hash, reorder leaves).
- `15_SIGNATURE_RECONSTRUCT` — signature canonicalization mismatch (the data-to-be-signed differs from the signed-bytes).

**Severity:** **Medium.** The 28/28 three-way agreement claim is correct for the fixtures included, but the unexercised steps could harbor cross-impl disagreement that would not be caught. A bug where, say, Java's `06_PROTOBUF_PARSE` accepts a malformed message that Python's rejects (or vice versa) would not surface until a customer hands a real malformed file to two verifiers.

**Customer-impact:** Forensic-audit scenario: customer's auditor uses one verifier, opposing counsel uses another. Disagreement on a specific tampering modality that isn't in the corpus = lost trust in the cross-impl agreement claim.

**Effort to close:**
- A (4-8h): Add fixtures for the 8 uncovered step IDs. Each is ~30 min: produce the malformed .owp, document the expected first-failure step in expected.json, run cross-impl harness to confirm three-way agreement.
- B (2-3h): Add fixtures for the 4 highest-value step IDs (06, 10, 13, 15 — these are the most "interesting" tampering vectors). Defer 07, 09, 11, 12.

**Proposed disposition:**
- Option 1 (close, A): The right shape. Half-day budget; strengthens the "28/28 → 36/36" three-way agreement claim materially.
- Option 2 (close, B): Realistic v0.1.0 minimum; covers the high-value-tampering classes.
- Option 3 (defer-with-framing): Acceptable; document the uncovered axes in tampering-procedures.md as "axes not yet exercised; v0.1.x will close."

---

### Gap 12.2: No replay-attack fixture (same valid event appended twice)

**Location:** No fixture in `corpus/`.

**Reality:** A real attack: an attacker captures a valid signed event and re-appends it to a different chain (or the same chain at a different sequence). The verifier should detect this via either (a) sequence-number monotonicity or (b) deduplication of event hashes. Whether the v0.1.0 verifier actually catches this is unknown — no fixture exercises it.

**Severity:** **Medium.** Replay is one of the canonical attack modes for chain systems. Per the wedge identity (evidence-grade), the customer expects "duplicate event detection" out of the box.

**Customer-impact:** Forensic auditor asking "what if someone duplicates an event?" — Aryamind today demos by reasoning about CAS dedup column family, not by showing a passing fixture.

**Effort to close:**
- A (1-2h): Create a multi-event valid corpus fixture (`V10-replay-baseline.owp`), then a tampered variant (`T21-event-duplicate.owp`) that appends an identical-hash event. Document expected verdict.

**Proposed disposition:**
- Option 1 (close, A): Recommended. 1-2h budget; demonstrably exercises the dedup invariant.
- Option 2 (defer): Acceptable but a known auditor question.
- Option 3 (document only): Acceptable.

---

### Gap 12.3: No timestamp-manipulation-within-valid-HLC-range fixture

**Location:** No fixture.

**Reality:** A subtle attack: an attacker (or producer with a buggy clock) emits an event with an HLC value that's monotonically valid but semantically misleading (e.g., HLC says "this happened at 09:00" but the wall-clock-truth was "10:00"). The chain integrity holds (HLC is monotonic), but the time-anchor doesn't help — TSA tokens cover the chain's HLC, not the wall-clock truth of the event's content.

This is an architectural acceptance, not necessarily a tampering modality the verifier should catch. But the harness should have a fixture demonstrating "here's what an HLC-tampering case looks like; the verifier verifies the chain is consistent, but Aryamind disclaims wall-clock truth-of-content."

**Severity:** **Low.** Conceptual/disclosure gap more than a verifier-bug gap.

**Effort to close:**
- A (1h): Add a `V11-hlc-shifted.owp` fixture demonstrating the "chain verifies but HLC is wall-clock-misleading" case. Document in `forensic-replay.md` what the verifier's HLC verdict means and doesn't mean.

**Proposed disposition:**
- Option 1 (close, A): Demonstrates the (well-known) HLC-vs-wall-clock-truth boundary explicitly.
- Option 2 (defer): Acceptable.
- Option 3 (document only): Add a note in forensic-replay.md without fixture; cheaper.

---

### Gap 12.4: T10 is missing from the numbering — backfill or intentional gap?

**Location:** `corpus/tampering-procedures.md` jumps from T09 to T11. No T10 in tampered/ directory.

**Severity:** **Low.** Likely just a numbering gap from refactoring. But future fixtures might collide if a contributor assumes T10 is reserved vs. available.

**Effort to close:**
- A (5 min): Either backfill T10 with a planned fixture or document the gap in tampering-procedures.md ("T10 reserved; was [reason] during 09.06 development").

**Proposed disposition:**
- Option 1 (close, A): Trivial.
- Option 2 (defer): Acceptable.

---

### Gap 12.5: No multi-party (D49) tampering fixture

**Location:** `MultiPartyEventSigner` / `MultiPartySignedEvent` exist (D49), but no fixture exercises a "threshold-signature failure" scenario (e.g., a non-quorum subset of signers).

**Severity:** **Low-Medium.** Multi-party signing exists in code but its verification path isn't in the cross-impl harness. The wedge identity includes "evidence-grade" — multi-party-witnessed events are a key value-add for that wedge, and the harness should demonstrate they fail-closed correctly.

**Effort to close:**
- A (2-3h): Add a valid `V12-multiparty-2of3.owp` + tampered `T22-multiparty-1of3-quorum-fail.owp`. Requires producing the multi-party fixtures via the D49 signing path.

**Proposed disposition:**
- Option 1 (close, A): Bundles with Gap 12.1 in a "corpus expansion" closeout.
- Option 2 (defer): Acceptable.
- Option 3 (document only): N/A.

## Dimensions not audited within D12

Within 25-min budget: did NOT inspect:
- Anchor-vector tampering (RFC 3161 token tampering) — the anchor-vector tests are present (`test_anchor_vectors.py`) but coverage of malformed TSA tokens isn't enumerated here
- Key-compromise-window-overlap fixtures (D33 / KeyCompromiseRegistry) — D33 is documented as "producer-side; chain integrity is unaffected" — verifier behavior on a chain that spans a compromise window isn't fixture-tested
- Witness-signature-replacement-with-different-valid-witness — non-trivial fixture (requires re-signing with a different valid Witness identity)

## Summary

D12 surfaces **1 Medium gap (12.1 — 8 of 16 verifier step IDs unexercised)**, **1 Medium gap (12.2 — no replay-attack fixture)**, **1 Low-Medium gap (12.5 — no multi-party tampering fixture)**, and **2 Low gaps (12.3 HLC-truth-of-content, 12.4 T10-numbering)**.

The 28/28 three-way-agreement claim is correct as stated but should be qualified: "28 fixtures cover 8 of 16 verifier step IDs; tampering corpus expansion is roadmap." A simple half-day budget could lift this to ~36/36 covering 16/16 step IDs — meaningfully strengthens the evidence-grade wedge.

Notable positive observation: the per-fixture `first_failure_step` + `attribution` discipline (per OWP §7's deterministic-output guarantee) is exemplary. Every fixture documents the EXACT step ID where the verifier should fail, not just "should fail." This is the right primitive for cross-impl conformance and is exactly what an auditor would ask for.
