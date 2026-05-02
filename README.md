# Onde

**Onde is a cryptographic event store.** Every event is signed, chained,
and verifiable. Independent parties verify proofs without trusting any
intermediary.

The original insight: Git applied to events. Git is not a transfer
protocol — it is a storage model. Content-addressed, append-only,
hash-chained. Onde is the same idea applied to event streams:
producer-owned logs, content-addressed events, hash chain,
independently verifiable.

## Status

Documentation repository. CC-BY-4.0 for prose + Apache 2.0 for embedded
code samples. See [LICENSE](LICENSE) for terms.

This repository is the **meta/docs umbrella** for the Onde modular
ecosystem. It does not contain shipping code modules — those live in
dedicated sibling repositories. Until 2026-05-02 it housed the
commercial core; per audit D2-CRIT-1 / Remediation 1 v3 those modules
were extracted to their own repositories and this repo now hosts the
specification, audits, ADRs, and project-level documentation.

## The Four Principles

1. **Producer owns log.** Events are written to the producer's local
   write path on the producer's own disk. No event leaves the producer
   without explicit replication.
2. **Consumer owns position.** The consumer tracks one piece of state
   — the SHA256 hash of the last successfully processed event. No
   server stores consumer positions.
3. **Hash chain proves recorded history.** Every event id is the
   SHA-256 of a canonical preimage covering payload, parent hash,
   HLC, schema, and producer key fingerprint. Any party verifies it
   independently.
4. **No coordinator on the data path.** Writes go to local disk. etcd
   coordinates infrastructure state — never data.

## Onde modules

Open source (Apache 2.0):

| Repository | Purpose |
| --- | --- |
| [`onde-protocol`](https://github.com/onde-io/onde-protocol) | Protocol/event engine — defines what a valid Onde event IS (`OndeEvent`, `EventHash`, `HashComputer`, codecs, schema/tag/compromise/lifecycle event types, HLC). Renamed from `onde-core` in Remediation 1 v3. |
| [`onde-verify`](https://github.com/onde-io/onde-verify) | Verification primitives — `ChainVerifier`, `SignatureVerifier`, `MerkleTree`, `.owp` parser. Standalone library, no server required. |
| [`onde-sdk-java`](https://github.com/onde-io/onde-sdk-java) | Java SDK — `EventProducer`, consumer / aggregation / lifecycle helpers. |
| [`onde-cli`](https://github.com/onde-io/onde-cli) | Operator CLI — `onde verify`, `onde tag`, `onde keys`, etc. |

Commercial (BUSL 1.1):

| Repository | Purpose |
| --- | --- |
| [`onde-store`](https://github.com/onde-io/onde-store) | Producer-owned verifiable event store server. CAS, segments, replication, sharding, gRPC. Renamed from `onde-server`. |
| [`onde-witness`](https://github.com/onde-io/onde-witness) | Proof generation service that consumes external sources (Kafka, CDC, webhooks, files) and produces `.owp`. |
| [`onde-connect`](https://github.com/onde-io/onde-connect) | Cross-organisation protocol for verifiable exchange (`.onde` contact cards, gRPC). |
| [`onde-contracts`](https://github.com/onde-io/onde-contracts) | Deterministic verifiable execution with cryptographic execution proofs. |
| [`onde-adapters`](https://github.com/onde-io/onde-adapters) | Witness building blocks — Postgres CDC, Kafka bridge, S3 sink (post-v1 parking). |

## Modular dependency direction

```
                 onde-protocol  (Apache 2.0)
                       |
                       v
                 onde-verify    (Apache 2.0)
                  /        \
                 v          v
        onde-sdk-java   onde-store  --+
        (Apache 2.0)    (BUSL)        |
              |                       |
              v                       |
        onde-cli                      |
        (Apache 2.0)                  |
                                      v
                            onde-witness, onde-connect,
                            onde-contracts, onde-adapters
                            (BUSL, depend on protocol+verify)
```

No commercial module requires another commercial module to build.
No Apache 2.0 module pulls a BUSL artifact at compile time except for
the documented carry-overs in `SPEC_DECISIONS.md` D20 (`onde-sdk-java`
and `onde-cli` wrap server-side `ProducerContext`; planned refactor
extracts an interface to `onde-protocol`).

## Specification + audits

- [`docs/onde_technical_spec_v2.3.docx`](docs/onde_technical_spec_v2.3.docx)
  — formal model, invariants, protocols, component stack.
- [`docs/onde_functional_spec.docx`](docs/onde_functional_spec.docx) —
  developer-facing behaviour and API contracts.
- [`docs/onde_implementation_guide.docx`](docs/onde_implementation_guide.docx)
  — module-by-module build plan.
- [`docs/audits/`](docs/audits/) — modular alignment audit and remediation
  status.
- [`~/projects/SPEC_DECISIONS.md`](../SPEC_DECISIONS.md) — chronological
  log of design decisions (D1–D24+).
- [`~/projects/INVENTORY.md`](../INVENTORY.md) — file-by-file inventory of
  what moved where during the remediation cycle.
- [`~/projects/MIGRATION_INVENTORY.md`](../MIGRATION_INVENTORY.md) —
  protocol/store extraction mapping.

## Requirements

Java 21 + Maven 3.9+ for any of the code repositories. This repository
itself has no build — it's documentation only.

## License

Documentation under [Creative Commons Attribution 4.0
International](https://creativecommons.org/licenses/by/4.0/) (CC-BY-4.0).
Embedded code samples under [Apache License,
Version 2.0](https://www.apache.org/licenses/LICENSE-2.0). See
[LICENSE](LICENSE) for the full text.
