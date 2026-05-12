---
name: Meta-Audit D10 — Upgrade path and version compatibility
description: Recon of versioning policy, schema migration tooling, format-version handling
type: audit
---

# Meta-Audit Dimension 10 — Upgrade path and version compatibility

## Recon performed

Time spent: ~25 min.

Commands:
- Read `onde/docs/VERSIONING.md` (semver policy + per-module track table)
- Read `onde/docs/proto-evolution.md` (proto schema evolution rules)
- Read `operations.md §3 Version upgrade (rolling)`
- `grep -rn "SEGMENT_VERSION|FILE_VERSION|MAGIC|HEADER_VERSION"` in store mains
- Read `SegmentHeader.java` (64-byte header, magic + version + segmentId + createdAt + 40-byte reserved)
- `grep -rn "OWP_VERSION"` in witness-core
- Enumerated `migration/` packages (these are intra-cluster scale-out, NOT version-migration)

## Shipped state

- **VERSIONING.md is comprehensive** — semver policy, pre-1.0 caveats, per-module versioning track (Apache 2.0 modules slow-cadence; commercial modules customer-driven), explicit "minimum 6 months notice before major version bump" commitment for post-1.0.
- **proto-evolution.md has detailed schema-change rules** — field numbers append-only, types frozen, deprecation-then-removal-in-later-release pattern, reserved-clause discipline.
- **`SegmentHeader` is versioned** — 4-byte big-endian VERSION field at offset 0x04, currently 1. The header has a 40-byte reserved zone for future extension. Read path rejects unsupported versions with `CorruptedSegmentException`.
- **`.owp` format is versioned** — `OWP_VERSION_PACKED = 1<<16` (v1.0.0) in `ProofPipeline.java:84`. Stored in each .owp.
- **operations.md §3 covers rolling upgrades** for minor/patch (`0.1.x → 0.1.y`), explicit promise that 0.x→0.y "may require additional steps documented per-version in the release notes."
- **Release-notes template** in `RELEASE_NOTES_TEMPLATE.md` has explicit "Breaking changes" + "Migration" sections.

## Gaps surfaced

### Gap 10.1: No documented schema-migration mechanism for RocksDB column families

**Location:** `onde-store/store-server/src/main/java/io/onde/store/cas/CasStore.java` — uses column families `cf_heads`, `cf_dedup`, `cf_segments`, `cf_merkle_nodes`, `cf_segment_meta`, `cf_degradation`, `cf_active_set_meta`, `cf_schemas`, `cf_consumer_state` (per operations.md backup table).

If a future version (0.1.1 or 0.2.0) needs to:
- Add a new column family
- Change the serialization format within an existing CF (e.g., from raw bytes to a protobuf message)
- Re-key entries to a new index shape
- Drop an obsolete CF

There is NO migration mechanism. The CasStore constructor either opens existing CFs or creates missing ones — no version detection, no forward-only migration pass, no rollback strategy.

**Severity:** **Medium.** No actual migration is needed today (all CFs are at v1). But this is foundational tech-debt — the first time 0.1.x needs to change a CF format, the migration story is "operator does a full re-replicate from peers," which is data-loss-prone if the cluster can't form quorum during the migration.

**Customer-impact:** First time Aryamind ships a CF schema change (say, in 0.1.2), customers need a documented upgrade procedure beyond "rolling restart." Today there is none.

**Effort to close:**
- A (4-8h): Add a `migrations/` package with a CF-version table (e.g., a `cf_meta` entry tracking the schema version of each CF), a `MigrationRunner` that runs forward-only migrations at startup, and a hook in `CasStore.open()`. Test with a fixture migration (e.g., synthetic v1→v2 of cf_heads). Document in operations.md.
- B (1-2h): Defer the runner, but add a `cf_meta` column family that records "this CF was created with schema version N." Future versions can check at boot and fail-fast with a clear error if the CF version is unknown.
- C (defer): Acceptable for v0.1.0 since no migration is currently needed; document the limitation in operations.md upgrade procedure ("CF schema migrations are not yet supported; ship-blocking once 0.1.x requires one").

**Proposed disposition:**
- Option 1 (close, B): Cheapest defensive move. Adds a version-tracking primitive without committing to the runner shape. ~1-2h.
- Option 2 (close, A): The right shape but premature for v0.1.0 (no migration needed yet).
- Option 3 (defer-with-framing, C): Acceptable; flag it as a v0.1.x blocker.

---

### Gap 10.2: Witness `.owp` format version not exposed via header inspection or CLI

**Location:** `OWP_VERSION_PACKED = 1<<16` is hardcoded; embedded in each .owp via `.setVersion(OWP_VERSION_PACKED)`.

For a forensic auditor receiving a .owp file from a customer, "what format version is this?" is a basic question. There's no CLI to inspect this without parsing the protobuf manually.

**Severity:** **Low-Medium.** Auditor-friendliness gap. Today the answer is "extract the version field with a protobuf-parsing script." Should be a CLI subcommand.

**Customer-impact:** Forensic auditors handed a .owp file in a litigation context have no easy way to confirm "this is .owp v1.0.0 format" without external tooling.

**Effort to close:**
- A (1-2h): Add `onde-verify inspect <file.owp>` or `onde-cli witness inspect <file.owp>` that prints format version, instance_id, log name, event count, HLC range, root hash, signature. Read-only header dump.
- B (free): Document in forensic-replay.md how to extract the version with a one-liner protobuf decode.

**Proposed disposition:**
- Option 1 (close, A): Cheap-ish operator-quality-of-life win. 1-2h.
- Option 2 (close, B): Free.
- Option 3 (defer): Acceptable.

---

### Gap 10.3: SegmentHeader reserved field is 40 bytes but allocation rationale not documented

**Location:** `SegmentHeader.java:24` — `0x18 40 bytes reserved    zero-filled, available for future use`.

40 bytes is a lot of headroom but the allocation rationale (what fields it's reserved FOR — generation counter? cluster-id? schema-id-fingerprint?) is not documented. A future minor version that needs to use the reserved zone has no convention to follow.

**Severity:** **Low.** Internal tech-debt; not customer-facing.

**Effort to close:**
- A (15 min): Add a javadoc block listing the planned future uses of the reserved zone (e.g., "bytes 0x18-0x1F: cluster_id; bytes 0x20-0x2F: schema_fingerprint; bytes 0x30-0x3F: reserved further").
- B (defer): Acceptable; whoever needs the bytes can pick a convention then.

**Proposed disposition:**
- Option 1 (close, A): 15-min comment.
- Option 2 (defer): Acceptable.
- Option 3 (document only): A.

---

### Gap 10.4: No documented backward-compatibility guarantee for the `.owp` reader

**Location:** VERSIONING.md mentions the open-layer modules (`onde-verify`, `onde-verify-wasm`) "must read every prior `.owp` file format the protocol has produced." But there's no documented test of this guarantee — no `tests/corpus/legacy-versions/v0.1.0/*.owp` fixtures that a future verifier must continue to parse.

**Severity:** **Low-Medium.** Customer-impact: if Aryamind ships .owp v2 in 0.2.0 and the v0.2.0 verifier can't read v0.1.0-produced .owp files, customer auditors hit a verification failure on archived evidence. This is exactly the "evidence-grade" pitfall.

**Customer-impact:** Future-version-specific. At v0.1.0, no backward .owp versions exist. But the test-corpus convention should be established now.

**Effort to close:**
- A (1-2h): Add `onde-verify-python/tests/corpus/legacy-versions/v0.1.0/` and `onde-verify/src/test/resources/legacy-corpus/v0.1.0/` directories, populate with fixture .owp files produced by the current build. Add a test in each that re-verifies all legacy-version corpora. The test fails the build if a future change to the .owp reader stops parsing v0.1.0 files.
- B (15 min): Document the convention in VERSIONING.md without yet creating the directory ("future minor versions must add a legacy-corpus fixture for the prior version's format").

**Proposed disposition:**
- Option 1 (close, A): Recommended; the convention is best established with one fixture. Future versions inherit the discipline.
- Option 2 (close, B): Acceptable; flags the discipline without implementing.
- Option 3 (defer): Acceptable but loses the chance to bake-in the discipline at v0.1.0.

---

### Gap 10.5: No SDK-side compatibility matrix between SDK version and server version

**Location:** No `onde-sdk-java/COMPATIBILITY.md`. The SDK Spring Boot starter is tied to onde-sdk-java; both are tied to onde-protocol (the proto definitions). If a customer's producer is on `onde-sdk-java:0.1.0` and they upgrade their server cluster to `onde-store:0.1.1` (or vice versa), what compatibility is guaranteed?

VERSIONING.md is forward-looking ("post-1.0 commits to major-version stability") but doesn't enumerate today's matrix.

**Severity:** **Low.** Today everything is at 0.1.0-SNAPSHOT; mismatch is a non-issue. Once releases happen, this becomes relevant.

**Effort to close:**
- A (30 min): Add `COMPATIBILITY.md` at meta-repo level (or in VERSIONING.md as a section) — a table of SDK version × Server version × Verifier version showing which combos are supported. Refresh per release.
- B (defer): Wait until first 0.1.1 release; the matrix is meaningful only when there's a 2nd row.

**Proposed disposition:**
- Option 1 (close, A): Cheap; establishes the convention now.
- Option 2 (defer): Acceptable.
- Option 3 (document only): A.

## Dimensions not audited within D10

Within 25-min budget: did NOT inspect:
- Whether the .owp v1 format has any inherent forward-compatibility (additive fields per proto-evolution rules)
- etcd schema versioning — etcd holds the primary-record + active-set metadata; if those proto schemas evolve, how is mixed-version cluster handled?
- License JWT claim evolution — adding a new claim (e.g., `region`, `concurrent_streams`) to v0.2 — older verifiers ignore unknown claims (Nimbus JWT default), but the semantic is fuzzy.

## Summary

D10 surfaces **1 Medium gap (10.1 — no RocksDB CF migration mechanism)**, **2 Low-Medium gaps (10.2 .owp inspect CLI, 10.4 .owp backward-compat corpus)**, **2 Low gaps (10.3 reserved-zone docs, 10.5 SDK-server compat matrix)**.

The dimension is in better shape than expected. VERSIONING.md and proto-evolution.md are exemplary. SegmentHeader and .owp both have explicit version fields. The gap is around forward-only migration runtime support, not policy.

Notable observation: the "version" verbs are well-defined; the "migrate" verbs are not. Operators today are told "rolling restart works for 0.1.x → 0.1.y" — true today because no migration is needed. The infrastructure for handling the first non-trivial migration doesn't yet exist.
