# Which Onde deployment mode is right for me?

Three short questions that pick the starting mode for your context. Read the comparison
matrix and the per-mode docs after for the detail.

**Underlying frame.** Onde is evidence infrastructure for the moment something goes
wrong: *fraud-detection systems tell you something suspicious happened; Onde helps
prove what actually happened*. The two commercial modes — Augmentation (Witness wedge)
and Full (Store wedge) — are two shapes of that same value proposition; the
Verification-Only mode is the open Apache 2.0 surface on which both rest.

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

## Per-mode details that may sway the choice

Two small but important footguns:

- **External time anchoring (third-party RFC 3161 TSA proof of "this happened by
  time T") is shipped only on the Store-side path in v0.1.0** (per
  [SPEC_DECISIONS.md D50.7-D50.13](../SPEC_DECISIONS.md)). Store-side anchoring is
  default-enabled with FreeTSA primary + DigiCert fallback @ 24h cadence; operators
  opt out explicitly. Witness-side anchoring was removed for v0.1.0 (D50.13) because
  the v1.1.2 OWP file format does not carry a per-leaf schema-hash discriminator the
  verifier needs. If third-party time attestation on the chain itself is a hard
  requirement, that pushes you toward **Full Mode**; if it is nice-to-have, you can
  layer it at the storage tier in Augmentation Mode (write-once object store with
  TSA-signed object timestamps).

- **For evidence work — fraud investigation, formal audit, regulatory filing, dispute
  resolution — verification goes through the Java verifier** (`ma.aryamind.onde:
  onde-verify`), per spec §7.3. The browser tool at `verify.aryamind.ma` is a demo for
  ad-hoc spot-checks and intentionally has a narrower crypto surface. Plan your audit
  workflow around the Java CLI from day one; the browser tool is a complement, not a
  substitute.

## See also

- [Comparison matrix](comparison.md) — side-by-side capability + cost comparison
- [Augmentation Mode](augmentation.md) — full detail
- [Full Mode](full.md) — full detail
- [Verification-Only Mode](verification-only.md) — full detail
- [`STRATEGY_DECISIONS.md`](../../STRATEGY_DECISIONS.md) — locked decisions on what's
  in scope at MVP and what's deferred
