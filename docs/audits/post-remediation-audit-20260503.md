# Post-Remediation Modular Alignment Audit — 2026-05-03

Source: prompt "Post-Remediation Modular Alignment Audit
(2026-05-XX)". Audited against the expected post-remediation state
defined by the v3 remediation prompts. Prior audit:
`docs/audits/modular-alignment-audit-20260502.md`. Remediation
records: `~/projects/SPEC_DECISIONS.md` (D13–D24),
`~/projects/INVENTORY.md` (Remediations 1–3), spec drift note in
`docs/audits/spec-v2.3-changelog.md`.

## Executive Summary

- **Overall verdict: WARN**
- **Remediation outcome: PARTIAL** — every pre-remediation critical
  finding is structurally resolved (extraction, rename, repositioning,
  bootstrap), but the autonomous import rewrite in Remediation 1 v3
  introduced new build failures in onde-sdk-java and onde-cli that
  the remediation reports did not catch.
- **Critical findings: 2** (both new, both small fixes)
- **Must-fix before week 5: 2**
- **Track-and-fix: 9**
- **Pre-existing in-progress findings re-observed: 1** (onde-cli
  `MigrateCommand.java` spotless violation, carry-over from May 02
  audit D8/D12; the rest of the May 02 in-progress list disappeared
  with the onde-server / onde-cli code reshuffle).

## Verdict by dimension

| #  | Dimension                                | Verdict | Notes |
|----|------------------------------------------|---------|-------|
| 1  | Repository structure post-remediation    | PASS    | Three deferred LICENSE.txt files (D23) plus a stale BUSL block in `onde/pom.xml`; not blocking. |
| 2  | License boundary verification            | PASS    | D20 carry-over (sdk/cli → store-server BUSL) preserved as documented; no new boundary violations. |
| 3  | Naming consistency                       | PASS    | 3 stale `io.onde.server.*` references in javadoc/comments only. No code or pom uses old names. |
| 4  | Standalone-operation verification        | **FAIL** | onde-sdk-java and onde-cli fail `mvn verify` standalone on spotless. Tests pass; format check fails. Caused by remediation. |
| 5  | Code-split correctness                   | PASS    | Extracted contents map cleanly to `io.onde.protocol.*` / `io.onde.store.*`. No file duplication. Old onde-core / onde-server source paths gone. |
| 6  | API boundary integrity                   | WARN    | onde-store still has 67 public types in non-`internal` packages (May 02 D3-MIN-1 track item; no regression but still open). |
| 7  | Spec alignment                           | WARN    | Module-to-Repository Mapping in v2.3 spec still says "Onde Store · onde · BUSL", lists Witness/Connect/Contracts as Apache 2.0, and never names "Onde Protocol". Per D19 the .docx rewrite was deferred to user. |
| 8  | License file consistency                 | **FAIL** | onde-witness and onde-connect carry Apache 2.0 `LICENSE` / `LICENSE.txt` text alongside a pom that declares BUSL 1.1. onde-store, onde-adapters, onde-contracts have no LICENSE file at all (deferred per D23). |
| 9  | Status flag consistency                  | PASS    | Every README has an explicit Status section; matches the licensing strategy from D21. |
| 10 | Documentation cross-references           | PASS    | INVENTORY.md, MIGRATION_INVENTORY.md, SPEC_DECISIONS.md (D13–D24), spec-v2.3-changelog.md all updated. ARCHITECTURE.md present in `onde`. |
| 11 | Git state hygiene                        | PASS    | All nine repos clean. One stale `.idea/` working-tree dir in `onde-connect` (not staged, not blocking). Branches at sensible heads. |
| 12 | Build matrix                             | **FAIL** | 7/9 repos pass `mvn -o clean verify`. onde-sdk-java and onde-cli fail spotless (same root cause as D4). |

---

## Comparison to Pre-Remediation State

Cross-reference with `modular-alignment-audit-20260502.md`:

| Pre-remediation finding                                         | Status now |
|-----------------------------------------------------------------|------------|
| D1-CRIT-1 (LICENSE.txt missing in onde)                         | RESOLVED — onde now has dual CC-BY-4.0 + Apache 2.0 LICENSE; pom still has stale BUSL block (track-and-fix). |
| D1-CRIT-2 (onde-contracts missing)                              | RESOLVED — bootstrapped in Remediation 3 v3 with three placeholder modules. |
| D1-MIN-1 (onde README has no status marker)                     | RESOLVED — `## Status` line added in Remediation 3 v3. |
| D1-MIN-2 (onde-connect README missing status)                   | RESOLVED — status added; content repositioned per spec v2.3. |
| D1-MIN-3 (onde-connect groupId `io.onde.connect`)               | RESOLVED — D24 normalised to `io.onde`. (Note: `onde-adapters` retains `io.onde.adapters` by design.) |
| D2-CRIT-1 (license boundary: Apache 2.0 → BUSL onde-core)       | PARTIAL — protocol layer extracted to Apache 2.0 onde-protocol; sdk-java/cli still depend on `io.onde:store-server` (BUSL) for `ProducerContext` + `KeyManager`. Documented as D20 carry-over with refactor plan. |
| D2-MIN-1 (cli pulls server-side deps)                           | NOT ADDRESSED — cli still pulls store-server, rocksdbjni, grpc, jetcd. Same situation as before; revisit when slim CLI image is needed. |
| D3-CRIT-1 (crypto primitives in BUSL onde-core)                 | RESOLVED — `SignatureVerifier` now in Apache 2.0 onde-verify; `KeyFingerprint` in onde-protocol; signing-side `EventSigner` / `KeyManager` correctly placed in BUSL onde-store. Apache → BUSL leak narrowed to D20. |
| D3-MIN-1 (no public/internal split in onde-server)              | NOT ADDRESSED — onde-store/store-server still has 67 public types with no `internal` package convention. Track. |
| D4-CRIT-1 (T28 spec drift, derivative)                          | RESOLVED — primitives moved as part of D3-CRIT-1 fix. |
| D5-DEFERRED (.owp format, week 5 prerequisite)                  | RESOLVED — `OWP_SPECIFICATION.md` (771 lines, version 1.0.0) now in `onde-verify`. Week 5 unblocked from this side. |
| D6-MIN-1 (status flag inconsistency)                            | RESOLVED — every README has explicit Status. |
| D7-CRIT-1 (onde-connect content mismatch with spec)             | RESOLVED — adapters relocated to onde-adapters (BUSL); onde-connect placeholder structure (`connect-protocol` / `connect-server` / `connect-cli`) established per spec v2.3. |
| D7-INFO (extend INVENTORY.md to record connect change)          | RESOLVED — captured under "Remediation 2 v3" section of INVENTORY.md. |
| D8-MIN-1 (end-to-end .owp round-trip test)                      | NOT ADDRESSED — week 5 work; tracked. |
| D8-MIN-2 (SDK ↔ verify hash-construction parity test)           | NOT ADDRESSED — also week 5. The Apache→BUSL D20 carry-over still blocks the cleanest version of this test, but a partial parity test against onde-protocol is now possible. |
| D8-INFO (onde / onde-cli pre-existing build failures)           | PARTIAL — `onde` repo no longer contains the failing source (extracted to onde-store/onde-cli). `onde-cli/MigrateCommand.java` spotless violation persists (still untracked-line-length / wrap issue). |

Net: **6 critical findings RESOLVED, 1 PARTIAL with documented carry-over, 5 minor track-and-fix items closed, 4 minor tracked items still open** — broadly the intended outcome.

But the remediation introduced **2 new critical findings** (Dimensions 4 and 8) that were not present pre-remediation — see §"New Findings" below.

---

## Dimension Results

### Dimension 1: Repository Structure

**Verdict: PASS**

| Repo | Exists | LICENSE file | Status section | pom groupId/artifactId |
|---|---|---|---|---|
| onde (meta) | yes | LICENSE (CC-BY-4.0 + Apache 2.0 dual) ✓ | "Documentation repository. CC-BY-4.0 (prose) + Apache 2.0 (code samples)." ✓ | `io.onde:onde-parent` ✓ |
| onde-protocol | yes (NEW) | LICENSE.txt (Apache 2.0) ✓ | "v1 launch. Apache 2.0 licensed." ✓ | `io.onde:onde-protocol` ✓ |
| onde-verify | yes | LICENSE (Apache 2.0) ✓ | "v1 launch. Apache 2.0 licensed — verifiability must be universal." ✓ | `io.onde:onde-verify` ✓ |
| onde-store | yes (NEW) | **MISSING** (per D23) | "v1 launch. Commercial — BUSL 1.1 licensed (LICENSE.txt to be added during publication)." | `io.onde:onde-store-parent` (children: `io.onde:store-server`) ✓ |
| onde-witness | yes | LICENSE (still **Apache 2.0** text — stale) | "Post-v1 roadmap (commercial). Reserved repository name…" | `io.onde:onde-witness` ✓ |
| onde-connect | yes | LICENSE.txt (still **Apache 2.0** text — stale) | "v1 launch (week 7 work). Commercial — BUSL 1.1 licensed." | `io.onde:onde-connect-parent` (children: `io.onde:connect-*`) ✓ |
| onde-contracts | yes (NEW) | **MISSING** (per D23) | "v1 launch (week 6 work). Commercial — BUSL 1.1 licensed." | `io.onde:onde-contracts-parent` ✓ |
| onde-adapters | yes (NEW) | **MISSING** (per D23) | "Post-v1 parking. Commercial — BUSL 1.1 licensed." | `io.onde.adapters:onde-adapters-parent` (intentional namespace per D22) |
| onde-sdk-java | yes | LICENSE.txt (Apache 2.0) ✓ | "v1 launch. Apache 2.0 (open). Java SDK." ✓ | `io.onde:onde-sdk-java` ✓ |
| onde-cli | yes | LICENSE (Apache 2.0) ✓ | "v1 launch. Apache 2.0 (open). Operator CLI." ✓ | `io.onde:onde-cli` ✓ |

Repos that should NOT exist: confirmed absent.

```
onde/onde-core/             — gone ✓
onde/onde-server/           — gone ✓
onde/onde-pulse/            — gone ✓ (D16)
onde/onde-integration-tests/— gone ✓ (D16)
onde-proof/                 — gone (already from prior split)
```

**D1 findings:**

1. **D1-FINDING-1 (track) — `onde/pom.xml` still declares BUSL 1.1.**
   The pom (`onde/pom.xml:24-32`) carries a `<licenses>` block claiming
   "Business Source License 1.1 ... Applies to historical commits prior
   to Remediation 1 v3. The current contents (docs only) are not licensed
   code." The README and root LICENSE both correctly state CC-BY-4.0 +
   Apache 2.0. The pom block is logically defensible (docs-only repo,
   pom is informational) but is inconsistent with the surface licensing
   declarations and could mislead consumers of pom metadata. **Severity:
   minor.** Suggested fix: replace the BUSL block with a CC-BY-4.0 +
   Apache 2.0 declaration (or remove the pom entirely if no module is
   ever going to live here again).

2. **D1-FINDING-2 (track) — `onde/pom.xml` still references extracted
   modules in `<dependencyManagement>`.** Lines 179–203 declare
   `io.onde:onde-core`, `io.onde:onde-server`, `io.onde:onde-pulse`
   under "Internal modules". `<modules/>` is empty (correct), so this
   never resolves, but the dangling entries advertise artifacts that no
   longer exist. **Severity:** minor. Fix: drop the dangling entries.

### Dimension 2: License Boundary Verification

**Verdict: PASS** (with documented D20 carry-over)

`mvn -o dependency:tree | grep io\.onde` per repo:

| Repo | io.onde compile deps | Onde license-direction |
|---|---|---|
| onde-protocol | (none) | clean Apache base ✓ |
| onde-verify | `io.onde:onde-protocol` | Apache → Apache ✓ |
| onde-witness | `io.onde:onde-verify` (→ onde-protocol) | BUSL → Apache ✓ |
| onde-store / store-server | `io.onde:onde-protocol`, `io.onde:onde-verify` | BUSL → Apache ✓ |
| onde-connect / connect-protocol | `io.onde:onde-protocol`, `io.onde:onde-verify` | BUSL → Apache ✓ |
| onde-connect / connect-server | + `io.onde:connect-protocol` (intra-repo) | BUSL → BUSL same-repo ✓ |
| onde-connect / connect-cli | + `io.onde:connect-protocol` (intra-repo) | BUSL → BUSL same-repo ✓ |
| onde-contracts / contracts-* | `io.onde:onde-protocol`, `io.onde:onde-verify` | BUSL → Apache ✓ |
| onde-adapters / adapters-postgres-cdc, kafka-bridge, s3-sink | `io.onde.adapters:adapters-core`, `io.onde:onde-sdk-java` | BUSL → Apache (sdk-java) → BUSL via D20 ✓ |
| onde-sdk-java | `io.onde:onde-protocol`, **`io.onde:store-server`**, `io.onde:onde-verify` (transitive) | **D20 carry-over**: Apache 2.0 → BUSL |
| onde-cli | `io.onde:onde-protocol`, **`io.onde:store-server`**, `io.onde:onde-verify` (transitive) | **D20 carry-over**: Apache 2.0 → BUSL |

**onde-protocol minimal-deps target:** `mvn -o dependency:tree`
shows two compile dependencies — `protobuf-java:3.25.5` and
`bcprov-jdk18on:1.78.1`. Two transitive runtime jars; well under the
< 10 target and < 25 hard limit.

**D2 findings:**

3. **D2-FINDING-1 (track per D20) — sdk-java / cli depend on BUSL
   `store-server` at compile time.** `onde-sdk-java/pom.xml:136-140`
   and `onde-cli/pom.xml:115-119` declare a direct dependency on
   `io.onde:store-server:0.1.0-SNAPSHOT`. The transitive consequence:
   `onde-adapters` (BUSL) consumes onde-sdk-java (Apache 2.0) which
   pulls store-server (BUSL) — three-hop loop that Remediation 1
   tagged as a follow-up refactor (extract `ProducerContext` /
   `KeyManager` interfaces to onde-protocol). **Severity:** known
   carry-over; not a new finding. The boundary is breached but
   narrowly and with a refactor plan.

4. **D2-FINDING-2 (track) — `onde-sdk-java/pom.xml` cosmetic drift.**
   The version property is named `<onde-core.version>` (line 98) and
   resolved at line 124 to declare the dep on **onde-protocol**. The
   description (lines 28–32) and several inline comments still talk
   about "onde-core … BUSL-1.1 commercial code". Build is correct but
   the prose contradicts the actual dependency. **Severity:** minor;
   trivial cleanup with `mvn versions:rename-property`.

### Dimension 3: Naming Consistency

**Verdict: PASS** (3 stale comment-only references)

```
$ grep -rn "io\.onde\.core\." {onde,onde-protocol,onde-verify,onde-store,
                                onde-sdk-java,onde-cli,onde-witness,
                                onde-connect,onde-adapters,onde-contracts}
                              --include="*.java" --include="*.proto"
(no results)
```

```
$ grep -rn "io\.onde\.server\." (same set)
onde-store/store-server/src/main/java/io/onde/store/cas/CasStore.java:51:
    *       io.onde.server.merkle.SegmentMerkleTree}; no direct public methods on this class.
onde-store/store-server/src/main/java/io/onde/store/producer/ProducerContext.java:237:
    * io.onde.server.health.NodeHealthState#asCorruptionListener()} so corruption transitions the
onde-cli/src/main/proto/migration.proto:58:
    // Mirrors io.onde.server.migration.MigrationState. PROGRESS_ prefix avoids
```

All three are inside javadoc / `//` comments. No source code, no proto
package or option, no Maven dependency uses the old names.

```
$ grep -rn "<artifactId>onde-core</artifactId>" --include="pom.xml"
onde/pom.xml:182:                <artifactId>onde-core</artifactId>

$ grep -rn "<artifactId>onde-server</artifactId>" --include="pom.xml"
onde/pom.xml:187:                <artifactId>onde-server</artifactId>
```

Both are inside the `onde` meta-repo's `<dependencyManagement>` block
that Dimension 1 already flagged. No active build references them.

**D3 findings:**

5. **D3-FINDING-1 (track) — Three stale `io.onde.server.*` references
   in comments.** Self-described file paths
   (`io.onde.server.merkle.SegmentMerkleTree`,
   `io.onde.server.health.NodeHealthState`,
   `io.onde.server.migration.MigrationState`). Now that those packages
   are `io.onde.store.*`, javadoc {@link} resolution silently breaks.
   **Severity:** trivial; fix with sed when convenient.

### Dimension 4: Standalone-Operation Verification

**Verdict: FAIL.** Two modules fail offline build.

Setup: copied `~/.m2/repository` to `/tmp/audit-m2`,
`rm -rf /tmp/audit-m2/io/onde /tmp/audit-m2/io/onde.adapters`, then
installed `onde-protocol` and `onde-verify` (foundational layer) into
`/tmp/audit-m2`. All subsequent `mvn -o -Dmaven.repo.local=/tmp/audit-m2`
runs are a strict standalone test.

| Module | Standalone build | Notes |
|---|---|---|
| onde-protocol | **PASS** | 71 tests pass |
| onde-verify | **PASS** | 26 tests pass |
| onde-store | **PASS** | 244 tests pass |
| onde-witness | **PASS** | builds (placeholder) |
| onde-connect | **PASS** | 3 placeholder modules build |
| onde-contracts | **PASS** | 3 placeholder modules build |
| onde-sdk-java | **FAIL** | 27 tests pass; spotless:check fails |
| onde-cli | **FAIL** | 9 tests pass; spotless:check fails |
| onde-adapters | **PASS** (with caveat) | builds when sdk-java is forced into M2 with `-Dspotless.check.skip=true` |

**The single root cause for both failures: Remediation 1 v3's
import-rewrite (`io.onde.core.*` → `io.onde.protocol.*`,
`io.onde.server.*` → `io.onde.store.*`) moved imports across the
alphabetical sort boundary that google-java-format enforces. Spotless
flags the unsorted result.**

`onde-sdk-java` violations (all touched by commit `e8025ae` "Switch
to onde-protocol (audit D2-CRIT-1)"):

```
src/main/java/io/onde/sdk/producer/EventProducer.java
src/main/java/io/onde/sdk/lifecycle/LifecycleApiImpl.java
src/main/java/io/onde/sdk/compound/CompoundWriteBuilder.java
src/test/java/io/onde/sdk/aggregation/AggregationProducerProcessorTest.java
src/test/java/io/onde/sdk/causal/CausalContextTest.java
src/test/java/io/onde/sdk/compound/CompoundEventAcceptanceTest.java
src/test/java/io/onde/sdk/consumer/LifecycleAcceptanceTest.java
```

Representative diff (EventProducer.java, lines 2–11):

```
-import io.onde.store.producer.ProducerContext;
 import io.onde.protocol.event.EventHash;
 import io.onde.protocol.event.OndeEvent;
 import io.onde.protocol.producer.WriteResult;
 import io.onde.sdk.causal.CausalContext;
 import io.onde.sdk.lifecycle.LifecycleApi;
 import io.onde.sdk.lifecycle.LifecycleApiImpl;
+import io.onde.store.producer.ProducerContext;
```

`onde-cli` violations:

```
src/main/java/io/onde/cli/tag/TagCommand.java          ← from commit ffb34be (Remediation 1 v3)
src/main/java/io/onde/cli/migrate/MigrateCommand.java  ← pre-existing (May 02 D8/D12)
src/test/java/io/onde/cli/tag/TagCommandTest.java      ← from commit ffb34be (Remediation 1 v3)
```

`TagCommand.java` violation pattern (identical to sdk-java — imports
moved out of order by rename):

```
-import io.onde.store.crypto.KeyManager;
 import io.onde.protocol.event.EventHash;
-import io.onde.store.producer.ProducerContext;
 import io.onde.protocol.tag.OndeTag;
 import io.onde.protocol.tag.TagAlreadyExistsException;
+import io.onde.store.crypto.KeyManager;
+import io.onde.store.producer.ProducerContext;
```

`MigrateCommand.java` violations are a pre-existing Javadoc / line-wrap
issue (May 02 audit D8/D12), independent of the rename.

**Why the remediation reports missed this.** The Remediation 1 v3
report claims "All build standalone and tests pass". `mvn install
-DskipTests` in those repos succeeds *only* if spotless is also
skipped (or if the install phase short-circuits before the verify
phase that spotless attaches to). Tests run before spotless, so
"tests pass" is a true sub-statement that hid the post-test format
failure. `mvn -o clean verify` — the strict version of the standalone
test the audit prompt asks for — exposes both regressions
immediately.

**Remediation:** trivial — `mvn spotless:apply` in each repo, then
inspect and commit the import re-ordering. Fix is approximately
three minutes of human time per repo.

### Dimension 5: Code-Split Correctness

**Verdict: PASS.**

For onde-protocol:

- 27 source files + 5 .proto schemas. All in `io.onde.protocol.*`
  packages: `chain`, `codec`, `compound`, `compromise`, `crypto`,
  `event`, `lifecycle`, `producer`, `schema`, `tag`, `time`.
- All `.proto` files declare `package io.onde.protocol.<x>;` and
  `option java_package = "io.onde.protocol.<x>.proto";`. Verified
  across all five schemas.
- `HashComputer` correctly placed in `onde-protocol/chain/` per D14
  (canonical preimage = protocol contract).
- `OndeEvent`, `EventHash`, `KeyFingerprint`, `OndeEventCodec`,
  `CompoundEventCodec`, `HybridLogicalClock`, schema codecs all
  present.

For onde-store/store-server:

- 81 main + 13 test files. Packages: `io.onde.store.{cas, compromise,
  coordination, crypto, detection, health, merkle, migration,
  producer, read, replication, schema, segment, sharding, tag}` plus
  the top-level `io.onde.store` for entry points.
- Server-side crypto correctly placed in `io.onde.store.crypto`
  (`EventSigner`, `KeyManager`, `NodeIdentity`, `PassphraseProvider`,
  `WrongPassphraseException`) per D15.
- `ProducerContext` lives in `io.onde.store.producer` (the D20
  carry-over; protocol-side interface extraction is the planned
  follow-up).

For onde-verify:

- Apache 2.0 verification primitives in `io.onde.verify.*`:
  `MerkleTree`, `Verifier`, `chain.ChainVerifier`,
  `chain.ChainVerificationResult`, `crypto.SignatureVerifier`.
- 26 tests pass.

No file duplication observed; no surviving `io.onde.proof.*` or
`io.onde.core.*` references in any source file.

### Dimension 6: API Boundary Integrity

**Verdict: WARN** (no regression, but May 02 D3-MIN-1 still open).

`onde-protocol` public surface (21 types):

```
chain.HashComputer
codec.OndeEventCodec
compound.CompoundEventCodec
compromise.{KeyCompromiseEventCodec, KeyCompromiseProducerId,
            UnauthorizedReporterException}
crypto.KeyFingerprint
event.{EventHash, OndeEvent}
lifecycle.LifecycleProducerId
producer.{FsyncMode, ReplicationException, WriteResult}
schema.{SchemaEventCodec, SchemaEvolutionException,
        SchemaEvolutionValidator, SchemaProducerId}
tag.{TagAlreadyExistsException, TagEventCodec, TagName, TagProducerId}
time.HybridLogicalClock
```

Plus value-bearing record types `OndeTag`, `SchemaHandle`,
`SubEventReference`, `KeyCompromiseDeclaration`, `KeyCompromiseWarning`
present as concrete classes.

`onde-verify` public surface (5 types): `MerkleTree`, `Verifier`,
`chain.ChainVerifier`, `chain.ChainVerificationResult`,
`crypto.SignatureVerifier`. No server types (gRPC, RocksDB, Chronicle)
present. `OWP_SPECIFICATION.md` (771 lines, version 1.0.0) is in
place, unblocking week 5.

`onde-store/store-server` exposes 67 public types in
`io.onde.store.{cas,compromise,coordination,crypto,detection,health,
merkle,migration,producer,read,replication,schema,segment,sharding,
tag}` plus 7 top-level types (`OndeNodeMain`, `OndeNodeServer`,
`BackupNodeServer`, etc.). **No `internal/` package convention has
been introduced.** This was finding D3-MIN-1 in the May 02 audit and
is still tagged "track for when surface stabilises".

**D6 findings:**

6. **D6-FINDING-1 (track, carry-over from May 02 D3-MIN-1) —
   onde-store has no `internal/` package boundary.** All 67 public
   types are equally public. RocksDB column-family layout, Chronicle
   queue internals, and etcd coordination details should not be part
   of the contract that downstream Java code can compile against.
   **Severity:** minor; introduce convention before week 7's gRPC
   contract crystallises.

### Dimension 7: Spec Alignment

**Verdict: WARN.** Per D19 the autonomous run did not rewrite the
`.docx` (mechanical OOXML rewrites are fragile) — the rename was
deferred to the user.

Search of `onde_technical_spec_v2.3.docx` (text extracted via
`unzip -p ... word/document.xml | sed 's/<[^>]*>//g'`):

```
Module name      Mentions
"Onde Witness"   41
"Onde Store"     20
"Onde Verify"     8
"Onde Contracts"  3
"Onde Connect"    3
"Onde Protocol"   0   ← never appears
"Onde Core"       0   ← correctly removed
"onde-server"     1   (lower-case)
"Onde server"     2   (mixed case)
```

The Module-to-Repository Mapping appendix states (verbatim):

```
• Onde Store · onde · BUSL · v1
• Onde Verify · onde-verify · Apache 2.0 · v1
• Onde Witness · onde-witness · Apache 2.0 · post-v1
• Onde Connect · onde-connect · Apache 2.0 · v1
• Onde Contracts · onde-contracts · TBD · v1
• onde-sdk-java · onde-sdk-java · Apache 2.0 · v1
• onde-cli · onde-cli · Apache 2.0 · v1
```

Drifts:

7. **D7-FINDING-1 (WARN, deferred per D19) — spec has no "Onde
   Protocol" module.** The protocol layer is not named in the spec;
   the post-publication clarification SPEC_DECISIONS.md D19 promised
   was supposed to land in `spec-v2.3-changelog.md`. The changelog file
   (`docs/audits/spec-v2.3-changelog.md`) does NOT mention the
   Protocol rename — it was written for the v2.2 → v2.3 build, before
   the remediation. Net: spec drift is documented in
   SPEC_DECISIONS.md only, not in any spec-adjacent doc the reader
   would naturally find. **Severity:** WARN; not blocking week 5 per
   the prompt's own rules.

8. **D7-FINDING-2 (WARN) — Module-to-Repository Mapping lists Onde
   Store's repo as `onde`, not `onde-store`.** The repo was extracted
   in Remediation 1 v3.

9. **D7-FINDING-3 (WARN) — Module-to-Repository Mapping lists
   Witness, Connect as Apache 2.0 and Contracts as TBD.** All three
   are now BUSL 1.1 per D21.

10. **D7-FINDING-4 (track) — Two stray "Onde server" / "onde-server"
    occurrences in spec body.** Need find-and-replace alongside the
    larger spec rewrite.

Spec drift is not blocking week 5 per the audit prompt, but it should
be folded into the next spec revision (v2.4 or in-place v2.3 update).

### Dimension 8: License File Consistency

**Verdict: FAIL** (mismatch between LICENSE files and pom in
`onde-witness` and `onde-connect`; three commercial repos have no
LICENSE file at all).

| Repo | LICENSE file present | LICENSE content (first paragraph) | pom `<licenses>` | Match? |
|---|---|---|---|---|
| onde | `LICENSE` (1.7 KB, custom dual) | CC-BY-4.0 (prose) + Apache 2.0 (code) | BUSL 1.1 (with "historical commits" note) | mismatch (D1-FINDING-1) |
| onde-protocol | `LICENSE.txt` (11.4 KB) | Apache License Version 2.0 | Apache 2.0 | ✓ |
| onde-verify | `LICENSE` (11.4 KB) | Apache License Version 2.0 | Apache 2.0 | ✓ |
| onde-store | **MISSING** | — | BUSL 1.1 | deferred per D23 |
| onde-witness | `LICENSE` (11.4 KB) | **Apache License Version 2.0** | BUSL 1.1 | **mismatch — file is Apache, pom is BUSL** |
| onde-connect | `LICENSE.txt` (11.4 KB) | **Apache License Version 2.0** | BUSL 1.1 | **mismatch — file is Apache, pom is BUSL** |
| onde-contracts | **MISSING** | — | BUSL 1.1 | deferred per D23 |
| onde-adapters | **MISSING** | — | BUSL 1.1 | deferred per D23 |
| onde-sdk-java | `LICENSE.txt` (11.4 KB) | Apache License Version 2.0 | Apache 2.0 | ✓ |
| onde-cli | `LICENSE` (11.4 KB) | Apache License Version 2.0 | Apache 2.0 | ✓ |

**D8 findings:**

11. **D8-FINDING-1 (CRITICAL — new) — `onde-witness/LICENSE` and
    `onde-connect/LICENSE.txt` declare Apache 2.0 but their poms
    declare BUSL 1.1.** Recipients of the source tree see two
    contradictory license claims in the same repo. The LICENSE file
    at the root traditionally takes precedence — so under strict
    legal reading these repos are still Apache 2.0 *despite* the pom
    metadata. Remediation 2 v3 changed the pom but did not delete or
    replace the inherited Apache 2.0 LICENSE files (a side effect of
    D23's "defer LICENSE.txt drafting"). **Must-fix before week 5 if
    these repos are ever shared externally**; the pom alone is not a
    license declaration. Cheapest fix: delete the stale Apache 2.0
    file in each (and rely on the pom + README until BUSL boilerplate
    is filled per D23). Better fix: write the BUSL 1.1 LICENSE.txt
    now with the parameters from D21 ("Change Date: 4 years from
    publication; Change License: Apache 2.0; Additional Use Grant:
    production use except hosted/embedded competition with Onde").

12. **D8-FINDING-2 (track per D23) — three commercial repos have no
    LICENSE file at all.** `onde-store`, `onde-contracts`,
    `onde-adapters`. Pom declares BUSL 1.1, README points to LICENSE,
    file does not exist. Same deferral as D8-FINDING-1; same fix
    applies. Week 5 can proceed without these because the repos are
    not yet published; week 7 (Connect launch) and beyond need them
    actually present.

### Dimension 9: Status Flag Consistency

**Verdict: PASS.**

Every README opens with a `## Status` section that names a launch
phase and a license. Spot-check matches the licensing strategy
codified in D21:

| Repo | Status text | License flag |
|---|---|---|
| onde | "Documentation repository. CC-BY-4.0 (prose) + Apache 2.0 (code samples)…" | ✓ |
| onde-protocol | "v1 launch. Apache 2.0 licensed." | ✓ |
| onde-verify | "v1 launch. Apache 2.0 licensed — verifiability must be universal." | ✓ |
| onde-store | "v1 launch. Commercial — BUSL 1.1 licensed (LICENSE.txt to be added during publication)." | ✓ |
| onde-witness | "Post-v1 roadmap (commercial). Reserved repository name…" | ✓ |
| onde-connect | "v1 launch (week 7 work). Commercial — BUSL 1.1 licensed." | ✓ |
| onde-contracts | "v1 launch (week 6 work). Commercial — BUSL 1.1 licensed." (with note about possible post-v1 move) | ✓ |
| onde-adapters | "Post-v1 parking. Commercial — BUSL 1.1 licensed." | ✓ |
| onde-sdk-java | "v1 launch. Apache 2.0 (open). Java SDK." | ✓ |
| onde-cli | "v1 launch. Apache 2.0 (open). Operator CLI." | ✓ |

### Dimension 10: Documentation Cross-References

**Verdict: PASS.**

- `~/projects/INVENTORY.md` — present, sections for the proof split
  (original) plus three remediation summaries (Remediations 1, 2, 3).
- `~/projects/MIGRATION_INVENTORY.md` — present, file-by-file
  destination table for the protocol/store extraction.
- `~/projects/SPEC_DECISIONS.md` — present, decisions D1–D24
  spanning the proof split through Remediation 3.
- `~/projects/MODULES.md` — present (high-level module overview).
- `~/projects/onde/docs/audits/modular-alignment-audit-20260502.{md,json}`
  — present, with appended "Remediation Status" section ticking off
  every CRIT/MIN finding.
- `~/projects/onde/ARCHITECTURE.md` — present, dated 2026-05-02.
- `~/projects/onde-verify/OWP_SPECIFICATION.md` — present (771 lines,
  version 1.0.0). This unblocks the May 02 audit's D5-DEFERRED.

The May 02 audit's `Remediation Status` block lists every finding
with disposition (RESOLVED / RESOLVED in Rem N v3) — this audit's
"Comparison to Pre-Remediation State" table cross-checks each with
present-day evidence and concurs.

### Dimension 11: Git State Hygiene

**Verdict: PASS.**

Per-repo `git status --short` results: all clean except for stale
`.idea/` (IDE metadata) directory in `onde-connect`, which is
gitignored content carried from the pre-repositioning snapshot. No
uncommitted code changes anywhere.

| Repo | HEAD commit | Working tree | Notes |
|---|---|---|---|
| onde | b408214 "Onde meta-repo: dual-license LICENSE…" | clean | |
| onde-protocol | 8603404 "Initial Apache 2.0 protocol layer" | clean | fresh-init history per D17 |
| onde-store | 3dea1ee "Initial BUSL 1.1 store server" | clean | fresh-init history per D17 |
| onde-verify | 7e51f0b "Switch to onde-protocol; absorb ChainVerifier + SignatureVerifier" | clean | |
| onde-witness | 4ee998f "Apply BUSL 1.1 license per module licensing strategy" | clean | |
| onde-connect | 4fe2ba7 "Reposition to cross-org protocol per spec v2.3 (audit D7-CRIT-1)" | clean | tag `pre-repositioning-2026-05-02` carries the old content (D22) |
| onde-contracts | 30ce8c0 "Bootstrap onde-contracts as v1 launch BUSL 1.1 placeholder" | clean | |
| onde-adapters | 8588bc7 "Initial repo — receive adapter framework from onde-connect" | clean | |
| onde-sdk-java | 5058434 "Add v1 launch + Apache 2.0 marker to Status section" | clean | |
| onde-cli | 9696c7f "Add Status section with explicit license" | clean | |

Commits trace back to the audit findings in their messages
(`audit D2-CRIT-1`, `audit D7-CRIT-1`, `audit D1-CRIT-2`). Nothing
is sitting locally and unpushed beyond the remediation work itself
— per D5 / D17 / D18 the remediation explicitly did not push.

### Dimension 12: Build Matrix

**Verdict: FAIL** (same root cause as Dimension 4: spotless
violations in sdk-java and cli).

`mvn -o clean verify` per repo:

| Repo | Result |
|---|---|
| onde-protocol | **PASS** (71 tests) |
| onde-verify | **PASS** (26 tests) |
| onde-store | **PASS** (244 tests) |
| onde-witness | **PASS** (placeholder) |
| onde-connect | **PASS** (3 placeholder modules) |
| onde-contracts | **PASS** (3 placeholder modules) |
| onde-adapters | **PASS** (4 modules — depends on sdk-java being installed; sdk-java install requires `-Dspotless.check.skip=true`) |
| onde-sdk-java | **FAIL** — 27 tests pass, then spotless:check fails on 7 files |
| onde-cli | **FAIL** — 9 tests pass, then spotless:check fails on 3 files (2 remediation-induced, 1 pre-existing) |

For the failure classification:

(a) Caused by remediation: 2 files in onde-cli, 7 files in onde-sdk-java
    (commits `e8025ae`, `ffb34be`).
(b) Pre-existing: 1 file in onde-cli (`MigrateCommand.java`,
    May 02 audit D8/D12).
(c) Configuration drift: none.

---

## New Findings (introduced by remediation)

The May 02 audit had only 4 critical findings + ~7 track-and-fix.
Remediation resolved all of them but added two new criticals:

**N1. Spotless format violations from import re-ordering
(Dimension 4 / Dimension 12).** Remediation 1 v3 mechanically
rewrote `io.onde.core.*` → `io.onde.protocol.*` and
`io.onde.server.*` → `io.onde.store.*` without re-running
google-java-format. Imports referencing `io.onde.store.*` now sit
between `io.onde.protocol.*` and `io.onde.sdk.*` lines that should
appear ahead of them alphabetically. Affected files:

- `onde-sdk-java/src/main/java/io/onde/sdk/producer/EventProducer.java`
- `onde-sdk-java/src/main/java/io/onde/sdk/lifecycle/LifecycleApiImpl.java`
- `onde-sdk-java/src/main/java/io/onde/sdk/compound/CompoundWriteBuilder.java`
- `onde-sdk-java/src/test/java/io/onde/sdk/aggregation/AggregationProducerProcessorTest.java`
- `onde-sdk-java/src/test/java/io/onde/sdk/causal/CausalContextTest.java`
- `onde-sdk-java/src/test/java/io/onde/sdk/compound/CompoundEventAcceptanceTest.java`
- `onde-sdk-java/src/test/java/io/onde/sdk/consumer/LifecycleAcceptanceTest.java`
- `onde-cli/src/main/java/io/onde/cli/tag/TagCommand.java`
- `onde-cli/src/test/java/io/onde/cli/tag/TagCommandTest.java`

**Fix:** `cd <repo> && mvn spotless:apply` then commit. Approximately
3 minutes per repo. Verify-step pipelines in CI will be green again
once committed.

**N2. License file / pom inconsistency in onde-witness and
onde-connect (Dimension 8).** Remediation 2 v3 switched both repos'
pom `<licenses>` declaration from Apache 2.0 to BUSL 1.1, but did
not touch the existing `LICENSE` / `LICENSE.txt` files (which still
contain the standard Apache 2.0 text). The repos now make two
contradictory license claims simultaneously. Per SPEC_DECISIONS.md
D23 the BUSL boilerplate fill-in was deferred to a separate user
commit, but the *deletion or replacement* of the stale Apache 2.0
file should have happened in Remediation 2 to avoid the contradiction.

**Fix options:**

- (a) Delete the stale Apache 2.0 files and add a placeholder
  LICENSE.txt with "BUSL 1.1 — see pom for declaration; full text
  pending publication" until D23 is done.
- (b) Write the full BUSL 1.1 LICENSE.txt with the D21 parameters
  (Change Date 4 years from each repo's first publication, Change
  License Apache 2.0, Additional Use Grant the standard
  anti-competition clause). This also resolves D8-FINDING-2 for
  onde-store / onde-adapters / onde-contracts.

(b) is the cleaner fix; (a) is acceptable triage if the user wants
to review boilerplate text in a separate sitting.

---

## Critical Findings (must-fix before week 5)

1. **N1 — Spotless format violations in onde-sdk-java + onde-cli.**
   Blocks `mvn install`, blocks any future CI publish step, breaks
   the audit prompt's "every repo must pass clean verify" criterion.
   Fix is `mvn spotless:apply`.

2. **N2 — License file mismatch in onde-witness + onde-connect.**
   These repos cannot be publicly shared until the LICENSE file
   matches the declared license. Inside the project this is just
   noise; outside it is a legal-liability vector. Fix in the same
   sitting as the broader BUSL LICENSE.txt drafting (D23).

(Both fixes are small. The remediation outcome is otherwise
structurally complete.)

---

## Track-and-Fix Findings

3. **D1-FINDING-1** — `onde/pom.xml` `<licenses>` block declares
   BUSL 1.1; should match the dual CC-BY-4.0 + Apache 2.0 surface
   licensing.

4. **D1-FINDING-2** — `onde/pom.xml`
   `<dependencyManagement>` still lists `onde-core`, `onde-server`,
   `onde-pulse` (lines 179–203) — modules that no longer exist.

5. **D2-FINDING-2** — `onde-sdk-java/pom.xml` cosmetic drift:
   property `<onde-core.version>`, description text, multiple inline
   comments still reference "onde-core BUSL". Build is correct, prose
   is wrong.

6. **D3-FINDING-1** — Three stale `io.onde.server.*` references in
   javadoc / `//` comments
   (`onde-store/store-server/.../CasStore.java:51`,
   `.../ProducerContext.java:237`,
   `onde-cli/src/main/proto/migration.proto:58`).

7. **D6-FINDING-1** — onde-store has no `internal/` package
   convention (May 02 D3-MIN-1 still open).

8. **D7-FINDING-1..3** — spec v2.3 drift: no "Onde Protocol" module
   named, "Onde Store" still mapped to repo `onde`,
   Witness/Connect/Contracts shown as Apache 2.0 / TBD when they're
   BUSL 1.1.

9. **D7-FINDING-4** — two stray "Onde server" / "onde-server"
   strings in spec body.

10. **D8-FINDING-2** — onde-store, onde-contracts, onde-adapters
    have no LICENSE file (deferred per D23). Same fix path as N2.

11. **D2-FINDING-1 / D20** — sdk-java + cli still depend on BUSL
    `store-server` for `ProducerContext` / `KeyManager`. Plan:
    extract `ProducerContext` interface to onde-protocol, push impl
    in onde-store. Tagged for follow-up remediation.

---

## Standalone-Operation Verification

(Dimension 4 expanded.)

| Module | Standalone build (mvn -o clean verify, only declared deps in M2) | Tests run | Verdict |
|---|---|---:|---|
| onde-protocol | builds + tests pass | 71 | PASS |
| onde-verify | builds + tests pass | 26 | PASS |
| onde-sdk-java | tests pass, then spotless:check fails on 7 files | 27 | **FAIL** |
| onde-cli | tests pass, then spotless:check fails on 3 files | 9 | **FAIL** |
| onde-store | builds + tests pass | 244 | PASS |
| onde-witness | builds (placeholder, no tests) | 0 | PASS |
| onde-connect | 3 placeholder modules build | 0 | PASS |
| onde-contracts | 3 placeholder modules build | 0 | PASS |
| onde-adapters | 4 modules build (requires sdk-java in M2 with spotless skipped) | 0 | PASS\* |

\* onde-adapters' standalone build is "PASS conditional on
onde-sdk-java being installable", which today requires
`-Dspotless.check.skip=true`. After N1 is fixed, the conditional
disappears.

---

## Recommendations

Prioritised:

1. **Run `mvn spotless:apply` in onde-sdk-java and onde-cli, commit
   the diff** ("Re-apply google-java-format after Remediation 1 v3
   import rewrite"). Fixes N1 entirely. ~10 minutes.

2. **Decide LICENSE file approach** (delete stale Apache 2.0 in
   witness/connect + write BUSL 1.1 LICENSE.txt with D21 parameters
   for the four BUSL-only repos that lack one). Fixes N2 + D8-FINDING-2.

3. **Schedule the spec rewrite** (D19 follow-up): rename "Onde Core"
   contexts to "Onde Protocol", update Module-to-Repository Mapping
   to `onde-store` repo, switch Witness/Connect/Contracts to BUSL.
   Capture a v2.4 build or in-place edit. Not blocking week 5; do
   before any external spec sharing.

4. **Schedule the `ProducerContext` interface extraction** (D20
   follow-up). Removes the last Apache → BUSL boundary breach.
   Estimated 2–4 hours of refactor. Should land before any
   third-party SDK port (a python-SDK rewrite would be much harder
   if the Java SDK still wraps store-server internals directly).

5. **Cosmetic cleanup pass** in `onde/pom.xml`,
   `onde-sdk-java/pom.xml`, and the three stale-comment files. Fix
   in the same commit when convenient. Not blocking anything.

---

## Methodology

- Pre-remediation reference:
  `~/projects/onde/docs/audits/modular-alignment-audit-20260502.md`
  (and matching .json).
- Remediation records:
  `~/projects/SPEC_DECISIONS.md` D13–D24,
  `~/projects/INVENTORY.md` Remediations 1–3,
  `~/projects/MIGRATION_INVENTORY.md`.
- Spec audited: `~/projects/onde/docs/onde_technical_spec_v2.3.docx`
  (text extracted via
  `unzip -p ... word/document.xml | sed 's/<[^>]*>//g'`).
- Repos audited: `onde, onde-protocol, onde-store, onde-verify,
  onde-witness, onde-connect, onde-contracts, onde-adapters,
  onde-sdk-java, onde-cli` — all under `~/projects/`.
- Tools: `mvn -o dependency:tree`, `mvn -o clean verify`,
  `mvn install -DskipTests`, `grep -rn`, `find`, `git status`,
  `git log --name-only`.
- Standalone-build cache: copied `~/.m2/repository` to
  `/tmp/audit-m2`, removed `io/onde` and `io/onde.adapters`
  subtrees, installed only `onde-protocol` and `onde-verify` as the
  foundational layer for each subsequent verify run. Strict offline
  mode (`-o`) used throughout.
- Date of audit: 2026-05-03 (Sun).
- Audit dimensions: 12 (D1–D12).
- No code or configuration was modified during the audit.

---

## Decision Points for Human

1. **N1 fix path.** Run `mvn spotless:apply` and commit, or hand-fix
   imports? Recommendation: run spotless. The plugin is the source of
   truth and will produce a deterministic diff.

2. **N2 fix path.** Either (a) replace stale Apache 2.0 LICENSE with
   placeholder + leave full BUSL drafting to D23, or (b) draft full
   BUSL 1.1 LICENSE.txt with D21 parameters now and resolve D8 +
   D8-FINDING-2 in one shot. Recommendation: (b) — the parameters are
   already documented in SPEC_DECISIONS.md D21.

3. **D7 spec-rewrite scope.** Single in-place edit to v2.3, or new
   v2.4 build that reflects the new module taxonomy plus the BUSL
   licensing? Either is defensible; v2.4 with a `spec-v2.4-changelog.md`
   is the more durable record.

4. **D20 carry-over urgency.** Refactor `ProducerContext` →
   interface in onde-protocol now, or after week 5 verifier work?
   Recommendation: after week 5 — the verify path doesn't need
   ProducerContext, so the refactor can wait until it is actually on
   the critical path (likely week 7 cross-org Connect work).

---

## Ready for Week 5?

**Final verdict: NO** — but the gap is small.

Blockers:

- **N1 (spotless violations)**: blocks `mvn install` and any future
  CI publish, which week 5 will rely on for cross-repo dependency
  resolution. ~10 minutes to fix.
- **N2 (LICENSE / pom mismatch)**: not strictly blocking week 5
  *internal* work, but it is sitting in the same fix-pass as the
  spotless work, and addressing both together is the cleanest path.

Once N1 is fixed and committed, the verdict flips to YES. N2 can be
tracked as a "before any external publication" gate without holding
back week 5 implementation. If treated that way, the verdict
becomes:

- **CONDITIONAL YES — proceed to week 5 after fixing N1; treat N2 as
  a soft gate before any external publication of onde-witness /
  onde-connect / onde-store / onde-contracts / onde-adapters.**

---

## Delta Audit (Option B + onde-adapters) — 2026-05-03

### Scope

This delta verifies only what changed since the main 2026-05-03
post-remediation audit (above) was completed:

1. **onde-adapters** — previously "DECISION DEPENDENT" (skip-or-create)
   in the audit prompt's expected-state matrix. The decision was made
   (keep onde-adapters as an active commercial repo). Verify state.
2. **Option B distribution decision** for onde-witness — must be
   recorded in `SPEC_DECISIONS.md` so week 6 work follows it.
3. **onde-witness placeholder compatibility** — confirm the current
   placeholder doesn't lock in choices that conflict with Option B.

The findings in the main audit body above are not re-audited. N1 and
N2 from the main audit remain open and are still the primary
blockers for "Ready for Week 5"; this delta is "Ready for Week 6
Option B implementation".

### Check 1 — onde-adapters

| Sub-check | Result | Evidence |
|---|---|---|
| 1.1 Repo exists with content | **PASS** | `~/projects/onde-adapters/` contains parent pom + `adapters-core`, `adapters-postgres-cdc`, `adapters-kafka-bridge`, `adapters-s3-sink`. Each module has Java source. Builds clean (`mvn -o verify` BUILD SUCCESS — already verified in main audit Dimension 4). |
| 1.2 License is BUSL 1.1 | **FAIL (deferred per D23)** | No `LICENSE.txt` or `LICENSE` file exists in `~/projects/onde-adapters/`. Pom declares BUSL 1.1; README points to LICENSE.txt that does not exist. Same situation as `onde-store` and `onde-contracts` — already documented as `D8-FINDING-2` in the main audit body and deferred to a separate user commit per `SPEC_DECISIONS.md` D23. Surface this here for completeness; not a new finding. |
| 1.3 Maven coordinates correct | **PASS** | Parent: `io.onde.adapters:onde-adapters-parent`. Modules: `io.onde.adapters:adapters-{core,kafka-bridge,postgres-cdc,s3-sink}`. The `io.onde.adapters` namespace is intentionally retained per `SPEC_DECISIONS.md` D24 (only onde-connect was normalised to `io.onde`). No surviving `io.onde.connect` references. |
| 1.4 Java packages renamed | **PASS** | `grep -rn "package io\.onde\.connect" ~/projects/onde-adapters/` returns zero matches. All 4 Java source files declare `io.onde.adapters.{core,kafka,postgres,s3}` packages. |
| 1.5 README Status section | **WARN** | README says "Post-v1 parking … in maintenance state — buildable but not actively developed." This conflicts with the new decision to keep onde-adapters as an *active* commercial repo (the trigger for this delta audit). The line "These adapters are Onde Witness building blocks. They will be activated when Onde Witness ships (currently planned for week 6 per the strategic review)" is partly correct but the "post-v1 parking" framing should be replaced with "v1 launch (week 6 work alongside Onde Witness)" or similar. |
| 1.6 SPI registration capability | **INFO** | No `META-INF/services` entries exist yet. Each adapter has a single skeleton class (`OndeConnector`, `KafkaBridgeConnector`, `PostgresCdcConnector`, `S3SinkConnector` — 27–29 lines each, no actual logic). The SPI contract (`EventSourceFactory`) will be defined in week 6 when Onde Witness lands; SPI registration files belong to that work. No premature commitment is in the way. |

**Adapter source-line totals:**

```
adapters-core/.../OndeConnector.java                 29 lines
adapters-postgres-cdc/.../PostgresCdcConnector.java  27 lines
adapters-kafka-bridge/.../KafkaBridgeConnector.java  27 lines
adapters-s3-sink/.../S3SinkConnector.java            29 lines
total                                               112 lines
```

Confirmed placeholder-level content; no `EventSourceFactory` or
witness-side SPI to wire up yet.

### Check 2 — SPEC_DECISIONS.md Option B entry

**Result: FAIL.**

`grep -ni 'Option B|distribution model|per-adapter Docker|adapter
flavor' ~/projects/SPEC_DECISIONS.md` returns one hit, but it is the
unrelated D3 "Phase 3 revised at human direction: Option A (delete
entirely)" / "Original autonomous decision. Option B (deprecation
marker README)" wording from the proof-split section — not a
distribution-model decision.

Decision IDs in current `SPEC_DECISIONS.md`: D1–D24 (continuous, no
gaps). No entry codifies:

- per-adapter Docker image distribution
- image naming pattern (e.g., `aryamind/onde-witness:0.1.0-kafka`)
- Maven profile mechanism per adapter flavor
- ServiceLoader SPI for adapter discovery
- MVP scope (kafka only)
- Why Option B over Option A (single-image with runtime selection)

Without this on the record, week 6 is at risk of choosing a
different distribution model and rebuilding. The fix is small: add
a `D25` (next free ID) entry. Recommended text is in the appendix
to this delta. **This is the only blocker introduced by this delta
audit.**

### Check 3 — onde-witness placeholder compatibility

| Sub-check | Result | Evidence |
|---|---|---|
| 3.1 Still placeholder | **PASS** | Single Java file: `src/main/java/io/onde/witness/WitnessGenerator.java`, 11 lines (an empty class skeleton). No real implementation present. |
| 3.2 No adapter submodules | **PASS** | `~/projects/onde-witness/` is a single-module repo (no `<modules>` block). No `witness-source-kafka/`, `witness-source-postgres-cdc/`, `witness-source-s3/` directories. The placeholder has not committed to any submodule shape that Option B would have to undo. |
| 3.3 No premature adapter deps | **PASS** | onde-witness pom declares only `io.onde:onde-verify` as an Onde dependency. Zero references to `io.onde.adapters:*` or `io.onde.connect:*`. Consistent with Option B's "adapter dependencies arrive via Maven profiles in week 6" plan. |

The placeholder is open-ended in exactly the way Option B needs.

### Check 4 — Cross-reference with previous audit

Previous audit verdict (above): **WARN — CONDITIONAL YES for week 5
after fixing N1; N2 a soft gate for external publication.**

Cross-checks:

- The previous audit treated onde-adapters as "expected to exist"
  and recorded a PASS on its existence + dependency tree. This delta
  confirms the same physical state with finer-grained checks. No
  state has regressed.
- N1 (spotless) and N2 (LICENSE / pom mismatch) are still open;
  this delta does not address them and they remain the week-5
  blockers from the main audit.
- onde-adapters' missing LICENSE file (Check 1.2 above) is the same
  finding as `D8-FINDING-2` in the main audit body — re-surfaced
  here as evidence, not a new claim.

**Combined verdict for week 5 readiness:** unchanged — CONDITIONAL
YES after fixing N1, N2 a soft gate.

**Combined verdict for week 6 (Option B Onde Witness work)
readiness:** **NO — pending the SPEC_DECISIONS.md D25 entry.**

### Findings

D25-FINDING-1 (CRITICAL for week 6, not week 5):
**Option B distribution decision not in SPEC_DECISIONS.md.** Recommended
fix: add the entry below as decision D25. ~5 minutes of typing.

DELTA-FINDING-1 (minor, advisory):
**onde-adapters/README.md Status reads "Post-v1 parking" but the
new decision is to treat onde-adapters as an active week-6 commercial
repo.** Single-paragraph rewrite once D25 is in place.

DELTA-FINDING-2 (carry-over from main audit D8-FINDING-2):
**onde-adapters has no LICENSE.txt.** Already tracked by the main
audit; will be addressed alongside `onde-store`, `onde-contracts`
when D23's BUSL boilerplate is filled.

### Recommended actions

1. Add `D25` entry to `~/projects/SPEC_DECISIONS.md` using the
   appendix text below. (Blocking.)
2. Update `~/projects/onde-adapters/README.md` "Status" section
   from "Post-v1 parking … in maintenance state" to a v1-launch
   framing aligned with D25. (Non-blocking, but should land in the
   same commit as D25 for coherence.)
3. When D23 is unblocked (BUSL boilerplate sitting), add
   LICENSE.txt to onde-adapters in the same pass as onde-store,
   onde-witness, onde-connect, onde-contracts.

### Ready for Week 6 Option B implementation?

**NO — pending the single SPEC_DECISIONS.md D25 addition.**

Once D25 lands, the answer is **YES**: onde-adapters is structurally
in place (right groupId, right packages, builds clean, content is
the right shape), and onde-witness is a clean placeholder that
imposes no constraints contrary to Option B.

### Appendix — Recommended SPEC_DECISIONS.md D25 text

```markdown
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

**Build mechanism:**

- onde-witness parent pom defines a profile per adapter flavor
  (`-Padapter-kafka`, `-Padapter-postgres-cdc`, `-Padapter-s3-sink`).
- `witness-server` pom uses `${adapter.artifactId}` so the active
  profile selects exactly one `io.onde.adapters:adapters-*`
  dependency at build time.
- A single parameterised `Dockerfile` with `ARG ADAPTER_FLAVOR`
  produces all images from one source.
- `ServiceLoader` (`META-INF/services/io.onde.witness.spi.EventSourceFactory`)
  performs runtime adapter discovery — each image contains exactly
  one factory implementation.

**MVP scope:** only the `kafka` flavor builds and ships in v1
launch. Other flavor profiles are defined but not built; they
activate as customer demand materialises post-MVP.

**Why Option B over Option A (single image with runtime
adapter selection):**

- Smaller, more auditable images per adapter (compliance review
  benefit — security teams approve one binary, not a multiplexer).
- Cleaner per-image dependency trees (kafka image doesn't pull
  Debezium / S3 SDK / etc.).
- Independent adapter release cadence becomes possible without
  forcing a witness-server bump.
- Per-flavor pricing flexibility once we offer commercial Witness.

**Operational cost:** each release builds N Docker images instead
of one. CI matrix handles this. Per-flavor release notes required.
For MVP with one flavor, cost is minimal; the cost grows linearly
as flavors are added post-MVP.

**Where the code lives:**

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

**Implication for onde-adapters status:** confirmed active v1
commercial repo (week 6 work alongside Onde Witness), not the
"post-v1 parking" framing the README still carries. README to be
updated alongside this decision entry.
```


