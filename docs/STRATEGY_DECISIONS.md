# Onde — Strategy Decisions (locked)

This document is the canonical record of Onde's locked strategic decisions: licensing, distribution,
naming, sales motion, and pricing posture. Every other repository in the bundle (READMEs,
spec, audits, prompts) defers to this file when the two disagree.

**Status:** authored 2026-05-08 by reconstruction from secondary sources. Locked across all
visible references; future revisions go through a numbered amendment at the bottom of this file.

**Companion documents.** `docs/SPEC_DECISIONS.md` is the chronological technical decision log
(D1–D41+). This file (`STRATEGY_DECISIONS.md`) is the strategic decision log — licensing,
distribution, sales, and naming choices that the technical decisions inherit. Together they are
the two sources of truth the rest of the codebase cross-references.

**License of this file:** CC-BY-4.0 (prose) + Apache 2.0 (any code samples), matching the
parent `onde` meta-repo.

---

## 1. Naming and identity

### S1 — Vision and platform identity (rewritten 2026-05-10, prompt 09.12 v2)

> **S1 — Vision and platform identity.** Onde provides
> tamper-evident event integrity infrastructure: cryptographic
> primitives that make tampering with business-critical event
> records structurally detectable, with verification independent
> of any vendor's continued cooperation. The platform identity is
> deliberately broad ("event integrity infrastructure") because
> the underlying primitive serves multiple manifestations of the
> same problem class — fraud investigation, audit defense, AI
> decision traceability, supply chain integrity, B2B dispute
> resolution, regulated workflows. Commercial wedge selection is
> sequenced (S20); the platform identity stays stable across
> wedges.

**Predecessor content (acronym).** The pre-09.12-v2 S1 entry recorded the
"Onde stands for **Open Notarization for Distributed Events**" acronym claim.
That claim is preserved in `docs/onde_technical_spec_v3.0.md` cover page +
§1.2, in the meta-repo `README.md` headline, and in customer-facing legal
preamble templates. It is no longer the load-bearing strategic decision at
S1 because the five-review synthesis (2026-05-10) determined that platform
identity, not acronym derivation, is the strategic anchor at this slot. The
acronym remains the canonical expansion of the product name; it has simply
been demoted from "strategic decision" to "spec convention."

### S2 — Maven groupId convention

**Decision.** All artifacts published to Maven Central use the groupId
**`ma.aryamind.onde`**.

The historical groupId `io.onde` was migrated in prompt 07.01 (claimed via DNS TXT on
`aryamind.ma`). Proprietary modules retain their pre-migration `io.onde:*` artifactId where
already published in private channels (`io.onde:store-server`, `io.onde:onde-cli`,
`io.onde:onde-sdk-java-pro`, `io.onde:witness-server`, `io.onde.adapters:adapters-*`). The
divergence is intentional: only the open-layer artifacts touch Maven Central, and only the
Maven Central namespace is verified by Sonatype against `aryamind.ma`.

**Apache 2.0 open layer (Maven Central):** `ma.aryamind.onde:onde-protocol`,
`ma.aryamind.onde:onde-verify`, `ma.aryamind.onde:onde-sdk-java-core`.

**Proprietary commercial layer (private only):** legacy `io.onde:*` groupIds; never published
to Central.

### S3 — GitHub organisation and DNS

**Decision.**
- GitHub org: **`github.com/aryamind-tech/`** (the `aryamind-tech` org owns every Onde repo).
- Public domain (interim): **`aryamind.ma/onde`** until `onde.io` is acquired.
- Static verifier site: **`verify.aryamind.ma`** (Cloudflare Pages target; flips to
  `verify.onde.io` post-acquisition via single DNS update).

The `onde.io` domain is **not yet acquired** as of this writing. Every reference to
`onde.io` / `verify.onde.io` in older docs must be read as forward-looking; current
reality is the `aryamind.ma` substitution.

### S4 — Module GitHub-repo and license-tier mapping

The full per-module table is locked at §6 below. The headline split:

- **Open (Apache 2.0)** — `onde-protocol`, `onde-verify`, `onde-verify-wasm`,
  `onde-sdk-java` (publishing artifact `onde-sdk-java-core`), `onde-verify-python`.
- **Commercial (proprietary)** — `onde-witness`, `onde-store`, `onde-cli`, `onde-adapters`,
  `onde-connect`, `onde-contracts`, `onde-sdk-java-pro`.
- **Meta** — `onde` (CC-BY-4.0 prose + Apache 2.0 code samples).

---

## 2. License model

### S5 — Commercial positioning for v0.1.0 (rewritten 2026-05-10, prompt 09.12 v2)

> **S5 — Commercial positioning for v0.1.0.** Onde's v0.1.0
> commercial wedge is fraud-investigation evidence and audit
> defense, with insider-threat resilience as the differentiator
> from existing detection and audit tooling. Surface positioning
> uses the language of evidence ("tamper-evident,"
> "cryptographically defensible," "evidence-grade integrity")
> rather than the language of detection. The differentiation
> sentence is: "Fraud detection systems tell you something
> suspicious happened. Onde helps prove what actually happened."
> The anchoring question is: "When something goes wrong, can you
> prove your records were never altered?" Avoided language:
> "anti-fraud platform" (wrong competitive set against ML/scoring
> vendors), "court-admissible" or "litigation-ready" (legal
> overreach), "audit trail" alone (undersells evidence
> dimension).

**Predecessor content (license gradient).** The pre-09.12-v2 S5 entry
recorded the two-layer license gradient (Apache 2.0 open verification +
proprietary commercial generation). That decision is preserved verbatim
below as **S5.1 — Two-layer license gradient (preserved decision)**;
the renumbering reflects the five-review synthesis verdict that
"commercial positioning" is the load-bearing strategic decision at the
S5 slot, with the licensing gradient being the implementation answer
to that positioning rather than a peer-level decision. Code, READMEs,
and prior cross-references that point to "S5" for license-gradient
material now resolve via S5.1.

### S5.1 — Two-layer license gradient (preserved decision)

**Decision.** Onde adopts a **two-layer license gradient**:

1. **Open verification layer (Apache 2.0).** Everything required to *implement, embed, or
   audit* a compatible verifier — including the protocol definition, the verifier libraries,
   the WASM verifier, the cross-impl Python verifier, and the basic Java SDK with the
   `EventSigner` reference primitive.

2. **Commercial generation layer (proprietary).** Everything that *operates the system at
   scale*: the proof-generation service (Witness), the verifiable event store (Store),
   the operator CLI, the input adapters, the cross-org protocol (Connect), the verifiable
   execution module (Contracts), and the production-grade SDK extensions (SDK Pro).

The two layers communicate through an open protocol (`onde-protocol`) and an open file format
(`.owp`, defined in `onde-verify`'s `OWP_SPECIFICATION.md`). Customers can swap any commercial
component for an in-house implementation without breaking the verification path.

**Rationale.**
- Open verification removes the lock-in objection that kills enterprise infrastructure deals.
  Auditors, regulators, and customers can verify proofs without needing a commercial
  agreement with Aryamind. The "verify independently, no vendor trust required" pitch
  collapses if the verifier is itself proprietary.
- The protocol must be open for the ecosystem to work: SDKs in any language, third-party
  verifiers, customers verifying events forever even after Aryamind ceases to operate.
- Commercial value lives in the *generation* path: durability, replication, ordering,
  aggregation, key management, operational sophistication. That's the engineering work
  customers pay for.

**The "PDF reader vs invoice generator" analogy.** A free PDF reader enables sales of
commercial PDF generators by removing the friction at the receiving end. Same here: a free
verifier enables sales of commercial generators.

### S6 — Reverted: BUSL → proprietary commercial

**Decision.** The earlier plan to license commercial modules under **Business Source License
1.1 (BUSL)** has been reverted. Commercial modules now ship under a **proprietary commercial
license** — source-available to paying customers under NDA, never auto-converting to open
source.

**Rationale.** BUSL's auto-conversion to Apache 2.0 after a Change Date (typically 4 years)
was attractive in theory but undermined the long-term commercial moat in practice. Customers
pay for operational sophistication and ongoing support, not for code secrecy *per se* — but
guaranteeing the code becomes open in 4 years complicates customer engagements (do
new-as-of-2030 customers need to re-license? Does the auto-conversion happen mid-pilot? How
do enterprise procurement teams interpret the BUSL clauses?).

The proprietary commercial license sidesteps these questions:
- **Source available** to paying customers under NDA — they can read, audit, fork internally
  for their own use.
- **No auto-conversion**: Aryamind retains the option to open-source any module at any time
  by explicit decision (e.g., if a module is deprecated and ongoing maintenance becomes
  impractical), without making that the default trajectory.
- **Distribution restriction**: paying customers receive the binary via private direct
  delivery; redistribution is prohibited.

**Implementation status.** Per finding "09.03 — major LICENSE drift across commercial repos
(2026-05-08)" in `docs/findings.md`, the LICENSE files in every commercial repo were flipped
from Apache 2.0 / placeholder to the proprietary commercial template during prompt 09.03. The
proprietary commercial template has not yet been attorney-reviewed; review with a qualified
attorney is gated before any customer agreement is signed.

**Stale BUSL references.** Older docs (older READMEs, older audit references, older spec
versions) still mention BUSL. Those references are stale; the proprietary commercial license
overrides. Spec v3.0 (per prompt 09.04) removes BUSL references from the canonical spec
text.

### S7 — Meta-repo and documentation license

**Decision.** The `onde` meta-repo uses **CC-BY-4.0** for prose and **Apache 2.0** for any
embedded code samples. This dual license matches the meta-repo's role: the prose is the spec
and architectural overview (commons-licensable so external sites can quote), and the code
samples must be implementable without licensing friction.

The `onde-verify-python` repo follows the same gradient as the open layer: Apache 2.0 even
though the Python verifier is currently a validation-gate test artifact rather than a
commercial product.

---

## 3. Distribution model

### S8 — Open layer distribution

**Decision.** Open-layer artifacts publish to:

- **Maven Central** as `ma.aryamind.onde:*` (after the validation gate per §5.4 below).
  Affected artifacts: `onde-protocol`, `onde-verify`, `onde-sdk-java-core`.
- **GitHub Releases** for any standalone binary deliverable (the open-source CLI jar in
  `onde-verify` at minimum). Affected artifacts: `onde-verify-*-cli.jar`.
- **Static site hosting** (Cloudflare Pages) for the WASM verifier at `verify.aryamind.ma`.
  Affected artifacts: `onde-verify-wasm`.

All open-layer artifacts are **GPG-signed**. The Aryamind release key fingerprint is
**`4E31F70388F04EA8`** (full key in `onde-protocol/docs/release-gpg-key.md`). Customers
verify downloads with `gpg --verify` before trusting any artifact.

### S9 — Commercial layer distribution

**Decision.** Commercial-layer artifacts ship via **private direct delivery only** to paying
customers under contract:

- **Private container registry** (per-customer or per-tenancy), OR
- **Signed `docker save` tar archives** delivered out-of-band (via secure transfer).

Customer choice between the two channels is per-engagement. Both produce the same image
content; the channel difference is operational (registry pull vs offline tar load). Signed
means the tar carries a detached GPG signature using the same `4E31F70388F04EA8` release key.

The public GitHub repos for commercial modules exist for SCM linkage from the commercial
license agreement, NOT as a self-service download channel.

### S10 — Explicit non-distribution channels

**Decision (locked, no exceptions).**

- **No public Docker Hub at any tier.** Neither open nor commercial Onde modules are
  published to `hub.docker.com`. This includes the open-source verifier — the WASM
  verifier site is the public verifier delivery channel; the standalone Java verifier
  publishes to Maven Central + GitHub Releases. The Witness Docker images are commercial
  artifacts and ship via §S9 only.

- **No Maven Central for commercial modules.** The proprietary `io.onde:store-server`,
  `io.onde:onde-cli`, `io.onde:onde-sdk-java-pro`, `io.onde:witness-server`,
  `io.onde.adapters:adapters-*` artifacts are NOT published to Maven Central. Customers
  pulling these via Maven do so against a private Aryamind-hosted Maven repository.

- **No public-tier free download** of commercial modules. The commercial repos exist on
  GitHub for SCM, audit, and reference under NDA — they are never the binary delivery
  channel.

**Rationale.** Public Docker Hub presence implies free download eligibility, which is
inconsistent with proprietary commercial licensing. Maven Central explicitly disallows
artifacts under licenses that restrict redistribution. Both channels would force concessions
that conflict with the commercial moat.

### S11 — Validation gate gating publication

**Decision.** No artifact at any tier publishes to its public channel until the
**validation gate** (prompt 09.07 alignment audit) passes. Specifically:

- `0.1.0` does NOT publish to Maven Central, GitHub Releases, the static site, or
  customer registries until 09.07 confirms code-spec alignment.
- Artifacts in this state are tagged `0.1.0-SNAPSHOT` and built locally with `mvn install`.
- The Cloudflare Pages workflow (`.github/workflows/deploy-verify-site.yml`) is committed in
  **dormant form** (`workflow_dispatch`-only) per 07.03. It activates after the validation
  gate passes and Cloudflare secrets are configured.

**Rationale.** External readers (customers, auditors, partners, third-party implementers)
trust the spec as the canonical source. If the spec is wrong, the validation gate produces
meaningless findings, which means published artifacts may not match their documentation.
The gate is the trust anchor for "what we publish matches what we document."

---

## 4. Sales motion

### S12 — Commercial-MVP composition: two parallel entry pitches (updated 2026-05-10, prompt 09.12 v2)

**Decision.** The sales motion has **two parallel entry pitches**, depending on the
prospect's existing infrastructure. Both pitches are wedge-level (per S20's
wedge-then-platform expansion logic) — they instantiate the same evidence-infrastructure
platform identity (S1) for two different deployment shapes. Surface language follows S5
(evidence framing, not detection framing).

**Witness wedge — augment existing event infrastructure.**
- Framing: **cryptographic anchoring of existing event streams to produce tamper-evident
  evidence files (`.owp` format) for fraud investigation and audit defense.**
- Target: prospects with existing Kafka (or similar) who need to add cryptographic
  verifiability without replacing their event infrastructure.
- Product: Onde Witness reads events from the existing Kafka cluster, signs them, and
  produces `.owp` proof files in customer-owned storage.
- Application changes required: none. Witness sits next to Kafka, reads only.
- Pilot pricing: **€15-30K** for a 1-week, 1-Kafka-topic engagement that delivers working
  `.owp` proofs verifiable by the customer's auditor.
- Conversion to multi-year: typically **€30-100K/year**.

**Store wedge — greenfield verifiable event store.**
- Framing: **tamper-resistant data infrastructure with native evidence generation;
  application writes are cryptographically chained at the source.**
- Target: prospects building greenfield who want a verifiable event store as their primary
  event infrastructure, not as augmentation.
- Product: Onde Store. Applications integrate via the Onde SDK and write events directly to
  Store. Strong durability (sync replication with fencing), causal ordering, exactly-once
  aggregation, queryable history.
- Application changes required: SDK integration into producer code paths.
- Pilot pricing: **€50-100K** for a focused engagement that delivers a working 3-node
  cluster integrated with one customer producer.
- Conversion to multi-year: typically **€100K+/year**.

**The two pitches are parallel, not sequential.** Most prospects fit one wedge clearly. A
prospect with existing Kafka who is *not* contemplating greenfield should hear the Witness
wedge first; a prospect designing a new system should hear the Store wedge first. Cross-sell
between the two happens later (a Witness customer building a new system can adopt Store; a
Store customer needing to augment a legacy Kafka cluster can adopt Witness alongside).

**Pricing posture (informational).** Anti-fraud / evidence positioning typically supports
2-3x premium over audit-compliance positioning because buyers benchmark against fraud loss
or litigation exposure rather than compliance budget. The existing pilot bands (€15-30K
Witness, €50-100K Store) hold for v0.1.0; revisit after 2-3 paying pilots have informed
actual willingness to pay. Pricing changes are explicitly out of scope for 09.12 v2 and
deferred to post-pilot revenue signal.

**Wedge vs platform.** S12 describes the v0.1.0 wedge composition. The wider platform
identity (S1) is broader; the wedge-then-platform expansion path is locked in S20.

### S13 — Three deployment tiers

**Decision.** Onde supports **three deployment tiers**, each with a distinct customer
profile (per `docs/architecture.md`):

| Tier | Name              | Used when                                               | Pricing band              |
|------|-------------------|---------------------------------------------------------|---------------------------|
| 1    | Augmentation      | Existing Kafka, need verifiability without replacing   | €15-30K pilot, €30-100K/yr |
| 2    | Full              | Greenfield, want native verifiable storage             | €50-100K pilot, €100K+/yr  |
| 3    | Verification-Only | Receiver of `.owp` files, no active producer            | Free (Apache 2.0)          |

Tier 3 is the open-source verifier path. It's free and explicitly supported as a deployment
mode (auditors, downstream consumers, regulatory recipients). Tier 3 is also how the Witness
and Store wedges build awareness — "your auditor will use the same open-source CLI to verify
the proofs you generate."

### S14 — Sales sequence (entry → upsell → expansion → niche)

**Decision.** The product portfolio has a **deliberate sales sequence**:

1. **Verify (open, free)** — builds awareness and removes the trust objection.
2. **Witness (commercial, entry)** — first paid product for prospects with existing Kafka.
3. **Store (commercial, upsell)** — bigger commitment, native verifiable storage.
4. **Connect (commercial, post-MVP, enterprise expansion)** — cross-organisation event
   exchange between two customers who already have Onde.
5. **Contracts (commercial, post-MVP, niche high-value)** — verifiable execution; specialty
   sale to customers with deterministic-execution requirements.

This is not a forced funnel — a Store customer might never need Witness, and most customers
won't need Connect or Contracts. But the sequence orders the products by entry-cost and
adoption-effort, which lets sales conversations align to where the prospect is in their
journey.

### S15 — Source available under NDA

**Decision.** Paying customers receive **source access** to the commercial modules they
license, under a **mutual NDA**. They can:

- Read the source for due-diligence and security review.
- Build their own internal binaries from source.
- Fork internally for emergency patches when official support response time is too slow.
- Reference the source in their internal documentation.

They cannot:

- Redistribute the source publicly.
- Build derivative commercial products that compete with the licensed Onde modules.
- Continue using the source after the license terminates.

**Rationale.** Enterprise procurement teams increasingly require source access for security
review. Refusing it loses deals. Granting it under NDA preserves the commercial moat (the
moat is operational sophistication + relationships + ongoing support, not protocol
secrecy).

---

## 5. Versioning and stability

### S16 — Pre-1.0 commitment

**Decision.** Every Onde module is currently in pre-1.0 (`0.x.y`). Per semver, the `0.x`
range allows breaking changes between minor versions, but Onde minimises breaking changes
even in pre-1.0:

- Breaking changes are flagged in release notes.
- Where possible, deprecated APIs ship in a prior minor version before removal.
- Customers in production pilots receive **advance written notice** via direct delivery
  channels before any breaking change ships.

The full versioning policy is at `docs/VERSIONING.md`.

### S17 — 1.0.0 commitment

**Decision.** The `1.0.0` release for each module commits to:

- **Public API stability** — no breaking changes within a major version.
- **Long-term support window** — duration decided per-module before `1.0.0` ships.
- **Minimum 6 months notice** before any major version bump.

Public API surface is defined per-module:
- `onde-protocol` — every public type in `io.onde.protocol.*`.
- `onde-verify` — every public type in `io.onde.verify.*`.
- `onde-sdk-java-core` — every public type in `io.onde.sdk.*` (excluding `io.onde.sdk.pro.*`).
- `onde-store` — every public type in `io.onde.store.*` **excluding** `io.onde.store.internal.*`
  (per D6 / D41 in `docs/SPEC_DECISIONS.md`; classification at
  `onde-store/docs/api-classification-FINAL.md`).
- `onde-witness` — the YAML configuration schema + the `.owp` output file format.

### S18 — Spec compatibility commitment

**Decision.** A spec at version `vX.Y` commits that:
- Verifiers conformant with `vX.Y` accept all `.owp` files produced by any `vX.Z` writer
  (any minor version of the same major).
- A new major (e.g., `v2.0` → `v3.0`) is permitted to introduce backward-incompatible wire
  format changes, but in practice the .owp wire format aims to remain backward-compatible
  across major spec revisions to protect long-term verifiability of archived proofs.
- `.owp` files produced before the v1 spec freeze (any pre-launch experiments) carry no
  compatibility commitment; they are NOT customer-shippable.

Spec v3.0 (per prompt 09.04) is documentation-only — the wire format and cryptographic core
are unchanged from v2.3. v3.0 verifiers accept v2.3 `.owp` files without configuration.

---

## 6. Module classification (locked)

The full per-module table:

| Module             | Repository           | License         | Distribution                        | MVP Status          |
|--------------------|----------------------|-----------------|-------------------------------------|---------------------|
| onde-protocol      | onde-protocol        | Apache 2.0      | Maven Central (post-validation gate) | v1                 |
| onde-verify        | onde-verify          | Apache 2.0      | Maven Central + GitHub Releases     | v1                  |
| onde-verify-wasm   | onde-verify-wasm     | Apache 2.0      | Static site (verify.aryamind.ma)    | v1                  |
| onde-sdk-java-core | onde-sdk-java        | Apache 2.0      | Maven Central                       | v1                  |
| onde-verify-python | onde-verify-python   | Apache 2.0      | None (validation-gate test artifact)| validation gate     |
| onde-witness       | onde-witness         | Proprietary     | Private direct delivery             | v1 (Kafka adapter)  |
| onde-store         | onde-store           | Proprietary     | Private direct delivery             | v1                  |
| onde-cli           | onde-cli             | Proprietary     | Private direct delivery             | v1                  |
| onde-adapters      | onde-adapters        | Proprietary     | Private direct delivery             | v1 (Kafka only)     |
| onde-sdk-java-pro  | onde-sdk-java-pro    | Proprietary     | Private direct delivery             | placeholder (post-MVP)|
| onde-connect       | onde-connect         | Proprietary     | Private direct delivery             | post-MVP            |
| onde-contracts     | onde-contracts       | Proprietary     | Private direct delivery             | post-MVP            |
| onde (meta)        | onde                 | CC-BY-4.0 + Apache 2.0 | GitHub (public)              | v1 (docs only)      |

**Notes.**
- "v1" = ships in the MVP launch wave (`0.1.0`).
- "post-MVP" = on the roadmap; placeholder repository today; activated when a paying customer
  drives the requirement.
- `onde-adapters` ships only the Kafka bridge in v1; Postgres CDC, S3, webhooks, and others
  activate post-MVP customer-driven.
- `onde-sdk-java-pro` ships **as a placeholder only** in v1. The repository exists for the
  package layout and minimal scaffolding (27 tests carried over from the pre-split SDK). All
  named "Pro" features are post-MVP.

**Validation gate dependencies.** The Maven Central, GitHub Releases, and static-site
publication for v1 artifacts is gated on prompt 09.07 (alignment audit). Until 09.07 passes,
all artifacts are `0.1.0-SNAPSHOT` built locally with `mvn install`.

---

## 7. The Four Principles (architectural anchor)

These are the foundational architectural commitments behind the technical spec. They are
strategic in the sense that they define what Onde is and what Onde isn't. Code, spec, and
sales must align with all four.

1. **Producer owns log.** Events are written to the producer's local write path on the
   producer's own disk. No event leaves the producer without explicit replication.

2. **Consumer owns position.** The consumer tracks one piece of state — the SHA-256 hash of
   the last successfully processed event. No server stores consumer positions.

3. **Hash chain proves recorded history.** Every event id is the SHA-256 of a canonical
   preimage covering payload, parent hash, HLC, schema, and producer-key fingerprint. Any
   party verifies it independently.

4. **No coordinator on the data path.** Writes go to local disk. etcd coordinates
   infrastructure state — never data.

**Trust model.** Onde events are verifiable independently — anyone with the public key can
confirm that an `.owp` proof file is authentic and untampered, without trusting Aryamind,
without trusting the producer, without running any Onde infrastructure. This is the
load-bearing trust commitment behind every license, distribution, and sales decision in this
file.

---

## 8. Strategic moat

**Decision.** Onde's commercial moat is **operational sophistication + customer relationships
+ ongoing support**, NOT protocol secrecy.

This determines several downstream choices:

- The protocol is open (Apache 2.0) — any compliant implementation interoperates. There is
  no secret on-the-wire format that paying customers get and others don't.
- Commercial source is available under NDA (S15) — customers don't pay for code secrecy;
  they pay for operational guarantees.
- Documentation is open and detailed enough that third parties could implement compatible
  components. The barrier to building "Onde from scratch" is not the protocol — it's the
  multi-year work of getting the durability, replication, ordering, aggregation, and
  observability right.
- Commercial pilots focus on time-to-value (working `.owp` proofs in week 1) rather than on
  vendor lock-in.

**Risk acknowledgment.** This moat is sustainable as long as Aryamind continues to lead on
operational engineering and customer support. If the open layer is eventually re-implemented
by a competitor with comparable operational quality, the commercial layer is exposed. The
strategic response is to keep investing in the operational depth that customers actually pay
for, not to retroactively close the protocol.

---

## 9. Validation gate

**Decision.** Before any artifact ships to customers (open or commercial), the **validation
gate** must pass:

1. **Spec alignment audit** (prompt 09.07) — the technical spec must accurately describe the
   shipped code, with no documented features that don't exist and no shipped features that
   aren't documented.
2. **Cross-implementation verification** (prompt 09.06) — the Python verifier must produce
   byte-identical PASS/FAIL outcomes against the same `.owp` test corpus as the Java
   verifier. Divergences are spec gaps, not implementation bugs.
3. **License-boundary audit** (prompt PO.03 + ongoing) — every Apache 2.0 module must have
   zero compile-time dependencies on proprietary modules. Per-module test runs must pass.
4. **Per-file copyright header sweep** (prompt PO.02) — every source file must carry the
   correct license header for its module's tier. Resolved 2026-05-08.
5. **LICENSE / NOTICE files at repo roots** (prompt 09.03) — every repo must carry the
   correct LICENSE and NOTICE files. Resolved 2026-05-08; commercial template pending
   attorney review.
6. **README customer-facing accuracy** (prompt 07.04) — every customer-facing README must
   describe the module's actual current state, not historical or aspirational state.
   Resolved 2026-05-08.

The gate runs end-to-end for the v1 launch wave. Subsequent releases run a subset (07.04
README review + 09.06 cross-impl + 09.07 alignment) per release rather than the full sweep.

---

## 10. Decision log (this file)

This file is locked except via numbered amendments. Format for amendments:

```markdown
## SX — One-line title (RESOLVED YYYY-MM-DD)

**Date:** YYYY-MM-DD.

**Change:** what was modified.

**Rationale:** why.

**Affected:** which other docs / repos require an update.
```

Existing amendments (none yet — this is the v1 lock). Future strategy decisions add S19, S20,
… here, with a corresponding entry in `docs/SPEC_DECISIONS.md` if the strategy decision drove
a downstream technical decision.

---

## 11. Five-review synthesis additions (2026-05-10, prompt 09.12 v2)

The following decisions were added after the post-09.06.5 five-review synthesis. They lock
the strategic positioning that emerged once the v0.1.0 commercial layer (D44–D47, D49–D52)
landed. Each entry is load-bearing for downstream prompts (10.01 marketing copy,
10.04 customer-onboarding playbook, the §13 deferred-features narrative in the spec).

### S20 — Wedge-then-platform expansion logic

> **S20 — Wedge-then-platform expansion logic.** Onde's
> commercial maturation follows the historical pattern of durable
> enterprise infrastructure: defensive-necessity wedge first
> (fear-driven purchase, post-incident urgency, executive
> budget), platform/coordination role later (workflow assumption,
> bilateral verification, multi-party adoption). v0.1.0 ships the
> defensive-necessity wedge (fraud investigation, audit defense).
> v0.2.0 commits to bilateral coordination (Onde Connect — see
> §13 update). Subsequent platform extensions (AI decision
> traceability, supply chain integrity, B2B dispute resolution,
> regulated workflows) follow as customer-driven expansion paths
> validated by initial wedge revenue. The platform identity (S1)
> stays broad to keep these expansions natural rather than
> requiring repositioning.

### S21 — Deep strategic compass: institutional ambiguity reduction

> **S21 — Deep strategic compass: institutional ambiguity
> reduction.** Onde's underlying value proposition, beneath
> specific commercial framings, is reducing institutional
> ambiguity in systems where parties must agree on history under
> adversarial conditions. The cryptographic primitives are the
> implementation; trust independence and verifiable shared
> history are what the product delivers. This frame is
> internal-strategic, not buyer-facing. It informs feature
> prioritization, wedge selection, and expansion-path evaluation
> via the test: "Does this strengthen Onde's ability to reduce
> institutional ambiguity in disputed-history scenarios?" Roadmap
> drift is detected when proposed work fails this test.

### S22 — Language discipline across positioning layers

> **S22 — Language discipline across positioning layers.** Onde
> operates with deliberate language separation between layers:
> (a) buyer-facing surface positioning uses concrete, emotionally
> direct language anchored in specific painful moments;
> (b) internal strategic compass uses the deeper "institutional
> ambiguity" framing per S21; (c) technical documentation uses
> precise architectural terminology. Prose drift between layers
> is the failure mode — buyer-facing copy that uses internal
> compass language ("evidence substrate," "trust layer,"
> "verifiable reality") loses emotional immediacy and reads as
> philosophical-tech-company speak. Internal strategic
> documents that use buyer-facing copy lose the strategic
> precision that informs decision-making. Maintain the
> separation.

---

## References

- `docs/SPEC_DECISIONS.md` — chronological technical decision log (D1–D41+).
- `docs/findings.md` — overnight-run findings, including the canonical-encoding clarification
  and the proprietary-license drift catalogue.
- `docs/architecture.md` — three-tier deployment overview (1-pager for prospects).
- `docs/architectures/` — per-mode reference architectures (Augmentation, Full,
  Verification-Only) plus the comparison matrix and which-mode flowchart.
- `docs/VERSIONING.md` — semver policy and per-module stability commitments.
- `docs/RELEASE_NOTES_TEMPLATE.md` — release-notes structure that cross-references
  SPEC_DECISIONS entries.
- Per-module READMEs across all 13 repos — distribution, license, pilot pricing, and module
  purpose for each module. Authoritative for per-module customer-facing positioning.
- `onde-protocol/docs/release-gpg-key.md` — GPG signing key fingerprint for verifying
  downloaded artifacts.

---

## Reconstruction note

This file was authored on 2026-05-08 by reconstruction from the secondary sources listed
above, after the original `STRATEGY_DECISIONS.md` referenced across the codebase was found
to not exist on disk (`find / -name STRATEGY_DECISIONS*` returned no matches).

Every claim in this file is corroborated by at least one of: (a) an explicit decision in
`docs/SPEC_DECISIONS.md` (D21–D41), (b) an explicit cross-reference in `docs/findings.md`,
or (c) a public-facing README updated through prompts 07.04 / 09.03 / PO.02 / PO.03. Sources
of unique claims:

| Claim                                                | Primary source                                 |
|------------------------------------------------------|------------------------------------------------|
| Onde acronym                                         | `onde/README.md` line 3                        |
| Two-layer license gradient                           | `SPEC_DECISIONS.md` D21                        |
| Reverted BUSL → proprietary                          | `findings.md` "09.03 — major LICENSE drift"    |
| GroupId convention `ma.aryamind.onde`                | `findings.md` "07.04 — README drift catalog"   |
| GitHub org `aryamind-tech`                           | Same as above                                   |
| Domain `aryamind.ma/onde`                            | Same as above                                   |
| No public Docker Hub                                 | `findings.md` "07.04 — README drift catalog"; multiple READMEs |
| Witness wedge entry pricing €15-30K                  | `onde-witness/README.md`; `architecture.md`    |
| Store wedge entry pricing €50-100K                   | `onde-store/README.md`; `architecture.md`      |
| Three deployment tiers                               | `docs/architecture.md`; `docs/architectures/`  |
| Sales sequence Verify→Witness→Store→Connect→Contracts| `SPEC_DECISIONS.md` D21                        |
| The Four Principles                                  | `onde/README.md` "The Four Principles" section |
| Validation gate gating publication                   | `findings.md`; multiple READMEs                |
| GPG key fingerprint `4E31F70388F04EA8`               | `onde-protocol/docs/release-gpg-key.md`        |

If a reader of this file finds any claim NOT corroborated by the source listed, that is a
finding to surface to the spec author (Othman) for explicit ruling — `docs/findings.md` is
the right place to record it.
