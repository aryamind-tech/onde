# Onde deployment patterns — comparison matrix

Side-by-side comparison of the three Onde deployment modes. Use the
[which-mode flowchart](which-mode.md) to pick a starting point; this matrix is the
detail behind it.

## Capability comparison

| Capability                              | [Augmentation](augmentation.md) | [Full](full.md)              | [Verification-Only](verification-only.md) |
|-----------------------------------------|---------------------------------|------------------------------|-------------------------------------------|
| Verifiable proofs                        | ✅ produce + verify             | ✅ produce + verify          | ✅ verify only                            |
| Tamper detection                         | ✅                              | ✅                           | ✅                                         |
| Producer-key attribution on every event | ✅                              | ✅                           | ✅ (from received `.owp`)                 |
| Strong consistency (sync replication)   | ❌ source-dependent             | ✅                           | n/a                                        |
| Fencing / split-brain protection         | ❌ source-dependent             | ✅                           | n/a                                        |
| Causal ordering enforcement              | ❌ source-dependent             | ✅                           | n/a                                        |
| Exactly-once aggregation                 | ❌                              | ✅ (`@OndeAggregationProducer`) | n/a                                     |
| Queryable history                        | ❌ (Kafka retention)            | ✅                           | n/a                                        |
| On-demand `.owp` generation for arbitrary range | ❌ (rotation-bound)         | ✅ (`onde witness` CLI)      | n/a                                        |
| Application changes required             | none                            | SDK integration              | none                                       |
| Customer-facing infrastructure to run    | Witness pods only               | Store cluster + SDK in apps  | none                                       |
| Apache 2.0 only                          | ❌ (Witness is commercial)      | ❌ (Store is commercial)     | ✅                                         |
| Vendor relationship required             | yes (Witness license)           | yes (Store license)          | no                                         |

## Integration effort

| Mode               | Time to first proof | Time to production            | Engineering profile        |
|--------------------|---------------------|-------------------------------|----------------------------|
| Augmentation       | day 1               | 1-2 weeks                     | ops engineer + Kafka familiarity |
| Full               | week 1              | 1-3 months                    | ops engineer + app-team SDK integrators |
| Verification-Only  | hour 1              | 1-3 days                      | one engineer to script the verification step |

## Cost profile

Approximate monthly infrastructure costs at moderate scale (~10K events/sec). License
costs are pilot-stage estimates per
[`STRATEGY_DECISIONS.md`](../../STRATEGY_DECISIONS.md); negotiate per engagement.

| Mode               | Compute            | Storage                | License (pilot)    | License (steady)    |
|--------------------|--------------------|------------------------|--------------------|---------------------|
| Augmentation       | $50-200            | $10-100                | €15-30K (4-8 wks)  | €30-100K/year       |
| Full               | $300-600           | $30-100 (Store) + $10-100 (`.owp` archival) | €50-100K (initial) | €100K+/year         |
| Verification-Only  | minimal            | per-customer policy    | €0                 | €0 (optional support engagement priced separately) |

## Customer profile fit

| Sector / context                              | Recommended mode    |
|-----------------------------------------------|---------------------|
| Existing Kafka, compliance audit need         | Augmentation        |
| Greenfield financial services, ordering matters | Full              |
| Greenfield insurance claims with lineage need | Full                |
| Migration verification (legacy → cloud)        | Augmentation (both sides) + Verification-Only at audit firm |
| Regulator receiving evidence                  | Verification-Only   |
| Audit firm cross-checking client deliverables | Verification-Only   |
| B2B counterparty receiving proofs             | Verification-Only   |
| Internal compliance team verifying upstream BU's proofs | Verification-Only |
| New event-driven product with a 5-year audit horizon | Full          |

## Vendor lock-in posture

A common procurement question is "what happens if Aryamind disappears?"

| Mode               | Without Aryamind                                                  |
|--------------------|-------------------------------------------------------------------|
| Augmentation       | Existing `.owp` files remain verifiable forever. Witness stops generating new ones. Customer either operates the existing Witness binary as long as it works, or moves to a competitor / in-house solution for new events. The Apache verifier means existing proofs are not lost. |
| Full               | Existing chain in Store cluster remains operational on the customer's hardware (the customer has the binary; commercial license terms cover continued use). New features and security patches stop. Customer builds an exit plan over a planned period. Apache verifier ensures historical proofs stay valid. |
| Verification-Only  | Zero impact. Apache 2.0 verifier is forked / mirrored / re-implementable from the published spec. |

The Apache 2.0 protocol + verifier layer is the shared exit path for all three modes:
historical proofs always remain verifiable.

## Migration paths between modes

| From → To                          | Path                                                                     |
|------------------------------------|--------------------------------------------------------------------------|
| Augmentation → Full                | Integrate SDK in producing apps over time; run Witness alongside until last producer migrated; decommission Witness |
| Full → Augmentation                | Atypical — Full's guarantees are usually a one-way move. Possible if requirements relax (regulatory change, etc.) |
| Verification-Only → Augmentation/Full | If the customer's role expands from downstream consumer to event producer, add Witness or Store; the existing verifier setup keeps working |
| Augmentation/Full → Verification-Only | Decommissioning event-production while continuing to verify received proofs |

## See also

- [Augmentation Mode](augmentation.md)
- [Full Mode](full.md)
- [Verification-Only Mode](verification-only.md)
- [Which mode is right for me?](which-mode.md)
