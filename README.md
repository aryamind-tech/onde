> ⚠️ **DECOMMISSIONED 2026-05-15.** Onde was retired as a product line; its
> architectural ideas and byte-identity cross-implementation harness were
> carried forward into [CarveTrace](https://github.com/aryamind-tech/carvetrace).
> This repo is preserved read-only for git-archaeology. No new work.

# Onde

**Open Notarization for Distributed Events.**

Tamper-evident event integrity infrastructure. Fraud detection tells you something
suspicious happened; Onde helps prove what actually happened. When something goes wrong,
can you prove your records were never altered?

## What is Onde?

Onde produces, stores, and verifies event histories with cryptographic guarantees. Verification
is open-source and infrastructure-free: anyone with the public key can confirm that an `.owp`
proof file is authentic and untampered, without trusting Aryamind, without trusting the
producer, without running any Onde infrastructure.

Anchor question for evaluators: *when something goes wrong — a disputed transaction, a
regulator request, a litigation hold, a partner claim — can you prove your records were
never altered between the original event and the artefact you're handing over?*

Use cases — cryptographically defensible, evidence-grade integrity:

- **Compliance audit trails** for regulated workloads (financial services, healthcare, public sector)
- **Migration verification** — proving data moved cleanly from legacy to cloud, byte for byte
- **Regulatory evidence** that survives independent verification by auditors and regulators
- **Investigation and dispute resolution** — provable event history when a claim is contested
- **Insurance and litigation handoffs** — forensic-grade artefacts auditors and counsel can verify
- **Long-term verifiable records** that remain valid after the vendor is gone

## Try it

Drop a `.owp` file at <https://verify.aryamind.ma> (post-launch URL — currently a placeholder
until the static site lands per prompt 07.03; the long-term marketing URL `verify.onde.io`
is acquired post-launch) to see verification work in your browser.

**From browser demo to your own proofs.** The drop-and-verify demo only proves *somebody's*
events; to produce verifiable `.owp` files from *your* event stream, deploy
[Onde Witness](https://github.com/aryamind-tech/onde-witness) next to your Kafka cluster.
The 60-second end-to-end demo runs entirely in containers — Kafka events flowing through
Onde Witness into verifiable proof files:

```bash
git clone https://github.com/aryamind-tech/onde-witness.git
cd onde-witness/examples/sales-demo
docker compose up
```

The demo lands `.owp` files in `./output/` after a few seconds; the included
`validate-demo.sh` script verifies them with the open-source `onde-verify` CLI. The same
Kafka adapter that powers the demo is what ships in production — point Witness at your own
Kafka topic via [`onde-witness/docs/configuration.md`](https://github.com/aryamind-tech/onde-witness/blob/main/docs/configuration.md)
and you have a pilot.

## The ecosystem

**Open layer (Apache 2.0, Maven Central post-validation-gate):**

| Repository | Purpose |
| --- | --- |
| [`onde-protocol`](https://github.com/aryamind-tech/onde-protocol) | The cryptographic event engine — defines what a valid Onde event is (canonical preimage, codec, signature scheme, schema/tag/compromise/lifecycle event types, hybrid logical clock). |
| [`onde-verify`](https://github.com/aryamind-tech/onde-verify) | Verification library + standalone CLI for the `.owp` proof file format. No server, no infrastructure, no trust required. |
| [`onde-verify-wasm`](https://github.com/aryamind-tech/onde-verify-wasm) | Browser-based verifier compiled to WebAssembly. Hosted at `verify.aryamind.ma` once the static site lands. |
| [`onde-sdk-java`](https://github.com/aryamind-tech/onde-sdk-java) | Open-core Java SDK — minimal helpers to create, sign, and serialise events (`EventSigner`, annotation contract, compound-event decode). Publishes `ma.aryamind.onde:onde-sdk-java-core`. |

**Commercial layer (proprietary, private direct delivery, source available to paying customers under NDA):**

| Repository | Purpose |
| --- | --- |
| [`onde-witness`](https://github.com/aryamind-tech/onde-witness) | Proof-generation service. Consumes events from external sources (Kafka today; CDC / webhooks / files post-MVP) and produces `.owp` proof files. The entry product. |
| [`onde-store`](https://github.com/aryamind-tech/onde-store) | Producer-owned verifiable event store with strong guarantees — chain integrity, sync replication, exactly-once aggregation, causal ordering. The greenfield-build product. |
| [`onde-sdk-java-pro`](https://github.com/aryamind-tech/onde-sdk-java-pro) | Production-grade SDK extensions on top of `onde-sdk-java-core` — fluent producer with batching/retry/idempotency, causal-context propagation, lifecycle integration, aggregation runtime. |
| [`onde-cli`](https://github.com/aryamind-tech/onde-cli) | Operator CLI — deployment, configuration, administration, key rotation, and evidence-package bundling for Witness and Store. Delivered through three channels per Onde technical spec §10.2.1 / D55: container-embedded at `/opt/onde/bin/onde-cli.jar`, standalone signed jar in the delivery package (preferred for audit workstations, GPG-verified), or customer-internal Maven (advanced). |
| [`onde-adapters`](https://github.com/aryamind-tech/onde-adapters) | Witness input adapters — Kafka today; Postgres CDC, S3 sink, etc. post-MVP. |

**Post-MVP (not in v1 launch):**

- `onde-connect` — cross-organisation verifiable event exchange protocol
- `onde-contracts` — deterministic verifiable execution with cryptographic proofs

## License gradient

The two-layer licensing exists on purpose. Verification is the differentiator: if it requires a
commercial agreement with Aryamind to verify proofs, then you must trust Aryamind, and the
"verify independently" pitch collapses. So the protocol, the verifier, and the minimal SDK
needed to produce signature-compatible events are all Apache 2.0 and published to Maven
Central — no licensing friction for auditors or third-party producers.

The proof-generation service and the verifiable event store are commercial software because
operating them at scale, with the durability and integrity guarantees customers need, is the
real engineering work. Customer relationships, operational sophistication, and ongoing support
are the moat — not protocol secrecy.

The full reasoning is locked in [STRATEGY_DECISIONS.md](../STRATEGY_DECISIONS.md) at the
project root.

## Documentation

- [`docs/quickstart.md`](docs/quickstart.md) — verify a `.owp` file in 60 seconds
- [`docs/architecture.md`](docs/architecture.md) — three deployment tiers and how the modules
  fit together (prospect-targeted, 1 page)
- [`docs/architectures/`](docs/architectures/) — per-mode reference architectures
  (Augmentation, Full, Verification-Only) plus a comparison matrix and self-evaluation
  flowchart for picking the right starting point
- [`docs/maven-central-setup.md`](docs/maven-central-setup.md) — Maven Central publication
  setup log (internal)
- [`docs/onde_technical_spec_v2.3.docx`](docs/onde_technical_spec_v2.3.docx) — formal model,
  invariants, protocols, component stack
- [`docs/onde_functional_spec.docx`](docs/onde_functional_spec.docx) — developer-facing
  behaviour and API contracts
- [`docs/onde_implementation_guide.docx`](docs/onde_implementation_guide.docx) — module-by-module
  build plan
- [`docs/audits/`](docs/audits/) — modular alignment audit + remediation history
- [`docs/playbooks/`](docs/playbooks/) — deployment playbooks (e.g.
  `migration-verification.md`)

## License

Documentation under [Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/)
(CC-BY-4.0). Embedded code samples under [Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0).
See [LICENSE](LICENSE) for the full text. Per-module repositories carry their own licenses
(open-layer modules Apache 2.0; commercial modules proprietary commercial).

---

## For contributors and module maintainers

Below the fold: technical content for people working on Onde itself rather than evaluating it.

### Status

This repository is the **meta/docs umbrella** for the Onde modular ecosystem. It does not
contain shipping code modules — those live in dedicated sibling repositories. Until 2026-05-02
it housed the commercial core; per audit D2-CRIT-1 / Remediation 1 v3 those modules were
extracted to their own repositories and this repo now hosts the specification, audits, ADRs,
and project-level documentation.

### The Four Principles

1. **Producer owns log.** Events are written to the producer's local write path on the
   producer's own disk. No event leaves the producer without explicit replication.
2. **Consumer owns position.** The consumer tracks one piece of state — the SHA-256 hash of
   the last successfully processed event. No server stores consumer positions.
3. **Hash chain proves recorded history.** Every event id is the SHA-256 of a canonical
   preimage covering payload, parent hash, HLC, schema, and producer-key fingerprint. Any
   party verifies it independently.
4. **No coordinator on the data path.** Writes go to local disk. etcd coordinates
   infrastructure state — never data.

### Modular dependency direction

```
                 onde-protocol  (Apache 2.0, ma.aryamind.onde:onde-protocol)
                       |
                       v
                 onde-verify    (Apache 2.0, ma.aryamind.onde:onde-verify)
                  /        \
                 v          v
       onde-sdk-java-core   onde-store  --+
       (Apache 2.0)         (proprietary) |
              |                           |
              v                           v
       onde-sdk-java-pro          onde-witness, onde-cli, onde-adapters
       (proprietary)              (proprietary, depend on protocol + verify
                                    + onde-sdk-java-core for EventSigner)
```

No commercial module requires another commercial module to build (Witness depends on
witness-core which lives inside the same multi-module Maven build, not on Store). No Apache
2.0 module pulls a proprietary artifact at compile time. The historical D20 carry-over
(SDK wrapping `ProducerContext` from proprietary `onde-store`) was resolved in 07.06 by
moving the producer wrapper to `onde-sdk-java-pro`.

### Internal references

- [`STRATEGY_DECISIONS.md`](../STRATEGY_DECISIONS.md) — locked licensing, distribution, and
  sales strategy. Source of truth for cross-cutting decisions.
- [`docs/SPEC_DECISIONS.md`](docs/SPEC_DECISIONS.md) — chronological design-decision log (D1–D41+).
- [`INVENTORY.md`](../INVENTORY.md) — module-by-module summary of what each repo contains.
- [`MIGRATION_INVENTORY.md`](../MIGRATION_INVENTORY.md) — file-level mapping for the
  protocol/store/SDK extraction work.
- [`MODULES.md`](../MODULES.md) — modular taxonomy reference.

### Build requirements

Java 21 + Maven 3.9+ for any of the code repositories. This repository itself has no build —
it's documentation only.
