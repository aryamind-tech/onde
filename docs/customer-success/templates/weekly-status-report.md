# Status report — template

For Witness pilots: a daily 5-line summary during the deployment days
+ a single end-of-week status report.

For Store pilots: a weekly status report sent every Friday.

Sent to the customer's named contacts (technical sponsor, business
sponsor, procurement / project manager if applicable). Filed in the
pilot folder.

---

## Template — weekly status report

> Subject: Onde [Witness / Store] pilot — week [N] status — [Customer Name]
>
> Week of: [Monday] - [Friday]
> Pilot day [N] of [total]
>
> ---
>
> ### 1. Status
>
> **Overall:** [On track / At risk / Off track]
>
> One-paragraph summary in plain English. What did we do this week,
> what's next.
>
> ---
>
> ### 2. Acceptance criteria progress
>
> | Criterion                                           | Status                |
> |-----------------------------------------------------|-----------------------|
> | [Criterion 1 from the proposal]                     | Done / In progress / Not started |
> | [Criterion 2]                                        | …                     |
> | [Criterion N]                                        | …                     |
>
> ---
>
> ### 3. Completed this week
>
> - [Bullet 1]
> - [Bullet 2]
> - [Bullet N]
>
> ---
>
> ### 4. Planned for next week
>
> - [Bullet 1]
> - [Bullet 2]
> - [Bullet N]
>
> ---
>
> ### 5. Risks and blockers
>
> | Item | Owner | Target resolution |
> |------|-------|-------------------|
> | …    | …     | …                 |
>
> If empty: "No open risks or blockers."
>
> ---
>
> ### 6. Decisions needed from you
>
> - [Decision 1, if any]
> - [Decision 2, if any]
>
> If empty: "No decisions needed from your side this week."
>
> ---
>
> ### 7. Open questions
>
> - [Question 1, if any]
>
> ---
>
> Best,
> Othman

---

## Witness daily 5-line summary

For Witness pilots, send a 5-line message in the Slack Connect
channel each day during the deployment days. Replaces the weekly
report for the Witness wedge given the engagement is only one week.

```
Day [N] of [5-7]
Done today: [1-2 bullets]
Tomorrow: [1-2 bullets]
Risks: [either 1-line summary or "none"]
Need from you: [either 1-line ask or "nothing"]
```

The end-of-week report (Friday) summarises the week against the
acceptance criteria and is the formal artefact filed in the pilot
folder.

## Tone and content rules

- Be honest. "At risk" because of a real delay is acceptable;
  hiding it until the deadline is not.
- Keep status reports short. The customer's project manager will
  forward them; long reports get truncated or ignored.
- Quantify when possible — "verified 2.3M events" beats "verified a
  lot of events".
- Surface decisions early. "Need from you: confirm Kafka topic
  access by Wednesday" should not first appear on Friday.
- No marketing language. The status report is operational, not
  promotional. Save the success-story framing for the pilot
  completion report.

## Filing

Save each report to the pilot folder at `prospects/[customer-
name]/status/week-[N]-YYYY-MM-DD.md`. Daily summaries can be a
single rolling document `prospects/[customer-name]/status/witness-
deployment-daily.md` updated in place.

## References

- `../witness-pilot-playbook.md` §"Communication cadence"
- `../store-pilot-playbook.md` §"Communication cadence"
