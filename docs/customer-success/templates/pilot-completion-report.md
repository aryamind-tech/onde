# Pilot Completion Report — template

Internal artefact written by Aryamind after each pilot. Distinct from
the customer-facing Acceptance Document — the completion report is
the operational record for Aryamind's own learning and pipeline
management.

Length target: 2-3 pages.

---

# Pilot Completion Report — [Customer Name]

**Wedge:** [Witness / Store]
**Pilot start:** YYYY-MM-DD
**Pilot end:** YYYY-MM-DD
**Pilot fee:** €[N]K (paid: [yes / partial / disputed])
**Outcome:** [Successful / Successful with caveats / Failed]
**Author:** Othman Chahboune
**Report date:** YYYY-MM-DD

---

## 1. Executive summary

[Three sentences. What we delivered, did acceptance pass, what's
next.]

## 2. Customer profile

- **Industry segment:** [forensic accounting / regulated FS / pharma
  supply chain / legal-tech / GovTech / other]
- **Wedge fit:** [tier-1 segment / tier-2 / outside profile]
- **Reference willingness:** [public quote / case study / private
  reference only / none]
- **Internal champion:** [name + title]
- **Stakeholder durability:** [stable / churned / at risk]

## 3. Pilot economics

- **Quoted fee:** €[N]K
- **Final fee:** €[N]K
- **Discount applied:** [reason and amount, if any]
- **Out-of-scope work performed:** [list, if any — and whether
  charged separately]
- **Time spent (Aryamind side):** [hours, rough]
- **Effective rate:** €[N] / hour

## 4. Acceptance outcome

- **All criteria met:** [yes / no — and which]
- **Customer signed acceptance:** [yes / no — and date]
- **Final invoice paid:** [yes / partial / outstanding]
- **Caveats logged in acceptance doc:** [list, brief]

## 5. Technical outcome

### 5.1 Deployment

- **Topology delivered:** [Witness placement OR Store cluster shape]
- **License delivery channel:** [as planned / changed mid-pilot]
- **Time anchoring:** [bundled / customer TSA / disabled / changed
  mid-pilot]
- **CLI delivery channel:** [Channel 1 / 2 / 3 / mixed]
- **Verifier routing communicated:** [Java CLI / Python / WASM
  positioning landed cleanly / required clarification]

### 5.2 Output

- **`.owp` files generated:** [count, size, time range]
- **Events covered:** [count, rate]
- **Verification status:** [all verified / partial / verification
  pending]
- **Time anchors emitted (Store):** [count] / **storage-layer time
  attestation (Witness):** [yes / no / planned post-pilot]

### 5.3 Issues encountered

| Issue | Impact | Resolution | Cost |
|-------|--------|------------|------|
| …     | …      | …          | …    |

If empty: "No notable issues."

## 6. What worked

[3-5 bullets. Things that should be repeated for the next pilot.]

## 7. What didn't work

[3-5 bullets. Honest list. Goes into the retrospective for process
improvement.]

Common categories:
- Discovery missed something material.
- Proposal under-scoped.
- Customer's procurement cycle longer than promised.
- Security review surprise.
- Technical surprise (constraint not surfaced in discovery).
- Communication cadence wrong for this customer.

## 8. Process improvements

For each "what didn't work" item, the proposed change to the
playbook or process. These get rolled into the next playbook
revision.

| Item | Proposed change |
|------|-----------------|
| …    | …               |

## 9. Conversion outlook

- **Customer interest in post-pilot relationship:** [strong /
  moderate / none]
- **Likely shape:** [annual support + usage / extended pilot /
  Store upgrade / Witness add-on / no follow-on]
- **Estimated value if converted:** €[N]K/year
- **Decision timeline:** [date]
- **Blockers:** [budget / champion change / scope expansion / other]

## 10. Reference and case-study assets

- **Permission to cite publicly:** [yes / no / TBD]
- **Specific quote secured:** [yes / no — text if yes]
- **Case study agreed:** [yes / no / drafting]
- **Logo use rights:** [yes / no / TBD]

## 11. F-7 / known-limitation surface

Per the kickoff disclosure, the customer was told about the
producer-restart O(N) Merkle replay limitation (worst-case ~100ms
for 128 MiB segments × 1 KiB events). Note here:

- **Did the limitation matter to this customer's workload?** [no /
  yes — explain]
- **Did the customer ask about post-v0.1.0 mitigation?** [no /
  yes — flag for product roadmap]

[Witness only:]
- **Did the absence of Witness-side anchoring (D50.13) come up?**
  [no / yes — explain]
- **Was the storage-layer time-attestation recipe acceptable?**
  [yes / no — flag for product roadmap]

## 12. Filing

This report is filed at `prospects/[customer-name]/pilot-completion-
report.md` and referenced from:

- The customer's pilot folder index.
- The Aryamind pipeline tracker (next pilot's discovery references
  this one's lessons-learned).
- The next playbook revision's process-improvement input.

The customer-facing Acceptance Document is filed separately at
`prospects/[customer-name]/acceptance-{date}.md`.

## References

- `../witness-pilot-playbook.md` or `../store-pilot-playbook.md`
  §"Pilot wrap-up"
- `acceptance-document.md` — the customer-facing companion.
- `retrospective.md` — the team-facing retrospective template (if
  Aryamind has more than one delivery person by the time this is
  written).
