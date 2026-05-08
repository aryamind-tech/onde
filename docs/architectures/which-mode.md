# Which Onde deployment mode is right for me?

Three short questions that pick the starting mode for your context. Read the comparison
matrix and the per-mode docs after for the detail.

## Question 1 — Producing or verifying?

**Are you producing events that need to be verifiable, or only verifying events you've
received from elsewhere?**

- 🎯 **Only verifying** (auditor, compliance team, regulator, counterparty receiving
  proofs) → **[Verification-Only Mode](verification-only.md)**. Stop here.
- ↓ **Producing events** → continue to Q2.

## Question 2 — Existing event infrastructure?

**Do you already have a working event infrastructure (Kafka, Kinesis, Pulsar, similar)
with applications writing to it?**

- 🎯 **Yes, and it's working** → **[Augmentation Mode](augmentation.md)** is the
  default. Start here unless Q3 forces Full Mode. You can migrate to Full later if your
  needs change.
- ↓ **No, building greenfield** → continue to Q3.
- ↓ **Yes but happy to replace** → continue to Q3.

## Question 3 — Strong consistency required?

**Do you need any of: sync replication, fencing, exactly-once aggregation across
producers, causal-ordering enforcement, or queryable event history?**

These are guarantees the broker layer (Kafka, etc.) doesn't provide on its own.

- 🎯 **Yes** → **[Full Mode](full.md)**. Onde Store is the event source of truth. SDK
  integration in producing apps. Higher integration cost; higher capability ceiling.
- 🎯 **No** → **[Augmentation Mode](augmentation.md)**. Run Onde Witness against
  whatever event infrastructure you build/keep. Can revisit later if needs change.

## Summary

```
                       are you producing events?
                            /              \
                          NO              YES
                          │                 │
                          ▼                 ▼
                ┌──────────────────┐    existing infra?
                │ Verification-Only │       │
                │      Mode         │     /   \
                └──────────────────┘   YES    NO/replace
                                        │       │
                                        ▼       ▼
                                  Augmentation?   need strong consistency?
                                                  │           │
                                                  NO         YES
                                                  │           │
                                                  ▼           ▼
                                            Augmentation     Full
                                              Mode           Mode
```

## When in doubt

If you're a regulated enterprise with existing Kafka and your immediate driver is an
audit / compliance / migration-verification need, the answer is almost always
**[Augmentation Mode](augmentation.md)**. It's the lowest-friction starting point and
the most common pilot path. You can evolve to Full later — many customers will, but
that's a 6-12 month decision, not a day-1 one.

If you're greenfield in financial services, healthcare event sequencing, or anything
where the *ordering* and *lineage* of events matter cryptographically, **[Full
Mode](full.md)** is the design fit even if integration cost is higher.

If you're an audit firm or regulator on the receiving side, **[Verification-Only
Mode](verification-only.md)** is the entire fit and there is no upsell — Aryamind has
no commercial relationship in that mode by design.

## See also

- [Comparison matrix](comparison.md) — side-by-side capability + cost comparison
- [Augmentation Mode](augmentation.md) — full detail
- [Full Mode](full.md) — full detail
- [Verification-Only Mode](verification-only.md) — full detail
- [`STRATEGY_DECISIONS.md`](../../STRATEGY_DECISIONS.md) — locked decisions on what's
  in scope at MVP and what's deferred
