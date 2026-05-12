# Witness Pilot Playbook

Internal operational playbook for delivering an Onde Witness pilot —
the **anti-fraud / audit-defense / regulatory-readiness wedge** for
prospects with existing Kafka (or Kinesis / Pulsar) who need to add
cryptographic verifiability to event streams without replacing their
event infrastructure.

This playbook is the operational counterpart to the Witness wedge as
defined in `STRATEGY_DECISIONS.md` S12 and the architectural framing
in `architectures/augmentation.md`. The Store pilot has its own
playbook at `store-pilot-playbook.md`; both share the discovery and
qualification stages (see `shared/discovery-qualification.md`) and
the operational primitives in `shared/`.

This is an internal document, not customer-facing marketing.
Templates that ARE customer-facing are in `templates/`.

---

## 1. Wedge identity

The Witness wedge produces **tamper-evident `.owp` evidence files
from existing event streams.** It is positioned as evidence
infrastructure for fraud investigation, audit defense, and
regulatory readiness — not as an event store, audit log, blockchain,
or SIEM. Surface-language rules per `STRATEGY_DECISIONS.md` S5 / S5.1
apply throughout customer interactions.

The differentiator: *fraud-detection systems tell you something
suspicious happened; Onde helps prove what actually happened.*
Insider-threat resilience — the property that the operator running
the system cannot backdate or alter records without leaving a
cryptographic break — is the differentiator from existing detection
and audit tooling.

Buyer profile: CFO, COO, Chief Risk Officer, General Counsel, or a
compliance officer is the budget owner. Technical sponsor is
typically an infra lead or staff/principal engineer. Customer's IT
team mostly observes during the pilot; Aryamind does the integration
work.

Tier-1 customer profiles (per the v0.1.0 strategic positioning work):

- Forensic accounting firms (audit defense, fraud investigation).
- Regulated financial services (capital markets compliance, insurance
  claims, asset-management audit trails).
- Pharma supply-chain integrity (lot/batch provenance for recall
  defense).
- Legal-tech (chain-of-custody for digital evidence).
- GovTech (public records integrity).

A prospect outside these segments is not automatically disqualified,
but should be flagged in the discovery summary so the deal is
evaluated with eyes open.

---

## 2. Engagement at a glance

| Dimension                  | Value                                       |
|----------------------------|---------------------------------------------|
| Duration                   | **1 week** end-to-end                       |
| Pilot fee                  | **€15-30K** fixed price                     |
| Scope                      | 1 Kafka topic, 1 Witness deployment, single environment |
| Aryamind effort            | ~3-5 person-days                            |
| Customer effort            | ~1-2 person-days (mostly observation)       |
| Deliverables               | Verifiable `.owp` files + redacted operator review |
| Conversion target          | €30-100K/year ongoing relationship          |

The 1-week timeline is firm. If the engagement spreads into 2 weeks
because of customer-side delays, that is acceptable; if Aryamind's
own work takes more than 5 days for a Witness pilot, something has
gone wrong in scoping.

---

## 3. Stage map

```
Discovery   →  Qualification  →  Proposal  →  Contract
   (shared)       (shared)         (per this playbook)
                                       │
                                       ▼
                              Kickoff (1h call)
                                       │
                                       ▼
                              Deployment (3-5 days)
                                       │
                                       ▼
                              Validation (1-2 days)
                                       │
                                       ▼
                              Pilot wrap-up (acceptance)
                                       │
                                       ▼
                              Conversion or graceful exit
```

Stages 1-2 (Discovery, Qualification) are documented in
`shared/discovery-qualification.md` and are common to both pilots.
The remainder is Witness-specific and covered below.

---

## 4. Stage 3 — Pilot proposal

**Owner:** Othman (Aryamind).
**Duration:** 3-5 business days from the discovery decision to send.
**Goal:** A concrete written proposal — scope, timeline, fixed-price
quote, acceptance criteria.

### 4.1 Witness pilot proposal template

Send as a PDF or signed-link Notion / Google Doc. Plain prose, no
marketing fluff. Length: 2-3 pages.

```markdown
# Onde Witness Pilot — [Customer Name]

## Context (3-4 sentences from the Discovery Summary)

[E.g. "[Customer] operates a Kafka cluster handling [N] events/day
of [domain] data. [Regulatory / audit / litigation / internal]
driver requires cryptographically defensible records of these
events for [audience]. Current evidence approach is [X], which is
[insufficient because Y]."]

## Pilot shape

A 1-week, 1-Kafka-topic Witness pilot delivering verifiable `.owp`
evidence files + a redacted operator review.

## In scope

- Onde Witness deployment in [customer environment, named].
- Witness consuming from [topic name].
- `.owp` output to [S3 bucket / filesystem path] under your control.
- Verification of generated `.owp` files using the open-source
  Java CLI verifier.
- License key delivery, GPG signature verification of binaries,
  configuration as code committed to your internal repo.
- Daily 15-minute sync calls during deployment days.
- Operator runbook adapted for your environment.
- Final acceptance review and signed acceptance document.

## Out of scope (explicitly)

- Multi-region deployment (single region for the pilot).
- SDK integration in producer applications (Augmentation Mode does
  not require this — Onde reads Kafka, no producer changes).
- Custom adapters beyond Kafka.
- Postgres CDC, Kinesis, or Pulsar adapters (Kafka only in v0.1.0
  for the Witness pilot).
- Browser-side verification of TSA-signed time anchors (Java CLI
  performs full anchor verification — see verifier-routing
  conversation at kickoff).
- Witness-side third-party time anchoring (removed in v0.1.0 per
  spec decision D50.13; storage-layer recipe addressed at kickoff
  if time attestation matters for your use case).
- Post-pilot ongoing support (covered by separate agreement if you
  proceed; the deployed software continues to operate against the
  pilot license through its expiry date).

## Acceptance criteria

The pilot is successful when ALL of the following are true:

- [ ] Onde Witness is running in [customer environment].
- [ ] `.owp` files are being produced from [Kafka topic] at the
      configured rotation cadence.
- [ ] A representative sample of generated `.owp` files verifies
      successfully via the Java CLI verifier (`onde-verify-cli`),
      independently runnable by your team.
- [ ] Your operations team can independently restart, reconfigure,
      and monitor Witness using the runbook delivered in the
      package.
- [ ] [Specific customer-defined criterion — e.g. "verify `.owp`
      files generated for Q3 transactions for the upcoming
      regulatory inspection on [date]"]

## Timeline

| Day      | Milestone                                                  |
|----------|------------------------------------------------------------|
| Mon (D1) | Kickoff call. Delivery package transmitted. Customer GPG-verifies. |
| Tue (D2) | License key installed. Witness deployed in customer environment. Smoke test. |
| Wed (D3) | Witness consumes from production topic. First `.owp` files emitted. |
| Thu (D4) | Verification dry-run with customer's auditor (or audit-team-equivalent). |
| Fri (D5) | Acceptance review, signed acceptance document, handoff. |

The schedule above assumes a Monday start and customer-side
availability throughout the week. Adjust to the customer's schedule
without expanding scope; if customer holidays or hand-offs push
deployment days back, the pilot stretches to 7-10 calendar days but
the work remains the same.

## Pricing

- **Pilot fee:** €[N]K fixed price (within €15-30K band, per
  scope).
- **Includes:** deployment, configuration, validation, runbook
  adaptation, 1-week support, acceptance documentation, evidence
  package.
- **Excludes:** customer-side infrastructure costs (your AWS / on-
  prem), customer-side personnel time, post-pilot ongoing support.
- **Payment terms:** 50% on contract signature, 50% on signed
  acceptance.
- **Optional reference discount:** 10-20% off in exchange for
  written permission to cite [Customer] as a public reference and
  use a quote in marketing material. Discussed during contract
  negotiation if appropriate.

## What this is NOT

- Not a perpetual license (proprietary commercial license terms
  apply per the LICENSE.txt in the delivery package).
- Not unlimited support (defined scope; out-of-scope work charged
  separately).
- Not a guarantee of post-pilot conversion (we both evaluate fit
  during the pilot and discuss next steps in the retrospective).
- Not a v1.0-stability commitment (Onde modules are pre-1.0; see
  `docs/VERSIONING.md` for the breaking-change protocol that
  applies to your deployment).

## Compliance + regulatory posture

For prospects with a compliance lead / DPO involved in the buying
decision:

- **Pre-attestation status.** Aryamind is pre-revenue; no SOC 2 /
  ISO 27001 / FedRAMP attestations at v0.1.0. The full posture
  document is at
  [`shared/compliance-posture.md`](shared/compliance-posture.md).
- **GDPR Article 17.** Onde's chain is append-only;
  [`shared/gdpr-considerations.md`](shared/gdpr-considerations.md)
  documents the customer-side patterns (reference-only on-chain,
  crypto-shredding) that make Onde GDPR-deployable. Particularly
  relevant for Witness `.owp` archives — pre-empt the discussion
  with the customer's DPO during Discovery.
- **Data residency.** v0.1.0 Witness writes `.owp` files to the
  customer's chosen S3 bucket or filesystem within the customer-
  chosen region. Aryamind does not host customer `.owp` archives.
  See [`shared/data-residency.md`](shared/data-residency.md).

## Documented v0.1.0 trade-offs

For full transparency before signature:

- **Producer-restart Merkle replay is O(N)** over the active
  segment. With 128 MiB segments and typical 1 KiB events, worst-
  case restart latency is ~100ms — acceptable for v0.1.0
  production workloads. If your sustained event rate makes
  restart latency a measurable operational concern, flag it now
  and we can scope the Merkle-checkpoint mitigation as a post-
  v0.1.0 follow-on. (Reference: spec decisions Q3 / F-7.)
- **Witness-side third-party time anchoring is removed** in
  v0.1.0 (spec decision D50.13). Time attestation for Witness
  `.owp` files in v0.1.0 is via storage-layer recipe (S3 Object
  Lock with external timestamping or equivalent); we'll cover
  this at kickoff if your use case needs it. Witness-side
  anchoring returns post-MVP behind a customer-driven OWP format
  bump.

## Verifier set — context for your audit team

The pilot delivers `.owp` files verifiable by three independent
implementations:

- **Java CLI** (`onde-verify`, Apache 2.0) — authoritative;
  shipped in your delivery package; what your auditors will
  install and run on their own laptops.
- **Python verifier** (`onde-verify-python`, Apache 2.0) — for
  integration into Python audit pipelines.
- **Browser WASM demo** (`verify.aryamind.ma`) — for sales /
  training; intentionally narrower scope.

For evidence-grade verification (audit, regulatory filing,
litigation), the Java CLI is the answer. We'll walk through the
routing matrix at kickoff.

## Next steps

- [ ] Review proposal.
- [ ] Approval / questions / negotiation.
- [ ] Contract signature.
- [ ] Kickoff call scheduled (typically within 1-2 weeks of
      signature, depending on customer-side procurement
      completion).

---
Othman Chahboune
Aryamind SARL
[contact]
```

### 4.2 Pricing decisions

The €15-30K band is genuine; pick a number based on:

- **Customer size and budget envelope.** Enterprise pays toward
  €30K; friendly early customer or smaller org pays toward €15K.
- **Scope nuance.** Multiple topics in scope, complex environment
  (e.g. air-gap), additional production environments → upper end.
- **Urgency.** Deadline 3 weeks out → upper end (priority pricing).
- **Reference value.** Public reference + case study → 10-20%
  discount off the band's midpoint.

Don't underprice. A €5K Witness pilot creates €5K expectations and
signals lack of confidence. Onde competes on defensibility under
cross-examination, not unit price.

### 4.3 Common proposal-stage questions

- **"Can we extend to N topics?"** Yes — adds €5-10K per additional
  topic to the pilot fee and adds 1-2 days to the timeline. Update
  the proposal in writing; don't accept verbally.
- **"Can we deploy in 2 environments (test + prod)?"** Yes — adds
  ~€5K and 1-2 days. Same caveat.
- **"Can we keep the pilot license forever?"** No. Pilot license is
  pilot-duration + 4 weeks. Conversion is a separate license.
- **"What about Kinesis / Pulsar / Postgres CDC?"** Not in v0.1.0
  Witness pilot. Disqualify or defer until those adapters ship.

---

## 5. Stage 4 — Contract

**Owner:** Othman + customer's procurement / legal.
**Duration:** 1-4 weeks (highly variable; mostly customer-side).
**Goal:** Signed agreement.

### 5.1 Contract elements

A Witness pilot contract typically includes:

- Statement of Work (the proposal, formalised).
- Master Services Agreement OR consultancy agreement.
- Software License Terms (proprietary commercial license — see
  LICENSE.txt in the delivery package).
- Data Processing Agreement (if Witness will read events containing
  personal data — almost always yes for financial services).
- Liability cap (capped at fees paid or 2x; never unlimited).
- Confidentiality and IP terms.

For Aryamind SARL operating from Morocco selling to European
customers: have template contracts reviewed by a lawyer once, then
reuse for subsequent customers.

### 5.2 Customer's procurement process — what to expect

- Customer's legal team will add terms favourable to the customer.
  Push back on unreasonable ones.
- Customer will require proof of E&O insurance (~€200-500/year for
  a solo consultant; carry it).
- Customer will require GDPR / data processing addenda.
- Customer may require background checks for individuals.
- Budget 2-4 weeks for legal review even on a €15K deal.

### 5.3 Things you must NOT agree to

- Unlimited liability.
- Custom code with IP transfer to customer (the IP stays with
  Aryamind; customer gets a license to use).
- Open-source-by-customer-request clauses on the proprietary
  modules.
- SLA penalties beyond pilot-fee refund.
- Exclusivity in the customer's industry segment.
- 24/7 support for a 1-week pilot.

---

## 6. Stage 5 — Kickoff

**Owner:** Othman.
**Duration:** 60-minute call.
**Goal:** Confirm deployment shape and operational decisions before
deployment day.

Send the kickoff agenda from `templates/kickoff-agenda.md` 48 hours
before the call. Required attendees: customer technical sponsor,
integration lead, security / compliance representative, operations
lead. Business sponsor optional but recommended for the first 15
minutes.

Walk through:

1. Recap pilot shape (10 min).
2. Deployment shape — Kafka topic, consumer group, `.owp` storage
   destination, Witness placement (10 min).
3. License key delivery + binary verification — `shared/license-
   verification.md` (10 min).
4. Time anchoring — for Witness, the storage-layer recipe per
   `shared/time-anchoring-config.md` §7. The default-enabled Store-
   side anchoring (D50.7-D50.12) does NOT apply to Witness because
   Witness-side anchoring is removed in v0.1.0 (D50.13). If the
   customer's use case needs third-party time attestation,
   recommend the WORM storage + storage-layer timestamp pattern,
   OR flag a future Store deployment as the forward path (5 min).
5. `onde-cli` delivery channel — `shared/cli-delivery-channels.md`.
   For most Witness pilots, Channel 1 (container-embedded) is
   right; Channel 2 (standalone signed jar) for audit workstations
   that need CLI access without container shell (10 min).
6. Verifier routing — `shared/verifier-routing.md`. Confirm the
   customer's auditor will use the Java CLI; confirm WASM demo is
   for training/exploration only (5 min).
7. Operational scoping notes — F-7 disclosure (5 min).
8. Communication cadence — daily 15-minute sync, daily 5-line
   status, end-of-week report. Slack Connect channel established
   on the call (5 min).

Send written kickoff notes within 24 hours.

---

## 7. Stage 6 — Deployment

**Owner:** Othman + customer integration lead.
**Duration:** 3-5 calendar days.
**Goal:** Witness running in customer environment, consuming from
the agreed topic, producing `.owp` files to the agreed destination.

### 7.1 Day-by-day deployment plan

**Day 1 (Monday) — Package delivery and verification**

- Aryamind transmits the delivery package per the kickoff-confirmed
  channel (default: pre-signed S3 link).
- Customer security team verifies the package GPG signature
  (`shared/license-verification.md` §3). If the fingerprint doesn't
  match, **stop** — root-cause before unpacking.
- Customer security team verifies the standalone CLI jar signature
  (§4 of license-verification).
- Customer loads the Witness container image into their internal
  registry.
- Customer installs the license key files at the agreed path.

Aryamind side: dial in for any verification questions; do NOT
remote into customer infrastructure to "help" — the customer's
team needs the muscle memory to operate the deployment after we
leave.

**Day 2 (Tuesday) — Test deployment**

- Witness deployed in customer's test / staging environment.
- Configuration as code committed to customer's internal repo.
  Configuration includes:
  - Kafka bootstrap servers, topic, consumer group, security
    settings.
  - `.owp` output destination (S3 + KMS, or filesystem).
  - Rotation policy (typically PT1H interval, 100 MiB max size).
  - License paths.
  - `onde-cli` delivery channel choice reflected in any
    operator-facing docs.
- Witness starts. Observe the startup logs:
  - License: `[license] OK customer="..." expires="..." wedge="witness"`.
  - Kafka connection: consumer-group registration in Kafka.
  - First `.owp` output written to destination.
- Smoke test: produce a synthetic event to a test topic, observe
  it appearing in the next `.owp` file, verify with `onde-verify-
  cli`.

**Day 3 (Wednesday) — Production deployment**

- Witness deployed in customer's production environment.
- Configured against the production Kafka topic.
- Initial `.owp` files start landing in the destination.
- Monitoring integration — the customer's existing Prometheus or
  similar scrapes the Witness metrics endpoint. Reference dashboard
  is deferred to the Witness-side observability work (mirrors
  `onde-store/docs/observability/`); for the pilot, a minimal
  Grafana panel with `onde.disk.usage_ratio`, segment-rotation
  rate, and CPU is sufficient.
- 15-minute end-of-day sync: confirm production deployment health,
  triage any issues.

**Day 4 (Thursday) — Verification dry-run with audit team**

- Customer's audit team (or an audit-team-equivalent if the actual
  auditors are not engaged for the pilot) runs the Java CLI
  verifier against a representative sample of the production `.owp`
  files.
- Aryamind walks the audit team through the verifier output:
  - Chain: intact / broken
  - Merkle proofs: valid / invalid
  - Signatures: valid / invalid
  - Time anchor: present / absent (for Witness pilots, typically
    "absent" unless the storage-layer recipe was implemented).
  - Producer key fingerprint: matches expectation.
- The audit team's questions surface during this session. Common
  ones:
  - "How do we know the verifier is correct?" → cross-impl
    conformance statement (`shared/verifier-routing.md` §8).
  - "What if Witness was malicious?" → Witness signs every batch
    with its instance key; an independent verifier validates
    signatures against the published producer public key.
  - "What if Kafka loses data?" → Witness only proves what it
    observed; Witness cannot reconstruct events that Kafka lost.
    Disclosed honestly.

**Day 5 (Friday) — Acceptance review**

- 60-minute final review with the customer's technical sponsor and
  business sponsor.
- Walk through the Acceptance Document (`templates/acceptance-
  document.md`) section by section.
- Verify each acceptance criterion against the evidence package.
- Sign the acceptance document.
- Trigger the final 50% invoice.
- Confirm the date for the post-pilot retrospective (within 2
  weeks).
- Confirm whether a post-pilot relationship conversation is
  appropriate; if so, schedule separately from the retrospective.

### 7.2 Deployment pattern — minimal Witness reference config

```yaml
# witness-config.yaml
identity:
  instance_id: pilot-witness-01
  signing_key_path: /etc/onde-witness/keys/witness.key

license:
  path: /etc/onde/license/license.dat
  public_key_path: /etc/onde/license/license-public-key.pem

log: [customer-domain-name]

input:
  type: kafka
  bootstrap_servers: ["kafka-1:9093", "kafka-2:9093", "kafka-3:9093"]
  topics: ["[customer-topic]"]
  consumer_group: onde-witness-[customer-topic]-pilot
  starting_offset: earliest
  max_poll_records: 1000
  security:
    security.protocol: SASL_SSL
    sasl.mechanism: SCRAM-SHA-512
    # credentials via env / secret manager

output:
  type: s3
  bucket: [customer-pilot-bucket]
  region: [customer-region]
  prefix: pilot/[customer-topic]/

rotation:
  interval: PT1H
  max_size_mb: 100

# Note: Witness-side time anchoring is not configured —
# Witness-side anchoring is removed in v0.1.0 per D50.13.
# Time attestation (if needed) is handled at the storage layer.
```

Refer to `onde-witness/docs/configuration.md` for the exact YAML
schema. The above is a starting shape, not an exhaustive reference.

### 7.3 Common deployment surprises and resolutions

- **Customer's Kafka requires mTLS and we hadn't talked about it.**
  Configure mTLS in the input.security block, ship the customer-
  provided client cert to the Witness pod via a secret. Adds 1-2
  hours.
- **`.owp` destination S3 bucket has KMS encryption with a key
  Witness can't access.** Coordinate with customer's IAM team to
  grant Witness's IAM role `kms:Encrypt` / `GenerateDataKey` on
  the bucket key. Adds 2-4 hours including their internal
  approvals.
- **Customer's network blocks DNS resolution of FreeTSA / DigiCert.**
  Doesn't matter for Witness — anchoring is not on the Witness
  path in v0.1.0. Confirm and move on.
- **Customer's monitoring stack expects HTTP-based metrics or
  health endpoints.** Witness v0.1.0 binds no HTTP listener:
  operational signal is via SLF4J logs on stderr/stdout (JSON-on-
  stdout in the bundled image), which customers ingest through the
  same log-aggregation pipeline they use for every other service
  (Fluent Bit, Vector, Promtail, Datadog Agent, etc.). HTTP `/metrics`
  + `/healthz` ship in v0.1.x driven by first customer monitoring-
  integration signal. See `docs/audit/meta-audit/D06-onboarding-playbook.md`
  Gap 6.1 for the deferral framing; reference `findings.md` LAUNCH.07
  section F-MA-3 for the customer-disclosure language.

---

## 8. Stage 7 — Validation

**Owner:** Othman + customer audit / compliance team.
**Duration:** 1-2 days (overlaps with deployment Day 4).
**Goal:** Verify the `.owp` files end-to-end from the customer's
audit perspective, not just from the operator perspective.

### 8.1 Validation checklist

For each acceptance criterion in the SoW, produce evidence:

- [ ] `onde-verify-cli verify --proof <file>.owp --public-key <key>.pem`
      exits 0 on a representative sample of files.
- [ ] The verification output (chain intact, Merkle valid, signatures
      valid) is logged and included in the evidence package.
- [ ] The customer's audit team runs the verifier independently — at
      least one auditor installs the Java CLI on their own laptop
      and verifies a `.owp` file end-to-end without Aryamind
      assistance. This is the property that makes the proof
      defensible under cross-examination: it doesn't require
      Aryamind to verify it.
- [ ] The customer's operations team runs through the operator
      runbook end-to-end — restart Witness, observe consumer-group
      rebalance, observe `.owp` continuity across the restart.
- [ ] [Customer-specific criterion is verified with named evidence.]

### 8.2 Anti-pattern: validating with the WASM demo

If the customer wants to validate evidence-grade `.owp` files using
the WASM demo (`verify.aryamind.ma`), redirect them per `shared/
verifier-routing.md` §6:

> The browser demo is for chain-shape and signature checks. Full
> verification — including the time-anchor TSA-signature chain (when
> applicable) — runs through the Java CLI shipped in your package.
> The Java CLI is what your auditors will use; let's make sure they
> see it during the pilot, not the WASM demo.

### 8.3 Producer-restart trade-off — surface during validation

During the operator-runbook walkthrough, intentionally restart
Witness once and observe the recovery time. For a Witness pilot the
F-7 trade-off is mostly theoretical (Witness consumes from Kafka;
the active segment fills only as fast as Kafka delivers, and 100ms
restart latency is invisible). But surfacing it in the runbook
ensures the customer's operations team has seen the behaviour and
acknowledges it before acceptance.

---

## 9. Stage 8 — Pilot wrap-up

**Owner:** Othman.
**Duration:** Day 5 acceptance + 1 week of follow-up admin.
**Goal:** Signed acceptance, paid invoice, complete evidence package
delivered, retrospective scheduled.

### 9.1 Acceptance meeting

Run the agenda from §7.1 Day 5 above. Key outputs:

- Signed Acceptance Document (`templates/acceptance-document.md`)
  filed in the customer's pilot folder.
- Final 50% invoice triggered per the contract's payment terms.
- Evidence package delivered to the customer (signed, hash-pinned).
- Retrospective scheduled within 2 weeks
  (`templates/retrospective.md`).

### 9.2 Pilot Completion Report (internal)

Within 1 week of acceptance, write the Pilot Completion Report
(`templates/pilot-completion-report.md`) — Aryamind-internal artefact
distinct from the customer-facing acceptance. Captures:

- Economics (quoted vs final fee, time spent, effective rate).
- What worked, what didn't.
- Process improvements for the next pilot.
- Conversion outlook.
- F-7 / D50.13 surface notes — did either limitation matter to this
  customer's workload?

### 9.3 Reference assets

If the customer agreed to be a public reference (typically in
exchange for the proposal-stage 10-20% discount), follow up within
2 weeks of acceptance:

- Permission to use logo.
- Specific quote, written.
- Case study agreement (if applicable).

These become assets for the next prospect's discovery conversation.

---

## 10. Stage 9 — Conversion or graceful exit

**Owner:** Othman.
**Duration:** 2-8 weeks post-acceptance.
**Goal:** Either a post-pilot ongoing relationship is signed, or the
customer's pilot ends gracefully.

### 10.1 Path A — Conversion to ongoing relationship

For the Witness wedge, typical post-pilot conversion shapes:

- **Annual support + license** (€30-100K/year). Customer continues
  to operate the deployed Witness; Aryamind provides license, bug
  fixes, security updates, and email-based support.
- **Witness expansion** (more topics, more environments). Adds to
  the annual fee.
- **Cross-sell to Store** (the customer is also building a
  greenfield system). Separate Store pilot conversation per the
  Store playbook.
- **Witness-to-Store migration** (the customer wants to retire the
  upstream system that produces to Kafka and replace it with a
  Store-native producer). Multi-quarter engagement; scoped
  separately.

The conversion conversation happens in a SEPARATE meeting from the
retrospective (per `templates/retrospective.md` ground rule). The
retrospective is honest mutual learning; the conversion meeting is
commercial.

### 10.2 Path B — Graceful exit

If the pilot succeeded but the customer doesn't proceed:

- Document why in the Pilot Completion Report. Common reasons:
  budget timing (decision deferred to next fiscal year), org change
  (sponsor moved roles), scope expanded beyond pilot (customer now
  wants Store, separate decision).
- Maintain the relationship — they may return.
- Confirm reference permission status.
- The deployed Witness continues to operate against the pilot
  license through its expiry date (~5 weeks from start). After
  expiry, the proprietary module refuses to start; the customer
  retains all `.owp` files generated during the pilot, and the
  Apache 2.0 verifier continues to operate indefinitely.

A successful pilot that doesn't convert is still a win — Aryamind
has a reference customer and a proven deployment story.

### 10.3 Path C — Failed pilot

If the pilot did NOT succeed (acceptance criteria not met for
Aryamind-side reasons):

- Conduct an honest retrospective.
- Refund per contract terms (typically full refund of the pilot
  fee if acceptance failed for Aryamind-side reasons; partial
  refund if mixed responsibility).
- Document what to change in the next pilot — process gap,
  product gap, or scope gap.
- Don't push for post-pilot relationship if the pilot failed.

This has not happened yet for v0.1.0 — but the policy is locked
in advance so there is no ambiguity if it does.

---

## 11. Known v0.1.0 limitations (for transparency)

The pilot proposal's "Documented v0.1.0 trade-offs" section names
two items. They appear here as the operational reference:

### 11.1 F-7 — Producer-restart Merkle replay is O(N)

Per `SPEC_DECISIONS.md` Q3 (resolved 2026-05-08, F-7 logged):

> Producer-restart Merkle tree recomputation is O(N) over the
> active segment. With 128 MiB segments and typical 1 KiB events,
> worst-case restart latency is ~100ms — acceptable for v0.1.0
> production workloads. Customers with sustained event rates that
> make restart latency a measurable operational concern should
> engage Aryamind for the Merkle-checkpoint mitigation (post-
> v0.1.0 work, customer-driven prioritisation).

For Witness pilots specifically: the active segment fills as fast
as Witness consumes from Kafka, which is bounded by Kafka's own
delivery rate. 100ms restart latency on a Witness pod is
operationally invisible for almost every Witness deployment.

### 11.2 D50.13 — Witness-side anchoring removed in v0.1.0

Per `SPEC_DECISIONS.md` D50.13 and `architectures/augmentation.md`:

> Witness-side anchor scaffolding was removed for v0.1.0 because
> the v1.1.2 OWP file format does not carry the per-leaf schema-
> hash discriminator the verifier needs to surface anchors from a
> Witness file. External time anchoring ships only on the Store-
> side path (D50.7) in v0.1.0; Witness customers who need third-
> party time attestation use a complementary mechanism (e.g.,
> archive `.owp` files into a write-once store with a TSA-signed
> object timestamp at the storage layer). Witness-side anchoring
> returns post-MVP behind a customer-driven OWP format bump.

Surface this at kickoff (§6 step 4) so it is not a surprise during
acceptance. Customers with strict third-party time-attestation
requirements have three forward paths:

1. Use the storage-layer recipe (S3 Object Lock with external
   timestamping or equivalent).
2. Adopt Store as the forward path — the Store wedge has full
   external time anchoring with default-enabled bundled defaults
   (D50.7-D50.12).
3. Wait for the post-MVP Witness-side anchoring return.

### 11.3 F-15-PARTIAL is not a limitation

The WASM verifier's narrower scope (no full RFC 3161 verification)
is **not** a limitation per the WASM-as-demo decision (D-WASM-3).
It is the correct scope for a demonstration verifier. Customer
scenarios use the Java CLI for full anchor verification; that is
where customer needs are met. See `shared/verifier-routing.md` for
the routing matrix and `shared/verifier-routing.md` §6 for the
honest-redirect script if the customer asks specifically.

The Witness pilot does NOT mention F-15-PARTIAL as a limitation in
the proposal or acceptance documents. It surfaces only if the
customer asks about browser-side anchor verification, in which case
the redirect is the answer.

---

## 12. Communication cadence reference

| Stage         | Cadence                                                |
|---------------|--------------------------------------------------------|
| Pre-kickoff   | Email; weekly check-in if procurement is dragging.     |
| Kickoff       | 60-minute video call.                                  |
| Deployment    | Daily 15-minute video sync; daily 5-line written status; Slack Connect for ad-hoc questions. |
| Validation    | Same as deployment.                                    |
| Acceptance    | 60-minute video call; signed document.                 |
| Post-pilot    | Retrospective within 2 weeks; conversion conversation separately if applicable. |

Use Slack Connect as the day-to-day channel; reserve email for
artefact delivery (proposal, contract, status reports, acceptance
documents). Calendar invites for every scheduled call.

---

## 13. Templates referenced by this playbook

- `shared/discovery-qualification.md` — Stages 1-2.
- `shared/license-verification.md` — Day 1 binary verification.
- `shared/time-anchoring-config.md` — Day 1 anchoring conversation
  (storage-layer recipe for Witness).
- `shared/cli-delivery-channels.md` — Day 1 channel choice.
- `shared/verifier-routing.md` — verifier routing for the audit
  team.
- `templates/discovery-email.md` — initial outreach.
- `templates/discovery-call-agenda.md` — discovery call agenda.
- `templates/discovery-summary.md` — post-discovery write-up.
- `templates/kickoff-agenda.md` — kickoff call agenda.
- `templates/weekly-status-report.md` — daily / weekly status
  template (daily 5-line for Witness pilots).
- `templates/acceptance-document.md` — customer-facing acceptance.
- `templates/pilot-completion-report.md` — internal completion
  report.
- `templates/retrospective.md` — joint retrospective.

## 14. References

- `STRATEGY_DECISIONS.md` S5 / S5.1 — anti-fraud positioning,
  surface language, license gradient.
- `STRATEGY_DECISIONS.md` S12 — two-wedge composition.
- `STRATEGY_DECISIONS.md` S13 — three deployment tiers.
- `architectures/augmentation.md` — customer-facing Witness
  architecture overview.
- `SPEC_DECISIONS.md` D50.13 — Witness-side anchor removal.
- `SPEC_DECISIONS.md` D55 — onde-cli delivery channels.
- `SPEC_DECISIONS.md` Q3 / F-7 — producer-restart Merkle replay
  trade-off.
- `SPEC_DECISIONS.md` D-CC1-D-CC4 — three-way verifier conformance.
- `SPEC_DECISIONS.md` D-WASM-1-D-WASM-4 — WASM scope (DEMO).
- Spec v3.0 §7.3 — verifier-roles framing.
- Prompt 07.02 — Witness private delivery infrastructure.
- Prompt 07.04 — customer-facing docs.
- Prompt 07.05 — Witness configuration reference.
- `onde-witness/docs/configuration.md` — exact configuration schema.
- `store-pilot-playbook.md` — companion playbook for the Store
  wedge.
