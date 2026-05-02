# Onde Store — Architecture

This document describes how Onde Store fits into the wider Onde modular
architecture. For the full module-to-repository mapping, see
[`~/projects/MODULES.md`](../MODULES.md).

## Modular layout

Onde is a multi-repository project. The split is along **license** and
**dependency-budget** lines, not feature lines:

| Repository      | What lives there                         | License    |
| --------------- | ---------------------------------------- | ---------- |
| `onde`          | The Onde Store: producer-owned event store, replication, RocksDB segments, etcd coordination, gRPC server. | BUSL |
| `onde-verify`   | Standalone verification library for `.owp` files. Bundles the canonical Protobuf3 schema and the CBOR file-header descriptor. Intended to be compiled to native and WASM. | Apache 2.0 |
| `onde-witness`  | Proof generation service. Consumes events from external sources (Kafka, CDC, webhooks, files) and produces `.owp` proofs. Server-side dependencies allowed. | Apache 2.0 |
| `onde-connect`  | Connector framework for upstream systems. | Apache 2.0 |
| `onde-contracts`| Contract definitions and analyses.       | TBD        |
| `onde-sdk-java` | Java client SDK.                         | Apache 2.0 |
| `onde-cli`      | Operator CLI.                            | Apache 2.0 |

## The proof split (2026-05-02)

The previous `onde-proof` repository combined two capabilities with
incompatible dependency budgets:

- **Verification** is a library. It needs only protobuf-java,
  jackson-cbor, and BouncyCastle, and must stay portable enough to
  compile to native and WASM.
- **Proof generation** is a service. It needs Kafka clients, CDC
  readers, and other server-side infrastructure that has no business
  in a verifier dependency tree.

Combining them in one repository let the witness side's heavy
dependencies leak into the verifier transitively. The two halves are
now in separate repos with an explicit, one-way dependency:

```
onde-witness ──► onde-verify
```

`onde-verify` carries no infrastructure dependencies and never will.
The dependency direction is enforced both at the Maven graph level
and (in `onde-verify`'s CI) by an explicit dependency-tree audit
that fails the build if a server-side library leaks in.

The canonical `.owp` Protobuf schema (T30) and the CBOR file-header
descriptor (`owp_header.proto`) live in `onde-verify` (package
`io.onde.verify.spec`), so any verifier — including future
other-language ports — can consume them without dragging witness or
server code along.

For the file-level inventory of what moved where, see
[`~/projects/INVENTORY.md`](../INVENTORY.md). For the autonomous-run
decisions made during the split, see
[`~/projects/SPEC_DECISIONS.md`](../SPEC_DECISIONS.md).

## Dependencies between Onde Store and the verifier modules

- **Onde Store (`onde`) may depend on `onde-verify`** if it wants to
  round-trip its own writes for a self-audit endpoint. The dependency
  is optional and currently absent at the Maven level; it would be
  added on demand and stay one-way (Store depends on Verify, never the
  other way around).
- **Onde Store does not depend on `onde-witness`.** Onde Store *is* the
  producer of `.owp` proofs in the v1 mode (Internal Mode). External
  Mode — where `onde-witness` consumes external events into `.owp` —
  is a post-v1 deployment topology.

## License gradient

- **Apache 2.0** for everything that needs to be embeddable, auditable,
  or implementable by third parties: the verifier, the witness service,
  the SDK, the CLI, the connectors.
- **BUSL** for the commercial Onde Store core. Trust does not require a
  BUSL licence; only running the producer-owned event store does.
