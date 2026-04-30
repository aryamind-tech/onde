# Spec v2.1 — Changelog

Generated alongside `/home/othman/projects/onde/docs/onde_technical_spec_v2.1.docx`
by the autonomous transformer at `/tmp/spec-v2.1-build.py`. Source spec was
`/home/othman/projects/onde/docs/onde_technical_spec.docx` (unchanged).

## Statistics

| Metric | Value |
|---|---|
| Source paragraphs | 2,216 |
| v2.1 paragraphs | 2,390 |
| Δ paragraphs | +174 |
| New top-level sections | 2 (T6.X, T6.Y) |
| New appendices | 2 (Appendix M, Appendix C) |
| Sub-sections within T6.X / T6.Y | 12 (X.1–X.7, Y.1–Y.6) |
| Sections with status notes added | 5 (T2, T5, T7, T8, T28) |
| Phase 1 textual replacements | 4 |
| Phase 1 narrative inserts | 4 |
| Verification checks (post-build) | 27/27 passing |
| Zip integrity | OK |
| `word/document.xml` well-formed | yes |

## Phase 1 — Category A spec corrections

All applied via in-place replacement of `<w:t>` text content, except T6 §10.2
where a new sub-section was inserted next to the historical table (see
SPEC_DECISIONS.md for rationale).

| Spec section | Change | Mechanism |
|---|---|---|
| T1 (Four Principles) | "local Chronicle Queue" → "local append-only segment store (hash-chained, mmap-backed)" | text replacement |
| T3 (Fault Model) | Row label "Chronicle Queue segment corruption" → "Segment corruption (CRC mismatch in append-only segment)" | text replacement |
| T5 (Write Path) | "Deduplication index in MapDB" → "Deduplication index in RocksDB (cf_dedup column family)" | text replacement |
| T29 (etcd) | Table cell "No — local CAS + Chronicle Queue" → "No — local CAS + append-only segment store" | text replacement |
| T6 §10.2 | Inserted **new sub-section "10.2a — Generation-CAS Fencing"** describing the canonical mechanism, immediately preceding the historical "10.2 Fencing Token — Primary Self-Check" table | paragraph insertion (deviation documented in SPEC_DECISIONS.md) |
| T18 (Read Cache) | Status note added: "Merkle verification is structurally wired but deferred to week 5…" | paragraph insertion |
| T28 §19.1 (Security) | Status note added: "Event-level ECDSA P-256 signing is implemented … Node-to-node mTLS is deferred to week 3 …" | paragraph insertion |
| T29 (etcd) | New sub-section listing the `/onde/cluster/active-set/{producerId}` address space (week-2 addition); notes that `/onde/cluster/backups/{id}` is superseded | paragraph insertion |

## Phase 2 — New sections

### T6.X — Multi-Backup Active Replication

Inserted before T7. Subsections:
- T6.X.1 Overview
- T6.X.2 Active Set Definition
- T6.X.3 Durability Composition
- T6.X.4 Reconfiguration Protocol
- T6.X.5 Invariants (I-3N-1, I-3N-2, I-AS-1, I-AS-2, I-AS-3, I-AS-4)
- T6.X.6 Backward Compatibility
- T6.X.7 Distinction from Rejected Quorum

### T6.Y — Operational Guards

Inserted immediately after T6.X. Subsections:
- T6.Y.1 Node Health State
- T6.Y.2 Disk Space Guard
- T6.Y.3 Primary Self-Check
- T6.Y.4 etcd Reachability Monitoring
- T6.Y.5 Hash Verification on Replication Receive
- T6.Y.6 Engineering Rigor — Audit Discipline (week-2 addition; see Phase 5)

## Phase 3 — Category C clarifications

| Site | Change |
|---|---|
| T4 (Explicit Guarantee Model) | Inserted clarification: "Intra-region replication is always SYNC (per T6.X). Cross-region replication can be configured ASYNC with three policies … (deferred to week 3)." |
| T6 main body | Inserted cross-references: "for multi-backup active replication see T6.X; for operational guards … see T6.Y." |
| T34 §30.1 (Reference Architecture) | Replaced "Backup nodes: 1 per primary" with the 1-or-more-per-primary description; appended cross-reference paragraph pointing at `docs/operations.md` |

## Phase 4 — Deferred status notes

Status header inserted immediately after each section heading:

| Section | Status note (paraphrased) |
|---|---|
| T2 (Formal System Model) | Gossip ring deferred to week 4 |
| T5 (Write Path) | Internal log sharding deferred to week 4 |
| T7 (Global Snapshot) | Status: deferred to week 4 |
| T8 (Consumer Read Path) | Status: partial — server infra in place, SDK deferred to week 3 |
| T28 §19.1 (Security) | Already covered in Phase 1 (mTLS deferred) — no duplicate added |

## Phase 5 — Additions beyond original audit

| Addition | Location |
|---|---|
| Invariant testing note (`InvariantI1Test`, `InvariantIAS2Test` traceability) | Inserted at the start of System Invariants block |
| Audit-history note (8-dimension weekly audit cycle) | New T6.Y.6 subsection |
| Operations.md cross-reference | Appended after T34 backup-nodes update |
| Appendix M — Operational Metrics Catalog | Appended at end of body, before any pre-existing trailing content |
| Appendix C — Configuration Defaults table | Appended after Appendix M |

### Appendix M — Metric inventory

Six categories documented:
1. Write path (3 metrics)
2. Replication (4 metrics)
3. Coordination (5 metrics)
4. Health (3 metrics)
5. Storage (3 metrics)
6. Per-event provenance (2 metrics)

Total: **20 metrics**, with cross-reference to `docs/operations.md` for thresholds and runbook procedures.

### Appendix C — Configuration defaults

Eighteen-row 2-column table covering every tunable in the codebase: segment
size, fsync mode, batch size, heartbeat interval, RPC deadlines, grace period,
phi threshold, phi poll interval, replication timeout, primary self-check
cache TTL, read cache size, min-replicas floor, disk thresholds, etcd RPC
timeout, etcd startup probe, chain-promotion guard. Each row carries: default
· valid range · enforcing class. Cross-references `ConfigValidation`'s
`requireReplicationGreaterThanHeartbeat` for the 2× ratio invariant.

## Phase 6 — Configuration consolidation

Achieved via Appendix C (above). The audit's recommendation to consolidate
scattered defaults is satisfied by a single canonical table in the spec; the
former scattered references in T5/T18/T34 are not removed (preserved for
narrative continuity) but the appendix is now the source of truth.

## Phase 7 — Verification

- `unzip -l` shows the new docx contains all 18 original parts.
- `zipfile.testzip()` returns OK.
- `xml.etree.ElementTree.fromstring(document.xml)` parses without error → the
  XML is well-formed.
- 27 content-anchor checks (Phase-by-Phase) pass.
- Paragraph delta of +174 (≈8% growth) is consistent with the additions
  enumerated above.

## Decisions under ambiguity

See `SPEC_DECISIONS.md` (sibling file in this directory) for:
- Output path redirection (`/mnt/user-data` not writable on host).
- Tooling fallback (no `python-docx`, no JS generator → raw OOXML transformer).
- T6 §10.2 deviation rationale (narrative addition, not table mutation).
- Anchor-text near-misses encountered during transformation.

## What was NOT changed

- The original `onde_technical_spec.docx` is untouched.
- No code in `onde-core` or `onde-server` was modified by this prompt.
- No commits were created.
- Existing tables in T6 §10.2, T7, T18, T29, T34 were preserved in place;
  additions are new paragraphs only.

## What remains for human review

1. Visual proofreading of the new T6.X / T6.Y / Appendix M / Appendix C
   sections in Word/LibreOffice.
2. Decision on whether to commit `onde_technical_spec_v2.1.docx` and
   supersede the v1 spec, or carry both for archival.
3. Decision on whether to upload v2.1 to `/mnt/user-data/outputs/` if and
   when that path becomes available.
