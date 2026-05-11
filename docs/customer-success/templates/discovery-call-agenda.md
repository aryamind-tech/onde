# Discovery call agenda — template

Send this to the prospect 24-48 hours before the call. Keeps the call
on-track, gives them time to pull the right people in, and signals
that you operate as a business rather than improvising.

Length target: 45 minutes (60 minutes booked, 15 minutes buffer).

---

## Template — first discovery call

> Subject: Onde discovery — agenda for [date / time]
>
> [Name],
>
> Looking forward to the call on [date]. Suggested 45-minute agenda
> below; happy to adjust.
>
> **Goal of the call:** understand your situation well enough that I
> can come back within a week with a written proposal — pilot shape,
> scope, timeline, fixed-price quote — or with a clear "Onde isn't
> the right fit, here's what is."
>
> **Agenda**
>
> 1. **Context and trigger** (10 min)
>    - The situation that brought this conversation onto your
>      roadmap.
>    - The specific driver — regulatory inspection, audit cycle,
>      litigation, internal incident, M&A, customer demand.
>    - Audience for the verified evidence (auditors, regulators,
>      legal counsel, internal compliance, the board).
>
> 2. **Current state** (10 min)
>    - Event infrastructure already in production.
>    - Today's approach to evidence retention.
>    - What's not working about it.
>
> 3. **Stakeholders and timeline** (10 min)
>    - Technical sponsor.
>    - Business sponsor / budget owner.
>    - Procurement path.
>    - The deadline that drives this.
>
> 4. **Constraints** (10 min)
>    - Cloud / on-prem / hybrid; data residency.
>    - Network egress posture (open, allowlisted, air-gap).
>    - Existing PKI / TSA relationships.
>    - Vendor onboarding requirements (security review, GDPR,
>      insurance, etc.).
>
> 5. **Next steps and open questions** (5 min)
>    - Confirmed next step (proposal in [N] days).
>    - Anything you need from me to move this forward internally.
>
> **What I'd ask you to bring**
>
> - The technical sponsor on the call if possible — they're the
>   person who'll drive integration and they can answer the
>   constraint questions in section 4.
> - A rough sense of the timeline driver (don't need a date; need to
>   know "next quarter" vs "next year").
>
> **What I'll bring**
>
> - A short architecture overview if context calls for it (5-10 min).
> - Concrete pilot shape proposal at the end of section 5 if there's
>   clearly a fit.
>
> Best,
> Othman

---

## Internal notes — running the call

Use the question scripts in `../shared/discovery-qualification.md` §2
as the actual question bank. Don't read them off — use them as a
checklist that you covered every dimension by the end of the call.

Take notes during the call against the Discovery Summary template
(`discovery-summary.md`). You will write up the summary within 24
hours while the call is fresh.

If the prospect veers into a tangent (their pet feature request, a
competitor comparison, an unrelated technology question), park it
politely:

> Good question — let me write that down and come back to it in the
> proposal so we keep this hour focused on the situation. [Make a
> visible note.] Can we go back to [whatever section you were in]?

If by minute 30 you have not surfaced a real driver, the discovery
is going to fail-soft — the prospect is in exploration mode, not
buying mode. Acknowledge it explicitly:

> Based on what I'm hearing, this sounds more like a "let me
> understand the space" conversation than an "I need this by Q3"
> conversation. That's fine — happy to keep talking — but I'd
> propose I send you the architecture overview and a couple of
> reference deployments to read, and we reconnect when there's a
> concrete trigger.

Document this honestly in the Discovery Summary; the deal is in the
"watch list" rather than the "active pipeline".

## Second discovery call (when needed)

Most prospects need a second 30-minute call before proposal. Common
reasons:

- Technical sponsor wasn't on the first call; needs a separate
  conversation with them.
- Business sponsor wants to weigh in directly before approving the
  spend.
- Constraints surfaced in the first call that need a follow-up
  (security review process, residency, integration specifics).

The second-call agenda is shorter and more targeted:

> 1. Recap what we covered (5 min).
> 2. The specific topic the second call is for (15-20 min).
> 3. Confirm pilot shape and timeline for proposal (5 min).

After the second call, the proposal goes out within 3-5 business
days.

## References

- `../shared/discovery-qualification.md` — full discovery question
  bank.
- `discovery-summary.md` — write-up template.
