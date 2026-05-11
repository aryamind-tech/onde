# Discovery and Qualification (shared across both pilots)

The Witness pilot and Store pilot diverge sharply at deployment, but the
upstream discovery and qualification work is the same conversation. Run
this stage before deciding which pilot to propose.

This document is internal — it is the script behind the discovery calls,
not material the prospect sees. The customer-visible artefacts derived
from this stage live in `../templates/`.

---

## 1. Discovery posture

Onde's commercial wedge per `STRATEGY_DECISIONS.md` S5 is **fraud-
investigation evidence and audit defense** — not generic event logging,
not blockchain, not SIEM. The discovery conversation is meant to surface
whether the prospect's situation actually fits that wedge. If it does,
the next conversation is about pilot shape; if it doesn't, the next
conversation is a polite redirect to the appropriate alternative.

Surface-language rules from S5 / S5.1 apply throughout discovery:

- Use: "tamper-evident event integrity", "cryptographically defensible
  records", "evidence-grade chain", "insider-threat resilience".
- Avoid: "blockchain-style", "audit log", "log management", "audit
  trail" (audit trails are an outcome of Onde, not the framing).
- Frame customer outcomes around the question *"when something goes
  wrong, can you prove your records were never altered?"*

The buyer's mental model is insurance, regulatory readiness, fraud-
investigation defense, and M&A due-diligence support. Even when the
technical sponsor is an architect, the budget conversation lives with
risk, compliance, or finance.

## 2. Discovery questions

Two 30-60 minute calls is the typical shape — one to understand the
situation, one to confirm fit and propose pilot shape. Don't compress
into one call unless the prospect is highly self-organised; the gap
between calls gives both sides time to think.

### 2.1 Use case context

- What event data are you trying to make verifiable?
- What triggered the need? (regulatory inspection, audit cycle,
  litigation, internal incident, M&A diligence, customer demand)
- Who consumes the verified evidence? (auditors, regulators, legal
  counsel, internal compliance, downstream counterparties, the board)
- Has anything happened recently that put this on the roadmap? Recent
  events ("we got fined", "we're being acquired", "the regulator
  changed the reporting requirement") are stronger signals than
  background interest.

### 2.2 Current state

- What event infrastructure is already in production?
- What are you doing today for evidence retention? Database backups?
  Append-only logs? WORM storage? Nothing?
- What is not working about the current approach? (insufficient under
  cross-examination, can't survive operator collusion, regulator
  rejected it, auditor asked uncomfortable questions)
- Has the current approach ever been tested in anger — by an auditor,
  a regulator, an investigator, or a hostile counterparty?

### 2.3 Stakeholders and decision authority

- Who is the technical sponsor? (architect, lead engineer, infra
  lead) This is the person who will drive the integration.
- Who is the business sponsor? (CFO, COO, chief risk officer,
  compliance officer, general counsel, CTO) This is the person whose
  budget pays for the pilot.
- Who decides on procurement? (often a third party — legal, security,
  vendor management)
- Who can block the deal? (security review, data residency, vendor
  risk management, legal)

The Witness wedge typically has a CFO/COO/CRO sponsor and an infra
lead as technical sponsor. The Store wedge typically has a CTO sponsor
and an architect as technical sponsor.

### 2.4 Constraints

- Cloud, on-prem, or hybrid? Which cloud? Which region? What does
  data residency look like?
- Existing vendor relationships that affect this? (e.g. they bought a
  competing product two years ago that didn't ship)
- Network egress constraints? Air-gap? Allow-listed external
  endpoints? This question maps directly onto time-anchoring config
  (see `time-anchoring-config.md`).
- Existing PKI? (relevant for time-anchoring TSA selection and for
  license-key custody)
- Budget envelope. Don't ask the number; ask "is this a five-figure
  or six-figure decision in your organisation?"

### 2.5 Timeline

- When does this need to be working?
- What is driving that timeline? (regulatory deadline, audit cycle,
  M&A close, internal milestone, board meeting)
- What is the realistic procurement cycle inside the prospect's
  organisation? (legal review, security review, vendor onboarding)

## 3. What good looks like

Strong-fit signals across both wedges:

- A specific regulatory, audit, litigation, or fraud-investigation
  driver — not generic curiosity.
- A named technical sponsor with the authority to drive integration.
- A named business sponsor whose budget is the source of the pilot
  fee.
- A procurement cycle measured in weeks, not quarters.
- Willingness to be a public reference customer post-pilot (this is
  a major asset for v0.1.0 — flag it as a discount lever).
- The customer profile aligns with one of the v0.1.0 tier-1
  segments:
  - Forensic accounting firms (audit defense, fraud investigation)
  - Regulated financial services (capital markets compliance,
    insurance claims, asset management audit trails)
  - Pharma supply-chain integrity (lot/batch provenance, recall
    defense)
  - Legal-tech (chain-of-custody for digital evidence)
  - GovTech (public records integrity)

Weak-fit signals:

- Vague exploration without a concrete trigger.
- Wants a different product (event store SaaS, audit log SaaS,
  blockchain, SIEM, observability platform).
- No technical sponsor; sponsor is an outside consultant who is
  writing a recommendation.
- Procurement cycle measured in quarters for the first deal.
- Prospect is shopping for the lowest-cost option (Onde competes on
  defensibility under cross-examination, not unit price).

## 4. Wedge selection

Once discovery has established that there is a real fit, the next
question is which wedge to propose. The decision is mechanical:

| Prospect situation                                      | Wedge      |
|---------------------------------------------------------|------------|
| Existing Kafka (or Kinesis / Pulsar) with events that need to become evidence | Witness  |
| Greenfield event-driven system, ordering and lineage matter, no existing event infra | Store    |
| Existing Kafka AND a greenfield project on the roadmap  | Witness first, Store later |
| Receives `.owp` files from a counterparty, no producer side | Direct to open-source verifier; no pilot needed |

Most prospects fit one wedge clearly. If the prospect insists on Store
when their actual situation fits Witness ("we want the proper one,
not the bolt-on"), explain that the Witness wedge is the right
*starting* shape and Store is a forward path; both produce the same
evidence-grade `.owp` files.

## 5. Qualification checklist

Before drafting a proposal, all of the following should be true:

- [ ] Use case fits the Witness or Store wedge (not a different
      product entirely).
- [ ] Customer profile aligns with one of the v0.1.0 tier-1 segments
      (forensic accounting, regulated FS, pharma supply chain,
      legal-tech, GovTech). If outside these segments, explicitly
      flag the deviation in the discovery summary.
- [ ] Customer has the technical capacity to do their share of the
      integration (Witness: read-only Kafka access; Store: SDK
      integration in producer code).
- [ ] Customer has decision authority within a reasonable timeframe
      (4-8 weeks contract-to-signature is realistic; longer means
      the deal is at risk).
- [ ] Pilot scope is achievable in 1 week (Witness) or 4-6 weeks
      (Store) without expanding into post-MVP capabilities.
- [ ] Customer is willing to be cited as a reference (case study,
      public quote) post-pilot. Optional but high-value — discount the
      pilot fee 10-20% in exchange for written commitment.

## 6. Disqualification triggers

Decline politely if any of the following are true:

- Customer needs functionality not in v0.1.0: Python or Go SDKs,
  multi-region active-active, Connect (cross-org event exchange),
  Contracts (verifiable execution), Postgres CDC adapter.
- Customer wants 24/7 support, named NOC, or SLA penalties beyond
  pilot-fee refund. Aryamind is a small team for v0.1.0; signing up
  for enterprise SLAs creates a delivery problem.
- Customer wants Onde to do something it doesn't do (audit log
  SaaS, SIEM, blockchain platform, observability). Redirect.
- Customer's procurement cycle is six months or longer for the first
  deal. The opportunity cost is too high — flag for re-engagement
  later.
- Customer is in a sanctioned jurisdiction or in an industry segment
  Aryamind doesn't sell into.

### Polite decline template

> [Name], thanks for the conversation. After thinking through the fit,
> I don't think Onde is the right tool for [specific reason]. For
> [their actual need] I'd suggest looking at [alternative].
>
> If your situation evolves toward verifiable event data with [specific
> characteristic that would make it a fit], please reach out — we'd
> be a good fit at that point.

## 7. Discovery outcome

Write a 1-page **Discovery Summary** (template at
`../templates/discovery-summary.md`) capturing:

- Customer profile (segment, size, regulatory environment).
- Use case, trigger, audience for the evidence.
- Stakeholders and decision authority.
- Constraints (cloud / on-prem, residency, egress, PKI).
- Timeline and driver.
- **Wedge selection** (Witness or Store) with one-paragraph rationale.
- **Recommended pilot scope** keyed to the wedge.
- Estimated pilot price band (€15-30K Witness, €50-100K Store).
- Decision: proceed to proposal, propose direct contract (skip pilot —
  rare), or politely decline.

The Discovery Summary is the input to the pilot proposal. It is also
the artefact that gets reviewed if the pilot later goes off-track —
"what did we know going in?"

## 8. References

- `STRATEGY_DECISIONS.md` S5 / S5.1 — surface-language and licensing.
- `STRATEGY_DECISIONS.md` S12 — the two-wedge composition.
- `STRATEGY_DECISIONS.md` S13 — three deployment tiers.
- `../witness-pilot-playbook.md` — Witness wedge from proposal onward.
- `../store-pilot-playbook.md` — Store wedge from proposal onward.
- `../templates/discovery-email.md` — outreach template.
- `../templates/discovery-call-agenda.md` — call agenda template.
- `../templates/discovery-summary.md` — write-up template.
