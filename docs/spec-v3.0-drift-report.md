# Spec v3.0 — Drift Audit (Phase 1 of prompt 09.04)

This report documents every section of `onde_technical_spec_v2.3.docx` that needs to change for
spec v3.0, plus the new sections to add and the obsolete content to remove. Phase 2 (v3.0
write) is gated on Othman's review of this audit.

**Method.** Extracted v2.3 docx body (`unzip -p docs/onde_technical_spec_v2.3.docx
word/document.xml | sed 's/<[^>]*>//g' > /tmp/v2.3-text.txt` → 2,142 lines of running prose).
Walked every top-level section (T1–T34, plus T6.X, T6.Y, T18.5) and compared each claim
against:

- `onde/docs/STRATEGY_DECISIONS.md` (locked S1–S18, committed `1c6449a`)
- `onde/docs/SPEC_DECISIONS.md` (D13–D41, including the dual-payload mode D32–D40 confirmed
  shipped by Othman)
- `onde/docs/audits/spec-v2.4-changelog.md` (PM.01 changes that were never folded into v2.3)
- The actual code: `HashComputer.preimage()`, the per-repo `pom.xml` files, the per-module
  READMEs (post-07.04 / 09.03 / PO.02 / PO.03 state), `OWP_SPECIFICATION.md`
- `onde-store/docs/api-classification-FINAL.md` (D6 / D41 split)
- `onde-sdk-java/SDK_SPLIT_DECISION.md` (07.06 + 07.06.2 split outcomes)

## Headline findings

1. **The cover page is wrong.** The document's filename is `onde_technical_spec_v2.3.docx`
   but its title page reads "Technical Specification **v2.0**" with date "April 2026 —
   onde.io". Onde never owned `onde.io`, and the visible version label was never bumped past
   v2.0 even as v2.1 / v2.2 / v2.3 / v2.4-changelog landed. v3.0 must rebuild the cover.

2. **Hash preimage layout is documented inconsistently inside v2.3 itself.** §T1 (line 31)
   says event id = `SHA256(payload + parent_hash + producer_seq + producer_pub_key)`. §T22 line
   1389 says preimage covers `(parent_hash, hlc, schema_hash, producer_key_fingerprint,
   payload, intended_after)`. The §T22 form matches `HashComputer.preimage()`; the §T1 form is
   stale and missing three fields (hlc, schema_hash, intended_after) and uses the public key
   itself rather than its 32-byte SHA-256 fingerprint. **§T1 is wrong; §T22 is right.** v3.0
   must converge the two and add a new section (§3.3 in the proposed outline) with the exact
   byte layout.

3. **Module taxonomy lists 7 modules with 5 wrong licenses.** v2.3's §T34 "Onde Modular
   Architecture" lists Onde Store/Verify/Witness/Connect/Contracts/onde-sdk-java/onde-cli.
   Current reality is 13 repos with the licensing reverted from BUSL → proprietary commercial
   per S6, plus 5 entirely missing modules (onde-protocol, onde-verify-wasm,
   onde-sdk-java-pro, onde-adapters, onde-verify-python).

4. **Dual payload mode (PM.01 / D32–D40) is not in v2.3 at all.** Confirmed shipped per
   Othman's 09.04 confirmation. The `audits/spec-v2.4-changelog.md` file documents the v2.4
   changes but those changes were never woven into the spec body. v3.0 must add §5
   "Payload Modes" as a first-class section.

5. **The SDK split (prompt 07.06 / 07.06.2) is not in v2.3.** v2.3 lists only "onde-sdk-java"
   as a single Apache 2.0 module. Reality: split into Apache 2.0 `onde-sdk-java-core` (with
   `EventSigner` as the open reference primitive) and proprietary `onde-sdk-java-pro`
   (placeholder at MVP, post-MVP feature surface).

6. **No section documents distribution model.** v2.3 says nothing about Maven Central, GitHub
   Releases, the static WASM site at verify.aryamind.ma, or the explicit "no Docker Hub at
   any tier" rule. v3.0 must add a "Distribution model" section per the prompt outline.

7. **No section documents public API stability.** v2.3 makes no per-module commitment about
   what's public-API-stable vs internal. The Store internal/external split (D41) is not
   documented anywhere in v2.3. v3.0 must add a "Versioning and stability" section.

8. **Aspirational section status is wrong for at least three modules.** v2.3 says "Onde
   Witness · post-v1 (roadmap)" — actually shipped in v1 (Kafka adapter). Says "Onde Connect
   · v1 launch (week 7 work)" — actually post-MVP. Says "Onde Contracts · v1 launch (week 6
   work)" — actually post-MVP per `onde-contracts/README.md` strategic-review note. v3.0 must
   correct these.

9. **GitHub references point to the wrong organisation.** v2.3 cites `github.com/onde-io/spec`
   (line 1634, 1682). The actual GitHub org is `aryamind-tech` (per S3). Every URL needs
   updating.

10. **Stale module name `onde-server`** appears at line 1196 (`onde-server/src/main/proto/...`).
    Per Remediation 1 v3 / D13, the module is `onde-store`. Single-word fix but factually
    wrong as written.

## Section-by-section drift table

Severity:
- **Critical** — spec actively contradicts code or strategy; readers acting on the spec
  produce incompatible implementations.
- **Major** — significant content gap or outdated section; needs rewrite for v3.0.
- **Minor** — naming or wording inconsistency; can be patched without restructuring.

| v2.3 Section | Current text summary | Current reality | Delta | Severity |
|--------------|---------------------|-----------------|-------|----------|
| Cover page | "Technical Specification v2.0", "April 2026 — onde.io" | Spec is at v2.3 in filename; PM.01 added v2.4 changelog. Domain is `aryamind.ma/onde` until acquisition. | Replace cover; bump to v3.0; new tagline; date 2026-05-08; domain substitution | Critical |
| (no acronym section) | v2.3 has no "Onde acronym" definition | "Open Notarization for Distributed Events" (S1) | Add §1.2 in v3.0 | Major |
| §T1 Four Principles — hash preimage formula | event id = `SHA256(payload + parent_hash + producer_seq + producer_pub_key)` | Actual: `parent_hash + hlc + schema_hash + producer_key_fingerprint + intended_after_count + intended_after + payload_length + payload` | Replace formula; cross-reference new §3.3 byte layout | Critical |
| §T1 — three-layer model (Developer / Operator / Auditor) | Two annotations, OndePulse, Micrometer, Onde Witness | OndePulse module never existed in code; "two annotations" still right; Witness now ships | Reduce/clarify: drop OndePulse references; keep the developer-vs-operator-vs-auditor framing | Major |
| §T2 Formal System Model | Two-plane data/control split, state machines for producer + node | Still accurate per `MigrationStateMachine`, `NodeHealthState`, `ActiveSetManager` | Keep substantially; rename `onde-server` references to `onde-store` | Minor |
| §T3 Fault Model | Stop / fail-stop / Byzantine; aggregator failure modes | Still accurate; no architectural change | Keep | Minor |
| §T4 Explicit Guarantee Model | Durability levels, four-architectural-decisions framing | Still accurate | Keep | Minor |
| §T5 Write Path | Internal sharding, grace period, DEGRADED tracking, FSYNC modes | Code matches: `SegmentManager`, `FsyncMode`, `GracePeriodManager`, DEGRADED state; sharding internal | Keep substantially; cross-reference D41 internal/* package move where relevant | Minor |
| §T6 Replication | SYNC intra-region, observable bounded async cross-region, fenced handover | Cross-region not yet shipped (post-MVP per S13/§13.3 proposed outline); intra-region SYNC + fencing is shipped (`MultiBackupReplicationManager` + `GracePeriodManager`) | Reduce: mark cross-region post-MVP; keep fenced handover + multi-backup details | Major |
| §T6.X Multi-Backup Active Replication (week 2) | Active set, durability composition, reconfiguration | Shipped via `ActiveSet`, `ActiveSetManager`, `MultiBackupReplicationManager` (now internal post-D41); narrowed `MultiBackupStatus` interface for public consumers | Update: reflect `MultiBackupStatus` public interface vs internal implementation per D41 | Major |
| §T6.Y Operational Guards | Disk full guard, primary self-check, health state | Shipped — `DiskSpaceGuard`, `PrimarySelfCheck`, `NodeHealthState` are PUBLIC API per FINAL classification | Keep; cite as part of public stable API | Minor |
| §T7 Global Snapshot | Two-phase, no coordinator, gossip ring | Gossip ring deferred to week 4; spec already flags `Status note (week-2): Gossip ring infrastructure is deferred to week 4` | Update: gossip ring still deferred; mark this section as forward-looking architecture, not v0.1.0 reality | Major |
| §T8 Consumer Read Path | Direct pull, position recovery, fan-out | Still accurate per `PullHandler` (now internal) + `ReadCache` (public) | Keep; minor wording: PullHandler is internal implementation, callers use the read-cache public API | Minor |
| §T9 Event Query Index | Query API, index structure, index-as-chain | v0.1.0 doesn't ship a query index; the spec describes a future capability | Reduce: mark "post-MVP roadmap" or move to §13 "Out of MVP scope" | Major |
| §T10 Causal Ordering | Three modes, multi-hash intended_after, consumer causal mode | Code ships causal context (`onde-sdk-java-pro`'s `CausalContext` post-MVP placeholder; `intended_after` field on every event in core); the consumer side requires `onde-sdk-java-pro` (post-MVP) | Update: split into "shipped today (intended_after on chain)" vs "post-MVP (consumer causal mode in SDK Pro)" | Major |
| §T11 Aggregation Producer | Workflow example, state recovery | Not shipped at MVP; lives behind `@OndeAggregationProducer` annotation in Apache core but runtime processor is in `onde-sdk-java-pro` (post-MVP placeholder) | Reduce: move detail to §13 "Out of MVP scope"; keep annotation contract in §7 SDK Core | Major |
| §T12 Aggregation — Exactly-Once | Guarantee details | Same — runtime not shipped at MVP | Reduce/move to §13 | Major |
| §T13 Global Aggregation | Opt-in eventually consistent | Same — post-MVP | Reduce/move to §13 | Major |
| §T14 Producer Lifecycle | Lifecycle chain, events, CLI | Shipped: `LifecycleProducerId`, `LifecycleApi` (Pro placeholder); core lifecycle event types in Apache | Update: split shipped (event types in protocol) vs post-MVP (LifecycleApi runtime in Pro) | Major |
| §T15 Migration | Three migration types, successor chain, witness traversal | Shipped: `MigrationOrchestrator` (now internal), `MigrationStateMachine`, `MigrationFreeze`, full `migration.proto`; Witness traversal works via `--follow-predecessors` | Keep substantially; update class names to reflect post-D41 internal/external split | Minor |
| §T16 Public Transparency Mode | Aspirational | Not shipped; not in v0.1.0 scope | Reduce: move to §13 "Out of MVP scope" or remove entirely (spec real estate) | Major |
| §T17 Semantic Tagging | Named regulatory checkpoints, tag chain | Shipped: `TagRegistry` (public, Signal B), `OndeTag`, `TagEventCodec` | Keep; align with `TagRegistry` as part of cross-module commercial API | Minor |
| §T18 Read Cache and Write Throttle | LRU closed-segment cache; backpressure hint | Shipped: `ReadCache` (public, used by Server.readCache()) | Keep | Minor |
| §T18.5 Segment Merkle Trees | Tree construction, storage, proof format | Shipped: `SegmentMerkleTree` (now internal per D41), `MerkleTree` (in onde-verify, public Apache) | Update: reflect internal implementation + public verifier split | Minor |
| §T19 Key Revocation | `key.compromised` event, Witness warning integration | Shipped: `KeyCompromiseDeclaration`, `KeyCompromiseEventCodec`, `KeyCompromiseRegistry` (public per FINAL) | Keep; align class names | Minor |
| §T20 Verifiable Read Replicas + S3 Tiering | Detailed replica + S3 tiering protocol | NOT shipped at v0.1.0; the §T20 protocol described in v2.3 is post-MVP | Reduce: move to §13 "Out of MVP scope" or significantly compress | Major |
| §T21 AutoPartition | Optional dynamic consumer scaling | Not shipped at v0.1.0 | Reduce: move to §13 | Major |
| §T22 CompoundEvent | Atomic multi-output, sub-event references, merkle root vs chain hash | Shipped: `CompoundEventCodec`, `CompoundEvent` decode in `onde-sdk-java-core` (07.06), `CompoundWriteBuilder` in Pro (post-MVP placeholder); §T22.5 Merkle-root-vs-chain-hash clarification is critical and accurate | Keep T22.5 verbatim; split shipped (codec + decode) vs post-MVP (write builder in Pro) | Major |
| §T23 Rejected Quorum | Why fastest-ack quorum was rejected | Still relevant rationale | Keep | Minor |
| §T24 Self-Describing Principle | Architectural principle | Still accurate | Keep | Minor |
| §T25 Global Event Graph | Architectural principle | Still accurate | Keep | Minor |
| §T26 Schema Registry | Self-describing events, schema_hash | Shipped: `SchemaRegistry` (public per FINAL), `SchemaEventCodec`, `SchemaEvolutionValidator` | Keep; align names | Minor |
| §T27 Cross-Organisational Protocol | `.onde` contact card, gRPC, trust store | NOT shipped at v0.1.0 — `onde-connect` is post-MVP placeholder per S6/S13/D22 | Reduce: move to §13 "Out of MVP scope"; keep design sketch as forward-looking | Major |
| §T28 Security Model | Node-to-node TLS deferred to week 3, event-level ECDSA shipped | Event-level ECDSA shipped via `EventSigner` (now Apache 2.0 in `onde-sdk-java-core` per 07.06.2); node-to-node mTLS still deferred | Update: reflect EventSigner placement in onde-sdk-java-core (open reference primitive); keep mTLS deferral note | Critical |
| §T29 etcd | Infrastructure coordination only, never on data path | Still accurate per `EtcdCoordinator` (now internal per D41) | Keep substantially; minor update: EtcdCoordinator is internal implementation, public coordination interface is `CoordinationStore` | Minor |
| §T30 .owp Format | Protobuf3 schema, frozen v1 | Per D26/D29: schema is frozen at OWP_SPECIFICATION.md v1.0.0 (separate file in onde-verify); the schema text in v2.3 is stale relative to the frozen spec | Replace inline schema with link to canonical OWP_SPECIFICATION.md; or include the actual v1.0.0 schema (verify byte-for-byte) | Critical |
| §T31 Witness Analysis Extensions | Inline extensions | Updated per D28: `CorroborationAnalysis` added as ChainProof field 6 in OWP v1.0; aggregator `AnalysisSummary` in `onde-verify`. Inline placement preserved (not a separate top-level WitnessAnalysisExtensions message) | Update: reflect the field-6 inline placement, the Java-side AnalysisSummary aggregator | Major |
| §T32 Component Stack | Library / line-count table | Mostly accurate: Chronicle Queue, MapDB (RocksDB now too), gRPC, Jetcd, BouncyCastle, Caffeine, Resilience4j, Micrometer | Keep substantially; minor updates for RocksDB (added post-v2.3 for column-family handling per `cf_merkle_nodes`) | Minor |
| §T33 Developer Experience | `@OndeProducer`, `@OndeConsumer`, `@OndeAggregationProducer` annotations | Shipped: all three annotations live in `io.onde.sdk.annotations` in Apache `onde-sdk-java-core`; runtime processors that interpret them mostly post-MVP in Pro | Update: split shipped annotation surface (core) vs runtime processors (Pro placeholder) | Major |
| §T34 Reference Architecture | Standard regulated deployment + module taxonomy | Module taxonomy is the most critical drift point — see §6 in proposed outline; deployment specs (3 nodes, 8vCPU, 32GB, 2TB NVMe, etc.) still accurate as recommendations | Replace module-taxonomy block (lines 2106–2142) with the locked S4 / S6 module table; keep deployment specs | Critical |
| §T34 Day-One Checklist | OMPIC + EUIPO trademark, generate node keypairs, configure etcd | "ONDE trademark" item is operational/business — fine; references to `onde.io` must be updated | Minor wording: domain substitution; otherwise keep | Minor |

## Sections to ADD in v3.0

These do not exist in v2.3 but are required per the locked strategy + accumulated decisions.
Numbering matches the prompt's proposed outline.

| New section | Why | Source of truth |
|-------------|-----|-----------------|
| §1 Introduction | v2.3 has no formal introduction; the cover page is brand collateral, not a Section 1 | New for v3.0 |
| §1.2 Onde acronym: "Open Notarization for Distributed Events" | S1 — must appear in spec, sales, customer-facing | STRATEGY_DECISIONS.md S1 |
| §1.3 Trust model: verify independently, no vendor trust required | The load-bearing trust commitment behind every license decision | STRATEGY_DECISIONS.md §7 The Four Principles |
| §1.5 Versioning and stability commitments | v2.3 has no per-module stability statement | STRATEGY_DECISIONS.md S16/S17/S18 + onde/docs/VERSIONING.md |
| §2 Modular Architecture (full rewrite) | v2.3's module taxonomy is 7 modules; reality is 13 | STRATEGY_DECISIONS.md S4 / §6 module classification table |
| §2.3 Module dependency rules (license boundary direction) | v2.3 doesn't document the Apache→proprietary one-way rule | STRATEGY_DECISIONS.md §1; verified by Signal A check (`onde-sdk-java-core` has zero `io.onde.store.*` imports) |
| §2.4 GroupId convention `ma.aryamind.onde` | Migrated in 07.01; not in v2.3 | STRATEGY_DECISIONS.md S2 |
| §3.3 Canonical encoding (HashComputer.preimage byte layout) | v2.3 has no byte-precise encoding section. Must be implementable in Python/Go without reading Java source | `HashComputer.preimage()` source — 8-component fixed-then-length-prefixed binary |
| §5 Payload Modes (inline + by-reference) | PM.01 / D32–D40 confirmed shipped — must be in v3.0 as production capability | SPEC_DECISIONS D32–D40, audits/spec-v2.4-changelog.md, `onde-protocol/io.onde.protocol.content.*` |
| §6.5 Cross-implementation: Python reference verifier | Validation-gate test artifact; not in v2.3 | `onde-verify-python` repo + STRATEGY_DECISIONS S9 validation gate |
| §7 Onde SDK Java Core (Apache 2.0) | Renames v2.3's "onde-sdk-java" entry into a first-class section; must document the EventSigner reference primitive | SDK_SPLIT_DECISION.md (07.06 + 07.06.2) |
| §7.1 EventSigner — basic ECDSA-P256 signing primitive (open reference) | Required for third-party language SDKs to produce byte-compatible signatures | 07.06.2 decision; `io.onde.sdk.EventSigner` |
| §9.2 Public API surface (`io.onde.store.*` vs `io.onde.store.internal.*`) | D6 / D41 split — not in v2.3 | `onde-store/docs/api-classification-FINAL.md` |
| §10 Distribution model | v2.3 says nothing about how artifacts ship | STRATEGY_DECISIONS.md S8/S9/S10/S11 |
| §10.3 Explicit non-distribution: no Docker Hub at any tier | The "no Docker Hub" rule is locked but only documented in findings.md / READMEs | STRATEGY_DECISIONS.md S10 |
| §10.4 GPG signing key fingerprint `4E31F70388F04EA8` | Used to authenticate downloaded artifacts; not in v2.3 | `onde-protocol/docs/release-gpg-key.md` |
| §11 Versioning and stability | Per-module commitments | STRATEGY_DECISIONS.md S16/S17 + VERSIONING.md |
| §13 Out of MVP scope | v2.3 has aspirational sections scattered throughout that should be consolidated | Synthesized from STRATEGY_DECISIONS S13 + per-module README "post-MVP" markers |
| Appendix A Module-to-Repository mapping | v2.3 has a mini-table at line 2134; needs full 13-row table | STRATEGY_DECISIONS.md §6 |
| Appendix B Decision log references (D13–D41) | Cross-reference to SPEC_DECISIONS.md for traceability | SPEC_DECISIONS.md |
| Appendix C Glossary | Many v2.3 terms are dense; an explicit glossary helps third-party implementers | New for v3.0 |
| Appendix D Change history (v2.3 → v3.0) | Required by acceptance criterion | spec-v2.3-to-v3.0-changelog.md (Phase 4) |

## Sections to REMOVE or substantially REDUCE in v3.0

| Section / Pattern | Reason | Disposition |
|-------------------|--------|-------------|
| All references to "Onde Core" / "onde-core" as a module name | Renamed `onde-protocol` per D13 (Remediation 1 v3); module is in its own repo since 2026-05-02 | Replace every occurrence with "Onde Protocol" / `onde-protocol` |
| All references to "onde-server" | Renamed `onde-store` per D13 | Replace every occurrence (line 1196 specifically) with `onde-store` |
| References to BUSL licensing | Reverted to proprietary commercial per S6 / 09.03 | Replace every "BUSL"/"Business Source License" with "proprietary commercial" |
| References to public Docker Hub distribution | Locked: no Docker Hub at any tier per S10 | Remove; if a section needs to talk about distribution, point to §10 of v3.0 |
| `github.com/onde-io/*` URLs | GitHub org is `aryamind-tech` per S3 | Replace globally |
| `onde.io` / `verify.onde.io` domain references | Domain not yet acquired; current is `aryamind.ma/onde` and `verify.aryamind.ma` per S3 | Replace globally; add a footnote that the domain flips post-acquisition |
| §T16 Public Transparency Mode | Aspirational, not shipped, no v0.1.0 customer demand | Move to §13 Out of MVP scope (one paragraph) or remove entirely |
| §T20 Verifiable Read Replicas + S3 Tiering | Not shipped at v0.1.0; the §T20 protocol described in v2.3 is post-MVP | Reduce to one paragraph in §13; the detailed protocol design moves to a separate post-MVP design doc |
| §T21 AutoPartition Mode | Not shipped at v0.1.0 | Move to §13 Out of MVP scope |
| §T9 Event Query Index | Not shipped at v0.1.0 | Move to §13 |
| §T11/T12/T13 Aggregation chapters | Runtime not shipped at MVP (lives in `onde-sdk-java-pro` placeholder) | Compress to one paragraph in §13; keep annotation contract in §7 |
| §T27 Cross-Organisational Protocol | `onde-connect` is post-MVP placeholder per S13 | Move design sketch to §13.1; remove detailed protocol/CLI examples from canonical body |
| Lengthy "Onde Pulse" / OndePulse references in §T1, §T34 | Module never built; never in code | Remove all references; the developer/operator/auditor framing stays without the OndePulse name |
| §T28 mention of "Netty TLS already in gRPC. BouncyCastle already present. Total security layer: ~200 lines." | Implementation detail / line count from v2.0; not customer-facing spec content | Remove the "lines of code" framing; keep the cryptographic primitives table |
| Line-count column in §T32 Component Stack | Same — line counts are an internal estimation artefact, not spec content | Remove the "Lines" column; keep the dependency table |
| `Status note (week-2): ...` markers throughout | Authoring scaffolding from when the spec was written; references to "week 2" / "week 3" are not meaningful to external readers in 2026 | Remove all `Status note (week-N)` markers; replace with appropriate "shipped at v0.1.0" / "post-MVP" labels |
| `Day-One Checklist` items that are author-facing (e.g. "Register ONDE trademark — OMPIC + EUIPO") | Useful as an internal checklist; not appropriate for a customer-facing spec | Reduce: keep only the technical items (generate node keypairs, configure etcd, register first producer); move business items to an internal doc |

## Cross-cutting consistency fixes

These are sweeps that apply globally rather than per-section:

| Sweep | Pattern | Replacement |
|-------|---------|-------------|
| Acronym | (no current expansion) | "Open Notarization for Distributed Events" once at first use |
| Module name 1 | "Onde Core" | "Onde Protocol" |
| Module name 2 | "onde-core" | "onde-protocol" |
| Module name 3 | "onde-server" | "onde-store" |
| License | "BUSL" / "Business Source License 1.1" | "proprietary commercial" |
| Org / URL | `github.com/onde-io/*` | `github.com/aryamind-tech/*` |
| Domain | `onde.io`, `verify.onde.io` | `aryamind.ma/onde`, `verify.aryamind.ma` |
| GroupId | `io.onde:*` (open-layer artifacts) | `ma.aryamind.onde:*` (Apache 2.0); proprietary keeps `io.onde:*` |
| Module status | "v1 launch (week N work)" | "v1 (shipped 0.1.0)" or "post-MVP" per current reality |
| SDK | "onde-sdk-java" (single artifact) | "onde-sdk-java-core" (Apache 2.0) + "onde-sdk-java-pro" (proprietary) where relevant |

## Implementability check — pre-write

The prompt's acceptance criterion: every section describing protocol, format, or cryptography
must be precise enough that a Python or Go implementer could produce a byte-compatible
implementation without reading Java code.

The most critical case is the canonical preimage encoding (§3.3 in the proposed outline). I
verified the actual algorithm against `HashComputer.preimage()` (`onde-protocol/src/main/
java/io/onde/protocol/chain/HashComputer.java` lines 110–164):

```
preimage = parent_hash                                    (32 raw bytes)
        ‖ hlc                                             (8 bytes, big-endian signed long)
        ‖ schema_hash                                     (32 raw bytes)
        ‖ producer_key_fingerprint                        (32 raw bytes — SHA-256 of DER SubjectPublicKeyInfo)
        ‖ intended_after_total_bytes                      (4 bytes, big-endian unsigned int = N × 32)
        ‖ intended_after[0..N-1]                          (N × 32 raw bytes; concatenated)
        ‖ payload_length                                  (4 bytes, big-endian unsigned int)
        ‖ payload                                         (payload_length raw bytes)

event_hash = SHA-256(preimage)
```

This is **fixed-layout for the first four fields, then length-prefixed for intended_after and
payload**. NOT generic length-prefixed for every field (the prompt's illustrative description
suggests every field is length-prefixed; reality is more constrained). v3.0 §3.3 must
document the layout exactly as above to satisfy the implementability check.

For payload-by-reference mode (§5.2 in the proposed outline), the `payload` bytes carry the
canonical protobuf encoding of `ContentRef` instead of raw application bytes; mode is
recovered from `schema_hash` (events declaring `ContentRefSchema.SCHEMA_HASH` are
by-reference, all others are inline). The hash chain construction is unchanged — only the
meaning of `payload` differs.

## Summary of Phase 2 work scope

Based on the audit, Phase 2 (the v3.0 write itself) breaks down to:

- **Sections to KEEP substantially** (15): T2, T3, T4, T5, T6.Y, T8, T15, T17, T18, T18.5,
  T19, T22.5, T23, T24, T25, T26, T29, T32 (with line-count column removed), T34 deployment
  specs.
- **Sections to UPDATE** (10): T1 (preimage formula), T6 + T6.X (multi-backup public/internal
  split), T7 (gossip ring deferred), T10 (split shipped vs Pro), T22 (split codec vs write
  builder), T28 (EventSigner in core), T30 (link to OWP_SPECIFICATION.md), T31 (field-6
  placement), T33 (annotation surface vs runtime processors), T34 module taxonomy.
- **Sections to ADD** (~22 new sections per the proposed outline, including §1
  Introduction, §2 Modular Architecture, §3.3 Canonical encoding, §5 Payload Modes, §7 SDK
  Core, §10 Distribution, §11 Versioning, §13 Out of MVP scope, plus appendices).
- **Sections to REDUCE/REMOVE** (~9): T9, T11, T12, T13, T16, T20, T21, T27 — most fold into
  a single §13 "Out of MVP scope" with one paragraph each.
- **Cross-cutting sweeps** (8 grep-replace passes) for module name, license, URL, domain,
  groupId, and status drift.

Estimated v3.0 length: roughly comparable to v2.3 (2,100 lines of running prose) but with
substantially different content distribution — less aspirational/post-MVP detail, more
modular-architecture and distribution detail, more byte-precise cryptographic specification.

## Open decisions for Othman before Phase 2

1. **§T20 Verifiable Read Replicas + S3 Tiering disposition.** v2.3 spends ~120 lines on
   this. It's not shipped. Three options:
   - (a) Move to §13 as a one-paragraph roadmap item.
   - (b) Keep as a forward-looking architecture section in v3.0 body marked "post-MVP roadmap".
   - (c) Remove entirely; the design lives elsewhere (post-MVP design doc).
   Recommendation: **(a)**.

2. **§T9 Event Query Index disposition.** Same question as T20 — not shipped at MVP.
   Recommendation: **(a) move to §13**.

3. **§T11/T12/T13 Aggregation chapters disposition.** Annotation surface ships in core; the
   runtime (`AggregationProducerProcessor`) is in `onde-sdk-java-pro` placeholder. Three
   options:
   - (a) Move all three chapters to §13 as one paragraph "post-MVP".
   - (b) Keep §T11 (workflow / annotation contract) in §7 SDK Core; move §T12 + T13 to §13.
   - (c) Keep all three but mark "annotation surface shipped, runtime post-MVP".
   Recommendation: **(b)** — preserves the developer-experience section's annotation contract
   while flagging the runtime as post-MVP.

4. **§T16 Public Transparency Mode.** Aspirational; no current customer demand; no roadmap
   commitment. Three options: (a) keep one paragraph in §13, (b) remove entirely, (c) keep
   as forward-looking architecture.
   Recommendation: **(b) remove**. The "no shipped customer relationship demands this"
   threshold is the right gate to drop a section from the spec entirely; it can be added back
   to a v3.x release if a customer drives it.

5. **§T34 module-taxonomy block (lines 2106–2142) replacement.** I propose replacing it with
   the canonical 13-row table from STRATEGY_DECISIONS.md §6. Confirm OK to do this verbatim,
   or do you want a different presentation per the spec's audience (e.g., omit the
   "Distribution" column from the spec body and defer to §10)?
   Recommendation: include all four columns (Module / License / Distribution / Status) in
   the spec body so the spec is self-contained.

6. **OWP schema in §T30.** v2.3 inlines the full Protobuf3 schema. Per D26, the canonical
   `OWP_SPECIFICATION.md` (in `onde-verify`) is now the source of truth and the v2.3 inline
   schema is stale. Three options:
   - (a) Replace v2.3's inline schema with a one-paragraph reference + link to the canonical
     OWP_SPECIFICATION.md.
   - (b) Reproduce the canonical v1.0.0 schema inline in v3.0 with a "verified byte-for-byte
     against OWP_SPECIFICATION.md on YYYY-MM-DD" callout.
   - (c) Both: inline the schema for self-contained reading, but with a clear
     "OWP_SPECIFICATION.md is authoritative if these diverge" pointer.
   Recommendation: **(c)**. The spec is read by people who don't have the onde-verify repo
   open; inlining is more useful. The cross-reference is the safety net.

7. **§T28 mTLS deferral status.** v2.3 says "Node-to-node mTLS is deferred to week 3" — this
   is an authoring artefact. What's the actual current status? Has node-to-node mTLS
   shipped at v0.1.0? My read of the code (`io.onde.store.internal.crypto.NodeIdentity`) is
   that node-key generation ships but full mTLS handshake on cluster join is **not yet
   shipped**. v3.0 should reflect what's actually shipped. Confirm.

8. **Day-One Checklist scope.** v2.3 mixes business items (trademark registration, employment
   contract IP review) with technical items (generate node keypairs, configure etcd). Should
   v3.0 keep only technical items and move business items to an internal doc, or keep the
   mixed checklist as-is?
   Recommendation: **technical only** in the customer-facing spec.

## Once Phase 1 is approved

Phase 2 (writing v3.0 as `onde_technical_spec_v3.0.md`) proceeds against the proposed outline
in the prompt, applying:
- The ADD list above as new content
- The drift table above as section-by-section updates
- The REDUCE/REMOVE list as deletions
- The 8 cross-cutting sweeps as global replacements

I'll stop again at the end of Phase 2 (before Phase 3 known-issues fixes are applied) so you
can do a structural review of the v3.0 outline before I commit to detail.

---

## Phase 5 verification (post-write, 2026-05-08)

The grep checks specified in the prompt's Phase 5, run against the finished v3.0 spec
(`docs/onde_technical_spec_v3.0.md`). Section-boundary lookup table for context:

```
§1–§12 normative body  : lines 13–1295
§13 Out of MVP scope   : lines 1296–1317
§14 Appendix A         : lines 1320–1341
§14 Appendix B         : lines 1342–1386
§14 Appendix C         : lines 1387–1426
§14 Appendix D         : lines 1427–end
```

### Negative checks (stale references must not appear in the normative body)

```
$ grep -n "Onde Core" docs/onde_technical_spec_v3.0.md
1467:- Module names: "Onde Core" → "Onde Protocol"; …                  ← Appendix D ✓

$ grep -n "onde-core" docs/onde_technical_spec_v3.0.md
1350:| D13 | onde-core → onde-protocol rename + onde-store extraction  ← Appendix B ✓
1352:| D15 | Server-side classes in onde-core go to onde-store …       ← Appendix B ✓
1467:- Module names: …; "onde-core" → "onde-protocol"; …               ← Appendix D ✓

$ grep -n "onde-server" docs/onde_technical_spec_v3.0.md
1468:  "onde-server" → "onde-store".                                   ← Appendix D ✓

$ grep -n "BUSL" docs/onde_technical_spec_v3.0.md
1353:| D20 | SDK / CLI carry-over BUSL dependency on store-server …    ← Appendix B ✓
1438:- License model corrected: BUSL → proprietary commercial …        ← Appendix D ✓
1469:- License: "BUSL" / "Business Source License" …                   ← Appendix D ✓

$ grep -n "Business Source License" docs/onde_technical_spec_v3.0.md
1469:- License: "BUSL" / "Business Source License" …                   ← Appendix D ✓

$ grep -in "docker hub" docs/onde_technical_spec_v3.0.md
876:Docker Hub** (`STRATEGY_DECISIONS.md` §S10) — images deliver via private container …  ← §8.1 ✓
1175:- **No public Docker Hub at any tier.** …                          ← §10.3 ✓

$ grep -n "canonical CBOR" docs/onde_technical_spec_v3.0.md
1438:  NOT "canonical CBOR" as some earlier prose claimed.             ← Appendix D ✓
```

**All hits accounted for. Zero stale references in the §1–§12 normative body. The two
"Docker Hub" hits in §8.1 and §10.3 are negative-context "No public Docker Hub" warnings,
which is exactly where the prompt's Phase 5 spec said they were allowed.**

### Positive checks (required references must appear)

```
$ grep -c "ma.aryamind.onde" docs/onde_technical_spec_v3.0.md
12

$ grep -c "Open Notarization for Distributed Events" docs/onde_technical_spec_v3.0.md
2     # title block + §1.2

$ grep -cE "length-prefixed|HashComputer" docs/onde_technical_spec_v3.0.md
3

$ grep -c "io.onde.store.internal" docs/onde_technical_spec_v3.0.md
6

$ grep -c "EventSigner" docs/onde_technical_spec_v3.0.md
8

$ grep -c "private direct delivery" docs/onde_technical_spec_v3.0.md
2     # §10.2 + §10.3

$ grep -c "ma.aryamind.onde:onde-protocol" docs/onde_technical_spec_v3.0.md
2     # §6 SDK Core mention + Appendix A coordinates table
```

All positive references present. Phase 5 grep acceptance: **PASS**.

### Golden-vector byte-exactness re-verification

Both vectors in §3.3 of the spec, and both vectors in
`onde-verify-python/tests/fixtures/canonical-vectors.json`, were re-verified against the
Python reference implementation of the §3.3 algorithm. **All four vector instances
(2 spec inline + 2 JSON fixture) reproduce byte-identical preimage bytes and SHA-256
hashes.**

Vector A had a transcription error in the spec's display block (one extra zero byte;
124 bytes instead of 123). The error did NOT affect the SHA-256 (the hash was generated
by the same Python that generated the preimage; the displayed hex was hand-rolled and
inadvertently misaligned). Fixed pre-commit; verified post-fix.

### Cross-reference checks against READMEs

Confirmation that v3.0 module taxonomy matches reality across all 13 repos:

| Repo | Spec match | Notes |
|------|:----------:|-------|
| onde-protocol | ✓ | License, distribution, coordinates align with v3.0 §A + per-repo README |
| onde-verify | ✓ | Same |
| onde-verify-wasm | ✓ | Same |
| onde-sdk-java | ✓ | Apache 2.0; publishing artefact `onde-sdk-java-core` per 07.06 split |
| onde-verify-python | ✓ | Validation-gate test artefact; matches §A |
| onde-witness | ✓ | Proprietary commercial; Kafka adapter at v0.1.0 |
| onde-store | ✓ | Public/internal split per `api-classification-FINAL.md` |
| onde-cli | ✓ | Proprietary (post-09.03 flip) |
| onde-adapters | partial | LICENSE OK; **README still says BUSL** — Finding C-1 |
| onde-connect | partial | LICENSE OK; **README still says BUSL** — Finding C-1 |
| onde-contracts | partial | LICENSE OK; **README still says BUSL** — Finding C-1 |
| onde-sdk-java-pro | ✓ | Post-MVP placeholder; matches §A + §13.9 |
| onde (meta) | ✓ | CC-BY-4.0 + Apache 2.0 |

**Finding C-1 (BUSL stragglers in three READMEs).** `onde-adapters`, `onde-connect`, and
`onde-contracts` README files still reference "Business Source License 1.1" / "BUSL" in
their license sections. Their LICENSE files were updated in 09.03 to the proprietary
commercial template; the README prose was not. This is a follow-up README sweep, not a
v3.0 blocker — the canonical license per repo is the LICENSE file, not the README, and
v3.0 cross-references the LICENSE files rather than the README prose. Logged to
`findings.md` for a follow-up README sweep.

### Implementability check (per prompt Phase 5.3)

For each section describing protocol, format, or cryptography, the implementability
question: "could a Python or Go developer reading only this section produce a
byte-compatible implementation?"

- **§3.3 Canonical encoding** — Yes. The algorithm is given byte-precisely. The
  non-normative Python reference reproduces the algorithm. Two golden test vectors with
  full preimage hex + SHA-256 hash anchor conformance.
- **§3.4 Signature scheme** — Yes. ECDSA-P256 over the preimage with SHA-256, DER-encoded
  signature. The "prehashed equivalence" callout clarifies the language-API choice doesn't
  change wire format.
- **§3.5 HLC** — Wire encoding (big-endian signed int64) is precise; HLC generation
  strategy is correctly out of scope.
- **§3.6 Producer identity** — Yes. `SHA-256(DER(SubjectPublicKeyInfo(public_key)))` is
  byte-precise.
- **§4.1 OWP file structure** — Yes for the envelope; full schema cross-referenced to
  `OWP_SPECIFICATION.md` v1.0.0.
- **§5.2 By-reference payload** — Yes. `ContentRef` schema inline; mode detection
  algorithm given.

**Implementability check: PASS** for the cryptographic-and-format core. 09.06 is the
runtime test.

---

## Phase 5 verdict

The v3.0 spec passes every grep check, every golden-vector byte-exactness check, and the
implementability check. The single follow-up Finding C-1 (BUSL stragglers in three
READMEs) is logged in `findings.md` for a separate README sweep; it does not block v3.0
publication or the validation gate.
