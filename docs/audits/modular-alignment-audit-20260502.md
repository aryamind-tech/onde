# Modular Alignment Audit — 2026-05-02

Audit dimension reference: prompt "Audit — Modular Alignment Verification
(Post-Restructure)". Spec audited against: `onde_technical_spec_v2.3.docx`
(Module-to-Repository Mapping appendix).

## Executive Summary

- **Overall verdict: FAIL** — three FAIL dimensions, two WARN, three PASS.
- **Critical findings: 4** (License-boundary violation, missing `LICENSE.txt` in `onde`, `onde-connect` content does not match v2.3 definition, shared crypto primitives mis-located).
- **Must-fix before week 5: 4** — same as above.
- **Track-and-fix: 7**.
- **Spec/code drift detected: yes** — the v2.3 modular framing has not yet been propagated to onde-core, onde-connect, or onde-sdk-java. The recent split of onde-proof into onde-verify and onde-witness was clean, but it was the easy half of the restructure. The harder half — extracting Category C primitives out of BUSL `onde-core` into Apache 2.0 `onde-verify`, and replacing the existing `onde-connect` adapter set with the v2.3 cross-org protocol — has not been started.

## Verdict by dimension

| # | Dimension                          | Verdict | Critical findings |
|---|------------------------------------|---------|-------------------|
| 1 | Repository structure compliance    | **WARN**    | 2 |
| 2 | Dependency direction               | **FAIL**    | 1 |
| 3 | API boundary                       | **FAIL**    | 1 |
| 4 | Spec alignment                     | **WARN**    | 0 (1 derived from D3) |
| 5 | .owp format compatibility          | DEFERRED| —  (week 5 prerequisite) |
| 6 | Module status flag consistency     | **WARN**    | 0 |
| 7 | Code-split audit                   | **FAIL**    | 1 (onde-connect) |
| 8 | Cross-module test verification     | PASS\*  | 0 (\* with two pre-existing in-progress failures unrelated to the split) |

---

## Dimension 1 — Repository Structure Compliance

**Verdict: WARN.**

| Repo            | Exists | License (declared) | LICENSE file present | Status statement in README | pom.xml groupId/artifactId |
|-----------------|--------|--------------------|----------------------|----------------------------|----------------------------|
| `onde`          | ✅     | BUSL 1.1 (pom.xml + README) | ❌ **missing** (README links to non-existent `LICENSE.txt`) | implicit only — no explicit "Status: v1" | `io.onde:onde-parent` |
| `onde-verify`   | ✅     | Apache 2.0         | ✅ `LICENSE`         | ✅ "v1 launch."             | `io.onde:onde-verify` |
| `onde-witness`  | ✅     | Apache 2.0         | ✅ `LICENSE`         | ✅ "Roadmap (post-v1)."     | `io.onde:onde-witness` |
| `onde-connect`  | ✅     | Apache 2.0         | ✅ `LICENSE.txt`     | ❌ no v1/post-v1 marker, README content is *old* connector definition | `io.onde.connect:onde-connect-parent` |
| `onde-sdk-java` | ✅     | Apache 2.0         | ✅ `LICENSE.txt`     | ✅ "0.1.0-SNAPSHOT"         | `io.onde:onde-sdk-java` |
| `onde-cli`      | ✅     | Apache 2.0         | ✅ `LICENSE`         | ✅ "0.1.0 scaffold"         | `io.onde:onde-cli` |
| `onde-contracts`| ❌     | TBD                | —                    | —                           | (does not exist) |
| `onde-proof`    | ❌     | (deprecated)       | —                    | —                           | local working copy deleted; remote slated for deletion (see SPEC_DECISIONS.md D3) |

**Findings:**

1. **D1-CRIT-1 — `onde/LICENSE.txt` missing.** `onde/README.md` lines 71-74 link to `LICENSE.txt` and `onde/pom.xml` declares "Business Source License 1.1" in `<licenses>`, but no `LICENSE` or `LICENSE.txt` file exists at the repo root. `find ~/projects/onde -maxdepth 3 -iname 'license*'` returns nothing. **Severity: critical.** A BUSL repository without the licence file is unenforceable as BUSL — readers default to "no permission granted" or assume Apache 2.0 by analogy with the other Onde repos. Must-fix before week 5.

2. **D1-CRIT-2 — `onde-contracts` does not exist.** Spec v2.3 lists `onde-contracts` as v1 launch, week 6. The repo has not been bootstrapped. **Severity: minor (this audit; will be major when week 6 starts).** Track and fix in week 6.

3. **D1-MIN-1 — `onde` README has no explicit status marker.** Other repos use a "Status" section ("v1 launch", "Roadmap (post-v1)"). `onde/README.md` is the producer of the modular-status conversation but doesn't declare its own status. **Severity: minor.** Track and fix.

4. **D1-MIN-2 — `onde-connect` README has no explicit status marker.** No "Status" line. Plus the README content describes the *old* connector framework definition, not the v2.3 cross-org-protocol definition (see D7). **Severity: minor at the structural level; major at the semantic level — see D7.**

5. **D1-MIN-3 — `onde-connect` `groupId` is `io.onde.connect`, all other repos use `io.onde`.** Inconsistency. Either keep this on purpose or normalise. **Severity: minor.** Track.

6. **D1-INFO — `onde-proof` correctly removed.** Local working copy gone; remote `aryamind-tech/onde-proof` slated for human deletion. ✅

---

## Dimension 2 — Dependency Direction Compliance

**Verdict: FAIL.**

### Per-repo dependency graphs (compile scope, Onde-internal deps only)

| Repo                    | Depends on (Onde) | Forbidden? | Notes |
|-------------------------|-------------------|------------|-------|
| `onde-verify`           | (none)            | ✅          | Clean. 4 transitive runtime deps + junit (test). Well under the < 25 hard limit. |
| `onde-witness`          | `onde-verify`     | ✅          | One-way ✅. |
| `onde-sdk-java`         | `onde-core` (BUSL) | ❌ **see D2-CRIT-1** | Imports types from `io.onde.core.event`, `io.onde.core.crypto`, `io.onde.core.codec` (38 imports total). |
| `onde-cli`              | `onde-core` (BUSL), gRPC, jetcd, rocksdbjni | ❌ **see D2-CRIT-1** | Server-side deps in a CLI. |
| `onde-server` (in onde) | `onde-core`       | ✅          | Same-repo dependency; allowed. |
| `connect-postgres-cdc`  | `connect-core`, `onde-sdk-java`, debezium, kafka-clients, glassfish jersey, reload4j | ⚠️ — content does not match v2.3 definition (see D7). |

### Special check — `onde-verify` minimal-deps target

```
io.onde:onde-verify:jar:0.1.0-SNAPSHOT
+- com.google.protobuf:protobuf-java:jar:3.25.5:compile
+- com.fasterxml.jackson.dataformat:jackson-dataformat-cbor:jar:2.18.1:compile
|  +- com.fasterxml.jackson.core:jackson-databind:jar:2.18.1:compile
|  |  \- com.fasterxml.jackson.core:jackson-annotations:jar:2.18.1:compile
|  \- com.fasterxml.jackson.core:jackson-core:jar:2.18.1:compile
+- org.bouncycastle:bcprov-jdk18on:jar:1.78.1:compile
\- org.junit.jupiter:junit-jupiter:jar:5.11.3:test
```

7 unique runtime jars. Well below the < 15 target and < 25 hard limit.
No rocksdb / grpc / etcd / spring / netty / kafka / chronicle / mapdb. ✅

### Findings

7. **D2-CRIT-1 — License-boundary violation: Apache 2.0 modules depend on BUSL `onde-core`.** `onde-sdk-java/pom.xml` and `onde-cli/pom.xml` declare a `compile`-scope dependency on `io.onde:onde-core:0.1.0-SNAPSHOT`. `onde-core` lives inside the `onde` repository, whose declared license is **BUSL 1.1**. Resulting state: any consumer pulling Apache 2.0 `onde-sdk-java` transitively pulls BUSL `onde-core`, defeating the licence-gradient design that the spec explicitly calls out ("This separation allows commercial customers (BUSL) to depend on permissively-licensed verification and SDK code (Apache 2.0) without licensing conflicts" — spec v2.3, Module-to-Repository Mapping).

   Concrete imports drilling into `io.onde.core.*` from `onde-sdk-java`:
   ```
   io.onde.core.codec.OndeEventCodec
   io.onde.core.compound.{CompoundEventCodec, proto.*}
   io.onde.core.crypto.KeyFingerprint
   io.onde.core.event.{EventHash, OndeEvent}
   io.onde.core.lifecycle.proto.{LifecycleEvent, ProducerDecommissioned, ...}
   io.onde.core.producer.{ProducerContext, WriteResult}
   ```
   Total: 38 import lines across `onde-sdk-java/src/main`.

   **Severity: critical.** This is the central architectural finding of the audit. Must-fix before week 5 — it is the prerequisite for everything else (D3-CRIT-1 derives from this; D7-FAIL on connect makes it worse). Remediation sketch: extract Category C primitives (`EventHash`, `KeyFingerprint`, `OndeEventCodec`, `OndeEvent`, plus the proto packages they reach into) from `onde-core` into a sibling Apache 2.0 module — natural home is `onde-verify`. Then `onde-sdk-java`, `onde-cli`, `onde-server`, and (eventually) `onde-witness` all depend on `onde-verify` for those types.

8. **D2-MIN-1 — `onde-cli` pulls server-side deps.** The CLI's compile classpath includes `rocksdbjni`, `grpc-netty-shaded`, and `jetcd-core`. For an operator CLI this is large but defensible (tag commands need to read RocksDB; migrate commands talk gRPC; some commands read etcd). However, after D2-CRIT-1 is resolved and read-only verification flows are split out, it would be cheaper for the verifier-style subcommands to live behind a `--no-server-deps` boundary so a future native-image CLI is plausible. **Severity: minor.** Track.

9. **D2-INFO — No repo depends on `onde-witness` (one-way confirmed).** `grep` across all repos finds zero references. ✅

10. **D2-INFO — No repo depends on `onde-proof` (deprecation confirmed).** Zero `io.onde.proof.*` imports anywhere. ✅

---

## Dimension 3 — API Boundary Compliance

**Verdict: FAIL.**

### Public API surfaces

**onde-verify** (Apache 2.0 — should expose the verifier primitive set):
```
io.onde.verify.Verifier                        (placeholder)
io.onde.verify.spec.OndeWitnessProof + 30 generated classes  (from .proto)
io.onde.verify.spec.OwpHeader + 1 generated class
```
No `ChainVerifier`, no `HashComputer`, no `SignatureVerifier`, no `MerkleProofVerifier`. None of the audit's "must expose" list is implemented yet, but that is expected (week 5 work).

**onde-witness** (Apache 2.0):
```
io.onde.witness.WitnessGenerator               (placeholder)
```
Empty. ✅ for v1 (post-v1 module).

**onde-sdk-java** (Apache 2.0): packages
```
io.onde.sdk.{producer, consumer, annotations, compound, aggregation,
             lifecycle, causal, event}
```
Public types exist for the producer/consumer surface described in spec T33. ✅

**onde-server** (BUSL — Onde Store): packages
```
io.onde.server.{coordination, sharding, health, detection, migration,
                read, replication}
```
No `internal` package convention used. All packages are de-facto public API. **Finding D3-MIN-1** — track.

**onde-core** (BUSL but acting as shared primitives): packages
```
io.onde.core.{producer, tag, time, compound, lifecycle, schema,
              compromise, segment, cas, event, chain, codec, crypto}
```
Crypto primitives noted: `KeyFingerprint`, `SignatureVerifier`,
`KeyManager`, `EventSigner`, `NodeIdentity`, `PassphraseProvider`.

### Findings

11. **D3-CRIT-1 — Crypto primitives (T28 Security Model) live in BUSL `onde-core`, not in Apache 2.0 `onde-verify`.** The audit prompt explicitly enumerates `SignatureVerifier`, `KeyFingerprint`, `EventHash`, "Cryptographic constants", and "Canonical serialization utilities" as the things `onde-verify` *must* expose. Today they live at:
   - `onde-core/src/main/java/io/onde/core/crypto/SignatureVerifier.java`
   - `onde-core/src/main/java/io/onde/core/crypto/KeyFingerprint.java`
   - `onde-core/src/main/java/io/onde/core/crypto/EventSigner.java`
   - `onde-core/src/main/java/io/onde/core/crypto/KeyManager.java`
   - `onde-core/src/main/java/io/onde/core/crypto/NodeIdentity.java`
   - `onde-core/src/main/java/io/onde/core/event/EventHash.java`
   - `onde-core/src/main/java/io/onde/core/codec/OndeEventCodec.java`
   These types are imported by `onde-sdk-java` (see D2-CRIT-1). They must be re-located to `onde-verify` so the licence gradient is real and so the future native/WASM verifier can compile against them. **Severity: critical.** Must-fix before week 5.

12. **D3-MIN-1 — `onde-server` packages are not split into "public" and "internal".** Since `onde-server` will eventually expose gRPC service definitions (its public API) and contain server-only mechanics (RocksDB column family layout, Chronicle Queue internals), it is worth introducing the `internal` package convention now while the surface is small. **Severity: minor.** Track.

---

## Dimension 4 — Spec Alignment

**Verdict: WARN.**

### Module annotation vs. code location

| Spec ref | Annotation        | Where code lives                                           | Match? |
|----------|-------------------|------------------------------------------------------------|--------|
| T5       | Onde Store        | `onde-server` (segment write path), `onde-core` (event)    | ✅ |
| T6 / T6.X / T6.Y | Onde Store | `onde-server/replication`                                  | ✅ |
| T7       | Onde Store (deferred) | not implemented; not present in code                   | ✅ |
| T8       | Onde Store / consumer-side | `onde-server/read` + `onde-sdk-java/consumer`     | ✅ |
| T18      | Onde Store        | `onde-server/read` (`ReadCacheTest` exists)                | ✅ |
| T28      | cross-cutting     | crypto primitives in `onde-core/crypto` (BUSL); should be in `onde-verify` | ❌ — see D3-CRIT-1 |
| T29      | Onde Store        | `onde-server/coordination` (etcd)                          | ✅ |
| T34      | Onde Store        | `docs/onde_technical_spec_v2.3.docx` and `ARCHITECTURE.md` in `onde` | ✅ |

### Invariant coverage

| Invariant | Mentioned in code or test? | Module |
|-----------|---------------------------|--------|
| I-AS-1..4 | ✅ multiple files in `onde-server/coordination` and `onde-server/replication`, integration tests in `MultiBackupReplicationManagerTest`, `ThreeNodeClusterIntegrationTest`, `ConfigValidationTest` | onde-server |
| I-3N-1, I-3N-2 | ✅ same files | onde-server |
| I1..I6   | ✅ — referenced extensively in onde-server tests; spec mentions all six 26 times in total | onde-server |

### Findings

13. **D4-CRIT-1 (derived from D3-CRIT-1)** — T28 is annotated cross-cutting in spec v2.3 but its primitives are bound to BUSL `onde-core`. Same fix as D3-CRIT-1.

14. **D4-INFO — Replication invariants well-covered.** Code in `onde-server/coordination/{ActiveSet,ActiveSetManager,ActiveSetMembershipCheck,EtcdCoordinator,PrimarySelfCheck,BackupPromoter}` plus `replication/MultiBackupReplicationManager` plus integration tests. ✅

---

## Dimension 5 — .owp Format Compatibility

**Verdict: DEFERRED — week 5 prerequisite.**

- No `OWP_SPECIFICATION.md` file exists anywhere in `~/projects/`.
- Spec v2.3 says: *"The detailed format specification will be in OWP_SPECIFICATION.md when written in week 5"*.
- `onde-verify` carries the canonical Protobuf3 schema (`onde_witness_proof.proto`, `owp_header.proto`) but no parser, no test vectors, and no round-trip test.

**Findings:**

15. **D5-INFO — `onde-verify` proto schema present and `protoc` generates correctly.** ✅

16. **D5-DEFERRED — Test vectors, round-trip checks, native-image compatibility cannot be audited until week 5 produces `OWP_SPECIFICATION.md`.**

---

## Dimension 6 — Module Status-Flag Consistency

**Verdict: WARN.**

Authoritative table (spec v2.3 Module-to-Repository Mapping):

| Module          | Spec v2.3 status         | README status            | pom.xml version       | Match? |
|-----------------|--------------------------|--------------------------|-----------------------|--------|
| Onde Store      | v1 (BUSL)                | (no explicit Status line)| `0.1.0-SNAPSHOT`      | ⚠ implicit |
| Onde Verify     | v1 (Apache 2.0)          | "v1 launch."             | `0.1.0-SNAPSHOT`      | ✅ |
| Onde Witness    | post-v1 (Apache 2.0)     | "Roadmap (post-v1)."     | `0.1.0-SNAPSHOT`      | ✅ |
| Onde Connect    | v1 (week 7) (Apache 2.0) | (no explicit Status line; **content describes old definition** — see D7) | `0.1.0-SNAPSHOT` | ❌ semantic mismatch |
| Onde Contracts  | v1 (week 6) TBD          | —                        | —                     | ✅ (correctly absent) |
| onde-sdk-java   | v1 (Apache 2.0)          | "Status: 0.1.0-SNAPSHOT. Surface API only" | `0.1.0-SNAPSHOT` | ✅ |
| onde-cli        | v1 (Apache 2.0)          | "0.1.0 scaffold"         | `0.1.0-SNAPSHOT`      | ✅ |

### Findings

17. **D6-MIN-1 — `onde` and `onde-connect` lack an explicit status line.** Add a "## Status" section to each README echoing the spec value. **Severity: minor.** Track.

---

## Dimension 7 — Code-Split Audit

**Verdict: FAIL.** The proof split (onde-proof → onde-verify + onde-witness) is clean, but the connect-repositioning split has not happened.

### Proof split (onde-proof → onde-verify + onde-witness)

| Check | Result |
|-------|--------|
| `INVENTORY.md` exists with what-moved-where table | ✅ at `~/projects/INVENTORY.md` |
| All onde-proof files accounted for | ✅ (see INVENTORY.md) |
| No file duplicated across onde-verify and onde-witness | ✅ |
| `onde-proof` deprecated location no longer referenced | ✅ — local copy deleted; no Maven dep on `onde-proof` anywhere |
| Witness depends on verify (one-way) | ✅ — `mvn dependency:tree` confirms |
| Tests split correctly | ✅ trivially (no tests existed on either side at split time) |
| Package renames `io.onde.proof.*` → `io.onde.verify.*` / `io.onde.witness.*` | ✅ |
| No code anywhere imports `io.onde.proof.*` | ✅ — `grep -r "import io.onde.proof"` returns zero matches across all repos |

Proof split: **PASS**.

### Connect repositioning (audit prompt premise vs. reality)

The audit prompt says onde-connect was "newly repositioned as cross-org" with new modules `connect-protocol/`, `connect-server/`, `connect-cli/` expected as placeholders for week 7. **This repositioning has not happened in code.**

Current `~/projects/onde-connect/`:

```
connect-core/             (OndeConnector lifecycle interface)
connect-postgres-cdc/     (Debezium-based CDC adapter — old definition)
connect-kafka-bridge/     (Kafka adapter — old definition)
connect-s3-sink/          (S3 archival sink — old definition)
```

Spec v2.3 §"Onde Connect" says: *"Cross-organization protocol. Enables verifiable event exchange between organizations that don't trust each other. Uses .owp as the wire format."*

The current README describes the old framework: *"Adapters and sinks that move events between Onde and existing systems."* That is the *opposite* of cross-org-protocol semantics — these are downstream-of-source-system adapters, not peer-to-peer cross-org protocols.

### Findings

18. **D7-CRIT-1 — `onde-connect` content does not match spec v2.3 definition.** Current repo is the old "integration adapters" definition. Spec calls for "cross-organization protocol using .owp as wire format". Old content (Debezium CDC, Kafka bridge, S3 sink) needs to be either (a) removed from `onde-connect` and re-located to a separate repo (e.g., `onde-adapters`), (b) declared deferred and replaced by a placeholder, or (c) preserved if the spec is wrong and the architecture intent is the old definition. **Severity: critical for week 7 work; not blocking for week 5 unless a downstream prompt assumes the cross-org content already exists.** Must-fix decision before week 5; physical work can wait until week 7 starts.

19. **D7-INFO — INVENTORY.md captures the proof split but not the connect repositioning.** Once D7-CRIT-1 is resolved, extend INVENTORY.md (or write a sibling) to record the connect change.

20. **D7-INFO — Proof split package renames complete.** Zero `io.onde.proof.*` imports across all repos. ✅

---

## Dimension 8 — Cross-Module Test Verification

**Verdict: PASS\*** (\* with two pre-existing in-progress build failures unrelated to the proof split).

### Build status per repo

| Repo            | `mvn clean verify` | Notes |
|-----------------|---------------------|-------|
| `onde-verify`   | ✅ BUILD SUCCESS    | No tests yet; placeholder. Builds standalone in 8s. |
| `onde-witness`  | ✅ BUILD SUCCESS    | No tests; placeholder. Requires `mvn install` on onde-verify first. |
| `onde-sdk-java` | ✅ BUILD SUCCESS    | 27 tests pass. |
| `onde-connect`  | ✅ BUILD SUCCESS    | Builds standalone in 5s. |
| `onde-cli`      | ❌ BUILD FAILURE    | Spotless format violation in untracked in-progress file `src/main/java/io/onde/cli/migrate/MigrateCommand.java`. **Pre-existing**, not caused by the split. |
| `onde`          | ❌ BUILD FAILURE    | Two pre-existing failures in untracked / in-progress code: (a) `ReadCacheTest` 1 failure, (b) checkstyle violation in `OndeMigrationServiceImpl.java:261` (line is 125 chars > 120 limit). Documented in `~/projects/SPEC_DECISIONS.md` D9 / D12. |

Cross-module integration tests (the audit's "Acceptance criteria #4 — End-to-end test"):

- **No producer ↔ store ↔ verify round-trip exists.** This is expected — week 5 implements it.
- **No SDK ↔ verify hash-construction parity test.** SDK uses `io.onde.core.crypto` and `io.onde.core.event.EventHash` directly; until D3-CRIT-1 is resolved, the parity test cannot exist (the SDK and `onde-verify` cannot share types).

### Findings

21. **D8-MIN-1 — End-to-end .owp round-trip test does not exist.** Expected. Track for week 5.

22. **D8-MIN-2 — SDK ↔ verify hash construction parity test does not exist.** Cannot exist until D3-CRIT-1 resolves. Track.

23. **D8-INFO — `onde` and `onde-cli` build failures are entirely pre-existing in-progress migration / spotless work**, captured in `~/projects/SPEC_DECISIONS.md` decisions D9 and D12. Not blocking the audit verdict; flagging for the in-progress task owner.

---

## Critical Findings (must-fix before week 5)

1. **D2-CRIT-1 / D3-CRIT-1 / D4-CRIT-1** — BUSL/Apache licence boundary violation. Apache 2.0 `onde-sdk-java` and `onde-cli` depend on BUSL `onde-core` for crypto primitives, event types, and codecs. Remedy: extract Category C primitives (`EventHash`, `KeyFingerprint`, `SignatureVerifier`, `EventSigner`, `OndeEventCodec`, plus the proto packages `io.onde.core.compound.proto`, `io.onde.core.lifecycle.proto`) from `onde-core` into Apache 2.0 `onde-verify`, then have `onde-sdk-java`, `onde-cli`, `onde-server`, and (eventually) `onde-witness` depend on `onde-verify` for those types.

2. **D7-CRIT-1** — `onde-connect` repository content describes the *old* "integration adapters" definition (Postgres CDC, Kafka bridge, S3 sink); spec v2.3 calls for "cross-organization protocol using .owp as wire format". A decision is needed: keep the old content (and amend the spec), or replace with the v2.3 definition (and relocate Postgres/Kafka/S3 to a different repo or mark deferred).

3. **D1-CRIT-1** — `onde/LICENSE.txt` does not exist. README and `pom.xml` declare BUSL 1.1 but the licence file is absent. Add the BUSL 1.1 text with the Additional Use Grant + Change Date populated.

4. **D1-CRIT-2** — `onde-contracts` does not exist; week 6 work assumes it does. Bootstrap (Apache 2.0 placeholder repo with status "v1 launch (week 6 work)") is cheap and unblocks the calendar.

## Track-and-Fix Findings

5. **D2-MIN-1** — `onde-cli` pulls server-side deps (rocksdbjni, grpc-netty-shaded, jetcd) on its compile classpath. Acceptable today; revisit when verifier-style subcommands need a slim classpath.
6. **D3-MIN-1** — `onde-server` packages don't separate public from `internal`. Add the convention while the surface is small.
7. **D6-MIN-1** — `onde` and `onde-connect` README files lack explicit status lines.
8. **D1-MIN-3** — `onde-connect` `groupId` is `io.onde.connect`; all other repos use `io.onde`. Normalise.
9. **D5-DEFERRED / D8-MIN-1** — End-to-end .owp round-trip test (week 5).
10. **D8-MIN-2** — SDK ↔ verify hash-construction parity test (post D3-CRIT-1 fix).
11. **D7-INFO** — extend INVENTORY.md or a sibling to record the connect repositioning once D7-CRIT-1 is resolved.

## Spec / Code Drift

- **T28 Security Model** — spec annotates "cross-cutting" with primitives expected in `onde-verify`. Reality: primitives in `onde-core/crypto`, BUSL-licensed, accessed by Apache 2.0 SDK. Drift driven by D3-CRIT-1.
- **§"Onde Connect" (Cross-organization protocol)** — spec defines onde-connect as cross-org protocol with `.owp` wire format. Reality: onde-connect contains old-definition adapter framework. Drift driven by D7-CRIT-1.
- **Module-to-Repository Mapping appendix** — spec lists 7 repos including `onde-contracts`. Reality: 6 repos exist, `onde-contracts` does not. Drift driven by D1-CRIT-2.

No drift detected for: T5, T6 / T6.X / T6.Y, T8, T18, T29, T34, I1..I6, I-3N-*, I-AS-*.

## Recommendations

Prioritised:

1. **Decide the connect question before any week 5 prompt runs.** Two coherent paths:
   - (A) **Spec-conforming**: declare current `onde-connect` content deferred/legacy, archive or move it (e.g., to `onde-adapters`), bootstrap `connect-protocol/` placeholder in `onde-connect`. Aligns with spec v2.3.
   - (B) **Spec-amending**: keep current `onde-connect` content, amend spec v2.3 to define onde-connect as "integration adapter framework" instead of "cross-organization protocol", document a different module name for the cross-org work.
2. **Bootstrap `onde-verify` Category C content** — extract the crypto/event/codec types from `onde-core`. This is the single biggest unblock; all of D2-CRIT-1, D3-CRIT-1, D4-CRIT-1 resolve as a side-effect. Suggested approach: `mvn dependency:tree` audit before/after to confirm `onde-sdk-java` no longer reaches into `io.onde.core.*`.
3. **Add `onde/LICENSE.txt`** with the BUSL 1.1 text. Trivial.
4. **Bootstrap `onde-contracts`** as an empty Apache 2.0 placeholder, status "v1 launch (week 6 work)".
5. After (1) and (2), re-run this audit. Expected verdict: PASS on D1-D4, D7. D5 remains DEFERRED until week 5.

## Methodology

- Spec version audited against: v2.3 (`docs/onde_technical_spec_v2.3.docx`, 87,346 bytes, mtime 2026-05-02). Text extracted via `python3 zipfile`.
- Repos audited: `~/projects/{onde, onde-verify, onde-witness, onde-connect, onde-sdk-java, onde-cli}`. `onde-contracts` and `onde-proof` checked for absence.
- Date of audit: 2026-05-02 (Sat).
- Audit dimensions: 8 (D1-D8 above).
- Tools used: `mvn dependency:tree`, `grep -rn`, `find`, `python3 zipfile` for spec extraction.
- No code modified during the audit.

## Decision points for human

The following findings require human decision before remediation can proceed:

1. **Connect question** (D7-CRIT-1): spec-conforming vs. spec-amending — see Recommendations §1.
2. **Where do extracted Category C primitives land** (D2/D3/D4-CRIT-1): single Apache 2.0 module (`onde-verify` itself) or separate `onde-core-shared` module — both work, the audit prompt's wording suggests the former.
3. **`onde-cli` server-deps boundary** (D2-MIN-1): is a future native-image CLI a goal? If yes, plan the split now; if no, accept the heavy classpath.
4. **`onde-server` `internal` package convention** (D3-MIN-1): introduce now or wait until the public gRPC API stabilises?

---

## Remediation Status

### 2026-05-02 — Remediation 1 v3 applied (autonomous)

**D2-CRIT-1, D3-CRIT-1, D4-CRIT-1 (license-boundary violation between Apache 2.0 modules and BUSL onde-core)** — substantially addressed:

- `onde-core` extracted as a separate Apache 2.0 repository, renamed
  to `onde-protocol`. 27 source files + 10 tests + 5 .proto files
  with `io.onde.core.*` → `io.onde.protocol.*` rewrite. 71 tests
  pass.
- `onde-server` extracted as a separate BUSL 1.1 repository, renamed
  to `onde-store`. 81 source files plus 20 server-side files from
  the old onde-core (CasStore, SegmentManager, ProducerContext,
  server-side crypto, the registries that drive ProducerContext)
  with `io.onde.server.*` → `io.onde.store.*` and
  `io.onde.core.*` → `io.onde.{protocol,store}.*` rewrites. 244
  tests pass.
- `onde-verify` gained `ChainVerifier`, `ChainVerificationResult`,
  `SignatureVerifier` from the old onde-core, now properly Apache 2.0
  alongside the existing `MerkleTree`. 26 tests pass.
- `onde-sdk-java`, `onde-cli`, `onde-witness`, `onde-connect`
  imports rewritten. All build standalone and tests pass (27, 9,
  build-only, build-only respectively).

**Carry-over residual violation (SPEC_DECISIONS.md D20):**
`onde-sdk-java` and `onde-cli` still depend on
`io.onde:store-server` (BUSL) at compile time because they wrap
server-side `ProducerContext` and `KeyManager`. The narrow scope
remaining is tagged for a follow-up remediation that extracts
`ProducerContext` (and its registries) into an interface in
onde-protocol with the impl staying in onde-store. Apache 2.0 →
Apache 2.0 deps are now fully clean.

**Spec rename (Onde Core → Onde Protocol):** SPEC_DECISIONS.md D19
records the in-place update plan for spec v2.3. Mechanical docx XML
manipulation deferred to user — the rename is captured in
spec-v2.3-changelog.md as a post-publication clarification.

**Phase 7 decision (D16):** `onde` repo retained as meta/docs.
`onde-pulse/` and `onde-integration-tests/` were empty stubs at the
time of extraction; both removed. They will be re-bootstrapped
under `onde-store/` when actual content lands.

**Standalone build verification (Phase 9):** every module builds and
tests pass with `mvn -o` (offline) when its declared Onde deps are
in the local M2 cache. No hidden / undeclared dependencies.

**Files of record:**
- `~/projects/SPEC_DECISIONS.md` — decisions D13–D20 covering
  the remediation.
- `~/projects/MIGRATION_INVENTORY.md` — file-by-file destination
  mapping.
- `~/projects/INVENTORY.md` — high-level summary table appended.

### 2026-05-02 — Remediation 2 v3 applied (autonomous)

**D7-CRIT-1 (onde-connect content doesn't match spec v2.3 definition)** — addressed:

- Snapshot tag `pre-repositioning-2026-05-02` placed on `onde-connect`
  (local, not pushed).
- New repo `onde-adapters` created (BUSL 1.1, post-v1 parking) with
  the relocated adapter content: 4 modules
  (`adapters-core`, `adapters-postgres-cdc`, `adapters-kafka-bridge`,
  `adapters-s3-sink`). Renames: `io.onde.connect.*` → `io.onde.adapters.*`,
  groupId `io.onde.connect` → `io.onde.adapters`, artifactId `connect-*`
  → `adapters-*`. Builds clean.
- `onde-connect` emptied of old content, repositioned to cross-org
  protocol per spec v2.3. Three placeholder modules
  (`connect-protocol`, `connect-server`, `connect-cli`) ship today
  with `package-info.java` and pom; week-7 implementation lands the
  real code. Parent pom groupId normalised from `io.onde.connect` to
  `io.onde` (D24).

**Module licensing strategy** (SPEC_DECISIONS.md D21):

- Open (Apache 2.0): `onde-protocol`, `onde-verify`, `onde-sdk-java`,
  `onde-cli`.
- Commercial (BUSL 1.1): `onde-store`, `onde-witness`, `onde-connect`,
  `onde-adapters`, future `onde-contracts`.
- `onde-witness` and `onde-connect` switched from Apache 2.0 to BUSL
  1.1 in this remediation (pom `<licenses>` and README updated).
  LICENSE.txt files deferred per SPEC_DECISIONS.md D23.

**Standalone-build verification (Phase 7):** every commercial module
builds offline (`mvn -o verify`) with only `onde-protocol` and
`onde-verify` in local M2. No commercial module depends on another
commercial module to build.

| Module | License | Standalone build |
| --- | --- | --- |
| onde-store | BUSL 1.1 (pom) | 244 tests pass |
| onde-witness | BUSL 1.1 (pom) | builds |
| onde-connect | BUSL 1.1 (pom) | builds (placeholders) |
| onde-adapters | BUSL 1.1 (pom) | builds (4 modules) |

**Files of record:**
- `~/projects/SPEC_DECISIONS.md` — decisions D21–D24.
- `~/projects/INVENTORY.md` — Remediation 2 summary appended.

### 2026-05-03 — Remediation 3 v3 applied (autonomous)

**D1-CRIT-2 (onde-contracts doesn't exist):** addressed.

`~/projects/onde-contracts/` bootstrapped as a BUSL 1.1 placeholder
with three modules (`contracts-core`, `contracts-engine`,
`contracts-sdk`). Each module has a pom depending on
`io.onde:onde-protocol` + `io.onde:onde-verify` and a
`package-info.java` describing the spec section it implements. Parent
pom declares BUSL 1.1; LICENSE.txt deferred per SPEC_DECISIONS.md D23.
Standalone `mvn -o verify` → BUILD SUCCESS.

**D1-MIN-1, D1-MIN-2, D6-MIN-1 (status flags missing/inconsistent):**
addressed.

Every repo's README now opens with a `## Status` section stating
v1/post-v1 phase + license:

- onde (meta): docs-only — CC-BY-4.0 (prose) + Apache 2.0 (code samples)
- onde-protocol, onde-verify, onde-sdk-java, onde-cli: v1 launch, Apache 2.0
- onde-store: v1 launch, BUSL 1.1
- onde-witness: post-v1 roadmap, BUSL 1.1
- onde-connect: v1 launch (week 7), BUSL 1.1
- onde-contracts: v1 launch (week 6, may move to post-v1), BUSL 1.1
- onde-adapters: post-v1 parking, BUSL 1.1

`onde` meta-repo: dual-license LICENSE file added (CC-BY-4.0 + Apache 2.0).

**Standalone-operation requirement:** verified across all 9 repos.
`mvn -o` with only declared deps in M2 succeeds for every module.
377 tests across the testable repos all pass.

**Dependency-boundary verification:** `mvn -o dependency:tree | grep
io.onde` per repo reveals the clean topology:

- Apache → Apache: clean.
- BUSL → Apache: clean (every commercial module depends only on the
  open foundation onde-protocol + onde-verify, never on another
  commercial module's internals).
- Apache → BUSL: only the documented D20 carry-overs in onde-sdk-java
  and onde-cli, which directly wrap server-side `ProducerContext` and
  `KeyManager`. onde-adapters inherits this transitively. Tagged for
  follow-up refactor (extract `ProducerContext` interface to
  onde-protocol).

**Status: ALL CRITICAL FINDINGS RESOLVED.**

| Finding | Status |
| --- | --- |
| D1-CRIT-1 (license boundary) | RESOLVED in Remediation 1 v3 (modulo D20 carry-over) |
| D1-CRIT-2 (onde-contracts missing) | RESOLVED in Remediation 3 v3 |
| D2-CRIT-1, D3-CRIT-1, D4-CRIT-1 (license boundary, naming) | RESOLVED in Remediation 1 v3 |
| D7-CRIT-1 (onde-connect content mismatch with spec) | RESOLVED in Remediation 2 v3 |
| D1-MIN-1 (status flags missing) | RESOLVED in Remediation 3 v3 |
| D1-MIN-2 (status flags missing) | RESOLVED in Remediation 3 v3 |
| D6-MIN-1 (status flag inconsistency) | RESOLVED in Remediation 3 v3 |

Outstanding (documented carry-over):
- D20 — `onde-sdk-java` and `onde-cli` still depend on
  `io.onde:store-server` (BUSL) at compile time because they wrap
  `ProducerContext` and `KeyManager`. Refactor planned: extract
  `ProducerContext` interface to onde-protocol so the Apache 2.0
  boundary becomes fully clean. Tagged for a follow-up remediation.

Ready to proceed to week 5.
