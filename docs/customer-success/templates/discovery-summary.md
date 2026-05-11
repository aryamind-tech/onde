# Discovery Summary — template

Written within 24 hours of the discovery call(s). Internal artefact;
not shared with the prospect. Becomes the input to the pilot
proposal and the reference document if the deal goes off-track later
("what did we know going in?").

Length target: 1-2 pages.

---

# Discovery Summary — [Customer Name]

**Date:** YYYY-MM-DD
**Author:** Othman Chahboune
**Calls:** [date 1], [date 2 if applicable]
**Attendees:** [names + roles, both sides]

## 1. Customer profile

- **Organisation:** [legal name, brief description]
- **Industry segment:** [forensic accounting / regulated FS / pharma
  supply chain / legal-tech / GovTech / other — flag if other]
- **Size:** [employees, revenue band if known]
- **Regulatory environment:** [primary regulator(s), notable
  framework(s)]
- **Geography:** [HQ, operating regions, data residency
  constraints]

## 2. Use case and trigger

- **What event data needs to become evidence:** [free text]
- **Trigger:** [regulatory inspection / audit cycle / litigation /
  internal incident / M&A / customer demand / other]
- **Audience for the verified evidence:** [auditors / regulators /
  legal counsel / internal compliance / counterparties / board]
- **Recent events:** [anything in the last 12 months that put this
  on the roadmap]

## 3. Current state

- **Existing event infrastructure:** [Kafka / Kinesis / Pulsar /
  none / other]
- **Today's evidence approach:** [database backups / append-only
  logs / WORM / nothing / other]
- **What's not working:** [free text]
- **Tested under stress:** [has the current approach ever been
  challenged by an auditor, regulator, investigator, hostile
  counterparty?]

## 4. Stakeholders and authority

| Role               | Name           | Title             | Disposition                        |
|--------------------|----------------|-------------------|------------------------------------|
| Technical sponsor  |                |                   | [enthusiastic / neutral / skeptical]|
| Business sponsor   |                |                   |                                    |
| Procurement owner  |                |                   |                                    |
| Security review    |                |                   |                                    |
| Other blockers     |                |                   |                                    |

**Decision authority:** [who signs the contract; what's the dollar
threshold above which a higher signoff is needed]

## 5. Constraints

- **Cloud / on-prem:** [AWS / Azure / GCP / on-prem / hybrid]
- **Region(s):** [eu-west-1, on-prem dc, etc.]
- **Data residency:** [requirements]
- **Network egress:** [open / allowlisted / air-gapped]
- **Existing PKI / TSA:** [vendor + relationship if applicable]
- **Existing competing tools:** [previous purchases that affect
  this]
- **Budget envelope:** [five-figure / six-figure / seven-figure]

## 6. Timeline

- **Target go-live:** [date]
- **Driver:** [regulatory deadline / audit cycle / M&A close /
  internal milestone / board meeting]
- **Realistic procurement cycle:** [N weeks for the first deal]

## 7. Wedge selection

**Recommended wedge:** [Witness / Store]

**Rationale (one paragraph):** [why this wedge is the right starting
shape]

**Forward path:** [if applicable — Witness now, Store later, or
similar]

## 8. Recommended pilot scope

[Witness pilot] OR [Store pilot] — see `../{wedge}-pilot-
playbook.md` for the full scope template.

**Specifics:**
- [Witness] Topic name(s): [...]
- [Witness] `.owp` storage destination: [...]
- [Store] Producing applications to integrate: [1-2 named systems]
- [Store] Cluster topology: [3-node / other]

**Estimated price band:** €[N]K-[M]K. [If discount lever applies —
public reference, multi-pilot commitment, friendly first customer —
flag here.]

## 9. Risks and watch-items

- [risk 1]
- [risk 2]
- [risk 3]

Common risks to consider:
- Procurement cycle longer than promised.
- Security review surprise (unfamiliar with our two-layer license
  model).
- Air-gap or data-residency constraint not surfaced fully.
- Stakeholder churn during pilot (the technical sponsor leaves).

## 10. Decision

- [ ] Proceed to proposal (default).
- [ ] Propose direct contract — skip pilot. **Rare.** Only if the
      customer has clear authority + budget + a deadline that won't
      accommodate a pilot, AND the use case is unambiguous.
- [ ] Politely decline. Use the template in `../shared/discovery-
      qualification.md` §6.

**Rationale for decision:** [free text]

**Next action:** [what happens next, by when, who owns it]

---

## Filing

Save to a private "customer-success" repo or shared drive at
`prospects/[customer-name]/discovery-summary-YYYY-MM-DD.md`. Link from
any subsequent proposal, contract, or pilot artefact for that
customer.
