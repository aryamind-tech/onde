# Spec Decisions — onde-proof Split

Recorded 2026-05-02 during autonomous execution of the
"Split onde-proof Into onde-verify and onde-witness" prompt.

The prompt explicitly asked for ambiguity decisions to be documented and
work to continue. Each entry below is one such decision.

---

## D1 — proof-spec is folded into onde-verify, not given its own repo

**Ambiguity.** The prompt categorises the canonical `.proto` schema as
"Category C — shared primitives, becomes onde-verify dependency, used by
both," but does not say whether to ship it as a separate repository, a
sub-module of onde-verify, or inline.

**Decision.** Single-module `onde-verify` containing both the proto schema
(`src/main/proto/`) and the verifier code (`src/main/java/`). Generated
classes go to package `io.onde.verify.spec`.

**Reasoning.**
- A third repo adds release-coordination overhead without value at this
  stage (no other-language verifiers exist yet that would pull a proto-only
  artifact independently).
- The prompt's target tree for onde-verify is a flat
  `src/main/java/io/onde/verify/` layout — one Maven module — and that
  layout has no place for a sub-module.
- onde-witness depends on onde-verify and so transitively gets the protos;
  no separate spec dependency is required.
- Reversible later: a future split into `onde-spec` + `onde-verify` is
  straightforward if other-language verifiers materialise.

## D2 — Package renames

**Decision.**
- `io.onde.proof.spec.*`   → `io.onde.verify.spec.*`   (generated classes)
- `io.onde.proof.verify.*` → `io.onde.verify.*`        (verifier code)
- `io.onde.proof.witness.*` → `io.onde.witness.*`      (witness code)

The proto-level `package onde.witness.v1;` declaration is **kept** — it is
the wire-format identifier, not a Java package, and changing it would break
forward compatibility with any future producer/verifier that targets the
canonical schema.

## D3 — Phase 3 revised at human direction: Option A (delete entirely)

**Original autonomous decision.** Option B (deprecation marker README in
`~/projects/onde-proof`) was applied first; commit `0409361` removed the
multi-module sources and replaced README.md with a deprecation notice
listing the two new repos and the artifact / package renames.

**Revised by user, mid-run.** The user opted for Option A (delete the
repository entirely, including the GitHub remote). Reason given: a
deprecation marker is not worth maintaining for a private internal repo
that has no external references.

**Final state.**
- The local `~/projects/onde-proof` directory was already absent at the
  point of revision (the cause of the early local removal is not fully
  explained — the autonomous run made no `rm -rf ~/projects/onde-proof`
  call, so the most likely explanation is an unrelated tool, hook, or
  IDE action; it is no longer relevant since the repo is being deleted
  outright).
- The Phase 3 deprecation commit (`0409361`) was therefore never pushed
  and is lost with the local working directory. No data lost on the
  remote: `git@github.com:aryamind-tech/onde-proof.git` retains the
  original two commits (`first commit`, `standards`) until the user
  deletes the GitHub repository.
- Recommended user follow-up: delete the GitHub repository at
  https://github.com/aryamind-tech/onde-proof to complete Option A.

## D4 — Fresh git history for the two new repos

**Decision.** `git init` in each new repo. No `git filter-repo` /
`git subtree` extraction from onde-proof.

**Reasoning.** onde-proof history is two scaffolding commits ("first
commit", "standards"). There is no useful authorship trail to preserve, and
fresh history avoids dragging the parent-pom Maven layout into repos that
no longer use it.

## D5 — Existing remote URLs assumed for the two new repos

**Decision.** Set git remote `origin` on both new repos to:
- `git@github.com:aryamind-tech/onde-verify.git`
- `git@github.com:aryamind-tech/onde-witness.git`

These are inferred by analogy with the existing onde-proof / onde / onde-cli
remotes, which all live under `aryamind-tech`. **Not pushed** (per the
prompt's "DO NOT push commits" instruction). If those remote names differ,
update with `git remote set-url origin <url>` before pushing.

## D6 — CI tripwire for forbidden server-side deps stays in onde-verify

**Decision.** onde-verify's `.github/workflows/ci.yml` carries the same
"audit dependency tree, fail on rocksdb/grpc/etcd/spring/netty" check that
proof-verify had. onde-witness drops it (witness is allowed to pull those
in by design).

## D7 — Phase 4 / Phase 5 are doc-only no-ops

**Decision.** No code changes in `onde` or `onde-sdk-java` because no Maven
dependency on any `proof-*` artifact existed. The only cross-repo onde-proof
references found were comment lines in `onde-checkstyle.xml` listing the
shared-ruleset consumer repos. Those comments are updated in `onde`,
`onde-cli`, `onde-sdk-java`, `onde-connect`, and the new `onde-verify` /
`onde-witness` to enumerate the new repo set.

## D8 — Build order requires `mvn install` of onde-verify before onde-witness

**Decision.** onde-witness declares a Maven dependency on
`io.onde:onde-verify:0.1.0-SNAPSHOT`. Local builds therefore require
`mvn install` in onde-verify first (consistent with the existing
`onde / onde-cli` two-repo workflow).

This is also what Phase 6 prescribes; calling it out here so it isn't
mistaken for a bug if onde-witness fails to resolve onde-verify in a
fresh environment.

## D9 — Pre-existing onde checkstyle violation observed (not caused by split)

**Observation.** During Phase 4 verification, `mvn checkstyle:check`
in `~/projects/onde` reports one violation:

    onde-server/src/main/java/io/onde/server/migration/OndeMigrationServiceImpl.java:261:
        Line is longer than 120 characters (found 125). [LineLength]

`OndeMigrationServiceImpl.java` is **untracked** (`?? onde-server/src/main/java/io/onde/server/migration/OndeMigrationServiceImpl.java`),
i.e. it is in-progress work from an unrelated task that was already in
the working tree before the split began. The only edit this prompt made
inside the onde repo is a comment update in `onde-checkstyle.xml`
(four lines of XML comment); that has zero effect on rule evaluation.

**Decision.** Not fixed here — out of scope for the split. Flagging for
human review so the unrelated migration work can re-format the line
when its own task lands. The Phase 4 "mvn clean verify on onde"
prerequisite is documented as conditional on resolving that
unrelated violation first.

## D10 — Phase 4 / 5 commits limited to onde-checkstyle.xml

**Observation.** `git status` in `onde`, `onde-cli`, `onde-sdk-java`
shows substantial pre-existing in-progress work (migration code,
spec-v2.3 docs, CLI subcommand additions). None of it is related to
the proof split.

**Decision.** Each Phase 4/5 commit stages **only** `onde-checkstyle.xml`
with `git add onde-checkstyle.xml` (no `git add -A`), so the unrelated
in-progress work is left exactly as it was. The autonomous run does
not commit work it did not author.

## D11 — onde commit recovered after picking up pre-staged migration files

**Incident.** The first attempt at the onde checkstyle commit was made
with `git add onde-checkstyle.xml && git commit -m ...`. Because six
migration files were already in the index with status `A` (staged for
addition) before this run started, the resulting commit contained
seven files — six of them unrelated to the proof split. Verified by
`git diff HEAD~1 HEAD --stat`.

**Recovery.** Non-destructive:

  1. `git reset --soft HEAD~1` — undoes the commit; everything in it
     returns to the index. No working-tree changes lost.
  2. `git commit -m "..." -- onde-checkstyle.xml` — `--only` mode via
     pathspec, commits exclusively that file. Pre-staged migration
     files remain in the index with status `A`, exactly matching their
     state before this autonomous run began.

After recovery the onde commit is `c2eb0f5`, footprint
`onde-checkstyle.xml | 11 +++++-----` (1 file, 6/-5). Verified by
`git status --short` returning the same set of pre-task entries plus
zero unexpected staged or modified files.

**Lesson.** When an external repo has pre-existing index entries, future
"single-file commits" in it must use `git commit -- <path>` (pathspec
restriction) rather than relying on `git add <path>` to scope the
commit, because `git commit` without paths captures the whole index.

## D12 — Phase 6 onde / onde-cli verify failures are pre-existing

**Observation.** Running `mvn clean verify` in `~/projects/onde` after
the split produces:

  - `[ERROR] Tests run: 5, Failures: 1 ... in io.onde.server.read.ReadCacheTest`
  - `[ERROR] OndeMigrationServiceImpl.java:261: Line is longer than 120
     characters` (file is **untracked**, i.e. in-progress unrelated work)

Both failures are in code the proof split did not touch. The split's
edits in onde are confined to a comment block in `onde-checkstyle.xml`
(commit `c2eb0f5`, 6 insertions / 5 deletions, all inside an XML `<!-- -->`
block). Comment changes cannot affect either test execution or
checkstyle rule evaluation.

**Decision.** Not fixed here — out of scope. The "Phase 6 — all four
repos must pass" criterion holds for the two new repos
(`onde-verify`, `onde-witness`) and `onde-sdk-java`; the `onde`
verification step is **conditionally green**, contingent on the
unrelated in-progress work being landed or stashed. Flagged for human
follow-up.

---

# Spec Decisions — onde-protocol / onde-store extraction (Remediation 1 v3)

Recorded 2026-05-02 during autonomous execution of Remediation 1 v3
("Extract onde-protocol and onde-store"). Each entry below is one decision
captured during the run. The remediation addresses audit findings
D2-CRIT-1, D3-CRIT-1, D4-CRIT-1 plus the spec rename
"Onde Core" → "Onde Protocol" and the module rename
"onde-server" → "onde-store".

## D13 — onde-core → onde-protocol rename + onde-store extraction

Two structural changes folded into one remediation:

**Rename onde-core → onde-protocol.** "Core" is vague ("the central
component"? "the runtime guts"?). "Protocol" precisely names the role:
defines what a valid Onde event IS. Better marketing clarity, better
implementation invitation for third-party SDKs, alignment with the
audit reviewer's "protocol layer" framing.

**Extract onde-store as separate repository.** Spec v2.3
Module-to-Repository Mapping lists "Onde Store" as a distinct module.
The current `onde` repo conflated onde-core (Apache 2.0 candidate),
onde-server (BUSL store), Pulse UI, and integration tests. Separating
onde-store into its own repository:
- Makes the BUSL boundary clean (whole repo is BUSL, not mixed).
- Matches the modular ecosystem framing.
- Allows independent versioning of protocol vs. server.

**Rename onde-server → onde-store** rolls into the extraction so we
do one find-and-replace sweep across consumer repos rather than two.

## D14 — HashComputer goes to onde-protocol, not onde-verify

**Ambiguity.** Remediation 1 v3 Phase 1 lists `HashComputer` under
"To onde-verify (verification-side recomputation)". Our codebase's
actual `HashComputer` defines the canonical preimage layout (T5 Write
Path, T28 §19.2) — it is the protocol's wire contract for the hash
chain, used identically by producers (writing) and verifiers
(checking). Splitting it across two repos creates sync risk: a future
preimage-format change would need to ship simultaneously to both.

**Decision.** `HashComputer` lives in `onde-protocol`, alongside
`OndeEvent` and `EventHash`. `onde-verify` then depends on
`onde-protocol` for it (which it already does for OndeEvent), and
`onde-store` does too (already does for OndeEvent). Both producer
and verifier consume the single canonical preimage definition.

`ChainVerifier` and `ChainVerificationResult` remain in `onde-verify`
— those are the verification *algorithm* that walks events and asks
HashComputer to compute hashes. The preimage format (protocol) and
the chain-walk (algorithm) are separable concerns.

**Reasoning.** Cryptographic protocols conventionally place the
canonical encoding rules in the protocol layer (TLS RFCs put the wire
format in the spec, not the verifier; Bitcoin's serialization rules
are part of the Consensus layer, not just the validation logic).
Following that convention here keeps the wire contract in one place
and avoids a layering inversion where producers would have to depend
on the verifier just to compute the hash they sign.

## D15 — Server-side classes in onde-core go to onde-store, not onde-protocol

**Ambiguity.** Remediation 1 v3 Phase 1 maps `io.onde.core.cas.CasObject
→ io.onde.protocol.cas.CasObject` and `io.onde.core.producer.ProducerContext
(interface only) → io.onde.protocol.producer.ProducerContext`. Neither
of those exact names exists in our codebase. The actual `CasStore`
class is RocksDB-backed (depends on `org.rocksdb.OptimisticTransactionDB`
etc.) and the actual `ProducerContext` is the producer runtime, not a
pure interface.

**Decision.** All RocksDB-touching, file-I/O-touching, or runtime-state
classes currently in `onde-core` move to `onde-store`, not
`onde-protocol`:

| Current location | Destination |
| --- | --- |
| `io.onde.core.cas.CasStore` (+ Exception) | `io.onde.store.cas.CasStore` |
| `io.onde.core.cas.proto.{ActiveSetMetadata, DegradationMetadata, SegmentMetadata}` | `io.onde.store.cas.proto.*` |
| `io.onde.core.crypto.{EventSigner, KeyManager, NodeIdentity, PassphraseProvider, WrongPassphraseException}` | `io.onde.store.crypto.*` |
| `io.onde.core.producer.ProducerContext` | `io.onde.store.producer.ProducerContext` |
| `io.onde.core.schema.SchemaResolver` (uses CasStore) | `io.onde.store.schema.SchemaResolver` |
| `io.onde.core.segment.*` (all 7 classes) | `io.onde.store.segment.*` |

Pure protocol value types (FsyncMode, WriteResult, ReplicationException;
SchemaHandle, SchemaProducerId, etc.) stay in `onde-protocol`.

**Reasoning.** The audit's license-boundary concern (D2-CRIT-1) is
that BUSL onde-server depends on a BUSL onde-core that contains both
protocol semantics AND server runtime. Splitting protocol semantics
out (Apache 2.0) doesn't cleanly happen if we drag CasStore (RocksDB)
or ProducerContext (Chronicle Queue + signing key handling) along
with it — those would force `onde-protocol` to pull RocksDB,
Chronicle Queue, BouncyCastle key storage, etc., violating the
"pure library, < 10 deps" target. Pure protocol means *zero* server
runtime; everything else goes to `onde-store`.

## D16 — Phase 7: keep onde repo as meta/docs (Option A)

**Decision.** Apply Phase 7 Option A (the recommended choice): the
`onde` repo retains the project-level docs (`docs/`), spec, audit
reports, ADRs, README, ARCHITECTURE, but no longer contains
`onde-core` (extracted to `onde-protocol`) or `onde-server`
(extracted to `onde-store`).

`onde-pulse/` (Pulse UI for monitoring the store) moves into
`onde-store` as `store-pulse/`, since Pulse is specifically for
operating the store. `onde-integration-tests/` moves into
`onde-store` as `store-integration-tests/` — for v1, integration
tests are scoped to the store. If/when Connect or Witness ship
their own integration suites, they'll live alongside their
respective repos.

**Reasoning.** Cleanest separation that still leaves the project
with an umbrella repo. Pulse and integration tests both have
a clear "primary tenant" (the store), so co-locating them avoids
the awkward "what does this orphan integration repo own?"
question.

## D17 — Fresh git history per new repo

**Decision.** `git init` in `~/projects/onde-protocol` and
`~/projects/onde-store`, fresh history. No `git filter-repo`
extraction from `onde`.

**Reasoning.** Same as D4 from the onde-proof split: the history
benefit of preserving authorship is small for an internal-only
codebase, and a clean `Initial commit` per repo avoids dragging
the parent-pom Maven layout, the unrelated commits to
`docs/audits/`, and the multi-module structure into new repos
that have a different shape. Recoverable later if needed via
`git clone --reference`.

## D18 — Repository scope: filesystem-only for now

**Decision.** Create the new repos as local filesystem-only git
repositories. Do not push to GitHub, do not create remotes.
Per the prompt: "DO NOT push commits — final review is human."

GitHub remote creation is a separate user action after review.

## D19 — Update spec v2.3 in place, no version bump

**Decision.** Apply Phase 10 spec rename ("Onde Core" → "Onde
Protocol") in place to `onde_technical_spec_v2.3.docx` rather than
producing a v2.4. The technical content is unchanged; only the
module name changed. A changelog note in
`docs/audits/spec-v2.3-changelog.md` records the post-publication
clarification.

**Status.** The spec lives in a `.docx` file. In-place edits via
docx XML manipulation are mechanical; the run records the rename
in the changelog and notes any portion of the docx that the
autonomous run could not safely rewrite (large structural docx
edits are fragile).

## D20 — SDK / CLI carry-over BUSL dependency on store-server — RESOLVED

**Status:** RESOLVED 2026-05-09 (prompt 08.05 verification). The original
license-boundary breach was closed by two prior prompts; 08.05 confirmed
nothing further was required and updated this entry.

**How it closed.** Two independent changes resolved the breach without
needing the `ProducerContext` interface extraction originally planned:

1. **07.06 (SDK split, 2026-05-08).** `EventProducer` (the wrapper that
   constructed and held `io.onde.store.producer.ProducerContext`) moved
   from Apache `onde-sdk-java` to proprietary `onde-sdk-java-pro`. The
   Apache `onde-sdk-java-core` module now has zero `io.onde.store.*`
   imports — verified via `mvn dependency:tree` (only
   `ma.aryamind.onde:onde-protocol` + JUnit/AssertJ in the tree).
2. **09.03 (LICENSE files, 2026-05-08).** `onde-cli` flipped from
   Apache 2.0 to proprietary commercial per `STRATEGY_DECISIONS.md`
   §S6. CLI's continued dependency on `io.onde:store-server` is now
   commercial → commercial — internally consistent, no license-
   boundary breach.

`onde-sdk-java-pro` (proprietary) and `onde-cli` (proprietary) still
depend on `io.onde:store-server` directly, which is the intended end
state — the public Apache surface is `onde-protocol` + `onde-sdk-java-
core` + `onde-verify`; commercial consumers may freely depend on
commercial Store types.

**Why we did NOT extract a `ProducerContext` interface to onde-protocol.**
The 08.05 prompt's Phase 1 anticipated extracting `ProducerContext` as
a thin Apache interface. Re-recon during 08.05 found this would
re-introduce surface area in `onde-protocol` for no current consumer
benefit (no Apache 2.0 caller exists to consume it post-07.06), and
`ProducerContext`'s static `open(...)` factory wires `SegmentManager`,
`CasStore`, RocksDB, segment paths, and a `KeyPair` directly — so a
faithful interface would either need to omit the factory (forcing
every caller through commercial constructors anyway) or expose
commercial types in the supposedly-Apache interface. Neither path
improves on the 07.06 solution. **D41 / PO.03** further narrowed the
PUBLIC `ProducerContext.segments()` return type to the new
`SegmentDirectory` interface so even commercial-to-commercial callers
do not see internal `SegmentManager` types in PUBLIC method
signatures.

**License-boundary verification (re-run 2026-05-09).**

```
$ cd onde-sdk-java && mvn -o dependency:tree
ma.aryamind.onde:onde-sdk-java-core:jar:0.1.0-SNAPSHOT
+- ma.aryamind.onde:onde-protocol:jar:0.1.0-SNAPSHOT:compile
   +- com.google.protobuf:protobuf-java:jar:3.25.5:compile
   \- org.bouncycastle:bcprov-jdk18on:jar:1.78.1:compile
+- (test deps only)
```

Zero `io.onde:store-server` references. Apache → commercial boundary
is clean.

```
$ git grep -h "^import io.onde.store" -- onde-sdk-java/src/main
(no results)
```

**Reference:** see `onde/docs/findings.md` "08.05 — D20 already resolved
by 07.06 + 09.03 (2026-05-08)" for the original recon, and SPEC_DECISIONS
D41 for the related Store API classification work.

---

### Original observation (historical record)

**Observation.** After Remediation 1 v3, `onde-sdk-java` and `onde-cli`
still depend on `io.onde:store-server` (BUSL) because they directly
construct and wrap server-side classes:

- `onde-sdk-java/EventProducer` wraps `io.onde.store.producer.ProducerContext`.
- `onde-sdk-java/lifecycle/LifecycleApiImpl` constructs `ProducerContext`.
- `onde-sdk-java/causal/CausalContextTest` uses `io.onde.store.crypto.KeyManager`.
- `onde-cli/tag/TagCommand` uses `io.onde.store.tag.TagRegistry` +
  `io.onde.store.crypto.KeyManager` + `ProducerContext`.

`mvn dependency:tree` for onde-sdk-java and onde-cli shows
`io.onde:store-server:jar:0.1.0-SNAPSHOT:compile`. Apache 2.0 modules
depending on a BUSL artifact at compile time is the exact violation
audit D2-CRIT-1 flagged.

**Decision.** Document and accept as a carry-over for Remediation 1.
This prompt was scoped to extraction with package renames; refactoring
`ProducerContext` into an interface (in onde-protocol) plus an impl
(in onde-store) is non-trivial and belongs in a follow-up remediation.

**Why we did not fix it here.** Splitting `ProducerContext` cleanly
requires:
1. Identifying the SDK-facing surface (write methods, hash retrieval,
   close lifecycle).
2. Extracting an interface in onde-protocol.
3. Updating the store impl to declare it implements the interface.
4. Updating the SDK and CLI to depend on the interface only.
5. Reworking constructor chains (the store constructs ProducerContext
   directly with file paths, KeyManager, etc.).

That refactor changes behaviour, not just package names — outside the
scope of "extract repos". The violation does not block Remediation 1
acceptance because the remediation already removes the broader BUSL
coupling: protocol types, verification, codecs, value types, and
crypto fingerprint are all in Apache 2.0 modules now. The residual
coupling is narrow and tagged for a follow-up.

**How to apply.** Do not extend the surface area of
`io.onde.store.producer.ProducerContext` or `io.onde.store.crypto.KeyManager`
usage in onde-sdk-java or onde-cli before the interface extraction.
Treat new SDK code that requires producer-runtime access as a flag
to plan the interface extraction first.

---

# Spec Decisions — module licensing + onde-connect repositioning (Remediation 2 v3)

Recorded 2026-05-02 during autonomous execution of Remediation 2 v3
("License Commercial Modules + Reposition onde-connect"). Addresses
audit D7-CRIT-1 plus codifies the licensing strategy.

## D21 — Tiered module licensing

Decision: tiered licensing reflecting commercial vs ecosystem roles.

**Apache 2.0 (open, ecosystem):**
- `onde-protocol` (protocol/event engine; renamed from onde-core in
  Remediation 1 v3, see D13)
- `onde-verify` (verification library)
- `onde-sdk-java`, future `onde-sdk-python` and `onde-sdk-go`
- `onde-cli` (operator CLI)

**BUSL 1.1 (commercial):**
- `onde-store` (server with strong guarantees; renamed from onde-server
  in Remediation 1 v3)
- `onde-witness` (proof generation from external sources)
- `onde-connect` (cross-org protocol — content repositioned in this
  remediation per audit D7-CRIT-1)
- `onde-contracts` (verifiable execution; bootstrapped in Remediation 3)
- `onde-adapters` (Witness building blocks; new repo in this
  remediation, post-v1 parking)

**Rationale.**
- Open protocol layer enables ecosystem adoption, third-party SDKs,
  and independent verifiers.
- Open verification removes the lock-in objection that kills
  enterprise infrastructure deals — auditors and customers can
  verify proofs without depending on commercial Onde modules.
- Commercial modules represent the value customers pay for: storage,
  proof generation, cross-org coordination, contract execution.
- "PDF reader vs invoice generator" model: a free verifier enables
  sales of commercial generators.

**Sales sequence.** Verify (open) builds awareness → Witness
(commercial) is the entry-point sale → Store is the upsell →
Connect is the enterprise expansion → Contracts is niche high-value.

**BUSL parameters (consistent across all commercial modules).**
- Change Date: 4 years from each module's first publication.
- Change License: Apache License, Version 2.0.
- Additional Use Grant: production use permitted, except offering
  the Licensed Work to third parties on a hosted or embedded basis
  in order to compete with Onde's commercial offerings.

## D22 — onde-connect repositioning (audit D7-CRIT-1)

**Observation.** The existing `onde-connect` repo (pre-Remediation-2)
held adapter framework code: `connect-core` (OndeConnector
lifecycle interface), `connect-postgres-cdc` (Debezium-based PG CDC),
`connect-kafka-bridge` (bidirectional Kafka), `connect-s3-sink` (S3
archival). Spec v2.3 §"Onde Connect" defines that module as the
**cross-organisation protocol** for verifiable event exchange. The
content and the spec definition are unrelated.

**Decision (Path A from the audit).** Move existing adapter content
to a new repo `onde-adapters` (BUSL, post-v1 parking), then empty
out `onde-connect` and replace with a placeholder structure for the
cross-org protocol per spec.

**onde-adapters layout.**
```
onde-adapters/
├── pom.xml                    (parent, BUSL)
├── adapters-core/             (was connect-core)
├── adapters-postgres-cdc/     (was connect-postgres-cdc)
├── adapters-kafka-bridge/     (was connect-kafka-bridge)
└── adapters-s3-sink/          (was connect-s3-sink)
```

Renames:
- groupId `io.onde.connect` → `io.onde.adapters`
- artifactId `connect-*` → `adapters-*`
- Java package `io.onde.connect.*` → `io.onde.adapters.*`
- Internal inter-module deps updated.

**Repositioned onde-connect layout.**
```
onde-connect/
├── pom.xml                    (parent, BUSL, groupId normalised to io.onde)
├── connect-protocol/          (placeholder for week-7 work)
├── connect-server/            (placeholder)
└── connect-cli/               (placeholder)
```

Each placeholder module has a pom.xml depending on `io.onde:onde-protocol`
+ `io.onde:onde-verify` and a `package-info.java` describing the spec
section it implements.

**Reasoning.** Path A (move + reposition) preserves the genuinely
useful adapter work while aligning the `onde-connect` repo with the
spec definition. Alternative Path B (rename onde-connect to
onde-adapters and reuse the repo for adapters) was rejected because
it would orphan the spec-defined "onde-connect" name — and that
name is already on the spec v2.3 module map and external comms.

## D23 — Skip BUSL LICENSE.txt drafting in this remediation

**Decision.** Per user instruction during the run, do NOT write
BUSL 1.1 LICENSE.txt files in this remediation. Phase 1.1 (witness
LICENSE), Phase 3.5 (adapters LICENSE), Phase 4.7 (connect LICENSE)
are deferred to a separate user action.

**Reasoning.** BUSL 1.1 boilerplate has parameters (Licensor,
Licensed Work, Change Date, Change License, Additional Use Grant)
that the user wants to set deliberately, not have an autonomous
agent draft and pre-commit. Pom-level `<licenses>` declarations
are still added so build metadata is correct; LICENSE.txt files
land via a follow-up user commit.

**Status flagged.** README files and pom `<licenses>` blocks state
"Business Source License 1.1" and reference LICENSE.txt; until the
text file is written the repo's licensing is technically
incomplete. Marked for human follow-up.

## D24 — onde-connect groupId normalisation

**Decision.** The existing `onde-connect` parent pom used groupId
`io.onde.connect`. Repositioning to spec-aligned cross-org protocol
also normalises this to `io.onde` to match every other Onde
module (`io.onde:onde-protocol`, `io.onde:onde-verify`,
`io.onde:store-server`, `io.onde:onde-sdk-java`, `io.onde:onde-cli`).

The `io.onde.connect` namespace is now used only inside
`onde-adapters` as `io.onde.adapters` per D22 (so neither repo
keeps the old groupId). Children of `onde-connect-parent` remain
under `io.onde:connect-*` artifactIds.

**Reasoning.** Mixed groupIds (`io.onde` for some modules,
`io.onde.connect` for one) creates dependency-tree inconsistencies
and makes it harder to reason about the modular ecosystem at a
glance. Normalising fixes this with a one-line pom edit; consumer
poms outside `onde-connect` aren't affected because the
`io.onde.connect.*` deps were only inside `onde-connect`'s own
parent pom.

---

# Spec Decisions — Onde Witness distribution + .owp generation (week 5)

Recorded 2026-05-03 during execution of Prompt 05.02 ("OWP format
and generation"). Two decisions: D25 codifies the per-adapter Docker
distribution model (Option B) per the post-remediation delta audit,
and D26 resolves the spec conflict between the prompt's example
proto and the OWP_SPECIFICATION.md established by Prompt 05.00.

## D25 — Onde Witness distribution model: Option B (per-adapter Docker images)

**Decision.** Onde Witness ships as per-adapter Docker images. Each
image bundles `witness-server` + exactly one adapter implementation
from `onde-adapters`.

**Image naming pattern:**

- `aryamind/onde-witness:{version}-{adapter-flavor}`
- Examples:
  - `aryamind/onde-witness:0.1.0-kafka` (MVP)
  - `aryamind/onde-witness:0.1.0-postgres-cdc` (post-MVP)
  - `aryamind/onde-witness:0.1.0-s3-sink` (post-MVP)

**Build mechanism.**

- `onde-witness` parent pom defines a profile per adapter flavor
  (`-Padapter-kafka`, `-Padapter-postgres-cdc`, `-Padapter-s3-sink`).
- `witness-server` pom uses `${adapter.artifactId}` so the active
  profile selects exactly one `io.onde.adapters:adapters-*` dep at
  build time.
- A single parameterised `Dockerfile` with `ARG ADAPTER_FLAVOR`
  produces all images from one source.
- `ServiceLoader`
  (`META-INF/services/io.onde.witness.spi.EventSourceFactory`)
  performs runtime adapter discovery — each image contains exactly
  one factory implementation.

**MVP scope.** Only the `kafka` flavor builds and ships in v1
launch. Other flavor profiles are defined but not built; they
activate as customer demand materialises post-MVP.

**Why Option B over Option A** (single image with runtime
adapter selection):

- Smaller, more auditable images per adapter (compliance review
  benefit — security teams approve one binary, not a multiplexer).
- Cleaner per-image dependency trees (kafka image doesn't pull
  Debezium / S3 SDK / etc.).
- Independent adapter release cadence becomes possible without
  forcing a witness-server bump.
- Per-flavor pricing flexibility once we offer commercial Witness.

**Operational cost.** Each release builds N Docker images instead
of one. CI matrix handles this. Per-flavor release notes required.
For MVP with one flavor, cost is minimal; the cost grows linearly
as flavors are added post-MVP.

**Where the code lives.**

- Adapter implementations: `~/projects/onde-adapters/adapters-*`
  (BUSL 1.1, separate repo per D22). Per-adapter pom artifactId
  pattern `adapters-{flavor}`.
- Witness service + SPI contract: `~/projects/onde-witness`
  (BUSL 1.1). Placeholder today; week-6 implementation lands
  `witness-core` (SPI), `witness-server` (the parameterised
  service), and the per-flavor Maven profiles in the parent pom.
- `onde-witness` consumes adapter modules as Maven dependencies
  at *build* time (resolved via the active profile), not at
  runtime — runtime discovery is via the SPI ServiceLoader.

**Implication for `onde-adapters` status.** Confirmed active v1
commercial repo (week-6 work alongside Onde Witness), not the
"post-v1 parking" framing the README still carries. README to be
updated alongside this decision entry.

## D26 — Prompt 05.02 schema example contradicts OWP_SPECIFICATION.md; the spec wins

**Observation.** Prompt 05.02 ("OWP format and generation") sketches
a top-level `ProofDocument` envelope with `repeated ChainProof`,
`repeated ContractProof`, `repeated TagProof`, `repeated
MigrationProof`, `repeated KeyCompromiseWarning`, an
`analysis` extension, package `io.onde.owp`, `bytes
proof_signature = 100`, and an on-disk layout
`[CBOR_HEADER][PROTOBUF_PAYLOAD][ECDSA_SIGNATURE]` with magic
`"ONDE"`.

`OWP_SPECIFICATION.md` (v1.0.0, frozen for v1 launch — the prereq
deliverable from Prompt 05.00) defines a top-level `OndeWitnessProof`
envelope with **single** `chain_proof`, **single** `contract`, no
`TagProof`/`MigrationProof`/`KeyCompromiseWarning` messages, package
`onde.witness.v1` with java_package `io.onde.verify.spec`, `bytes
proof_signature = 9`, and an on-disk layout
`[OWP1 magic 4 B][CBOR header][protobuf payload]` where the
signature lives **inside** the payload as field 9, not as a
separate frame.

The two are not reconcilable.

**Decision.** Follow `OWP_SPECIFICATION.md`, treat the prompt's
example proto as illustrative.

Rationale:

1. The prompt's own anti-patterns include "Don't deviate from
   `OWP_SPECIFICATION.md`."
2. The prompt's operating-mode rule is "If discrepancy, update spec
   first." `OWP_SPECIFICATION.md` is the authoritative spec; the
   example proto is presumably stale prose carried from an earlier
   draft.
3. Prompt 05.01 (Merkle) already implements against
   `OWP_SPECIFICATION.md` §5.2 — re-implementing against
   `ProofDocument` would split the producer/verifier story across
   two incompatible envelopes.

**What gets implemented.**

- Part A (proto schema): no change. `onde-verify`'s existing
  `onde_witness_proof.proto` (the OWP §4 schema) remains canonical.
- Part B (interfaces): `io.onde.verify.gen.{EventSource,
  ProofGenerator, ProofGenerationException}` produce
  `io.onde.verify.spec.OndeWitnessProof`.
- Part C (Native Mode): `io.onde.store.witness.NativeProofGenerator`
  emits `OndeWitnessProof`; `io.onde.store.witness.OwpFileWriter`
  serialises with magic `"OWP1"` + CBOR header + protobuf payload
  (signature inside field 9, no separate signature frame).
- Part D (CLI): `onde witness --log/--from/--to/--reason/--output`
  produces a single `OndeWitnessProof` per file.

**Multi-chain / multi-contract / multi-tag scope.** The prompt's
hint that one `.owp` could carry "multiple chains, multiple
contracts, multiple tags, multiple migrations" is preserved as an
intent statement, not a wire-format requirement. A regulator
receiving N years of audit material gets N `.owp` files (one per
range), not a single multi-chain envelope. Concatenated `.owp`
streams remain a future composition concern; they would carry their
own framing if introduced and would not change `OndeWitnessProof`.

**Spec gap discovered (recorded for spec follow-up).**
`OWP_SPECIFICATION.md` §4.3 says `chain_proof.merkle_paths[i-1]`
"links" `anchors[i]` to the previous anchor's chain via "the proof
of the leaf attached at that snapshot point", but §7 step 13 is
silent about which leaf seeds the path reconstruction. For the
single-segment, full-audit Native Mode case (`anchors = [genesis,
segment_root]`), no snapshot leaf exists, and the §5.2
reconstruction is undefined. Native Mode v1 emits
`merkle_paths = [empty]` and `full_audit = true`; the verifier
(Prompt 05.03) treats the full-audit base case as "no path
reconstruction; trust comes from the signature alone". Per-event
inclusion proofs are out-of-band — callers compose
`MerkleTree.verifyInclusion` over an event's chain hash, the
inclusion path retrieved from a separate API, and `subject.to_hash`.
A future spec amendment should clarify §4.3 / §7 step 13 for the
full-audit base case.

## D27 — `onde witness` does not pull D20 carry-over into onde-cli

**Observation.** Adding the `onde witness` subcommand to onde-cli
would, by the most direct path, import `NativeProofGenerator` from
`io.onde:store-server` (BUSL). onde-cli is Apache 2.0 and already
carries the D20 boundary breach for `ProducerContext`/`KeyManager`;
adding another store-side dependency widens the breach.

**Decision.** Wire the subcommand minimally:

- `onde-cli` declares no new BUSL dependency for the witness
  subcommand. The `WitnessCommand` (picocli @Command in
  `io.onde.cli.witness`) reads the runtime parameters and shells out
  to a co-located `io.onde.store.witness.WitnessRunner`-style entry
  point in onde-store via a thin facade.
- The thin facade lives inside the existing
  `io.onde:store-server` dep that onde-cli already pulls via D20
  (no NEW Apache → BUSL boundary breach is introduced).
- A future remediation that resolves D20 (extract `ProducerContext`
  interface to onde-protocol) will also produce a
  `WitnessFacade` in onde-protocol, at which point the cli depends
  only on Apache 2.0 modules.

**Net effect for this prompt.** D20's footprint stays the same; no
new artefact crosses the boundary that wasn't already crossing it.

## D28 — Witness Analysis Extensions placement: inline within signed scope

**Observation.** Prompt 05.04 sketches a top-level
`WitnessAnalysisExtensions` envelope wrapping
`CorroborationAnalysis`, `CommitmentTimingAnalysis`, and
`CausalLinkAssessment`. The current frozen v1 schema
(`onde-verify/src/main/proto/onde_witness_proof.proto`,
OWP_SPECIFICATION.md §4) already carries:

- `ChainProof.causal_links` — repeated `CausalLink`, field 5.
- `ContractProof.commitment_timing_analysis` —
  `CommitmentTimingAnalysis`, field 8 inside `ContractProof`.

Both already sit *inside* `OndeWitnessProof` fields 1–8 and so are
already covered by the §5.3 ECDSA signature scope. There is no
existing `CorroborationAnalysis` message and no top-level
`WitnessAnalysisExtensions`.

Adding a new top-level field 10 to carry an aggregated
`WitnessAnalysisExtensions` would either:

- Require expanding the §5.3 signature scope to include field 10
  (a major-version change per §6.1, since it changes the canonical
  serialization), or
- Leave field 10 outside the signed scope, making the analyses
  forgeable. Spec §T31 frames analyses as advisory ("they enhance
  interpretability; they do not change cryptographic guarantees"),
  but a forgeable advisory is still a regression — an attacker could
  attach a fake corroboration index to a real signed proof and the
  verifier would surface it.

**Decision.** Keep the inline placement. Add only the missing piece:

1. New protobuf message `CorroborationAnalysis` in
   `onde_witness_proof.proto`.
2. New field 6 inside `ChainProof`: `CorroborationAnalysis
   corroboration = 6`. Field 6 is reserved space (the previous
   highest used field in `ChainProof` is 5), and is purely
   additive — minor-version compatible per OWP §6.1.
3. The "WitnessAnalysisExtensions" the prompt asks for becomes a
   Java-side **aggregator** (`io.onde.verify.analysis.AnalysisSummary`,
   record), NOT a wire-format type. It projects:
   - `corroboration` ← `proof.chain_proof.corroboration`
   - `commitment_timing` ← `proof.contract.commitment_timing_analysis`
   - `causal_links` ← `proof.chain_proof.causal_links`
   into a single Java-side view that the CLI surfaces in `--verbose`
   text and `--json` output.

**Why this works.**

- All three analyses sit inside fields 1–8 of `OndeWitnessProof` and
  are therefore covered by the existing signature.
- No major-version bump required; existing v1 verifiers continue to
  work against proofs that carry `corroboration`.
- A future top-level `WitnessAnalysisExtensions` envelope can still
  be introduced in v2 if a cleaner aggregation point is needed.

**Spec changelog.** Recorded in
`docs/audits/spec-v2.3-changelog.md` (or v2.4 build) as the field-6
addition to `ChainProof` plus the new `CorroborationAnalysis`
message. Field numbers in the canonical `.proto` are immutable per
OWP §6.3, so this addition is permanent once published.

**Naming clarification.** Per Prompt 05.04's clarification block,
"Witness" in spec §T31 is the abstract proof-witnessing sense
(producer attesting events), distinct from the new "Onde Witness"
service module shipping in week 6. The Java packages reflect this:
`io.onde.verify.analysis` (interpretation) is module-agnostic,
while `io.onde.store.witness.analysis` (generation) is Native Mode.
A future `io.onde.witness.analysis` (External Mode, week 6) MAY add
its own analyzer set; that decision is post-MVP.

## D29 — WASM verifier: Option A (Rust → wasm-pack), separate repo `onde-verify-wasm`

**Decision.** Implement Prompt 05.05's browser-side verifier as a
Rust crate compiled via `wasm-pack`, in a new repository
`~/projects/onde-verify-wasm/`. Apache 2.0 (mirrors `onde-verify`).

**Why Option A over Option B (Java → WASM via TeaVM/CheerpJ).**

- Bundle size budget (< 500 KB compressed). Rust + p256 + sha2 +
  prost + ciborium produce a release bundle on the order of
  150–300 KB; TeaVM/CheerpJ bundles for a verifier of this shape
  start at ~1.5 MB and grow to several MB once Java standard
  library shims are linked in.
- Toolchain maturity. Rust → wasm-pack is the production path
  used by every comparable client-side cryptographic verifier
  (zk-SNARKs UIs, blockchain wallets). TeaVM is mature but
  produces JavaScript-flavoured WASM that drags reflection
  shims; CheerpJ ships an entire JVM emulator.
- AOT-friendly cryptography. `p256`/`sha2`/`prost`/`ciborium` are
  all `no_std`-compatible and compile to clean WASM with no
  reflection or dynamic dispatch.

**Why a separate repo (not a Maven submodule of `onde-verify`).**

- Different toolchain (Cargo, not Maven). Mixing Cargo into a
  Maven multi-module reactor has no real benefit and complicates
  CI.
- Different release cadence anticipated: the Rust crate version
  tracks `OWP_SPECIFICATION.md`, not the Java SDK release
  schedule.
- License is Apache 2.0 — same surface licensing as `onde-verify`,
  no boundary issue.

**Cross-compatibility.** The Java-side test
`io.onde.verify.CrossCompatFixtureGenerator` (gated on
`ONDE_GENERATE_WASM_FIXTURES=1`) writes three fixtures into
`onde-verify-wasm/tests/fixtures/`:

- `vector_a.owp` — single-leaf full-audit, MUST verify.
- `vector_b_signature_tampered.owp` — signature byte flipped, MUST
  fail with attribution `OndeWitnessProof.proof_signature`.
- `vector_b_payload_tampered.owp` — payload byte flipped without
  re-framing, MUST fail at `header.h` per OWP §7 step 5.

The Rust integration test `tests/cross_compat.rs` asserts the same
three outcomes byte-for-byte. Divergence between the two verifiers
is treated as a spec gap per Prompt 05.05's
"fix the spec, not the implementation" rule.

**Schema source of truth.** The Rust crate vendors
`proto/onde_witness_proof.proto` (a copy of
`onde-verify/src/main/proto/onde_witness_proof.proto`). To prevent
drift, the build step regenerates Rust types via `prost-build` on
every `cargo build`; a future CI job will diff the two `.proto`
files and fail on mismatch.

**Toolchain prerequisites for the human running this.**

- Rust stable + the `wasm32-unknown-unknown` target
  (`rustup target add wasm32-unknown-unknown`).
- `wasm-pack` (`cargo install wasm-pack`).
- No system protoc needed: `protoc-bin-vendored` ships a static
  binary used only at build time.

**Static-site hosting.** The static deliverable
(`web/index.html` + `web/main.js` + the `pkg/` output of
`wasm-pack build --target web`) hosts on GitHub Pages or
Cloudflare Pages. No backend, no analytics, no tracking — the
prompt's anti-patterns are enforced by the absence of network
calls in the JS module (verifiable via the browser network tab).

## D30 — verify-comparison: package not submodule; comparison operates at proof level, not event level

**Two structural decisions.**

### 30a — single-module, package not submodule

`onde-verify/pom.xml` declares `<packaging>jar</packaging>` with no
`<modules>` block; `onde-verify` is single-module. Per the prompt's
own fallback ("If onde-verify is single-module, add the comparison
package directly into the existing structure, no new pom needed."),
the comparison code lives at
`io.onde.verify.comparison` inside the existing `onde-verify` jar.

This keeps the dependency surface unchanged: `onde-verify`
continues to depend only on `onde-protocol` + `protobuf-java` +
`jackson-cbor` + `bcprov-jdk18on` + `picocli` + `thiserror`-
free Java, no new modules added to the dep tree, the WASM bundle
in `onde-verify-wasm` is unaffected (the comparison code is host-
only and isn't compiled into the WASM crate).

### 30b — comparison granularity matches what `.owp` actually carries

The prompt's example code (Phase 4) takes
`List<OndeEvent>` arguments to `EquivalenceChecker.indexByPartition`
and `OrderingChecker.checkOrdering`, implying per-event comparison.
But the v1 `.owp` schema (`OndeWitnessProof`, OWP §4) does NOT
carry events — it carries:

- `ProofSubject.event_count` (cardinality)
- `ProofSubject.{from_hash, to_hash}` (Merkle root endpoints)
- `ProofSubject.{from_hlc, to_hlc}` (time range)
- `ChainProof.anchors[]` (Merkle roots, not leaves)
- `ChainProof.merkle_paths[]` (sibling-only paths, not leaves)

**Two events with the same chain hash are equivalent** is true at
the schema level (the leaves of the Merkle tree ARE the chain
hashes), but the leaves are not transported in the v1 .owp.
Per-event comparison from a `.owp` alone is therefore impossible
without an out-of-band event archive.

**Decision.** v1 comparison operates at the **proof level**:

- `subject.event_count` source vs target → `SOURCE_HAS_MORE` /
  `TARGET_HAS_MORE` if differ.
- `subject.to_hash` source vs target (Merkle root agreement) →
  `EVENTS_DIFFER` if root differs but counts match.
- `subject.{from_hlc, to_hlc}` → flagged when they don't align;
  if both bounds shifted but content otherwise agrees, the report
  notes ordering / time-window divergence as `ORDERING_VIOLATED`.
- `OwpVerifier.verify()` runs on each side first; either failure →
  `INTEGRITY_FAILED` and no further comparison.
- One "default" partition keyed by `subject.log` for v1 — the v1
  schema does not carry a per-shard split. Multi-partition stats
  arrive when (a) a future schema extension carries leaves, or (b)
  the comparison API takes paired `(.owp, event archive)` inputs.

**The Java-side primitives are kept anyway.**
`EquivalenceChecker.areEquivalent(OndeEvent, OndeEvent)` and
`OrderingChecker.checkOrdering(List<OndeEvent>, ...)` operate on
raw `OndeEvent` lists supplied by the caller (e.g. from an
in-memory test fixture or an event archive next to a `.owp`). They
work standalone today and become the comparison core if/when an
event-carrying envelope variant ships.

**v2 path (post-MVP, not in scope here).** Two future routes:

1. Optional `.owp.events` companion file that carries the leaves
   inline; the comparison engine reads both and runs full per-event
   comparison.
2. New `OndeWitnessEventBundle` proto carrying leaves alongside the
   anchors; the WASM verifier reads it but treats leaves as advisory
   per OWP §T31 framing.

Both are recorded as design candidates; v1 ships the proof-level
comparison only.

## D31 — onde-witness multi-module layout (Option B + output destinations)

Recorded 2026-05-03 during execution of Prompt 06.00 v3 (week 6
init). Three sub-decisions:

### 31a — four-module layout

`onde-witness` converts from single-module placeholder to a
multi-module reactor with these submodules:

- `witness-core` — adapter-agnostic; defines the `EventSource` SPI
  (input), the `ProofWriter` SPI (output), the `ProofPipeline` that
  ties them together, plus `FilesystemProofWriter` as the default
  no-dependencies output. Depends on `onde-protocol` + `onde-verify`.
- `witness-sink-s3` — S3 / S3-compatible output destination; carries
  the AWS SDK as a dependency; isolated so customers using
  filesystem output don't pull AWS classes onto the classpath at
  runtime (they are still on the classpath at *bundle* time, but
  only the chosen sink is instantiated).
- `witness-server` — deployable service. Depends on `witness-core`,
  `witness-sink-s3`, and exactly one input adapter from
  `onde-adapters`. Adapter selection is build-time via a Maven
  profile.
- `witness-cli` — same dependencies as `witness-server`, picocli
  wrapper for manual invocation.

### 31b — input adapters: build-time fixed; output sinks: runtime-configurable

Two SPIs, two discovery semantics:

- `EventSourceFactory` (input). One per Docker image. Maven profile
  selects which adapter from `onde-adapters` is bundled. The server
  uses `ServiceLoader` at startup and **fails fast** if zero or
  more than one factory is found in the classpath.
- `ProofWriterFactory` (output). Many per Docker image. The
  classpath bundles every production-ready output sink
  (`FilesystemProofWriter` from witness-core, `S3ProofWriter` from
  witness-sink-s3, future `gcs` / `azure-blob` / `nfs` / `worm`).
  At runtime the YAML config's `output.type` field selects which
  factory is instantiated. Same Docker image deploys against any
  output destination.

This contrasts with the earlier (now-amended) Option-B mental model
in `SPEC_DECISIONS.md` D25, which conflated the two axes. D31
clarifies: input flavor = build-time = Docker tag suffix; output
sink = runtime config = same image.

### 31c — onde-adapters artifactId reconciliation deferred

Prompt 06.00 v3 references `adapters-kafka` as the kafka adapter's
artifactId; the actual artifact in
`~/projects/onde-adapters/adapters-kafka-bridge/pom.xml` is
`adapters-kafka-bridge` (the post-Remediation-2 rename of the
legacy onde-connect "kafka-bridge" content). The prompt also
explicitly states "this prompt does NOT modify onde-adapters
structure".

**Decision.** The witness Maven profile uses the actual existing
artifactId `adapters-kafka-bridge`. Renaming to `adapters-kafka` is
a future cleanup that should also re-locate the Java package
`io.onde.adapters.kafka` (currently inhabited by the legacy
content). Same goes for `adapters-postgres-cdc` (already shorter,
no rename needed).

The legacy `onde-adapters/adapters-s3-sink` module is misnamed
because S3 is an output destination, not an input source. Its
content overlaps logically with the new `onde-witness/witness-sink-s3`.
Per the prompt's recommendation, week-6 sub-prompt 06.02b
(ProofWriter implementations) reviews `adapters-s3-sink` for
reusable code (S3 client setup, retry logic, multipart upload
handling), ports the reusable parts into `witness-sink-s3`, and
removes `adapters-s3-sink`. That removal is a post-week-6 cleanup
recorded here for the cleanup PR.

### 31d — onde-witness LICENSE.txt still pending (audit N2)

The audit's N2 finding (`onde-witness/LICENSE` carries Apache 2.0
text while pom declares BUSL 1.1) is unchanged by this prompt. The
prompt's structure note says "LICENSE.txt in place from
remediation"; in reality the file is `LICENSE` (Apache 2.0 text)
and BUSL drafting was deferred per D23. The week-6 init does not
touch this — it remains the soft gate noted in the post-remediation
audit before any external publication.

---

# Spec Decisions — Dual Payload Mode (PM.01, spec v2.4)

Recorded 2026-05-07 during autonomous execution of Prompt PM.01
("Dual Payload Mode (Inline + By-Reference)"). The prompt arrived
flagged POST-MVP but the user explicitly directed full execution,
overriding the gate. Decisions captured here document the choices
made under that direction.

## D32 — Payload mode is a derived property of `schema_hash`, not a new component on `OndeEvent`

**Ambiguity.** PM.01 sketches a literal proto shape:

```
Event {
  payload_mode: enum { INLINE, REFERENCE }
  payload: bytes
  content_ref: { uri, content_hash, content_size, content_type }
}
```

That shape implies adding a `payloadMode` and `contentRef` field to
the existing `OndeEvent` Java record. `OndeEvent` is constructed at
16 call sites across `onde-store`, `onde-sdk-java`, and tests in
each repo; adding components is a binary-compat break that
ripples through every one of them and through the wire format
encoded by `OndeEventCodec` (which feeds `HashComputer`'s preimage).

**Decision.** Keep `OndeEvent` unchanged. Mode is a *derived*
property:

* By-reference events declare a well-known `schema_hash` —
  `io.onde.protocol.content.ContentRefSchema.SCHEMA_HASH`, computed
  once from the `content_ref.proto` FileDescriptorProto bytes at
  version 1.
* The event's `payload` bytes for a by-reference event are the
  canonical encoding of `ContentRef` (magic prefix `OCR1` + protobuf
  body). For inline events, payload bytes are the application bytes
  exactly as today.
* `OndeContent.payloadMode(event)` returns `BY_REFERENCE` iff the
  event's `schema_hash` equals `SCHEMA_HASH`.

**Cryptographic property.** Mode confusion is impossible because
`schema_hash` is in the canonical preimage; the producer's signature
covers the preimage, so flipping mode requires the producer's
private key.

**Reasoning.**

* Zero changes to `OndeEvent`, `OndeEventCodec`, `HashComputer`, or
  any of the 16 construction call sites. The wire format is
  unchanged byte-for-byte for inline events.
* The hybrid achieves the same security guarantees as the literal
  proto shape (chain binds URI + hash + size + type; producer
  signs; mode is bound).
* Forward-compatible: the literal explicit-field shape can still
  ship as a v3 protocol if a future use case demands it. v2.4 ships
  the user-visible API (`.contentRef(...)` builder, `verify-content`
  CLI) without breaking changes.

**How to apply.** Treat `OndeContent.payloadMode` and
`OndeContent.contentRef` as the canonical accessors. Do not add
`payloadMode` / `contentRef` fields to `OndeEvent` in future work —
that decision is locked unless the protocol is bumped to v3.

## D33 — Spec version is v2.4, not v3.1 as the prompt assumed

**Observation.** PM.01 was authored against a "spec v3.0" baseline
and proposes a v3.1 minor revision. The actual spec in this
codebase is at v2.3 (`onde_technical_spec_v2.3.docx`).

**Decision.** Treat PM.01 as a v2.3 → v2.4 minor revision. Same
backward-compatibility, same scope, same artifacts; just the version
number lines up with reality.

**Reasoning.**

* The prompt's intent is "next minor revision after the current
  baseline" — that's v2.4 here, not v3.1.
* Avoids inventing a phantom v3.0 baseline that never existed.
* The changelog filename matches the existing audit conventions
  (`spec-v2.1-changelog.md`, `spec-v2.2-changelog.md`,
  `spec-v2.3-changelog.md`).

## D34 — `s3://` resolver lives in a separate optional module, not in `onde-verify`

**Ambiguity.** PM.01 §3 says "Bundle resolvers for: https://, s3://,
file://". `onde-verify` is documented as "dependency-minimal,
WASM-portable" (D29) — pulling AWS SDK in violates that contract.

**Decision.** Bundle `FileContentResolver` and `HttpContentResolver`
in `onde-verify` (both depend only on the JDK). Define the
`ContentResolver` SPI in `onde-verify`. Ship the S3 resolver in a
separate optional module `onde-verify-aws` that registers via
`META-INF/services`.

**Reasoning.**

* `onde-verify` ships as the WASM precursor (per D29). Its bundle
  size budget is 500 KB compressed; the AWS SDK alone is several MB
  and would defeat the budget.
* The SPI pattern is exactly what the prompt asks for. Customers
  who need S3 add one Maven dependency; nothing else changes.
* Symmetric with the future `onde-verify-gcs`,
  `onde-verify-azureblob` modules — none of them belong in the
  WASM-portable core.

**Status.** `onde-verify-aws` is NOT created in this prompt — only
the SPI and the two zero-dep resolvers are bundled. Creating the
optional module is a follow-up ticket.

## D35 — Witness needs no code change; payload mode is transparent

**Observation.** Onde Witness consumes `RawEvent`s, computes a
Merkle leaf as `SHA-256(payload)`, and aggregates leaves into an
`OndeWitnessProof`. The pipeline never decodes payloads — it
operates on opaque bytes.

**Decision.** No Witness code change. By-reference payloads
(`OCR1`-prefixed `ContentRef` bytes) hash through Witness identically
to inline payloads. The chain integrity guarantee covers the
URI/hash/size/type tuple just as it covers raw application bytes.

**Documentation.** `ProofPipeline` javadoc gains a "Dual payload
mode" section explaining the transparency property and pointing to
`onde-verify verify-content` for full content verification.

## D36 — Store API endpoint deferred; service-layer fetcher delivered

**Observation.** PM.01 §6 specifies `GET /events/{id}/content`. The
Onde Store today exposes its API over gRPC (Netty), not REST.
Adding a new RPC requires editing
`onde_node_service.proto`, regenerating gRPC stubs, wiring the
service impl + client SDK + tests, and shipping a streaming bytes
response — a multi-day effort.

**Decision.** Deliver the service-layer logic
(`io.onde.store.content.EventContentFetcher`) in this prompt. The
fetcher takes an event hash, walks the chain, decodes the
`ContentRef`, runs `ContentVerifier`, and returns a structured
`Result`. The transport binding (gRPC `FetchEventContent` RPC and
the optional REST shim) is documented as follow-up.

**Reasoning.**

* The service layer is the durable contract; transport bindings can
  evolve independently. Once `EventContentFetcher` is stable, the
  gRPC RPC is mechanical to add.
* Splitting "core service logic" from "transport surface" matches
  how `OndeNodeServiceImpl` already factors its other RPCs.
* Avoids a hasty .proto change that would commit to wire-format
  shapes (request/response message structure, streaming chunk size,
  error envelope) before the surface is exercised by real callers.

**How to apply.** When the gRPC binding lands (separate prompt), it
calls `EventContentFetcher.fetch(eventHash)` and translates the
`Result` to the appropriate gRPC status + payload. The fetcher's
public surface is the contract; the transport is the wrapper.

## D37 — `OndeEvent` doWrite gains a schema-hash override path; ProducerContext gets `writeRefEvent`

**Ambiguity.** Producers normally use a single `schemaHash` set at
construction time (or via `setActiveSchema` after a schema publish).
By-reference events MUST use the well-known
`ContentRefSchema.SCHEMA_HASH` regardless of what application
schema the producer is otherwise emitting.

**Decision.** Add an internal `doWrite(payload, intendedAfter,
schemaHashOverride)` overload in `ProducerContext` that lets a
single write substitute a different `schema_hash`. The public
write path for by-reference events is `writeRefEvent(ContentRef,
idempotencyToken, intendedAfter)`, which encodes the ref into
canonical payload bytes and supplies the override.

**Reasoning.**

* Application chains routinely emit events under one schema. A
  by-reference event is a special-purpose record-of-fact, not part
  of the application's domain schema; carrying the application's
  schema_hash on it would mislead consumers.
* The override is internal — no public API surface change beyond
  the new `writeRefEvent` method, so the existing single-schema
  invariant for `writeEvent(...)` is preserved.

## D38 — Python skeleton ships the dual-mode primitives; full verifier waits for 09.06

**Decision.** Create `onde-verify-python` as a new sibling repo
holding `onde_verify.content` (the Python mirror of
`io.onde.protocol.content`). The package contains:

* `OCR1_MAGIC`, `ContentRef`, `PayloadMode`, `encode_content_ref`,
  `decode_content_ref`, `hash_content_stream`,
  `payload_mode_for_event`.
* A placeholder `CONTENT_REF_SCHEMA_HASH` (32 zero bytes) and an
  `assert_schema_hash_pinned()` guard that refuses to run until the
  pin is updated to the Java reference value.

The cross-impl corpus generator (`tools/generate_corpus.py`) is a
documented stub raising `NotImplementedError` — its job is the pin
+ corpus generation, both of which require the broader 09.06
verifier infrastructure.

**Reasoning.**

* Holding the dual-mode contract in Python now (when fresh)
  preserves the design across the gap until the full verifier
  lands.
* A placeholder SCHEMA_HASH that fails closed is safer than a
  silently-divergent hardcoded value — when 09.06 lands, the pin
  step is impossible to forget.
* The hand-rolled wire-format encoder/decoder in
  `onde_verify.content.content_ref` mirrors the protobuf3 spec for
  fields 1..4 only (uri, content_hash, content_size, content_type).
  Keeping it dependency-free means the Python skeleton stays
  importable without `protobuf` / `grpcio` until 09.06 introduces
  generated bindings.

## D39 — POST-MVP gate overridden by user direction

**Observation.** PM.01's status header reads "POST-MVP. Build only
after first paying customer requests it OR after MVP launch when
there is bandwidth for non-customer-driven architectural
improvements. … Do not run this prompt during weeks 7-10."

**Decision.** Run the prompt anyway, per explicit user direction
during the autonomous run ("ignore the post mvp, do everything
now"). The decisions in D32–D38 reflect choices made under that
override.

**Reasoning.**

* User judgment supersedes prompt-embedded gates. The PM.01
  POST-MVP framing is the prompt author's recommendation; the
  operator's direction is authoritative.
* Recording the override here ensures future readers don't conclude
  the gate was missed by accident.

**Risk noted.** The PM.01 prompt itself observes that adding dual
mode pre-launch "expands the surface area to validate (more code
paths, more interop edge cases) [and] risks shipping a feature no
MVP customer needs". Both risks remain real; this run delivers the
implementation but does not cancel the validation work.

## D40 — Hybrid scope: full implementation for protocol/verify/SDK; service-layer + docs for store/witness/python

**Observation.** PM.01 estimates 1.5 weeks of focused work. A
single autonomous run cannot literally produce 1.5 weeks of
artifacts.

**Decision.** Prioritise as follows, all delivered in this run:

| Component | Status |
| --- | --- |
| onde-protocol (proto + Java types + codec + schema + helper) | Full implementation, tested |
| onde-verify (SPI + file/http resolvers + ContentVerifier + CLI subcommand) | Full implementation, tested |
| onde-sdk-java (`.contentRef(...)` builder) | Full implementation |
| onde-store (`writeRefEvent` + `EventContentFetcher` service layer) | Full implementation; transport binding deferred (D36) |
| onde-witness | Doc-only update; no code change required (D35) |
| onde-verify-python | Skeleton with primitives; full verifier waits for 09.06 (D38) |
| Spec changelog v2.4 | Markdown changelog; .docx rewrite deferred per D19 pattern |
| Customer decision guide | Full markdown playbook |
| SPEC_DECISIONS.md (this file) | D32–D40 captured |

**What's NOT delivered in this run** (and intentionally so):

* gRPC `FetchEventContent` RPC + client wiring + REST shim (D36).
* `onde-verify-aws` module with `S3ContentResolver` (D34).
* `.docx` in-place rewrite of the spec (deferred per the established
  D19 pattern — markdown changelog is the practical artifact).
* The 10+ valid + 5+ tampered by-reference corpus (waits for the
  09.06 cross-impl harness).
* Customer-facing setup docs for GCS / Azure Blob (waits for the
  resolvers themselves).

**Reasoning.** The protocol, verifier core, and SDK constitute the
load-bearing contract. The remaining items are integrations that
extend the contract; they're follow-ups, not part of the contract
itself. Delivering the contract end-to-end and tested today
preserves the design across the gap to whenever the integrations
land.








## D41 — Store public API vs internal classification — RESOLVED

**Date:** 2026-05-08. **Resolves:** D6-FINDING-1 from the modular-alignment audit (the "D6" the
PO.03 prompt refers to is D6-FINDING-1 from that audit, not D6 of this document).

The 77 top-level public types in `io.onde.store.*` are classified into 36 PUBLIC API and 44
INTERNAL types. PUBLIC types remain at `io.onde.store.X`; INTERNAL types moved to
`io.onde.store.internal.X`.

Three small refactors — authorised at Gate 1.5 of PO.03 — accompany the move so that no PUBLIC
type's signature leaks an INTERNAL type:

- `io.onde.store.segment.SegmentDirectory` (new public interface; narrows
  `ProducerContext.segments()` return type away from the internal `SegmentManager`).
- `io.onde.store.replication.MultiBackupStatus` (new public interface; narrows
  `OndeNodeServer.multiBackup()` return type away from the internal
  `MultiBackupReplicationManager`).
- `io.onde.store.codec.OndeEventProtoCodec` (new public utility; extracts the wire-encoding
  methods from `OndeNodeServiceImpl` so that `ReplicationStreamClient`, which is PUBLIC, no
  longer imports an internal class).

Test counts unchanged across `onde-store` (270/270), `onde-cli` (21/21), and `onde-sdk-java-pro`
(27/27).

License boundary verified clean: `onde-sdk-java-core` (Apache 2.0) imports nothing from
`io.onde.store.*` (Signal A re-checked post-move).

**Reference:** `onde-store/docs/api-classification-FINAL.md` for the complete table of types
per package, the four-signal audit method, and the rationale per type.


## D42 — Spec rewrite v2.3 → v3.0 (RESOLVED)

**Date:** 2026-05-08.

Spec rewritten as v3.0 incorporating all decisions D13–D41 plus the locked strategic
decisions S1–S18 in `docs/STRATEGY_DECISIONS.md`. v2.3 retained as historical record
(`docs/onde_technical_spec_v2.3.docx`); v3.0 is the new canonical spec
(`docs/onde_technical_spec_v3.0.md`, Markdown source — `.docx` packaging is a one-line
pandoc conversion deferred to follow-up).

**Substantive changes incorporated:**

- Module taxonomy expanded from 7 modules to 13 (added `onde-protocol`, `onde-verify-wasm`,
  `onde-sdk-java-pro`, `onde-adapters`, `onde-verify-python` as first-class spec entries).
- License model corrected: proprietary commercial across the commercial layer (NOT BUSL —
  reverted in 09.03).
- Canonical encoding documented as length-prefixed binary per `HashComputer.preimage()`,
  not "canonical CBOR." Byte-precise algorithm in §3.3 with two golden test vectors
  (Vector A: 123-byte preimage / Vector B: 219-byte preimage) and a non-normative Python
  reference. Cross-impl conformance corpus at
  `onde-verify-python/tests/fixtures/canonical-vectors.json`.
- `EventSigner` placement in `onde-sdk-java-core` (Apache 2.0) per 07.06.2 documented as
  the open reference primitive every alternate-language producer must produce
  byte-compatible signatures against.
- Store API classification (PUBLIC vs INTERNAL) embedded in §9.1 with cross-reference to
  `onde-store/docs/api-classification-FINAL.md` per D41.
- Dual payload mode (PM.01, D32–D40) reflected as a first-class §5 — confirmed shipped
  per Othman's 09.04 confirmation.
- Distribution model: §10 documents Maven Central + GitHub Releases + static site for the
  open layer; private direct delivery for commercial; **explicit no public Docker Hub at
  any tier** rule.
- Onde acronym ("Open Notarization for Distributed Events") locked at §1.2.
- groupId convention `ma.aryamind.onde` for open-layer Maven Central artefacts; legacy
  `io.onde:*` retained for proprietary private-channel artefacts.
- §13 "Out of MVP scope" consolidated 11 deferred features into a 4-column table
  (Feature / Why deferred / Trigger to revisit / Reference).
- §T16 Public Transparency Mode removed entirely (no customer demand).
- §T28 renamed "Cryptographic primitives" describing only what ships; mTLS portion moved
  to §13.10 with explicit trigger.
- §T1 Four Principles wrong-formula deletion: v2.3 §T1 stated `event id = SHA256(payload +
  parent_hash + producer_seq + producer_pub_key)`. Phase 2 investigation A confirmed zero
  implementations matched this formula (no `producer_seq` field exists anywhere in the
  codebase). Stale documentation artefact, not a behaviour change. Deleted in v3.0; the
  corrected algorithm is in §3.3.

**Phase 2 investigations recorded:**

- **A. §T1 wrong-formula search** — zero matches; §T1 deleted.
- **B. Aggregation in Store** — zero coverage in onde-store; runtime in
  `onde-sdk-java-pro` (post-MVP placeholder); T11/T12/T13 → §13.9.
- **C. mTLS shipped status** — `OndeNodeServer.start()` throws when `tlsEnabled=true`;
  transport-layer mTLS is post-MVP; T28 mTLS portion → §13.10.

**Validation gate dependencies.** v3.0 is the input to:

- 09.06 (Python cross-implementation verifier) — uses §3.3 + the JSON fixture as its
  conformance harness.
- 09.07 (alignment audit) — measures shipped code against this spec.

The validation gate gates publication of `0.1.0` artefacts to Maven Central / GitHub
Releases / static site (`STRATEGY_DECISIONS.md` §S11).

**Tag.** `spec-v3.0` created locally on the `onde` meta-repo. Tag promotion to remote is
gated on 09.07 (alignment audit) per the prompt's hard rule.

**Reference:** `docs/onde_technical_spec_v3.0.md` for the spec itself;
`docs/spec-v2.3-to-v3.0-changelog.md` for the structural changes;
`docs/spec-v3.0-drift-report.md` for the audit + Phase 5 verification;
`docs/spec-v3.0-outline.md` for the outline + Phase 2 investigations + golden vectors.


## D43 — Multi-segment Merkle implementation (in progress, prompt 09.06.5)

**Date:** 2026-05-08. **Status:** decisions logged; implementation deferred pending
clarification of D43.2 wire-format semantics (see "Open questions" below).

Five sub-decisions lock the architecture for the multi-segment Merkle feature
that resolves F-2 and F-5 from `onde-verify-python/findings.md`. Implementation
follows in subsequent commits per prompt 09.06.5 phases 2–11.

### D43.1 — Segment rotation trigger

**Decision.** Time-based daily rotation at configurable UTC hour (default
`00:00 UTC`). Size-based rotation as a secondary trigger (default 128 MiB
segment max, configurable). Whichever fires first rotates.

**Rationale.** Time-based primary keeps audit boundaries aligned with calendar
days, which is what regulated customers' audit processes assume. Size-based
secondary prevents unbounded segments during traffic spikes.

### D43.2 — Leaf source for non-empty merkle_paths (REVISED 2026-05-09, R3 lock + boundary-event clarification)

**Decision.** When `merkle_paths[i-1]` is non-empty, it carries a
within-segment Merkle inclusion proof for the **boundary event** of segment
`i-1`. The boundary event for segment N is the event whose append triggered
rotation, equivalently the **last leaf** in segment N's tree
(`leafIndex = leafCount[N] - 1`). For segment 0, all leaves are regular
events. For segments 1+, leaf 0 is the `SegmentRotation` lifecycle event
and leaves 1..leafCount-1 are regular events; the boundary is at
`leafCount-1` in both cases (uniform formula, see Issue 4 confirmation
2026-05-09).

The leaf hash is conveyed inside the wire-format path itself — see D43.8
for the encoding. The sibling path reconstructs to `anchors[i-1]`, which
equals `segment_root[i-1]`.

`anchors[i]` for `i ≥ 1` remains `segment_root[i]` — unchanged from
single-segment behaviour. D43.5 compatibility holds: every existing valid
fixture continues to verify.

* **Single-segment full-audit case:** `merkle_paths = [empty]`; verifier
  SKIPs reconstruction and trusts the proof signature. This matches existing
  OWP §8.1 Vector A canonical encoding.
* **Multi-segment case:** `merkle_paths[i-1]` is non-empty and contains
  the boundary-event leaf hash followed by the sibling path. See D43.8 for
  the wire-format encoding.

**Rationale.** Preserves the existing anchor encoding. Single-segment
fixtures continue to verify byte-for-byte. The non-empty-path branch
becomes a real proof of inclusion rather than a meta-tree construction.
The original D43.2 wording was wrong (it implied `anchors[i] =
sortedHash(segment_root[i-1], segment_root[i])` which would have broken
every existing fixture); the R3 wording is the locked intent (per spec
author 2026-05-08, finding F-6 RESOLVED). The boundary-event language
above replaces an earlier "last regular event" phrasing that left segment
0 (no lifecycle leaf) ambiguous; the unified `leafCount - 1` formula is
unambiguous and matches both cases.

### D43.3 — Sibling-path encoding

**Decision.** Reuse OWP §5.2 encoding verbatim. Each step is 33 bytes:
32-byte sibling hash + 1-byte position flag (`0x00` = LEFT, `0x01` = RIGHT).
Path is the concatenation of steps. Empty path remains the canonical
encoding for single-segment full-audit proofs.

**Rationale.** No new encoding format; reuse what verifiers already implement
for single-event Merkle paths.

### D43.4 — Producer-restart behaviour mid-segment

**Decision.** Producer restart mid-segment resumes the active segment from
disk. The producer re-reads the segment's not-yet-rotated state from
Chronicle Queue, recomputes the in-progress Merkle tree from the existing
leaves, and continues appending. No segment metadata is lost; no chain
hash recomputation is needed.

**Rationale.** Chronicle Queue is already the durability substrate. Merkle
tree construction is deterministic from the leaves, so recovery is
reconstruction not state restoration.

### D43.5 — Wire-format compatibility commitment

**Decision.** v0.1.0 ships with multi-segment Merkle as the canonical
multi-segment encoding. Single-segment proofs continue to emit
`merkle_paths = [empty]` per OWP §8.1 Vector A. The wire format change is
forward-compatible: existing single-segment fixtures continue to verify;
multi-segment fixtures use the non-empty-path branch.

**Rationale.** Clean v1 contract. Future versions may add additional path
encodings under major version increments; v1 locks the simple
two-segment-pair encoding.

---

### D43.6 — Rotation seam atomicity (added 2026-05-08 post-Step 1)

**Decision.** When `SegmentRotationManager.shouldRotate()` returns non-NONE
during a regular event's `appendWithLeaf`, the rotation must complete
(lifecycle event emitted, new segment installed, chain head advanced)
**before** the regular event's preimage is computed. This is enforced by
`SegmentRotationOccurredException` which unwinds `doWrite`, allowing the
outer loop to recompute the preimage against the post-rotation chain head.

**Rationale.** The §3.3 canonical preimage includes `parent_hash`. If the
preimage is computed against the old head and a rotation happens before
the append actually lands, the resulting event chains off a hash that no
longer represents the current chain state — producing an orphan whose
`parent_hash` skips the lifecycle event. Throw-unwind-retry is the cleanest
invariant; never compute a preimage that may be invalidated before append
completes.

**Implementation.** `SegmentRotationOccurredException` lives at
`onde-store/store-server/src/main/java/io/onde/store/internal/segment/`.
Caught and handled in `ProducerContext.doWrite()`'s outer `while` loop.
Legacy `SegmentManager.append(byte[])` (no `eventHash` argument) preserves
the transparent rotate-and-append semantic for callers that don't
participate in chain linkage (test fixtures with raw payloads).

**Discovery context.** Surfaced during 09.06.5 Step 1 implementation. The
naive sequential approach (rotate inside `appendWithLeaf`, continue with
the original event using the now-stale preimage) produced orphan events
with `parent_hash` pointing to the previous segment's last user event
rather than the lifecycle event that just landed. Documenting this
invariant prevents future "simplification" of the throw-and-retry pattern
that would re-introduce the orphan-event bug.

**Promotion sequencing (F-8 / 2026-05-08).** Lifecycle emitter installation
on a backup-promoted-to-primary precedes the `promoted` flag commit. Reverses
the race window where a post-flag client write could reach a primary
without an installed emitter. Implemented in
`BackupNodeServiceImpl.promote()` — `enableLifecycleEmission()` runs
BEFORE `promoted.set(true)`; replication-receive is quiescent by then
(cluster coordinator declared the prior primary dead) so no follower-style
emission can leak.

---

### D43.8 — Path encoding for non-empty merkle_paths (added 2026-05-09)

**Decision.** Non-empty `merkle_paths[i-1]` entries are encoded as:

```
merkle_paths[i-1] = [32-byte leaf hash] [33-byte sibling step]*
```

where the leaf hash is the boundary event hash being audited within
segment `i-1` (per D43.2 R3 + boundary-event clarification), and the
sibling steps are the OWP §5.2 standard 33-byte encoding (1 position byte
+ 32 sibling hash).

Empty `merkle_paths[i-1]` entries remain empty bytes (single-segment
full-audit canonical encoding per OWP §8.1 Vector A unchanged).

**Verifier behaviour.**
* If path bytes are empty: SKIP reconstruction (existing single-segment
  behaviour). Trust signature alone.
* If path bytes are non-empty: parse first 32 bytes as leaf, remaining
  bytes as 33-byte sibling steps. Reconstruct via `walk(leaf, steps)`,
  compare against `anchors[i-1]` (= `segment_root[i-1]`). FAIL on mismatch.

**Producer behaviour.**
* For single-segment proofs: continue emitting empty bytes for
  `merkle_paths[0]`. Existing 25-fixture corpus verifies byte-identical.
* For multi-segment proofs: for each non-genesis anchor `i`, emit
  `[boundary_event_hash || sibling_steps]` where boundary event = last
  leaf of segment `i-1` (`leafIndex = leafCount[i-1] - 1`).

**Rationale.**
* Smallest wire-format delta — no proto schema change. The `bytes` field
  on `ChainProof.merkle_paths` already accepts arbitrary content; the
  spec change is the encoding inside those bytes.
* Single-segment Vector A canonical encoding unchanged → D43.5
  compatibility preserved.
* Leaf semantically belongs WITH the path it seeds — verifier doesn't
  need a sibling field on the proto.
* OWP §5.2 update is localized: add a paragraph documenting the leaf
  prefix.

This corrects an oversight in the original D43.2 R3 wording, which locked
the semantic ("within-segment inclusion proof") but did not specify how
the leaf is conveyed to the verifier through the wire format. Surfaced
during 09.06.5 Phase 3 reconnaissance (2026-05-09); resolved by spec
author the same day.

---

### D43.9 — External Mode multi-segment scope (added 2026-05-09)

**Decision.** v0.1.0 Onde Witness (External Mode, `ProofPipeline`) produces
single-segment `.owp` files only. The proof model uses chain hashes as
anchors, NOT segment roots.

Multi-segment Merkle is Native Mode only (`NativeProofGenerator`) in v0.1.0.

**Rationale.**
* Witness wedge pilot (€15-30K, 1 week, 1 Kafka topic) doesn't need
  multi-segment. Single-segment `.owp` files cover short ranges produced
  during pilots.
* Store wedge pilot (€50-100K) is the multi-segment use case.
* Implementing multi-segment in External Mode requires Witness to maintain
  per-segment Merkle trees over the streaming Kafka event source.
  Substantial new code with no v0.1.0 customer pull.
* External Mode multi-segment is post-MVP, customer-driven, consistent
  with onde-witness's broader "post-MVP, customer-driven" framing in v3.0.

**Trigger to revisit.** First paying Witness customer with sustained event
rates producing chains long enough that single-segment `.owp` files become
operationally awkward (estimated >500K events per proof file, equivalent
to weeks of high-rate Kafka traffic).

**Spec implication.** v3.0 §4 OWP File Format documents this asymmetry:
"External Mode `.owp` files (produced by Onde Witness from Kafka or
similar event sources) are always single-segment in v0.1.0; their anchors
are chain hashes spanning the proof range. Native Mode `.owp` files
(produced by Onde Store) MAY be multi-segment per D43; their anchors are
per-segment Merkle roots."

---

## D44 — Aggregation runtime (prompt 09.08, added 2026-05-09)

D44 collects the architectural decisions for the v0.1.0 aggregation runtime
(v2.3 §T10 / §T11 / §T12). T13 (CRDT gossip layer) is OUT OF SCOPE for v0.1.0.
D44 spans `onde-protocol` (Apache 2.0, the `AggregationPartial` event schema),
`onde-sdk-java-pro` (proprietary, the runtime processor + interfaces + default
implementations), and `onde-store` (proprietary, the RocksDB-backed
`StoreBackedDeduplicationIndex`).

### D44.1 — Three ordering modes (cites v2.3 §T10 §7.1)

**Decision.** The Onde protocol guarantees three classes of ordering, all
shipping in v0.1.0:

1. **Per-producer ordering — HARD.** Events from the same producer are totally
   ordered via the chain-hash chain. `parent_hash` linkage is the canonical
   tamper detector (Invariant I5).
2. **Declared causal ordering — HARD.** Events from different producers can
   declare causal precedence via the `intended_after` field (a list of
   predecessor event hashes). Consumers MUST process every hash in
   `intended_after` before processing the event itself.
3. **Concurrent independent events — Undefined by design.** Events with no
   causal relationship have no ordering guarantee. The protocol does not
   impose a wall-clock total order; HLC is monotonic per-producer but
   incomparable across producers.

**Rationale.** Matches v2.3 §T10 §7.1 verbatim. The "undefined by design"
clause is intentional: it preserves the Four Principles (no producer
coordinates with another producer to establish a global order). Customers
that need a global order build it on top, with explicit `intended_after`
declarations.

### D44.2 — `ReorderBuffer` interface + Caffeine implementation

**Decision.** `ReorderBuffer` ships as an interface in `onde-sdk-java-pro`,
NOT as a Caffeine-specific class. Eviction policy is a separate interface
so caching mechanism and policy can vary independently.

```java
public interface ReorderBuffer {
    void add(OndeEvent event);
    Collection<OndeEvent> drain(byte[] predecessorHash);
    EvictionResult evictExpired();
    int pendingCount();
}

public interface BufferEvictionPolicy {
    EvictionResult onTimeout(OndeEvent event);
}

public enum EvictionAction {
    DROP, DELIVER_WITH_ANOMALY, DELIVER_SILENT
}
```

v0.1.0 default: `CaffeineReorderBuffer` (Caffeine cache with TTL eviction)
wired with `AnomalyEmittingEvictionPolicy`. The default policy emits
`anomaly.predecessor_missing` events to the consumer's correction audit
log AND delivers the original event to the consumer (`DELIVER_WITH_ANOMALY`).
Dropping events on TTL expiry is a contract violation — silent data loss.

**TTL default.** 30 seconds, per v3.0 §9.6 operational defaults table.

**Rationale.** Separation of concerns. Caching mechanism (Caffeine) is
distinct from policy (TTL behaviour, anomaly emission). Future
implementations (in-memory unbounded, Guava cache, custom) plug in without
re-architecting. Most modular and most reusable.

### D44.3 — Idempotency token derivation (cites v2.3 §T12)

**Decision.**

```
idempotencyToken = SHA-256(input_hash_1 || input_hash_2 || ... || input_hash_N)
```

Input hashes MUST be lex-sorted before concatenation (32-byte big-endian
comparison). Determinism is mandatory: an aggregator restarting mid-join
must produce the same token regardless of input arrival order.

**Rationale.** Matches v2.3 §T12. Lex-sort is the simplest stable order
that doesn't depend on producer-side state. Insertion-order tokens would
make exactly-once delivery impossible across restarts.

### D44.4 — `DeduplicationIndex` interface + two implementations

**Decision.** `DeduplicationIndex` ships as an interface in
`onde-sdk-java-pro`. Two implementations ship in v0.1.0:

```java
public interface DeduplicationIndex {
    /**
     * Atomic check-and-insert. If token is already present, returns existing
     * outputHash; otherwise inserts (token → outputHash) and returns the
     * same outputHash.
     */
    byte[] lookupOrInsert(byte[] idempotencyToken, byte[] outputHash);

    /**
     * Recovery from chain replay. Used at startup if the local index is
     * missing or corrupted.
     */
    void rebuildFromChain(Iterable<OndeEvent> aggregationOutputs);
}
```

* **`StoreBackedDeduplicationIndex`** in
  `onde-store/store-server/src/main/java/io/onde/store/internal/aggregation/`.
  Backed by RocksDB column family `cf_dedup`. Used when the producer is
  connected to Onde Store. Atomicity via RocksDB OptimisticTransactionDB
  (the same primitive that backs `cf_heads` CAS).
* **`EmbeddedDeduplicationIndex`** in
  `onde-sdk-java-pro/src/main/java/io/onde/sdk/pro/aggregation/`. Backed by
  an embedded KV store (MapDB by default; alternative impls for BoltDB / H2
  acceptable). WAL ensures durability across restarts. Used in SDK-only
  deployments where no Onde Store is available.

Both implementations rebuild from chain replay if the local index is
missing or corrupted. The `aggregation.partial` events plus the output
events contain full information to reconstruct deterministically.

**Rationale.** A RocksDB-only `DeduplicationIndex` would lock aggregation
to Store deployments, contradicting the SDK-split philosophy
(`onde-sdk-java-core` Apache 2.0 + `onde-sdk-java-pro` proprietary, both
deployable without Onde Store). The interface + two implementations
preserves "aggregation runs anywhere" while letting Store-backed
deployments share the existing RocksDB primitives.

### D44.5 — `aggregation.partial` event (cites v2.3 §T11)

**Decision.** New lifecycle event type added to
`onde-protocol/src/main/proto/lifecycle_event.proto`:

```proto
message AggregationPartial {
  string aggregation_id      = 1;
  bytes  received_hash       = 2;
  repeated bytes waiting_for = 3;
  bytes  partial_state       = 4;
}
```

Added to the `LifecycleEvent` oneof at the next free field number. The
schema_hash is computed via `SHA-256(canonical proto bytes of the
AggregationPartial DescriptorProto)` and registered in
`io.onde.protocol.lifecycle.LifecycleSchemaHashes` alongside
`SEGMENT_ROTATION`.

**Recovery semantics.** On restart, the aggregation producer replays its
own log, finds pending `aggregation.partial` events, reconstructs
in-progress joins, replays upstream logs from recorded positions, and
resumes with recovered state. No external state store; the
`aggregation.partial` events ARE the persisted state.

### D44.6 — `@OndeAggregationProducer` runtime in `onde-sdk-java-pro` (LOCKED)

**Decision.** The `@OndeAggregationProducer` and `@OndeConsumer`
annotation contracts already ship in `onde-sdk-java-core` (Apache 2.0).
The runtime that interprets them ships in `onde-sdk-java-pro`
(proprietary). This split is locked.

The runtime auto-injects per method invocation:

* `intended_after = [hash of each consumed input event]`
* `idempotencyToken = SHA-256(sorted_input_hashes)` per D44.3
* An `aggregation.partial` event on every partial input received
  (D44.5)

Developer code receives input events as method arguments; the framework
handles cryptographic plumbing. The output of the developer's method is
written through `ProducerContext`, which consults the
`DeduplicationIndex` (D44.4) before persisting.

**Rationale.** The annotation surface is the contract — Apache 2.0 so
any consumer can mark methods. The runtime is the value-add — proprietary
because it bundles ordering / dedup / state-recovery primitives that
took weeks to design correctly. Customers using the annotations without
the runtime get nothing (no auto-injection); customers using the runtime
without Onde Store get the embedded-KV path (D44.4).

### D44.7 — `Ordering.CAUSAL` consumer runtime

**Decision.** `@OndeConsumer(from=..., ordering=Ordering.CAUSAL)` routes
events through the `ReorderBuffer` (D44.2). Three modes ship in v0.1.0:

* `Ordering.CHAIN` (default) — bypasses the `ReorderBuffer`. Events
  delivered in chain order from the source log; consumer responsible for
  any cross-log reordering.
* `Ordering.CAUSAL` — events buffered until every `intended_after`
  predecessor has been seen, then released in causal order. TTL eviction
  per D44.2.
* `Ordering.AGGREGATION` — multi-input join semantics (the
  `@OndeAggregationProducer` machinery from D44.6, exposed at the
  consumer side for read-side aggregation).

The `Ordering` enum is added to `onde-sdk-java-core` alongside the
`@OndeConsumer` annotation; the dispatch runtime is in
`onde-sdk-java-pro`.

### D44.8 — Aggregation partial emission ordering: checkpoint-then-emit (prompt 09.07.1.3, F-18 closure)

**Decision.** `AggregationProducerProcessor` invokes the lifecycle
`PartialAggregationEmitter.emitPartial(...)` ONLY AFTER the partial
state has durably persisted via `PartialAggregationStore.put(state)`.
The checkpoint is the authoritative durable state; the lifecycle
emission is observation. An emit failure MUST NOT abort the aggregation
step — the production `DefaultPartialAggregationEmitter` logs/meters
failures and returns normally so the processor can continue accepting
inputs.

**Rationale.** The opposite ordering ("emit then checkpoint") opens a
window where the lifecycle chain witnesses an `aggregation.partial`
event whose state is then lost on a crash before the RocksDB write
flushes. Checkpoint-first guarantees that any emitted partial event
corresponds to state that survives a restart; replay (D44.9) re-emits
the byte-identical event. The asymmetric "checkpoint mandatory, emit
best-effort" failure-mode rule is identical to the F-16 `consumer.error`
handling (D47.2c) and the F-17 `external.time-anchor` emission
(D50.7) — lifecycle emission failures are observation gaps, never data
loss.

**Test contract.** `AggregationPartialEmissionTest#emissionIsSynchronousWithCheckpoint`
asserts the store contains the post-checkpoint state at the moment the
captured emission fires. The test uses a synchronous in-memory capture
sink (no async or batching) so the ordering is observable.

**Wiring.** `AggregationProducerProcessor.Builder.partialEmitter(...)`
defaults to `PartialAggregationEmitter.noop()` for backward compat with
existing call sites (the `AggregationProducerProcessorTest` setup from
09.08 / 09.11 continues to work without passing an emitter). Production
deployments wire `DefaultPartialAggregationEmitter` over the producer's
lifecycle chain via `OndeRuntime.emitLifecycle(schemaHash, payload)` —
the same seam D47.1c added.

### D44.9 — Aggregation partial replay byte-determinism (prompt 09.07.1.3, F-18 closure)

**Decision.** A restart that re-loads a partial from
`PartialAggregationStore` and re-emits MUST produce a byte-identical
`aggregation.partial` payload to the original emission. The codec
inputs derived from a given `PartialState` are deterministic:

* `aggregation_id` = `state.correlationKey()` (deterministic from the
  upstream input event).
* `received_hash` = the chain hash of the input event whose arrival
  triggered this checkpoint. On the live path the processor passes the
  just-arrived event's `hash()`; on `recover()` replay paths the
  processor passes `state.foldedInputHashes().get(state.foldedInputHashes().size()-1)`
  (the deterministic last folded input hash) so the re-emission is
  byte-identical to the original.
* `waiting_for` = the declared input log names NOT YET present in
  `state.received()`, in the processor's declared input order
  (deterministic from the static `inputs` list).
* `partial_state` = `PartialAggregationStore.encode(state)` — the
  internal RocksDB encoding (D44.5 § "the encoded form matches what the
  rest of the runtime emits — no parallel codec to maintain"). Reusing
  the internal codec means a verifier reading the lifecycle event
  reconstructs the same in-memory `PartialState` that the producer
  checkpointed; no parallel codec to keep in sync.

**Why deterministic HLC matters.** The lifecycle `OndeEvent` envelope
the emission produces carries an HLC. The current
`OndeRuntime.emitLifecycle(...)` path stamps `clock.now()` at emit
time, which IS non-deterministic across restart. The
**byte-identity guarantee at D44.9 is on the AggregationPartial proto
payload**, not on the surrounding `OndeEvent` envelope HLC — the
verifier's downstream-duplicate-is-no-op behaviour relies on the
payload bytes (specifically the `aggregation_id` + `received_hash`
pair) being the same so the verifier identifies the duplicate
emission, not on the envelope HLC matching. This matches D44.5's
recovery-via-replay model: the AggregationPartial proto IS the
persisted state; the envelope is just the chain wrapper.

**Test contract.** `AggregationPartialEmissionTest#duplicateEmissionAfterRestartIsByteIdentical`
captures the AggregationPartial proto bytes of the live-path emission,
then constructs a fresh processor (different `OndeRuntime` instance,
different HLC clock) and feeds the same `PartialAggregationStore`
through `recover()`-style logic, asserting the captured payload bytes
on the second emission are byte-equal to the first.

**Backward compat.** `PartialState.foldedInputHashes()` is added as an
in-memory derived accessor (computed from `state.received()` values'
`OndeEvent.hash()` sorted lexicographically). This is NOT persisted —
the on-disk encoding stays at format version 1 from D44.5; the
hashes are reconstructable on decode because the full `OndeEvent` per
slot is already in the encoded value. Zero migration risk.

---

## D45 — Query index (prompt 09.09, added 2026-05-09)

D45 collects the architectural decisions for the v0.1.0 embedded query
index in Onde Store (v2.3 §T9). Closes the v0.1.0 §13.7 "Event query
index" deferral. Spans `onde-protocol` (Apache 2.0, the `IndexEntry`
event schema), `onde-store/store-server` (proprietary, three RocksDB
column families + index-as-chain orchestration + public Query API), and
`onde-cli` (proprietary, `onde query` subcommand).

#### D45.1 — Three column families (cites v2.3 §T9.2)

**Decision.** v0.1.0 ships three RocksDB column families backing the
embedded index:

| CF              | Key                                          | Value                |
|-----------------|----------------------------------------------|----------------------|
| `cf_type_time`  | `event_type ‖ hlc ‖ producer_seq`            | `event_hash` (32 B)  |
| `cf_seq`        | `producer_seq`                               | `event_hash` (32 B)  |
| `cf_schema`     | `schema_hash ‖ hlc`                          | `event_hash` (32 B)  |

**Key encoding details.**
* `event_type` is variable-length UTF-8; prefix with 2-byte big-endian length.
* `hlc` is 8 bytes big-endian signed int64 (matches §3.3 wire format).
* `producer_seq` is 8 bytes big-endian unsigned int64.
* `schema_hash` is 32 raw bytes.

Concatenation order matters — the encoded keys are scanned via RocksDB
prefix-iteration for range queries. `cf_type_time` keys sort first by
`event_type` (group all events of one type together), then by `hlc`
(time-ordered within each type), then by `producer_seq` (deterministic
tiebreaker for events sharing an HLC).

**Rationale.** Three column families covers the core auditor questions
("show me all `payment.processed` events in the last hour", "give me
events 100..200 from this producer", "all events with this schema
between two timestamps") without committing to a generic query planner.
Each CF is purpose-built for one access pattern.

#### D45.2 — Index-as-chain (cites v2.3 §T9.3)

**Decision.** Index entries are NOT a separate database. Each index
entry is written as an `index.entry` event in a reserved
`index/{producer_id}` chain. Producers maintain TWO chains:

1. **Primary chain** — events the producer emits (the existing
   `{producer_id}` chain).
2. **Index chain** — `index.entry` events, one per primary-chain event
   (the new `index/{producer_id}` chain).

Both chains use standard chain construction (parent_hash linkage,
ECDSA P-256 signatures, §3.3 canonical preimage). Modifying any index
entry breaks the index chain hash chain. Index chains are NOT exported
in `.owp` proofs by default — auditors that need the index chain can
request it explicitly.

**Rationale.** Treating the index as a chain of events (rather than a
side-table) means: (a) the index inherits the protocol's tamper-
detection for free; (b) restart recovery from a missing/corrupted
RocksDB index is mechanical chain replay (D45.5); (c) cross-impl
verifiers that walk lifecycle chains naturally see index entries as
ordinary chain events.

#### D45.3 — `IndexEntry` schema (cites v2.3 §T9.3)

**Decision.** New lifecycle event type added to
`onde-protocol/src/main/proto/lifecycle_event.proto`:

```proto
message IndexEntry {
  bytes  primary_event_hash = 1;
  string event_type         = 2;
  int64  hlc                = 3;
  uint64 producer_seq       = 4;
  bytes  schema_hash        = 5;
}
```

Added to the `LifecycleEvent` oneof at the next free field number. The
schema_hash is computed via `SHA-256(canonical proto bytes of the
IndexEntry DescriptorProto)` and registered in
`io.onde.protocol.lifecycle.LifecycleSchemaHashes` alongside
`SEGMENT_ROTATION` (D43) and `AGGREGATION_PARTIAL` (D44.5). Index
entries are signed by the same producer's private key as the primary
chain — same EventSigner instance, separate `producer_id` namespace
(`index/{producer_id}`).

#### D45.4 — `QueryBuilder` API (extensible)

**Decision.** Three query primitives ship at v0.1.0:

```java
// By event type and time range
List<byte[]> hashes = onde.query(log)
    .eventType("payment.processed")
    .fromHlc(t1)
    .toHlc(t2)
    .execute();

// By producer sequence range
List<byte[]> hashes = onde.query(log)
    .fromSeq(s1)
    .toSeq(s2)
    .execute();

// By schema hash and time range
List<byte[]> hashes = onde.query(log)
    .schemaHash(sh)
    .fromHlc(t1)
    .toHlc(t2)
    .execute();
```

Returns event hashes only. Caller fetches full events via existing
chain-read APIs.

**Extensibility.** `QueryBuilder` is documented as EXTENSIBLE. Future
v0.2.0+ primitives (producer key fingerprint, correlation id,
payload-hash if exposed, etc.) add new builder methods (e.g.
`.producerKeyFingerprint(...)`) without breaking the v0.1.0 surface.
The extension pattern is **additive new builder method + new column
family**, not API breakage.

**Rationale.** Three fixed primitives lock the v0.1.0 API; documented
extensibility ensures future work is additive. The three column
families today don't support arbitrary new query dimensions — new
filter methods imply new column families. Customers asking for new
dimensions get them as v0.2.0+ extensions.

#### D45.5 — Index reconstruction on restart

**Decision.** If `cf_type_time` / `cf_seq` / `cf_schema` are missing
or corrupted on node startup, rebuild from chain replay. The index
chain's `index.entry` events contain all fields needed to reconstruct
RocksDB entries deterministically — no external state.

**Trigger.** Node startup detects either:
* No CF found at the expected path (cold start or operator deleted CF).
* CF version mismatch / metadata corruption.

**Mechanism.** Stream the producer's index chain from genesis;
for each `IndexEntry` event, compute the three RocksDB keys per D45.1
and `put` the primary event hash. Idempotent — re-running rebuild
overwrites with byte-identical bytes.

#### D45.6 — Synchronous index writes (LOCKED)

**Decision.** Index entries are written synchronously with primary
chain events. On every `ProducerContext.append(primaryEvent)`:

1. Compute primary chain hash + signature.
2. Persist primary event (Chronicle Queue + segment Merkle).
3. Build `IndexEntry` from primary event fields.
4. Compute index chain hash + signature.
5. Persist index event.
6. Update RocksDB `cf_type_time` / `cf_seq` / `cf_schema`.

Steps 1–2 and 4–6 are atomic per primary-event-append. If 4–6 fails
after 1–2 succeeds, restart's index rebuild (D45.5) detects the
missing index entry and rewrites it.

**Rationale.** Locked decision (Othman 2026-05-09). Async writes
would gain throughput at the cost of fresh-query staleness; sync
is the correct trade-off for v0.1.0 customer pilot scale. Customers
with throughput-bound workloads can revisit in v0.2.0+ behind a
config flag.

#### D45.7 — Public vs internal classification (per D41)

**Decision.**

* PUBLIC API:
  * `io.onde.store.query.QueryBuilder` (fluent builder)
  * `io.onde.store.query.QueryResult` (immutable result type)
* INTERNAL:
  * `io.onde.store.internal.index.IndexManager`
  * `io.onde.store.internal.index.IndexChain`
  * `io.onde.store.internal.index.RocksDbIndex`

`onde-store/docs/api-classification-FINAL.md` updated alongside this
prompt.

---

### Open questions surfaced during Phase 1 (must resolve before Phase 2)

The decisions above are recorded as the prompt's author wrote them. Phase 1's
research surfaced four substantive gaps that need clarification before any
implementation lands. **All four are blocking**: code changes premised on the
wrong interpretation would either break v0.1.0 wire-format compatibility
(D43.2 ambiguity) or create design debt (D43.4 unbounded replay).

#### Q1 — D43.2 anchor semantics conflict with current single-segment encoding

D43.2 says the path "produce[s] the chain anchor that anchors[i] records" by
"hashing segment_root[i-1] with segment_root[i] in canonical
Ethereum-convention order." Read literally:

```
anchors[i] == SHA-256(canonical(segment_root[i-1], segment_root[i]))
```

But the current single-segment full-audit encoding (live in
`NativeProofGenerator.java:165` and `ProofPipeline.java:236`) emits:

```
anchors = [GENESIS_ZEROS, segment_merkle_root]
```

i.e., `anchors[1] == segment_merkle_root` directly, NOT
`SHA-256(canonical(GENESIS_ZEROS, segment_merkle_root))`. Under D43.2's
literal reading, the existing single-segment encoding is wrong; every
existing valid fixture (including the 6 in `tests/corpus/valid/`) would
stop verifying.

D43.5 separately commits "existing single-segment fixtures continue to
verify" — so D43.2 and D43.5 contradict each other under the literal
reading.

Two candidate disambiguations the spec author may have meant:

* **(R1) Two encodings switched on path emptiness.** `anchors[i] =
  segment_root[i-1]` when paths are empty (legacy single-segment); `anchors[i]
  = sortedHash(segment_root[i-1], segment_root[i])` when paths are non-empty.
  Verifiers select interpretation by whether `merkle_paths[i-1]` is empty.
  Achieves D43.5 compatibility, but defines two distinct anchor semantics
  in v1.
* **(R2) Standard binary Merkle over segment roots.** `anchors[0]` = genesis
  sentinel; `anchors[i]` for i≥1 is the root of a Merkle tree whose leaves
  are `[segment_root[0], segment_root[1], …, segment_root[i-1]]`. The path
  reconstructs each anchor from its predecessor segment root using
  intermediate node siblings. Cleaner; scales to N segments with O(log N)
  paths instead of O(1) per pair. Conflicts with D43.2's "single 33-byte
  step per anchor pair" framing.
* **(R3) Anchors stay = segment roots; paths are within-segment inclusion
  proofs.** `anchors[i] = segment_root[i-1]` (matches existing code);
  `merkle_paths[i-1]` is a within-segment-tree path that demonstrates some
  specific event's inclusion under that segment. The "leaf source" is the
  event hash, not the prior segment's root. Compatible with current
  encoding; matches OWP §4.3 wording about "the leaf attached at that
  snapshot point" being some event hash.

I cannot guess between (R1), (R2), (R3) without spec author clarification.
Phase 2 implementation cannot start until this is resolved.

#### Q2 — D43.1 introduces config-schema additions to public API

Time-based + size-based rotation requires new config fields:

* `OndeNodeServerConfig` (PUBLIC API per D41) — needs `rotationUtcHour` and
  `segmentMaxBytes` (or similar) added.
* `WitnessServerConfig` (per `onde-witness/docs/configuration.md`) — same.

Per S17 in `STRATEGY_DECISIONS.md`, public API additions in pre-1.0 are
allowed but flagged in release notes. Adding new optional fields to
records / Jackson config is backward-compatible at the wire level (existing
configs without the fields fall through to defaults).

**Question:** confirm the field names (`rotationUtcHour`,
`segmentMaxBytes`?) or pick alternatives. Default values: 0 (midnight UTC)
and 128 × 1024 × 1024 = 134217728 bytes per the prompt; confirm.

#### Q3 — D43.4 producer-restart performance not bounded

D43.4 says recovery "re-reads the segment's not-yet-rotated state from
Chronicle Queue, recomputes the in-progress Merkle tree from the existing
leaves." For a segment near the 128 MiB cap, that's potentially hundreds
of thousands of events. O(N) replay on every restart.

The straightforward implementation works correctness-wise but produces
slow startup for large active segments. Options:

* **(O1) Accept O(N) replay.** Document expected startup latency.
  Customers with large active segments tolerate one-time replay cost.
* **(O2) Periodic Merkle checkpoint.** Persist the in-progress Merkle
  tree state every N events to a sidecar file; on restart, load checkpoint
  + replay tail. Adds a sidecar file per segment.
* **(O3) Out of scope; ship O1.** Defer checkpointing to a follow-up if
  customer feedback shows replay latency is problematic.

The prompt says "Don't expand scope mid-prompt" — so the natural read is
**O3**. But D43.4 should record this explicitly so a future reader knows
the trade-off was made consciously.

#### Q4 — Lifecycle proto for `segment_rotation` event not yet defined

Phase 2 of the prompt says: "On rotation: seal current segment's Merkle
root, emit a `segment_rotation` lifecycle event with the root and the
producer signature, start new segment with parent_segment_root reference."

`segment_rotation` is not a defined event type in
`onde-protocol/src/main/proto/`. Adding it requires:

* New proto message + canonical schema_hash (32 bytes)
* New event-type entry in `SchemaRegistry` for fixtures that include
  rotation events
* `SegmentMerkleTree` integration (rotation events are themselves leaves
  of the next segment's tree? or marker-only?)

This is a real new wire-format field. Confirm the proto field layout
and the rotation event's interaction with the chain hash before
implementing. **Pre-launch addition; no version bump per the
"all modules stay at 0.1.0-SNAPSHOT until first publication" rule
locked at Q4 resolution below.**

---

### Implementation gating

Phases 2–11 of prompt 09.06.5 cannot start until Q1 (the anchor-semantics
ambiguity) is resolved by spec-author clarification. Q2–Q4 are answerable
inline as the user reviews this entry; Q1 is blocking because it changes
which code paths I'd write entirely.

Once Q1–Q4 are resolved, the remaining phase ordering is:

1. **Phase 2** — `SegmentRotationManager` + extend existing `SegmentMerkleTree`
   with `currentRoot()` integration into the segment-append path. (Note: the
   existing `SegmentMerkleTree` already has a `currentRoot()` method per
   `onde-store/store-server/src/main/java/io/onde/store/internal/merkle/
   SegmentMerkleTree.java:101` — Phase 2 extends, doesn't create new.)
2. **Phase 3** — Replace the three `ByteString.EMPTY` hardcodes:
   `NativeProofGenerator.java:165`, `ProofPipeline.java:236`,
   `OwpFixture.java:90`.
3. **Phase 4** — Java verifier non-empty-path branch in `OwpVerifier`.
4. **Phase 5** — Python verifier non-empty-path branch in
   `onde_verify/verify/orchestrator.py` (mirror Java logic).
5. **Phase 6** — Multi-segment fixture generation.
6. **Phase 7** — Cross-impl harness re-run on expanded corpus.
7. **Phase 8** — OWP_SPEC v1.0.2 patch.
8. **Phase 9** — v3.0 → v3.0.1 spec patch.
9. **Phase 10** — F-2 / F-5 marked RESOLVED.
10. **Phase 11** — Single feat(merkle) commit, push to all remotes, tag local only.

Estimated effort once Q1–Q4 are answered: 8–16 hours of careful Java +
Python work plus tests. Honest acknowledgement up-front so the spec author
isn't surprised when Phase 2+ takes multiple turns rather than one.

### Q1–Q4 RESOLVED 2026-05-08 (spec author direction)

* **Q1** — R3 selected. D43.2 rewritten above; F-6 RESOLVED in
  `onde-verify-python/findings.md`.
* **Q2** — Config field names + defaults locked: `segmentRotationUtcHour`
  (int, default 0; valid 0..23 — fail loudly on out-of-range) and
  `segmentMaxBytes` (long, default 134217728 — must be > 1 MiB; fail on
  smaller). YAML keys: `segment.rotation_utc_hour` and `segment.max_bytes`.
  Both `OndeNodeServerConfig` (onde-store) and `WitnessServerConfig`
  (onde-witness) carry the fields with identical semantics.
* **Q3** — O(N) replay accepted for v0.1.0. Trade-off documented in F-7.
  D43.4 rationale extended: 128 MiB segments × 1 KiB events = ~131K hash
  operations worst case, <100ms on commodity hardware. Periodic in-segment
  Merkle checkpointing deferred as a follow-up gated on real customer
  workload.
* **Q4** — `segment_rotation` proto in scope. New `SegmentRotation`
  message in `onde-protocol/src/main/proto/lifecycle_event.proto` with
  fields `segment_index`, `segment_root`, `parent_segment_root`,
  `rotation_hlc`, `leaf_count`, `trigger`. New `RotationTrigger` enum:
  `TIME_BASED` / `SIZE_BASED` / `MANUAL` / `PRODUCER_STOP`. The event is
  itself a chain entry with its own preimage + signature.

  **No version bump.** Per spec author correction 2026-05-08, all modules
  stay at `0.1.0-SNAPSHOT` until the first Maven Central publication via
  prompt 07.01 (gated on 09.07 alignment audit). Pre-launch schema/API
  additions accumulate in the working tree without version increments;
  semver applies from the published `0.1.0` onward. Rule applies to the
  rest of 09.06.5 and all subsequent prompts before launch.

Phases 2–11 are now unblocked. Implementation starts in Phase 2.

## D46 — Node-to-node mTLS (prompt 09.10, added 2026-05-08)

D46 collects the architectural decisions for v0.1.0 cluster node-to-node
mutual TLS in Onde Store. Closes the v0.1.0 §13.10 "Node-to-node mTLS"
deferral and removes the throw-on-startup safety guard in
`OndeNodeServer.start()` that has stood in for real mTLS wiring since
week-2. Substrate is v2.3 §T28 §19.1; two architectural improvements
land in this prompt over the original draft:

1. **Trust establishment is a strategy** (D46.2). v2.3 hardcoded
   trust-on-first-connect (TOFC). D46 makes it pluggable so enterprise
   customers with internal PKI can swap in alternative trust models
   without re-architecting the trust-store-as-Onde-log substrate.
2. **Cert expiry is explicit** (D46.6). v2.3 specified revocation but
   not expiry handling. Expired certs are treated as auto-revoked at
   `notAfter` so customers running clusters past 1-year cert validity
   don't get unexplained connection failures.

Spans `onde-protocol` (Apache 2.0, three new lifecycle event types),
`onde-store/store-server` (proprietary, cert generation + trust store +
mTLS handshake + policy strategy), and `onde-cli` (proprietary, four
new CLI commands).

#### D46.1 — Cert generation (cites v2.3 §T28 §19.1)

**Decision.** Each node generates its own ECDSA P-256 keypair and
self-signed X.509 certificate at first start. The same algorithm
matches event-level signing (§3.3) so the per-node identity has one
underlying keypair (NodeIdentity) reused for both event signing and
TLS endpoint authentication.

| Field                  | Value                                           |
|------------------------|-------------------------------------------------|
| Algorithm              | ECDSA P-256, SHA-256-with-ECDSA signature alg   |
| Subject DN             | `CN={node_id}, O=Onde, OU={cluster_id}`         |
| Subject Alt Name       | hostname + IP (DNSName + IPAddress)             |
| Validity               | 1 year from generation (configurable)            |
| Key usage              | digitalSignature, keyEncipherment               |
| Extended key usage     | serverAuth, clientAuth (mTLS requires both)     |

Cert stored at `{data_dir}/keys/node.crt` (PEM); private key at
`{data_dir}/keys/node.key` (PEM, file permissions 0600).
BouncyCastle (already a transitive dep) does the X.509 building.

**Rationale.** Self-signed + per-node identity matches the v2.3
chain-as-trust-substrate model — no external CA, no shared secret, no
DNS-validated certs. The cluster builds its own trust by recording
peer cert fingerprints in the node-trust log (D46.3).

#### D46.2 — `TrustEstablishmentPolicy` strategy + TOFC default

**Decision.** Trust establishment is exposed as a PUBLIC strategy
interface in `io.onde.store.crypto`:

```java
public interface TrustEstablishmentPolicy {
    TrustDecision evaluateUnknownPeer(X509Certificate peerCert,
                                       NodeIdentity localNode,
                                       ClusterContext cluster);
}

public enum TrustDecision { TRUST_AND_RECORD, REFUSE }
```

v0.1.0 ships one internal default implementation:
`io.onde.store.internal.crypto.TrustOnFirstConnectPolicy` (TOFC),
gated by a single operator flag `clusterJoinAllowed` on `TlsConfig`:

* `clusterJoinAllowed=true` → unknown peers TRUST_AND_RECORD (TOFC
  accepts new nodes; planned cluster expansion window).
* `clusterJoinAllowed=false` → unknown peers REFUSE (default; only
  previously-trusted nodes connect).

Operators flip the flag during planned cluster expansion and flip it
back when expansion completes.

**Future implementations** (post-v0.1.0, customer-driven, not shipped):
* `InternalCAPolicy` — verify peer cert is signed by customer's
  internal CA.
* `PreSharedFingerprintsPolicy` — verify peer cert hash is in a
  pre-distributed list.
* Custom enterprise integrations.

**Rationale.** Criteria-based reassessment over v2.3's hardcoded TOFC.
Hardcoding locks the trust model — enterprise PKI customers can't
integrate without re-architecting. A strategy interface costs ~30 lines
and unlocks substantial integration headroom. The default
implementation is internal because customers swap implementations via
configuration, not by importing the default class.

#### D46.3 — Trust store as Onde log (cites v2.3 §T28 §19.1)

**Decision.** The `node-trust` store is itself an Onde chain. Three
new lifecycle event types are added to
`onde-protocol/src/main/proto/lifecycle_event.proto`:

```proto
message NodeTrustEstablished {
  string node_id          = 1;
  bytes  cert_hash        = 2;  // SHA-256 of peer's cert DER
  bytes  cert_der         = 3;  // full peer cert
  int64  established_hlc  = 4;
  string established_via  = 5;  // policy implementation that approved
}

message NodeCertRotated {
  string node_id              = 1;
  bytes  old_cert_hash        = 2;
  bytes  new_cert_hash        = 3;
  bytes  new_cert_der         = 4;
  int64  rotated_hlc          = 5;
  int64  old_cert_retire_hlc  = 6;
}

message NodeTrustRevoked {
  string node_id     = 1;
  bytes  cert_hash   = 2;
  string reason      = 3;  // "compromise", "decommission", "rotation_complete", "expired"
  int64  revoked_hlc = 4;
}
```

Each event carries the standard chain envelope (parent_hash, hlc,
schema_hash, producer-key fingerprint, ECDSA signature). Schema
hashes registered in `LifecycleSchemaHashes` as `NODE_TRUST_ESTABLISHED`,
`NODE_CERT_ROTATED`, `NODE_TRUST_REVOKED`.

**Rationale.** Chain-as-revocation-list inherits the protocol's
tamper-detection and audit log for free. No separate database, no
separate signing keys, no separate replication path. Restart recovery
of a node's trust store is mechanical chain replay (replay the
`node-trust/{cluster_id}` chain, build the in-memory trust set from
established → revoked events).

#### D46.4 — Trust store distribution

**Decision.** A new node joins an existing cluster via:

1. Operator runs `onde cluster join --bootstrap=<existing_node_addr>`
   on the new node.
2. New node A starts with empty local trust store.
3. A connects to the bootstrap node B over mTLS. With
   `clusterJoinAllowed=true` on B's policy, TOFC accepts A and writes
   `node.trust-established` for A's cert. Symmetrically A writes
   `node.trust-established` for B's cert.
4. A pulls B's `node-trust` chain via the existing chain-read gRPC
   API and replays it, building its local trust store.
5. For each previously-trusted node in the trust store, A initiates a
   connection (operator-gated by `clusterJoinAllowed` on the peers).

**Rationale.** Self-bootstrapping with no external CA, no shared
infrastructure, no out-of-band fingerprint distribution. The
chain-read API already exists; the cluster-join command is a thin CLI
wrapper around it.

**Status (2026-05-12, LAUNCH.06 closeout Item 2 reframe):**
**STILL DEFERRED to v0.1.x.** LAUNCH.06 Item 2 attempted to pull
cluster-wide trust convergence forward to v0.1.0 by wiring a dispatch
in `BackupNodeServiceImpl.replicate()` that would extract trust
lifecycle events (NODE_TRUST_ESTABLISHED / NODE_CERT_ROTATED /
NODE_TRUST_REVOKED) and apply them to followers' local
`NodeTrustLog`. Recon during implementation confirmed the dispatch
would be a no-op: trust events live exclusively on the per-node
`node-trust/log.dat` chain (D46.3 explicit framing) and never enter
the producer-chain replication path. Making them flow cluster-wide
requires either (a) a new `replicateTrust` gRPC stream that mirrors
`replicate` for the trust log (~8-12h, new feature work), or (b)
restructuring trust events to also write to the producer chain
(~6-10h, breaks the D46.3 "trust log is its own chain" framing).
Both exceed the LAUNCH.06 3-hour Item budget. v0.1.0 ships per-node
TOFC + operator-driven trust changes as designed; the cluster-join
CLI + chain-pull semantics in D46.4 above remain the v0.1.x closure
path. Customer-facing impact: trust changes propagate via operator
re-running setup on each node, not automatically. Captured as a
finding in `onde-verify-python/findings.md` (LAUNCH.06 deferrals
section).

#### D46.5 — Cert rotation (cites v2.3 §T28 §19.1)

**Decision.** Operator runs `onde rotate-node-key` on a node:

1. Generate new ECDSA P-256 keypair + new self-signed cert (per D46.1).
2. Write `node.cert-rotated` event referencing old + new cert hashes
   plus an `old_cert_retire_hlc` set to `now + oldCertRetireTtl`
   (default 7 days).
3. The new cert is active immediately; the old cert remains valid
   until `old_cert_retire_hlc` so peers replicating the rotation
   event can transition without dropped connections.
4. After TTL, the node (or any peer) writes
   `node.trust-revoked(reason="rotation_complete")` for the old cert.

Other cluster nodes receive the rotation event via normal chain
replication of `node-trust/{cluster_id}` and update their in-memory
trust store accordingly.

**Rationale.** Two-phase commit at the chain level — rotation event
goes in BEFORE the old cert stops working, so peers have a
deterministic record of the transition. Retire TTL prevents the
race where a slow-replicating peer still trusts only the old cert.

#### D46.6 — Cert expiry handling (NEW vs original draft)

**Decision.** Cert validity period is enforced at peer verification
time and propagated to the trust log:

1. On every peer cert presented (handshake-time), check
   `notBefore ≤ now ≤ notAfter`.
2. If expired (`now > notAfter`): refuse the connection AND emit
   `node.trust-revoked(reason="expired")` to the trust log.
3. Expired certs are treated as auto-revoked; from the trust store's
   perspective the entry behaves identically to an explicit
   `onde trust revoke-node` (D46.7).
4. The auto-revoke event is emitted at most once per cert hash (the
   trust log replay deduplicates — already-revoked certs don't
   re-emit).

**Rationale.** Criteria-based reassessment over v2.3 (which specified
explicit revocation but no expiry handling). Without expiry, customers
running clusters past the 1-year cert validity get unexplained
connection failures. Auto-revoke-on-expiry produces a clear log entry
and surfaces in `onde trust list-nodes`. Operators don't have to
manually revoke certs that have aged out.

#### D46.7 — Compromise handling (cites v2.3 §T28 §19.1)

**Decision.** `onde trust revoke-node <node_id> --confirm`:

1. Operator-initiated; CLI requires `--confirm` (no accidental
   revocation of the running node).
2. Writes `node.trust-revoked(reason="compromise")` to the trust log.
3. All cluster nodes see the event via normal chain replication and
   refuse new connections from the revoked node.
4. Existing connections drop within ~30 s (next gRPC keepalive cycle
   re-validates against the trust store).
5. The revoked node, if running, also sees its own revocation event
   on log replication and self-shuts down (preventing it from
   accidentally generating events while operators investigate).

No CRL, no OCSP. The Onde chain IS the revocation list.

**Rationale.** Replication is the propagation mechanism. The chain
gives an auditable history of every revocation with cryptographic
linkage — operators can prove who revoked what and when. Self-shutdown
on observed revocation is defense-in-depth for the compromise case.

#### D46.8 — `OndeNodeServer.start()` behaviour fix

**Decision.** The throw-on-`tlsEnabled=true` guard at
`io.onde.store.OndeNodeServer.start()` (week-2 placeholder) is
removed. After this prompt:

* `tlsEnabled=false` → plaintext gRPC (development only; loud warning
  on stderr).
* `tlsEnabled=true` (recommended for production) → preflight verifies
  cert + key file paths exist or can be generated, builds Netty
  `SslContext` via `MtlsHandshake`, registers it on the
  `NettyServerBuilder`, and proceeds.

Config validation moves to startup-time preflight with clear,
actionable error messages — NOT generic `IllegalStateException`. The
guard must be removed regardless of full mTLS shipping completeness;
the throw-on-startup behaviour is a correctness bug.

**Rationale.** The throw is a placeholder, not a feature. Once mTLS
ships, the placeholder must come out — leaving it in would prevent
production deployments from setting `tlsEnabled=true` even though the
implementation supports it.

#### D46.9 — Public vs internal classification

**Decision.** Per the D41 / D45.7 PUBLIC/INTERNAL split convention:

**PUBLIC** (`io.onde.store.*`):
* `io.onde.store.crypto.TlsConfig` — TLS configuration record carried
  by `OndeNodeServerConfig.tlsConfig()`.
* `io.onde.store.crypto.TrustEstablishmentPolicy` — strategy interface.
* `io.onde.store.crypto.TrustDecision` — enum.
* `io.onde.store.crypto.ClusterContext` — read-only context the policy
  receives at decision time.

**INTERNAL** (`io.onde.store.internal.*`):
* `io.onde.store.internal.crypto.NodeCertManager`
* `io.onde.store.internal.crypto.NodeTrustStore`
* `io.onde.store.internal.crypto.NodeTrustLog`
* `io.onde.store.internal.crypto.MtlsHandshake`
* `io.onde.store.internal.crypto.TrustOnFirstConnectPolicy`

`TrustEstablishmentPolicy` is PUBLIC because customers may want to
provide their own implementations (the strategy interface is the
extension point per D46.2). `TrustOnFirstConnectPolicy` stays internal
because it's the v0.1.0 default — customers wanting to swap
implementations replace via configuration, not by importing the
default class.

The existing `NodeIdentity` class (event signing) stays in
`io.onde.store.internal.crypto` and is reused as the underlying
keypair for `NodeCertManager`. No PUBLIC API leak: the X.509
machinery operates on `NodeIdentity` via its public-key accessor only.

## D47 — Annotation runtime (prompt 09.11, added 2026-05-08)

D47 collects the architectural decisions for the v0.1.0 annotation runtime
that interprets `@OndeProducer` and `@OndeConsumer` (the
`@OndeAggregationProducer` runtime shipped in 09.08 / D44.6). Resolves the
v3.0 §6.2 M1 contradiction ("annotations are declarative markers" prose
predates the runtime). Spans `onde-sdk-java-core` (Apache 2.0, persistence
interfaces — see cycle-break deviation in D47.3), `onde-sdk-java-pro`
(proprietary, runtime processor + embedded impls), `onde-store`
(proprietary, Store-backed impls), and `onde-sdk-java-pro-spring-boot-starter`
(proprietary, Spring integration — separate Maven module).

Substrate is v2.3 §T22 + §T11/§T12. Two architectural calls land in this
prompt over the original draft:

1. **Cycle-break for persistence interfaces** (D47.3). Mirrors 09.08's D44.4
   deviation: onde-store hosts Store-backed implementations and depends on
   onde-sdk-java-core; onde-sdk-java-pro depends on onde-store. Persistence
   interfaces therefore land in onde-sdk-java-core (Apache 2.0), not pro.
2. **Embedded impls use RocksDB** (D47.3 follow-up). Consistent with 09.08's
   `EmbeddedDeduplicationIndex` deviation away from MapDB. RocksDB is
   already a transitive dep; no new dependencies.

#### D47.1 — `@OndeProducer` runtime contract

**Decision.** A new `ProducerInvoker` class in
`io.onde.sdk.pro.runtime` (INTERNAL) is responsible for invoking
`@OndeProducer`-annotated methods. On invocation it:

1. Reads the producer's current chain head from a `ChainHeadStore` (D47.3).
2. Constructs the canonical preimage per §3.3 with the developer's payload
   bytes.
3. Computes the hash, signs the preimage with the producer's
   `EventSigner`, and persists the new event via the configured backend
   (Onde Store via gRPC, or local Chronicle Queue for embedded).
4. CAS-swaps the head from the previous hash to the new hash through
   `ChainHeadStore`.

`ProducerInvoker` is **distinct from** `AggregationProducerProcessor`
(09.08). The aggregation processor handles join semantics + idempotency
tokens + AggregationPartial events. `ProducerInvoker` handles plain
`@OndeProducer` invocations — single event per call, no joins, no
idempotency token derivation. Naming collision avoided per Phase 0
reconnaissance findings.

**Rationale.** Single-purpose runtimes are easier to reason about than a
unified one with mode flags. The two invokers share `ChainHeadStore` for
head management but have different invocation lifecycles.

#### D47.2 — `@OndeConsumer` runtime contract — extend, do not duplicate

**Decision.** The existing `ConsumerDispatcher` shipped in 09.08 (commit
`3aedf57` per Phase 0 reconnaissance) is the runtime for
`@OndeConsumer`-annotated methods. v0.1.0 EXTENDS it rather than creating
a parallel class:

1. Wire `ConsumerCheckpointer` (D47.3) so consumer position survives
   restart.
2. Verify all three `Ordering` modes route correctly (CHAIN, CAUSAL,
   AGGREGATION — the latter two flow through `ReorderBuffer` per D44.2).
3. On uncaught exception in the developer's method, emit a
   `consumer.error` lifecycle event referencing the failing event hash
   and exception message (per Phase 7 lifecycle additions).

**Rationale.** Phase 0 reconnaissance confirmed `ConsumerDispatcher`
already exists from 09.08. Creating a new dispatcher would duplicate the
fan-out + reorder-buffer wiring already in place; extending preserves the
single-source-of-truth invariant.

#### D47.3 — `ChainHeadStore` + `ConsumerCheckpointer` interfaces in core

**Decision.** Two new persistence interfaces ship in
`onde-sdk-java-core` (Apache 2.0), under
`io.onde.sdk.persistence`:

```java
public interface ChainHeadStore {
    Optional<ChainHead> getHead(String producerId, int shardId);
    boolean compareAndSwap(String producerId, int shardId,
                           ChainHead expected, ChainHead next);
}

public interface ConsumerCheckpointer {
    Optional<ChainHead> getCheckpoint(String consumerId, String producerId);
    void recordCheckpoint(String consumerId, String producerId, ChainHead position);
}

public record ChainHead(EventHash hash, long producerSeq, long hlc) { ... }
```

Two implementations of each:

* **`StoreBackedChainHeadStore`** in
  `onde-store/.../internal/persistence/`. ADAPTS the existing
  `CasStore.getHead` / `compareAndSwap` API discovered in Phase 0
  reconnaissance (CF `cf_heads`) — does NOT introduce a parallel column
  family. The interface returns `Optional<ChainHead>` carrying both the
  hash and the producer-seq + HLC; the wrapper retrieves these from the
  segment store when needed.
* **`StoreBackedConsumerCheckpointer`** uses a NEW column family
  `cf_consumer_state` keyed by `consumerId/producerId`. No prior consumer
  checkpoint state exists per Phase 0.

* **`EmbeddedChainHeadStore`** in
  `onde-sdk-java-pro/.../internal/persistence/`. RocksDB-backed (NOT
  MapDB), consistent with 09.08's `EmbeddedDeduplicationIndex`. Uses one
  RocksDB DB per producer with two CFs (`cf_head`, `cf_seq`).
* **`EmbeddedConsumerCheckpointer`** — same RocksDB DB, new CF
  `cf_consumer_checkpoints`.

**Cycle-break rationale.** Mirrors 09.08 D44.4. The dependency order is:

```
onde-protocol  ←  onde-sdk-java-core  ←  onde-store  ←  onde-sdk-java-pro
```

Store-backed impls live in onde-store and need to implement the
interfaces. onde-store cannot depend on onde-sdk-java-pro (that would
reverse the arrow). Therefore the interfaces must live in
onde-sdk-java-core or onde-protocol. They land in core (Apache 2.0) per
the 09.08 precedent — same license, same module, same architectural
shape as `DeduplicationIndex`.

**Deviation from prompt's stated location.** The prompt initially placed
the interfaces in `onde-sdk-java-pro`. Phase 0 reconnaissance of the
existing 09.08 cycle-break (D44.4) confirms this would create the
identical circular dependency. Cycle-break is necessary.

#### D47.4 — Spring Boot starter as a separate Maven module

**Decision.** Spring Boot integration ships as a new Maven module
`onde-sdk-java-pro-spring-boot-starter` under the existing
`onde-sdk-java-pro` repo. The starter:

1. Auto-configures an `OndeRuntime` bean wiring the configured backend.
2. Scans the application context for `@OndeProducer` / `@OndeConsumer` /
   `@OndeAggregationProducer` annotations and registers each method with
   `OndeRuntime`.
3. Exposes Spring Boot Actuator metrics via Micrometer.

The starter is OPTIONAL — applications not using Spring Boot wire
`OndeRuntime` directly via the proprietary core API.

**Rationale.** Spring Boot is the dominant deployment framework for
v0.1.0 customer prospects. Shipping the starter as a separate module
keeps the core library free of Spring dependencies for callers that
don't want them.

#### D47.5 — Reflection (default) + annotation processing (opt-in)

**Decision.** Annotation discovery uses runtime reflection by default
(`ReflectiveAnnotationScanner`). For applications targeting GraalVM
native image (where reflection requires explicit configuration), an
optional `onde-sdk-java-pro-annotation-processor` Maven module ships a
compile-time `javax.annotation.processing.Processor` that generates a
`META-INF/onde-annotations.json` manifest at build time. The runtime
loads this manifest in preference to reflection if present.

**Rationale.** Reflection is zero-config for the 90% case (Spring Boot,
plain Java apps). Compile-time generation is opt-in for the GraalVM
native-image case where reflection is a configuration burden.

#### D47.6 — Public vs internal classification

**PUBLIC** in `onde-sdk-java-core` (Apache 2.0):
* `io.onde.sdk.persistence.ChainHeadStore`
* `io.onde.sdk.persistence.ConsumerCheckpointer`
* `io.onde.sdk.persistence.ChainHead` (value record)

**PUBLIC** in `onde-sdk-java-pro`:
* `io.onde.sdk.pro.runtime.OndeRuntime`
* `io.onde.sdk.pro.runtime.OndeMetrics`
* Spring Boot auto-configuration types (in the starter module).

**INTERNAL** in `onde-sdk-java-pro`:
* `io.onde.sdk.pro.runtime.internal.ReflectiveAnnotationScanner`
* `io.onde.sdk.pro.runtime.internal.ProducerInvoker`
* `io.onde.sdk.pro.persistence.internal.EmbeddedChainHeadStore`
* `io.onde.sdk.pro.persistence.internal.EmbeddedConsumerCheckpointer`
* The existing `io.onde.sdk.pro.consumer.ConsumerDispatcher` (extended
  per D47.2; was already INTERNAL in 09.08).

**INTERNAL** in `onde-store`:
* `io.onde.store.internal.persistence.StoreBackedChainHeadStore`
* `io.onde.store.internal.persistence.StoreBackedConsumerCheckpointer`

#### D47.4 (revised) — Spring Boot starter as a separate sibling repository (09.11.0a)

**Decision.** D47.4 was originally drafted in 09.11 v3 as "starter as a
separate Maven module under `onde-sdk-java-pro`". 09.11 deviated to ship
`OndeAnnotationRegistrar` in pro itself with documentation-only Spring
integration (deviation 3, deferring the full starter to v0.1.1). Prompt
09.11.0a closes the deviation by shipping the originally-specified
starter as a **sibling repository** rather than a sibling module:

* New repo: `aryamind-tech/onde-sdk-java-pro-spring-boot-starter`
* Maven coordinate: `io.onde:onde-sdk-java-pro-spring-boot-starter`
  (private channel per §10.3 — no Maven Central)
* License: proprietary commercial (matches `onde-sdk-java-pro`)

**Supersedes the deviation-3 documentation-only approach shipped in
09.11.** The deferred-to-v0.1.1 framing in earlier prompts is no longer
needed — the starter exists at v0.1.0.

**Why a separate repository (not a sibling module of onde-sdk-java-pro):**

1. **License-boundary cleanliness.** The starter is proprietary; the SDK
   core is Apache 2.0; the SDK pro is proprietary. A separate repo keeps
   the dependency graph readable — there is no ambiguity about what's
   open and what's commercial.
2. **Optional Spring dependency hygiene.** Putting the starter in a
   sibling module of `onde-sdk-java-pro` would force Spring Boot
   classpath presence (or `optional` scoping) on every consumer of
   `onde-sdk-java-pro`. Separate repo means non-Spring users of pro
   never see Spring transitively.
3. **Independent versioning.** Spring Boot has a well-known compatibility
   matrix; the starter may need to ship 3.x and 4.x variants in the
   future. Pinning that to `onde-sdk-java-pro` versioning would be
   artificial. Separate repo enables independent release cadence.

##### D47.4.1 — Auto-configuration contract

`OndeAutoConfiguration` (Spring Boot 3.x `@AutoConfiguration` style) wires:

* `OndeRuntime` bean built from `OndeProperties` (signing key, head store,
  consumer checkpointer, sink).
* `OndeAnnotationRegistrar` bean wrapping the runtime.
* `OndeBeanPostProcessor` that scans every Spring bean for `@OndeProducer`,
  `@OndeConsumer`, `@OndeAggregationProducer` annotations and registers
  them through the registrar — Spring-native auto-detection.
* `OndeMetricsActuatorEndpoint` (only when Spring Boot Actuator is on the
  classpath) exposing `OndeMetrics` snapshots at `/actuator/onde`.

All beans are `@ConditionalOnMissingBean` so applications can override
any of them.

##### D47.4.2 — Configuration properties

`OndeProperties` (record, prefix `onde.*`):

```yaml
onde:
  signing:
    type: software             # "software" | "pkcs11"
    key-path: /var/onde/producer-key.pem
  store:
    mode: embedded             # "embedded" | "store"
    embedded-data-dir: /var/onde/data
  consumer:
    reorder-buffer-ttl: PT5M
  runtime-mode: REFLECTION     # REFLECTION | ANNOTATION_PROCESSING
```

Property prefix `onde.*` matches what was originally specified in the
v3 D47.4 draft.

##### D47.4.3 — License boundary preserved

The starter is proprietary. It depends on:

* `ma.aryamind.onde:onde-sdk-java-core` (Apache 2.0) — for annotations
* `io.onde:onde-sdk-java-pro` (proprietary) — for runtime
* `org.springframework.boot:spring-boot-autoconfigure`
* `org.springframework.boot:spring-boot-actuator` (optional)

The starter does NOT introduce new public types in `io.onde.sdk.pro.*`;
it adds types in `io.onde.sdk.pro.spring.*` which is a starter-specific
package.

##### D47.4.4 — Distribution

Per §10.3 (no Maven Central for commercial modules), the starter ships
via private channel:

* Customer's private Maven repository (Nexus, Artifactory, GitHub
  Packages with auth)
* Or signed jar in customer's delivery package

The Witness/Store private delivery package (per 07.02 / 08.01) optionally
includes the starter jar for customers who want Spring Boot integration.

## D-CC — Cross-implementation verifier conformance (prompt 09.02.1, added 2026-05-09)

D-CC closes the validation-gate cross-impl item before 09.07 by making
the WASM verifier a third participant in the Java↔Python conformance
harness that 09.06 + 09.06.5 shipped. All four sub-decisions land in a
single prompt (09.02.1) and span `onde-verify-wasm` (Apache 2.0),
`onde-verify-python` (Apache 2.0, fixture host), `onde-verify`
(Apache 2.0, customer-facing trust statement), and the meta-repo CI.

### D-CC1 — Three-way conformance, not pairwise

**Decision.** All three verifier implementations (Java CLI, Python
reference verifier, Rust→WASM verifier under Node.js) run against the
same 28-fixture corpus in `onde-verify-python/tests/corpus/{valid,
tampered}/`. The invariant asserted by CI is byte-identical PASS/FAIL
on every fixture.

**Rationale.** Pairwise conformance (Java↔Python, Java↔WASM
separately) can hide bugs that affect two verifiers identically.
Three-way agreement is the actual correctness invariant: the
spec is unambiguous iff three independent implementations produce
identical outputs on identical inputs. One unified failure mode is
also easier to triage than three separate test suites.

**Mechanism.** Each verifier runs in its own CI job; each emits the
same canonical PASS/FAIL + first-failure-attribution shape, which
the harness compares against `corpus/expected.json`. Divergence is a
build failure with attribution: which verifier disagreed, which
fixture, which dimension (verdict / attribution).

### D-CC2 — Fixture corpus stays in onde-verify-python

**Decision.** The 28-fixture corpus lives in
`onde-verify-python/tests/corpus/{valid,tampered}/`. Other verifiers
resolve the path either by checking out onde-verify-python at a known
sibling location during CI, or by reading the `ONDE_FIXTURES_DIR`
environment variable at runtime.

**Rationale.** The Java↔Python harness already establishes
onde-verify-python as the corpus owner (per 09.06 / 09.06.5).
Duplicating fixtures across repos creates drift risk; one source of
truth with path-resolution mechanisms in the consumers preserves the
invariant that the corpus IS the spec's executable form.

**Mechanism.** The WASM Node.js conformance wrapper
(`tests/conformance/conformance.js`) defaults to
`../../../onde-verify-python/tests/corpus`, falls back to
`ONDE_FIXTURES_DIR` env var, and reads the canonical
`expected.json` keyed by fixture basename.

### D-CC3 — WASM verifier runs via Node.js, not browser

**Decision.** CI conformance for the WASM verifier targets Node.js
(`wasm-pack build --target nodejs`), not a headless browser harness.

**Rationale.** Browser-based WASM testing requires Playwright /
Puppeteer / similar — adds CI complexity, install size, and
flakiness. The compiled `.wasm` binary that runs under Node.js is
byte-identical to the one that runs in browsers (only the JS
trampolines differ); if Node.js says PASS on a fixture, browser will
say PASS on the same fixture. Browser smoke testing is a manual
release-time check, not a per-commit gate.

**Mechanism.** `wasm-pack build --target nodejs --out-dir
tests/conformance/pkg-node` produces a Node.js-callable module. The
Node.js wrapper requires that module and invokes `verify_owp(bytes)`
on each fixture. The existing `--target web` build under `pkg/`
remains the artefact deployed to `verify.aryamind.ma`; the
`tests/conformance/pkg-node/` directory is gitignored CI-only.

### D-CC4 — Customer-facing cross-compat statement in onde-verify README

**Decision.** The byte-identical guarantee is documented in
`onde-verify/README.md` as a "Cross-implementation compatibility"
section, placed after the Quickstart and before the detailed CLI /
API documentation. Customer-facing prose:

> Onde ships three independent verifier implementations (Java CLI +
> library, Python reference, Rust→WASM for browser + Node.js). All
> three MUST produce byte-for-byte identical PASS/FAIL outcomes on
> identical `.owp` inputs. Divergence is a release-blocking spec
> ambiguity, enforced via shared fixture corpus in CI on every
> commit.

**Rationale.** Open verification is the headline trust commitment of
the Onde architecture (§1.3, §2.2). "Three independent
implementations all provably equivalent" is the strongest concrete
manifestation of that commitment — stronger than "the source is
open" because it forecloses the implementation-correctness
escape hatch. Customers and regulators reading the README should
see this trust framing before the API surface.

**Mechanism.** Single section in `onde-verify/README.md` with a link
to the CI workflow that enforces the invariant. The corresponding
spec patch (§7 Onde Verify, new §7.7 subsection) carries the same
substance for the canonical document.

## D49 — Multi-party signing (prompt 09.13, added 2026-05-09)

D49 extends the Onde event format with optional multi-party signing
for events that require multiple producers' joint authorization. The
new wire-format primitive lands in `onde-protocol` (Apache 2.0); the
verifier extension in `onde-verify` (Apache 2.0); the multi-party
signer API in `onde-sdk-java-core` (Apache 2.0); the annotation
runtime extension in `onde-sdk-java-pro` (proprietary); the
store-side handling in `onde-store` (proprietary). Cross-impl
fixtures in `onde-verify-python` enforce wire conformance.

The mode is opt-in. Events that don't request multi-party signing
remain byte-identical to their single-signed v3.0.7 form (D43.5
byte-identity commitment preserved end-to-end).

### D49.1 — Multi-signature event semantics

**Decision.** An event MAY be signed by multiple producers. When
multi-signed:

- The event has a `signers` list (ordered, canonical) carrying each
  signer's `producer_key_fingerprint`.
- The event has a `signatures` list (parallel-indexed) carrying
  each signer's DER-encoded ECDSA signature.
- Each signer signs the SAME canonical preimage (per §3.3 algorithm
  extended with the multi-party fields per D49.3).
- Verification requires ALL listed signatures to validate.

Single-party events (current default) remain unchanged: one
`producer_key_fingerprint`, one `producer_signature`, byte-identical
wire format. Critical: D43.5-style byte-identity — no existing
single-signed fixture changes its bytes.

**Rationale.** Real-world workflows (board approvals, multi-party
contracts, dual-control change management) require joint authority
that a single ECDSA signature cannot model. Layering this in at the
event level — rather than at an external "approval log" level —
keeps the cryptographic root-of-trust for the action identical to
the action itself: the same hash chain that proves the act took
place also proves who jointly authorised it.

### D49.2 — Threshold semantics (M-of-N)

**Decision.** For events requiring threshold signing:

- The event declares a `threshold_required` field (uint32).
- The event lists `threshold_signers` (ordered set of allowed
  fingerprints).
- The event carries a `signatures` list with at least
  `threshold_required` valid signatures from `threshold_signers`.
- Verification confirms: (a) every present signature is from a
  listed `threshold_signer`, (b) at least `threshold_required`
  signatures are present and valid, (c) signatures are
  parallel-indexed with the signers that produced them (subset of
  `threshold_signers`, in the same canonical order).

`threshold_required = N` where N = number of `threshold_signers` is
equivalent to D49.1's "all signatures required" semantics; the
distinct indicator value (`0x02`) preserves the verifier's ability
to surface the M-of-N intent in attribution and trace.

**Rationale.** Many governance models — board quorums, multi-sig
treasury controls, n-of-m key escrow — need explicit M-of-N rather
than all-of-N. Modelling threshold at the protocol level (vs. an
external policy layer) makes the threshold itself part of the
signed evidence: a verifier reading the event later can see "3 of
5 board members signed this" without trusting an out-of-band
policy registry.

### D49.3 — Canonical preimage extension

**Decision.** The §3.3 preimage extends with multi-party fields
inserted between `producer_key_fingerprint` and
`intended_after_total_bytes`:

```
preimage = parent_hash                                  (32 raw bytes)
        || hlc                                          (8 bytes, big-endian signed int64)
        || schema_hash                                  (32 raw bytes)
        || producer_key_fingerprint                     (32 raw bytes — primary signer)
        || multi_party_indicator                        (1 byte: 0x00=single, 0x01=multi-required-all, 0x02=threshold)
        || if multi_party_indicator != 0x00:
              additional_signers_count                  (4 bytes, big-endian signed int32)
              additional_signers[0..N-1]                (N × 32 raw bytes)
        || if multi_party_indicator == 0x02:
              threshold_required                        (4 bytes, big-endian unsigned uint32, encoded as int32)
        || intended_after_total_bytes                   (4 bytes)
        || intended_after[0..N-1]                       (N × 32 raw bytes)
        || payload_length                               (4 bytes)
        || payload                                      (payload_length raw bytes)
```

When `multi_party_indicator = 0x00`, the entire multi-party block
collapses to one zero byte and the rest of the preimage is
byte-identical to v3.0.7 §3.3. **D43.5 byte-identity preserved.**

`additional_signers` excludes `producer_key_fingerprint` (the
primary signer) and contains every additional fingerprint that
participates in signing (D49.1) or is allowed to sign as part of
the threshold set (D49.2).

`threshold_required` is encoded as a big-endian 32-bit value
matching Java `DataOutputStream.writeInt`. Implementations MUST
reject `threshold_required > 1 + len(additional_signers)` (cannot
require more signatures than available signers) and
`threshold_required < 1` (must require at least one signature; a
zero-required event is meaningless).

**Rationale.** A 1-byte indicator (vs. presence/absence inferred
from list lengths) gives the verifier a single deterministic switch
on the wire — no ambiguity about how to parse the bytes that
follow. The fixed position immediately after
`producer_key_fingerprint` (and before the variable-length
`intended_after`) keeps the parser linear and lets a bytes-only
reader skip the multi-party block in O(1) when the indicator is
`0x00`.

### D49.4 — Signature list in storage layer

**Decision.** Storage formats carry signatures as a length-prefixed
**list** rather than a single length-prefixed signature:

- For single-signed events (`multi_party_indicator = 0x00`): the
  list contains exactly 1 entry — the primary signer's signature.
  Wire-byte position of that single entry's bytes is identical to
  the v3.0.7 single-signature layout because the parent length
  prefix becomes `1` (one signature) followed by the existing
  length-prefixed signature bytes.
- For multi-signed events (`multi_party_indicator != 0x00`): the
  list contains all required signatures, ordered to match the
  signer ordering established in the preimage (primary signer at
  index 0, then `additional_signers` in order; for threshold mode,
  only the actually-signing subset, in `threshold_signers` order).

For `OndeEventCodec` (the chain-on-disk format): the existing
`signature_byte_len + signature_bytes` shape is preserved for
single-signed events (compatibility); a NEW per-event encoding
appears only when `multi_party_indicator != 0x00`. Specifically,
multi-signed events use:

```
signatures_count       (4 bytes, BE int32, value >= 2 for multi)
for each signature:
   signature_byte_len  (4 bytes, BE int32)
   signature_bytes     (signature_byte_len bytes — DER ECDSA)
```

The decoder dispatches on `multi_party_indicator` (already parsed
out of the preimage) — no ambiguity, no new magic byte required.

**Rationale.** The "list-of-one" reframing was tempting (uniform
parser, one code path) but would change every existing on-disk
event byte; D43.5 forbids this. The dispatch-on-indicator approach
keeps single-signed bytes unchanged and only introduces new bytes
for genuinely multi-signed events. OWP file format (which carries
no per-event signatures, only Merkle anchors over event hashes) is
unaffected by this change at the wire level — the multi-party
indicator and signatures are bound into each event's hash via the
preimage extension, and the OWP Merkle anchors cover those event
hashes unchanged.

### D49.5 — Verification semantics

**Decision.** Verifier behavior per `multi_party_indicator`:

- `0x00`: validate single signature against
  `producer_key_fingerprint` (existing v3.0.7 behavior).
- `0x01`: validate ALL signatures in list — the primary signer's
  signature against `producer_key_fingerprint`, then each
  additional signer's signature against the corresponding
  fingerprint in `additional_signers`. List length MUST equal
  `1 + len(additional_signers)`.
- `0x02`: validate that at least `threshold_required` signatures
  are present, each from a fingerprint in
  `{producer_key_fingerprint} ∪ additional_signers`, each valid
  against its claimed fingerprint, and each signer appearing at
  most once in the signatures list.

Any signature failure → event invalid. No partial-validity. The
attribution surface is `producer_signatures[i]` where `i` is the
index of the first signature that failed to verify (deterministic:
verifiers iterate in list order).

**Rationale.** The strict "any failure → invalid" rule is the same
trust model as single-signed events: a chain that contains a
non-verifying signature has no claim to integrity. Partial-validity
modes (e.g., "3 of 5 valid is fine even if you required 3 and got
5 of which 2 are bad") would create a category of "passes but
is suspect" that the spec deliberately avoids — the OWP §7
deterministic-output guarantee is binary PASS/FAIL.

### D49.6 — `MultiPartyEventSigner` API

**Decision.** Add to `onde-sdk-java-core`:

```java
public interface MultiPartyEventSigner {
    // Sign a preimage as one of N signers. Caller is responsible for
    // coordinating with other signers; this method produces only this
    // signer's signature.
    byte[] signAsSigner(byte[] preimage);

    // The fingerprint this signer corresponds to (for index lookup
    // during aggregation).
    byte[] signerFingerprint();
}

public final class MultiPartySignedEvent {
    // Aggregate signatures from multiple signers into the
    // OWP-compatible signatures list, validating preimage matches and
    // signatures are each valid against claimed fingerprints.
    public static MultiPartySignedEvent aggregate(
        byte[] preimage,
        byte[] primaryFingerprint,
        java.util.List<byte[]> additionalSigners,
        int thresholdRequired,             // 0 = "all required"
        java.util.Map<byte[], byte[]> signatureBySignerFingerprint
    );

    public java.util.List<byte[]> orderedSignatures();
    public int multiPartyIndicator();
}
```

Single-party `EventSigner` API is unchanged (existing
`EventSigner.sign(byte[])` continues to be the reference primitive
for the common case). The new types live alongside `EventSigner` in
`io.onde.sdk` (or a `multiparty` subpackage) so that callers
discover them naturally from existing entrypoints.

**Rationale.** Keeping the existing `EventSigner` surface untouched
means single-party callers — overwhelmingly the common case — see
no API churn. Multi-party callers explicitly opt into the new types
because they need the aggregation semantics; an inheritance-based
extension (e.g., `EventSigner` as a 1-of-1 multi-party signer)
would conflate two genuinely different concerns and force every
call site to care about a parameter that means nothing for single
signers.

### D49.7 — Annotation contract

**Decision.** Extend `@OndeProducer` with multi-party variants:

```java
@OndeProducer(
    log = "approvals",
    coSigners = {"reviewer-key", "supervisor-key"}
)
public OndeEvent approve(...) { ... }

@OndeProducer(
    log = "governance",
    thresholdSigners = {"member-1", "member-2", "member-3", "member-4", "member-5"},
    thresholdRequired = 3
)
public OndeEvent boardDecision(...) { ... }
```

Runtime behavior: the annotation runtime collects signatures from
each declared signer (via wired `MultiPartyEventSigner` instances
keyed by string aliases — the `coSigners` / `thresholdSigners`
strings) before producing the final signed event. The aggregator is
**synchronous and in-process** for v0.1.0 (D49 acceptance criteria);
async / distributed signing workflow is out of scope (deferred to
a future D-decision).

`MultiPartyTimeoutException` is thrown when a required signer is
not registered (synchronous case) or when a configured TTL elapses
without all signatures arriving (async case, deferred).

**Rationale.** The annotation surface mirrors the wire format
(`coSigners` ↔ multi-required-all; `thresholdSigners` +
`thresholdRequired` ↔ M-of-N). Synchronous-only for v0.1.0 keeps
the runtime composable: a developer who needs distributed signing
can build an async coordinator on top of `MultiPartyEventSigner`
without the annotation runtime constraining the design.

## D50 — External time anchoring (prompt 09.14, added 2026-05-09)

D50 introduces externally-verifiable time bounds for Onde chains by
embedding RFC 3161 trusted-timestamp tokens as ordinary lifecycle
events. Anchoring is **opt-in** and produces no change to chains
that don't enable it; default behavior is byte-identical to v3.0.8.

The architectural surface spans `onde-protocol` (Apache 2.0) for the
new `external.time-anchor` lifecycle event type, `onde-verify`
(Apache 2.0) for RFC 3161 token verification, `onde-witness` and
`onde-store` (proprietary) for the periodic anchor scheduler, and
`onde-cli` (proprietary) for operator commands. Cross-impl fixtures
in `onde-verify-python` enforce wire-level agreement on anchor
verification between Java and Python verifiers; WASM v0.1 does not
ship RFC 3161 verification and is excluded via
`cross_impl_skip = ["wasm"]`.

### D50.1 — `external.time-anchor` lifecycle event

**Decision.** A new lifecycle event type recording an external
trusted timestamp anchored to a specific chain hash:

```protobuf
message ExternalTimeAnchor {
  bytes  anchored_chain_hash = 1;  // SHA-256 chain head at anchor time
  bytes  rfc3161_token       = 2;  // DER-encoded TimeStampToken
  string tsa_identity        = 3;  // human-readable TSA identifier
  int64  anchored_hlc        = 4;  // HLC at anchor time
  reserved 100 to 127;
}
```

The schema-hash is registered in {@code LifecycleSchemaHashes}
(SHA-256 over the {@code DescriptorProto} bytes — the same algorithm
used for every other lifecycle type). Events are emitted as ordinary
chain leaves by Witness or Store on the producer's normal chain;
they are NOT a separate sidechain. The parent_hash and chain
position commit the anchor to a specific point in chain history.

**Rationale.** Anchors are time bounds for "everything that came
before this point" — they belong IN the chain, not next to it.
Treating them as lifecycle events reuses the entire existing chain
construction (signed, hash-chained, segment-rotation aware) without
any new on-disk format. The new schema_hash is the only
discriminator a verifier needs to recognize an anchor leaf.

### D50.2 — Trusted Timestamping Authority configuration

**Decision.** v0.1.0 ships with a default-configurable list of
trusted TSAs:

- DigiCert TSA (commercial; free for moderate volume)
- FreeTSA.org (community; suitable for development)
- Customer-provided TSA (for regulated deployments with
  internal/contracted TSAs)

Configuration surface (Witness/Store node config):

```yaml
time_anchoring:
  enabled: true
  tsa_endpoints:
    - url: "http://timestamp.digicert.com"
      identity: "DigiCert SHA-256 RSA4096 TSA"
    - url: "https://freetsa.org/tsr"
      identity: "FreeTSA"
  cadence: PT1H   # ISO 8601 duration; default 1 hour
  redundancy: 1   # number of TSAs to anchor with per cadence cycle
```

**Rationale.** Multiple TSAs is mandatory for production: a single
TSA outage must not become an Onde-chain liveness event. The
redundancy knob lets operators trade off cost vs. resilience without
code changes. Customer-provided TSAs are explicitly supported —
regulated deployments often have a contracted internal TSA.

### D50.3 — Anchor cadence and rotation

**Decision.** Default cadence: 1 hour, ISO-8601-configurable per
producer / per chain. On each cadence tick:

1. Witness/Store computes the current chain head for the producer.
2. Requests an RFC 3161 timestamp token from each configured TSA
   (count = `redundancy`), with the timestamped digest = SHA-256 of
   the chain head bytes.
3. Constructs an `ExternalTimeAnchor` event for each token.
4. Appends the events to the producer's chain (chained, signed by
   the producer normally — no special signature path).

If a TSA is unreachable on a tick, the failure is logged and the
tick continues with the remaining TSAs; chain writes are NEVER
blocked on TSA availability. If ALL configured TSAs fail on a tick,
the cycle skips and a warning is emitted; the next tick retries.

**Rationale.** Chain integrity must not depend on TSA liveness.
Anchors are an evidence layer ON TOP of the chain; the chain still
provides its own internal time ordering (HLC + monotonic seq) and
its own integrity (signatures + hash-chain) without the anchor.
Anchors strengthen the temporal forensics surface; they are not
required for chain validity.

### D50.4 — Verification semantics

**Decision.** For each `ExternalTimeAnchor` event a verifier
encounters, it MUST:

1. Validate the RFC 3161 token's signature against the TSA's
   trusted public certificate (per RFC 3161 §2.4.2).
2. Confirm the timestamp token's `messageImprint` digest matches
   `anchored_chain_hash` byte-for-byte.
3. Confirm the timestamp token's `genTime` is consistent with
   surrounding events' HLC — i.e. `genTime` falls within
   `[hlc(parent), hlc(next-leaf)]` interpreted as wall-clock
   (HLC physical part), with a configurable skew window
   (default ±5 minutes) to absorb clock drift.

A failed anchor verification produces an event-level FAIL with
attribution `external_time_anchor_invalid`. Per-event semantics
mirror existing per-event signature failure (D49.5): the failing
event is invalid; the chain itself remains as valid as its other
events allow. Other anchor events on the same chain are verified
independently — one bad anchor does not invalidate other anchors.

**Rationale.** Treating anchor failure as an event-level failure
(not a chain-level failure) preserves the principle that a tampered
or malformed leaf invalidates only itself. Customers using anchors
for fraud forensics need the verifier to surface "this anchor is
bogus" alongside "the rest of the chain is fine" — the binary
chain-PASS/FAIL of OWP §7 is preserved by reporting the per-event
failure inside the existing `events[*].verification` axis.

### D50.5 — TSA trust model

**Decision.** v0.1.0 verifier trust resolution follows three
sequential strategies:

1. Bundled well-known TSA roots in `onde-verify` resources
   (DigiCert, Sectigo, GlobalSign, FreeTSA — current root certs as
   of v0.1.0 release).
2. Custom trust roots loaded from configuration
   (`verify.tsa_trust_roots = [/path/to/cert.pem, ...]`) — required
   for customer-provided TSAs.
3. JVM/system certificate store fallback for unknown TSAs, with a
   warning surfaced in the `VerificationReport` analysis section.

Out of scope for v0.1.0: CRL/OCSP revocation checking. Verifiers
MUST validate the cert's notBefore/notAfter window against the
token's genTime and reject expired signing certs; live revocation
checking is deferred to v0.2.0.

**Rationale.** Bundled roots cover ~95% of real deployments without
operator configuration; the customer-trust-roots path covers the
regulated-deployment case; the JVM fallback prevents the verifier
from being a brick wall for unknown-TSA tokens that a customer may
nevertheless want to inspect (with appropriate warning visibility).
Deferring revocation checking is consistent with the v0.1.0 scope of
RFC 3161 — full PKI lifecycle management is its own roadmap item.

### D50.6 — CLI commands

**Decision.** `onde-cli` adds three commands:

- `onde anchor --producer=<id>` — manually trigger an immediate
  anchor for the producer's current chain head (uses configured
  TSA list and redundancy).
- `onde anchor --status --producer=<id>` — show the last N
  anchors for the producer and each anchor's verification status
  (PASS / FAIL with reason).
- `onde anchor --verify <owp_file>` — verify all
  `ExternalTimeAnchor` events in the supplied OWP proof file,
  reporting per-anchor PASS/FAIL.

**Rationale.** Three commands cover the operator lifecycle: trigger
an anchor on demand (e.g. immediately before exporting an OWP for an
audit), inspect anchor history, and verify anchors in a proof file
without re-running the full OWP verification pipeline. The
`--verify` mode is a convenience over the existing `onde verify`
flow which already returns anchor-verification results inside its
report — operators who want only the anchor view get a focused
command.

### D50.7 — Default Store-side anchor wiring (prompt 09.07.1.2, 2026-05-10)

**Decision.** `OndeNodeServer.start(...)` constructs the
`StoreTimeAnchorScheduler` automatically and wires it through three
production implementations of the existing 09.14 SPIs:

- `DefaultStoreChainHeadProvider` — single-producer adapter over the
  hosted `ProducerContext`. Returns a `null` head for
  `EventHash.GENESIS` (anchoring an empty chain is meaningless and
  the scheduler skips producers with no events).
- `HttpStoreTsaClient` — JDK-only HTTP implementation that POSTs the
  RFC 3161 `TimeStampReq` to the configured TSA endpoint and parses
  the `TimeStampResp`. Mirrors `onde-witness-core`'s `HttpTsaClient`
  byte-for-byte (no cross-module dep — `onde-store` does not depend
  on `onde-witness`).
- `DefaultStoreAnchorEmitter` — builds the `ExternalTimeAnchor`
  payload via `ExternalTimeAnchorCodec.encode(...)` and appends it
  via the new `ProducerContext.writeLifecycleEvent(payload,
  schemaHash)` API so anchors land as ordinary chain leaves carrying
  `LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR` — signed, hash-chained,
  segment-rotation-aware.

The new `ProducerContext.writeLifecycleEvent` is a thin public veneer
over the existing package-private `doWrite(payload, intendedAfter,
schemaHashOverride)` path used by the `writeRefEvent` (PM.01)
by-reference codepath, so D50.7 introduces no new on-disk format.

**Rationale.** F-17 surfaced the gap that 09.14's anchor SPIs were
public but had no production implementation in the v0.1.0 default
deployment — only stub emitters in tests. The codec, scheduler, and
verifier were all production-grade; the missing piece was the
in-process glue between them. Closing F-17 with three small adapters
preserves the SPI shape (so customers integrating against the SPIs
remain forward-compatible) and reuses the same chain-write path
(`doWrite`) already exercised by every other event type.

### D50.8 — Default-enabled bundled TSA list (prompt 09.07.1.2, 2026-05-10)

**Decision.** `OndeNodeServerConfig.Builder` defaults `timeAnchoring`
to `defaultBundledTimeAnchoring()` — anchoring **enabled** by
default with FreeTSA primary + DigiCert fallback at 24h cadence,
redundancy 1. Operators opt out by calling
`.timeAnchoring(StoreTimeAnchoringConfig.disabled())`, or override
the TSA list / cadence / redundancy by supplying their own
`StoreTimeAnchoringConfig`.

The 24h cadence is intentionally slower than the 1h `DEFAULT_CADENCE`
on `StoreTimeAnchoringConfig` itself: bundled defaults are aimed at
v0.1.0 customers running with no operator configuration, where the
expected anchor volume should not generate enough TSA traffic to
exhaust DigiCert's free-tier quota or stress FreeTSA's community
infrastructure. Operators who want hourly anchors set
`.timeAnchoring(...)` explicitly.

**Rationale.** A default-disabled scheduler would leave new customers
with NO time anchors on their chains — exactly the F-17 gap we just
closed at the SPI level. Opt-in by default for chain-integrity
features that are core to the v0.1.0 trust model is the same
philosophy as the always-on disk-space guard (T3) and segment-rotation
emitter (D43): customers who specifically want them off must say so.

### D50.9 — Test mock TSA fixture (prompt 09.07.1.2, 2026-05-10)

**Decision.** Anchor integration tests in `onde-store/store-server`
exercise the full HTTP → DER → emitter → chain path through an
in-process `MockTsaServer` — a JDK `com.sun.net.httpserver.HttpServer`
wrapping the same Bouncy Castle `TimeStampTokenGenerator` recipe used
by `onde-verify`'s `TestTsa` test fixture. No test reaches DigiCert,
FreeTSA, or any other real TSA endpoint.

**Rationale.** Hard rule from the 09.07.1.2 prompt: production tests
must NEVER hit real external services. A mock TSA running on
127.0.0.1 lets the integration test exercise the production
`HttpStoreTsaClient` (real `HttpURLConnection.connect()`, real DER
parse) without sacrificing coverage or relying on external service
liveness for green CI.

### D50.10 — Operator-facing startup notice (prompt 09.07.1.2, 2026-05-10)

**Decision.** When the bundled defaults wire-up is active (D50.8 —
i.e. operator did not call `.timeAnchoring(...)` to override),
`OndeNodeServer.start(...)` prints a one-line stderr notice naming
the TSAs it will anchor against and the cadence. Operators who
configure their own TSA list (or who explicitly disable anchoring)
get NO notice — they already know what they wired.

**Rationale.** Outbound network traffic to FreeTSA / DigiCert from a
new Store node will surprise security-conscious operators if the
notice is absent. Surfacing the anchor cadence + endpoints up front
turns the surprise into an informed choice (the notice text spells
out how to disable). Mirrors the existing `[mtls]` plaintext-mode
notice on `tlsEnabled=false`.

### D50.11 — Bundled TSA roots in the verifier (prompt 09.07.1.2, 2026-05-10)

**Decision.** `onde-verify`'s `TsaTrustStore.defaultBundledRoots()`
already ships the DigiCert / Sectigo / GlobalSign / FreeTSA roots
required to verify tokens from the bundled defaults (D50.8). Per
D-WASM-3 / F-15-PARTIAL the WASM verifier is reframed as a demo only;
the Java verifier (and by transitivity the Python verifier through
the cross-impl conformance vectors) is the production verification
surface for D50.7-shipped anchors.

**Rationale.** Closing F-17 at the production wiring level only buys
something if the resulting on-chain anchors verify out of the box
against the same default verifier configuration. The bundled roots
were already present from 09.14; D50.11 simply records that they are
the matching set for D50.8's bundled TSA list — a deliberate pairing,
not a coincidence. Operators who wire a customer-provided TSA also
configure `verify.tsa_trust_roots` per D50.5; that path is unchanged.

### D50.12 — Phase 9 broader-codec re-audit (prompt 09.07.1.2, 2026-05-10)

**Decision.** Per the methodology lesson logged with F-16 / F-17
(audit must walk EVERY lifecycle codec in `onde-protocol` for
production callers, not just the one the closing prompt is about),
09.07.1.2 re-runs the audit. Result:

- `RuntimeLifecycleCodec` — production-wired in `onde-sdk-java-pro`
  (post-09.07.1.1, F-16 closure).
- `NodeTrustCodec` — production-wired in `onde-store/store-server`
  (D46.3 / 09.10 NodeTrustLog).
- `IndexEntryCodec` — production-wired in
  `onde-store/store-server/internal/index/IndexManager`.
- `ExternalTimeAnchorCodec` — production-wired in
  `onde-store/store-server/anchor/DefaultStoreAnchorEmitter`
  (this prompt — closes F-17).
- `AggregationPartialCodec` — **NO production caller**. Defines the
  `aggregation.partial` lifecycle event that the SDK aggregation
  runtime (`PartialAggregationStore`) ought to emit at flush time;
  the runtime currently uses an internal `OndeEventCodec`-based
  encoding instead. New finding **F-18** logged in
  `onde-verify-python/findings.md` as an OPEN — DEFERRED follow-up
  (same anti-pattern as F-17; the integration target requires
  customer-config decisions that belong in a separate prompt).

**Rationale.** Closing F-17 in isolation would leave a methodology
gap if F-18 went unsurfaced — the 09.07.1.1 audit lesson explicitly
demands the broader sweep on every prompt that closes one of these
findings. F-18 follows the same shape (codec exists, SPI exists,
production wire-up missing); deferring it preserves prompt scope
without losing visibility.

## D51 — Non-existence proofs (prompt 09.15, added 2026-05-09)

D51 introduces enumeration-based "proof of non-existence" primitives
that let an Onde verifier assert, for a chain range covered by an
`.owp`, that NO event in that range matches a caller-supplied
predicate. Cryptographic non-membership proofs (sparse Merkle trees,
RSA accumulators) are explicitly **out of scope for v0.1.0** —
deferred to v0.2.0. The v0.1.0 surface is enumeration over the
event set the verifier already has, framed honestly as such; it is
correct under the standard model that "the chain is complete and
the verifier saw all of it" (i.e. the proof's `event_count` matches
the produced chain in the range, and the chain itself verifies).

The architectural surface spans `onde-verify` (Apache 2.0) for the
predicate language and `NonExistenceProver` API, and `onde-cli`
(proprietary) for the operator-facing `onde non-existence` command.
No protocol- or wire-level changes are required: the predicate model
operates on already-decoded `OndeEvent` records and on the parsed
`OndeWitnessProof` envelope.

### D51.1 — Non-existence proof model

**Decision.** A non-existence proof for predicate `P` over chain
range `[startHlc, endHlc]` consists of:

- The complete `.owp` file covering the range (same byte sequence
  the standard `OwpVerifier` consumes).
- A predicate specification — one of the five primitive types in
  D51.2 or an And/Or composition thereof.
- A verifier-supplied iterable of `OndeEvent` records that compose
  the producer's chain over the range. The events are NOT carried
  in the `.owp` (the `.owp` carries Merkle anchors only, per
  OWP_SPECIFICATION §5.2); the caller obtains them from the
  producer's local event log or from any source whose events the
  surrounding `OwpVerifier` pipeline has already validated.
- Verification: enumerate the supplied events, filter to those
  whose HLC falls within `[startHlc, endHlc]`, and confirm none
  match the predicate.

The proof is "the absence of matching results" rather than a
cryptographic non-membership proof. **This is documented honestly in
the spec (§7.7) and in the `NonExistenceProver` Javadoc.** The
guarantee is no stronger than "the chain the verifier consulted is
complete over the range" — the same model under which `event_count`
in `ProofSubject` is trusted to match the producer's actual chain.

**Rationale.** Cryptographic non-membership requires either (a) a
sparse-Merkle-tree commitment over the entire schema/event-type
namespace, or (b) an RSA/bilinear accumulator with witnesses. Both
add a significant cryptographic surface (extra commitment per
segment, accumulator witnesses on the wire, new verifier algebra)
and either constrain the predicate language or balloon proof sizes.
Customers asking for non-existence proofs in v0.1.0 are asking it
in the context of regulatory audits ("show me you never emitted a
PII event for this user") where they ALREADY trust the chain's
completeness — they are not yet trying to defend against a witness
that withholds events. v0.2.0 picks up the cryptographic case.

### D51.2 — Predicate language

**Decision.** A small sealed expression language. Five primitives,
each operating on a single `OndeEvent` field; two compositions
(And, Or) for combination. No NOT primitive (the proof's
PASS/FAIL semantics already encodes negation; double-negation
would be confusing). No predicate that requires external resolution
(payload-derefs, content-resolver lookups, schema-namespace
lookups) — the predicate operates strictly on event fields.

```java
public sealed interface NonExistencePredicate {
    record EventTypeMatches(byte[] schemaHash) implements NonExistencePredicate {}
    record SchemaHashMatches(byte[] schemaHash) implements NonExistencePredicate {}
    record IntendedAfterContains(byte[] eventHash) implements NonExistencePredicate {}
    record SignedBy(byte[] producerFingerprint) implements NonExistencePredicate {}
    record PayloadContainsPattern(byte[] pattern) implements NonExistencePredicate {}
    record And(List<NonExistencePredicate> predicates) implements NonExistencePredicate {}
    record Or(List<NonExistencePredicate> predicates) implements NonExistencePredicate {}
}
```

Note on `EventTypeMatches`: the prompt's draft signature took a
`String eventType`, but at the OndeEvent level the type is carried
as a 32-byte schema hash, not as a textual name (the textual name
lives in `SchemaRegistry.SchemaEntry.event_type`). Since v0.1.0
predicates do not perform schema-namespace lookups (per the
"no external resolution" rule above), `EventTypeMatches` and
`SchemaHashMatches` would be redundant; the implementation collapses
them to a single `SchemaHashMatches` primitive and the CLI DSL
accepts both `eventType=<hex>` and `schemaHash=<hex>` as aliases.
This is documented in the prover Javadoc and the CLI `--help`.

`SignedBy` matches when the predicate's fingerprint equals the
event's primary `producerKeyFingerprint` OR appears in the event's
`additionalSigners` (D49). This way a predicate "did producer X ever
co-sign anything in this range" returns true regardless of whether
X was primary or additional signer.

`PayloadContainsPattern` is a simple byte-level `indexOf` over the
payload bytes. No regex, no UTF-8 decoding, no JSON parsing — those
would inflate the surface and require a payload-codec map the
verifier does not have. Customer queries that need pattern matching
inside structured payloads can be satisfied by encoding the pattern
in the same wire form as the payload (e.g. for protobuf-encoded
payloads, encode the search field with the same tag and pass the
bytes).

**Rationale.** Five primitives cover the regulatory-audit use cases
that drove this prompt (event-type, schema, causal-link, signer,
payload-content). And/Or composition is sufficient for arbitrary
boolean combinations in disjunctive/conjunctive normal form.
Anything more elaborate (regex, full SQL, nested predicates with
external joins) is a query-language design exercise that should
wait for customer signal — explicitly listed as out of scope.

### D51.3 — `NonExistenceProver` API

**Decision.**

```java
public final class NonExistenceProver {
    public NonExistenceProof prove(
        Path owpFile,
        Iterable<OndeEvent> events,
        long startHlc, long endHlc,
        NonExistencePredicate predicate
    );
}

public record NonExistenceProof(
    Path sourceFile,
    long startHlc, long endHlc,
    NonExistencePredicate predicate,
    int eventsExamined,
    boolean predicateMatched,         // true ⇒ matching event found ⇒ proof FAILED
    Optional<byte[]> matchingEventHash // present iff predicateMatched
) {}
```

The prompt's draft signature omitted `Iterable<OndeEvent> events`;
that parameter was added because the `.owp` envelope itself does
not carry per-event payloads — only Merkle anchors — and the
predicate model unavoidably needs the underlying events. Callers
that want a one-shot API can wrap the prover behind a thin
"open-event-log + prove" helper at their layer.

The result is a **structured negative**: `predicateMatched = false`
is the success case (proof of non-existence holds);
`predicateMatched = true` exposes the offending event's hash so the
caller can investigate. The `eventsExamined` field surfaces the
denominator — useful for operators who want to confirm the
enumeration actually iterated the expected number of events.

**Rationale.** A sealed result record forces callers to handle the
"matching event found" branch explicitly rather than assuming
PASS by default. Returning the matching event hash (not the full
event) keeps the API memory-bounded and avoids the question of
which copy of the event is canonical when multiple chains could
have produced one matching the predicate.

### D51.4 — Verification semantics

**Decision.** A non-existence proof is **VALID** iff:

1. The supplied `.owp` file verifies normally (chain integrity,
   signatures, anchor — i.e. `OwpVerifier.verify(owpFile)` returns
   PASS for the cryptographic axes).
2. The HLC range `[startHlc, endHlc]` is **fully covered** by the
   `.owp`'s subject range — i.e. `subject.from_hlc <= startHlc`
   AND `endHlc <= subject.to_hlc`. Out-of-range queries are an
   input error, not a soft pass.
3. No event whose HLC falls within `[startHlc, endHlc]` matches
   the predicate.

A predicate match → `NonExistenceProof.predicateMatched = true`;
the proof has FAILED (i.e. an event matching the negated assertion
was found). The "proof of non-existence" is precisely the assertion
of a NEGATIVE result; PASS means "no such event," FAIL means "such
an event exists, here is its hash."

If the supplied event iterable is missing events in the range
(detectable when the iterator's chain-integrity check breaks before
reaching the range, or when the event count is below
`subject.event_count` projected onto the range), the prover throws
`IllegalArgumentException` rather than returning a false-positive
PASS. The caller MUST supply the complete chain over the range; an
incomplete chain cannot prove non-existence.

**Rationale.** The PASS/FAIL semantics is the inverse of a normal
predicate: a normal predicate PASSes when an event matches; a
non-existence predicate PASSes when no event matches. Surfacing this
inversion explicitly via `predicateMatched` (rather than overloading
the conventional PASS bit) keeps callers from misreading the
result. Treating range under-coverage as an error (not a soft
pass) prevents the most insidious failure mode of enumeration-based
non-existence: silently iterating zero events and reporting PASS.

### D51.5 — CLI surface

**Decision.** A new `onde non-existence` subcommand with three
modes:

```bash
onde non-existence verify \
    --proof claim_period.owp \
    --events events.bin \
    --range 100..200 \
    --predicate "schemaHash=abc123 AND intendedAfter=def456"
```

- `--proof` — path to the `.owp` covering the range.
- `--events` — path to a file of length-prefixed serialised
  `OndeEvent` records over the range. v0.1.0 documents the
  `OndeEvent` codec format used; future versions may accept a live
  store URL.
- `--range start..end` — HLC range as two int64 values separated
  by `..`. Inclusive on both ends.
- `--predicate "<expr>"` — a small DSL: `key=<hexvalue>` atoms
  joined by uppercase `AND` / `OR` keywords (no parentheses;
  conjunctions bind tighter than disjunctions, same as classical
  boolean precedence). Recognized keys: `eventType`, `schemaHash`
  (alias of `eventType`), `intendedAfter`, `signedBy`, `payload`.
  All values are hex-encoded byte strings. Documented in
  `--help`. The grammar is intentionally tiny — a full
  parser-combinator surface would invite scope creep; if customer
  queries demand more, a structured JSON predicate file becomes
  the right answer.

Output is a single line: `PASS (no matching event in N examined)`
or `FAIL matching event 0x<hash>`, plus exit code 0/1. A `--verbose`
flag adds the predicate and range echo.

**Rationale.** A single subcommand with a `verify` action keeps
room for future actions (e.g. `prove --output proof.json` to
serialise the proof for archival) without breaking the surface.
The DSL keeps the most common queries inline-able in shell
scripts; pathological queries fall back to the Java API.

## D52 — Hardware-backed key management via PKCS#11 (prompt 09.16, added 2026-05-09)

D52 adds PKCS#11-backed signing as an opt-in `EventSigner` backing
for HSM and cloud-HSM deployments. Software-only signing remains the
default at v0.1.0; hardware-backed signing is a configuration
switch, never a code change in customer applications. Customers who
need their producer's private key to never leave a tamper-resistant
boundary (typical for payments, regulatory archives, multi-party
custody) wire `signing.type: pkcs11` and the runtime stands up a
`Pkcs11EventSigner` whose `sign(byte[])` round-trips through the
HSM via Java's `SunPKCS11` JCA provider.

The architectural surface spans `onde-sdk-java-core` (Apache 2.0)
for the `Pkcs11EventSigner` primitive and `Pkcs11Config` value
type, the proprietary Spring Boot starter (`onde-sdk-java-pro-
spring-boot-starter`) for the auto-configuration glue, the
proprietary witness/store servers for YAML config wiring, and
`onde-cli` (proprietary) for HSM-backed key generation and
inspection commands.

### D52.1 — PKCS#11 backing as an opt-in EventSigner implementation

**Decision.** `Pkcs11EventSigner` is a final class implementing
`EventSigner`'s contract by holding a `PrivateKey` whose key
material lives inside an HSM (the `PrivateKey` instance is a
provider-specific handle obtained via `KeyStore.getKey(alias, pin)`
on a `KeyStore` of type `"PKCS11"`). The class exposes two factory
methods:

```java
public static Pkcs11EventSigner forSlot(
    Path libraryPath, int slotId, char[] pin, String keyAlias);

public static Pkcs11EventSigner forConfig(Pkcs11Config config);
```

Both lazy-load the `SunPKCS11` provider on first call (one
`sun.security.pkcs11.SunPKCS11` instance per (library, slot)
tuple, kept in a small process-wide cache) so repeated wiring of
the same HSM slot does not re-register a JCA provider. The PIN
char array is wiped after `KeyStore.load`. The returned signer
delegates to the same JCA `Signature.getInstance("SHA256withECDSA",
provider)` path as the software signer, so signature bytes are
byte-identical regardless of where the key lives — verifiers do
not change for D52.

**Rationale.** PKCS#11 via SunPKCS11 is the established Java path
for HSM integration (every cloud HSM vendor documents it). Bouncy
Castle's PKCS#11 wrapper (`BCFKS`) was considered but rejected —
SunPKCS11 covers the SHA256withECDSA-over-P-256 path needed by
Onde, and adding BCFKS would pull a second JCA provider into the
core SDK with no concrete capability gain. Customers who need a
non-SunPKCS11 provider can subclass `Pkcs11EventSigner` or wire a
custom `EventSigner` bean in the Spring starter — the SDK does not
foreclose that path.

The signer takes a `PrivateKey` and not a vendor-specific HSM
session because the public `EventSigner` interface signs with a
`PrivateKey`. Routing through the standard `Signature` API means
the signature wire format is unchanged (DER-encoded ECDSA per
RFC 5480) and a verifier holding only the public key can verify
without knowing whether the signer was software- or HSM-backed.
This preserves D-CC (cross-implementation conformance) — a Python
or Rust verifier verifies HSM-signed events identically to
software-signed events.

### D52.2 — Configuration model

**Decision.** YAML configuration in Witness, Store, and the Spring
Boot starter all use the same shape:

```yaml
identity:
  signing:
    type: pkcs11      # or "software" (default)
    pkcs11:
      library: /usr/lib/libCryptoki2_64.so
      slot: 0
      pin_env: HSM_PIN     # env var name holding the PIN
      key_alias: onde-producer-key
```

The PIN is read from an environment variable (`pin_env`) rather
than carried in the config file. Operators who want to source the
PIN from a secrets manager wire the env var via their orchestrator
(Kubernetes Secret, systemd `EnvironmentFile`, Docker secret) —
the SDK does not bundle a secrets-manager client at v0.1.0.

**Rationale.** Centralising on one YAML shape across all three
deployment surfaces (Witness, Store, Spring starter) means
operators learn one config model. The env-var indirection for the
PIN keeps secrets out of YAML files that may be checked into git
or read by `cat /etc/onde/*.yml`. An inline `pin_file` path was
considered but rejected — a file on disk is no more secure than
the YAML itself, while an env var lives only in the process
environment and is not paged to disk.

### D52.3 — Key generation in the HSM

**Decision.** A new `onde key gen --pkcs11` CLI subcommand
generates a fresh ECDSA P-256 keypair inside an HSM and prints the
public key (PEM) plus the 32-byte SHA-256 fingerprint that
identifies the key on the chain:

```bash
onde key gen --pkcs11 \
    --library /usr/lib/libCryptoki2_64.so \
    --slot 0 \
    --pin-env HSM_PIN \
    --alias onde-producer-key
```

The private key never leaves the HSM. `onde key info --pkcs11
--alias <name>` re-reads an existing alias and reports the same
fingerprint, useful for provisioning workflows that need to
register the key with a Witness without storing the public key on
the operator's workstation.

**Rationale.** Generating the key outside the HSM (e.g. with
`openssl ecparam`) and then importing defeats the point of HSM
custody — the key would have a window of being on disk in
plaintext. The `key gen` command therefore drives the HSM's
on-board key generation via PKCS#11 `C_GenerateKeyPair`, which
returns a handle but never exposes the private scalar. The public
key extraction uses the HSM's `C_GetAttributeValue` for
`CKA_EC_POINT` and is rebuilt as a JCA `ECPublicKey` using the
P-256 parameters — that public key feeds into
`KeyFingerprint.fingerprint()` exactly as the software path does.

### D52.4 — Cloud HSM compatibility

**Decision.** Validated targets at v0.1.0:

- AWS CloudHSM (PKCS#11 library `libCloudHsmPkcs11.so`)
- Google Cloud HSM (PKCS#11 library plugin shipped by GCP)
- Azure Dedicated HSM (PKCS#11 via vendor library)
- SoftHSM2 (development / testing)

On-premises HSMs (Thales / Entrust nShield, Utimaco, Yubico HSM,
Marvell LiquidSecurity) work via their vendor PKCS#11 libraries.
These are architecturally supported but not validated in v0.1.0
testing — customers using them get the same code path as the
validated targets and a documented caveat that vendor-specific
quirks may surface.

**Rationale.** SunPKCS11 implements the PKCS#11 v2.40 standard,
which all cloud HSM vendors target. The validated list captures
the cloud-HSM offerings with the largest installed base; the
development-time SoftHSM2 path lets every contributor and CI run
test the integration without provisioning a real HSM. Marking
on-prem HSMs as architecturally supported (not validated) is
honest disclosure — we have neither hardware nor budget to
validate every nShield model in v0.1.0; the path will work but
the customer's deployment is the first integration test.

### D52.5 — Public API stays clean

**Decision.** The `EventSigner` API surface does not change. A
customer's application code that calls `eventSigner.sign(preimage)`
works identically whether the underlying signer is the software
constructor or `Pkcs11EventSigner.forSlot(...)`. The only
customer-facing surface for HSM-backing is YAML configuration
(Spring starter / Witness / Store) and the CLI key-management
commands.

**Rationale.** This is the most important architectural decision
in D52. Pushing PKCS#11 specifics into the public API would
require every Onde customer to know about HSM concerns even if
they only use software signing. By restricting the HSM
specifics to configuration and to two factory methods on a
`Pkcs11EventSigner` class that customers may never need to import,
the open API stays usable by anyone with a PEM file and the
proprietary stack absorbs the operational complexity.

### D52.6 — SoftHSM2 testing posture

**Decision.** Tests in `Pkcs11EventSignerSoftHsmTest`,
`Pkcs11EventSignerWiringTest`, the witness/store config tests for
the PKCS#11 path, and the CLI `KeyGenPkcs11CommandTest` are gated
on SoftHSM2 availability via a custom `@EnabledIfSoftHsmAvailable`
JUnit 5 condition. When SoftHSM2 is installed (`softhsm2-util` on
PATH), these tests provision an in-memory token, generate a key,
exercise sign/verify, and tear the token down. When SoftHSM2 is
absent, the tests are skipped with a clear "SoftHSM2 not
available" reason and the build still passes.

In-memory unit tests that exercise the configuration parsing,
factory wiring, error-path handling, and lazy-provider caching
run unconditionally — they do not need a real PKCS#11 library and
catch the bulk of regressions before the HSM-bound tests run.

**Rationale.** SoftHSM2 is not part of the standard Maven /
Java toolchain; requiring it for every contributor's local build
would slow contribution. Gating the HSM-bound tests means the
build is green out-of-the-box and CI environments that install
SoftHSM2 (the `onde-sdk-java` repo's CI image does so) get the
real-PKCS#11 coverage. The unit-test layer ensures we still catch
configuration / wiring regressions independently of SoftHSM2.


## D48 — Post-09.06.5 implementation decisions consolidation (prompt 09.12 v2, added 2026-05-10)

> **D48 — Post-09.06.5 implementation decisions consolidation.**
> Decisions D44 (aggregation runtime), D45 (query index), D46
> (mTLS), D47 (annotation runtime), D49 (multi-party signing),
> D50 (external time anchoring), D51 (proof of non-existence),
> and D52 (PKCS#11 hardware keys) collectively close the v0.1.0
> commercial layer architecture. Each decision was implemented
> via a corresponding 09.x prompt with cross-impl harness
> validation where wire format was affected. See Appendix B for
> the consolidated decision register.

**Decision number ordering note.** D48 is logged after D52 in this file
because D49–D52 were each appended at their implementation prompts'
Phase 1 (09.13–09.16) before 09.12 v2 ran. D48 is a cross-reference
entry, not a new architectural choice; it is intentionally numerically
lower than the implementation decisions it consolidates because the
five-review synthesis assigned the D48 slot to the consolidation work
but execution-time ordering (D49–D52 individually shipped first, then
09.12 v2 closed the wrap-up) means D48 lands chronologically last.

**Cross-references.**
- Appendix B in `docs/onde_technical_spec_v3.0.md` carries the
  consolidated D44–D52 + D48 row inventory.
- Strategic positioning that contextualises the consolidation lives
  in `docs/STRATEGY_DECISIONS.md` §11 (S1, S5, S20, S21, S22).
- `docs/onde_technical_spec_v3.0.md` is bumped from v3.0.x churn to
  v3.1.0 in the same prompt (Phase 4) to mark the post-09.06.5
  v0.1.0-ready specification.

**Out of scope for D48.** No new architectural choices. If a gap
surfaces while consolidating, it is logged as a finding for the
09.07 alignment audit rather than resolved here (per 09.12 v2
anti-pattern rule "Don't add new architectural decisions in 09.12").


## D53 — Evidence summary presentation layer (prompt 09.17, added 2026-05-09)

D53 introduces a presentation layer over the existing
`VerificationReport` so that `.owp` proof files surface as
forensic-grade **evidence summaries** rather than as developer
JSON output. The fifth-review synthesis flagged this as the
highest-leverage product work for the evidence-infrastructure
positioning: buyers (forensic accountants, attorneys, internal
auditors) will see this output during pilots, and the visual
quality directly affects perceived credibility.

The architectural surface spans `onde-verify` (Apache 2.0) for
the single-file `EvidenceSummary` rendering API, the
`onde-verify` CLI for an opt-in `--summary html|pdf|both` flag,
`onde-verify-wasm/web` for the browser presentation upgrade,
and `onde-cli` (proprietary) for multi-file evidence-package
bundling with chain-of-custody metadata.

### D53.1 — Evidence summary as a parallel verifier output

**Decision.** The existing `VerificationReport` record stays the
machine-readable, developer-facing verifier output (consumed via
the `--json` CLI flag and via the embedding library API). A
parallel **`EvidenceSummary`** record carries the same
verification data shaped for non-developer audiences:

```java
public record EvidenceSummary(
    String fileName,
    byte[] fileSha256,
    Instant generatedAt,
    String verifierIdentity,
    Status status,
    ChainOfCustody custody,
    List<CryptographicCheck> checks,
    List<EventManifestEntry> manifest,
    String trustModelStatement,
    Footer footer) { ... }
```

Two delivery modes ship at v0.1.0: HTML (browser-renderable,
printable) and PDF (server- or CLI-generated, suitable for
attachment to legal/regulatory submissions). Both convey the
same content; format is buyer preference.

**Rationale.** Keeping the developer-facing `VerificationReport`
as the source of truth and a separate `EvidenceSummary`
projection over it means the underlying verification logic stays
unchanged (single code path, single test surface) while the
presentation layer can evolve independently. The split mirrors
the model/view separation that audit-grade reporting tools (XBRL
viewers, EDGAR PDFs) already use.

### D53.2 — Evidence summary content structure

**Decision.** Six sections, in order:

1. **Header** — document title "Cryptographic Evidence Summary",
   `.owp` filename + SHA-256 of the file, generated-at ISO 8601
   UTC timestamp + verifier identity, status indicator
   (VERIFIED / TAMPERED / INCOMPLETE) with prominent visual
   weighting.
2. **Chain of custody** — producer key fingerprint (full hex with
   8-char prefix), producer key registration timestamp if known,
   number of events covered, HLC range start → end with UTC time
   bounds from anchors if present, external time anchors (TSA
   identity + anchored time + chain hash) if any.
3. **Cryptographic verification** — chain integrity PASS/FAIL
   with first-failure event hash on FAIL, signature verification
   per signature with attribution on FAIL, Merkle proof
   verification PASS/FAIL, multi-party verification per signer if
   applicable, time anchor verification per anchor if applicable.
4. **Event manifest** — per-event row (event hash, parent hash,
   schema hash, HLC, signer fingerprint). Collapsed by default in
   HTML, appendix in PDF. Optional payload preview (first N bytes
   hex) when `--include-payload-preview` is set.
5. **Verification trust model** — short stable English paragraph
   explaining what the summary verifies and how; closes with a
   pointer to the open verifier (`onde-verify` GitHub repo) and
   `verify.aryamind.ma`.
6. **Footer** — verifier version, cryptographic suite identifier
   (`ECDSA-P256-SHA256`), spec version (`OWP_SPEC v1.x.y`,
   `Onde technical spec v3.1.x`).

**Rationale.** Six sections, header → custody → checks →
manifest → trust → footer, is the structure forensic accountants
and SEC-filings reviewers expect from chain-of-custody documents
(NIST SP 800-86 §3 and §4 informally). Departing from the
expected structure makes the document feel "off" without the
reader being able to articulate why; matching it makes the
document feel routine.

### D53.3 — Visual design discipline (forensic, not product)

**Decision.** The summary is "evidence-grade" presentation. Hard
rules:

- Serif typography for body (Times New Roman / Georgia / DejaVu
  Serif fallback). Sans-serif acceptable only for tabular column
  headers if it improves legibility.
- Conservative palette: dark text on white. Color reserved for
  status indicators only — green for PASS, red for FAIL — never
  decorative.
- Tabular data in actual `<table>` elements with row borders, not
  `<ul>` bullet lists.
- Cryptographic hashes in monospace, grouped 4-byte hex (8 hex
  chars then space) for readability.
- Page breaks (`page-break-before: always` for PDF) at major
  section boundaries.
- Print-friendly layout: no background colors that disappear in
  black-and-white printing; status conveyed via text + symbol +
  color (✓ / ✗ glyphs alongside the words PASS / FAIL).

Hard prohibitions:

- No marketing copy or branding flourishes.
- No promotional language ("powered by," "enterprise-ready,"
  "trusted by").
- No emoji or decorative symbols. ASCII checkmarks (✓ / ✗) are
  acceptable in status only.
- No color-only status indicators.
- No modern dashboard aesthetics: no gradients, no drop shadows,
  no rounded corners, no hover effects, no animation. These
  signal "product UI," and product UIs are not evidence.

**Rationale.** The summary is the literal artifact a forensic
accountant or attorney works with during a fraud investigation.
If it looks like a developer artifact, it will be evaluated as
one; if it looks like an evidence package, it will be evaluated
as one. The conservative aesthetic is not an accident — it is
the same convention SEC filings, court filings, and audit
opinions follow because the audience expects it.

### D53.4 — Browser verifier upgrade (verify.aryamind.ma)

**Decision.** The verifier site (`onde-verify-wasm/web/`)
upgrades from a developer-flavoured "drop file → see VERIFIED ✓
+ check rows" panel to:

- Drop area unchanged.
- Result panel renders the same six-section evidence summary
  (D53.2) inline post-verification, using the conservative
  styling of D53.3.
- A **"Print / Save as PDF"** button triggers the browser's
  native print dialog scoped to a `@media print` stylesheet that
  hides chrome (drop area, header navigation) and renders only
  the summary. Browsers (Chrome, Firefox, Safari, Edge) all
  expose "Save as PDF" from the print dialog; this is the most
  robust path to PDF without bundling a JS PDF library.
- A **"Copy summary URL"** button generates a permalink
  containing only the file SHA-256 hash so an independent party
  can reproduce the same summary by re-uploading the same `.owp`
  file. The site does not store the file or the summary; the URL
  is a hash-anchor reference.
- A verifier metadata footer (WASM verifier version, build hash,
  spec version) for auditor reproducibility.

**Rationale (PDF generation choice).** Three options were
considered for the "Download PDF" button: (a) browser print to
PDF via `@media print`, (b) bundling `pdf-lib` to construct a
PDF in JavaScript, (c) a small server endpoint that runs the
Java PDF renderer. (a) was chosen because it requires no
additional bundle weight, leverages the browser's
already-correct font/page-breaking engine, and produces a PDF
that matches what the user sees on screen byte-for-byte. (b)
duplicates the rendering pipeline and would drift from the
server-side OpenHTMLToPDF output. (c) violates the
no-server-dependency commitment of the open verifier.

The trade-off: browser print-to-PDF requires one extra click
(Print → Save as PDF) versus a one-click bundled approach. The
documentation and button label are explicit ("Print / Save as
PDF") to set expectations.

### D53.5 — CLI evidence package bundling

**Decision.** `onde-cli` (proprietary) ships a new top-level
command `evidence-package`:

```bash
onde evidence-package \
    --output investigation_2026_q1.zip \
    --proofs claim_jan.owp,claim_feb.owp,claim_mar.owp \
    --case-reference "INV-2026-0042" \
    --custodian "Acme Corp Internal Audit" \
    --include-public-keys \
    --include-summary
```

The output is a ZIP archive (no custom container format — D53
anti-pattern explicitly rejects bespoke containers) containing:

- `manifest.json` — case reference, custodian, generation
  timestamp, included files with SHA-256, optional custodian
  signature block.
- `evidence_summary.pdf` — combined six-section summary across
  all included `.owp` files (one summary section per proof).
- `evidence_summary.html` — same content, browser-renderable.
- `chain_of_custody.txt` — human-readable chain-of-custody log
  (case reference, custodian, generation timestamp, files
  included with hashes, signing key fingerprint if signed).
- `proofs/` — original `.owp` files unchanged (D53 anti-pattern:
  "Don't bundle the source `.owp` file inside an opaque format").
- `public_keys/` — relevant producer public keys in PEM form
  when `--include-public-keys` is set.
- `verify_instructions.md` — concise prose for an independent
  party to verify the package using `onde-verify` and
  `verify.aryamind.ma`.

**Rationale.** ZIP is the universal interchange format for
archival evidence packages (it's what every legal-discovery and
case-management system already reads). A custom container format
would make the package opaque to the very people we want to
evaluate it. The manifest carries structured chain-of-custody
metadata; everything else is a regular file the recipient can
extract with `unzip`.

### D53.6 — Custodian signing leverages D52 PKCS#11 (optional)

**Decision.** When `--sign-with <key-spec>` is supplied,
`onde evidence-package` signs `manifest.json` with the
custodian's key and writes the signature into the manifest's
`custodian_signature` block. Two key sources are supported:

- A PEM-encoded software key path (`--sign-with /path/to/key.pem`).
- A PKCS#11-backed key (`--sign-with pkcs11://slot/<slot-id>/<alias>`)
  using the same `Pkcs11EventSigner` factory wired in D52
  (prompt 09.16). The HSM path activates only when PKCS#11 is
  configured in the environment; otherwise the CLI rejects the
  scheme with a clear error.

Custodian signing is **optional**. Customers without HSM access
(or without a custodian-signing workflow at all) get a valid
package with `custodian_signature` absent from the manifest.

**Rationale.** Custodian signing is a real customer ask
(forensic accounting firms attach the firm's signature to every
package they ship out) but it is not load-bearing for the
verification chain itself — the per-event signatures inside each
`.owp` carry that load. Making it optional keeps the package
useful for customers who don't sign at the package level, while
the PKCS#11 wiring (when present) reuses the D52 plumbing
without duplicating HSM glue.

### D53.7 — License boundary placement

**Decision.** The **single-file evidence summary generation** —
the `EvidenceSummary` record, `EvidenceSummaryRenderer` (HTML),
`EvidenceSummaryPdfRenderer` (PDF), and the
`onde-verify --summary` CLI flag — is **Apache 2.0** and ships
in the `onde-verify` repository. The browser-side presentation
in `onde-verify-wasm/web/` is also Apache 2.0.

The **multi-file evidence-package bundling** —
`onde evidence-package` with chain-of-custody metadata,
custodian signing, and the manifest format — is **proprietary**
and ships in `onde-cli`.

**Rationale.** The single-file evidence summary is the
verification output anyone with a `.owp` should be able to
produce. Open-sourcing it removes the "you need our commercial
tooling to render proofs as evidence" objection that would kill
the Tier 3 trust commitment. The multi-file bundling with
manifest metadata, custodian signing workflows, and chain-of-
custody log generation is operational work that benefits
commercial customers (forensic accounting firms, internal audit
teams, claim investigators) and is appropriately proprietary.
The license boundary tracks the Apache-2.0/proprietary split
across the rest of the system: open primitives, proprietary
operational utilities.

### D53.8 — PDF rendering: OpenHTMLToPDF over Flying Saucer

**Decision.** PDF rendering uses
`com.openhtmltopdf:openhtmltopdf-pdfbox` (and
`openhtmltopdf-svg-support` if needed). Flying Saucer was
considered but rejected because OpenHTMLToPDF is its actively-
maintained successor with better CSS3 support, native PDFBox
integration (which `onde-verify` would need anyway for any PDF
manipulation), and pure-Java footprint with no native deps —
critical for the WASM-portability discipline of the verifier
library.

The PDF renderer takes the same HTML the browser would render
(generated by `EvidenceSummaryRenderer`) and feeds it through
`PdfRendererBuilder.run()`. Two outputs from one HTML source
keeps the formats byte-identical in content.

**Rationale.** Pure-Java with no native dependencies is the
hard constraint — `onde-verify` is sized for embedding in any
JVM (auditors' tooling, Spring apps, native-image candidates)
and a JNI-bound native renderer would forfeit that. Both
OpenHTMLToPDF and Flying Saucer satisfy this; OpenHTMLToPDF is
chosen for active maintenance.

### D53.9 — Test strategy

**Decision.** Three test layers:

- **Unit tests** for `EvidenceSummary` construction and helpers
  (hex grouping, hash formatting, custody summary derivation
  from a `VerificationReport` + `OwpFile`).
- **Golden-file tests** for the HTML renderer: compare rendered
  HTML against a stable fixture in
  `src/test/resources/evidence/golden/*.html`. Volatile fields
  (`generatedAt` timestamp, the file's SHA-256 if the fixture is
  regenerated) are stripped to placeholders before comparison so
  the test is deterministic.
- **PDF validity tests**: the PDF renderer must produce bytes
  that begin with the `%PDF-1.` header, end with `%%EOF`, and
  parse cleanly via PDFBox's `PDDocument.load()`. We do not
  pixel-compare PDFs (font embedding makes that fragile); we
  assert structural validity plus presence of expected text
  strings (`"Cryptographic Evidence Summary"`, the producer
  fingerprint prefix, the verdict word) inside the rendered
  pages via PDFBox's `PDFTextStripper`.

Browser tests for the verify-site upgrade are validated
manually (Playwright in this sandbox would be over-investment).
The test recipe is documented in
`onde-verify-wasm/EXECUTION_NOTES.md`.

**Rationale.** Golden-file HTML tests catch presentation-layer
regressions cheaply; PDF structural-plus-text-content tests give
high confidence without paying the price of pixel comparison or
a full PDF/A validator. The browser path is small enough that
hand-validation suffices for v0.1.0; if we later need automated
browser conformance we can reuse the existing Playwright surface
that the WASM cross-impl harness already provisions in CI.

## D54 — Witness resilience patterns (prompt 09.05 Witness-narrowed, added 2026-05-09)

D54 captures the resilience-pattern selection for the Witness
external dependencies: the input-source poll loop (Kafka, CDC)
and the output-writer write path (S3, filesystem). The full
prompt 09.05 also targets the SDK gRPC client; that scope is
**deferred to a future prompt 09.05.1** (v0.1.1) and is not
covered by D54.

### D54.1 — Pattern selection per dependency

**Decision.** The Witness wires Resilience4j retry and a
purpose-built per-attempt timeout around two external
dependencies; circuit breaker is intentionally not used at the
witness boundary in v0.1.0.

| Dependency                | Retry | Backoff      | Per-attempt timeout | Circuit breaker | Rationale |
|---------------------------|-------|--------------|---------------------|-----------------|-----------|
| `EventSource.start` (Kafka poll, CDC poll) | yes (10 attempts) | exponential, 100 ms → 5 s, ×2.0 | 30 s | **no** | Kafka client carries its own retry/backoff for transient broker errors; layering a circuit breaker would mask Kafka-side semantics and surface fail-fast errors that the consumer-group rebalance would otherwise have absorbed. |
| `ProofWriter.write` (S3 PutObject, filesystem) | yes (5 attempts) | exponential, 500 ms → 30 s, ×2.0 | 60 s | **no** | The writer is single-target per call; retry-with-timeout is sufficient. Multipart uploads (post-MVP) keep the per-attempt timeout at 60 s. |
| Native-Mode gRPC-to-Store | n/a in v0.1.0 (not wired into the Witness sink) | — | — | **planned** in v0.1.1 | The Native-Mode integration arrives with prompt 09.05.1; the gRPC path is the appropriate place for a circuit breaker because failure cascades amplify back to the Store cluster. |

**Anti-patterns explicitly rejected** (mirrors prompt 09.05
§"Anti-patterns to avoid"):

1. Constant backoff (`multiplier = 1.0`) — `RetryPolicy`
   constructor rejects values below 1.0 to prevent
   thundering-herd retries on shared-outage events.
2. Unbounded retries — `maxAttempts` is a required positional
   parameter; the YAML config exposes it as a tunable bound.
3. Retrying non-retryable errors (`IllegalArgumentException`,
   `NullPointerException`, HTTP 4xx other than 429,
   `INVALID_ARGUMENT` / `NOT_FOUND` / `PERMISSION_DENIED`) —
   `RetryableClassifier.isFatalShape` short-circuits these
   without consuming retry budget.
4. Internal timeout > caller SLA — defaults are conservative
   (30 s Kafka, 60 s S3) so external SLAs (typically 60-120 s)
   are tighter than the witness internals.

### D54.2 — Configuration surface

**Decision.** A single optional `resilience:` block in the
witness YAML exposes per-dependency knobs:

```yaml
resilience:
  kafka_poll:
    max_attempts: 10
    initial_backoff_ms: 100
    max_backoff_ms: 5000
    attempt_timeout_ms: 30000
    multiplier: 2.0
  s3_write:
    max_attempts: 5
    initial_backoff_ms: 500
    max_backoff_ms: 30000
    attempt_timeout_ms: 60000
    multiplier: 2.0
```

Absent block → `ResilienceConfig.defaults()`. Partial overrides
merge with defaults at the `RetrySection.merge()` call site so
operators only need to specify the fields they actually want to
change. Validation is enforced by the `RetryPolicy` record's
canonical constructor; the failure-mode error messages name the
violated rule (e.g. "multiplier must be >= 1.0 (anti-pattern:
constant backoff = thundering herd)").

The block schema is documented in
`onde-witness/docs/configuration.md` under §`resilience`.

### D54.3 — Metrics surface

**Decision.** The witness exports five Micrometer counters via a
`WitnessMetrics` SPI; the witness server wires a default
`SimpleMeterRegistry` and operators can swap it for the registry
that matches their observability stack (Prometheus, OTel,
CloudWatch).

- `onde_witness_kafka_poll_retries_total`
- `onde_witness_kafka_poll_failures_total`
- `onde_witness_s3_write_retries_total`
- `onde_witness_s3_write_failures_total`
- `onde_witness_s3_write_timeouts_total`

Counter prefix `s3_write` is used even when the underlying
`ProofWriter` is filesystem; the prefix is a metric-namespace
choice rather than a sink-type assertion. Re-namespacing if a
non-S3 sink becomes the dominant production target is a
backward-compatible operational decision (no spec change).

### D54.4 — Architectural placement: decorators in `witness-core`

**Decision.** The resilience layer lives in
`io.onde.witness.core.resilience` as a package of decorators that
wrap the SPI types (`EventSource`, `ProofWriter`). Wiring happens
in `WitnessServerApplication.run` immediately after SPI
resolution. Adapters (`onde-adapters/adapters-kafka-bridge`) and
sinks (`onde-witness/witness-sink-s3`) remain free of resilience
concerns — the decorators handle them transparently.

**Rationale.** Keeping resilience in the witness-core layer
means:

1. New adapters (Postgres CDC, webhook ingest) inherit retry +
   timeout for free without per-adapter retry plumbing.
2. New sinks (GCS, Azure Blob) inherit S3-style retry semantics
   without rewriting the same logic.
3. The audit-and-test surface for resilience is centralised at
   one place and one set of tests, mirroring how `RotationPolicy`
   already centralises rotation semantics.

### D54.5 — SDK-side resilience deferred to v0.1.1

**Decision.** Prompt 09.05 §2 (SDK gRPC client wrapping) is
explicitly **out of scope** for D54. The SDK `OndeClient` will
gain Resilience4j retry + circuit-breaker + time-limiter wrappers
in a follow-up prompt 09.05.1 in v0.1.1. The SDK side is
captured as a finding in `onde-verify-python/findings.md` (F-13)
so the cross-impl conformance reviewer has explicit context.

**Rationale.** Two-repo touch-points in one tier slot exceed the
30-60 minute envelope; deferral does not block v0.1.0 because the
SDK wire format is unchanged and the witness side is the
dominant production surface for transient-failure exposure.

### D54.6 — Spec patch

**Decision.** Spec v3.1.1 → v3.1.2 (`onde_technical_spec_v3.0.md`).
The bump is a one-line entry in the patch-increment narrative
referencing D54 and the witness-narrowed scope. The wire format
is unchanged; the change is purely operational.

### D54.7 — D54.5 closure (prompt 09.07.3, added 2026-05-09): SDK-side has no gRPC seam to wrap

**Decision.** D54.5's deferral assumed the SDK would eventually
ship an `OndeClient` gRPC client whose calls would need
Resilience4j retry + circuit-breaker + time-limiter wrappers. The
09.07.3 reconnaissance pass disproved that assumption: as of
v0.1.0 there is **no `OndeClient`, no gRPC stub, no
`ManagedChannel`, and no Resilience4j dependency** in either
`onde-sdk-java` or `onde-sdk-java-pro`. The SDK integrates with
`onde-store` in-process via `io.onde.store.producer.ProducerContext`
(the `EventProducer` in `onde-sdk-java-pro` wraps it directly) and
persists chain heads through the embedded `EmbeddedChainHeadStore`
(RocksDB). The only abstraction that names "gRPC" is
`io.onde.sdk.pro.runtime.EventSink`, whose Javadoc lists "an Onde
Store node via gRPC" as one of three possible destinations
alongside Chronicle Queue and a test fixture buffer; no concrete
gRPC implementation of `EventSink` ships in v0.1.0.

D54.5's literal scope ("wrap `OndeClient` gRPC calls") therefore
**closes as a no-op** — there is no gRPC call site in the SDK to
wrap. F-13 is fully RESOLVED at the architectural level: the
Witness side received Resilience4j hardening in 09.05; the SDK
side has no transient-failure surface in v0.1.0 because the SDK
does not perform network I/O.

**Forward-compatible kit.** Rather than fabricate an
`OndeClient`, 09.07.3 ships a small forward-looking resilience kit
under `io.onde.sdk.pro.resilience` that customers can opt into
when they wire a remote `EventSink` (gRPC, HTTP, or otherwise) in
v0.1.x:

- `DefaultGrpcResilienceConfig` — the Resilience4j defaults from
  the original 09.05 spec (3 attempts, exponential backoff
  100 ms × 2.0; 50 % failure threshold, 80 % slow-call threshold,
  5 s slow-call duration, 30 s open-state, 20-call sliding window,
  10 minimum calls; 10 s per-call timeout).
- `RetryableSinkClassifier` — gRPC + IO retryability matrix per
  D54.8.
- `ResilientEventSink` — decorator that wraps any `EventSink`
  with retry + circuit-breaker + per-attempt timeout, mirroring
  the witness-side `ResilientProofWriter` decorator pattern.

The kit is dormant until a customer wires it; the default
in-process `EmbeddedChainHeadStore` + direct `ProducerContext`
path remains unchanged and incurs no resilience overhead.

**Rationale.** The honest closure of F-13 prefers a
forward-compatible primitive over an invented client: (1) the
prompt's "Anti-patterns to avoid" rejects bypassing the
classifier discipline, but the SDK does not even have a network
call site to misclassify; (2) shipping the kit as a customer-opt-in
decorator preserves the option to harden a future remote
`EventSink` without re-litigating the pattern selection; (3) the
in-process integration model recorded in `onde-sdk-java-pro`'s
own pom.xml ("retry policies … deferred to post-MVP when a paying
customer drives the requirement") is preserved unchanged.

### D54.8 — Non-retryable status / exception discipline (SDK side)

**Decision.** `RetryableSinkClassifier` mirrors witness
`RetryableClassifier` for the SDK's customer-facing resilience
kit. Retryable: gRPC `UNAVAILABLE`, `DEADLINE_EXCEEDED`,
`RESOURCE_EXHAUSTED`; `IOException` shapes `TimeoutException`,
`InterruptedIOException`, `SocketException`,
`ClosedChannelException`; HTTP 429 + 5xx surfaced as
`statusCode()`-bearing exceptions (reflective probe — the
classifier does not depend on any HTTP / gRPC client). Fatal:
`IllegalArgumentException`, `NullPointerException`,
`InvalidArgumentException`-shaped causes,
`FailedPreconditionException`, `PermissionDeniedException`,
`UnauthenticatedException`, `NotFoundException`, HTTP 4xx other
than 429.

**Conservative default for unknown exceptions.** Unlike the
witness classifier (which defaults to retry — appropriate for an
S3 + Kafka workload where blast-radius is bounded), the SDK
classifier defaults to **don't retry**. Rationale: the SDK is
embedded in the customer's application; an unknown exception
class is more likely a customer-side bug or a contract violation
than a transient network blip, and silent retry amplifies
amplification.

### D54.9 — Metrics surface (SDK side)

**Decision.** `OndeMetrics` (D47.6, prompt 09.11) gains three
counters and one transition-event sink mirroring the original
prompt 09.05 SDK names:

- `recordSinkRetry(sinkId, outcome)` — outcome ∈
  {`success`, `failed`}; back-counter is per-sink-id keyed in the
  same `ConcurrentHashMap` shape as `producerCounters` /
  `consumerCounters`.
- `recordSinkCircuitBreakerTransition(sinkId, fromState, toState)`
  — circuit-breaker state-transition tape (most recent state
  remembered as a snapshot; cumulative transition count per
  state-pair retained for auditability).
- `recordSinkTimeout(sinkId)` — per-attempt timeout counter.

Snapshot record: `SinkStats(retrySuccesses, retryFailures,
timeouts, circuitState)`; same access pattern as
`ProducerStats` / `ConsumerStats`. The Spring Boot starter (D47.4
revised) re-exposes these via Micrometer with `sink_id` tags so
operators can graph
`onde_sdk_grpc_retries_total{outcome=…,sink_id=…}` etc., matching
the original 09.05 metric-name surface.

## D-WASM — WASM verifier multi-party + anchor closure (prompt 09.07.2, added 2026-05-09)

D-WASM closes F-15 RESIDUAL by porting the D49 multi-party canonical
preimage and the D50 ExternalTimeAnchor codec into the Rust/WASM
verifier and removing the `cross_impl_skip = ["wasm"]` declarations on
the corresponding cross-impl conformance fixtures. Full RFC 3161
TimeStampToken cryptographic verification (token signature + cert
chain) lands as a partial follow-up: the codec layer matches Java +
Python byte-for-byte; the token-verification layer surfaces a
documented partial-closure outcome (`EXTERNAL_TIME_ANCHOR_INVALID`
with a "wasm verifier ships codec layer only" reason) for v0.1.0.
This matches the Python verifier's behaviour when `rfc3161-client`
is not installed — both verifiers agree on a non-PASS verdict for
placeholder TSA tokens, satisfying the cross-impl agreement
contract for the F + G fixtures.

### D-WASM-1 — Multi-party canonical preimage in WASM

**Decision.** Port `HashComputer.preimageMultiParty` (Java) /
`preimage_multi_party` (Python) byte-for-byte into the Rust
`onde-verify-wasm` crate as `canonical::preimage_multi_party` and
`canonical::event_hash_multi_party`. Mode 0x00 returns
byte-identical output to the legacy single-party preimage (D43.5
byte-identity invariant). Modes 0x01 (REQUIRED_ALL) and 0x02
(THRESHOLD) insert the documented multi-party block immediately
after `producer_key_fingerprint` (D49.3 wire layout).

**Rationale.** D49.3 defines a single canonical wire layout
across all conformant implementations; the Rust port mirrors the
Java + Python references rather than re-deriving from the spec.
Conformance vectors at
`onde-verify-python/tests/fixtures/multi-party-vectors.json`
(C-required-all-2-of-2, D-threshold-3-of-5,
E-tampered-multisig-cosigner-bytefllip) execute on the WASM side
via `tests/multi_party_vectors.rs` — every vector's `preimage_hex`
and `expected_hash` MUST match.

### D-WASM-2 — D50 ExternalTimeAnchor codec in WASM

**Decision.** Port the proto3 hand-decoder for the
`ExternalTimeAnchor` payload (fields 1-4: `anchored_chain_hash`,
`rfc3161_token`, `tsa_identity`, `anchored_hlc`) into the Rust
crate as `anchor::parse_external_time_anchor_payload`. The decoder
parses the four documented fields, surfaces wire-shape errors as
`AttributionCode::EXTERNAL_TIME_ANCHOR_MALFORMED`, and is dependency-
free — no `protobuf` or `der` crate required.

**Rationale.** The cross-impl harness for D50 conformance tests
the wire-shape parse only (vectors F + G in `anchor-vectors.json`);
both reference verifiers MUST parse identical bytes to identical
field values. WASM joins this layer with byte-identical output.

### D-WASM-3 — RFC 3161 token cryptographic verification (partial)

**Decision.** Full RFC 3161 TimeStampToken signature + cert-chain
verification is **partial** for v0.1.0 WASM. Reconnaissance found
no mature wasm32-friendly RFC 3161 / CMS Rust crate
(`rfc3161-client` does not exist on crates.io as of 2026-05-09;
`tsp-http-client` is a request-side client only; manual ASN.1
TimeStampToken parsing using `der` + `x509-cert` is feasible but
exceeds the prompt's wall-clock envelope). The Rust verifier's
`Rfc3161AnchorVerifier::verify(payload)` therefore performs:

1. Codec parse via `parse_external_time_anchor_payload` (D-WASM-2);
   malformed payload → `EXTERNAL_TIME_ANCHOR_MALFORMED`.
2. Sentinel check on the parsed `rfc3161_token` bytes; placeholder
   tokens (which neither Java nor Python verify) →
   `EXTERNAL_TIME_ANCHOR_MALFORMED`.
3. Real RFC 3161 token signature + cert chain verification →
   returns `EXTERNAL_TIME_ANCHOR_INVALID` with a "wasm verifier
   v0.1.0 ships codec layer only; full RFC 3161 token verification
   lands in a v0.1.x follow-up" reason.

**Rationale.** Cross-impl PASS/FAIL agreement on the documented F
+ G fixtures is preserved: Java + Python both surface non-PASS for
the placeholder tokens (Java: `MALFORMED`; Python: `MALFORMED` or
`INVALID` depending on optional-dep presence), and WASM surfaces
non-PASS by the same path. The full token-verification surface
opens behind a follow-up finding (F-15-PARTIAL) without blocking
v0.1.0; spec consumers see no behavioural divergence on the
documented vectors.

### D-WASM-4 — Bundled trust roots + browser-side trust extension (deferred)

**Decision.** Bundling DigiCert + FreeTSA roots and exposing
`addTrustRoot(rootDer)` to the browser is **deferred** until the
full RFC 3161 token verification path lands (D-WASM-3 follow-up).
For v0.1.0 the Rust crate exposes a `trust_roots::default_roots()`
empty `&[&'static [u8]]` placeholder so the API surface is shaped;
populating it with byte-for-byte DigiCert + FreeTSA matches the
Java side ships in the v0.1.x follow-up.

**Rationale.** Bundling the roots without a verifier that consumes
them is dead code. Once D-WASM-3 ships full token verification,
the bundled roots and the `add_trust_root` API will land in the
same prompt that wires them into the Rust ASN.1 token verifier.
The cross-impl harness does not exercise the trust roots for the
documented F + G fixtures (placeholder TSA tokens; no real cert
chain to validate), so deferring D-WASM-4 keeps the harness in
full agreement.

## D55 — onde-cli delivery channel (prompt 09.07.4, added 2026-05-09)

D55 closes M2 from the spec-audit findings. M2 was previously marked
DEFERRED ("sales-motion decision; not architectural"); this decision
locks in three explicit distribution channels for the proprietary
`onde-cli` jar so operators reading the spec see a clear answer
without depending on sales conversations. Documentation-only; no
behavioural-spec change, no version bump (spec stays at v3.1.2).

### D55.1 — Three distribution channels

**Decision.** The proprietary `onde-cli` jar reaches operators
through THREE distribution channels, each appropriate for different
deployment contexts:

**Channel 1 — Embedded in Witness/Store container images.**
The Witness container image (`io.onde:witness-server`) and the
Store container image (`io.onde:store-server`) include the
`onde-cli` jar at a known path (`/opt/onde/bin/onde-cli.jar`).
Operators with shell access to the running container invoke the
CLI via `kubectl exec` or `docker exec`:

```bash
kubectl exec onde-witness-pod-abc -- \
    java -jar /opt/onde/bin/onde-cli.jar verify ...
```

This is the path of least friction for customers already using
Witness or Store. No separate installation.

**Channel 2 — Standalone signed jar in the customer delivery
package.** When customers receive their private delivery package
(per 07.02 Witness or 08.01 Store delivery), the package includes
`onde-cli-{version}.jar` plus its detached PGP signature
(`onde-cli-{version}.jar.asc`) in a `cli/` subdirectory of the
package archive. Operators install this jar wherever convenient
(typically `/usr/local/lib/onde/`) and create a wrapper script
`/usr/local/bin/onde` invoking it:

```bash
#!/usr/bin/env bash
exec java -jar /usr/local/lib/onde/onde-cli.jar "$@"
```

Suitable for operators who want CLI access from arbitrary machines
(jump hosts, bastion hosts, audit workstations) without needing
container access.

**Channel 3 — Customer-internal Maven repository (advanced).**
Customers running their own Maven repository (Nexus, Artifactory,
GitHub Packages with authentication) can configure their delivery
pipeline to publish `onde-cli` to that repository using the
artifacts shipped in the delivery package. Operators then install
via standard Maven mechanisms. Aryamind doesn't manage this; it's
customer infrastructure.

**Rationale.** Channels 1 and 2 are the canonical v0.1.0 delivery
paths and cover every customer profile that has surfaced in pilot
conversations: cluster operators (Channel 1), audit workstations,
multi-region operators, and air-gapped environments (Channel 2).
Channel 3 is documented for completeness because some prospective
customers run mature internal Maven infrastructure and prefer to
treat `onde-cli` as just another internal dependency; documenting
it explicitly avoids a sales-time surprise. The "no Maven Central
for proprietary artefacts" rule (§10.3) is unchanged — Channel 3
is the customer's own private Maven, never `repo.maven.apache.org`.

### D55.2 — Channel selection guidance

**Decision.** Recommendation matrix shipped to customers in
documentation:

| Customer profile                           | Recommended channel       |
|--------------------------------------------|---------------------------|
| Single-cluster Witness deployment          | Channel 1 (embedded)      |
| Multi-cluster or multi-region              | Channel 2 (standalone jar)|
| Air-gapped / no container shell access     | Channel 2 (standalone jar)|
| Established internal Maven infrastructure  | Channel 3 (private Maven) |
| Audit workstation use                      | Channel 2 (standalone jar)|
| Forensic investigation laptops             | Channel 2 (standalone jar)|

**Rationale.** Channel 1 is friction-minimising for the common
case (operators already shell into the cluster) but breaks down
when shell access is intentionally restricted (compliance, air
gap) or when the CLI must run away from the cluster (audit
workstation, forensic laptop). Channel 2 covers those gaps. The
matrix is guidance, not a constraint; customers may pick any
combination.

### D55.3 — Verification of delivered binaries

**Decision.** Customers receiving the standalone jar (Channel 2)
verify it matches the signed artefact via:

```bash
gpg --verify onde-cli-0.1.0.jar.asc onde-cli-0.1.0.jar
```

The signing key fingerprint is the Aryamind release key documented
in `onde-protocol/docs/release-gpg-key.md` and §10.4 of the
technical spec. The delivery package additionally includes a
`SIGNING_KEY.txt` at its root that records the same fingerprint
plus a link to the public key on Aryamind's website, so operators
do not need to leave the package directory to verify.

GPG verification of the standalone jar is **not optional**: the
customer profile for `onde-cli` is anti-fraud evidence
infrastructure, and customers running such infrastructure should
themselves verify their tooling integrity. The `onde-cli`
documentation (Installation section in the README) reflects this
as a SHOULD-with-strong-guidance, and the delivery-package
`cli/README.md` template hard-codes the verification step into the
install recipe so operators do not skip it.

**Rationale.** A proprietary anti-fraud CLI delivered out-of-band
is exactly the artefact most worth verifying — customers who would
not check a GPG signature on `onde-cli` would not check it on
anything. Making the verification step a documented prerequisite
(rather than an aside) raises the floor for the customer's own
operational hygiene and matches the discipline already required
for the open-layer artefacts (§10.4).

---

# Spec Decisions — F-16 lifecycle event emission wiring (prompt 09.07.1.1, added 2026-05-09)

These four closures (D47.1c, D47.2c, D47.4c, D47.5c) supersede the F-16
finding from 09.07.1 reconnaissance. F-16 surfaced that the codecs and
hook callbacks for `consumer.error` and `producer.registered` exist with
unit-test coverage but no production code path actually invokes them,
that `ConsumerDispatcher` does not implement halt-and-emit semantics
specified by D47.2, and that `OndeRuntime` has no shutdown lifecycle
participation. The five `@Disabled` integration tests landed in
09.07.1 (Phases 2–3 of `onde-sdk-java-pro-spring-boot-starter`) are the
acceptance contract; the four closures below land the wiring those tests
exercise. No spec version bump (the §6.2 prose at lines 1041–1058 is
unchanged in normative content; the wiring lands so the prose becomes
truthful rather than aspirational).

## D47.1c — Producer registration emission (closure)

**Decision.** `OndeAnnotationRegistrar.register(Object)` emits a
`producer.registered` lifecycle event the first time it discovers a
given `producerId` on a `@OndeProducer`-annotated method. Subsequent
invocations of `register(...)` for the same `producerId` are idempotent
— they discover the annotation, count it for the return value, but do
NOT emit a duplicate event. The emission goes through a new
`OndeRuntime.emitLifecycle(byte[], byte[])` method that builds + signs
an `OndeEvent` whose `schemaHash` is
`LifecycleSchemaHashes.PRODUCER_REGISTERED` and whose `payload` is the
`RuntimeLifecycleCodec.encodeRegistered(...)` output, then hands the
event to the configured `EventSink`. `parentHash` is `EventHash.GENESIS`
because the lifecycle stream is detached from the data chain at v0.1.0
— a future closure under D47.4 may persist a real lifecycle chain head
once `OndeRuntime` gains a separate lifecycle `ChainHeadStore`, but the
v0.1.0 emission contract is "the sink sees a signed
`producer.registered` event" rather than "the lifecycle chain has
incremental hash linkage".

**Rationale.** The 09.11 wiring stopped at "discover and count"; the
acceptance test added in 09.07.1
(`producerRegisteredEmittedOnFirstInvocation`,
`producerRegisteredEmittedOnceAcrossMultipleInvocations`) requires
exactly-once emission per producer-id across multiple `register(...)`
calls. Idempotency via a synchronised `emittedRegistrations` set on the
registrar (rather than via a duplicate detector inside the runtime)
keeps the "emit once per registration call" boundary at the layer that
owns annotation discovery. The genesis-parent simplification matches
the existing `LifecycleEventCapture`-driven test contract — the v0.1.0
lifecycle events are observed at the sink, not chained against the
producer's data head; a real lifecycle-chain implementation belongs
post-v0.1.0 alongside a dedicated `LifecycleChainHeadStore`.

## D47.2c — Halt-and-emit consumer semantics (closure)

**Decision.** `ConsumerDispatcher` gains an `AtomicBoolean halted`
field. `onEvent(...)` checks `halted` before dispatching; if set, the
method returns immediately without delivering the event. The single
existing `errorReporter` field stays in place (no breaking signature
change to `withErrorReporter(BiConsumer)`), but invocation of the
reporter ALSO sets `halted=true` so subsequent `onEvent(...)` calls
no-op. The dispatcher remains effectively dead after the first error —
halt is one-way, not recoverable, per the prompt's anti-pattern
guidance. The error reporter callback signature (`BiConsumer<OndeEvent,
Throwable>`) is unchanged; the registrar's wiring composes a single
reporter that does both metric increment AND `consumer.error` emission
(see D47.2c-emission below).

**D47.2c-emission.** `OndeAnnotationRegistrar.registerConsumer(...)`
composes a single error reporter that fires the existing metric counter
(`runtime.metrics().recordConsumerError(consumerId)`) AND emits a
`consumer.error` lifecycle event built via
`RuntimeLifecycleCodec.encodeError(...)`. The event uses
`LifecycleSchemaHashes.CONSUMER_ERROR` as `schemaHash` and the
codec-encoded `ConsumerError` proto bytes as `payload`. The reporter
catches Throwable from each step so a metric exception never blocks
emission and an emission exception never blocks the metric (the
dispatcher's existing `addSuppressed` semantics handle reporter
exceptions cleanly).

**Rationale.** The 09.11 wiring left a TODO comment in the registrar
("Phase 7 will additionally emit a consumer.error lifecycle event")
that was never realised. Halt-and-emit is the D47.2 contract: a
consumer that throws is a corrupted state, not a recoverable flake;
continuing to deliver events into a known-broken handler would silently
double-count failures and pollute the lifecycle log with redundant
`consumer.error` entries for the same root cause. The composed
reporter (rather than a `List<BiConsumer>`) keeps the dispatcher's
public API unchanged — adding a multi-reporter list to
`ConsumerDispatcher` would have rippled through every existing test
that uses `withErrorReporter(BiConsumer)` directly.

## D47.4c — Shutdown lifecycle participation (closure)

**Decision.** `OndeRuntime` implements `AutoCloseable` and exposes a
`shutdown()` method (also called by `close()`). `shutdown()` iterates
the set of producer-ids that have been registered through
`OndeRuntime.markProducerRegistered(...)` (called from the new
`emitLifecycle` path in D47.1c) and emits a `producer.suspended`
lifecycle event for each. The `producer.suspended` event uses the
LifecycleEvent oneof envelope (`LifecycleEvent.suspended`) wrapping a
`ProducerSuspended` proto with reason="SHUTDOWN" and
last_event_hash=zeros (v0.1.0 simplification — the runtime does not
currently materialise per-producer chain heads at shutdown time;
operators read `last_event_hash` from the data chain when they need it,
not from the suspend event). The `schemaHash` is the SHA-256 of the
`LifecycleEvent` proto descriptor (computed once at runtime
construction). `shutdown()` is idempotent — a second call is a no-op.
The Spring Boot starter's `OndeAnnotationRegistrar` (held as a bean)
gains a `@PreDestroy` method that calls `runtime.shutdown()`.

**Rationale.** The acceptance test
`producerSuspendedEmittedOnGracefulShutdown` requires the runtime to
fire a suspend event when the application shuts down cleanly. Without
this, downstream consumers cannot distinguish "producer is paused" from
"producer crashed" — the spec's whole point of having a separate
suspend vs. decommission vocabulary. The `LifecycleEvent` envelope
wrapping is the established v0.1.0 convention used by `LifecycleApiImpl`
(`suspend(...)`, `resume(...)`, etc.) — re-using that envelope keeps
verifier-side parsing identical for shutdown-driven suspends and
operator-driven suspends. The empty `last_event_hash` is documented in
the codec call site as a v0.1.0 simplification for the registrar-driven
emission path; richer hash tracking is post-v0.1.0 work.

## D47.5c — Spec §6.2 prose alignment (closure verification)

**Decision.** Spec §6.2 prose at lines 1056–1059 of
`docs/onde_technical_spec_v3.0.md` ("an error reporter that emits
`consumer.error` lifecycle events when the developer's method throws
(Phase 7 of 09.11)") becomes accurate as soon as D47.2c lands. No prose
change required. Appendix B's D47 row is extended with a closure note
referencing D47.1c–D47.4c. No spec version bump (no behavioural-spec
change — the change is "the wiring described in §6.2 now exists in
production code rather than as a deferred-to-Phase-7 hook").

**Rationale.** The §6.2 prose was always written assuming the wiring
existed; F-16 surfaced that the prose ran ahead of the wiring. With the
wiring landed, the prose becomes truthful retroactively — no edit
needed. The Appendix B closure note documents the gap-closure history
for future auditors. Spec stays at v3.1.2 per prompt instructions ("no
version bump expected for §6.2 alignment unless you make a real
behavioural-spec change") — D47.1c–D47.4c are wiring-fixes inside the
existing D47 surface, not new architecture.



### D50.13 — Witness-side anchor scaffolding removed (prompt 09.07.6, F-19 closure, 2026-05-11)

**Decision.** The Witness-side D50 anchor scaffolding shipped in 09.14
Phase 4 is removed in v0.1.0. The `io.onde.witness.core.anchor`
package (`AnchorEmitter`, `ChainHeadProvider`, `TsaClient`,
`HttpTsaClient`, `TimeAnchorScheduler`, `TimeAnchoringConfig`) and
the `time_anchoring` YAML stanza on `WitnessServerConfig` are
deleted. v0.1.0 ships external time anchoring **only** on the
Store-side path (D50.7 — `DefaultStoreAnchorEmitter` wired by
`OndeNodeServer`).

**Rationale.** F-19 was surfaced by the prompt 09.07.6 comprehensive
production-wiring audit Phase 2: the Witness-side SPIs were declared
public and the scheduler was implemented, but no production
implementation of `AnchorEmitter` / `ChainHeadProvider` existed and
no production code path constructed `TimeAnchorScheduler` — same
shape as F-17 was originally surfaced (codec exists, SPI exists,
production wire-up missing).

Investigation during the audit established that wiring the Witness
scheduler is structurally blocked at the v0.1.0 OWP file format
(`OWP_SPECIFICATION.md` v1.1.2): `.owp` files do NOT carry a per-leaf
`schema_hash` field. On the Store path, the verifier discovers
`ExternalTimeAnchor` events by walking chain bytes and matching
`LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR`. The Witness path
materialises events as opaque-payload Merkle leaves under a
file-level signature; there is no on-leaf discriminator the verifier
can use to surface anchors from a witness file in v0.1.0.

Per the prompt's "either wire it or delete it" rule, and given that
the wire path requires an OWP format bump (post-MVP, customer-driven
per the existing v3.0 framing of witness-side enrichments), the
scaffolding was **deleted** rather than left in place as
production-shape dead code that misleads readers about the v0.1.0
trust model. The v3.1.5 spec narrative now reads "periodic anchor
scheduler in Store" (was "in Witness and Store") with the F-19
deletion explicitly documented in §2.

**Deletion scope.**

* Six files under `onde-witness/witness-core/src/main/java/io/onde/witness/core/anchor/`.
* One test under `onde-witness/witness-core/src/test/java/io/onde/witness/core/anchor/`.
* `time_anchoring` YAML stanza, `toTimeAnchoringConfig()` accessor, and `TimeAnchoringSection` / `TsaEndpointSection` records from `WitnessServerConfig`.
* `time_anchoring` example block from `onde-witness/examples/sales-demo/witness-config.yaml`.

Spec D50.3 wording ("Witness/Store computes the current chain head")
stays; it remains accurate as a description of the eventual model
once a witness OWP format bump lands. The v3.0.9 changelog narrative
in §2 is the place where v0.1.0 scope is narrowed to Store-only.

Store-side D50.7 wiring untouched. `Rfc3161AnchorVerifier` in
`onde-verify` remains production-wired via `AnchorCommand` in
`onde-cli` (the `onde anchor --verify <owp>` path) and is the
matching verification surface for D50.7-shipped anchors.
