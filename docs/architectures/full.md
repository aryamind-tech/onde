# Full Mode

Applications write to Onde Store directly via the SDK. Store is the event source of
truth, with strong consistency, sync replication, fencing, exactly-once aggregation, and
causal-ordering enforcement.

## Positioning — tamper-resistant infrastructure with native evidence generation

This is the **Store wedge** of the Onde commercial offering (per
[`STRATEGY_DECISIONS.md` S12 + S20](../STRATEGY_DECISIONS.md)). Where
[Augmentation Mode](augmentation.md) is the Witness wedge — bolt cryptographic
verifiability onto an existing event broker — Store mode is for organisations
**designing new systems where ordering and lineage matter cryptographically, not just
operationally**. Application writes are chain-hashed and signed at the source; the Store
cluster is the system of record; the same `.owp` evidence-grade proof format that
Augmentation produces is generated on-demand from the chain via the `onde witness` CLI.

The differentiation sentence (per [S5](../STRATEGY_DECISIONS.md)) holds at this tier
too: *fraud-detection systems tell you something suspicious happened; Onde helps prove
what actually happened.* In Full Mode you also get cryptographic proof of ordering,
which Augmentation can only inherit from the upstream broker.

## Who this is for

Organisations that:

- Are building greenfield event infrastructure
- Need strong durability guarantees beyond what mainstream event brokers provide
- Need causal ordering and lineage queryability as first-class features
- Have engineering resources to integrate the Onde SDK in applications
- Treat verifiability as a core architectural property, not an audit-time add-on

Typical sectors: regulated financial services, healthcare event sequencing, public-sector
e-government workflows, supply-chain custody.

## What you get

Everything from [Augmentation Mode](augmentation.md), plus:

- **Sync replication** with quorum acknowledgement — writes only ack after at least 2 of
  3 nodes durably accept
- **Fencing** — split-brain protection via etcd-coordinated active-set membership; only
  one node accepts writes for any given producer at a time
- **Exactly-once aggregation** across multiple producers (`@OndeAggregationProducer` in
  the SDK)
- **Causal ordering** — `intendedAfter` predecessors enforced server-side; consumers see
  events in causal order
- **Provable read-your-writes** consistency
- **Queryable history** — read events back from Store, verify the chain end-to-end at
  any time
- **`onde witness` CLI subcommand** — generate `.owp` proofs for arbitrary time ranges
  on demand from the Store cluster
- **External time anchoring (RFC 3161 TSA), default-enabled** — per
  [SPEC_DECISIONS.md D50.7-D50.12](../SPEC_DECISIONS.md), `OndeNodeServer` wires a
  `StoreTimeAnchorScheduler` automatically. The bundled defaults anchor against
  **FreeTSA primary + DigiCert fallback at 24h cadence** (`defaultBundledTimeAnchoring`,
  D50.8). Anchors land as ordinary `external.time-anchor` lifecycle events on the chain,
  signed and Merkle-included like every other event. The bundled TSA roots ship in the
  open-source verifier (`TsaTrustStore.defaultBundledRoots()`, D50.11), so anchor
  verification works out of the box. Operators opt out via
  `.timeAnchoring(StoreTimeAnchoringConfig.disabled())` or override TSA / cadence /
  redundancy by supplying their own config; either way the operator-facing startup
  notice (D50.10) names what the node will do before it does it.

## What you don't get

- **Augmentation simplicity** — applications must be modified to use the SDK; this is
  not zero-touch the way Witness is
- **Compatibility with existing Kafka pipelines** without an explicit bridge
- **A turnkey hosted service** — Onde Store is operated by the customer (or by Aryamind
  under a managed-service engagement, which is post-MVP)

## Architecture

```
┌─────────────┐     ┌────────────────────────────────┐
│ App         │ ──► │ Onde SDK (in-app library)      │
│ Producers   │     │ ma.aryamind.onde:onde-sdk-     │
│             │     │ java-{core,pro}                │
└─────────────┘     └─────────────┬──────────────────┘
                                  │ gRPC + mTLS
                                  ▼
                        ┌──────────────────────┐
                        │  Onde Store cluster  │
                        │  (3 nodes, 1 region) │
                        │  ┌────┐ ┌────┐ ┌────┐│
                        │  │ N1 │ │ N2 │ │ N3 ││
                        │  └────┘ └────┘ └────┘│
                        │  sync replication,   │
                        │  fencing, etcd coord │
                        └──────────┬───────────┘
                                   │
                ┌──────────────────┼──────────────────┐
                ▼                  ▼                  ▼
          ┌──────────┐     ┌─────────────┐   ┌──────────────┐
          │ Consumer │     │ onde witness│   │ Onde Verify  │
          │ apps     │     │ CLI         │   │ Java         │
          │ (causal- │     │ (on-demand  │   │ AUTHORITATIVE│
          │  aware)  │     │  .owp gen)  │   │ (per §7.3)   │
          └──────────┘     └──────┬──────┘   └──────────────┘
                                  │
                                  ▼
                            ┌──────────┐
                            │ .owp     │
                            └──────────┘

                Store node also emits, default-enabled:
                ┌──────────────────────────────────┐
                │ external.time-anchor             │
                │ (RFC 3161 TSA tokens, 24h cadence│
                │  FreeTSA primary + DigiCert      │
                │  fallback — D50.7-D50.12)        │
                └────────────┬─────────────────────┘
                             ▼ (chained as ordinary lifecycle event)
                       Onde Store chain
```

## Components

| Component                    | License            | Deployment                          |
|------------------------------|--------------------|-------------------------------------|
| Onde Store                   | Proprietary commercial | 3-node cluster (StatefulSet on Kubernetes; or VMs / bare metal) |
| `onde-sdk-java-core`         | Apache 2.0         | In every event-producing app (Maven Central jar) |
| `onde-sdk-java-pro`          | Proprietary commercial | In apps that need batching, retry, lifecycle, aggregation runtime |
| `onde-cli` (operator)        | Proprietary commercial | Operator workstations and Store nodes |
| Onde Verify                  | Apache 2.0         | Anywhere (consumes `.owp` files from `onde witness` CLI) |
| etcd                         | Apache 2.0 (sister project) | 3-node cluster co-located with or separate from Store |

**Customer-managed:**

- 3 hosts for the Store cluster (different failure domains required)
- etcd cluster
- TLS PKI for client and inter-node authentication

## Data flow

1. Application code uses `@OndeProducer` / `@OndeConsumer` annotations + the SDK's
   fluent `EventProducer` to write events.
2. SDK signs the event with the producer's ECDSA P-256 key (open-source `EventSigner`),
   serialises canonical bytes, and sends via gRPC to the Store leader.
3. Store leader writes to local Chronicle Queue + RocksDB, then syncs to backups.
4. Once `min_replicas_for_ack` (default 2) backups confirm, the leader returns the
   write ack to the SDK.
5. Consumers read directly from Store — causal-aware consumers honour `intendedAfter`
   predecessor lists, ensuring delivery order matches the producer's causal intent.
6. **On-demand proof generation:** `onde witness --log=payments --from=... --to=...`
   reads the relevant chain range from Store and produces an `.owp` file equivalent to
   what Witness would have produced from a Kafka source.
7. **Verification** (independent of Store): the `.owp` is verified by `onde-verify`
   wherever — auditor's laptop, browser at `verify.aryamind.ma`, embedded library in a
   compliance-reporting tool.

## Integration effort

| Phase                                                    | Calendar time |
|----------------------------------------------------------|---------------|
| Deploy Store cluster (see deployment guide)             | Week 1        |
| SDK integration in pilot application                     | Week 2-3      |
| Validation testing, observability integration            | Week 4        |
| Pilot rollout (one application or one bounded context)   | Week 5-6      |
| Expansion to additional applications                     | Month 2-3     |

**Total: 1-3 months for technical integration**, scaling with the number of producing
applications and the complexity of their existing event-handling code.

## Operational footprint

**Store cluster:**

- 3 nodes, single region (multi-region post-MVP)
- Per-node: 8+ GiB RAM, 4+ CPU cores, 100+ GiB SSD
- Sync replication; one node down is tolerable
- Internal gossip + replication protocol; gRPC server for clients
- Detailed deployment + ops procedures: see
  [`onde-store/docs/deployment.md`](https://github.com/aryamind-tech/onde-store/blob/main/docs/deployment.md)
  and [`operations.md`](https://github.com/aryamind-tech/onde-store/blob/main/docs/operations.md)

**Customer ops impact:**

- New 3-node stateful service to operate (more demanding than stateless Witness)
- Backup/restore procedures, key rotation, version upgrades
- Observability stack (metrics + logs + alerts) for the Store cluster
- Capacity planning for retention + throughput

## Cost considerations

**License:** proprietary commercial — see commercial license agreement for terms;
private direct delivery only.

**Infrastructure** (estimates for moderate scale, ~10K events/sec):

| Item                                  | Approximate monthly cost |
|---------------------------------------|--------------------------|
| Store compute (3 nodes, 8 GiB / 4 CPU each) | $300-600 (cloud-dependent) |
| Store persistent storage (3 × 100 GiB SSD)  | $30-100 |
| etcd cluster                          | $50-150 (or shared with existing infra) |
| Inter-AZ networking (sync replication)| $50-200 |
| `.owp` archival storage (S3)          | $10-100 (retention-dependent) |

**Pilot/initial license:** €50-100K. Conversion to multi-year is typically €100K+/year.

## Migration path

Onto Full Mode:

- **From Augmentation**: continue running Witness against Kafka during the transition;
  migrate applications to Store one at a time. Decommission Witness once the last
  producer is on Store.
- **From a non-Onde event store**: write a one-time migration job that reads from the
  legacy store, signs and chain-hashes events on the way in, writes to Onde Store. Use
  the Verification-Only mode at the legacy side to prove the migration was complete and
  faithful. The
  [`migration-verification.md` playbook](https://github.com/aryamind-tech/onde/blob/main/docs/playbooks/migration-verification.md)
  covers this end-to-end.

Onward from Full Mode:

- **Hosted Onde Store** (managed-service variant) — out of scope for MVP per
  [`STRATEGY_DECISIONS.md`](../../STRATEGY_DECISIONS.md); pursue when 3+ self-hosted
  customers ask for it.
- **Multi-region replication** — out of scope for MVP; first paying customer with
  multi-region need triggers the work.

## Common questions

**Q: How does Store compare to Kafka?**
A: They serve different purposes. Kafka is a streaming bus optimised for throughput;
Store is a verifiable event store optimised for chain integrity and exactly-once
semantics. You can run both — Store as system of record, Kafka as a transport for
downstream consumers. Many customers do exactly that.

**Q: What's the throughput ceiling for one Store cluster?**
A: Single-cluster throughput is bounded by sync replication and fsync semantics on the
slowest node. Real-world numbers depend on disk class and event size. Talk to your pilot
engineer for sizing per workload — the per-node JMH benchmarks bundled with the source
are the canonical reference.

**Q: Can applications continue writing if one Store node fails?**
A: Yes. With `min_replicas_for_ack: 2` and 3 nodes, one node down is tolerable — the
remaining quorum continues to ack writes.

**Q: What about exactly-once semantics?**
A: Producer writes are deduplicated server-side by the producer's chain hash. The SDK's
aggregation runtime (`@OndeAggregationProducer`) provides exactly-once aggregation
across multiple input streams — with deterministic idempotency tokens derived from the
input event hashes, a crash mid-aggregation produces the same output on retry.

**Q: Which verifier verifies the on-demand `.owp` files?**
A: For evidence work — fraud investigation, regulatory filing, dispute resolution — use
the **Java verifier** (`ma.aryamind.onde:onde-verify` from Maven Central or the
GraalVM native-image binary). Per spec §7.3 it is the **authoritative** implementation
with the full feature surface, including full RFC 3161 TimeStampToken cryptographic
verification of the external time anchors that Full Mode emits by default. The Python
verifier is the **reference** validation-gate artefact (not customer-facing). The
browser WASM verifier at `verify.aryamind.ma` is the **demo** — drag-and-drop
confirmation that an `.owp` is cryptographically intact, with intentionally narrower
crypto scope (it surfaces `EXTERNAL_TIME_ANCHOR_INVALID` for real TSA-signed tokens and
defers to the Java verifier for full anchor cryptographic verification).

**Q: Will my Store cluster surprise our security team with outbound TSA traffic?**
A: No, by design. When the bundled-defaults wire-up is active (D50.8), the node prints
a one-line stderr notice at startup naming the TSAs and the cadence (D50.10). Operators
who explicitly configured `.timeAnchoring(...)` or disabled anchoring do not get the
notice — they already know what they wired.

## Reference deployment

A concrete example. **Greenfield insurance-claims workflow, 5K events/sec sustained,
3 producing applications, 2 consumer applications.**

- **Store cluster:** 3 nodes in eu-west-1 (a, b, c AZs); each node 16 GiB RAM, 8 CPU,
  500 GiB NVMe SSD
- **etcd:** 3 nodes co-located with Store
- **Producers:** 3 services using `onde-sdk-java-core` (open) +
  `onde-sdk-java-pro` (production-grade producer)
- **Consumers:** 2 services using the SDK's causal-aware consumer
- **Witness CLI usage:** scheduled cron generates a daily `.owp` proof of the prior 24h
  chain, archived to S3 with 7-year retention for the regulator
- **Operator tooling:** `onde-cli` on each operator workstation

The full deployment manifest set lives in the customer's pilot delivery package along
with the Store image — see the K8s integration test plan at
[`onde-witness/docs/test-plans/k8s-rancher/`](https://github.com/aryamind-tech/onde-witness/tree/main/docs/test-plans/k8s-rancher)
for the structural template (test plan covers Witness, but the StatefulSet pattern is the
same shape for Store).

## See also

- [Augmentation Mode](augmentation.md) — for augmenting existing infrastructure
- [Verification-Only Mode](verification-only.md) — for auditors / downstream consumers
- [Comparison matrix](comparison.md) — side-by-side capabilities
- [Which mode is right for me?](which-mode.md) — self-evaluation flowchart
- [`onde-store/docs/deployment.md`](https://github.com/aryamind-tech/onde-store/blob/main/docs/deployment.md) —
  end-to-end deployment guide
- [`onde-store/docs/operations.md`](https://github.com/aryamind-tech/onde-store/blob/main/docs/operations.md) —
  day-2 operations runbook
