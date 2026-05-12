# Store Pilot Playbook

Internal operational playbook for delivering an Onde Store pilot —
the **greenfield verifiable event store wedge** for prospects
building new event-driven systems where ordering, lineage, and
evidence-grade integrity matter at the source.

This playbook is the operational counterpart to the Store wedge as
defined in `STRATEGY_DECISIONS.md` S12 and the architectural framing
in `architectures/full.md`. The Witness pilot has its own playbook
at `witness-pilot-playbook.md`; both share the discovery and
qualification stages (see `shared/discovery-qualification.md`) and
the operational primitives in `shared/`.

This is an internal document, not customer-facing marketing.
Templates that ARE customer-facing are in `templates/`.

---

## 1. Wedge identity

The Store wedge delivers a **tamper-resistant data infrastructure
with native evidence generation; application writes are
cryptographically chained at the source.** It is positioned as
evidence infrastructure for greenfield event-driven systems where
the customer wants verifiability as a property of the data itself,
not as a downstream augmentation.

The differentiator vs. Witness: the Store wedge writes evidence-
grade events at the producer side, with sync replication, fencing,
causal-ordering enforcement, and exactly-once aggregation as native
properties. The customer's application becomes evidence-generating
by virtue of using the Onde SDK; there is no separate audit pipeline.

Buyer profile: CTO, VP Engineering, or chief architect is the
budget owner. Technical sponsor is typically a staff/principal
engineer or architect with authority over the system being built.
Customer's engineering team is **hands-on** during the pilot —
they integrate the SDK in their own producer code, with Aryamind
providing architecture guidance and delivery support.

Tier-1 customer profiles (per the v0.1.0 strategic positioning
work):

- Forensic accounting firms building case-management or evidence-
  ingestion platforms.
- Regulated financial services building new transaction-processing
  systems where audit trails are a hard requirement from day one.
- Pharma supply-chain platforms with native lot/batch provenance
  requirements.
- Legal-tech platforms managing chain-of-custody for digital
  evidence as the primary data shape.
- GovTech platforms building new public-records systems where
  verifiability is itself the regulatory requirement.

A Store wedge prospect typically arrives with a clear architecture
intent ("we want a verifiable event store") rather than a Witness
prospect's evidence-augmentation problem ("we have Kafka and need
audit trails"). The conversation is more architectural and less
remedial.

---

## 2. Engagement at a glance

| Dimension                  | Value                                       |
|----------------------------|---------------------------------------------|
| Duration                   | **4-6 weeks** end-to-end                    |
| Pilot fee                  | **€50-100K** fixed price                    |
| Scope                      | 3-node Store cluster + 1-2 producer integrations |
| Aryamind effort            | ~15-25 person-days over the engagement      |
| Customer effort            | Engineering team hands-on; ~10-20 person-days customer side |
| Deliverables               | Working cluster, integrated producer(s), verifiable `.owp` files, full operator runbook + observability |
| Conversion target          | €100K+/year ongoing relationship            |

The Store pilot is bigger than Witness in every dimension: scope,
fee, duration, customer-side effort, and post-pilot conversion
value. It is also more architecturally ambitious — the customer is
building something new, not augmenting something existing.

---

## 3. Stage map

```
Discovery   →  Qualification  →  Proposal  →  Contract
   (shared)       (shared)         (per this playbook)
                                       │
                                       ▼
                              Kickoff (90-120 min call)
                                       │
                                       ▼
                              Week 1 — cluster bring-up + SDK integration design
                                       │
                                       ▼
                              Week 2 — first producer integrated, end-to-end smoke test
                                       │
                                       ▼
                              Week 3 — production-shape deployment, observability wired
                                       │
                                       ▼
                              Week 4 — second producer (if scoped) + load characterisation
                                       │
                                       ▼
                              Week 5-6 — validation, audit-team walkthrough, acceptance
                                       │
                                       ▼
                              Conversion or graceful exit
```

Stages 1-2 (Discovery, Qualification) are documented in
`shared/discovery-qualification.md` and are common to both pilots.
The remainder is Store-specific and covered below.

---

## 4. Stage 3 — Pilot proposal

**Owner:** Othman (Aryamind).
**Duration:** 5-7 business days from the discovery decision to send.
**Goal:** A concrete written proposal — scope, timeline, fixed-price
quote, acceptance criteria, architectural commitments.

### 4.1 Store pilot proposal template

Send as a PDF or signed-link document. Length: 4-6 pages — Store
proposals carry more architectural detail than Witness proposals.

```markdown
# Onde Store Pilot — [Customer Name]

## Context (4-6 sentences from the Discovery Summary)

[E.g. "[Customer] is building [system name], a greenfield [domain]
platform with a regulatory requirement for evidence-grade event
records ([specific requirement]). The architecture team has
selected an event-sourced design and is evaluating event-store
options against the verifiability requirement. Onde Store is being
considered as the primary event infrastructure on the basis of
native cryptographic chaining, sync replication with fencing, and
verifiable `.owp` output."]

## Pilot shape

A 4-6 week Store pilot delivering a 3-node Store cluster integrated
with [N] producer applications, with verifiable `.owp` evidence
files, full operator runbook, observability integration, and
acceptance verification by your audit team.

## Architectural commitments

- **Topology:** 3-node Store cluster, sync replication
  (REGIONAL durability — acks from ALL backups in the active set
  per spec invariant I-3N-1).
- **Network placement:** [single region, named] — multi-region is
  out of scope for v0.1.0 and is addressed post-MVP.
- **Producer integration:** Onde SDK in [N] of your producer
  applications via [Spring Boot starter / direct Java API /
  language-specific approach to be confirmed at kickoff].
- **Storage:** RocksDB-backed segments, customer-owned storage
  volumes ([NVMe SSD recommended; spec for typical 10K events/sec
  workloads]).
- **External time anchoring:** default-enabled at v0.1.0 against
  [bundled defaults / customer-contracted TSA — to be confirmed at
  kickoff]. Per spec decision D50.7 / D50.8.
- **Coordination:** etcd cluster ([customer-provided / Aryamind-
  provisioned for the pilot]).

## In scope

- 3-node Store cluster deployment in [customer environment, named].
- Onde SDK integration in [N] producer applications — pair-
  programming sessions with the customer's engineering team, code
  review against integration patterns.
- Configuration as code (Helm charts / Terraform / customer's
  preferred IaC) committed to your internal repo.
- Observability integration: metrics scraped into your existing
  Prometheus, reference Grafana dashboard adapted to your
  environment (per `onde-store/docs/observability/`).
- Operator runbook: failure-mode reference, restart procedures,
  segment-rotation expectations, anchor-failure response (per
  `docs/operations.md`).
- License key delivery, GPG signature verification of binaries,
  configuration as code.
- Weekly 30-minute checkpoint calls + written weekly status
  report.
- Mid-pilot architecture review (week 3).
- Final acceptance review and signed acceptance document.

## Out of scope (explicitly)

- Multi-region active-active (v0.1.0 supports single-region only;
  cross-region work is post-MVP).
- Connect (cross-organisation event exchange) — not in v0.1.0.
- Contracts (verifiable execution) — not in v0.1.0.
- Python or Go SDKs — Java only in v0.1.0; non-Java producers use
  the Spring Boot starter or write thin Java adapters.
- Postgres CDC adapter — not in v0.1.0 (relevant to Witness
  conversations, not Store pilots).
- Browser-side verification of TSA-signed time anchors (Java CLI
  performs full anchor verification — see verifier-routing
  conversation at kickoff).
- Production go-live operations (the pilot delivers a working
  cluster + integration; ongoing production operations are
  customer's responsibility OR are covered by separate post-pilot
  agreement).
- Migration from existing event infrastructure (covered separately
  if relevant — see Witness wedge for augmentation scenarios).

## Acceptance criteria

The pilot is successful when ALL of the following are true:

- [ ] 3-node Store cluster running in [customer environment].
- [ ] Cluster passes the failure-mode runbook walkthrough: planned
      primary failover, backup catchup, etcd partition behaviour
      (per spec invariant T29 — data plane unaffected by etcd
      partition).
- [ ] [N] producer applications writing to Store via the Onde
      SDK, demonstrating [target throughput] events/sec sustained.
- [ ] Generated `.owp` files verify successfully via the Java CLI
      verifier (`onde-verify-cli`), independently runnable by your
      team.
- [ ] External time anchors emitted at the configured cadence
      (default 24h with bundled defaults; or customer-contracted
      TSA cadence as configured); anchor verification passes via
      the Java CLI.
- [ ] Observability integration: Store metrics in your Prometheus,
      reference dashboard adapted, key alerts wired (disk-space,
      replication-stalled, etcd-unreachable, anchor-failed).
- [ ] Your operations team can independently restart, reconfigure,
      and operate Store using the runbook delivered.
- [ ] [Customer-defined criterion — e.g. "demonstrate evidence-
      grade chain for 30 days of [domain] event volume"]

## Timeline

| Week | Milestone                                                  |
|------|------------------------------------------------------------|
| 1    | Kickoff. Cluster bring-up in test environment. SDK integration design with engineering team. License + GPG verification. Time-anchoring TSA decision. CLI delivery channel choice. |
| 2    | First producer integrated. End-to-end smoke test: app writes via SDK → Store chains → `.owp` emitted → Java CLI verifies. |
| 3    | Production-shape deployment in [customer staging / pre-prod]. Observability integration wired. Mid-pilot architecture review. |
| 4    | Second producer integrated (if scoped). Load characterisation against target throughput. |
| 5    | Validation: failure-mode runbook walkthrough. Audit-team verification of `.owp` files. Anchor verification end-to-end. |
| 6    | Final acceptance review, signed acceptance document, evidence-package handoff. |

The schedule above assumes engineering availability throughout.
Customer-side delays (engineer reassignment, security-review
surprise) push the schedule by the same number of business days;
Aryamind-side work remains at ~15-25 person-days.

## Pricing

- **Pilot fee:** €[N]K fixed price (within €50-100K band, per
  scope).
- **Includes:** cluster deployment, SDK integration assistance,
  configuration, observability integration, runbook delivery,
  validation, acceptance documentation, evidence package, weekly
  status reporting.
- **Excludes:** customer-side infrastructure costs (your AWS / on-
  prem, etcd cluster, storage), customer-side engineering personnel
  time, post-pilot ongoing support, migration from existing event
  infrastructure.
- **Payment terms:** 50% on contract signature, 25% at end of week
  3 (mid-pilot milestone), 25% on signed acceptance.
- **Optional reference discount:** 10-20% off in exchange for
  written permission to cite [Customer] as a public reference and
  use a quote in marketing material. Discussed during contract
  negotiation if appropriate.

## What this is NOT

- Not a perpetual license (proprietary commercial license terms
  apply per the LICENSE.txt in the delivery package).
- Not unlimited support (defined scope; out-of-scope work charged
  separately).
- Not a guarantee of post-pilot conversion (we both evaluate fit
  during the pilot and discuss next steps in the retrospective).
- Not a v1.0-stability commitment (Onde modules are pre-1.0; see
  `docs/VERSIONING.md` for the breaking-change protocol that
  applies to your deployment).
- Not a production go-live engagement (the pilot ends at
  acceptance; ongoing production operation is separate).

## Compliance + regulatory posture

For prospects with a compliance lead / DPO involved in the buying
decision:

- **Pre-attestation status.** Aryamind is pre-revenue; no SOC 2 /
  ISO 27001 / FedRAMP attestations at v0.1.0. The full posture
  document is at
  [`shared/compliance-posture.md`](shared/compliance-posture.md);
  share with prospect's compliance team at Discovery if relevant.
- **GDPR Article 17 (right to erasure)** is architecturally
  significant — Onde's chain is append-only. The
  [`shared/gdpr-considerations.md`](shared/gdpr-considerations.md)
  document covers the customer-side patterns (reference-only
  on-chain, crypto-shredding) that make Onde GDPR-deployable. Pre-
  empt this conversation by sharing with EU prospect's DPO.
- **Data residency.** v0.1.0 ships single-region; customer chooses
  the region. Aryamind does not host customer event data. See
  [`shared/data-residency.md`](shared/data-residency.md).

## Documented v0.1.0 trade-offs

For full transparency before signature:

- **Producer-restart Merkle replay is O(N)** over the active
  segment. With 128 MiB segments and typical 1 KiB events, worst-
  case restart latency is ~100ms — acceptable for v0.1.0
  production workloads. If your sustained event rate makes
  restart latency a measurable operational concern, flag it now
  and we can scope the Merkle-checkpoint mitigation as a post-
  v0.1.0 follow-on. (Reference: spec decisions Q3 / F-7.)
- **Single-region only.** v0.1.0 Store is single-region.
  Multi-region active-active is post-MVP. If your architecture
  requires multi-region from day one, we should discuss
  sequencing — single-region pilot now, multi-region pilot post-
  MVP — rather than over-scoping the pilot.
- **Java SDK only.** Producer integration is via the Java SDK
  (with Spring Boot starter for typical Spring deployments).
  Non-Java producers integrate via thin Java adapters during the
  pilot; native Python / Go SDKs are post-MVP.
- **Cluster-wide trust convergence is operator-driven, not
  automatic.** v0.1.0 ships per-node TOFC + manual trust list
  reconciliation; cluster-wide automatic propagation of trust
  changes via replication is post-MVP (LAUNCH.06 Item 2 deferral;
  see `SPEC_DECISIONS.md` D46.4 status note). Operationally this
  means cert rotation and node-admit events require operator
  action on each node, not a single primary-side command.

## Disaster recovery — what v0.1.0 supports

The pilot ships these recovery paths documented end-to-end:

- **Per-node backup + restore** to/from external object storage
  (S3, Cloudflare R2, MinIO, or any S3-compatible endpoint). See
  [`onde-store/docs/operations.md` §1 + §2](../../../onde-store/docs/operations.md)
  for the per-node tar-based procedure with K8s, docker, and
  systemd variants. Daily rotation across the cluster (each node
  offline ~5 min/day) is the default cadence.
- **Total cluster recovery from cold backup** (all 3 nodes lost,
  fresh etcd, restore from external storage). See operations
  runbook §14.5 for the full walkthrough. v0.1.0 RPO bounded by
  backup cadence (≤24h); RTO ~30-45 minutes.
- **Point-in-time forensic replay** via HLC-range queries against
  the chain. See [`forensic-replay.md`](shared/forensic-replay.md)
  for the customer-facing workflow. Cross-impl verifiable (Java
  + Python + WASM produce byte-identical verdicts).

Explicit out-of-scope for v0.1.0:

- **Region failure recovery** — single-region only per
  [`deployment.md`](../../../onde-store/docs/deployment.md) lines
  19-20. v0.2.0 customer-driven for customers with regulatory
  data-residency requirements spanning multiple regions.
- **RPO=0 (zero data loss on disaster).** Multi-region synchronous
  replication is the path; v0.2.0+ scope.

## Verifier set — context for your audit team

The pilot delivers `.owp` files verifiable by three independent
implementations:

- **Java CLI** (`onde-verify`, Apache 2.0) — authoritative;
  shipped in your delivery package; what your auditors will
  install and run on their own laptops.
- **Python verifier** (`onde-verify-python`, Apache 2.0) — for
  integration into Python audit pipelines.
- **Browser WASM demo** (`verify.aryamind.ma`) — for sales /
  training; intentionally narrower scope.

For evidence-grade verification (audit, regulatory filing,
litigation), the Java CLI is the answer. We'll walk through the
routing matrix at kickoff. Importantly for the Store wedge: the
Java CLI performs full RFC 3161 verification of the external time
anchors emitted by the cluster (per spec decisions D50.7 /
D50.11) — anchored chains verify out of the box against the
default `onde-verify` configuration when using the bundled TSA
defaults; customer-contracted TSAs are supported via
`verify.tsa_trust_roots` (D50.5).

## Next steps

- [ ] Review proposal.
- [ ] Approval / questions / negotiation.
- [ ] Contract signature.
- [ ] Kickoff call scheduled (typically within 2-3 weeks of
      signature).

---
Othman Chahboune
Aryamind SARL
[contact]
```

### 4.2 Pricing decisions

The €50-100K band is genuine; pick a number based on:

- **Scope:** 1 producer integration → €50-65K. 2 producers,
  observability integration into a complex monitoring stack, more
  acceptance criteria → toward €100K.
- **Customer-side maturity:** highly capable engineering team that
  needs architecture guidance more than pair-programming → toward
  €50K. Less mature team that needs heavy hand-holding through
  SDK integration → toward €100K.
- **Environment complexity:** standard cloud (AWS / Azure / GCP)
  with open egress → lower band. Hybrid, air-gap, or on-prem with
  custom networking → higher band.
- **Reference value:** public reference + case study → 10-20%
  discount off the band's midpoint.

Do not under-scope a Store pilot. The temptation is to compress
into 4 weeks and €50K to make the deal feel easier; this almost
always results in scope creep, an unhappy customer, and a delivery
that takes 7 weeks anyway. If the scope warrants 6 weeks and €80K,
quote 6 weeks and €80K.

### 4.3 Common proposal-stage questions

- **"Can we go multi-region?"** Not in v0.1.0. Single-region pilot
  now; multi-region pilot when v0.x ships multi-region (timing TBD;
  flag interest for product roadmap).
- **"Can we use the Python SDK?"** Not in v0.1.0. Java only.
  Spring Boot starter for typical Spring services; thin Java
  adapters for non-Java producers during the pilot.
- **"Can the cluster be 5 nodes instead of 3?"** Yes — REGIONAL
  durability requires acks from ALL backups (I-3N-1), so 5 nodes
  means tighter durability tolerance but higher resilience to node
  loss. Adds €5-10K and 2-3 days for the larger cluster bring-up
  and tuning. Update the proposal in writing.
- **"Can we keep the pilot license forever?"** No. Pilot license
  is pilot-duration + 4 weeks. Conversion is a separate license.
- **"Do we need etcd?"** Yes for v0.1.0. etcd handles coordination
  (joins, ring changes, primary promotions). The data plane is
  unaffected by etcd partitions per spec T29; etcd is required but
  is not on the hot path for writes.

---

## 5. Stage 4 — Contract

Same shape as Witness contract — see `witness-pilot-playbook.md`
§5. Differences specific to Store:

- **DPA scope is broader.** Store touches the customer's actual
  application data via the SDK; the DPA needs to reflect that
  Aryamind-supplied software processes customer data, even though
  Aryamind itself does not have data access.
- **Source-access NDA likely.** Per `STRATEGY_DECISIONS.md` S15,
  paying Store customers typically request source access for
  security review. Have the mutual NDA template ready.
- **Insurance scrutiny higher.** Store pilots are €50-100K
  contracts; customer's vendor risk team will scrutinise the E&O
  insurance level more closely than for a Witness pilot.

Budget 3-6 weeks for legal review on a Store pilot vs 2-4 for
Witness.

---

## 6. Stage 5 — Kickoff

**Owner:** Othman.
**Duration:** 90-120 minute call (longer than Witness because
there are more decisions).
**Goal:** Confirm deployment shape, architectural commitments, and
operational decisions before week 1.

Send the kickoff agenda from `templates/kickoff-agenda.md` 48 hours
before the call. Required attendees: customer technical sponsor,
integration lead, security / compliance representative, operations
lead, **lead architect for the application(s) being integrated**.
Business sponsor optional but recommended for the first 15 minutes.

Walk through:

1. **Recap pilot shape and architectural commitments** (15 min).
   Reconfirm 3-node topology, single-region, Java SDK, sync
   replication.
2. **Cluster bring-up plan** (15 min). Test environment first,
   production-shape later; node sizing; storage volumes; etcd
   cluster choice (customer-provided vs Aryamind-provisioned for
   the pilot).
3. **SDK integration design** (20 min). Walk through the
   producer application(s) being integrated. Spring Boot starter
   vs direct Java API. Pair-programming schedule for week 2.
4. **License key delivery + binary verification** — `shared/
   license-verification.md` (10 min).
5. **Time anchoring** — for Store, the default is enabled per
   D50.7 / D50.8 with bundled FreeTSA + DigiCert at 24h cadence,
   redundancy 1. Operator-facing startup notice will appear (per
   D50.10). Confirm: bundled defaults for the pilot, OR
   customer-contracted TSA, OR explicit pilot-only disable
   (rare). For customer-contracted TSA, capture endpoint URL
   and trust-roots path for the configuration. Confirm egress
   posture from Store nodes to the configured TSA endpoint.
   Reference: `shared/time-anchoring-config.md` (15 min).
6. **`onde-cli` delivery channel** — `shared/cli-delivery-
   channels.md`. For multi-cluster Store deployments, Channel 2
   (standalone signed jar) is the typical recommendation; the
   matrix supports mixed combinations (Channel 1 for in-cluster
   ops, Channel 2 for cross-cluster ops + audit workstations)
   (10 min).
7. **Verifier routing** — `shared/verifier-routing.md`. Confirm
   the customer's auditor will use the Java CLI; confirm WASM
   demo is for training/exploration only. For Store specifically,
   highlight that the Java CLI performs full RFC 3161 anchor
   verification — anchored chains verify end-to-end in the same
   command (5 min).
8. **Operational scoping notes** — F-7 disclosure,
   single-region constraint reaffirmed, Java-only SDK reaffirmed
   (5 min).
9. **Communication cadence** — weekly 30-minute checkpoint
   calls, weekly written status report, Slack Connect for
   ad-hoc questions, mid-pilot architecture review at end of
   week 3 (5 min).
10. **Action items and exit** (5 min).

Send written kickoff notes within 24 hours.

---

## 7. Stage 6 — Deployment

**Owner:** Othman + customer engineering team.
**Duration:** 4 calendar weeks (weeks 1-4 of the pilot).
**Goal:** Working 3-node Store cluster, integrated producer
applications writing via the Onde SDK, observability integrated,
operator runbook adapted.

### 7.1 Week-by-week deployment plan

**Week 1 — Cluster bring-up + integration design**

- Day 1: kickoff call.
- Day 2: delivery package transmitted; customer security team
  GPG-verifies; license keys installed at agreed paths.
- Day 3-4: cluster bring-up in customer's test environment.
  Configuration as code committed to customer's IaC repo. Initial
  startup logs include the time-anchoring notice (per D50.10):
  ```
  [anchor] using bundled defaults: tsa=[freetsa.org, digicert] cadence=PT24H redundancy=1
  ```
  (or the customer-contracted TSA config notice if explicit
  config was supplied at startup, which suppresses the bundled
  notice).
- Day 5: end-of-week-1 checkpoint. Cluster operational. SDK
  integration design session with engineering team — walk through
  the producer code paths that will be migrated, agree pair-
  programming schedule for week 2.

**Week 2 — First producer integrated**

- Pair-programming sessions with customer's engineering team
  (typically 2-3 mornings of the week).
- The customer's first producer application gains an Onde SDK
  dependency, configures producer identity (signing key,
  producerId), and writes events via the SDK.
- End-to-end smoke test:
  1. Application emits an event via the SDK.
  2. Store chain receives it; sync replication acks from all
     backups (I-3N-1).
  3. Segment rotates per policy; segment-rotation lifecycle event
     emitted (D43).
  4. Time-anchor cycle executes (anchored chain leaf appears
     within the configured cadence).
  5. `onde-cli` extract produces a `.owp` file from the chain.
  6. Java CLI verifier verifies the `.owp` end-to-end —
     including the time-anchor TSA signature chain.
- End-of-week-2 checkpoint and status report.

**Week 3 — Production-shape deployment + mid-pilot architecture
review**

- Cluster deployed in customer's pre-prod / staging environment
  with production-shape configuration (resource limits,
  observability scraping, alerts wired).
- Observability integration: customer's Prometheus scrapes Store
  metrics endpoint; reference Grafana dashboard from `onde-store/
  docs/observability/` adapted; key alerts wired:
  - `onde.disk.usage_ratio` > 0.95 (warning) / > 0.99 (blocked).
  - `onde.replication.in_flight_count` sustained non-zero (backup
    stalled).
  - `onde.coordination.etcd.reachable == 0` (coordination
    partition; data plane continues but joins / promotions
    blocked).
  - `onde.anchor.success_total` flat (anchor scheduler not making
    progress; investigate TSA reachability).
- **Mid-pilot architecture review**: 60-90 minute joint session
  with customer's tech sponsor, lead architect, and operations
  lead. Walk through:
  - Cluster operational state.
  - SDK integration patterns adopted in the customer's codebase.
  - Failure-mode behaviour observed so far.
  - Open architectural questions for week 4-5.
  - Conversion conversation TEASE: "the post-pilot relationship
    discussion happens in a separate meeting after acceptance;
    flagging now in case you want to start internal alignment".

**Week 4 — Second producer (if scoped) + load characterisation**

- Second producer integration if scoped per the SoW.
- Load characterisation: drive synthetic load through the SDK to
  the target throughput agreed in the proposal (typically 5-15K
  events/sec for a 3-node cluster on commodity hardware).
- Observe and document:
  - Sustained throughput.
  - Tail latency (p50/p95/p99 write-to-replicated-ack).
  - Segment rotation cadence under load.
  - Anchor cadence behaviour under load.
  - Any operational warnings observed.
- Report load-characterisation results to the customer; deviations
  from expectations are explained or remediated.

### 7.2 Deployment pattern — minimal Store reference config

```yaml
# onde-store node config (one per node)
node:
  id: store-pilot-node-1
  data_dir: /var/onde/data
  listen_address: 0.0.0.0:9090

cluster:
  bootstrap_servers: ["store-pilot-1:9091", "store-pilot-2:9091", "store-pilot-3:9091"]
  etcd_endpoints: ["http://etcd-1:2379", "http://etcd-2:2379", "http://etcd-3:2379"]

license:
  path: /etc/onde/license/license.dat
  public_key_path: /etc/onde/license/license-public-key.pem

storage:
  segment:
    rotation_utc_hour: 0
    max_bytes: 134217728      # 128 MiB

# Time anchoring — leave commented to use bundled defaults (D50.8),
# or configure explicitly:
# timeAnchoring:
#   enabled: true
#   cadence: PT1H
#   redundancy: 1
#   tsaUrls:
#     - https://tsa.example-customer-pki.com/tsa
#   tsaTrustRoots:
#     - /etc/onde/anchor/customer-tsa-ca-chain.pem

mtls:
  enabled: true
  cert_path: /etc/onde/tls/node.crt
  key_path: /etc/onde/tls/node.key
  ca_path: /etc/onde/tls/ca.crt

observability:
  metrics_listen: 0.0.0.0:9091
```

Refer to `onde-store/docs/configuration.md` for the exact YAML
schema. The above is a starting shape, not exhaustive.

### 7.3 SDK integration pattern — Spring Boot starter

For a Spring Boot producer:

```xml
<dependency>
  <groupId>io.onde</groupId>
  <artifactId>onde-sdk-java-pro-spring-boot-starter</artifactId>
  <version>0.1.0</version>
</dependency>
```

Configure the SDK in `application.yml`:

```yaml
onde:
  producer:
    id: payments-service-prod
    signing_key_path: /etc/onde/keys/producer.key
  store:
    endpoints:
      - https://store-pilot-1:9090
      - https://store-pilot-2:9090
      - https://store-pilot-3:9090
    mtls:
      cert_path: /etc/onde/tls/client.crt
      key_path: /etc/onde/tls/client.key
      ca_path: /etc/onde/tls/ca.crt
```

Annotate the producer code:

```java
@OndeProducer(id = "payments-service-prod")
public class PaymentEventEmitter {

    @OndeEvent(schema = "payments.transaction.v1")
    public void emit(PaymentTransaction event) {
        // SDK handles signing, chaining, sync replication.
    }
}
```

Refer to `onde-sdk-java-pro/README.md` for the full integration
guide. The pair-programming sessions in week 2 walk the customer's
team through this pattern in their own codebase.

### 7.4 Common deployment surprises and resolutions

- **Customer's etcd cluster is shared with other tenants.**
  Acceptable; the etcd writes per second from a 3-node Store
  cluster are bounded and small. Confirm capacity.
- **Customer's network policy blocks egress to FreeTSA / DigiCert.**
  Either configure a customer-contracted TSA endpoint that is
  reachable, OR allowlist the bundled defaults' FQDNs at the
  customer's egress proxy, OR set `timeAnchoring.enabled: false`
  for the pilot with a documented forward path.
- **Customer's storage layer doesn't meet the latency profile
  Store assumes (e.g. networked storage with high tail latency).**
  Strongly recommend NVMe SSD for Store's data directory; networked
  storage will work but tail latency on writes will be elevated.
  Document the choice and its implications.
- **Customer's producer application is in a non-Java language.**
  In-scope Java applications integrate via Spring Boot starter or
  direct Java API. For non-Java producers in the pilot scope,
  agree the thin-Java-adapter approach at kickoff; if the customer
  insists on native non-Java SDKs, that's a v0.x scope item, not
  v0.1.0.
- **Customer's load profile exceeds 3-node REGIONAL durability.**
  Either upgrade to 5-node (with proposal amendment) or scope back
  to a smaller pilot workload; do not silently shed durability.

---

## 8. Stage 7 — Validation

**Owner:** Othman + customer audit / compliance team + customer
engineering team.
**Duration:** Week 5 of the pilot.
**Goal:** Verify the cluster's operational behaviour and the
evidence-grade output end-to-end.

### 8.1 Validation checklist

For each acceptance criterion in the SoW, produce evidence:

- [ ] **Failure-mode runbook walkthrough.** Execute each scenario
      from `docs/operations.md` §2 against the running cluster:
      planned primary failover, backup catchup, simulated etcd
      partition (data plane unaffected per T29), simulated disk
      pressure (disk-space guard fires correctly), simulated node
      restart (F-7 trade-off observed).
- [ ] **`.owp` verification.** A representative sample of `.owp`
      files extracted from the cluster verify successfully via
      `onde-verify-cli` — chain intact, Merkle valid, signatures
      valid, time-anchor present and TSA-signature chain valid.
- [ ] **Independent verification by the customer's audit team.**
      At least one auditor installs the Java CLI on their own
      laptop and verifies a `.owp` file end-to-end without
      Aryamind assistance.
- [ ] **Operator runbook walkthrough.** Customer operations team
      executes routine procedures (start, stop, inspect, restart,
      observe rebalance) using only the runbook.
- [ ] **Observability validation.** Each wired alert fires
      correctly under the synthetic condition that should trigger
      it; alerts route to the customer's existing incident
      channel.
- [ ] **Load characterisation report.** The week-4 load test
      results are documented and signed off as meeting (or
      explicitly missing — with rationale) the throughput / latency
      expectations from the SoW.
- [ ] [Customer-specific criterion is verified with named
      evidence.]

### 8.2 Audit-team walkthrough

Schedule a 90-minute session with the customer's audit / compliance
team during week 5:

- Walk through the verifier output. Use the Java CLI directly —
  not the WASM demo. Per `shared/verifier-routing.md` §6, the
  WASM demo is for training; evidence-grade verification is the
  Java CLI.
- For Store, highlight that the verifier validates the external
  time anchors emitted by the cluster (per D50.7 / D50.11). Show
  the verifier output for an anchored chain:
  ```
  [verify] OK chain=intact merkle=valid signature=valid time-anchor=present anchor-verify=valid
  ```
- Common audit-team questions:
  - "How do we know the verifier is correct?" → cross-impl
    conformance statement (`shared/verifier-routing.md` §8).
  - "How do we know the time anchor is correct?" → full RFC
    3161 verification by the Java CLI; bundled trust roots cover
    the bundled TSAs (D50.11); customer-contracted TSAs use
    `verify.tsa_trust_roots` (D50.5).
  - "What if a Store node is malicious?" → sync replication with
    fencing, signing keys per producer, hash chain enforced on
    receive (`onde.replication.hash_mismatch.count` metric);
    insider-threat resilience is core to the v0.1.0 trust model.
  - "What about the producer-restart trade-off?" → F-7
    disclosure; restart latency ~100ms worst case for 128 MiB
    segments × 1 KiB events; customer-driven mitigation
    available post-v0.1.0 if it becomes operationally relevant.

### 8.3 Producer-restart trade-off — surface during validation

During the operator-runbook walkthrough, intentionally restart a
Store node carrying an active segment near the rotation threshold
and observe the recovery time. Document the observed latency.

For most Store workloads at v0.1.0 throughput targets the latency
is well within the envelope (~100ms or less). If the customer's
specific workload measures it as operationally significant
(restart latency exceeds the customer's recovery-time SLOs, or
restarts are frequent), capture this in the Pilot Completion
Report as a customer-driven trigger for the post-v0.1.0
Merkle-checkpoint mitigation.

---

## 9. Stage 8 — Pilot wrap-up

**Owner:** Othman.
**Duration:** Week 6 of the pilot + 2 weeks of follow-up admin.
**Goal:** Signed acceptance, paid invoice, complete evidence
package delivered, retrospective scheduled.

### 9.1 Acceptance meeting

90-minute joint session with the customer's technical sponsor,
business sponsor, lead architect, and operations lead. Walk
through the Acceptance Document (`templates/acceptance-
document.md`) section by section:

- Verify each acceptance criterion against the evidence package.
- Sign the acceptance document.
- Trigger the final 25% invoice (the remaining 75% has been billed
  per the proposal's payment schedule).
- Deliver the evidence package (signed, hash-pinned).
- Schedule retrospective within 2 weeks
  (`templates/retrospective.md`).
- Schedule conversion conversation separately if appropriate.

### 9.2 Pilot Completion Report (internal)

Within 1 week of acceptance, write the Pilot Completion Report
(`templates/pilot-completion-report.md`) — Aryamind-internal
artefact distinct from the customer-facing acceptance.

For Store pilots specifically, the F-7 surface notes are more
operationally relevant than for Witness — the Store cluster runs
the customer's actual writes, so restart latency is on a critical
path.

### 9.3 Reference assets

If the customer agreed to be a public reference, follow up within
2 weeks of acceptance:

- Permission to use logo.
- Specific quote, written.
- Case study agreement (if applicable).
- Architecture diagram permission (sanitised) — Store reference
  architectures are valuable artefacts for future Store pilots.

---

## 10. Stage 9 — Conversion or graceful exit

**Owner:** Othman.
**Duration:** 4-12 weeks post-acceptance.
**Goal:** Either a post-pilot ongoing relationship is signed, or
the customer's pilot ends gracefully.

### 10.1 Path A — Conversion to ongoing relationship

For the Store wedge, typical post-pilot conversion shapes:

- **Annual support + license** (€100K+/year). Customer continues
  to operate the deployed Store cluster; Aryamind provides
  license, bug fixes, security updates, and email-based support.
- **Production go-live engagement** (separate scope, €50-150K).
  Aryamind provides hands-on support during the customer's
  production cutover from pilot environment to production
  environment.
- **Cluster expansion** (more producers, more clusters, more
  environments). Adds to the annual fee.
- **Feature-specific engagements** (e.g. multi-region pilot when
  the v0.x multi-region capability ships).

The conversion conversation happens in a SEPARATE meeting from the
retrospective. The retrospective is honest mutual learning; the
conversion meeting is commercial.

### 10.2 Path B — Graceful exit

If the pilot succeeded but the customer doesn't proceed:

- Document why in the Pilot Completion Report.
- Maintain the relationship — they may return when their roadmap
  evolves.
- Confirm reference permission status.
- The deployed cluster continues to operate against the pilot
  license through its expiry date (~10 weeks from start, including
  the 4-week grace window). After expiry, the proprietary modules
  refuse to start; the customer retains all `.owp` files generated
  during the pilot, and the Apache 2.0 verifier continues to
  operate indefinitely.
- For graceful exit specifically: confirm with the customer
  whether they intend to continue producing `.owp` files past the
  license expiry (they cannot — the cluster will be shut down by
  the license check). If yes, this is a license-renewal
  conversation, not a graceful exit.

A successful pilot that doesn't immediately convert is still a win
— Aryamind has an architecture reference, a deployment story, and
a relationship that may convert later.

### 10.3 Path C — Failed pilot

If the pilot did NOT succeed (acceptance criteria not met for
Aryamind-side reasons):

- Conduct an honest retrospective.
- Refund per contract terms (typically full refund of the pilot
  fee if acceptance failed for Aryamind-side reasons; partial
  refund if mixed responsibility).
- Document what to change in the next pilot — process gap,
  product gap, or scope gap.
- Don't push for post-pilot relationship if the pilot failed.

For Store specifically, a "failed pilot" is more painful than a
Witness failure because the customer has invested significant
engineering time. Refund posture should err generous; the goodwill
matters more than the fee.

---

## 11. Known v0.1.0 limitations (for transparency)

The pilot proposal's "Documented v0.1.0 trade-offs" section names
three items. They appear here as the operational reference:

### 11.1 F-7 — Producer-restart Merkle replay is O(N)

Per `SPEC_DECISIONS.md` Q3 (resolved 2026-05-08, F-7 logged):

> Producer-restart Merkle tree recomputation is O(N) over the
> active segment. With 128 MiB segments and typical 1 KiB events,
> worst-case restart latency is ~100ms — acceptable for v0.1.0
> production workloads. Customers with sustained event rates that
> make restart latency a measurable operational concern should
> engage Aryamind for the Merkle-checkpoint mitigation (post-
> v0.1.0 work, customer-driven prioritisation).

For Store pilots specifically: the active segment fills as fast as
the cluster receives writes, which can be substantially faster
than for Witness (because Store is on the hot write path). At
sustained 10K events/sec × 1 KiB events, a 128 MiB segment fills
in ~12 seconds; at 1K events/sec it fills in ~2 minutes. Restart
latency is bounded by segment size, so the worst-case ~100ms
latency holds regardless of throughput, but the customer's
*frequency* of restarts at the boundary determines whether the
trade-off matters operationally.

Surface this honestly during the validation walkthrough (§8.3).

### 11.2 Single-region only in v0.1.0

v0.1.0 Store is single-region. Multi-region active-active is
post-MVP. Customers with multi-region requirements for production
should sequence: single-region pilot now, multi-region pilot when
the capability ships.

This is communicated in the proposal's "Documented v0.1.0 trade-
offs" section and reaffirmed at kickoff §8.

### 11.3 Java SDK only in v0.1.0

Producer integration is via the Java SDK (with Spring Boot starter
for typical Spring deployments). Non-Java producers integrate via
thin Java adapters during the pilot; native Python / Go SDKs are
post-MVP.

This is communicated in the proposal and reaffirmed at kickoff §8.
For pilots where the customer's primary application stack is
non-Java, this is sometimes a deal-shaping constraint; surface it
early in the discovery conversation.

### 11.4 F-15-PARTIAL is not a limitation

Same as for Witness — the WASM verifier's narrower scope is the
correct scope for a demonstration verifier per D-WASM-3. It is not
mentioned in the proposal as a limitation. If the customer asks
about browser-side anchor verification, redirect per `shared/
verifier-routing.md` §6.

---

## 12. Communication cadence reference

| Stage           | Cadence                                                |
|-----------------|--------------------------------------------------------|
| Pre-kickoff     | Email; weekly check-in if procurement is dragging.     |
| Kickoff         | 90-120 minute video call.                              |
| Week 1-4        | Weekly 30-minute checkpoint video call; weekly written status report; Slack Connect for ad-hoc questions; pair-programming sessions in week 2 (~3 mornings). |
| Mid-pilot review| 60-90 minute architecture review at end of week 3.     |
| Week 5 validation| Continued weekly cadence; audit-team walkthrough.     |
| Acceptance      | 90-minute video call; signed document.                 |
| Post-pilot      | Retrospective within 2 weeks; conversion conversation separately if applicable. |

Use Slack Connect as the day-to-day channel; reserve email for
artefact delivery (proposal, contract, status reports, acceptance
documents). Calendar invites for every scheduled call.

---

## 13. Templates referenced by this playbook

- `shared/discovery-qualification.md` — Stages 1-2.
- `shared/license-verification.md` — Week 1 binary verification.
- `shared/time-anchoring-config.md` — Week 1 anchoring
  configuration (Store-side default-enabled per D50.7-D50.12).
- `shared/cli-delivery-channels.md` — Week 1 channel choice
  (typically Channel 2 for multi-cluster Store).
- `shared/verifier-routing.md` — verifier routing for the audit
  team.
- `templates/discovery-email.md` — initial outreach.
- `templates/discovery-call-agenda.md` — discovery call agenda.
- `templates/discovery-summary.md` — post-discovery write-up.
- `templates/kickoff-agenda.md` — kickoff call agenda.
- `templates/weekly-status-report.md` — weekly status template.
- `templates/acceptance-document.md` — customer-facing acceptance.
- `templates/pilot-completion-report.md` — internal completion
  report.
- `templates/retrospective.md` — joint retrospective.

## 14. References

- `STRATEGY_DECISIONS.md` S5 / S5.1 — anti-fraud positioning,
  surface language, license gradient.
- `STRATEGY_DECISIONS.md` S12 — two-wedge composition.
- `STRATEGY_DECISIONS.md` S13 — three deployment tiers.
- `STRATEGY_DECISIONS.md` S15 — source access under NDA.
- `architectures/full.md` — customer-facing Store architecture
  overview.
- `SPEC_DECISIONS.md` D50.7 — default Store-side anchor wiring.
- `SPEC_DECISIONS.md` D50.8 — default-enabled bundled TSA list.
- `SPEC_DECISIONS.md` D50.10 — operator-facing startup notice.
- `SPEC_DECISIONS.md` D50.11 — bundled TSA roots in the verifier.
- `SPEC_DECISIONS.md` D55 — onde-cli delivery channels.
- `SPEC_DECISIONS.md` Q3 / F-7 — producer-restart Merkle replay
  trade-off.
- `SPEC_DECISIONS.md` D-CC1-D-CC4 — three-way verifier conformance.
- `SPEC_DECISIONS.md` D-WASM-1-D-WASM-4 — WASM scope (DEMO).
- Spec v3.0 §7.3 — verifier-roles framing.
- Spec invariants I-3N-1, T29 — REGIONAL durability and etcd
  partition handling.
- Prompt 08.01 — Store private delivery infrastructure.
- Prompt 08.02 — Store deployment guide.
- Prompt 08.03 — Store operations runbook.
- Prompt 08.04 — Store observability.
- `docs/operations.md` — operator metrics and failure-mode
  reference.
- `onde-store/docs/configuration.md` — exact configuration schema.
- `onde-store/docs/observability/` — observability reference.
- `onde-sdk-java-pro/README.md` — SDK integration guide.
- `witness-pilot-playbook.md` — companion playbook for the
  Witness wedge.
