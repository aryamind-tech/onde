# Overnight execution findings

Anything surfaced during the overnight meta-prompt run that needs a human
decision goes here. Each finding is dated and references the prompt or
gate that produced it.

If this file is empty after the overnight run, nothing unusual happened.

---

## 07.05 — Witness config schema gap (2026-05-08)

The 07.05 prompt anticipates a much richer Witness YAML config (proof_pipeline, observability,
WAL, output-side rotation knobs, S3 SSE/storage_class, env-var override pattern, public_key_path,
etc.). The 0.1.0-SNAPSHOT implementation in `WitnessServerConfig` is intentionally minimal:
identity (3 fields) + log + input + output + rotation only. Per the prompt's own anti-pattern
("Don't document fields that don't exist"), `onde-witness/docs/configuration.md` documents only
the implemented schema and lists the absent prompt-anticipated knobs in a "Planned, not yet
implemented" section so operators don't waste time setting fields that fail YAML loading.

**Decision needed.** Either narrow future Witness config docs/expectations to the implemented
schema, or fund the deferred knobs (encrypted signing keys, observability config, proof
pipeline tuning, S3 SSE/storage class, output-side rotation overrides) before customer pilots
that need them. Recommend leaving as-is for MVP and revisiting per-customer when a real pilot
demands a knob.

Also note: `signing_key_passphrase_env` field exists in `WitnessServerConfig` and the prompt
documents it, but `IdentityLoader` rejects encrypted keys outright at MVP — the field is
accepted in YAML but unused. Documented as such in the reference.

**RESOLVED 2026-05-08 (PO.01):** the half-implemented `signing_key_passphrase_env` field has
been removed from `WitnessServerConfig`, tests, and `onde-witness/docs/configuration.md`.
Encrypted-signing-key support is now listed under "Planned, not yet implemented" with a
deferral note; YAML files setting the field now fail at startup with a clear
`UnrecognizedPropertyException` rather than silently no-opping.

## 07.05 — Output filename mismatch (2026-05-08)

Meta-prompt overview lists output as `docs/witness-config-reference.md`. The actual prompt
file 07.05 explicitly mandates `onde-witness/docs/configuration.md`. Followed the per-prompt
filename per meta-prompt's "Run each prompt by reading the file and executing its
instructions according to that prompt's own scope." Surface so morning review can confirm
either name is acceptable.

## 07.04 — README drift catalog (2026-05-08)

The customer-facing READMEs across all repos drifted behind the 07.01 groupId migration and
the strategy's distribution rules. Per 07.04's "rewrite prospect-first" mandate, READMEs were
updated to match actual current state. Drift categories (all caught and corrected):

| Drift | Was (in stale README) | Now (corrected) |
|---|---|---|
| Maven groupId | `io.onde` | `ma.aryamind.onde` (per 07.01 migration) |
| GitHub org | `github.com/onde-io/*` | `github.com/aryamind-tech/*` (per actual remotes) |
| Public domain | `onde.io` | `aryamind.ma/onde` (domain not yet acquired) |
| Verify static site | `verify.onde.io` | `verify.aryamind.ma` (per meta-prompt) |
| Docker Hub | (none in current READMEs) | (none — strategy mandates no Docker Hub) |
| Maven Central availability | quickstarts assume `0.1.0` is published | Phrased as "after 0.1.0 publishes — until then build from source" |
| GitHub Releases binary | quickstarts curl from `releases/download/v0.1.0/` | Phrased the same — gated on validation gate |

The 07.04 prompt's example READMEs use Docker Hub pulls (`docker pull aryamind/onde-witness:0.1.0-kafka`)
which **conflict with STRATEGY_DECISIONS.md** (no Docker Hub at any tier). Per meta-prompt's
"strategy doc wins" rule, the rewritten Witness README points at the locally-buildable
`docker compose up` sales demo instead of a fictional public image pull. Production deployment
documentation defers to private direct delivery (out of scope for this overnight run; covered
by 07.02 / 08.01 which are not in scope).

## 07.04 — onde-cli license drift (2026-05-08)

The current `onde-cli/README.md` declares the module as Apache 2.0, citing it as
"open" for operators to embed in their pipelines. This **conflicts with
[`STRATEGY_DECISIONS.md`](../STRATEGY_DECISIONS.md)**, which lists `onde-cli` (operator) under
the "Commercial layer (proprietary, source-available to paying customers under NDA, direct
private delivery only)". Per meta-prompt rule "strategy doc wins", I rewrote the README to
reflect proprietary commercial. 09.03 (LICENSE files completion) is the right place to
flip the actual `LICENSE` and `NOTICE` files; this prompt only updates the customer-facing
README framing.

The `onde-verify` CLI (in the `onde-verify` repo, shipped as `target/onde-verify-*-cli.jar`)
remains Apache 2.0 — that one is the open verification entry point per strategy. The
distinction in the rewrite: operator tooling (this repo) → proprietary; verifier tooling
(`onde-verify`) → Apache 2.0.

## 07.03 — verify static site domain substitution (2026-05-08)

The 07.03 prompt assumes `verify.onde.io` is the deployment target. Per meta-prompt rule
("user does NOT yet own the onde.io domain — use verify.aryamind.ma as the deployment
target"), every reference to `verify.onde.io` in the prompt was substituted with
`verify.aryamind.ma`. Same substitution applied to documentation references in the rewritten
READMEs (07.04). When `onde.io` is acquired post-launch, a single sed across all repos
flips back.

## 07.03 — deployment workflow committed in dormant form (2026-05-08)

The 07.03 prompt mandates a Cloudflare Pages deployment workflow that auto-runs on every
push to main. Per meta-prompt rule ("DO NOT publish to ... any public registry. Commercial
modules are not publicly distributed at any tier" + "All repos in a clean git state (changes
committed locally, NOT pushed to remote)"), the workflow file
`onde-verify-wasm/.github/workflows/deploy-verify-site.yml` is committed in **dormant
form** — `workflow_dispatch` (manual trigger) is the only trigger. The `push: branches:
[main]` automatic trigger is commented out with a one-line note explaining that it should
be enabled by Othman after the Cloudflare secrets (`CLOUDFLARE_API_TOKEN`,
`CLOUDFLARE_ACCOUNT_ID`) are configured on the `aryamind-tech/onde-verify-wasm` repo and
the `verify.aryamind.ma` DNS target is registered.

Verification: even with `workflow_dispatch` enabled, the deploy step needs the Cloudflare
secrets to succeed; missing secrets cause the workflow to fail at the deploy action with a
clear error rather than publishing anything.

## 07.03 — sample tampered .owp not generated (2026-05-08)

The 07.03 prompt's Phase 7 calls for both a valid `sample-payments.owp` and a tampered
counterpart on the static site. The valid sample re-uses
`onde-verify-wasm/tests/fixtures/vector_a.owp` (already in tree). The tampered counterpart
requires running a Witness instance to mint a proof and then mutating a byte — out of scope
for an overnight documentation run since it requires booting Witness + verifying the
mutation produces a clean FAIL verdict with attribution, not a parse error. Captured as
follow-up work for the next time the static site is touched.

## 09.03 — major LICENSE drift across commercial repos (2026-05-08)

Pre-09.03 state: several commercial-layer repos shipped Apache 2.0 LICENSE files instead
of the proprietary commercial license mandated by STRATEGY_DECISIONS.md. 09.03 corrects
them. Drift caught and resolved:

| Repo                | Was               | Now (per STRATEGY_DECISIONS) |
|---------------------|-------------------|------------------------------|
| onde-witness        | Apache 2.0        | Proprietary commercial       |
| onde-cli            | Apache 2.0        | Proprietary commercial       |
| onde-connect        | Apache 2.0        | Proprietary commercial       |
| onde-store          | (no LICENSE)      | Proprietary commercial       |
| onde-adapters       | (no LICENSE)      | Proprietary commercial       |
| onde-contracts      | (no LICENSE)      | Proprietary commercial       |
| onde-sdk-java-pro   | proprietary (placeholder) | Aligned with 09.03 template (revised content) |
| onde-verify-python  | (no LICENSE)      | Apache 2.0                   |

The proprietary template applied is from the 09.03 prompt (with 2026 dates, contact emails
substituted to `aryamind.ma` domain since `onde.io` isn't acquired yet). It is **not yet
attorney-reviewed** — the 09.03 prompt itself flags this: "Review with a qualified attorney
before deploying to public-facing repos and before signing any customer agreements."

**Action for morning review:** book a session with legal counsel to review the proprietary
LICENSE template before any customer engagement is signed. The template covers basic
restrictions but the governing-law clause, evaluation-license terms, and warranty
disclaimer all benefit from a Moroccan-law-aware lawyer's eye.

## 09.03 — per-file copyright header drift (2026-05-08)

Existing per-file headers across the codebase say `Copyright (c) 2026 The Onde Authors`,
while the 09.03 prompt mandates `Copyright [year] Aryamind SARL`. Sweeping a 100+ file
substitution as part of this overnight run is high-risk for diff noise; flagged for a
single targeted commit during the morning review.

Some headers still say `Licensed under the Business Source License 1.1.` (e.g.
`onde-store/store-server/src/main/java/io/onde/store/producer/ProducerContext.java`).
Strategy mandates these flip to proprietary. Same recommendation: do as a single targeted
sweep during the morning review, not as part of the overnight run, since a wrong sed could
land bad headers in 100+ files.

Recommended approach for morning:
1. Write a small script that walks each commercial repo's `src/**/*.java`, updates `Copyright
   (c) 2026 The Onde Authors` → `Copyright (c) 2026 Aryamind SARL`, and replaces the BUSL
   reference with the proprietary `License: see LICENSE file at the repository root` line.
2. Run against one repo first; review the diff; then sweep the remainder.
3. Ditto for Apache repos — keep "Apache License, Version 2.0" wording but flip "The Onde
   Authors" to "Aryamind SARL" in the copyright line.

`license-maven-plugin` wired into each repo's CI would prevent future drift; setup deferred
to follow-up since wiring it up requires per-repo pom edits and the validation gate has
higher priority for immediate effort.

**RESOLVED 2026-05-08 (PO.02):** copyright header sweep completed across all 12 repos.
Total **317 source files** rewritten:

| Repo                | License     | Files | Notes                               |
|---------------------|-------------|------:|-------------------------------------|
| onde-protocol       | Apache 2.0  | 44    | Pilot run                           |
| onde-verify         | Apache 2.0  | 44    | 1 file was Pattern C (Verifier.java)|
| onde-verify-wasm    | Apache 2.0  | 1     | `web/main.js` only (see Rust caveat)|
| onde-sdk-java       | Apache 2.0  | 11    | 3 Pattern C package-info.java files |
| onde-verify-python  | Apache 2.0  | 5     | All Pattern C (no prior headers)    |
| onde-witness        | Proprietary | 35    |                                     |
| onde-store          | Proprietary | 125   | Includes BUSL-bearing files         |
| onde-cli            | Proprietary | 14    | Variant: `Copyright the Onde authors.` (lowercase) |
| onde-adapters       | Proprietary | 11    |                                     |
| onde-connect        | Proprietary | 3     |                                     |
| onde-contracts      | Proprietary | 3     |                                     |
| onde-sdk-java-pro   | Proprietary | 21    |                                     |

Acceptance criteria met:
- `git grep -l "The Onde Authors\|the Onde authors" -- '*.java' '*.py' '*.ts' '*.js'` → 0 results in every repo
- `git grep -l "Business Source License" -- '*.java' '*.py' '*.ts' '*.js'` → 0 results in every repo
- `mvn clean compile` → BUILD SUCCESS for every Maven repo (Java syntax check for `web/main.js`,
  `python3 -m ast` round-trip for `*.py`)
- Apache repos carry only the Apache template; proprietary repos carry only the Proprietary template
- LICENSE/NOTICE files at repo roots untouched (09.03 territory)

Three header variants were observed in the wild — only the first is mentioned in PO.02's
Pattern A literal:
1. **Pattern A literal (full Apache boilerplate)** — 0 files. None of the in-tree headers
   used the full Apache body before the sweep.
2. **Pattern A condensed (4-line short form)** — the dominant pattern across 11 repos.
   Same intent as A: `* Copyright (c) 2026 The Onde Authors.` + `* Licensed under the
   Apache License, Version 2.0.` (or `* Licensed under the Business Source License 1.1.`
   for the BUSL files). Treated as a recognized variant of Pattern A/B for the sweep.
3. **Pattern A lowercase variant** — only in onde-cli (14 files): `* Copyright the Onde
   authors.` (lowercase 'a' and no year). Same intent. Handler regex extended with a
   case-insensitive match for `[Tt]he [Oo]nde [Aa]uthors` after first encounter.

Pattern C files (no prior license header) were detected and prepended with the appropriate
template:
- `onde-verify/src/main/java/io/onde/verify/Verifier.java` (placeholder class)
- `onde-sdk-java/src/main/java/io/onde/sdk/package-info.java` and 2 sibling `package-info.java` files
- All 5 `*.py` files in `onde-verify-python`

**Out of scope — Rust files in `onde-verify-wasm`:** the 8 `*.rs` files (`src/*.rs`,
`build.rs`, `tests/cross_compat.rs`) still carry `// Copyright (c) 2026 The Onde Authors.`.
PO.02's acceptance criterion is scoped to `*.java *.py *.ts *.js` and the templates only
cover Java/Kotlin/JS/TS/Python comment styles, so the sweep deliberately did not touch
Rust. These should be flipped to the Apache header in a follow-up; mechanical change with
no compile risk. (`onde-verify-wasm/pkg/*.{js,ts}` are wasm-bindgen generated output and
remain excluded — they carry no author attribution.)

Recommended follow-up (separate prompt): wire `license-maven-plugin` into every Maven
repo's `verify` phase to fail builds on header drift. Prevents the same finding from
recurring after future contributions.

## 08.05 — D20 already resolved by 07.06 + 09.03 (2026-05-08)

The 08.05 prompt's Phase 1 (D20: extract `ProducerContext` to `onde-protocol`) is **already
resolved** by the combined effect of:

1. **07.06 (SDK split)** moved `EventProducer` (the wrapper around BUSL `ProducerContext`)
   from the Apache `onde-sdk-java` to the proprietary `onde-sdk-java-pro`. Result:
   `onde-sdk-java-core` (Apache 2.0) now has zero `io.onde.store.*` dependencies. Verified
   tonight via `mvn dependency:tree` — only `io.onde:onde-protocol` and JUnit/AssertJ
   appear in the tree.
2. **09.03 (LICENSE files)** flipped `onde-cli`'s LICENSE from Apache 2.0 to proprietary
   commercial per `STRATEGY_DECISIONS.md`. The CLI still imports `io.onde:store-server`,
   but this is now commercial → commercial — internally consistent, no license boundary
   breach.

Net D20 status: **RESOLVED**. The compile-time license boundary is clean. SPEC_DECISIONS.md
should record D20 as RESOLVED next time it's touched (deferred since updating
SPEC_DECISIONS.md is a separate concern).

**RESOLVED 2026-05-09 (prompt 08.05 verification run):** SPEC_DECISIONS.md D20
updated to RESOLVED with the 07.06 + 09.03 rationale recorded inline; spec patched
to v3.1.6. License boundary re-verified clean (`mvn -o dependency:tree` in
`onde-sdk-java`: only `ma.aryamind.onde:onde-protocol`; zero `io.onde:store-server`).
Import surface re-verified: `onde-sdk-java/src/main` has zero `import io.onde.store.*`
statements. No code changes in any repo — D20 was already structurally closed by
07.06 + 09.03 and 08.05 only documents that closure.

The 08.05 prompt's Phase 1 instructions to extract a `ProducerContext` interface to
`onde-protocol` are **no longer necessary** — the cleaner extraction strategy that
07.06 chose (move the wrapping consumer code to the proprietary side instead of extracting
the interface to the open side) achieved the same boundary cleanup with zero new public
API surface in `onde-protocol`. Recommended: do not extract the interface as 08.05
suggests, since adding a `ProducerContext` interface to `onde-protocol` would publish a
new piece of public API for no current consumer benefit.

## 08.05 — D6 internal/ package convention skipped (2026-05-08)

The 08.05 prompt's Phase 2 (D6-FINDING-1) asks for the 67 public types in `io.onde.store.*`
to be classified as public-API vs internal, with internals moved to `io.onde.store.internal.*`
packages. **This requires architectural judgment** (which types form the stable public API
contract vs which are implementation details), which the meta-prompt's "DO NOT make
architectural decisions that aren't already locked" rule excludes from autonomous overnight
execution.

I did **not** move any types in `onde-store`. The 244 Store tests are unmodified; running
`mvn test` in onde-store should still produce the same 244 passing tests.

**Action for morning review:** the type classification needs a 30-minute architecture
review with the spec author (Othman). The natural inputs are:
1. Which `onde-store.*` types are imported by `onde-sdk-java-core` (the only Apache
   downstream)? After 07.06, the answer is **none** — but check.
2. Which `onde-store.*` types are imported by `onde-cli` and `onde-sdk-java-pro`? Those
   are commercial-to-commercial and don't constitute a public API contract per the
   strategy doc, but type movements still affect them.
3. Which types are exposed via the gRPC service definition or YAML configuration schema?
   Those must stay public.
4. Which types are RocksDB column-family handlers, Chronicle queue internals, etcd
   coordination plumbing, etc.? Those are internal.

Once the categorization is decided, the actual movement is mechanical (sed across imports
+ re-run tests). Estimate 1-2 hours of focused work for an attentive reviewer; not
appropriate for unattended overnight execution.

**RESOLVED 2026-05-08 (PO.03):** human-driven classification + mechanical move complete. 36
types classified PUBLIC and kept in `io.onde.store.X`; 44 types moved to
`io.onde.store.internal.X`. Three small refactors (Gate 1.5-authorised) accompany the move
to keep public method signatures from leaking internal types: new `SegmentDirectory` and
`MultiBackupStatus` interfaces narrow the `ProducerContext.segments()` and
`OndeNodeServer.multiBackup()` return types; new `OndeEventProtoCodec` utility removes a
public→internal import from `ReplicationStreamClient`. Test counts unchanged (270/270 in
onde-store, 21/21 in onde-cli, 27/27 in onde-sdk-java-pro). Signal A re-verified clean
(zero `io.onde.store.*` imports in `onde-sdk-java-core`). See SPEC_DECISIONS D41 and
`onde-store/docs/api-classification-FINAL.md` for the per-type table and rationale.

## 10.06 — K8s test plan defers image delivery to 07.02 (2026-05-08)

The 10.06 prompt assumes 07.02 (Witness private delivery) and 08.01 (Store private delivery)
are complete. Both are explicitly out-of-scope for this overnight run per the meta-prompt's
"Prompts NOT in this overnight run" list.

The K8s test plan at `onde-witness/docs/test-plans/k8s-rancher/README.md` is written assuming
the customer has been delivered the Witness image via Channel A (private container registry)
or Channel B (signed tar archive). The exact registry path / tarball name is marked **TBD —
provided in pilot delivery package** since the private delivery infrastructure isn't
finalised.

The internal CI workflow (kind-based nightly regression) is also TBD per same gap — it
requires the image-pull credentials configured in CI secrets, which depend on the private
delivery setup.

**Action for morning review:** after 07.02 + 08.01 land, fill in the TBD markers in the
test plan with the actual delivery coordinates and write the kind-based CI workflow.



## 09.04 — spec rewrite v2.3 → v3.0 — multiple findings RESOLVED (2026-05-08)

The v2.3 → v3.0 spec rewrite (per prompt 09.04) resolves several long-standing findings
plus surfaces one new follow-up. All resolutions cross-reference v3.0 sections so future
auditors can verify.

### Resolved by v3.0

- **Canonical encoding mismatch (was: "canonical CBOR" in earlier prose).** The actual
  algorithm is the length-prefixed binary form produced by `HashComputer.preimage()`.
  Documented byte-precisely in v3.0 §3.3 with two golden test vectors and a non-normative
  Python reference. Cross-impl conformance corpus at
  `onde-verify-python/tests/fixtures/canonical-vectors.json`. **RESOLVED**.

- **§T1 Four Principles wrong-formula stale documentation.** v2.3 §T1 had `event id =
  SHA256(payload + parent_hash + producer_seq + producer_pub_key)`. Phase 2 investigation
  A confirmed zero implementations match (no `producer_seq` field exists). Documentation-
  only artefact, not a behaviour change. v3.0 deletes the wrong formula; correct algorithm
  in §3.3. **RESOLVED**.

- **Module licenses drift / "BUSL" references in spec.** Reverted to "proprietary
  commercial" per the 09.03 LICENSE drift sweep. v3.0 normative body says "proprietary
  commercial" exclusively; historical-context references in Appendix B / D only. The
  per-module canonical license table is in `STRATEGY_DECISIONS.md` §6 (locked).
  **RESOLVED**.

- **"Onde Core" / "Onde Protocol" naming consistency.** Renamed throughout per D13
  (Remediation 1 v3, 2026-05-02). v3.0 uses "Onde Protocol" / `onde-protocol` consistently
  in normative body. **RESOLVED**.

- **Stray "onde-server" reference (was: v2.3 line 1196 proto file path).** v3.0 §9.1 / §A
  cite `onde-store` correctly. **RESOLVED**.

- **Module taxonomy completeness (was: 7 modules listed, 5 missing).** v3.0 §A
  cross-references the canonical 13-row table at `STRATEGY_DECISIONS.md` §6.
  **RESOLVED**.

- **Distribution model clarity / no Docker Hub at any tier.** v3.0 §10 makes the channels
  explicit; §10.3 documents the no-Docker-Hub rule with cross-reference to
  `STRATEGY_DECISIONS.md` §S10. **RESOLVED**.

- **EventSigner placement in the open layer.** Originally proprietary in
  `onde-store/io.onde.store.crypto.EventSigner`; moved to Apache 2.0
  `onde-sdk-java-core:io.onde.sdk.EventSigner` in 07.06.2 (2026-05-08). v3.0 §6.1
  documents this as the open reference primitive. **RESOLVED**.

- **Store public API stability commitment.** Per D6 / D41 (PO.03), 36 PUBLIC types in
  `io.onde.store.*` and 44 INTERNAL types in `io.onde.store.internal.*`. v3.0 §9.1
  documents the split. **RESOLVED**.

- **Aspirational status mismatch for three modules.** v2.3 marked Witness as "post-v1
  (roadmap)" — actually shipped in v1 (Kafka adapter). Marked Connect as "v1 launch
  (week 7)" — actually post-MVP. Marked Contracts as "v1 launch (week 6)" — actually
  post-MVP. v3.0 §A + §13 reflect current reality. **RESOLVED**.

- **GitHub URLs pointing at wrong organisation.** Was `github.com/onde-io/*`. v3.0 uses
  `github.com/aryamind-tech/*` throughout (verified by Phase 5 grep — no stale `onde-io/`
  URL remains in the spec body). **RESOLVED**.

### New finding surfaced by Phase 5 cross-reference check

**Finding C-1 (BUSL stragglers in three READMEs).** The READMEs in `onde-adapters`,
`onde-connect`, and `onde-contracts` still reference "Business Source License 1.1" or
"BUSL" in their license sections. Their LICENSE files were updated in 09.03 to the
proprietary commercial template; the README prose was not. The canonical license per repo
is the LICENSE file, not the README, and v3.0 cross-references the LICENSE files; v3.0 is
not blocked by this. Follow-up: a small README sweep across these three repos to align
license prose with the LICENSE file content.

**Effort:** 30 minutes — three README edits, three single-line commit/push pairs.
**Trigger:** can be done at any point before customer-facing repo-level review; not
gating any other prompt.

## 07.05 mTLS deferral — clarified scope (2026-05-08)

Phase 2 investigation C of 09.04 verified the mTLS shipped status:

- `OndeNodeServer.start()` (private static method, the all-options overload) currently
  throws `IllegalStateException` when `config.tlsEnabled() == true`. Every test path uses
  `tlsEnabled(false)`.
- Per-node ECDSA P-256 identity (`NodeIdentity`), event-level signing (`EventSigner`),
  event-level verification (`SignatureVerifier`) are all shipped at v0.1.0.
- Node-to-node mTLS handshake on cluster join, certificate exchange, trust store, and
  rotation are **not shipped at v0.1.0**.
- Production multi-node deployment relies on private-network or VPN isolation.

Logged here so security reviewers reading future findings know the mTLS status is
explicit, not silently absent. Documented in v3.0 §13.10 with the trigger to revisit:
"first paying Store customer with multi-node deployment requiring transport encryption."


## 09.04 spec v3.0 — two minor wording findings for next patch (2026-05-08)

Surfaced during Othman's Phase 8 review. NOT blocking; logged for the next spec patch.

**S-1. §6.1 EventSigner status wording.** v3.0 §6.1 says: *"Originally categorised as
proprietary and lived at `io.onde.store.crypto.EventSigner` under proprietary
`onde-store/store-server`."* The phrase "originally categorised as proprietary" could
imply a prior public proprietary state that never existed — `EventSigner` was always
internal until 07.06.2 moved it to Apache 2.0. **Tighten to** "Initially scoped as
proprietary" or "Originally planned as proprietary" at the next spec patch (v3.0.1 or
v3.1).

**S-2. §8.1 Witness Analysis path verification.** v3.0 §8.1 says the Witness analyzers
live at `onde-store/internal/witness/analysis`. **Confirm whether the analyzers actually
live in `onde-store` (cross-module dependency) or in `onde-witness` (drift in spec text).**
The 09.07 alignment audit will catch this; do not fix pre-emptively. If they live in
`onde-store`, the spec text is correct but the cross-module dependency is worth flagging
in the architectural overview. If they live in `onde-witness`, fix the path in the next
spec patch.

## C-1 RESOLVED — BUSL stragglers in 3 commercial READMEs (2026-05-08)

Per the post-Phase-8 follow-up: `onde-adapters`, `onde-connect`, `onde-contracts` README
files updated to reflect the proprietary commercial license model. Each carries a
historical-context note ("the earlier BUSL 1.1 plan was reverted in 09.03 per
STRATEGY_DECISIONS.md §S6") matching the spec's Appendix-D pattern. **RESOLVED**.

## Comprehensive Production-Wiring Audit (09.07.6, 2026-05-11) — 1 FINDING CLOSED (F-19)

Post-F-16/F-17/F-18 cleanup pass per prompt 09.07.6 — extends the
broader-codec audit (09.07.1.3 Phase 6, clean for `*Codec.java` class-
level callers) across seven artefact categories to confirm the
"artefact exists but no production caller" anti-pattern is no longer
present anywhere in the v0.1.0 codebase.

**Reconnaissance.** 11 production source roots enumerated across the
in-scope repos (`onde`, `onde-protocol`, `onde-store`, `onde-witness`,
`onde-sdk-java`, `onde-sdk-java-pro`, `onde-sdk-java-pro-spring-boot-
starter`, `onde-cli`, `onde-verify`). F-16 / F-17 / F-18 confirmed
RESOLVED in spec v3.1.4 narrative.

**Phase 1 — codec method-level callers.** Extended 09.07.1.3 Phase 6
from class-level to method-level. All 13 `*Codec.java` files swept;
two methods (`IndexEntryCodec.encode()`, `ContentRefCodec.hasMagic()`)
have no in-tree callers but are part of the established symmetric
codec API surface (encode/build/tryDecode triple; isXxxPayload
discriminator) documented in javadoc as library API for SDK
consumers. Same surface shape as `OndeEventCodec.decodeAuto()` and
the `isCompoundPayload` / `isTagPayload` discriminators that DO have
in-tree callers — intentional public API, not dead artefacts.
**Result: 0 findings.**

**Phase 2 — SPI interfaces without production implementations.** 36
public non-internal interfaces enumerated; functional interfaces and
config-shape interfaces filtered per prompt guidance. Triage:

* False alarms (impls exist in nested classes, internal/, or
  out-of-scope `onde-adapters`): `MultiPartyEventSigner`,
  `MultiBackupStatus`, `SegmentDirectory`, `EventSourceFactory`,
  `SourceConfig`, `WitnessConfig`, `OutputConfig`.
* Functional / lambda-shape (skipped per prompt): `AggregationHandler`,
  `CorrelationKeyExtractor`, `AnomalyEmitter`, `CorruptionListener`.
* Genuine gap: **F-19 — witness-side D50 anchor SPIs**
  (`AnchorEmitter`, `ChainHeadProvider`) plus their scheduler
  (`TimeAnchorScheduler`) and HTTP TSA client (`HttpTsaClient`) are
  declared in `onde-witness/witness-core/anchor/` but have NO
  production implementation and NO production caller — same shape as
  the original F-17 finding before D50.7 closed it Store-side. The
  0.1.0-readiness audit at line 374 originally surfaced both
  Witness-side and Store-side under F-17; only the Store side was
  closed by 09.07.1.2 (D50.7), leaving the witness scaffolding as
  unwired dead code.

**F-19 closure.** Investigation established that wiring the witness
scheduler is structurally blocked at the v0.1.0 OWP file format —
`.owp` files have no per-leaf `schema_hash`, so anchor leaves cannot
be discovered by the verifier from a witness file. Per the prompt's
"either wire it or delete it" rule, the scaffolding was **deleted**:
six files in `io.onde.witness.core.anchor`, one test, the
`time_anchoring` stanza on `WitnessServerConfig`, and the YAML
example block in `onde-witness/examples/sales-demo/witness-config.yaml`.
Spec patched to v3.1.5; new SPEC_DECISIONS entry **D50.13** records
the rationale and re-introduction trigger (witness OWP format bump,
post-MVP customer-driven). Store-side D50.7 wiring untouched.
`Rfc3161AnchorVerifier` remains production-wired via
`AnchorCommand` in `onde-cli`. Validation: `onde-witness` `mvn -pl
witness-core,witness-server -am test` 40 + 32 tests pass (1 SoftHSM
env-skip).

**Phase 3 — config fields without consumers.** 14 config classes
enumerated. Per prompt guidance ("triage manually before declaring a
finding; if unsure, flag as candidate but DON'T close"), high-risk
candidates (`Pkcs11Config`, `TlsConfig`,
`WitnessServerConfig.toTimeAnchoringConfig`) sample-checked — all
either consumed via builders (`Pkcs11Config`, `TlsConfig`) or
removed as part of F-19 closure (`toTimeAnchoringConfig`). Full
per-field triage of all 14 classes was not performed due to the
combinatorial false-positive risk of builder-pattern accessors.
**Result: 0 findings closed; sample-triage only.** Recommend a
dedicated config-field audit pass as a separate prompt if exhaustive
coverage is desired.

**Phase 4 — lifecycle hook annotations without firing paths.** Three
`@PreDestroy` references (`OndeRuntime`, `OndeRuntimeShutdownLifecycle`,
`OndeAutoConfiguration`) all wired; one `SmartLifecycle` impl
(`OndeRuntimeShutdownLifecycle`) registered as a Spring `@Bean`.
24 `AutoCloseable` impls — sample-checked, all reachable via
try-with-resources or shutdown hooks. **Result: 0 findings.**

**Phase 5 — schema hash constants without registration / usage.**
All 9 `LifecycleSchemaHashes` constants (`SEGMENT_ROTATION`,
`AGGREGATION_PARTIAL`, `INDEX_ENTRY`, `NODE_TRUST_*` x3,
`PRODUCER_REGISTERED`, `CONSUMER_ERROR`, `EXTERNAL_TIME_ANCHOR`)
have production usages on the emit side AND production usages on
the read / verify side. **Result: 0 findings.**

**Phase 6 — CLI subcommands declared but not registered with
dispatcher.** 12 `OndeSubcommand` impls in `onde-cli` (`tag`,
`migrate`, `witness`, `compare`, `query`, `trust`, `rotate`,
`cluster`, `anchor`, `nonexistence`, `key`, `evidence`); all 12
present in
`src/main/resources/META-INF/services/io.onde.cli.spi.OndeSubcommand`.
`onde-witness/witness-cli` has only the `WitnessCli` entry point
(no subcommand dispatcher). **Result: 0 findings.**

**Phase 7 — test-only callers (artifact has callers but only in
src/test).** Folded into F-19: the witness anchor scaffolding's only
remaining callers were `TimeAnchorSchedulerTest` and
`SpiResolverTest`, both deleted / updated as part of the F-19
closure. No further test-only-caller anti-patterns surfaced.
**Result: 0 incremental findings.**

**Total findings:** 1 (F-19) closed inline. Phase 3 carries a
sample-triage caveat noted above.

**Spec patches.** v3.1.4 → v3.1.5 (F-19 closure narrative added to
§2 + new D50.13 SPEC_DECISIONS entry).

**Repos affected.** `onde-witness` (deletions + WitnessServerConfig
edit + sales-demo YAML edit), `onde` (spec + SPEC_DECISIONS +
findings.md). No changes to `onde-store`, `onde-cli`, `onde-verify`,
`onde-protocol`, `onde-sdk-java*`.

**Disposition.** CLEAN under fix-when-surfaced policy: 1 finding
surfaced, 1 closed; no deferred follow-ups.

## F-STORE-QUERY — Store readability surface for client queries (2026-05-13)

Recon source: `/tmp/store-query-recon.md` (2026-05-13). Read-only
investigation of the gRPC, RocksDB, event metadata, baseline
performance, SDK tag mechanism, and replication surfaces relevant to
the hypothesis "can Store serve as a queryable read layer for client
workflows beyond chain walking?". Three structural findings recorded
below. Each has an explicit deferral disposition and a customer-signal
trigger; none are bugs against v0.1.0 — they characterise the boundary
of what Store can serve today vs. what would require additional work.

### F-STORE-QUERY-1 — gRPC layer over existing QueryBuilder (bounded)

**State.** `RocksDbIndex` (D45) + `QueryBuilder` are implemented,
tested, and exercised synchronously with every `Append` (included in
the 463 eps / p99 5.85 ms in-JVM 3-node REGIONAL baseline at
`cluster-coordination-baseline.json`). Three queryable dimensions are
already covered by dedicated column families: `event_type + HLC`
(`cf_type_time`, prefix scan), `producer_seq` range (`cf_seq`), and
`schema_hash + HLC` (`cf_schema`). All three are reachable only
in-JVM; no gRPC route enveloppes them. `OndeNodeService` exposes one
client-facing read RPC today, `Pull`, which walks a producer chain
from a hash bounded by `max_events` + `max_bytes`.

**Disposition.** Defer to v0.1.x. Customer-signal-driven.

**Trigger.** First pilot requests programmatic query of an Onde
archive beyond chain walking via `Pull`. Likely shape: dashboards of
audit events, batch compliance reports, integration with a customer's
GRC tool.

**Architectural implications.** Bounded work: gRPC proto definition,
service handler, integration test, and (if invariants require it)
cross-impl harness coverage for the new request/response messages.
No new index engine. No wire format change to `OndeEvent`. The
existing `28/28` byte-identical cross-impl harness covers proof
artefacts, not service RPCs, so the byte-identical guarantee is not
affected.

**Effort estimate.** 4-8h for proto + handler + happy/sad-path
integration test. Excludes any read-latency baseline characterisation
(see Risk below).

**Risk.** No read-latency baseline exists for `QueryBuilder.execute()`
or for `Pull` (Q4 UNKNOWN). Before committing to a read-side SLA in a
pilot contract, measure wall-clock under realistic event volumes
(target corpus: ≥1M events across ≥10 segments, mixed event types).
Without this, the architectural decision is unblocked but commercial
commitments are not.

### F-STORE-QUERY-2 — Business-tag filtering (non-bounded)

**State.** Tags exist as separate signed events on a sibling
`tags/{producerId}` chain (T17). `TagEvent` proto fields are `name`
(free-text, alphanumeric + hyphens, ≤64 chars per `TagName.java`
regex), `target_chain`, `target_hash`, `note`, `signed_by`. No
key/value support. No server-side index — neither in `RocksDbIndex`
nor as a separate column family in `CasStore`. No client-facing RPC
for tag discovery. Producer-side `TagRegistry.lookup(name)` and
`list()` do full chain walks. SDK has no write-time `.tag(...)`
ergonomics — tags are an operator-level checkpoint mechanism
(e.g. `year-end-2025`), not a per-event labelling system.

**Disposition.** Defer to v0.2+. Customer-signal-driven. Design
document required before implementation.

**Trigger.** Pilot in pharma supply-chain, aviation maintenance, or
similar domain explicitly requires filtering events by a business
identifier (`aircraft_tail`, `batch_id`, `case_id`) at query time,
not as a post-hoc external join.

**Architectural implications.**

- Adding key/value tag fields to the `OndeEvent` envelope is a
  **wire format change** → bump cross-impl harness (Java + Python +
  WASM byte-identical) → renegotiate the `28/28` byte-identical
  guarantee. Non-bounded.
- Indexing existing `TagEvent.name` payloads server-side (e.g. a
  new `cf_tag_target` column family populated when a TagEvent is
  observed on a `tags/{producerId}` chain) is bounded but the
  expressive ceiling is still 64-char alnum + hyphens with no
  `key=value` shape — so customers wanting `aircraft_tail=N777UA`
  semantics must encode the predicate inside the `name` string.
- Building a label-index entirely outside the protocol decouples the
  problem from the cross-impl harness but adds operational surface
  (a separate index store with its own consistency and recovery
  story).

**Effort estimate.** Range: 30h (constrained server-side indexing of
existing tag payloads, retaining the 64-char `name`) to 80+h (wire
format extension of `OndeEvent` envelope + cross-impl harness
renegotiation). Either path requires a design document covering tag
semantics, signing/authority model, and query language before code.

### F-STORE-QUERY-3 — Read replicas / scale-out (architectural)

**State.** All client reads route to the primary. Backups reject
client `Pull` and `Append` with `UNAVAILABLE` until promotion
(`BackupNodeServiceImpl.java:240-248`). The `writeLock`
(`OndeNodeServiceImpl.java:97`) is write-only — `Pull` and
`Heartbeat` do not acquire it — so adding read traffic on the
primary does not contend with the append path at the lock level.
RocksDB LSM iterators are concurrent with writes by design. No
read-latency baseline measured at any concurrency level. No snapshot
isolation on `QueryBuilder` (RocksDB `ReadOptions` defaulted, no
`setSnapshot()`).

**Disposition.** Defer to v0.2+. Customer-signal-driven. Performance
characterisation required before any architectural decision.

**Trigger.** Pilot deploys a public-facing query API with sustained
concurrency beyond low-frequency operator dashboards (rough
threshold: >10 concurrent pulls sustained, or aggregations that
return millions of hashes).

**Architectural options.**

- Re-fence the `promoted` flag in `BackupNodeServiceImpl` to allow a
  read-only mode on backups (a backup serves `Pull` from its
  replicated state without accepting `Append`). Requires reasoning
  about replication-lag visibility — a customer reading from a
  backup may see a chain head a few hundred ms behind the primary.
- Build a separate read-replica cluster that follows replication but
  is operationally independent (its own etcd, its own promotion
  story, no failover responsibility). More complex deployment;
  cleaner consistency story.
- Accept primary-only reads with documented concurrency limits and
  back-pressure semantics; suitable if pilots stay in the
  operator-dashboard regime.

**Effort estimate.** 60+h for any option. Design document and
realistic-load perf characterisation required.

### Surfaced separately (out of scope for F-STORE-QUERY)

Items recorded in `/tmp/store-query-recon.md` "Surfaced separately"
section. Each is independent of F-STORE-QUERY-1/2/3 and would
trigger independently:

- `OndeNodeServiceImpl.replicate()` is a stub
  (`OndeNodeServiceImpl.java:535`); the receiver-side implementation
  lives in `BackupNodeServiceImpl`. Possible drift between proto and
  implementation, not investigated.
- `IndexManager.inferEventType()` returns empty string for
  non-lifecycle events during rebuild from chain
  (`IndexManager.java:136-141`); event_type may be lost on first
  rebuild unless persisted via `IndexEntry` events on disk (D45.2
  "index-as-chain"), which was not verified.
- No cancellation / timeout / pagination on `QueryBuilder.execute()`;
  a query returning millions of hashes can block its caller thread.
- `cf_segment_meta` (D43 sealed-segment snapshot) and `cf_segments`
  (segment metadata) appear to overlap partially; not investigated.
- The 463 eps / p99 5.85 ms baseline runs with `tlsEnabled(false)`
  (`ThreeNodeClusterIntegrationTest.java:108`). TLS overhead listed
  as a placeholder in `performance.md`.
- `ContentRef` (OCR1), `CompoundEvent` (OCP1), and
  `KeyCompromisedEvent` (OKC1) are payload types recognised by
  magic-byte prefix but not indexed in any of the three RocksDB
  query column families.
- Multi-node cross-machine baseline deferred: the Docker harness in
  `onde-store/benchmarks/in-jvm-baseline.md:88-122` documents four
  blocking gaps (no `onde-loadgen` image, Store image not published,
  HTTP `/health` endpoint missing, env-var config adapter absent).

**Disposition.** No spec patch. No code change in this entry —
recon-only. Findings F-STORE-QUERY-1/2/3 are deferral records, not
work items; they activate when their respective triggers fire.
