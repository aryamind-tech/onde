# Onde

**Onde is a cryptographic event store.** Every event is signed, chained, and
verifiable. Onde Witness proves what it contains to anyone who asks.

The original insight: Git applied to events. Git is not a transfer protocol
— it is a storage model. Content-addressed, append-only, hash-chained. Onde
is the same idea applied to event streams: producer-owned logs, content-
addressed events, hash chain, independently verifiable.

This repository contains the commercial core, licensed under
[BUSL 1.1](LICENSE.txt).

## The Four Principles

1. **Producer owns log.** Events are written to the producer's local Chronicle
   Queue on the producer's own disk. No event leaves the producer without
   explicit replication.
2. **Consumer owns position.** The consumer tracks one piece of state — the
   SHA256 hash of the last successfully processed event. No server stores
   consumer positions.
3. **Hash chain proves recorded history.** Every event id =
   `SHA256(payload + parent_hash + producer_seq + producer_pub_key)`. Any party
   verifies it independently.
4. **No coordinator on the data path.** Writes go to local disk. etcd
   coordinates infrastructure state — never data.

## Modules

| Module                    | Purpose                                                                                                  |
| ------------------------- | -------------------------------------------------------------------------------------------------------- |
| `onde-core`               | Core domain: `OndeEvent`, hash chain, HLC, schema registry, contract types. Pure Java, no I/O.           |
| `onde-server`             | Write path (Chronicle Queue), CAS, replication, etcd coordination, gRPC transport, Witness, CLI.         |
| `onde-pulse`              | OndePulse operator observability — Phi Accrual, DEGRADED state, replication lag, PCA anomaly projection. |
| `onde-integration-tests`  | End-to-end tests across the modules above.                                                               |

## Requirements

- **Java 21** — Onde requires virtual threads (Loom) and `ScopedValue`.
- **Maven 3.9+** — enforced by `maven-enforcer-plugin` at build time.

## Build

```sh
mvn clean verify
```

Builds all four modules, runs unit tests (surefire), and runs integration
tests in `onde-integration-tests` (failsafe).

## Specification

The full design lives in `docs/`:

- [`docs/onde_technical_spec.docx`](docs/onde_technical_spec.docx) — formal
  model, invariants, protocols, component stack
- [`docs/onde_functional_spec.docx`](docs/onde_functional_spec.docx) —
  developer-facing behaviour and API contracts
- [`docs/onde_implementation_guide.docx`](docs/onde_implementation_guide.docx)
  — module-by-module build plan
- [`docs/onde_commercial_brief.docx`](docs/onde_commercial_brief.docx) —
  positioning and licensing

Foundational reading: T1 (Four Principles), T32 (Component Stack), T33
(Developer Experience) in the technical spec.

## License

Business Source License 1.1. See [LICENSE.txt](LICENSE.txt) for the full
text and the Additional Use Grant. The licensed work converts to Apache
License 2.0 on the Change Date specified in the license.
