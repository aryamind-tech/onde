# Onde deployment patterns — comparison matrix

Side-by-side comparison of the three Onde deployment modes. Use the
[which-mode flowchart](which-mode.md) to pick a starting point; this matrix is the
detail behind it.

## Sales-motion mapping

The three deployment modes correspond directly to the dual-pitch sales motion locked in
[STRATEGY_DECISIONS.md S12 + S20](../STRATEGY_DECISIONS.md):

| Mode               | Sales pitch                       | Customer profile                                                    |
|--------------------|-----------------------------------|---------------------------------------------------------------------|
| Augmentation       | **Witness wedge**                 | Existing event infra (Kafka), need cryptographic anchoring of those streams to produce evidence-grade `.owp` for fraud investigation / audit defense. v0.1.0 default. |
| Full               | **Store wedge**                   | Greenfield, want native verifiable storage with chain-source ordering and lineage. |
| Verification-Only  | **Open layer (no commercial pitch)** | Auditor / regulator / counterparty receiving `.owp` from a producer. Trust-anchor for the dual-pitch; Apache 2.0 only. |

Both wedges instantiate the same evidence-infrastructure platform identity (S1) for
two different deployment shapes; the surface positioning is *fraud-investigation
evidence + audit defense with insider-threat resilience* per S5.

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
| External time anchoring (RFC 3161 TSA), default-enabled | ❌ removed in v0.1.0 per [D50.13](../SPEC_DECISIONS.md) | ✅ Store-side via [D50.7-D50.12](../SPEC_DECISIONS.md) (FreeTSA primary + DigiCert fallback @ 24h) | ✅ verifies anchors on received `.owp` (Java verifier authoritative for full RFC 3161) |
| Application changes required             | none                            | SDK integration              | none                                       |
| Customer-facing infrastructure to run    | Witness pods only               | Store cluster + SDK in apps  | none                                       |
| Apache 2.0 only                          | ❌ (Witness is commercial)      | ❌ (Store is commercial)     | ✅                                         |
| Vendor relationship required             | yes (Witness license)           | yes (Store license)          | no                                         |

## Verifier-roles matrix (per spec §7.3)

All three modes ultimately produce or consume `.owp` files that get verified somewhere.
Choosing the right verifier for the job is the operator's decision; spec §7.3 locks
distinct roles for the three implementations:

| Verifier                           | Role           | Use in Augmentation               | Use in Full                       | Use in Verification-Only          |
|------------------------------------|----------------|-----------------------------------|-----------------------------------|-----------------------------------|
| Java (`onde-verify`)               | AUTHORITATIVE  | Customer auditor verifies `.owp` for evidence | Customer auditor verifies on-demand `.owp` from `onde witness` CLI; full RFC 3161 TSA verification | **Default for all evidence work** |
| Python (`onde-verify-python`)      | REFERENCE      | Validation-gate only              | Validation-gate only              | Validation-gate only — not customer-facing |
| WASM (`verify.aryamind.ma`)        | DEMO           | Sales / spot-check                | Sales / spot-check                | Ad-hoc browser confirmation; **NOT for evidence** (narrower crypto scope; surfaces `EXTERNAL_TIME_ANCHOR_INVALID` for real TSA tokens) |

The cross-impl conformance harness asserts byte-identical PASS/FAIL across all three
implementations on the documented corpus; the WASM demo's narrower RFC 3161 surface is
the documented intentional divergence (D-WASM-3).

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
