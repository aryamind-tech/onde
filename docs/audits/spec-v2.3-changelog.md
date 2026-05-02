# Spec v2.3 — Changelog

Generated alongside `/home/othman/projects/onde/docs/onde_technical_spec_v2.3.docx`
by `/tmp/spec-v2.3-build.py`.

## Versioning note

The originating prompt was titled "Spec v2.2 — Modular Architecture with
Onde Verify and Onde Witness Separated" and instructed building from
v2.1. The user redirected mid-execution: build from the existing v2.2
(which carries the week-3/Merkle work — T18.5, T22.5, Appendix M
additions) and emit a new v2.3, so the Merkle work and the modular-
architecture work both ship.

Source of truth: `onde_technical_spec_v2.2.docx` (untouched).
Output: `onde_technical_spec_v2.3.docx`.

## Why v2.3

Separates **Onde Verify** (v1 launch — embeddable verification library,
Apache 2.0) from **Onde Witness** (post-v1 roadmap — proof generation
service for external sources, Apache 2.0). Establishes the full modular
architecture: Onde Store, Onde Verify, Onde Witness, Onde Connect, Onde
Contracts, onde-sdk-java, onde-cli. Adds the Event Ingestion Model
(Native vs External), Guarantee Scope, Deployment Models, and a
module-to-repository mapping. Annotates existing technical sections with
module ownership.

Technical content of weeks 1–4 is preserved verbatim. The Merkle
additions from v2.2 (T18.5, T22.5, Appendix M, Appendix C row) are
preserved verbatim.

## Statistics

| Metric | Value |
|---|---|
| Source paragraphs (v2.2) | 2,500 |
| v2.3 paragraphs | 2,615 |
| Δ paragraphs | +115 |
| New top-level sections (body) | 3 (Event Ingestion Model, Guarantee Scope, Deployment Models) |
| New appendix | 1 (Onde Modular Architecture, end of spec) |
| New T5 subsection | 1 (Write Targets) |
| New T30 subsection | 1 (Public Protocol Framing) |
| Module-ownership annotations added | 10 sections × 2 lines = 20 paragraphs |
| Verification checks (post-build) | 16/16 passing |
| Zip integrity | OK |
| `word/document.xml` well-formed | yes (passes `xml.etree.ElementTree.fromstring`) |

## Phase 1 — New top-level sections after T5 (before T6)

Three new Heading1 sections inserted as a contiguous block immediately
before `T6. Replication`:

1. **Event Ingestion Model.** Defines Native Mode (OndeProducer SDK,
   current default) and External Mode (Onde Witness from external
   sources). States the strategic foundation: "Onde does not require
   control over the event source to provide verifiability." Notes that
   External Mode requires Onde Witness which is post-v1 — v1 customers
   must use Native Mode.

2. **Guarantee Scope.** Documents which guarantees apply where:
   strongest under Native Mode + Onde Store + min_replicas≥2 + all
   operational guards (cites I1, I2, I3, I4, I5, I6, I-3N-1, I-3N-2,
   I-AS-1..4); weaker under External Mode (post-v1); Verification-only
   deployment provides cryptographic but not durability guarantees;
   cross-region uses bounded-async per T6 §11.2.

3. **Deployment Models.** Three models — Full Onde Deployment (v1),
   Proof Augmentation Deployment (post-v1), Verification-Only
   Deployment (v1). Each lists modules required and status. Note that
   the three can coexist within a single customer environment.

## Phase 2 — Modifications to existing sections

### Phase 2.1 — T5 Write Targets subsection

New Heading2 subsection "Write Targets (v2.3)" inserted at the start of
T5 (immediately after the T5 heading + module annotation, before the
existing v2.2 Merkle cross-reference). Defines the abstract WriteSink
interface and three implementations:

- OndeStoreSink (current default, full chain semantics)
- WitnessSink (post-v1, requires Onde Witness)
- DetachedSink (signed events without persistent storage)

States that the rest of T5 describes OndeStoreSink behavior; other
sinks may provide weaker guarantees per Guarantee Scope.

### Phase 2.2 — .owp public protocol framing

New Heading2 subsection "Public Protocol Framing (v2.3)" inserted at
the start of T30 (`The .owp Format — Complete Protobuf3 Specification`).
Frames .owp as a public protocol rather than internal serialization
format, with four properties: self-contained verification,
cryptographically complete, portable, versioned. References the future
`OWP_SPECIFICATION.md` (week 5).

The original v2.2 T30 protobuf specification is preserved verbatim
following the new framing.

## Phase 3 — Module annotations

For each section listed in the prompt, two italic paragraphs added
immediately after the heading: `Module: <name>` and
`Applies to: <deployment model>`.

| Section | Annotation |
|---|---|
| T5 (Write Path) | Onde Store · Full Onde Deployment |
| T6 (Replication) | Onde Store · Full Onde Deployment |
| T6.X (Multi-Backup Active Replication) | Onde Store · Full Onde Deployment |
| T6.Y (Operational Guards) | Onde Store · Full Onde Deployment |
| T7 (Global Snapshot, deferred) | Onde Store (deferred) · Full Onde Deployment |
| T8 (Consumer Read Path) | Onde Store · Full Onde Deployment |
| T18 (Read Cache and Write Throttle) | Onde Store · Full Onde Deployment |
| T28 (Security Model) | cross-cutting (applies across all modules) · all deployment models |
| T29 (etcd Coordination) | Onde Store · Full Onde Deployment |
| T34 (Reference Architecture) | Onde Store · Full Onde Deployment |

Note: the prompt-listed T6.X anchor and T6.Y anchor were both already
introduced in v2.1 and the annotations were placed immediately after
each of those Heading2 starts.

## Phase 4 — Onde Modular Architecture appendix

New Heading1 appendix inserted at the very end of the spec (after
Appendix C — Configuration Defaults), titled `Onde Modular
Architecture`. Contains:

- Overview paragraphs and the strategic statement: "Onde does not
  require replacement of existing systems to deliver value."
- Module entries (Onde Store · Onde Verify · Onde Witness · Onde
  Connect · Onde Contracts) with repository, license, and status.
- Supporting libraries (onde-sdk-java, onde-cli).
- Composition Examples (sub-heading) — five customer scenarios
  spanning verify-only, store-only, connect-enabled B2B, full v1, and
  post-v1 Witness adoption.
- Module-to-Repository Mapping (sub-heading) — 7-row mapping table
  rendered as bullet rows (matches the v2.1/v2.2 plain-paragraph
  convention; no Word tables introduced).
- Closing paragraph on BUSL ↔ Apache 2.0 separation.

End-placement rationale (per the prompt): the spec opens with technical
depth; modular framing builds on it. Readers reach the appendix already
grounded in T1–T34.

## Phase 5 — Verification

- `zipfile.testzip()` returns OK.
- `xml.etree.ElementTree.fromstring(document.xml)` parses cleanly →
  the produced XML is well-formed.
- 16 content-anchor checks pass (see build script output).
- "onde-proof" terminology count in the document: 0 (deprecated term
  is not introduced anywhere new).
- "Onde Verify" appears 8 times; "Onde Witness" appears 41 times.
  They are distinguished consistently — the only paragraph that names
  both is the .owp framing paragraph that explicitly contrasts them
  ("MUST NOT require Onde Store, Onde Witness, or any running
  infrastructure — it requires only the Onde Verify library"), which
  is contrast, not conflation.

## Decisions under ambiguity

See `SPEC_DECISIONS.md` (sibling file) for:

1. Source-of-truth redirection: the prompt named v2.1 as source and
   v2.2 as output, but the user redirected mid-execution to base on
   v2.2 (preserving the Merkle work) and emit v2.3.
2. Appendix-placement target: the prompt said "at the END of the
   spec." Landed after `Appendix C — Configuration Defaults`.
3. v2.2 ↔ v2.3 phrasing: text snippets that referred to "(new in
   v2.2)" in the prompt were rewritten as "(new in v2.3)" so the
   document is self-consistent with its own version label.
4. Inline subsection naming for Phase 2.1 / 2.2: rendered as `Write
   Targets (v2.3)` and `Public Protocol Framing (v2.3)` so future
   readers can grep for the v2.3 deltas — same convention as the v2.2
   `Cross-reference (v2.2):` markers.
5. Same OOXML transformer approach as v2.1 / v2.2 (raw
   `word/document.xml` splicing, no python-docx). New paragraphs use
   `Heading1` / `Heading2` / `Heading3` styles already declared in
   `word/styles.xml`; no styling additions to `styles.xml` were
   required.

## What was NOT changed

- `onde_technical_spec_v2.1.docx` is untouched.
- `onde_technical_spec_v2.2.docx` is untouched.
- No code in `onde-core`, `onde-server`, `onde-pulse`, or any sibling
  repo was modified.
- No commits were created.
- No technical content of existing sections was rewritten — Phase 3
  added annotations only; Phase 2 added subsections only.
- The v2.2 Merkle additions (T18.5.1–T18.5.8, T22.5, Appendix M
  "Merkle (v2.2)" group, Appendix C `cf_merkle_nodes` row) and v2.1
  additions (T6.X, T6.Y, Appendix M, Appendix C) all remain in place
  verbatim.

## What remains for human review

1. Visual proofreading of the new sections in Word/LibreOffice —
   confirm Heading1/2/3 styles render with the expected outline level,
   bullet indents look right, italics show up in module annotations.
2. Decision on whether to commit `onde_technical_spec_v2.3.docx` and
   supersede v2.2, or carry both for archival (mirrors the v2.1/v2.2
   decisions still pending).
3. The "Onde Witness" module is referenced 41 times across the spec —
   v1 customers must understand it is roadmap, not v1 launch. The
   Event Ingestion Model and Modular Architecture sections both call
   this out explicitly; readers who skim the table-of-contents may
   miss the deferral. Consider a single banner near the top of the
   spec if the deferral becomes a customer-confusion vector.
