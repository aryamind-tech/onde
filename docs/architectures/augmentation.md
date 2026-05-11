# Augmentation Mode

Onde Witness produces verifiable proofs from your existing event streams. Your event
infrastructure stays unchanged.

## Positioning — fraud-investigation evidence + audit defense

This is the **Witness wedge** of the Onde commercial offering (per
[`STRATEGY_DECISIONS.md` S12 + S20](../STRATEGY_DECISIONS.md)). The differentiation
sentence: *fraud-detection systems tell you something suspicious happened; Onde helps
prove what actually happened.* Augmentation Mode is the v0.1.0 default for prospects who
already have a working event infrastructure (Kafka, Kinesis, Pulsar, similar) and need
to add **cryptographic anchoring of those streams to produce tamper-evident, evidence-
grade `.owp` files** for fraud investigation, dispute resolution, and audit defense.
Insider-threat resilience — the property that the operator running the system cannot
backdate or alter records without leaving a cryptographic break — is the differentiator
from existing detection and audit tooling.

The pilot pitch is concrete: *one week, one Kafka topic, deliver a `.owp` file your
auditor can verify with the open-source CLI on their own laptop.* See
[`STRATEGY_DECISIONS.md` S5 / S5.1](../STRATEGY_DECISIONS.md) for the surface-language
rules that govern this positioning.

## Who this is for

Organisations that:

- Already have a working event infrastructure (Kafka, Kinesis, Pulsar, etc.)
- Need cryptographic verification for audit, compliance, or evidence purposes
- Cannot or do not want to migrate event-producing applications
- Want to start with the lowest possible integration cost

This is the most common deployment pattern and the v1 default for most pilots.

## What you get

- Cryptographically verifiable `.owp` files from your event streams
- Tamper-evident audit trails for compliance use
- Independent verification — Apache 2.0 verifier, runs anywhere, no vendor lock-in
- Verifiable evidence that survives the Onde vendor lifecycle (auditors can verify proofs
  forever using only open-source tooling)

## What you don't get

- **Strong consistency guarantees** beyond what your event source provides — Witness can
  only prove what Kafka delivered, not that Kafka delivered everything
- **Native event-store features** — sync replication with fencing, exactly-once
  aggregation, causal-ordering enforcement live in Full Mode (Onde Store), not here
- **Recovery from source-side data loss** — if Kafka loses data before Witness reads it,
  the proof shows what Witness saw, not what was lost
- **External time anchoring on the witness path in v0.1.0** — per
  [SPEC_DECISIONS.md D50.13](../SPEC_DECISIONS.md), Witness-side anchor scaffolding was
  removed for v0.1.0 because the v1.1.2 OWP file format does not carry the per-leaf
  schema-hash discriminator the verifier needs to surface anchors from a Witness file.
  External time anchoring ships **only on the Store-side path** (D50.7) in v0.1.0;
  Witness customers who need third-party time attestation use a complementary mechanism
  (e.g., archive `.owp` files into a write-once store with a TSA-signed object timestamp
  at the storage layer). Witness-side anchoring returns post-MVP behind a customer-driven
  OWP format bump.

If you need any of those, see [Full Mode](full.md).

## Architecture

```
┌─────────────┐     ┌──────────┐
│ App         │ ──► │ Kafka    │
│ Producers   │     │ Cluster  │
└─────────────┘     └────┬─────┘
                         │
                         │ Kafka consumer protocol
                         ▼
                    ┌──────────┐
                    │ Onde     │
                    │ Witness  │
                    └────┬─────┘
                         │ writes
                         ▼
                  ┌──────────────┐
                  │ .owp files   │
                  │ (S3 / FS)    │
                  └──────┬───────┘
                         │ verified by
                         ▼
                  ┌──────────────┐
                  │ Onde Verify  │
                  │ (CLI/WASM/   │
                  │  Library)    │
                  └──────────────┘
```

## Components

| Component         | License            | Deployment                                | Configuration |
|-------------------|--------------------|-------------------------------------------|---------------|
| Onde Witness      | Proprietary commercial | Container next to Kafka (1-3 instances) | YAML — see [`onde-witness/docs/configuration.md`](https://github.com/aryamind-tech/onde-witness/blob/main/docs/configuration.md) |
| Onde Verify       | Apache 2.0         | Anywhere (CLI, library, or browser)       | None          |
| Onde Protocol     | Apache 2.0         | Implicit (consumed by Witness and Verify) | None          |

**Customer-managed** (already in your environment): Kafka cluster (existing, unchanged),
S3 bucket or filesystem for `.owp` output.

## Data flow

1. Application produces events to existing Kafka topic — **no change to application**.
2. Onde Witness consumes from the topic via a dedicated consumer group, read-only.
3. Witness builds a Merkle tree over each batch of events according to the rotation
   policy (time, count, or size).
4. Witness signs the proof with its instance signing key (ECDSA P-256).
5. Witness writes the `.owp` file to the configured destination — local filesystem for
   small deployments, S3 for production.
6. **Verification**: anyone with the `.owp` file and the Witness public key uses Onde
   Verify (CLI, Java library, or in-browser WASM) to confirm: signatures valid, hash
   chain intact, Merkle proofs correct, no tampering.

## Integration effort

| Phase                                       | Calendar time |
|---------------------------------------------|---------------|
| Provision Witness deployment, configure Kafka access | Day 1-2       |
| Configure output destination (S3 with KMS, IAM)      | Day 3-4       |
| Validation testing, observability integration       | Day 5-7       |
| Production rollout                                  | Week 2        |

**Total: 1-2 weeks for technical integration.** Customer-side legal/compliance approval
typically takes longer than the technical work — start that conversation early.

## Operational footprint

**Witness instances:**

- Stateless — offset tracking via Kafka consumer group
- Horizontal scaling: one Witness instance per Kafka partition (multiple Witnesses in the
  same consumer group share work)
- Resource: 1-2 CPU, 2-4 GiB memory per instance
- Monitoring: Prometheus metrics endpoint exposed on `:9090`; the metrics catalog and
  reference dashboard are deferred to Witness-side observability work (mirrors
  `onde-store/docs/observability/`)

**Customer ops impact:**

- New Witness pods/containers to monitor
- New S3 bucket / filesystem path to monitor for `.owp` output
- Existing Kafka cluster: no change to ops procedures

## Cost considerations

**License:** proprietary commercial — see commercial license agreement for terms; private
direct delivery only (no Docker Hub or public registry).

**Infrastructure** (estimates for moderate scale, ~10K events/sec):

| Item                                | Approximate monthly cost |
|-------------------------------------|--------------------------|
| Witness compute (3 instances)       | $50-200 (cloud-dependent) |
| S3 storage (`.owp` files compress well) | $10-100 (retention-dependent) |
| Kafka                                | existing, no incremental cost |

**Pilot engagement:** typically €15-30K for a 4-8 week pilot including deployment
support, validation, and customer training. Ongoing engagement: €30-100K/year.

## Migration path

Starting in Augmentation Mode is the recommended default. Forward paths:

- **To Full Mode**: integrate the Onde SDK in event-producing applications over time.
  Witness can run alongside Store during the transition; you decommission Witness once
  all producers have been migrated.
- **To Verification-Only Mode**: not typically a forward migration; Verification-Only
  Mode is for downstream verification of received proofs (e.g. an auditor receiving
  `.owp` files from a counterparty), not a step-down from full proof generation.

## Common questions

**Q: Does Witness affect Kafka performance?**
A: Witness is a Kafka consumer like any other. Resource impact on your Kafka cluster is
the cost of one additional consumer group.

**Q: What happens if Witness crashes mid-batch?**
A: Witness commits Kafka offsets only after the containing `.owp` file is durably
written. A crash mid-write replays from the last committed offset; the resulting `.owp`
file is byte-identical to one produced by a non-crashing run for the same offset range.
No duplicate proofs, no gaps.

**Q: What happens if Kafka loses data?**
A: Witness only proves what it observed. If Kafka loses data before Witness reads it,
Witness cannot reconstruct it — that's a Full Mode capability. Augmentation Mode does
not protect against event-source data loss.

**Q: How do I know my `.owp` files are correct?**
A: Run them through Onde Verify (CLI, library, or `verify.aryamind.ma`). Verification is
independent of Witness — anyone with the producer's public key can confirm.

**Q: Which verifier should the audit team use?**
A: For evidence work — fraud investigation, regulatory filing, formal audit defense —
use the **Java verifier** (`ma.aryamind.onde:onde-verify` from Maven Central, the shaded
CLI jar from GitHub Releases, or the GraalVM native-image binary). Per spec §7.3, the
Java verifier is the **authoritative** implementation: full feature surface, full RFC
3161 TimeStampToken cryptographic verification, every spec section §4-§9 implemented.
The Python verifier (`onde-verify-python`) is a validation-gate **reference**
implementation — not customer-facing. The browser WASM verifier at
`verify.aryamind.ma` is a **demo**: drag-and-drop confirmation that an `.owp` is
cryptographically intact, intentionally narrower in scope (it does not perform full
RFC 3161 TSA-signature verification). Demo is fine for ad-hoc checks; evidence work
goes through the Java verifier.

**Q: Can I run multiple Witness instances against the same topic?**
A: Yes. Witnesses sharing a `consumer_group` divide partitions between them — Kafka's
group rebalance handles partition assignment. Each Witness uses its own signing key, so
the resulting `.owp` files are signed by the specific instance that produced them.

## Reference deployment

A concrete example. **10K events/sec Kafka, 3-node Witness cluster, S3 + KMS, hourly
rotation, 7-year retention.**

```yaml
# witness-config.yaml (excerpt; see configuration.md for full schema)
identity:
  instance_id: prod-witness-eu-1
  signing_key_path: /etc/onde-witness/keys/witness.key

log: payments

input:
  type: kafka
  bootstrap_servers: ["kafka-1:9093", "kafka-2:9093", "kafka-3:9093"]
  topics: ["payments-prod"]
  consumer_group: onde-witness-payments-prod
  starting_offset: earliest
  max_poll_records: 1000
  security:
    security.protocol: SASL_SSL
    sasl.mechanism: SCRAM-SHA-512

output:
  type: s3
  bucket: customer-onde-audit-trail
  region: eu-west-1
  prefix: payments/2026/

rotation:
  interval: PT1H
  max_size_mb: 100
```

Three instances of this config, each with a distinct `instance_id`, run on separate
Kubernetes nodes (anti-affinity to spread across AZs). Output bucket has KMS encryption
at rest, lifecycle rules transitioning to Glacier after 90 days, retention policy of 7
years for the regulatory requirement.

## See also

- [Full Mode](full.md) — for greenfield builds
- [Verification-Only Mode](verification-only.md) — for auditors / downstream consumers
- [Comparison matrix](comparison.md) — side-by-side capabilities
- [Which mode is right for me?](which-mode.md) — self-evaluation flowchart
- [`onde-witness/examples/sales-demo/`](https://github.com/aryamind-tech/onde-witness/tree/main/examples/sales-demo) —
  60-second runnable demo of this pattern
