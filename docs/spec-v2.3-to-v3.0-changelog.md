# Spec Changelog: v2.3 → v3.0

Major revision. v2.3 stays in the repo as historical reference; v3.0 is the new canonical
spec.

## Why v3.0 (major bump)

Substantial accumulated changes since v2.3:

- Module count expanded from 7 to 13 (added `onde-protocol`, `onde-verify-wasm`,
  `onde-sdk-java-pro`, `onde-adapters`, `onde-verify-python` as first-class spec entries).
- License model changed: proprietary commercial across the commercial layer (NOT BUSL —
  earlier plan reverted in 09.03).
- New distribution model: Maven Central + GitHub Releases + static site for the open
  layer; private direct delivery for the commercial layer; **explicit no Docker Hub at
  any tier**.
- Architectural additions: SDK split (07.06 / 07.06.2 — `EventSigner` placement in the
  Apache 2.0 core), Store API public-vs-internal classification (PO.03 / D41), dual payload
  mode (PM.01 / D32–D40, confirmed shipped per Othman 2026-05-08).
- Strategic naming: Onde acronym ("Open Notarization for Distributed Events"), groupId
  convention `ma.aryamind.onde` for open-layer Maven Central artefacts, GitHub org
  `aryamind-tech`, interim domain `aryamind.ma/onde`.

A major version bump signals to readers "treat this as a fresh read, the previous version
is meaningfully different." Minor version bumps get skimmed.

## What changed structurally

### Sections added in v3.0

- **§1 Introduction** (5 sub-sections) — formal introduction with the Onde acronym (S1),
  the trust model commitment, document scope, and versioning preamble. v2.3 had no
  introductory section.
- **§2 Modular Architecture** — taxonomy summary (13 repos), license gradient (one-way
  Apache→proprietary boundary), groupId convention. Cross-references the canonical
  per-module table in `STRATEGY_DECISIONS.md` §6 rather than duplicating.
- **§3.3 Canonical encoding (normative)** — byte-precise preimage layout with two golden
  test vectors (Vector A genesis-parent / Vector B negative-HLC / two intended_after) and a
  non-normative Python reference. v2.3 had no byte-precise encoding section; the closest
  was an informal §T22 mention.
- **§5 Payload Modes** (3 sub-sections) — inline (default) and by-reference (PM.01,
  shipped at v0.1.0). Mode is a derived property of `schema_hash`. The v2.4 spec changelog
  documented this addition; v3.0 promotes it to a first-class section.
- **§6 Onde SDK Java Core (Apache 2.0)** — first-class section for the open SDK.
  Documents `EventSigner` as the open reference primitive (post-07.06.2) and the
  annotation surface (`@OndeProducer`, `@OndeConsumer`, `@OndeAggregationProducer`).
- **§9.1 Public API surface** — documents the `io.onde.store.*` (PUBLIC) vs
  `io.onde.store.internal.*` (INTERNAL) classification per D41 / PO.03.
- **§10 Distribution model** — Maven Central + GitHub Releases + static site for open;
  private direct delivery for commercial; explicit no-Docker-Hub-at-any-tier rule; GPG
  signing key `4E31F70388F04EA8`.
- **§11 Versioning and stability** — per-module API stability commitments; the 1.0.0
  promise.
- **§13 Out of MVP scope** — single 4-column table (Feature / Why deferred / Trigger to
  revisit / Reference) covering 11 deferred features, each with an explicit trigger.
- **Appendices A–D** — module-to-repo mapping (technical only; strategic table NOT
  duplicated), decision-log cross-references with the §T23 Rejected-Quorum sidebar,
  glossary (18 terms), and this changelog as Appendix D summary.

### Sections rewritten or substantially updated

- **Cover page** rebuilt: title "v3.0", date 2026-05-08, domain `aryamind.ma/onde`. v2.3
  carried "v2.0" on its title page even after v2.1/v2.2/v2.3 versioning landed in the
  filename — the cover was never updated. That label drift is now corrected.
- **§3 Onde Protocol** consolidated v2.3's scattered §T1 / §T22 / §T26 hashing prose into
  one coherent chapter with §3.3 as the byte-precise normative anchor.
- **§T1 Four Principles preimage formula corrected**: v2.3 §T1 stated `event id =
  SHA256(payload + parent_hash + producer_seq + producer_pub_key)` — three fields wrong
  (no `producer_seq` exists; key fingerprint not raw key; missing `hlc`, `schema_hash`,
  `intended_after`). v3.0 §3.3 documents the correct algorithm. The v2.3 §T22.5
  clarification already had it right; v3.0 unifies the two and deletes the wrong §T1
  formula.
- **§T28 renamed "Cryptographic primitives"** (now in §3 / §6.1 / §3.4 across v3.0).
  Describes only what ships at v0.1.0: event-level ECDSA P-256 signing, the `EventSigner`
  reference primitive, the `producer_key_fingerprint` binding, the schema_hash binding.
  The mTLS portion moved to §13.10.
- **§T34 module-taxonomy block** replaced. v2.3 listed 7 modules with 5 incorrect
  licenses (Witness/Connect/Contracts/CLI all marked Apache 2.0; reality is proprietary
  commercial). v3.0 cross-references `STRATEGY_DECISIONS.md` §6 for the canonical table
  and includes only the technical mapping (module → repo → coordinates) needed for
  self-contained reading.
- **§T6 / §T6.X / §T6.Y Replication** updated to reflect the post-D41 internal/external
  split: `MultiBackupReplicationManager` is now internal, callers use the narrowed public
  `MultiBackupStatus` interface; operational guards (`DiskSpaceGuard`, `NodeHealthState`,
  `PrimarySelfCheck`) are confirmed PUBLIC API.
- **§T30 OWP Format** narrowed: spec body carries an envelope-level excerpt; the full
  field-level schema is at `onde-verify/OWP_SPECIFICATION.md` v1.0.0 per D26.
  Cross-references both directions.
- **§T31 Witness Analysis Extensions** updated per D28: `CorroborationAnalysis` is field
  6 inside `ChainProof` (not a top-level message), kept inline within the signed scope,
  with the Java aggregator `AnalysisSummary` projecting all three analyses (corroboration,
  causal links, commitment timing) into a verifier-side view. Generation in §8.1 (Witness),
  interpretation in §7.5 (Verify).
- **§T33 Developer Experience** split: annotation contract in §6 (Apache 2.0 core,
  shipped); runtime processors that interpret the annotations in §13.9 (post-MVP placeholder
  in `onde-sdk-java-pro`).

### Sections moved to §13 (post-MVP roadmap, deferred)

The following v2.3 sections were detailed protocol/architecture descriptions that
v0.1.0 does not ship. Each compresses to one row in the §13 table with an explicit
trigger to revisit:

- §T9 Event Query Index → §13.7
- §T11 / §T12 / §T13 Aggregation chapters → §13.9 (annotation surface in core; runtime in
  `onde-sdk-java-pro` placeholder)
- §T16 Public Transparency Mode → REMOVED entirely (§13.11 carries one-line history
  pointer; no roadmap commitment)
- §T20 Verifiable Read Replicas + S3 Tiering → §13.6
- §T21 AutoPartition Mode → §13.8
- §T27 Cross-Organisational Protocol → §13.1 (`onde-connect` is a placeholder repo)
- Cross-region replication portion of §T6 → §13.3
- mTLS portion of §T28 → §13.10 (per Phase 2 investigation C: `OndeNodeServer.start()`
  throws when `tlsEnabled=true`; transport-layer mTLS is unshipped at v0.1.0)

### Sections preserved substantially intact

The cryptographic core, fault model, write path, replication algorithm, operational guards,
migration protocol, schema registry, etcd coordination, and component stack carry forward
to v3.0 with light edits only:

- Class renames where D41 moved types to `io.onde.store.internal.*` packages.
- Removal of "week-N" status notes (authoring scaffolding from v2.3).
- Removal of OndePulse references (a module that was never built).
- Removal of the "Lines" column in §T32 Component Stack (an internal estimation artefact).
- Removal of business-flavour items from §T34 Day-One Checklist (trademark registration,
  employment IP review) — those move to internal docs; only technical items remain in the
  customer-facing spec.

### Cross-cutting renames applied globally

| Pattern | Replacement |
|---------|-------------|
| "Onde Core" / "onde-core" | "Onde Protocol" / "onde-protocol" |
| "onde-server" | "onde-store" |
| "BUSL" / "Business Source License" | "proprietary commercial" |
| `github.com/onde-io/*` URLs | `github.com/aryamind-tech/*` |
| `onde.io` / `verify.onde.io` domains | `aryamind.ma/onde` / `verify.aryamind.ma` |
| `io.onde:*` open-layer artefacts | `ma.aryamind.onde:*` (proprietary keeps `io.onde:*`) |
| "onde-sdk-java" (single artefact) | "onde-sdk-java-core" + "onde-sdk-java-pro" where relevant |
| "v1 launch (week N work)" status labels | "v0.1.0 (shipped)" or "post-MVP" per current reality |

The seven historical-context references to these patterns in v3.0 (BUSL ×3, Onde Core ×1,
onde-core ×3, onde-server ×1) all sit in Appendix B (decision log) or Appendix D
(changelog). Verified line-by-line: zero hits in the §1–§12 normative body.

## What did NOT change

- **Cryptographic core**: chain construction, signature scheme, Merkle tree, canonical
  preimage byte layout. The v2.3 §T22.5 description of preimage construction was correct;
  v3.0 §3.3 makes it byte-precise and primary, deleting the contradictory v2.3 §T1
  shorthand.
- **`.owp` file format at the wire level**: frozen at `OWP_SPECIFICATION.md` v1.0.0 (D26).
  Verifiers conformant with v3.0 accept all `.owp` files produced by any v2.3, v2.4, or
  v3.0 writer.
- **Verification semantics**: per-axis verdict (`integrity` / `ordering` / `authenticity`
  / `completeness`), three depth levels (chain-only / chain+signatures /
  chain+signatures+content).
- **The Four Principles**: producer-owns-log, consumer-owns-position,
  hash-chain-proves-history, no-coordinator-on-data-path.

Code that verifies v2.3-produced `.owp` files continues to work against v3.0 specification
— the changes between v2.3 and v3.0 are documentation, not behaviour.

## Resolved findings

This rewrite resolves the following findings from `docs/findings.md` and gaps surfaced by
prompts 07.04 / 09.03 / PO.02 / PO.03:

- **Canonical encoding clarification.** The actual canonical preimage is the
  length-prefixed binary form produced by `HashComputer.preimage(...)`, NOT "canonical
  CBOR" as some earlier prose claimed. v3.0 §3.3 documents the byte layout normatively
  with golden test vectors. Cross-impl conformance corpus at
  `onde-verify-python/tests/fixtures/canonical-vectors.json`.
- **§T1 Four Principles stale formula deletion.** v2.3 §T1 stated `event id =
  SHA256(payload + parent_hash + producer_seq + producer_pub_key)` — three fields wrong.
  Phase 2 investigation A confirmed: zero implementations match the wrong formula
  (no `producer_seq` field exists anywhere in the codebase). The wrong formula was a
  stale documentation artefact, not a behaviour change. v3.0 deletes it; the corrected
  algorithm is in §3.3.
- **Module taxonomy / license declarations alignment.** v2.3 listed 7 modules with 5
  wrong licenses (Witness, Connect, Contracts, CLI marked Apache 2.0 in module map;
  reality is proprietary commercial). v3.0 §2.1 + Appendix A cross-reference
  `STRATEGY_DECISIONS.md` §6 as the canonical 13-row table; spec body lists modules by
  technical role.
- **EventSigner placement in the open layer.** Originally in proprietary
  `onde-store/io.onde.store.crypto.EventSigner`; moved to Apache 2.0
  `onde-sdk-java-core:io.onde.sdk.EventSigner` in prompt 07.06.2 (2026-05-08). v3.0 §6.1
  documents this as the open reference primitive every alternate-language producer must
  produce byte-compatible signatures against.
- **Store public API stability commitment.** Per D6 / D41 (PO.03), 36 PUBLIC types in
  `io.onde.store.*` and 44 INTERNAL types in `io.onde.store.internal.*`. v3.0 §9.1
  documents the split with cross-reference to `onde-store/docs/api-classification-FINAL.md`.
- **"Onde Core" vs "Onde Protocol" naming consistency.** Renamed throughout per D13
  (Remediation 1 v3, 2026-05-02). v3.0 uses "Onde Protocol" and `onde-protocol`
  consistently in normative body; historical-context references to the old name are
  confined to Appendix B / Appendix D.
- **Stray "onde-server" references.** Renamed `onde-store` per D13. v2.3 had one stray
  reference at line 1196 (a proto file path); v3.0 §9.1 / §A correctly cite `onde-store`.
  The historical-context reference is in Appendix D only.
- **BUSL references in spec.** Reverted to proprietary commercial per the 09.03 LICENSE
  drift sweep. v3.0 normative body says "proprietary commercial" exclusively;
  historical-context references in Appendix B / D only.
- **Distribution model clarity (no Docker Hub anywhere).** v2.3 had no distribution
  section. v3.0 §10 makes the channels explicit and documents the "no public Docker Hub
  at any tier" rule with cross-reference to `STRATEGY_DECISIONS.md` §S10.
- **mTLS shipped status.** Per Phase 2 investigation C: `OndeNodeServer.start()` throws
  when `tlsEnabled=true`; event-level ECDSA cryptography ships, transport-layer mTLS does
  not. v3.0 §3 / §3.4 / §6.1 describe what ships; §13.10 documents the mTLS deferral with
  trigger-to-revisit.

## Decisions log

This spec embodies decisions D13–D41 from `docs/SPEC_DECISIONS.md`. Cross-references in
v3.0 Appendix B. The new D42 entry (added concurrent with this rewrite) records the
v2.3 → v3.0 spec rewrite itself.

## Format

This is the Markdown source for the v3.0 spec (`docs/onde_technical_spec_v3.0.md`). The
prior `.docx` versions (`onde_technical_spec_v2.3.docx`, etc.) are retained in the repo as
historical record. Generation of a `.docx` packaging from the Markdown is a follow-up
(one-line `pandoc -o ...docx ...md` once `pandoc` is available locally); the canonical
review format is Markdown for diff/review/version-control affordances.

## Validation gate dependencies

This spec is the input to:

- Prompt **09.06** (Python cross-implementation verifier) — uses §3.3 + the JSON fixture
  as its conformance harness.
- Prompt **09.07** (alignment audit) — measures shipped code against this spec; if the
  spec is wrong, the audit findings are meaningless.

The validation gate gates the publication of `0.1.0` artefacts to Maven Central, GitHub
Releases, and the static site. Until the validation gate passes, no artefact ships at any
tier. Per `STRATEGY_DECISIONS.md` §S11.
