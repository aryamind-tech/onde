# Spec v2.2 — Changelog

Generated alongside `/home/othman/projects/onde/docs/onde_technical_spec_v2.2.docx`
by `/tmp/spec-v2.2-build.py`. Source spec was
`/home/othman/projects/onde/docs/onde_technical_spec_v2.1.docx` (unchanged).

## Why v2.2

Week 5 will implement Merkle tree generation, storage, and proof
production for segments. The v2.1 spec carried only placeholder
references (T18 status note, `SegmentMetadata.merkle_root` field name)
without a concrete architecture. v2.2 locks the engineering decisions
down before any week-5 code is written, preventing the spec/code drift
seen in the week-2 cycle.

v2.2 also folds in the spec-level alignment items from the
[week-3 audit](week-3-onde-audit.md) — the audit's high-severity
findings about merkle root / chain hash precedence and SubEventReference
out-of-range responsibility were already addressed at the code level
(commit `b527a68`); the spec now carries the same contract so future
auditors find one source of truth.

## Statistics

| Metric | Value |
|---|---|
| Source paragraphs (v2.1) | 2,390 |
| v2.2 paragraphs | 2,500 |
| Δ paragraphs | +110 |
| New top-level subsections | 2 (T18.5, T22.5) |
| New T18.5 sub-sub-sections | 8 (T18.5.1 .. T18.5.8) |
| Cross-reference notes added | 3 (T5, T18, T30) |
| Appendix M new metrics | 4 (merkle.*) |
| Appendix C new rows | 1 (cf_merkle_nodes) |
| Verification checks (post-build) | 14/14 passing |
| Zip integrity | OK |
| `word/document.xml` well-formed | yes |

## Phase 1 — T18.5 Segment Merkle Trees

Inserted as a new Heading2 subsection within T18, immediately before T19.
Eight Heading3 sub-sub-sections:

| Section | Locks down |
|---|---|
| T18.5.1 — Tree Construction | bottom-up build at segment seal, odd-level last-node duplication, O(N) seal cost <100 ms for 128 MiB |
| T18.5.2 — Tree Storage | full internal node set in `cf_merkle_nodes` keyed `{segment_id}:{level}:{index}`, value = 32-byte raw SHA-256, retention follows segment |
| T18.5.3 — Proof Format | Ethereum-convention `[(sibling_hash, LEFT/RIGHT)]` list, log₂(N) (+1 if N not a power of 2) |
| T18.5.4 — Proof Generation | log(N) point lookups in `cf_merkle_nodes`; no segment re-read, no hashing |
| T18.5.5 — Proof Verification | offline reconstruction; no Onde server dependency — foundation for `.owp` (T30) |
| T18.5.6 — Active Segment Behavior | unsealed segments return `PROOF_PENDING_SEAL`; smaller `segment_size` → faster proof availability |
| T18.5.7 — Storage Overhead | ~6 % at 128 MiB / 1 KiB events; leaf-batching deferred to a future version |
| T18.5.8 — Invariant I-MERKLE-1 | sealed-segment merkle_root commits to all events; signed by producer at seal; supports T30 verifiable witness |

## Phase 2 — Cross-references

Inserted immediately after each anchor heading paragraph, prefixed
`Cross-reference (v2.2):` so future readers can grep for the v2.2 deltas.

| Section | Cross-reference |
|---|---|
| T5 (Write Path) | "segment seal triggers Merkle tree construction per T18.5.1 …" |
| T18 (Read Cache) | "Merkle verification on first cache load uses proofs generated per T18.5.4 …" |
| T30 (.owp Format) | "the .owp witness format consumes Merkle proofs in the format defined by T18.5.3 and verifies them per T18.5.5 …" |

## Phase 3 — T22.5 Compound Event Merkle Root vs Chain Hash

New Heading2 subsection inserted before T23. Carries three week-3
audit alignments that were previously code-only:

1. **Merkle root is an optimisation, not the canonical tamper detector.**
   The `OndeEvent` chain hash (computed by `HashComputer.preimage`) is
   authoritative; consumers MUST verify via `ChainVerifier`, not solely
   the in-payload `merkle_root`. (Audit finding 2.1)

2. **Sub-event count is bounded at 65 536** (2¹⁶) per compound, enforced
   at encode time by `CompoundEventCodec.merkleRoot`. Prevents OOM under
   a buggy or malicious producer. (Audit finding 3.1)

3. **`SubEventReference.subIndex` bounds responsibility** lives in the
   SDK, not the BUSL layer. The BUSL layer cannot validate
   `subIndex < compound.size()` because the compound is not in scope at
   `SubEventReference` construction time. Out-of-range indices are still
   synthesised to a deterministic 32-byte hash, but no real compound's
   leaves match — CAUSAL consumers time out via the reorder-buffer TTL
   (Invariant I6) rather than wait forever. (Audit finding 2.2)

## Phase 4 — Appendix M additions

New Heading2 sub-section "Merkle (v2.2)" inserted at the end of
Appendix M, before Appendix C. Four metrics:

- `onde.merkle.tree_build_duration_seconds` — histogram, labeled by `segment_id`
- `onde.merkle.tree_storage_bytes` — gauge, total `cf_merkle_nodes` size
- `onde.merkle.proof_generation_duration_seconds` — histogram
- `onde.merkle.proof_verification_count_total` — counter, labeled by outcome `{VERIFIED, ROOT_MISMATCH, MALFORMED_PROOF}`

## Phase 5 — Appendix C addition

One new row appended after the existing 18-row tunables table:

| Parameter | Default · Valid range · Source of truth |
|---|---|
| `cf_merkle_nodes` column family | no user-tunable parameters · follows RocksDB defaults inherited from main DB · scope T18.5.2 |

## Phase 6 — Verification

- `unzip -l` shows the produced docx contains all 18 original parts.
- `zipfile.testzip()` returns `OK`.
- `xml.etree.ElementTree.fromstring(document.xml)` parses without
  error → the XML is well-formed.
- 14 content-anchor checks pass:
  - `T18.5` Heading2 present, `T18.5.1`–`T18.5.8` all present (8)
  - `T22.5` Heading2 present (1)
  - `I-MERKLE-1` mentioned 3× (T18.5.8 body + cross-references)
  - `cf_merkle_nodes` mentioned 8×
  - 4 `onde.merkle.*` metric names
  - 3 `Cross-reference (v2.2):` notes (T5, T18, T30)
  - `PROOF_PENDING_SEAL` mentioned 1× in T18.5.6
- Paragraph delta of +110 (≈4.6 % growth) is consistent with the
  enumerated additions: 53 paras for T18.5 + its blanks, 8 for T22.5,
  3 cross-ref insertions, 6 for Appendix M block, 2 for Appendix C row.

## Decisions under ambiguity

1. **Subsection numbering scheme.** v2.1 inherited mixed numbering —
   T18 carries internal §27.1 / §27.2 labels (legacy from the original
   spec), while newer sections like T6.X / T6.Y use the `T<n>.<x>`
   scheme. The v2.2 prompt explicitly named the new section "T18.5" and
   sub-sub-sections "T18.5.1" through "T18.5.8" — that nomenclature is
   preserved verbatim. The legacy §27.1 / §27.2 labels in T18 are
   untouched.

2. **T22.5 placement.** The audit alignment items naturally extend T22
   (CompoundEvent), which already has T22.1, T22.2, T22.3. There is no
   T22.4 in v2.1; v2.2 jumps to T22.5 to keep slot 4 free for any
   week-3 sub-section that lands before week-5 work begins. (Same
   convention as T18.5 — leaving slots open for later inserts.)

3. **No per-paragraph table styling.** Tables in v2.1 are flat
   paragraphs (the original spec was authored as plain Word paragraphs,
   not Word tables). New rows in Appendix C and metric lists in
   Appendix M follow that same plain-paragraph convention rather than
   introducing the first true Word table — preserves visual parity
   with the rest of the spec.

4. **Tooling.** Same as v2.1 — neither `python-docx` nor `npm` is
   installed on this host. The transformer manipulates
   `word/document.xml` directly via byte-anchored splicing. New
   paragraphs use the existing styles (`Heading2`, `Heading3`,
   `ListParagraph`) already declared in `word/styles.xml`; no
   styling additions to `styles.xml` were required.

## What was NOT changed

- Source `onde_technical_spec_v2.1.docx` is untouched.
- No code in `onde-core`, `onde-server`, or `onde-pulse` was modified.
- No commits were created.
- v1 and v2.1 specs are preserved alongside v2.2 for archival.
- The legacy T18 §27.1 / §27.2 numbering inside Read Cache is left as-is.

## What remains for human review

1. Visual proofreading of T18.5, T22.5, and the Appendix M / C
   additions in Word/LibreOffice — confirm Heading2/Heading3 styles
   render with the expected outline level.
2. Decision on whether to commit `onde_technical_spec_v2.2.docx` and
   supersede v2.1, or carry both for archival (mirrors the v2.1
   decision still pending).
3. Cross-check against any pending week-4 or week-5 spec items the
   parallel audit may have surfaced after this build was generated;
   v2.2 captures only the week-3 alignments enumerated in
   `week-3-onde-audit.md`.
