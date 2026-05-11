# Post-Pilot Retrospective — template

Held within 2 weeks of pilot acceptance. Joint between Aryamind and
the customer team — different from the internal Pilot Completion
Report, which is Aryamind-only.

The goal is honest mutual learning, not a sales conversation. The
post-pilot upsell discussion (if any) happens in a separate meeting,
not bundled into the retrospective.

Length target: 60-90 minutes call + 1-page written summary
distributed afterward.

---

## Template — retrospective agenda

> Subject: Onde [Witness / Store] pilot retrospective — [Customer Name]
>
> Now that the pilot has closed, I'd like to schedule a 60-minute
> retrospective. Goal: an honest joint look at what worked, what
> didn't, and what either side would change next time. Two outputs
> — one for your records, one for ours.
>
> **Attendees recommended**
>
> - **Aryamind:** Othman Chahboune.
> - **Customer technical sponsor + integration lead** (the team that
>   owned deployment).
> - **Customer business sponsor** (optional but recommended).
>
> **Ground rule:** the retrospective is not the venue for the post-
> pilot relationship discussion. If we want to talk about ongoing
> support, expansion, or a Store upgrade, that's a separate call we
> schedule once the retrospective is done.
>
> **Agenda**
>
> 1. **Recap** (5 min) — pilot scope, outcome, acceptance status.
>
> 2. **What worked** (15 min) — both sides take turns. Concrete
>    examples, not generalities.
>
> 3. **What didn't work** (20 min) — same shape. Honesty is the
>    currency here.
>
> 4. **Process gaps** (10 min) — things either side wishes had been
>    different in the discovery, kickoff, deployment, or
>    communication cadence.
>
> 5. **Documentation gaps** (10 min) — places the customer's team
>    hit ambiguity in the docs Aryamind shipped.
>
> 6. **Forward-looking** (10 min) — what the customer's team needs
>    next (operationally, not commercially), and what Aryamind needs
>    to know about the customer's roadmap.
>
> ---

---

## Internal notes — running the retrospective

- Open by acknowledging that the pilot was a partnership and
  honest feedback helps the next customer (and the customer's own
  next vendor pilot).
- Bring the Pilot Completion Report's "what didn't work" list as a
  starting prompt — but ask the customer first, then share.
- Don't get defensive. If the customer says discovery missed
  something, that's data, not a critique.
- If the customer surfaces a complaint that requires remediation
  (e.g. acceptance criterion was technically met but practically
  unusable), agree the remediation in writing on the call. Don't
  defer to "we'll get back to you."

## Written summary — template

Distribute within 48 hours of the retrospective. Single page;
shared with both sides.

> # Onde [Witness / Store] Pilot — Retrospective Summary
>
> **Customer:** [Customer name]
> **Pilot:** YYYY-MM-DD - YYYY-MM-DD
> **Retrospective date:** YYYY-MM-DD
> **Attendees:** [list]
>
> ## What worked
> - [bullet]
> - [bullet]
> - [bullet]
>
> ## What didn't work
> - [bullet]
> - [bullet]
>
> ## Process gaps
> - [bullet]
>
> ## Documentation gaps
> - [bullet]
>
> ## Action items
> | Action | Owner | Date |
> |--------|-------|------|
> | …      | …     | …    |
>
> ## Forward-looking notes
> [Two or three sentences. What the customer plans next; what
> Aryamind committed to follow up on.]
>
> ---
>
> Filed by Aryamind at `prospects/[customer-name]/retrospective-
> [date].md`. Customer copy delivered via the established Slack
> Connect channel.

## Outputs that feed the next pilot

- **Process improvements** → next playbook revision.
- **Documentation gaps** → docs backlog (`docs/customer-success/
  shared/` and the wedge-specific playbook).
- **Product gaps** → product roadmap (e.g. F-7 mitigation if a
  customer flagged it).
- **Reference assets** → if the retrospective surfaces a quotable
  observation, ask explicitly for permission to cite it.

## When NOT to hold a joint retrospective

- The pilot failed and the customer is hostile. Hold an internal
  retrospective only; do not subject either side to a joint
  conversation that will not be productive.
- The customer's team has churned and the new team has no context.
  Hold an internal retrospective; reach out to the new team
  separately if a post-pilot relationship is on the table.
- The customer is in active legal dispute with Aryamind. Defer to
  legal counsel.

## References

- `pilot-completion-report.md` — internal Aryamind report.
- `acceptance-document.md` — the customer-facing companion.
- `../witness-pilot-playbook.md` §"Pilot wrap-up"
- `../store-pilot-playbook.md` §"Pilot wrap-up"
