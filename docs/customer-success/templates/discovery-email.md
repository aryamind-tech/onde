# Discovery email — outreach template

Use for the first written contact with a prospect after a warm intro,
inbound enquiry, or in-person conversation. Adapt to the wedge
suggested by the prospect's situation; the version below is wedge-
neutral and ends by surfacing both wedges briefly.

Tone: professional, concrete, anti-fraud / evidence framing per S5.
Avoid marketing language — the buyer is a CFO, CRO, GC, or CTO, not
a prospect for a SaaS dashboard.

---

## Template — wedge-neutral first contact

> Subject: Onde — verifiable event records for [their domain]
>
> [Name],
>
> Following up on [intro / our conversation at / your enquiry via]. I
> wanted to share a concrete starting point.
>
> Onde produces tamper-evident evidence files (`.owp` format) from
> event streams. The intended use is fraud investigation, audit
> defense, and regulatory readiness — situations where you need to
> answer the question *"can you prove these records were never
> altered?"* under cross-examination.
>
> Two pilot shapes, depending on your situation:
>
> - **One-week, one-Kafka-topic engagement** (€15-30K). Onde Witness
>   reads from your existing Kafka cluster and produces verifiable
>   `.owp` files in storage you control. No application changes. The
>   deliverable is `.owp` files your auditor or forensic
>   investigator can verify on their own laptop with the open-source
>   verifier.
>
> - **Four-to-six week engagement** (€50-100K) for greenfield
>   builds. Onde Store deploys as a 3-node cluster integrated with
>   one or two of your event-producing applications. Cryptographic
>   chaining at the source, with the same `.owp` evidence-file
>   output.
>
> If the situation you're working on fits one of these shapes I'd
> like to schedule a 30-minute call to understand the specifics — the
> regulator or audit driver, the existing infrastructure, the
> stakeholders, and the timeline. After the call I can share a
> written proposal within a week.
>
> The verifier is Apache 2.0 and runs anywhere — your auditors will
> not need a relationship with Aryamind to verify proofs we generate.
> That tends to be the question that comes up first.
>
> Best,
> Othman Chahboune
> Aryamind SARL
>
> ---
> Useful links:
> - https://aryamind.ma/onde — overview
> - https://verify.aryamind.ma — open-source verifier (browser demo)
> - Public verifier source: github.com/aryamind-tech/onde-verify
> (Apache 2.0)

---

## Variant — Witness wedge specific (when discovery already
established existing-Kafka context)

Replace the "Two pilot shapes" paragraph with:

> Based on your existing Kafka infrastructure, the natural starting
> point is a **one-week, one-Kafka-topic Witness pilot** (€15-30K).
> Onde Witness reads from your Kafka cluster and produces verifiable
> `.owp` files in storage you control. No changes to your producing
> applications. The deliverable is `.owp` files your auditor or
> forensic investigator can verify independently with the open-source
> verifier, plus a redacted operator review showing the cryptographic
> chain holds end-to-end.

---

## Variant — Store wedge specific (when discovery already established
greenfield context)

Replace the "Two pilot shapes" paragraph with:

> Based on the greenfield system you described, the natural starting
> point is a **four-to-six week Store pilot** (€50-100K). Onde Store
> deploys as a 3-node cluster, integrated with one or two of your
> event-producing applications via the Onde SDK. You get sync-
> replicated, cryptographically chained event storage with native
> evidence generation — the `.owp` files come out as a property of
> normal writes, not as a separate batch process.

---

## What NOT to write

- Don't list features. The buyer's question is "does this solve my
  problem", not "what does it have".
- Don't mention "blockchain", "audit log", "log management", "SIEM",
  "observability platform". Surface-language rules per
  `STRATEGY_DECISIONS.md` S5.
- Don't promise specific regulatory acceptance ("SOC 2", "ISO
  27001", "HIPAA-compliant"). Onde produces evidence; the customer's
  controls regime determines acceptance.
- Don't quote uptime numbers or SLAs. v0.1.0 is a pilot offering.
- Don't include screenshots in the first email — the architecture
  diagrams in `docs/architectures/` are for the second-call deck.
- Don't sign as "the team" or "Aryamind" — sign as Othman, by name.
  This is a one-founder operation; pretending otherwise erodes trust
  during procurement.

## Follow-up cadence

- T+0: send email.
- T+5 business days: short follow-up if no reply ("circling back —
  did the framing land for you?").
- T+15 business days: third and final follow-up ("I'll close this
  thread on my end; reach out anytime if the situation changes").
- After third follow-up: archive. Do not chase further. Re-engage
  only if the prospect reaches out OR if a meaningful trigger
  surfaces (their company in the news, regulatory event in their
  sector, mutual contact prompts).

## References

- `STRATEGY_DECISIONS.md` S5 — surface language.
- `STRATEGY_DECISIONS.md` S12 — two-wedge composition.
- `../shared/discovery-qualification.md` — what the discovery call
  itself covers.
