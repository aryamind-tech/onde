# Onde — Technical Specification

**Document version:** v3.1.6  
**Date:** 2026-05-11  
**Acronym:** Open Notarization for Distributed Events  
**Status:** Canonical specification for the v0.1.0 launch wave. Supersedes v2.3 and the
v3.0 / v3.0.x point series. Tagging of v3.1.0 is gated on the 09.07 alignment audit
closure plus the additional validation gate items per existing methodology; 09.12 v2
prepares the spec for tagging and the tag itself is a later operation.  
**License:** CC-BY-4.0 (prose) + Apache 2.0 (code samples)  
**Authoritative URL:** `https://aryamind.ma/onde/spec/v3.1` (post-launch); pre-launch, this
file in the `onde` meta-repo is canonical.

**Filename note (v3.1.0).** The file is named `onde_technical_spec_v3.0.md` for
historical continuity. The v3.0 → v3.1 bump in 09.12 v2 deliberately keeps the filename
unchanged to avoid breaking external links and stale cross-references in adjacent docs;
the document version inside the file is the source of truth. A future major-version bump
(v4.x) will be the right time to rename the file.

---

## §1 Introduction

### §1.1 What is Onde

Onde is a system for producing, storing, and verifying cryptographically anchored event
histories. Every event is signed by its producer, chained to its predecessor by hash, and
verifiable by any party who holds the producer's public key — without trusting Aryamind,
without trusting the producer's infrastructure, and without running any Onde service
themselves.

The system ships in three deployment tiers: an open-source verifier (Tier 3), a
proof-generation service that augments existing event infrastructure (Tier 1, the
**Witness wedge**), and a verifiable event store for greenfield deployments (Tier 2, the
**Store wedge**). The full per-tier framing is in `STRATEGY_DECISIONS.md` §S13.

### §1.2 Onde acronym: Open Notarization for Distributed Events

Onde is "**O**pen **N**otarization for **D**istributed **E**vents." The product is a
verifiable notary for distributed event histories. The verification path is open
(Apache 2.0, Maven Central, browser-installable) so customers do not need a commercial
relationship with the vendor to confirm proofs. This file uses "Onde" alone after the first
appearance.

### §1.3 Trust model: verify independently, no vendor trust required

The load-bearing commitment behind every license, distribution, and protocol decision in
this document:

> Any party with the producer's public key can confirm that an `.owp` proof file is authentic
> and untampered, without trusting Aryamind, without trusting the producer's runtime, and
> without running any Onde infrastructure.

This commitment is what makes Onde sellable to customers in regulated industries (financial
services, healthcare, public sector) where the customer's auditor and the customer's
regulator both need to verify proofs themselves. If verification required trusting a
commercial vendor, the trust commitment collapses — the auditor's clean opinion would
implicitly endorse the vendor's claim that its infrastructure is secure, which is the very
thing they are auditing.

To meet this commitment in practice:

- The protocol (`onde-protocol`), the verifier library (`onde-verify`), the WebAssembly
  verifier (`onde-verify-wasm`), and the basic Java SDK that produces signature-compatible
  events (`onde-sdk-java-core` with its `EventSigner` reference primitive) are all licensed
  Apache 2.0 and published to Maven Central / GitHub Releases / a static site.
- Verification is **infrastructure-free**: a `.owp` file plus the producer's public key plus
  the verifier library is sufficient. There is no required network call, no required
  service, no required vendor relationship.
- The wire formats (preimage encoding §3.3, OWP file format §4) are byte-precisely
  documented in this spec so that an implementer in any language can produce a compliant
  verifier without reading Java source.

### §1.4 Document scope and audience

This document specifies:

- The Onde protocol — event structure, cryptographic chain construction, canonical
  encoding, signature scheme, hybrid logical clock semantics, producer identity, lifecycle
  events.
- The OWP (`.owp`) proof file format.
- The two payload modes (inline + by-reference).
- The per-module technical contracts: SDK Core, Verify, Witness, Store.
- The public API stability commitments and versioning policy.
- The distribution channels and the explicit non-distribution rules.
- Backward / forward compatibility commitments across spec versions.

This document does NOT cover:

- Marketing copy or sales pitches (see per-module READMEs and `docs/architecture.md`).
- Legal terms and contractual templates (see `docs/STRATEGY_DECISIONS.md` §S15 for intent;
  see the proprietary commercial license template in each commercial repo's `LICENSE` for
  the terms; attorney-reviewed templates land separately).
- Customer onboarding, deployment runbooks, and operations documentation
  (`onde-store/docs/`, `onde-witness/docs/`, prompt 10.04 customer onboarding playbook).
- Internal engineering plans, week-by-week implementation schedules, or audit tracking
  (those live in `docs/audits/`, `docs/SPEC_DECISIONS.md`, and per-prompt outputs).

The audience is technical: developers integrating Onde into their applications, architects
evaluating Onde for adoption, third-party implementers building compatible producers or
verifiers in other languages, and customer security reviewers.

### §1.5 Versioning and stability commitments

This is a **major spec revision** from v2.3 to v3.0. The wire formats and cryptographic
primitives are unchanged — verifiers conformant with v3.0 accept all `.owp` files produced
by any v2.3 or v2.4 writer (per the spec compatibility commitment, `STRATEGY_DECISIONS.md`
§S18). The bump to v3.0 reflects the breadth of documentation changes (corrected module
taxonomy, locked license model, distribution rules, dual payload mode incorporation,
canonical-encoding clarification), not any behaviour change.

The v3.0.1 patch increment (2026-05-09) adds the Native Mode multi-segment Merkle protocol
(D43) without breaking pre-existing single-segment `.owp` files (per D43.5 byte-identity
commitment). The v3.0.2 patch increment (2026-05-09) ships the aggregation runtime (D44 /
prompt 09.08): `ReorderBuffer` interface + `CaffeineReorderBuffer` impl, `DeduplicationIndex`
interface with Store-backed and Embedded impls, `AggregationPartial` lifecycle event,
`Ordering.CAUSAL` / `Ordering.AGGREGATION` consumer runtimes. Closes the v0.1.0 §13.9
deferral.

The v3.0.9 patch increment (2026-05-10) adds RFC 3161 external time anchoring (D50 / prompt
09.14): the `external.time-anchor` lifecycle event type, `Rfc3161AnchorVerifier` in
`onde-verify`, periodic anchor scheduler in Store, and the `onde anchor` CLI commands.
Anchoring is **opt-in** via configuration; chains without anchoring remain byte-identical to
v3.0.8. Witness-side anchoring scaffolding shipped with 09.14 was removed in v3.1.5 (F-19,
prompt 09.07.6) — the v0.1.0 OWP file format has no per-leaf `schema_hash` field, so anchor
leaves cannot be discovered by the verifier from a witness file; re-introduction is scheduled
with a witness OWP format bump (post-MVP, customer-driven).

The v3.0.10 patch increment (2026-05-10) adds enumeration-based proofs of non-existence
(D51 / prompt 09.15): the `io.onde.verify.nonexistence` package in `onde-verify`
(`NonExistencePredicate` sealed language with five primitives + And/Or composition;
`NonExistenceProver`; `NonExistenceProof` result record), and the `onde non-existence
verify` CLI command in `onde-cli`. The on-disk wire format is unchanged — the prover
operates on an `Iterable<OndeEvent>` the caller supplies alongside the `.owp` envelope.
Documented honestly as enumeration-based; cryptographic non-membership (sparse Merkle,
accumulators) is deferred to v0.2.0. See §7.8.

The v3.0.11 patch increment (2026-05-10) adds opt-in PKCS#11 hardware-backed signing
(D52 / prompt 09.16): the `io.onde.sdk.pkcs11.Pkcs11EventSigner` and
`Pkcs11KeyGenerator` primitives in `onde-sdk-java-core`, identity-loader integration in
the Witness and Store servers, the `onde key gen / info --pkcs11` CLI subcommands, and
matching configuration shape across the Spring Boot starter, Witness, and Store. Software
signing remains the v0.1.0 default; hardware-backed is a configuration switch. Signature
bytes are byte-identical between the software and hardware paths so verifiers (Java,
Python, Rust, WASM) need no D52-specific code — D-CC cross-impl conformance is
unaffected. See §3.6, §6.5.

The v3.1.2 patch increment (2026-05-10) adds Witness-side resilience hardening (D54 /
prompt 09.05 Witness-narrowed): Resilience4j retry plus per-attempt timeout decorators
around the `EventSource.start` poll loop and the `ProofWriter.write` write path; an
optional `resilience:` block in the Witness YAML config; a `WitnessMetrics` SPI with a
Micrometer-backed implementation; and five new operational counters
(`onde_witness_kafka_poll_retries_total`, `onde_witness_kafka_poll_failures_total`,
`onde_witness_s3_write_retries_total`, `onde_witness_s3_write_failures_total`,
`onde_witness_s3_write_timeouts_total`). Wire format is unchanged.

The SDK-side resilience scope originally deferred under D54.5 closes in 2026-05-09
under D54.7 (prompt 09.07.3) as a documented no-op: the SDK does not ship a gRPC
client in v0.1.0 (no `OndeClient`, no `ManagedChannel`, no protobuf stub), so there
is no gRPC call site to wrap. Integration with `onde-store` is in-process via
`ProducerContext` and chain heads persist through the embedded RocksDB
`EmbeddedChainHeadStore`. A forward-compatible resilience kit ships under
`io.onde.sdk.pro.resilience` (`DefaultGrpcResilienceConfig`,
`RetryableSinkClassifier`, `ResilientEventSink`) that customers can opt into when
they wire a remote `EventSink` (gRPC, HTTP, Kafka, …) in v0.1.x. `OndeMetrics`
(D47.6) gains `recordSinkRetry` / `recordSinkTimeout` /
`recordSinkCircuitBreakerTransition` so the Spring Boot starter's Micrometer wrapper
re-exposes operator metrics under the names specified in the original prompt 09.05
SDK surface (`onde_sdk_grpc_retries_total`, `onde_sdk_grpc_circuit_breaker_state`,
`onde_sdk_grpc_timeouts_total`). See `SPEC_DECISIONS.md` D54.7 / D54.8 / D54.9 for
the rationale; this paragraph is a documentation update only — no version bump
because the wire format and the default in-process integration path remain
unchanged.

The v3.1.3 patch increment (2026-05-10) closes finding F-17 by shipping the production
default wire-up of D50 external time anchoring on the Store side (D50.7 — D50.12, prompt
09.07.1.2). `OndeNodeServer.start(...)` now constructs a
`DefaultStoreChainHeadProvider` over the hosted producer, an
`HttpStoreTsaClient` that POSTs the RFC 3161 `TimeStampReq` to the configured
TSA, and a `DefaultStoreAnchorEmitter` that builds the anchor payload via
`ExternalTimeAnchorCodec.encode(...)` and appends it through the new
`ProducerContext.writeLifecycleEvent(payload, schemaHash)` API so the resulting
event lands as an ordinary chain leaf carrying
`LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR`. `OndeNodeServerConfig.Builder`
defaults `timeAnchoring` to enabled with FreeTSA primary + DigiCert fallback at
24h cadence (D50.8); operators dial the cadence, swap the TSA list, or disable
anchoring entirely via `.timeAnchoring(...)`. An operator-facing stderr notice
fires at startup when the bundled defaults are active and stays silent when the
operator wired a custom TSA list (D50.10). The matching bundled TSA roots in
`onde-verify`'s `TsaTrustStore.defaultBundledRoots()` were already shipped in the
v3.0.9 cut (D50.5) and form the production verification surface for D50.8 anchors
(D50.11). Tests use an in-process `MockTsaServer` (BC TSP token generation behind
a JDK `HttpServer` on 127.0.0.1) — no test reaches a real TSA endpoint (D50.9).
Wire format is unchanged: anchors continue to be ordinary chain leaves with the
same `external.time-anchor` schema hash and the same byte-canonical
`ExternalTimeAnchor` payload that v3.0.9 verifiers already accept; cross-impl
conformance vectors at `onde-verify-python/tests/fixtures/anchor-vectors.json`
remain green. The Phase 9 broader-codec re-audit run as part of this prompt
(D50.12) confirmed every other lifecycle codec in `onde-protocol` already has a
production caller EXCEPT `AggregationPartialCodec`, which is logged as a new
deferred follow-up (F-18) and is NOT in scope for this patch.

The v3.1.4 patch increment (2026-05-10) closes finding F-18 by shipping the production
default wire-up of `aggregation.partial` lifecycle emission on the SDK side (D44.8 +
D44.9, prompt 09.07.1.3). `AggregationProducerProcessor` now fires the new
`PartialAggregationEmitter` SPI after every persisted checkpoint and once per
`recover()` replay, with the production default `DefaultPartialAggregationEmitter`
encoding via `AggregationPartialCodec` and writing through
`OndeRuntime.emitLifecycle(...)` (the same seam shipped in 09.07.1.1 for the F-16
closures). Two ordering rules are normative: D44.8 — checkpoint-then-emit
(emit failures log/meter and continue; the checkpoint is the durable source of truth);
and D44.9 — replay byte-determinism (a restart that re-emits via `recover()` produces
a byte-identical `AggregationPartial` proto payload, anchored on the new
`PartialState.foldedInputHashes()` accessor supplying a deterministic `received_hash`).
The on-disk RocksDB checkpoint format (D44.5) is unchanged at format version 1; the
new accessor is derived in-memory from the already-encoded full `OndeEvent` per slot.
The `Builder.partialEmitter(...)` opt-in defaults to `PartialAggregationEmitter.noop()`
for backward compat with pre-09.07.1.3 call sites that don't wire a lifecycle chain.
`AggregationPartialEmissionTest` ships four new tests (one per scenario above plus the
3-input checkpoint cardinality test); existing 153 SDK pro tests stay green; no
cross-impl harness fixture refresh required because the wire format of existing events
is unchanged. Phase 6 broader-codec re-audit run as part of this prompt confirmed every
lifecycle codec in `onde-protocol` now has at least one production caller.

Per-module API stability commitments are summarised in §11. The full versioning policy is at
`docs/VERSIONING.md`.

---

## §2 Modular Architecture

### §2.1 Module taxonomy

Onde ships as **thirteen sibling repositories**, organised by technical role:

- **Protocol layer** — `onde-protocol` (cryptographic event format, canonical encoding,
  hybrid logical clock, key fingerprint, schema/tag/lifecycle/compromise event types).
- **Verification layer** — `onde-verify` (Java verifier library + CLI), `onde-verify-wasm`
  (browser-side Rust → WASM verifier), `onde-verify-python` (Python cross-implementation
  test artefact).
- **SDK layer** — `onde-sdk-java` (Apache 2.0 core artefact `onde-sdk-java-core` with the
  `EventSigner` reference signing primitive), `onde-sdk-java-pro` (proprietary commercial
  extensions; placeholder at v0.1.0).
- **Generation layer** — `onde-witness` (proof-generation service consuming Kafka and other
  event sources), `onde-store` (greenfield verifiable event store).
- **Operator and integration tooling** — `onde-cli` (operator CLI), `onde-adapters` (Witness
  input adapters; Kafka shipped, others post-MVP).
- **Cross-organisation and execution** — `onde-connect` (cross-org protocol; post-MVP
  placeholder), `onde-contracts` (verifiable execution; post-MVP placeholder).
- **Meta** — `onde` (this repo: docs, ADRs, audits, specifications).

The canonical per-module table — license, distribution channel, MVP status — is in
`STRATEGY_DECISIONS.md` §6. This document does not duplicate that table; the spec describes
**technical contracts**, the strategy doc governs **licensing and distribution**.

### §2.2 License gradient

Onde adopts a **two-layer license gradient** (`STRATEGY_DECISIONS.md` §S5):

- **Open verification layer (Apache 2.0).** Everything required to implement, embed, or
  audit a compatible verifier — including the protocol definition, the verifier libraries,
  the WASM verifier, the cross-impl Python verifier, and the basic Java SDK.
- **Commercial generation layer (proprietary).** The proof-generation service, the
  verifiable event store, the operator CLI, the input adapters, the cross-org protocol, the
  verifiable execution module, and the production-grade SDK extensions.

The two layers communicate through the open protocol and the open `.owp` file format.
Customers can swap any commercial component for an in-house implementation without breaking
the verification path. This is intentional: open verification removes the lock-in objection
that kills enterprise infrastructure deals.

### §2.3 Module dependency rules (license boundary direction)

The license boundary is **one-way**:

- Apache 2.0 modules MAY depend only on other Apache 2.0 modules.
- Proprietary modules MAY depend on Apache 2.0 modules.
- Apache 2.0 modules MUST NOT depend on proprietary modules.

This rule is verified by audit: as of 2026-05-08, `onde-sdk-java-core` (Apache 2.0) has zero
compile-time dependencies on `io.onde.store.*` or any other proprietary module. The audit
(prompt PO.03 / decision D41) is reproducible by `git grep -h "^import io.onde.store" src/`
in the `onde-sdk-java` repo, which returns no results.

### §2.4 GroupId convention `ma.aryamind.onde`

Open-layer artefacts publish to Maven Central under the `ma.aryamind.onde` groupId. The
namespace is verified by Sonatype against a DNS TXT record on `aryamind.ma`. Affected
artefacts:

- `ma.aryamind.onde:onde-protocol`
- `ma.aryamind.onde:onde-verify`
- `ma.aryamind.onde:onde-sdk-java-core`

Proprietary modules retain pre-migration `io.onde:*` groupIds for their private-channel
artefacts (`io.onde:store-server`, `io.onde:onde-cli`, `io.onde:onde-sdk-java-pro`,
`io.onde:witness-server`, `io.onde.adapters:adapters-*`). They are NOT published to Maven
Central; the divergence is intentional (`STRATEGY_DECISIONS.md` §S2 + §S10).

---

## §3 Onde Protocol

### §3.1 Event structure

Every Onde event is an instance of the `OndeEvent` record:

| Field                      | Type     | Size       | Purpose                                                     |
|----------------------------|----------|------------|-------------------------------------------------------------|
| `hash`                     | bytes    | 32         | SHA-256 of the canonical preimage (see §3.3). Identity.     |
| `parent_hash`              | bytes    | 32         | `hash` of the predecessor; 32 zero bytes for genesis.       |
| `hlc`                      | int64    | 8          | Hybrid logical clock at write time (§3.5).                  |
| `schema_hash`              | bytes    | 32         | SHA-256 of the canonical proto bytes of the event's schema. |
| `producer_key_fingerprint` | bytes    | 32         | SHA-256 of the producer's DER-encoded public key (§3.6).    |
| `payload`                  | bytes    | variable   | Application bytes (inline) or canonical `ContentRef` (§5).  |
| `producer_signature`       | bytes    | variable   | DER-encoded ECDSA-P256 signature over the preimage (§3.4).  |
| `intended_after`           | bytes[]  | N × 32     | Optional causal references to predecessor event hashes.     |
| `multi_party_mode`         | enum     | 1          | Optional (D49.1, v3.0.8). 0=NONE, 1=REQUIRED_ALL, 2=THRESHOLD. Absent on the wire when NONE — D43.5 byte-identity preserved. |
| `additional_signers`       | bytes[]  | N × 32     | Optional (D49.1, v3.0.8). Co-signer fingerprints. Empty when `multi_party_mode = NONE`. |
| `signatures`               | bytes[]  | variable   | Optional (D49.4, v3.0.8). Parallel-indexed signature list for multi-party events. For single-party events this is `[producer_signature]` and the wire format remains the v3.0.7 single-signature layout. |
| `threshold_required`       | uint32   | 4          | Optional (D49.2, v3.0.8). Required signature count when `multi_party_mode = THRESHOLD`. |

The `hash` field is derived from the others; storage formats (chain on disk, gRPC wire,
`.owp` payload) carry it explicitly so verifiers can both check the derivation and use it as
a key.

The four optional multi-party fields (introduced in v3.0.8 per D49) are absent from the wire
form for single-party events (`multi_party_mode = NONE`) — D43.5 byte-identity preserved
end-to-end. See §3.3 for the preimage extension and §3.4 for the per-mode verification
semantics.

### §3.2 Cryptographic chain construction

Each event's `parent_hash` MUST equal the `hash` of the immediately preceding event in the
producer's chain. The first event in a chain is a **genesis event**: its `parent_hash` is 32
zero bytes (the genesis sentinel) and it has no predecessor.

Modifying any field of any event in the chain changes that event's preimage, which changes
its `hash`, which breaks the `parent_hash` link of every subsequent event. This is invariant
**I2 (no chain break after ack)** and **I5 (no undetected tampering)**. The Java
implementation is in `io.onde.protocol.chain.HashComputer` and `io.onde.verify.chain.ChainVerifier`.

A producer's chain is a flat append-only sequence. There is no fork; a producer that issues
a second event with the same `parent_hash` produces a chain inconsistency that any verifier
detects on next traversal. Per-segment Merkle trees (§4) summarise contiguous ranges of the
chain so that producing or verifying a proof over a long chain remains O(log N).

### §3.3 Canonical encoding (normative)

The canonical preimage is the byte sequence that BOTH the SHA-256 hash AND the ECDSA
signature cover. Implementers in any language MUST produce byte-identical preimages from
identical input fields.

#### Algorithm

```
preimage = parent_hash                                  (32 raw bytes)
        ‖ hlc                                           (8 bytes,  big-endian signed int64)
        ‖ schema_hash                                   (32 raw bytes)
        ‖ producer_key_fingerprint                      (32 raw bytes)
        ‖ intended_after_total_bytes                    (4 bytes,  big-endian signed int32, value = N × 32)
        ‖ intended_after[0..N-1]                        (N × 32 raw bytes, concatenated)
        ‖ payload_length                                (4 bytes,  big-endian signed int32)
        ‖ payload                                       (payload_length raw bytes)

event_hash = SHA-256(preimage)
```

The first four fields are fixed-size and concatenate without length prefixes. Only
`intended_after` and `payload` carry length prefixes. The `intended_after_total_bytes` field
is the byte length of the concatenated hashes (i.e., `N × 32`), NOT the count `N`.

#### Field constraints

- `parent_hash`, `schema_hash`, and every entry of `intended_after` are exactly 32 bytes.
- `producer_key_fingerprint` is exactly 32 bytes — the SHA-256 of the producer's
  DER-encoded `SubjectPublicKeyInfo` (per `KeyFingerprint.fingerprint(PublicKey)` in
  `onde-protocol`). It is NOT the raw public key.
- `hlc` is encoded as a Java big-endian signed 64-bit integer
  (`DataOutputStream.writeLong`). Negative values are legal and use two's-complement
  encoding; for example, `−1` encodes as `ff ff ff ff ff ff ff ff`.
- Both length fields use big-endian signed 32-bit integers
  (`DataOutputStream.writeInt`). Implementations MUST reject inputs where
  `len(intended_after) × 32 > Integer.MAX_VALUE` (the Java reference does). In practice
  this never bites; documented for completeness.
- `payload_length` is the byte length of `payload`; for inline events (§5.1), the
  application bytes; for by-reference events (§5.2), the canonical protobuf encoding of
  `ContentRef`.

#### Implementation notes

- **Endianness.** All multi-byte integers are big-endian. Java's `DataOutputStream` writes
  big-endian by default. Python `struct.pack(">q", …)` and `struct.pack(">i", …)` match. Go
  `binary.BigEndian.PutUint64` / `PutUint32` match (with appropriate signed conversion for
  negative HLC values).
- **Signed-vs-unsigned.** The two length fields and HLC use **signed** Java types. In
  practice the lengths are non-negative; the HLC may legitimately be negative. Implementations
  should serialise using big-endian two's-complement to match Java semantics.
- **No padding, no separators, no length-prefix-of-the-whole.** The preimage is exactly the
  concatenation above with no additional bytes.

#### Multi-party preimage extension (D49.3, v3.0.8)

For events that opt into multi-party signing (`multi_party_mode != NONE`), the preimage
inserts a multi-party block immediately after `producer_key_fingerprint`:

```
preimage = parent_hash                                  (32 raw bytes)
        ‖ hlc                                           (8 bytes)
        ‖ schema_hash                                   (32 raw bytes)
        ‖ producer_key_fingerprint                      (32 raw bytes — primary signer)
        ‖ multi_party_indicator                         (1 byte: 0x01 = REQUIRED_ALL, 0x02 = THRESHOLD)
        ‖ additional_signers_count                      (4 bytes, big-endian signed int32)
        ‖ additional_signers[0..N-1]                    (N × 32 raw bytes)
        ‖ if 0x02: threshold_required                   (4 bytes, big-endian signed int32)
        ‖ intended_after_total_bytes                    (4 bytes)
        ‖ intended_after[0..N-1]                        (N × 32 raw bytes)
        ‖ payload_length                                (4 bytes)
        ‖ payload                                       (payload_length raw bytes)
```

When `multi_party_mode = NONE` (the default for v3.0.7-style single-party events) the
multi-party block is **omitted entirely** — not encoded as a single zero byte — and the
preimage is byte-identical to the v3.0.7 §3.3 layout above. **D43.5 byte-identity preserved
end-to-end:** every existing single-signed event's preimage, hash, and stored bytes are
unchanged in v3.0.8.

The full architectural rationale is in `SPEC_DECISIONS.md` D49.3. The Java reference is
`io.onde.protocol.chain.HashComputer.preimageMultiParty`; the Python reference is
`onde_verify.canonical.preimage.preimage_multi_party`. Cross-implementation conformance
vectors (C, D, E) live at `onde-verify-python/tests/fixtures/multi-party-vectors.json`.

#### Non-normative reference (Python)

The following Python function reproduces the algorithm. It is **non-normative**: it exists
to anchor cross-language implementers and runs against the golden vectors below for
conformance testing. The normative source is the algorithm above; in any byte-level
disagreement, the algorithm above wins.

```python
import hashlib, struct

def preimage(parent_hash: bytes, hlc: int, schema_hash: bytes,
             producer_key_fingerprint: bytes, payload: bytes,
             intended_after: list[bytes]) -> bytes:
    out = bytearray()
    out += parent_hash                                    # 32 raw bytes
    out += struct.pack(">q", hlc)                         # 8 bytes big-endian signed long
    out += schema_hash                                    # 32 raw bytes
    out += producer_key_fingerprint                       # 32 raw bytes
    out += struct.pack(">i", len(intended_after) * 32)    # 4 bytes big-endian signed int
    for h in intended_after:
        out += h                                          # 32 raw bytes each
    out += struct.pack(">i", len(payload))                # 4 bytes big-endian signed int
    out += payload
    return bytes(out)

def event_hash(*args) -> bytes:
    return hashlib.sha256(preimage(*args)).digest()
```

#### Golden test vectors

The conformance corpus. Any implementation that produces the listed preimage hex AND the
listed SHA-256 hash for the listed inputs is conformant. Any byte-level divergence is a spec
violation, NOT an implementation bug.

A machine-readable JSON copy of these vectors lives at
`onde-verify-python/tests/fixtures/canonical-vectors.json` and is the input for automated
cross-implementation tests in 09.06.

##### Vector A — genesis parent, no intended_after, inline payload

**Inputs:**

```
parent_hash              = 0000000000000000000000000000000000000000000000000000000000000000
hlc                      = 1234567890123          (signed int64; 0x0000011f71fb04cb)
schema_hash              = 0102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f20
producer_key_fingerprint = 404142434445464748494a4b4c4d4e4f505152535455565758595a5b5c5d5e5f
intended_after           = []   (count = 0, total_bytes = 0)
payload                  = "hello world" UTF-8 = 68656c6c6f20776f726c64   (11 bytes)
```

**Preimage (123 bytes, hex):**

```
00000000000000000000000000000000
00000000000000000000000000000000
0000011f71fb04cb0102030405060708
090a0b0c0d0e0f101112131415161718
191a1b1c1d1e1f204041424344454647
48494a4b4c4d4e4f5051525354555657
58595a5b5c5d5e5f000000000000000b
68656c6c6f20776f726c64
```

(linebreaks for display only; the byte sequence is contiguous)

**SHA-256(preimage) = event hash:**

```
21d1f9a9158537e13317990f95942f710ee272cd71faf88e0a6d7e08b063b573
```

##### Vector B — non-genesis parent, two intended_after entries, longer payload

**Inputs:**

```
parent_hash              = 0102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f20
hlc                      = -1                    (signed int64; two's-complement = 0xffffffffffffffff)
schema_hash              = a0a1a2a3a4a5a6a7a8a9aaabacadaeafb0b1b2b3b4b5b6b7b8b9babbbcbdbebf
producer_key_fingerprint = c0c1c2c3c4c5c6c7c8c9cacbcccdcecfd0d1d2d3d4d5d6d7d8d9dadbdcdddedf
intended_after           = [
  e0e1e2e3e4e5e6e7e8e9eaebecedeeeff0f1f2f3f4f5f6f7f8f9fafbfcfdfeff,
  1111111111111111111111111111111111111111111111111111111111111111
]                                                  (count = 2, total_bytes = 64)
payload                  = "The quick brown fox jumps over the lazy dog" UTF-8   (43 bytes)
```

**Preimage (219 bytes, hex):**

```
0102030405060708090a0b0c0d0e0f10
1112131415161718191a1b1c1d1e1f20
ffffffffffffffffa0a1a2a3a4a5a6a7
a8a9aaabacadaeafb0b1b2b3b4b5b6b7
b8b9babbbcbdbebfc0c1c2c3c4c5c6c7
c8c9cacbcccdcecfd0d1d2d3d4d5d6d7
d8d9dadbdcdddedf00000040e0e1e2e3
e4e5e6e7e8e9eaebecedeeeff0f1f2f3
f4f5f6f7f8f9fafbfcfdfeff11111111
11111111111111111111111111111111
1111111111111111111111110000002b
54686520717569636b2062726f776e20
666f78206a756d7073206f7665722074
6865206c617a7920646f67
```

**SHA-256(preimage) = event hash:**

```
b3676a2e9d7eb57c668e646f6ab37f598df74ccac154cf8d8350f8039ce0e97c
```

### §3.4 Signature scheme: ECDSA-P256

Producers sign events using ECDSA over the NIST P-256 curve, with SHA-256 as the digest
function. The Java algorithm name is `SHA256withECDSA` (JCA standard), so the bytes passed
to `Signature.update(...)` are the **preimage** itself, not the post-SHA hash. Result is
DER-encoded.

The signature scope covers exactly the canonical preimage bytes from §3.3. A verifier that
recomputes the preimage from the event fields and verifies the signature against the
producer's public key is sufficient to authenticate every event in a chain.

The reference signer is `io.onde.sdk.EventSigner` in `onde-sdk-java-core` (§6.1). Producers
in any language MUST produce DER-encoded ECDSA-P256 signatures byte-compatible with this
reference; the conformance test is "the Java verifier accepts your signature."

#### Multi-party verification semantics (D49.5, v3.0.8)

For events with `multi_party_mode != NONE`, the verifier dispatches per the indicator byte:

- `NONE` (0x00) — validate the single `producer_signature` against `producer_key_fingerprint`
  (the existing v3.0.7 single-party behaviour).
- `REQUIRED_ALL` (0x01) — validate ALL signatures in the `signatures` list. Index 0 against
  `producer_key_fingerprint`, index `i+1` against `additional_signers[i]`. List length MUST
  equal `1 + len(additional_signers)`.
- `THRESHOLD` (0x02) — validate that at least `threshold_required` signatures are present,
  each from a fingerprint in `{producer_key_fingerprint} ∪ additional_signers`, each valid
  against its claimed fingerprint, and each signer appearing at most once in the signatures
  list.

Any signature failure → event invalid. **No partial-validity verdict** — the OWP §7
deterministic PASS/FAIL contract is preserved at the multi-party layer too. The Java
reference verifier is `io.onde.verify.chain.MultiPartySignatureVerifier`. See
`SPEC_DECISIONS.md` D49.5 for the full rationale and attribution semantics.

#### Worked round-trip

Given preimage `P` from Vector A above and a freshly-generated ECDSA P-256 keypair `(pub,
priv)`:

1. Producer: `signature = ECDSA-Sign-DER(priv, P)`.
2. Verifier: receives `(P, signature, pub)`. Computes `ECDSA-Verify-DER(pub, P, signature)`.
   Returns `true` if the signature is valid for `P` under `pub`.

The signature is non-deterministic (ECDSA's per-signature `k`); two signs over the same
preimage produce different signature bytes but both verify.

### §3.5 Hybrid Logical Clock semantics

The `hlc` field is a 64-bit signed integer encoding a Hybrid Logical Clock value
(Kulkarni et al., 2014 — physical wall-clock blended with logical counter). Producers MUST
generate HLC values monotonically per-producer: each event's HLC strictly exceeds the
preceding event's HLC on the same chain.

HLCs are NOT authoritative wall-clock time — they encode an upper bound on causal time
that is "close to" wall-clock but does not require global clock synchronisation.
Verifiers MUST NOT use HLC to enforce ordering across producers; cross-producer ordering
is established by `intended_after` references (§3.7) or out-of-band by the customer.

The Java implementation is `io.onde.protocol.time.HybridLogicalClock`. Negative HLC values
are legal but unusual.

### §3.6 Producer identity and key management

A producer is identified by an ECDSA P-256 keypair. The public key is encoded as a Java
DER-encoded `SubjectPublicKeyInfo` (X.509 standard); the **producer key fingerprint** is the
SHA-256 of those DER bytes:

```
producer_key_fingerprint = SHA-256(DER(SubjectPublicKeyInfo(public_key)))
```

The fingerprint is exactly 32 bytes and appears in every event's preimage. It binds events
to the producer's identity without including the full public key in every event (a 65-byte
saving per event for uncompressed P-256 keys).

A verifier that receives an `.owp` file gets `producer.public_key_pem` in
`OndeWitnessProof.producer` (§4) and recomputes the fingerprint. The fingerprint included in
each event MUST match.

Key rotation is captured as an in-chain lifecycle event (§3.7); the chain itself records the
rotation boundary so historical events remain verifiable with the previous key while new
events use the rotated key.

#### Hardware-backed key custody (D52, v3.0.11)

The protocol does not constrain WHERE the producer's private key lives — software, TPM, HSM,
cloud KMS — as long as the signing operation produces a valid DER-encoded ECDSA signature
under the matching public key. v3.0.11 (D52, prompt 09.16) adds an OPTIONAL PKCS#11 backing
to the reference signer so deployments with HSM custody requirements (payments, regulatory
archives, multi-party custody) can keep the private scalar inside a tamper-resistant
boundary at all times. The Java reference implementation exposes this via
`io.onde.sdk.pkcs11.Pkcs11EventSigner` (§6.5); cross-implementation verifiers see no
difference because the on-the-wire signature bytes are byte-identical to the software path.

### §3.7 Lifecycle events (schema migrations, key revocation, producer registration)

The protocol defines first-class event types for the producer's operational concerns. Each
type is defined in `onde-protocol` as a proto schema with its own canonical schema_hash:

| Event family | Subject                | Notable types                                                                  |
|--------------|------------------------|--------------------------------------------------------------------------------|
| Schema       | Schema evolution       | `SchemaEventCodec` registers new schema bytes and binds a schema_hash.        |
| Tag          | Named checkpoints      | `TagEventCodec` writes `tag.created` (semantic regulatory checkpoints).        |
| Compromise   | Key compromise         | `KeyCompromiseEventCodec` writes `key.compromised` declarations.                |
| Lifecycle    | Producer state         | Suspend, decommission, key rotation, producer registration / migration. **SegmentRotation** marks each segment seal and is leaf 0 of the new segment (D43, Q-LE-3). **ExternalTimeAnchor** records an RFC 3161 trusted-timestamp token committing to a chain head (D50.1, v3.0.9). **AggregationPartial** records each in-flight aggregation-window checkpoint emitted by `AggregationProducerProcessor` (D44.5; production wire-up D44.8/D44.9, v3.1.4). |
| Compound     | Atomic multi-output    | `CompoundEventCodec` packs multiple sub-events under one chain-bound preimage. |

The `schema_hash` for each lifecycle event type is computed once at producer startup as
`SHA-256(canonical proto bytes of the message definition)` for that event type — i.e. the
serialized `DescriptorProto` for the message. Implementations register these constants in
`io.onde.protocol.lifecycle.LifecycleSchemaHashes` (Java) or its cross-language equivalents.
The constant for `SegmentRotation` is referenced as `LifecycleSchemaHashes.SEGMENT_ROTATION`.

These types are documented per-package in `onde-protocol`'s Javadoc. The detailed migration
protocol (predecessors, successors, out-of-band transfer) lives in §9.4 because migration is
a Store concern; the protocol-level event types ship in `onde-protocol` and are reusable in
any deployment that needs them.

#### Compound events (T22)

A compound event packs `N` sub-events under a single chain-bound preimage. The compound's
`payload` is the canonical encoding of `CompoundPayload { sub_events[], merkle_root }`.
Consumers that want to reference a single sub-event use a synthesised `SubEventReference`
hash:

```
sub_event_ref = SHA-256(compound_hash || ":" || big-endian uint32(sub_index))
```

This synthesised hash slots into `intended_after` like any other 32-byte hash. The
consumer-side runtime that interprets `SubEventReference` and resolves it back to a sub-event
ships in `onde-sdk-java-pro` (post-MVP placeholder per §13.9); the codec for both directions
ships in `onde-sdk-java-core` and `onde-protocol`.

#### Why the chain hash is the canonical tamper detector for compound events

The compound's `merkle_root` field inside `CompoundPayload` is an OPTIMISATION for consumers
iterating sub-events without re-hashing the whole compound. It is **NOT** the canonical
tamper detector. The canonical tamper detector is the `OndeEvent` chain hash, computed by
the §3.3 algorithm over `(parent_hash, hlc, schema_hash, producer_key_fingerprint, payload,
intended_after)`. Tampering with either the sub-event leaves OR the `merkle_root` field
inside `CompoundPayload` changes the payload bytes, which changes the chain hash, which
breaks every subsequent chain link (Invariant I5). A naïve consumer that validates ONLY the
in-payload `merkle_root` (without recomputing the chain hash via `ChainVerifier`) can miss
a coordinated tampering of leaves + root. **`ChainVerifier` is the source of truth.**

### §3.8 External time anchoring (D50, v3.0.9)

The protocol supports an OPTIONAL externally-attested time-bound primitive: an
`ExternalTimeAnchor` lifecycle event records an RFC 3161 trusted-timestamp token committing
to a specific chain head. Anchoring is opt-in at the deployment layer (see §8.4 for the
Witness configuration surface, §9.5 for the Store one); chains that don't enable it are
byte-identical to v3.0.8.

**Event shape (D50.1).** The `ExternalTimeAnchor` proto carries four fields:

```protobuf
message ExternalTimeAnchor {
  bytes  anchored_chain_hash = 1;  // 32 bytes — SHA-256 chain head at anchor time
  bytes  rfc3161_token       = 2;  // DER-encoded TimeStampToken (RFC 3161 §2.4.2)
  string tsa_identity        = 3;  // human-readable TSA identifier (operator diagnostics)
  int64  anchored_hlc        = 4;  // HLC at anchor time
}
```

The schema_hash is the SHA-256 of the proto's `DescriptorProto` bytes (the same algorithm
used for every other lifecycle type) and is exposed as
`LifecycleSchemaHashes.EXTERNAL_TIME_ANCHOR`. Anchor events are ordinary chain leaves —
hash-chained, signed by the producer (or by Witness for Witness-emitted anchors), and
segment-rotation aware.

**Cadence and emission (D50.3).** A configured Witness or Store node ticks at the cadence
specified in `time_anchoring.cadence` (default `PT1H`, ISO 8601), sampling the producer's
current chain head, requesting an RFC 3161 token from each of `time_anchoring.redundancy`
TSAs, and appending one anchor event per token to the chain. TSA failures are
logged-and-skipped; chain writes are NEVER blocked on TSA availability.

**Verification (D50.4).** A verifier MUST, for each anchor event:

1. Validate the RFC 3161 token's signature against a trusted TSA root (D50.5 trust model).
2. Compare the token's `messageImprint` digest to `anchored_chain_hash` byte-for-byte.
3. Confirm the token's `genTime` falls within `[hlc(parent), hlc(next)]` interpreted as
   wall-clock (HLC physical part) under a configurable skew window (default ±5 minutes).

A failed anchor produces an event-level FAIL with attribution
`external_time_anchor_invalid` (per the §7.4 verification axis below). Per-event semantics
mirror per-event signature failure (D49.5): the failing event is invalid; the rest of the
chain is verified independently. One bad anchor never invalidates the chain itself.

**Trust model (D50.5).** Verifiers consult, in order: bundled well-known TSA roots in
`onde-verify` resources; operator-supplied custom roots loaded via configuration; JVM
system trust store fallback (with a warning on the verification report). CRL/OCSP
revocation checking is deferred to v0.2.0; verifiers MUST validate the cert's
notBefore/notAfter against the token's genTime.

**CLI surface (D50.6).** The `onde anchor` subcommand exposes operator-facing controls:
`trigger` (on-demand anchor request), `status` (list recent anchors with verification
status), and `verify` (validate anchor payload bytes against the configured trust roots).

---

## §4 OWP File Format

### §4.1 File structure

The Onde Witness Proof file format (`.owp`) is the wire format for a portable, verifiable
proof of a contiguous range of events. The byte-level layout is:

```
[ "OWP1" magic  (4 bytes ASCII)  ]
[ CBOR header  (variable length) ]
[ Protobuf payload (variable)    ]
```

The CBOR header carries metadata (envelope version, generation timestamp, magic verification)
that is cheap to read without parsing the protobuf body. The protobuf body is an
`OndeWitnessProof` message whose schema is frozen in
`onde-verify/src/main/proto/onde_witness_proof.proto` and authoritatively documented in
`onde-verify/OWP_SPECIFICATION.md` v1.1.1.

The `OndeWitnessProof` envelope (excerpt; full schema in OWP_SPECIFICATION.md):

```proto
message OndeWitnessProof {
  uint32             version           = 1;
  int64              generated_at_hlc  = 2;
  ProofSubject       subject           = 3;
  ChainProof         chain_proof       = 4;
  ProducerIdentity   producer          = 5;
  VerificationResult verification      = 6;
  SchemaRegistry     schemas           = 7;
  ContractProof     contract           = 8;   // optional
  bytes              proof_signature   = 9;   // ECDSA over fields 1-8
}
```

The `proof_signature` (field 9) is computed over the canonical bytes of fields 1-8 and is
verified using the Witness instance's public key. The signature scope is **inside** the
protobuf body, NOT a separate frame after the body — important for cross-language
implementers.

OWP_SPECIFICATION.md is authoritative if the inline excerpts in this spec diverge.
Currently at **v1.1.1** (2026-05-10): v1.0.0 base + v1.0.1 §5.1 prose correction (F-1) +
v1.0.2 §5.2 multi-segment leaf-prefix path encoding (D43.8) + v1.1.0 §3.5 multi-party
event semantics (D49) + v1.1.1 §7 anchor verification step (D50). See OWP §Appendix C.

### §4.2 Segment rotation rules

A Witness instance rolls a new `.owp` file based on configured rotation policy:

- **Time-based** — every N minutes/hours since the last rotation.
- **Size-based** — when the current file exceeds N bytes.
- **Manual** — operator-initiated via CLI (`onde witness --close`).

Each `.owp` file is **self-contained**: it carries the producer identity, the schema
registry snapshot, the Merkle anchors, and the proof signature for its own range.
Verification of a `.owp` file does not require any other `.owp` file or any external
service.

#### Native Mode multi-segment Merkle (D43)

Onde Store rotates **producer segments** independently of `.owp` file rotation. A producer
segment is a 128-MiB-by-default Chronicle Queue file containing a contiguous run of events;
rotation fires on the soft-cap byte threshold or at a configurable UTC hour-of-day. When a
proof's HLC range crosses one or more segment boundaries, the resulting `.owp` carries
**multi-segment Merkle anchors** (D43):

- `anchors = [genesis, segment_root_0, ..., segment_root_{N-1}]` — one root per segment
  the proof touches.
- `merkle_paths[k]` for `k < N-1` carries a within-segment inclusion proof for the
  **boundary event** of segment `k` (the last leaf of that segment's tree). Encoded per
  D43.8 / OWP §5.2 v1.0.2 as `[32-byte leaf hash][33-byte sibling step]*`.
- `merkle_paths[N-1]` is empty — the last segment is full-audit on its slice (root
  computed inline over the proof's leaves in that segment).

Single-segment proofs (range entirely within one segment) keep the legacy encoding:
`anchors = [genesis, segment_root]`, `merkle_paths = [empty]`. **D43.5 byte-identity
commitment**: every pre-D43 fixture continues to verify byte-identical under v1.0.2
verifiers.

#### External Mode is single-segment in v0.1.0 (D43.9)

External Mode (`onde-witness` over Kafka / S3 / etc.) produces single-segment `.owp` files
only. Its anchors are **chain hashes** spanning the proof range, not segment roots.
Multi-segment Merkle is Native Mode only in v0.1.0; bringing it to External Mode requires
per-segment tree maintenance over the streaming event source and is post-MVP, customer-
driven (revisit when a paying Witness customer's sustained event rate produces single-
segment files large enough to be operationally awkward — estimated >500K events per file).

#### Rotation seam atomicity (D43.6)

When a regular event's append triggers segment rotation, the rotation must complete
(lifecycle event emitted, new segment installed, chain head advanced) **before** the
regular event's preimage is computed. This is enforced by a throw-unwind-retry pattern:
the producer's `appendWithLeaf` raises `SegmentRotationOccurredException` after rotation,
which unwinds the writer's outer loop and forces a fresh preimage against the post-rotation
chain head. Without this invariant, the regular event lands with a `parent_hash` that
skips the just-emitted lifecycle event, producing a chain-break on verification.

### §4.3 Verification levels (chain-only vs full content)

A verifier MAY operate at one of three depths:

- **Chain integrity only** — recompute Merkle anchors from the carried paths; confirm the
  chain hashes link correctly. Detects tampering or reordering of recorded events. Does NOT
  confirm producer attribution.
- **Chain + signatures** — additionally verify `producer_signature` on each event (or
  equivalently verify `proof_signature` on the `OndeWitnessProof`). Confirms that the
  producer with the given public key authored each event.
- **Chain + signatures + content** — additionally fetch by-reference content (§5.2) and
  verify `content_hash` matches the resolved bytes. Confirms substituted content has not
  replaced the original.

The verifier's `VerificationResult` proto carries a per-axis verdict (`integrity`,
`ordering`, `authenticity`, `completeness`). The CLI default is "chain + signatures";
`--full` opts into content verification.

### §4.4 Backward compatibility commitments

The OWP file format is frozen at major version 1 in `OWP_SPECIFICATION.md` and committed
(D26). Patch revisions (v1.0.1, v1.0.2) refine prose and document new encoding shapes
without breaking existing wire bytes. Per the spec compatibility commitment
(`STRATEGY_DECISIONS.md` §S18):

- Verifiers conformant with this spec (v3.0) accept all `.owp` files produced by any
  v2.3, v2.4, or v3.0 writer.
- D43.5 byte-identity commitment: pre-D43 single-segment fixtures (`merkle_paths = [empty]`,
  the canonical OWP §8.1 Vector A encoding) continue to verify byte-identical under v1.0.2
  verifiers. The leaf-prefix encoding (D43.8) is additive — non-empty paths gain new
  semantics, empty paths retain their legacy SKIP behaviour.
- Future minor spec revisions (v3.x.y) may add fields to the `OndeWitnessProof` proto using
  protobuf's compatibility rules; existing verifiers continue to read such files.
- A future major spec revision (v4.0) MAY introduce a backward-incompatible wire format,
  but the strong preference is to keep the wire format backward-compatible across major
  spec revisions to protect long-term verifiability of archived proofs.

---

## §5 Payload Modes

The `payload` field of an `OndeEvent` carries either inline application bytes or a canonical
encoding of a `ContentRef`. Mode is recovered from the event's `schema_hash`: events
declaring the well-known `ContentRefSchema.SCHEMA_HASH` are by-reference, all others are
inline. Because `schema_hash` is in the preimage and the preimage is signed, an attacker
cannot flip an event between modes without invalidating the producer's signature.

Both modes ship in v0.1.0. The dual-mode design was added in spec v2.4 (PM.01, decisions
D32–D40) and folded into v3.0 as a first-class section. The chain hash binding is identical
to single-mode: the canonical preimage in §3.3 is unchanged. Only the meaning of the payload
bytes differs.

### §5.1 Inline payload (default)

The default mode. The event's `payload` field carries the producer's application bytes
directly. Consumers read the bytes and interpret them per the event's `schema_hash`.

This is the right mode for:

- Small structured events (trade records, claim events, access logs at the metadata level).
- Workloads where the events themselves are the audit trail.
- Systems where Onde Store is the system of record for the event content.

### §5.2 By-reference payload (PM.01, shipped in v0.1.0)

For workloads where the content is large or already lives elsewhere (S3, customer DB,
document store), the producer records an event whose `payload` field carries the canonical
protobuf encoding of `ContentRef`:

```proto
message ContentRef {
  string uri               = 1;   // s3://, https://, file://, etc.
  bytes  content_hash      = 2;   // SHA-256 of the referenced bytes
  uint64 content_size      = 3;   // size in bytes of the referenced object
  string content_type      = 4;   // MIME type (e.g., "application/pdf")
}
```

The chain hash binding is identical to inline events (§3.3). The producer signs the
`OndeEvent` whose `payload` is the canonical `ContentRef` bytes. A verifier that wants to
confirm content (level "Chain + signatures + content" per §4.3) resolves the URI through a
`ContentResolver`, hashes the resolved bytes, and confirms `content_hash` matches.

Resolving the URI is a verifier-side concern, not a witness-side concern — Witness
preserves both modes unchanged. The Java reference resolver scaffolding lives in
`onde-verify`; the `s3://` resolver lives in a separate optional module (D34); HTTPS and
filesystem resolvers ship in the core verifier.

### §5.3 Choosing between modes

| Workload | Recommended mode | Why |
|---|---|---|
| Small structured events | Inline | Simplest; chain bytes ARE the audit trail. |
| Large content events ("a 100MB PDF was filed") | By-reference | Avoids replicating large content into the Onde chain; the chain records the cryptographic claim. |
| Customer-storage-of-record | By-reference | The customer already has S3 / a DB / a document store; events record provenance, content stays put. |
| Privacy sovereignty (GDPR, residency) | By-reference | Customer controls where bytes live; Onde records hash + URI. |

Mixing modes within one chain is permitted: a producer MAY emit some inline events and some
by-reference events on the same chain. Verifiers detect the mode per-event by checking the
event's `schema_hash` against `ContentRefSchema.SCHEMA_HASH`.

---

## §6 Onde SDK Java Core (Apache 2.0)

The Apache 2.0 Java SDK. The minimal public surface a Java application needs to produce or
consume Onde events. Maven Central artefact `ma.aryamind.onde:onde-sdk-java-core`. Repository
`onde-sdk-java`.

The `onde-sdk-java-core` artefact exists alongside a proprietary `onde-sdk-java-pro` module
holding production-grade extensions (causal context, reorder buffer, fluent producer
wrapper, aggregation runtime). The split was performed in prompt 07.06; the per-symbol
categorisation is at `onde-sdk-java/SDK_SPLIT_DECISION.md`. v0.1.0 ships the core artefact
shipped; the pro artefact is a placeholder repository with 27 carry-over tests but no
production-ready extensions yet (post-MVP per §13).

### §6.1 EventSigner — basic ECDSA-P256 signing primitive (open reference)

`io.onde.sdk.EventSigner` is the **reference signing primitive** every alternate-language
producer must produce byte-compatible signatures against. The class lives in Apache 2.0 core
specifically so third-party Python, Go, or Rust producers can build against an open reference
without licensing friction.

The API is intentionally narrow:

```java
public final class EventSigner {
    public EventSigner(PrivateKey signingKey);

    /**
     * Sign the canonical preimage (per §3.3). Returns a DER-encoded ECDSA-P256 signature.
     */
    public byte[] sign(byte[] hashPreimage);
}
```

The signer takes the **preimage bytes**, not a pre-computed hash. The underlying JCA
algorithm is `SHA256withECDSA`, so passing the preimage means the signer does the SHA-256
internally — this is intentional, so a verifier that recomputes the preimage gets exactly
the bytes the signer signed.

Equivalently, you may sign `SHA-256(preimage)` directly using a "prehashed" signature API
(e.g., Python's `cryptography` library `ec.ECDSA(utils.Prehashed(hashes.SHA256()))`,
Go's `ecdsa.SignASN1` after explicit `sha256.Sum256`) — the on-wire DER bytes are
identical. The signer interface choice is a language convention, not a wire-format choice.

Status: shipped in v0.1.0. Originally categorised as proprietary (in `io.onde.store.crypto`)
and moved to Apache 2.0 in prompt 07.06.2 (2026-05-08) to remove the licensing friction
that blocked third-party language SDK development.

#### Pkcs11EventSigner (D52, v3.0.11)

For deployments that need the producer's private key to never leave a tamper-resistant
boundary (HSM, cloud HSM, SoftHSM2 in development), the open SDK ships
`io.onde.sdk.pkcs11.Pkcs11EventSigner` alongside the software signer. See §6.5 for the full
surface; the key invariant: signature bytes are byte-identical to the software path so
verifiers (Java, Python, Rust, WASM) need no D52-specific code.

#### MultiPartyEventSigner (D49.6, v3.0.8)

For events that need multiple signers (board approvals, dual-control workflows, M-of-N
threshold signing), the open SDK provides `io.onde.sdk.multiparty.MultiPartyEventSigner`
and `io.onde.sdk.multiparty.MultiPartySignedEvent`:

```java
public interface MultiPartyEventSigner {
    // Sign a preimage as one of N signers. The caller coordinates with other signers;
    // this method only produces this signer's signature.
    byte[] signAsSigner(byte[] preimage);

    // The 32-byte SHA-256 fingerprint of this signer's public key.
    byte[] signerFingerprint();
}

public final class MultiPartySignedEvent {
    public enum Mode { REQUIRED_ALL, THRESHOLD }

    // Aggregate signatures from multiple signers into the canonical, parallel-indexed
    // signatures list, validating fingerprints match the declared signer set and
    // signatures are present in the right cardinality.
    public static MultiPartySignedEvent aggregate(
        Mode mode,
        byte[] primaryFingerprint,
        java.util.List<byte[]> additionalSigners,
        int thresholdRequired,                     // 0 for REQUIRED_ALL
        java.util.Map<byte[], byte[]> signatureBySignerFingerprint
    );

    public java.util.List<byte[]> orderedSignatures();
    public byte multiPartyIndicator();
}
```

The single-party `EventSigner` API is unchanged — single-party callers see no API churn.
Multi-party callers explicitly opt in via the new types because they need the aggregation
semantics. Cryptographic verification (does the signature actually decrypt under the
signer's public key?) is the verifier's job — see
`io.onde.verify.chain.MultiPartySignatureVerifier` per §3.4 D49.5.

### §6.2 Event builders and the annotation runtime

The `OndeEvent` record's compact constructor is in `onde-protocol`, but `onde-sdk-java-core`
provides convenience builders that wrap typical producer flows: build a chain head, emit a
schema-evolved event, emit a tag, emit a compound event. These are thin adapters; everything
they do can be reproduced by directly calling `onde-protocol` types.

The annotation surface (`@OndeProducer`, `@OndeConsumer`, `@OndeAggregationProducer`) ships
in `onde-sdk-java-core` (Apache 2.0, `io.onde.sdk.annotations`). The runtime that interprets
the annotations ships in `onde-sdk-java-pro` (D44 / v3.0.2 for aggregation; D47 / v3.0.5 for
the broader producer + consumer runtime). The annotations are NOT mere declarative markers —
they drive a real runtime (resolves M1 contradiction in pre-09.11 §6.2 prose).

**`@OndeProducer` (D47.1, prompt 09.11).** `OndeRuntime.invokeProducer(producerId, shardId,
schemaHash, payload)` is the entry point. The runtime's internal `ProducerInvoker` reads the
current chain head from the configured `ChainHeadStore`, builds the canonical preimage per
§3.3 with the developer's payload, computes the hash, signs with `EventSigner`, atomically
CAS-swaps the head, then hands the encoded event to a pluggable `EventSink` (Onde Store via
gRPC, local Chronicle Queue, or test fixture). `ProducerInvoker` is DISTINCT from
`AggregationProducerProcessor` (D44.6) — single-event-per-call, no joins, no idempotency
token derivation. Concurrent producers race on the head CAS; the invoker retries up to 256
times with `Thread.yield()` between attempts. Phase 8 of 09.11 ships a byte-identity test
that proves the runtime is a thin wrapper over `HashComputer`, never a parallel
implementation.

**Multi-party `@OndeProducer` (D49.7, v3.0.8).** Methods that require multiple signers
declare additional signer aliases via `coSigners` (REQUIRED_ALL) or `thresholdSigners`
+ `thresholdRequired` (THRESHOLD M-of-N):

```java
@OndeProducer(
    log = "approvals",
    coSigners = {"reviewer-key", "supervisor-key"}
)
public OndeEvent approve(...) { ... }

@OndeProducer(
    log = "governance",
    thresholdSigners = {"member-1", "member-2", "member-3", "member-4", "member-5"},
    thresholdRequired = 3
)
public OndeEvent boardDecision(...) { ... }
```

The runtime resolves each alias via a `MultiPartySignerRegistry` (typically wired as a
Spring bean or registered explicitly with `OndeRuntime`) and routes the call through
`io.onde.sdk.pro.multiparty.MultiPartyProducerInvoker` instead of the single-party
`ProducerInvoker`. The aggregator is **synchronous and in-process** for v0.1.0 — every
signature is collected inline before the call returns. Async / distributed signing
workflows are out of scope (deferred). When a declared signer alias is not registered the
runtime throws `MultiPartyTimeoutException` so misconfigurations fail fast at first
invocation rather than silently dropping signatures.

**`@OndeConsumer` (D47.2, prompt 09.11).** `ConsumerDispatcher` (extended from 09.08)
routes events from the source log to the developer's method according to the declared
`Ordering` mode:

* `Ordering.CHAIN` (default) — direct delivery in arrival order; bypasses the reorder
  buffer.
* `Ordering.CAUSAL` — events with unmet `intended_after` predecessors park in
  `ReorderBuffer` (D44.2), then release in causal order. Default
  `AnomalyEmittingEvictionPolicy` emits `anomaly.predecessor_missing` on TTL expiry.
* `Ordering.AGGREGATION` — handled by `AggregationProducerProcessor`, not the dispatcher.

The dispatcher additionally wires `ConsumerCheckpointer` (D47.3) — each successful
delivery records a checkpoint so consumer position survives restart — and an error reporter
that emits `consumer.error` lifecycle events when the developer's method throws (Phase 7 of
09.11; payload schema in `onde-protocol`).

**`@OndeAggregationProducer` (D44.6 / v3.0.2).** Runtime auto-injects `intended_after` from
the consumed input hashes, derives the deterministic idempotency token via
`IdempotencyTokenDeriver` (D44.3: SHA-256 over lex-sorted concatenation), and writes the
output event through the producer's dedup-aware pathway. `DeduplicationIndex` (D44.4) ships
in two implementations: `StoreBackedDeduplicationIndex` (RocksDB cf_dedup, when connected to
Onde Store) and `EmbeddedDeduplicationIndex` (standalone embedded RocksDB, SDK-only).

**`aggregation.partial` lifecycle emission (D44.5 + D44.8 + D44.9, v3.1.4 — F-18 closure).**
`AggregationProducerProcessor` emits one `aggregation.partial` lifecycle event per
checkpoint via the `PartialAggregationEmitter` SPI (default
`DefaultPartialAggregationEmitter` over `OndeRuntime.emitLifecycle(...)`, the same seam
D47.1c shipped for the F-16 closure). Two ordering rules are normative:

* **D44.8 — checkpoint-then-emit.** The processor calls `emitPartial(state, receivedHash)`
  ONLY AFTER `PartialAggregationStore.put(state)` returns successfully. The checkpoint is
  the authoritative durable state; the lifecycle emission is observation. An emit failure
  MUST NOT abort the aggregation step — `DefaultPartialAggregationEmitter` logs the
  failure at `WARNING` and returns normally so the processor continues accepting inputs.
  This matches the F-17 `external.time-anchor` failure-mode contract (D50.7) and the F-16
  `consumer.error` halt-asymmetry (D47.2c).

* **D44.9 — restart-replay byte-determinism.** A restart that re-loads the partial from
  RocksDB and re-emits via `AggregationProducerProcessor.recover()` produces a
  byte-identical `AggregationPartial` proto payload to the original emission. The
  determinism is anchored on four fields: `aggregation_id` from
  `PartialState.correlationKey()`; `received_hash` from the just-arrived event's hash on
  the live path or from the lex-sorted last folded input hash
  (`PartialState.foldedInputHashes()`) on the recover path; `waiting_for` derived from the
  declared input order minus already-folded inputs; and `partial_state` from the internal
  `OndeEventCodec`-based on-disk encoding (D44.5 — same codec, two transport layers). The
  guarantee is on the proto payload bytes, NOT on the surrounding `OndeEvent` envelope's
  HLC; verifier downstream-duplicate detection compares the payload, not the envelope HLC,
  matching D44.5's recovery-via-replay model.

The `Builder.partialEmitter(...)` method defaults to `PartialAggregationEmitter.noop()` for
backward compat with pre-09.07.1.3 call sites that don't wire a lifecycle chain. Production
deployments pass `DefaultPartialAggregationEmitter(declaredInputs, runtime::emitLifecycle)`.

**Persistence interfaces in `onde-sdk-java-core` (D47.3).** `ChainHeadStore` and
`ConsumerCheckpointer` interfaces live in core (Apache 2.0) — the cycle-break that mirrors
09.08's `DeduplicationIndex` placement (D44.4). Two implementations of each ship at v0.1.0:
Store-backed (`onde-store`, adapts the existing `cf_heads` and a new `cf_consumer_state` CF)
and embedded (`onde-sdk-java-pro`, RocksDB `OptimisticTransactionDB` per producer/consumer).
Both `ChainHeadStore` implementations persist the full `ChainHead` triple (hash + producerSeq
+ hlc) so `ProducerInvoker`'s `prev.producerSeq() + 1` advance is monotonic across writes
(D47.3 amendment in v3.0.6.1, prompt 09.11.1, closing the 09.11 deviation 5 best-effort-zero
gap). The `cf_heads` CF carries variable-length values: 32 bytes for entries written via the
legacy `CasStore.compareAndSwap(String, EventHash, EventHash)` path used by the native-server
`ProducerContext`, and 48 bytes for entries written via `CasStore.compareAndSwapTriple` used
by `StoreBackedChainHeadStore`. Readers tolerate both layouts; legacy entries surface
`producerSeq=0`/`hlc=0` to the triple reader.

**Discovery (D47.5).** `ReflectiveAnnotationScanner` walks classes at runtime via
`java.lang.reflect`. Spring Boot 3.x apps install the
`io.onde:onde-sdk-java-pro-spring-boot-starter` sibling repository (D47.4 revised /
v3.0.6); the starter ships an `OndeAutoConfiguration` plus an `OndeBeanPostProcessor`
that auto-discovers every annotated bean and registers it through
`OndeAnnotationRegistrar`. Non-Spring apps wire the registrar directly. GraalVM
native-image applications can pre-generate a manifest at compile time via the optional
annotation processor module (D47.5).

### §6.3 Canonical serialisation

`io.onde.protocol.codec.OndeEventCodec` (in `onde-protocol`, transitively pulled in by the
SDK core) provides the wire-format serialisation for `OndeEvent`. It is NOT JSON, NOT CBOR
at the event level, NOT generic protobuf — it is a protobuf-encoded `OndeEventProto`
message, designed to round-trip exactly the canonical preimage bytes from §3.3 (so a
serialised event can be parsed and have its preimage recomputed without loss).

By-reference events (§5.2) carry their `ContentRef` as the canonical protobuf encoding of
`ContentRefMessage`; that encoded message is itself the `payload` bytes that go into the
preimage.

### §6.4 Signature verification of own events

The SDK core also ships the verifier-side primitive needed to verify a producer's own
events (test fixtures, self-audit endpoints). `io.onde.verify.crypto.SignatureVerifier`
lives in `onde-verify` (Apache 2.0, transitive dependency); given a public key, a preimage,
and a signature, it returns `true` iff the signature is valid for the preimage under the key.

The same `SignatureVerifier` is used by the standalone `onde-verify` library (§7) and by
Onde Store internally (per the post-D41 internal/public split).

### §6.5 Hardware-backed signing — Pkcs11EventSigner (D52, v3.0.11)

For deployments that require the producer's private scalar to never leave a tamper-resistant
boundary, the SDK core ships `io.onde.sdk.pkcs11.Pkcs11EventSigner` alongside the software
`EventSigner`. The public surface is intentionally narrow:

```java
public final class Pkcs11EventSigner {
    public static Pkcs11EventSigner forSlot(
        Path libraryPath, int slotId, char[] pin, String keyAlias);
    public static Pkcs11EventSigner forConfig(Pkcs11Config config, char[] pin);

    public byte[] sign(byte[] hashPreimage);
    public PublicKey publicKey();
    public PrivateKey privateKey();   // SunPKCS11 handle — material stays inside the HSM
    public String keyAlias();
    public static String algorithm(); // == EventSigner.algorithm() == "SHA256withECDSA"
}

public record Pkcs11Config(Path libraryPath, int slotId, String keyAlias, String tokenLabel) {}
```

The factory opens (or reuses, via a process-wide cache) a Java `SunPKCS11` JCA provider
configured for the given `(libraryPath, slotId)` tuple, calls `KeyStore.load(null, pin)` on
a `KeyStore` of type `"PKCS11"`, and resolves the private-key handle via
`KeyStore.getKey(keyAlias, null)`. The PIN `char[]` is wiped after `KeyStore.load` returns;
callers SHOULD also wipe their copy. `sign(byte[])` then routes through
`Signature.getInstance("SHA256withECDSA", provider)` exactly as the software signer does, so
the on-the-wire signature bytes are byte-identical (D52.1) and any verifier that holds the
matching public key — Java, Python, Rust, WASM — verifies the signature with no
D52-specific code.

**Wire compatibility (D-CC + D52.1).** This is the load-bearing invariant: the verifier
cannot tell whether a signature was minted by the software or hardware path. The
cross-implementation harness (§7.7) is therefore unchanged for D52; conformance proofs
generated by `Pkcs11EventSigner` pass against the Python verifier and the WASM verifier
without modification.

**Key generation (D52.3).** A companion `Pkcs11KeyGenerator.generate(...)` helper drives the
HSM's on-board ECDSA P-256 key generation via JCA `KeyPairGenerator.getInstance("EC",
provider)` so the private scalar is created inside the token and never crosses the JNI
boundary. The returned JCA `PublicKey` feeds into `KeyFingerprint.fingerprint(...)` exactly
as for software keys.

**Configuration (D52.2).** Customers integrate hardware-backed signing through configuration,
not through code. The Spring Boot starter, the Witness server, the Store server, and the
operator CLI all accept the same shape:

```yaml
identity:
  signing:
    type: pkcs11        # or "software" (default)
    pkcs11:
      library: /usr/lib/libCryptoki2_64.so
      slot: 0
      pin_env: HSM_PIN  # env var holding the user PIN — never inline in YAML
      key_alias: onde-producer-key
```

The PIN is sourced exclusively from an environment variable named in the YAML so secrets
never live in config files. Operators wire the env var via Kubernetes Secrets, systemd
`EnvironmentFile`, or Docker secrets per their orchestrator.

**Cloud HSM compatibility (D52.4).** Validated targets at v0.1.0:

- AWS CloudHSM (PKCS#11 library `libCloudHsmPkcs11.so`)
- Google Cloud HSM (PKCS#11 library plugin)
- Azure Dedicated HSM (PKCS#11 via vendor library)
- SoftHSM2 (development / testing)

On-premises HSMs (Thales / Entrust nShield, Utimaco, Yubico HSM, Marvell LiquidSecurity)
work via vendor PKCS#11 libraries. They are architecturally supported but not validated in
v0.1.0 testing.

**API stability (D52.5).** The public `EventSigner` API (§6.1) is unchanged. Application
code that calls `eventSigner.sign(preimage)` works identically whether the underlying signer
is the software constructor or `Pkcs11EventSigner.forSlot(...)`. The only customer-facing
surface for HSM-backing is YAML configuration and the `onde key gen --pkcs11` /
`onde key info --pkcs11` CLI subcommands.

**Out of scope at v0.1.0 (deferred to v0.2.0):** native macOS/iOS Secure Enclave backing,
TPM 2.0 native backing (non-PKCS#11), YubiKey native (non-PKCS#11), and distributed /
threshold HSM signing. PKCS#11 covers the largest-installed-base path; the deferred backings
add per-platform native code that is out of scope for the launch wave.

Status: shipped in v3.0.11 (D52, prompt 09.16, 2026-05-10).

---

## §7 Onde Verify

Open-source verification for Onde proofs. Library, CLI, and (post-launch) browser-based
verifier — all Apache 2.0, all infrastructure-free, all the trust anchor for the Onde
ecosystem.

### §7.1 Open-source verification library (Apache 2.0)

Maven Central artefact `ma.aryamind.onde:onde-verify`. Repository `onde-verify`. The library
provides the verification primitives:

- `io.onde.verify.chain.ChainVerifier` — re-derives the canonical preimage from event
  fields and confirms the chain hash links match.
- `io.onde.verify.crypto.SignatureVerifier` — ECDSA-P256 signature verification.
- `io.onde.verify.MerkleTree` — Merkle root reconstruction from sibling paths (Ethereum
  ordering convention; per `OWP_SPECIFICATION.md` §5.2).
- `io.onde.verify.OwpVerifier` — top-level orchestrator that takes a `.owp` file and a
  trust anchor (the producer's public key) and produces a verdict.

No server dependencies, no infrastructure, no network calls. The library is sized for
embedding in any application — auditors' tools, downstream consumers, regulatory recipients.

### §7.2 CLI tool

The `onde-verify` repo also ships a CLI: a shaded Java jar that reads `.owp` files from the
command line and prints a verdict. Coordinates: `target/onde-verify-0.1.0-SNAPSHOT-cli.jar`
(local build); `onde-verify-0.1.0-cli.jar` on GitHub Releases post-validation-gate.

```bash
$ java -jar onde-verify-0.1.0-cli.jar --proof your-file.owp
VERIFIED
  producer_key_fingerprint: a3f9c2d... (matches public key)
  events: 47
  range: 2026-01-15T08:21:33Z ... 2026-01-15T09:14:02Z
  integrity: PASS
  ordering: PASS
  authenticity: PASS
  completeness: PASS
```

The exit code is `0` for VERIFIED, non-zero for any failure. A `--json` flag emits machine-
readable verdict JSON for integration into CI or alerting.

### §7.3 WASM verifier (browser-based)

`onde-verify-wasm` (Apache 2.0, separate repo, Cargo not Maven) is a Rust crate compiled to
WebAssembly via `wasm-pack`. Hosted at `verify.aryamind.ma` post-validation-gate (Cloudflare
Pages, gated on `verify.onde.io` domain acquisition).

The WASM verifier is a drag-and-drop static page: drop a `.owp` file onto the page, see a
PASS/FAIL verdict in your browser. No upload, no server, no analytics, no tracking — verifiable
by inspecting your browser's network devtools while you drop a file (per D29 anti-pattern
rules).

The Rust crate vendors `proto/onde_witness_proof.proto` (a copy of the Java side); to prevent
drift, the build step regenerates Rust types via `prost-build` on every `cargo build`. A
future CI job will diff the two `.proto` files and fail on mismatch.

The cross-compatibility test (`onde-verify-wasm/tests/cross_compat.rs`) asserts byte-for-byte
identical PASS/FAIL outcomes against three fixtures:

- `vector_a.owp` — single-leaf full-audit, MUST verify.
- `vector_b_signature_tampered.owp` — signature byte flipped, MUST fail with attribution
  `OndeWitnessProof.proof_signature`.
- `vector_b_payload_tampered.owp` — payload byte flipped without re-framing, MUST fail at
  `header.h` per OWP §7 step 5.

**Verifier roles (v0.1.0 onwards).** The three verifier implementations are NOT
interchangeable substitutes — they have distinct, complementary roles:

- **Java verifier (`onde-verify`) — AUTHORITATIVE.** Maven Central artefact + shaded CLI
  jar + GraalVM native-image binary. Full feature surface: every spec section in §4–§9 has a
  Java implementation. Operators verifying production `.owp` files for legal, audit, or
  forensic purposes use the Java verifier. Full RFC 3161 TimeStampToken cryptographic
  verification (TSA signature + CMS cert chain) is implemented here.
- **Python verifier (`onde-verify-python`) — REFERENCE.** Validation-gate test artefact
  (per §7.6); not a customer-facing product. Hand-rolled CBOR + protobuf decoders force a
  careful reading of the spec; the very fact that two independent implementations agree
  byte-for-byte on the corpus is the core conformance evidence. Full feature surface
  (matches Java).
- **WASM verifier (`onde-verify-wasm`) — DEMO.** Marketing-site drag-and-drop
  demonstration at `verify.aryamind.ma`. Mission: let any prospect or auditor confirm,
  in their browser with no install and no upload, that an `.owp` is cryptographically
  intact on the documented corpus. Scope is intentionally narrower than Java / Python:
  single-segment + multi-segment Native Mode verification, plus the D49 multi-party
  canonical preimage (D-WASM-1) and D50 ExternalTimeAnchor codec layer (D-WASM-2)
  byte-for-byte. **Full RFC 3161 cryptographic verification (TSA signature + CMS cert
  chain) is OUT OF SCOPE for the demo verifier by design** — operators verifying real
  TSA-issued tokens use the Java or Python verifier. The WASM verifier surfaces
  `EXTERNAL_TIME_ANCHOR_INVALID` with a documented reason for real-looking tokens,
  directing the operator to a full verifier.

The cross-impl conformance contract enforces three-way byte-identical PASS/FAIL agreement
on the shared 28-fixture single-segment + multi-segment corpus and on the additional 3
multi-party + 2 anchor cross-impl vectors at
`onde-verify-python/tests/fixtures/multi-party-vectors.json` and `anchor-vectors.json`;
all three implementations agree on the documented `preimage_hex`, `expected_hash`, codec
field values, and placeholder-token `EXTERNAL_TIME_ANCHOR_MALFORMED` verdict (executed on
the WASM side via the Rust integration tests
`onde-verify-wasm/tests/multi_party_vectors.rs` + `anchor_vectors.rs`). Where the WASM
demo's narrower scope produces an `EXTERNAL_TIME_ANCHOR_INVALID` verdict that Java /
Python would resolve to a TSA-signed `VERIFIED`, that divergence is by design and is
documented in the verdict's reason string.

The verifier-roles split, not a deferred-feature debt, governs the WASM demo's narrower
crypto surface. Future customer signal (a prospect demanding full RFC 3161 verification
in-browser without round-tripping to a Java or Python verifier) MAY motivate a v0.1.x
extension that adopts a wasm32-friendly RFC 3161 / CMS Rust crate; absent that signal,
no extension is planned.

### §7.4 Verification result format

The `VerificationResult` proto inside `OndeWitnessProof.verification` carries a per-axis
verdict:

```proto
message VerificationResult {
  VerificationStatus integrity     = 1;
  VerificationStatus ordering      = 2;
  VerificationStatus authenticity  = 3;
  VerificationStatus completeness  = 4;
  string             summary       = 5;
}

enum VerificationStatus { VERIFIED = 0; PARTIAL = 1; FAILED = 2; }
```

`integrity` covers chain-hash and Merkle-root recomputation. `ordering` covers HLC
monotonicity and `intended_after` consistency. `authenticity` covers signature
verification. `completeness` covers content resolution if the verifier was asked to verify
content (§4.3 level 3).

A verifier MAY return `PARTIAL` for axes it could not fully verify (e.g., content
verification when the resolver couldn't reach S3); `FAILED` for any axis it disproved.

**External time-anchor axis (D50.4, v3.0.9).** When the verified chain contains
`ExternalTimeAnchor` lifecycle events, a verifier MUST surface a per-anchor verdict
alongside the chain-level result. The Java reference implementation uses a per-event
attribution string of the form `external_time_anchor_invalid` plus a structured
`AnchorVerificationResult.AttributionCode` (e.g.
`EXTERNAL_TIME_ANCHOR_HASH_MISMATCH`, `EXTERNAL_TIME_ANCHOR_CERT_EXPIRED`,
`EXTERNAL_TIME_ANCHOR_HLC_INCONSISTENT`). A failed anchor invalidates only itself — the
chain-level `integrity` / `authenticity` axes are computed independently and remain `VERIFIED`
for chains whose only failure is a bad anchor. This preserves the OWP §7
deterministic-output guarantee: the binary chain PASS/FAIL is unchanged, and the anchor
result is an additional per-event signal in the same report shape used for per-event
signature verification.

**Evidence-summary output channel (D53.1, v3.1.1).** The structured `VerificationReport`
remains the developer-facing output. v3.1.1 (D53, prompt 09.17) adds a parallel
**evidence-summary** projection of the same verification data, intended for non-developer
audiences (forensic accountants, attorneys, auditors, claim investigators). The summary
carries the full D53.2 content surface (header with file SHA-256 + verdict, chain of
custody with producer fingerprint + HLC range, per-axis cryptographic checks, event
manifest, trust-model statement, verifier metadata footer) and renders to either HTML
(`io.onde.verify.evidence.EvidenceSummaryRenderer`) or PDF
(`EvidenceSummaryPdfRenderer`, OpenHTMLToPDF backend, pure-Java per D53.8). The
`onde-verify` CLI exposes this via `--summary html|pdf|both`; the `verify.aryamind.ma`
browser verifier renders the same HTML inline post-verification (D53.4). See §7.9 for
the layered presentation architecture.

### §7.5 Witness Analysis interpretation

Several optional analysis extensions enrich a `.owp` with derived insights — corroboration
across redundant producers, commitment-timing analysis for contract events, causal-link
assessments. These extensions live INSIDE the signed scope of `OndeWitnessProof` (per D28):

- `ChainProof.causal_links` — repeated `CausalLink`, field 5.
- `ChainProof.corroboration` — `CorroborationAnalysis`, field 6 (added per D28).
- `ContractProof.commitment_timing_analysis` — `CommitmentTimingAnalysis`, field 8 inside
  `ContractProof`.

All three sit inside `OndeWitnessProof` fields 1–8 and are therefore covered by the §5.3
ECDSA signature scope of OWP_SPECIFICATION.md — they cannot be forged independently.

The Java-side aggregator `io.onde.verify.analysis.AnalysisSummary` (record) projects all
three into a single Java view that the CLI surfaces in `--verbose` text and `--json` output.

The **generation** of these analyses (the actual analysers that produce the protos) lives
in Onde Witness — see §8.1.

### §7.6 Cross-implementation: Python reference verifier

`onde-verify-python` is a **validation-gate test artefact**, NOT a customer-facing product.
It exists to keep the spec implementable: if a Python implementation cannot reproduce the
Java verifier's PASS/FAIL outcomes against the shared corpus, the spec is too ambiguous.

At v0.1.0, the Python verifier ships only the dual-mode primitives (`ContentRef` codec,
well-known schema_hash, magic constants — per D38). The full verifier (parsing, chain
verification, signature verification) lands in prompt 09.06.

Customer-facing Python and Go SDKs are post-MVP per §13.5.

### §7.7 Cross-implementation conformance (three-way harness)

Onde ships three independent verifier implementations: the Java verifier (§7.1, §7.2),
the Python reference verifier (§7.6), and the Rust→WASM verifier (§7.3). All three MUST
produce **byte-for-byte identical PASS/FAIL outcomes** on identical `.owp` inputs. This
is the spec's deterministic-output guarantee made executable: divergence between
implementations on any fixture indicates a spec ambiguity that two implementers resolved
differently — treated as a critical bug in this specification or in `OWP_SPECIFICATION.md`,
not as a "fix one verifier" patch.

**Shared fixture corpus.** A single corpus of 28 fixtures (9 valid + 19 tampered) lives
in `onde-verify-python/tests/corpus/{valid,tampered}/` (per D-CC2). Each fixture has a
canonical expected outcome in `corpus/expected.json` keyed by basename, recording the
verdict (`PASS` / `FAIL`), the first-failure step ID (Python-side 16-step granularity,
mapped onto the Java/WASM 6-axis granularity at comparison time per
`tools/run_cross_impl.py`'s `PY_STEP_TO_JAVA_AXIS` table), and the failure attribution
string. The corpus IS the executable form of this spec's verification semantics —
adding a new tampering pattern means adding a fixture, which forces all three verifiers
to handle it identically.

**Three-way agreement (D-CC1).** Three CI jobs assert conformance independently:

1. Java verifier — `onde-verify-python/.github/workflows/cross-impl-harness.yml` runs
   `tools/run_cross_impl.py` (Java CLI vs Python verifier on the same fixtures).
2. Python verifier — same workflow as (1); the harness exercises both sides.
3. WASM verifier — `onde-verify-wasm/.github/workflows/wasm-conformance.yml` runs
   `tests/conformance/conformance.js` (WASM Node.js bundle vs `expected.json` on the
   same fixtures).

If any of the three jobs reds, the corresponding implementation has diverged from the
expected outcome on at least one fixture; the divergence is investigated and resolved
by patching the spec OR the implementation, never by editing `expected.json`.

**Node.js target for WASM (D-CC3).** The WASM verifier runs in CI via `wasm-pack build
--target nodejs`, not a headless browser harness. The compiled `.wasm` artefact is
byte-identical between the `--target web` build deployed to `verify.aryamind.ma` and
the `--target nodejs` build used in CI; only the JavaScript trampolines differ.
Browser-end smoke is a manual release-time check.

**Verifier output shape.** All three implementations emit the same canonical
PASS/FAIL + per-axis-check record (per §7.4). The WASM verifier's `verify_owp(bytes)`
returns the JS-shaped equivalent of the Java verifier's `VerificationReport`; the
Python verifier's `verify(bytes)` returns a `VerificationTrace` whose `verdict` and
`first_failure` fields project onto the same canonical shape. Attribution strings
are normalised at comparison time (lowercase, common-prefix stripping per
`run_cross_impl.py`) to absorb superficial differences (`alg` vs `header.alg`) while
catching genuine divergence.

**Customer-facing trust framing.** The byte-identical guarantee is restated in
customer-facing language at the top of `onde-verify/README.md` per D-CC4. Independent
verification means independent verifier implementations all provably equivalent — a
stronger trust commitment than "the source is open" alone, because it forecloses the
implementation-correctness escape hatch.

See `SPEC_DECISIONS.md` D-CC1 through D-CC4 for the architectural framing.

### §7.8 Non-existence proofs (D51, v3.0.10)

A "proof of non-existence" asserts that NO event in a chain range matches a caller-supplied
predicate — the kind of evidence regulated customers need to back claims like "we never
emitted a PII event for this user" or "no contract trigger fired in this audit period." The
v0.1.0 implementation is **enumeration-based**: the verifier walks the events the caller
supplies, filters to the requested HLC range, and confirms none match the predicate.

**Honest framing.** This is NOT a cryptographic non-membership proof. The guarantee is no
stronger than "the chain the verifier consulted is complete over the range" — i.e. the
events the caller supplied to the prover ARE the producer's actual chain. Cryptographic
non-membership (sparse Merkle tree commitments over the event-type namespace, RSA or
bilinear-pairing accumulators with witnesses) is **out of scope for v0.1.0** and deferred to
v0.2.0 (D51.1). The v0.1.0 surface is correct under the standard model that applies to every
other claim in this spec built on `ProofSubject.event_count` (the `.owp` envelope tells you
how many events fall in the range; the prover trusts that count).

**Predicate language (D51.2).** Five primitives plus And/Or composition. Each primitive
operates on a single field of the in-memory `OndeEvent` record; no primitive performs
external resolution (no schema-namespace lookup, no payload-codec dispatch, no content
resolver). The Java surface lives in `io.onde.verify.nonexistence.NonExistencePredicate`:

- `SchemaHashMatches(byte[])` — matches when `event.schemaHash` equals the 32-byte target
  byte-for-byte. The CLI accepts both `eventType=<hex>` and `schemaHash=<hex>` as aliases
  (D51.2: at the on-event level the type is a hash, not a string).
- `IntendedAfterContains(byte[])` — matches when any entry in `event.intendedAfter` equals
  the supplied 32-byte event hash (causal-link query).
- `SignedBy(byte[])` — matches when the supplied 32-byte producer fingerprint equals the
  event's primary `producerKeyFingerprint` OR appears in `additionalSigners` (D49 multi-
  party events).
- `PayloadContainsPattern(byte[])` — matches when `event.payload` contains the supplied
  byte sequence as a contiguous subsequence. No regex, no UTF-8 decoding, no JSON parsing —
  the verifier does not have a payload-codec map. Customers needing pattern matching inside
  structured payloads encode the pattern in the same wire form as the payload (e.g. for
  protobuf payloads, encode the search field with the same tag and pass the bytes).
- `And(List<NonExistencePredicate>)` / `Or(List<NonExistencePredicate>)` — boolean
  composition. No NOT primitive — the proof's PASS/FAIL semantics already encodes negation;
  double negation would be confusing.

**Prover API (D51.3).** `io.onde.verify.nonexistence.NonExistenceProver.prove(Path owpFile,
Iterable<OndeEvent> events, long startHlc, long endHlc, NonExistencePredicate predicate)`
returns a `NonExistenceProof` record. The caller supplies the events explicitly because the
`.owp` envelope itself does not carry per-event payloads (it carries Merkle anchors only,
per §4) — the events live in the producer's own event log or in any source the caller
trusts.

**Verification semantics (D51.4).** A non-existence proof is VALID iff:

1. The supplied `.owp` file verifies normally under §7's pipeline (chain integrity,
   signatures, anchor — call `OwpVerifier.verify` separately first).
2. The HLC range `[startHlc, endHlc]` is **fully covered** by the `.owp`'s subject window
   (`subject.from_hlc <= startHlc` AND `endHlc <= subject.to_hlc`). Out-of-range queries
   throw `IllegalArgumentException` rather than returning a false-positive PASS — this
   prevents the silent-zero-events trap that is the most insidious failure mode of
   enumeration-based non-existence.
3. No event whose HLC falls within `[startHlc, endHlc]` matches the predicate.

PASS / FAIL is inverted from the conventional sense: `nonExistenceHolds() == true` (PASS)
means no matching event was found; `predicateMatched == true` (FAIL) means a matching event
WAS found and `matchingEventHash` carries the offending event's 32-byte hash so the caller
can investigate.

**CLI surface (D51.5).** `onde non-existence verify` (in the proprietary `onde-cli`):

```bash
onde non-existence verify \
    --proof claim_period.owp \
    --events events_dir/ \
    --range 100..200 \
    --predicate "schemaHash=abc...123 AND signedBy=def...456"
```

`--events` is a directory of binary `OndeEvent` records (one event per file, decoded by
`OndeEventCodec.decodeAuto`, loaded in filename-sorted order). The predicate DSL is a tiny
`key=<hex>` atoms-joined-by-`AND`/`OR` grammar; AND binds tighter than OR; no parentheses,
no NOT. The full grammar is in the command's `--help` and in `SPEC_DECISIONS.md` D51.5.
Output: `PASS (no matching event in N examined)` or `FAIL matching event 0x<hash>`. Exit
codes 0 / 1 / 2 (input error).

See `SPEC_DECISIONS.md` D51.1 through D51.5 for the architectural framing and the
explicitly-out-of-scope items (cryptographic non-membership, cross-file enumeration, regex
predicates).

### §7.9 Evidence summary presentation (D53, v3.1.1)

**Numbering note.** §7.6, §7.7, §7.8 were already taken by Python reference verifier,
cross-implementation conformance harness, and non-existence proofs respectively. The
evidence-summary section is added at §7.9 to avoid renumbering existing cross-references.
A future major-version edit may renumber §7 monotonically.

The verification-result format described in §7.4 (`VerificationReport`) is the canonical
developer-facing output of the verifier. v3.1.1 (D53, prompt 09.17) adds a parallel
**evidence-summary** projection for non-developer audiences — forensic accountants,
attorneys, claim investigators, internal-audit teams — for whom raw cryptographic
verdicts and field-attribution strings are insufficient artefacts. This is the layered
presentation architecture introduced in D53.1: the same verification data, two output
shapes; the developer surface stays unchanged.

**Content surface (D53.2).** Six sections, ordered for a forensic-grade chain-of-custody
narrative:

1. **Header** — file analyzed (filename + SHA-256 of file bytes), generation timestamp
   (ISO-8601 UTC), verifier identity, prominent verdict banner (VERIFIED / FAILED with
   detail line).
2. **Chain of custody** — producer key fingerprint (full hex + 8-char short prefix),
   producer identifier, log identifier, events covered, HLC range with UTC bounds.
3. **Cryptographic verification** — per-axis PASS / FAIL / SKIP table; on FAIL, the
   first-failure attribution surface (check name + attribution unit) is rendered in a
   bordered box.
4. **Event manifest** — one row per anchor: index, anchor SHA-256 (grouped 4-byte
   notation), inclusion-path summary ("genesis anchor" / "full-audit (no inclusion proof
   required)" / "<N>-byte inclusion path").
5. **Verification trust model** — a fixed-text statement explaining that the summary is
   reproducible by anyone with the source `.owp` file via the open `onde-verify` CLI or
   the browser verifier. Includes both repository and verifier-site URLs.
6. **Verifier metadata footer** — verifier version, cryptographic suite identifier
   (ECDSA-P256-SHA256), `OWP_SPEC` patch version, this technical-spec patch version.

**Visual discipline (D53.3).** The summary is evidence-grade, not product-UI. Serif body
typography (Georgia / Times New Roman), conservative palette (status-only colour;
verdict banners use only border + text colour, no fill), 4-byte-grouped hex
notation for hashes (`0123abcd 4567ef89 ...`), tabular data in real `<table>` elements,
no decorative gradients / shadows / rounded corners, page-breaks at section boundaries
for predictable PDF pagination. The summary intentionally LOOKS like a forensic document
because that's what it is — buyers will evaluate `.owp` artefacts based on the
presentation layer's tone.

**Renderers.** `EvidenceSummaryRenderer` produces XHTML with inline CSS — no external
assets, no JavaScript, no internet dependency. `EvidenceSummaryPdfRenderer` (D53.8) feeds
the same XHTML through `com.openhtmltopdf:openhtmltopdf-pdfbox` so the two outputs are
content-identical — one source of truth for both formats.

**Surfaces.**

- **CLI** — `onde-verify --summary html|pdf|both --summary-out <path>` opt-in; default
  behaviour (`--summary=none`) is byte-for-byte unchanged from pre-09.17 callers. The
  summary is emitted alongside, not in place of, the existing text/JSON output.
- **Browser** — `verify.aryamind.ma` (D53.4) renders the same HTML inline post-
  verification, with a "Download PDF" button wired to `window.print()` (the `@media
  print` stylesheet hides the drop-zone and action bar so only the evidence panel
  reaches the PDF). A "Copy Summary URL" button is rendered disabled in v0.1.0 with a
  tooltip explaining the v0.2.0 deferral (server-side permalink store is operational
  scope outside the static-site verifier).
- **Multi-file bundling** — `onde evidence-package` (D53.5, proprietary `onde-cli`)
  produces a flat ZIP archive with `manifest.json`, `chain_of_custody.txt`,
  `evidence_summary.{html,pdf}` (combined across all bundled proofs),
  `verify_instructions.md`, original `proofs/<basename>.owp` files unchanged, optional
  `public_keys/<fingerprint>.pem` extracted producer keys, and an optional
  `manifest.sig` ECDSA-P256 signature of the manifest (D53.6 — software key via
  `--custodian-signing-key`, or hardware key via `--pkcs11-*` wired through D52's
  `Pkcs11EventSigner`). The ZIP layout is deliberately not a custom container so any
  operator can extract `proofs/*.owp` and re-verify with the open verifier.

**License boundary (D53.7).** The single-file evidence summary (`EvidenceSummary` record
+ HTML/PDF renderers + the `--summary` CLI flag + the browser site upgrade) lives in the
**open** layer (Apache 2.0) because anyone should be able to produce that output from a
`.owp` file. Multi-file bundling with chain-of-custody metadata, custodian signing, and
HSM-backed signing keys lives in the **proprietary** `onde-cli` because it is operational
work that benefits commercial customers (forensic accounting firms, internal audit teams).

Status: shipped in v3.1.1 (D53, prompt 09.17, 2026-05-09).

---

## §8 Onde Witness (proprietary, commercial)

### §8.1 Architecture

Onde Witness is a proof-generation service. It reads events from external sources (Kafka
today; CDC, S3 polling, webhooks post-MVP) and produces `.owp` proof files in customer-
owned storage. Repository `onde-witness`. Coordinates `io.onde:witness-server` (private
channel only — never Maven Central).

The repository is multi-module per D31:

- `witness-core` — adapter-agnostic. Defines `EventSource` (input SPI), `ProofWriter`
  (output SPI), `ProofPipeline` that ties them together. Includes `FilesystemProofWriter`
  as the default no-dependencies output.
- `witness-sink-s3` — S3 / S3-compatible output destination. AWS SDK dependency, isolated.
- `witness-server` — deployable service. Wires `EventSource` + `ProofWriter` via the
  configured YAML; uses `ServiceLoader` for runtime SPI discovery.
- `witness-cli` — picocli wrapper for manual invocation.

**Per-adapter Docker images.** Per D25 + D31, Onde Witness ships as `aryamind/onde-witness:
{version}-{adapter-flavor}` images. v0.1.0 ships only the `kafka` flavour. Adapter selection
is build-time; output destination is runtime-selected via the YAML config. **No public
Docker Hub** (`STRATEGY_DECISIONS.md` §S10) — images deliver via private container
registry or signed `docker save` tarballs.

#### Witness Analysis generation

Witness instances generate the analysis extensions described in §7.5. The analyzers live in
`onde-store/internal/witness/analysis` (now under the post-D41 internal package since the
analyzer is a Witness implementation detail, not a customer API):

- `CausalLinkAssessor` — derives `CausalLink` entries from `intended_after` graphs.
- `CorroborationComputer` — computes `CorroborationAnalysis` field 6 in `ChainProof` for
  redundant-producer setups.
- `CommitmentTimingAnalyzer` — computes `CommitmentTimingAnalysis` for contract events.

Each analyzer's output is folded back into the `OndeWitnessProof` protobuf body BEFORE the
proof signature is computed, so the analyses are inside the signed scope and cannot be
forged independently. The Java-side aggregator `AnalysisSummary` (§7.5) projects the
generated fields into a verifier-side view.

### §8.2 Configuration schema

The complete reference for every field accepted by the Witness server is at
`onde-witness/docs/configuration.md`. The high-level structure:

- **Identity** — node ID, signing key path, key passphrase env var (passphrase-protected
  signing keys are post-MVP per finding PO.01).
- **Input** — adapter-specific config (Kafka bootstrap servers, topic name, consumer group
  id, etc.).
- **Output** — destination type (filesystem | s3 | …) plus type-specific config.
- **Rotation** — time / size / manual rotation policy.

Three reference YAML configs ship in `onde-witness/docs/`:

- `local-dev.yaml` — filesystem output, demo Kafka.
- `production-eu.yaml` — S3 output, production Kafka.
- `sales-demo.yaml` — the 60-second demo configuration.

### §8.3 Use case: existing-Kafka audit trail wedge

Witness is designed for prospects with existing Kafka who need cryptographic verifiability
without replacing event infrastructure. Application code remains unchanged; Witness sits
next to Kafka and reads only.

The pilot motion (`STRATEGY_DECISIONS.md` §S12, the "Witness wedge"): a customer brings one
Kafka topic, Witness produces signed `.owp` files in the customer's S3 bucket, the customer's
auditor verifies them with the open-source `onde-verify` CLI. Pilot pricing €15-30K for a
1-week, 1-Kafka-topic engagement; conversion €30-100K/year.

### §8.4 Operational guarantees and SLAs

Operational guarantees are documented in customer engagement letters per pilot. The general
posture:

- **Throughput**: bounded by source Kafka throughput; Witness is designed not to be the
  bottleneck for typical Kafka deployments (10K-100K events/sec).
- **Durability**: `.owp` files are atomically written to the configured output sink (fsync
  before rename). For S3, durability is the underlying S3 bucket's durability.
- **Latency**: per-event signing latency is negligible (~1ms ECDSA); rotation latency
  bounds the freshness of newly-produced `.owp` files (typical: minutes).
- **Availability**: per-instance availability commitments are pilot-specific; the recommended
  topology is one Witness instance per Kafka topic with a hot standby.

---

## §9 Onde Store (proprietary, commercial)

### §9.1 Architecture

Onde Store is the Native Mode deployment: applications integrate via the Onde SDK and write
events directly to Store. Events are chain-hashed, signed, replicated, and queryable.
Repository `onde-store`; coordinates `io.onde:store-server` (private channel only).

#### Two-plane architecture

Store has two distinct planes with different authorities and failure consequences (per the
v2.3 §T2 framing, retained):

- **Data plane** — Chronicle Queue, CAS, hash chain, SYNC replication, fsync, DEGRADED
  tracking, read cache. Authority: the producer. Writes go to local disk; no external
  authority on the write path.
- **Control plane** — etcd (producer registration, placement, lease), Phi Accrual (failure
  detection), Fenced Handover Protocol (migration), Primary self-check (fencing). Authority:
  etcd. It coordinates infrastructure state — never data.

The fundamental rule: **the data plane never waits for the control plane on the write path**.
If etcd is down, existing producers write and replicate normally; only new joins and ring
changes are affected.

#### State machines

Each producer has an independent state machine: ACTIVE / DEGRADED / WRITE_BLOCKED /
MIGRATING / SUSPENDED / DECOMMISSIONED. Each node has its own state machine: PRIMARY /
BACKUP / MIGRATING_SOURCE / MIGRATING_TARGET / READ_ONLY_TTL. Producer state machines and
node state machines are independent — a node in MIGRATING_SOURCE can simultaneously host
producers in ACTIVE, DEGRADED, and SUSPENDED states.

#### Write path

The producer-owned write path: Chronicle Queue (memory-mapped, lock-free, sub-microsecond)
for the append-only segment store; local CAS (RocksDB-backed) for index state. The active
segment is mmap-backed; closed segments are sealed and indexed by their final hash.

`@OndeProducer` SDK contract (annotation in `onde-sdk-java-core`; runtime in
`onde-sdk-java-pro` — post-MVP placeholder) writes through the producer's local segment
manager and the CAS for the chain head. Every write triggers SYNC replication to the active
backup set per §T6.X (active-set composition).

DEGRADED tracking is explicit: when a backup is unreachable but within grace period (default
10s), writes continue but are flagged DEGRADED. After grace expires, writes block with
`WriteUnavailableException` until the backup reconnects or the operator promotes a
replacement. There is **no silent data loss** — every event's durability state is observable.

#### Replication: SYNC intra-region with active set

Multi-backup active replication (T6.X): the primary's "active set" is the set of backups
currently included in the durability commitment. Adding or removing a backup is a CAS
operation in etcd, gated by the predecessor pin (`BackupPromoter.expectedPredecessor`). All
backups in the active set MUST acknowledge a write before the primary returns ack.

Operational guards (T6.Y, all PUBLIC API per the post-D41 classification):
`DiskSpaceGuard` (writes blocked at 99% disk), `NodeHealthState` (per-node FAIL/OK),
`PrimarySelfCheck` (writes refused if not the etcd-recognised primary). These are explicit
public types so customers can wire dashboards and alerts to them.

#### Public API surface

Per D6 / D41 (PO.03), the public API is `io.onde.store.*` excluding `io.onde.store.internal.*`.
42 PUBLIC API types; 52 INTERNAL implementation types. The full classification is in
`onde-store/docs/api-classification-FINAL.md`.

Three narrow interfaces keep public method signatures clean of internal types:

- `io.onde.store.segment.SegmentDirectory` — read-only view returned from
  `ProducerContext.segments()`.
- `io.onde.store.replication.MultiBackupStatus` — read-only view returned from
  `OndeNodeServer.multiBackup()`.
- `io.onde.store.codec.OndeEventProtoCodec` — wire-encoding utility for `OndeEvent`,
  callable from public types without crossing into internal packages.

#### Embedded query API (D45 / 09.09)

Native Mode ships an embedded query index at v0.1.0: `io.onde.store.query.QueryBuilder`
(fluent filter builder) returns `io.onde.store.query.QueryResult` (immutable list of
primary-event hashes plus a `QueryFilter` discriminator). Three filter primitives ship at
v0.1.0, each backed by a RocksDB column family (D45.1):

- `eventType(String)` + `fromHlc/toHlc(long)` — backed by `cf_type_time`.
- `schemaHash(byte[32])` + `fromHlc/toHlc(long)` — backed by `cf_schema`.
- `fromSeq/toSeq(long)` — backed by `cf_seq`.

The index is a per-producer RocksDB sidecar in `<data-dir>/<producer>/index/`. Index
entries are themselves Onde events on a reserved `index/{producer_id}` chain (D45.2), so
the index is reproducible from chain replay (D45.5) when RocksDB state is missing or
corrupted. Index writes are synchronous with primary chain appends (D45.6 LOCKED).
Implementation under `io.onde.store.internal.index.*` (`IndexManager`, `RocksDbIndex`)
per D45.7.

The builder API is **additive-extensible** (D45.4): future v0.2.0+ filter methods (e.g.
`producerKeyFingerprint`, `correlationId`, `payloadHash`) will land as new builder methods
+ new column families, never as breaking changes to existing callers. v0.1.0 enforces
mutually-exclusive filter primitives — a single `QueryBuilder` execute combines exactly
one of `{eventType+time, schemaHash+time, seq range}`. `onde query` CLI exposes the same
filters offline against a producer's RocksDB index (single-process invariant; producer
must be offline).

#### Node-to-node mTLS (D46 / 09.10)

Cluster gRPC traffic is mutually authenticated via self-signed ECDSA P-256 X.509 certs
(D46.1). Each node persists its cert + private key under `{dataDir}/keys/` and a chain-
backed node-trust log under `{dataDir}/node-trust/log.dat` (D46.3). The trust log is an
Onde chain — every event (`NodeTrustEstablished`, `NodeCertRotated`, `NodeTrustRevoked`)
is hash-linked and signed, so tampering with any entry breaks the chain.

`TrustEstablishmentPolicy` is a **PUBLIC strategy interface** (D46.2). v0.1.0 ships one
default implementation, `TrustOnFirstConnectPolicy` (TOFC, internal), gated by the
operator-controlled `clusterJoinAllowed` flag on `TlsConfig`. Customers with internal
PKI plug in their own implementations (e.g. `InternalCAPolicy`,
`PreSharedFingerprintsPolicy`) via `TlsConfig.Builder.trustPolicy(...)` without
re-architecting the trust-store substrate. The framework owns the chain-write side-effect
when a policy returns `TRUST_AND_RECORD`; implementations only decide.

Cert expiry is auto-revoke per D46.6: peer certs presented past `notAfter` are refused at
the handshake AND emit `node.trust-revoked(reason="expired")` for previously-trusted certs
so customers running clusters past 1-year cert validity don't get unexplained connection
failures. Explicit revocation (`onde trust revoke-node ... --confirm`) writes
`reason="compromise"`. Cert rotation (`onde rotate-node-key`) writes `node.cert-rotated`
with operator-controlled retire TTL (default 7 days). The chain IS the revocation list —
no CRL, no OCSP.

`OndeNodeServer.start()` no longer throws on `tlsEnabled=true` (D46.8). When enabled, it
loads or generates the cert, opens the trust log, builds Netty `SslContext` via
`MtlsHandshake`, and configures the gRPC server with mTLS + ALPN/HTTP2. When disabled,
plaintext gRPC is used with a stderr warning. CLI commands `onde rotate-node-key`,
`onde trust list-nodes`, `onde trust revoke-node`, `onde cluster join` operate offline
against a node's data directory.

Customer code MUST NOT import from `io.onde.store.internal.*`. The internal classes are
public Java types (the `internal` is a *naming convention*, not a Java-language restriction)
but the spec forbids importing them; they may change in any release without notice. A future
prompt may wire `ArchUnit` / `jdeps` enforcement to fail builds on such imports.

### §9.2 Causal ordering enforcement

`intended_after` is the protocol-level primitive for causal ordering: an event's
`intended_after` field lists the predecessor event hashes the consumer must process before
this event. The Java reorder buffer (`io.onde.sdk.pro.consumer.ReorderBuffer` interface +
`CaffeineReorderBuffer` default impl per D44.2) holds events until their `intended_after`
predecessors arrive, releases them in causal order, and routes TTL-expired events through
the configured `BufferEvictionPolicy` — default `AnomalyEmittingEvictionPolicy` emits an
`anomaly.predecessor_missing` event AND delivers the original event (D44.2 anti-pattern:
silent drop on TTL is data loss). 30-second TTL default per §9.6.

The reorder buffer ships in `onde-sdk-java-pro` (D44 / v3.0.2). All three ordering modes
ship at v0.1.0 per v2.3 §T10:

1. **Chain order** (`Ordering.CHAIN`, default) — events delivered in the producer's chain
   order. The framework guarantees that within one producer, the consumer sees events in
   `parent_hash`-linked order. Bypasses the reorder buffer.
2. **Causal order** (`Ordering.CAUSAL`) — events delivered respecting `intended_after`
   predecessors, possibly across producers. Routed through `ReorderBuffer`.
3. **Aggregation order** (`Ordering.AGGREGATION`) — events grouped by
   `@OndeAggregationProducer` key and delivered exactly-once per group. Shares the
   multi-input join machinery from D44.6.

### §9.3 Lineage and aggregation guarantees

What ships at v0.1.0:

- The protocol substrate: `intended_after` on every event, `CompoundEvent` for atomic
  multi-output per §3.7, schema-bound lineage via `schema_hash`, lifecycle events for
  schema migration / key rotation / producer registration / aggregation partials per D44.5.
- The annotation contract: `@OndeAggregationProducer` and `@OndeConsumer` ship in
  `onde-sdk-java-core` (Apache 2.0).
- The `Ordering` enum (`CHAIN`, `CAUSAL`, `AGGREGATION`) ships in `onde-sdk-java-core` per
  D44.7.
- `ReorderBuffer` runtime that interprets `intended_after` for consumers — interface plus
  `CaffeineReorderBuffer` default impl in `onde-sdk-java-pro` (D44.2).
- `AggregationProducerProcessor` runtime that interprets `@OndeAggregationProducer` in
  `onde-sdk-java-pro`, with auto-injected `intended_after` and deterministic idempotency
  tokens via `IdempotencyTokenDeriver` (D44.3 / D44.6).
- Exactly-once aggregation guarantee via `DeduplicationIndex` (D44.4) — interface in
  `onde-sdk-java-core`, two implementations in v0.1.0:
  `StoreBackedDeduplicationIndex` (RocksDB cf_dedup, when connected to Onde Store) and
  `EmbeddedDeduplicationIndex` (standalone embedded RocksDB, SDK-only deployments).

What's deferred to post-MVP (§13):

- T13 CRDT gossip layer for cross-region aggregation coordination.
- Cross-chain aggregation (Onde Connect territory — §13.1).
- External Mode multi-segment proofs in Onde Witness (D43.9).

### §9.4 Migration: provable, continuous, self-documenting

Producer migration moves the authoritative chain from one Store node (or cluster) to
another without breaking the chain or losing events. Three migration types:

- **Single-shard transfer** — `producer P` moves from node A to node B. Source freezes
  writes, drains in-flight, transfers the chain, target verifies, control flips.
- **Producer split** — `producer P` becomes `P1` + `P2`, each owning a subset of writes.
  Each successor records `producer.split-from(P)` in its lifecycle chain.
- **Genesis-from-legacy** — a new producer continues from a non-Onde predecessor by
  recording `producer.genesis-from-legacy(predecessor_hash)`.

The successor chain is never broken: the predecessor's chain is sealed and immutable;
verifiers traversing the chain follow `--follow-predecessors` to see the full lineage. The
fenced handover protocol (T6.X.4 reconfiguration) uses a CAS-in-etcd serialisation to
prevent split-brain during the flip.

Java implementation:

- `io.onde.store.migration.MigrationFreeze` (PUBLIC) — passed to
  `OndeNodeServiceImpl.freezeAndDrain()` to initiate freeze.
- `io.onde.store.migration.MigrationFreezeException`, `MigrationState` (PUBLIC).
- `io.onde.store.internal.migration.MigrationOrchestrator`, `MigrationStateMachine`
  (INTERNAL — constructed only by `OndeMigrationServiceImpl`).
- gRPC `Migrate` and `Transfer` RPCs in `migration.proto`.

Operator interface: `onde migrate --producer=P --to=node-B` via the `onde-cli`.

### §9.5 Use case: greenfield ordering/lineage wedge

Store is for prospects building greenfield infrastructure who want a verifiable event store
as their primary event infrastructure. Applications integrate via the Onde SDK; events are
chain-hashed, signed, replicated.

The pilot motion (`STRATEGY_DECISIONS.md` §S12, the "Store wedge"): a customer brings one
greenfield producer requirement, Onde delivers a 3-node Store cluster integrated with their
producer code via SDK. Pilot pricing €50-100K; conversion €100K+/year.

Witness CLI subcommand (`onde witness --log=L --from=hlc1 --to=hlc2 --output=proof.owp`)
produces verifiable `.owp` files for arbitrary time ranges from the Store chain — this is
the "Store + Witness CLI" Tier 2 deployment.

### §9.6 Operational guarantees and SLAs

Reference deployment (per v2.3 §T34, retained):

- **3-node cluster** per producer group (1 primary + 2 backups; or 1 + 1 for simple HA).
  All backups in the active set must ack for REGIONAL durability per invariant I-3N-1.
- **Per-node spec**: 8 vCPU, 32 GB RAM, 2 TB NVMe SSD.
- **etcd cluster**: 3 nodes (raft quorum), 4 vCPU / 8 GB RAM / 100 GB SSD per node, separate
  availability zones.
- **Single region** at v0.1.0. Multi-region replication is post-MVP per §13.3.

Operational defaults (per `docs/operations.md`):

| Parameter | Default | When to change |
|---|---|---|
| Fsync mode | `FSYNC_PER_BATCH` | `FSYNC_PER_WRITE` for financial writes where zero loss is non-negotiable |
| Grace period | 10 seconds | Increase to 30s in environments with occasional network jitter |
| Snapshot frequency | Daily at 02:00 local | More frequent for very high write volume producers |
| Retention minimum | P30D | P365D for regulated industries with annual audit requirements |
| Reorder buffer TTL | 30 seconds (post-MVP runtime) | Increase for workflows with known slow upstream producers |
| Read cache size | 2048 MB per node | Increase for audit-heavy replay workloads |
| Phi Accrual threshold | 8.0 | Lower = faster detection, higher false-positive rate |
| Auto-shard threshold | 500 writes/sec per producer | Lower for producers where ordering matters more than throughput |

Day-One technical checklist (operational items omitted per scope decisions):

- Generate node keypairs (`onde start` does this on first run).
- Configure etcd cluster (3-node raft, separate availability zones).
- Register first producer (`onde lifecycle register`).
- Verify cluster health before first write (`onde status` reports active set + Phi values).

Customer-facing operational documentation (deployment, monitoring, runbook, observability)
lives in `onde-store/docs/`.

---

## §10 Distribution model

### §10.1 Open layer: Maven Central + public GitHub + GitHub Releases

Open-layer artefacts publish to three channels (`STRATEGY_DECISIONS.md` §S8):

- **Maven Central** as `ma.aryamind.onde:*` — `onde-protocol`, `onde-verify`,
  `onde-sdk-java-core`. Available post-validation-gate (§S11).
- **GitHub Releases** for any standalone binary — `onde-verify-{version}-cli.jar` shaded
  into a single file, published to the `onde-verify` repo's Releases page.
- **Static site hosting** at `verify.aryamind.ma` (Cloudflare Pages) for the WASM verifier.

All open-layer artefacts are GPG-signed (§10.4).

### §10.2 Commercial layer: private direct delivery only

Commercial-layer artefacts ship via **private direct delivery** to paying customers under
contract (`STRATEGY_DECISIONS.md` §S9):

- Private container registry (per-customer or per-tenancy), OR
- Signed `docker save` tar archives delivered out-of-band.

Both produce the same image content; the channel difference is operational. Both carry a
detached GPG signature using the same release key (§10.4).

The public GitHub repos for commercial modules exist for SCM linkage from the commercial
license agreement, NOT as a self-service download channel.

#### §10.2.1 Operator tooling (onde-cli) delivery

The proprietary `onde-cli` jar reaches operators through three distribution channels per
D55 (closes M2):

1. **Embedded in container images.** `onde-cli` ships at `/opt/onde/bin/onde-cli.jar`
   inside the `witness-server` and `store-server` container images. Operators invoke via
   `kubectl exec` or `docker exec`. This is the canonical path for cluster operators who
   already have shell access.

2. **Standalone signed jar in delivery package.** Customer delivery packages include
   `cli/onde-cli-{version}.jar` plus its detached PGP signature
   `cli/onde-cli-{version}.jar.asc`. Suitable for audit workstations, multi-region or
   multi-cluster operators, jump / bastion hosts, and air-gapped environments where shell
   access to the running container is intentionally restricted.

3. **Customer-internal Maven repository.** Customers operating their own Maven
   infrastructure (Nexus, Artifactory, GitHub Packages with authentication) MAY publish
   `onde-cli` internally from artefacts shipped in the delivery package. Aryamind does not
   manage this; it is customer infrastructure.

Customers SHOULD verify standalone jars (Channel 2) via GPG signature before use. The
signing key fingerprint is the Aryamind release key recorded in §10.4 and additionally
documented in `SIGNING_KEY.txt` at the root of each delivery package. Per D55.3, GPG
verification is treated as a documented prerequisite for `onde-cli` rather than an aside:
customers running anti-fraud evidence infrastructure should verify their tooling integrity
on every install.

D55.2 records the recommended channel per customer profile (single-cluster Witness ⇒
Channel 1; multi-cluster, audit workstation, forensic laptop, air-gapped ⇒ Channel 2;
established internal Maven ⇒ Channel 3). Channels 1 and 2 are the canonical v0.1.0
delivery paths; Channel 3 is documented for completeness.

### §10.3 Explicit non-distribution

Three rules locked in `STRATEGY_DECISIONS.md` §S10:

- **No public Docker Hub at any tier.** Neither open nor commercial Onde modules are
  published to `hub.docker.com`. The WASM verifier site is the public verifier delivery
  channel; the standalone Java verifier publishes to Maven Central + GitHub Releases.
- **No Maven Central for commercial modules.** The proprietary `io.onde:store-server`,
  `io.onde:onde-cli`, `io.onde:onde-sdk-java-pro`,
  `io.onde:onde-sdk-java-pro-spring-boot-starter`, `io.onde:witness-server`, and
  `io.onde.adapters:adapters-*` artefacts are NOT published to Maven Central. The
  `io.onde:onde-cli` artefact specifically reaches operators via the channels documented
  in §10.2.1 (container-embedded, standalone signed jar, or customer-internal Maven) — the
  same "no Maven Central for proprietary artefacts" rule that governs `store-server`,
  `witness-server`, and `onde-sdk-java-pro` applies uniformly.
- **No public-tier free download of commercial modules.** The commercial repos exist on
  GitHub for SCM, audit, and reference under NDA — never as a binary delivery channel.

### §10.4 GPG signing key fingerprint

The Aryamind release key fingerprint is **`4E31F70388F04EA8`**. The full public key is
published in `onde-protocol/docs/release-gpg-key.md`. Customers verify downloaded artefacts:

```bash
$ gpg --verify onde-verify-0.1.0-cli.jar.asc onde-verify-0.1.0-cli.jar
gpg: Signature made <DATE>
gpg: using EDDSA key 4E31F70388F04EA8
gpg: Good signature from "Aryamind Releases <releases@aryamind.ma>"
```

The same key signs Maven Central artefacts (Sonatype enforces GPG signing) and the detached
signatures shipping with private container registry images / signed tarballs.

---

## §11 Versioning and stability

### §11.1 Semantic versioning policy

Onde follows Semantic Versioning 2.0. The full policy is at `docs/VERSIONING.md`. Headlines:

- **MAJOR** — incompatible API changes.
- **MINOR** — new functionality, backward-compatible.
- **PATCH** — backward-compatible bug fixes.

Every Onde module is currently in pre-1.0 (`0.x.y`). Per semver, pre-1.0 allows breaking
changes between minor versions, but Onde minimises breaking changes even in pre-1.0:
breaking changes are flagged in release notes, deprecated in a prior minor version where
possible, and customers in production pilots receive advance written notice via direct
delivery channels before any breaking change ships.

### §11.2 Public API stability commitments per module

| Module | Public API definition |
|---|---|
| `onde-protocol` | Every public type in `io.onde.protocol.*`. |
| `onde-verify` | Every public type in `io.onde.verify.*`. |
| `onde-sdk-java-core` | Every public type in `io.onde.sdk.*` excluding `io.onde.sdk.pro.*`. |
| `onde-store` | Every public type in `io.onde.store.*` excluding `io.onde.store.internal.*` (per D41 / `api-classification-FINAL.md`). |
| `onde-witness` | The YAML configuration schema + the `.owp` output file format. |

The `1.0.0` release commits to:

- Public API stability — no breaking changes within a major version.
- Long-term support window — duration decided per-module before `1.0.0` ships.
- Minimum 6 months notice before any major version bump.

### §11.3 Spec compatibility (v3.0+ verifiers must accept v3.0+ .owp files)

Per `STRATEGY_DECISIONS.md` §S18:

- Verifiers conformant with v3.0 accept all `.owp` files produced by any v2.3, v2.4, or
  v3.0 writer (the wire format is unchanged across these revisions).
- Future minor spec revisions (v3.x.y) MAY add fields to the `OndeWitnessProof` proto using
  protobuf compatibility rules; existing verifiers continue to read such files.
- A future major spec revision (v4.0) MAY introduce a backward-incompatible wire format,
  but the strong preference is to keep the wire format backward-compatible across major
  revisions to protect long-term verifiability of archived proofs.

`.owp` files produced before the v1 spec freeze (any pre-launch experiments) carry no
compatibility commitment and are NOT customer-shippable.

---

## §12 Compatibility and interop

### §12.1 Cross-version compatibility

The `version` field in `OndeWitnessProof` (uint32) carries the major spec version a `.owp`
was produced under. Verifiers read this field and:

- Accept files where the version is ≤ the verifier's known major.
- Reject files where the version exceeds the verifier's known major (the verifier doesn't
  know the wire format extensions added in a later major).

For minor-version-added fields, protobuf's unknown-field handling means existing verifiers
read such files but ignore the new fields. The `summary` field in `VerificationResult` MAY
indicate "ignored unknown fields" for transparency.

### §12.2 Cross-language compatibility

A Python or Go implementation that conforms to §3.3 (canonical encoding) and §3.4
(signature scheme) produces byte-identical preimages and signatures the Java reference
accepts. The conformance harness is the corpus at
`onde-verify-python/tests/fixtures/canonical-vectors.json` (the JSON form of the §3.3 golden
vectors).

The 09.06 cross-impl prompt is the validation gate: the Python verifier MUST agree with the
Java verifier byte-for-byte on every fixture. Divergences are spec gaps, not implementation
bugs — "fix the spec, not the implementation" per D29 + the prompt's own anti-pattern rule.

### §12.3 Reference implementations

| Language | Status | Repository |
|---|---|---|
| Java (production) | Shipped at v0.1.0 | `onde-protocol` + `onde-verify` + `onde-sdk-java-core` |
| Rust (verifier) | Shipped at v0.1.0 (pending validation gate) | `onde-verify-wasm` |
| Python (test artefact) | Skeleton at v0.1.0; full verifier in 09.06 | `onde-verify-python` |
| Go SDK | Post-MVP, customer-driven | (not yet repo'd) |

The Java implementations are normative for the protocol. The Rust and Python implementations
are conformance-gated; divergences are spec gaps.

---

## §13 Out of MVP scope

The following features are explicitly **deferred** from v0.1.0. Each entry has a specific
trigger that would prompt revisiting; "customer-driven" is the catch-all for items where no
specific trigger applies. Shipped features that previously occupied slots in this section
have been removed in v3.1.0; the per-section history is preserved in
`docs/SPEC_DECISIONS.md` (D44 aggregation, D45 query index, D46 mTLS, D47 annotation
runtime) and in Appendix D of this spec.

| Feature | Why deferred | Trigger to revisit | Reference |
|---|---|---|---|
| §13.1 Onde Connect (bilateral verifiable history exchange) | See expanded narrative below. **Committed to v0.2.0** (target launch Q3 2026). Connect is a platform extension of the same tamper-evident event integrity infrastructure (S1) applied to cross-organisation scenarios per the wedge-then-platform logic (S20). | v0.2.0 commitment is locked; no per-customer trigger required. Design document at `docs/onde-connect-design.md` is drafted during the v0.1.0 launch month. | `onde-connect/` placeholder repo; v2.3 §T27 design retained; STRATEGY_DECISIONS S20. |
| §13.2 Onde Contracts (cryptographic evidence for algorithmic decisions) | See expanded narrative below. v0.2.0+ commitment with customer-driven timing. Reframed from prior "deterministic verifiable execution" framing under fraud-evidence wedge logic; commercial positioning becomes "evidence for algorithmic decisions" rather than smart-contract-adjacent execution. | First paying customer with algorithmic-accountability requirement (AI/ML model output, pricing engine decision, algorithmic trading execution, automated decision audit). | `onde-contracts/` placeholder repo. |
| §13.3 Multi-region replication | v0.1.0 is single-region. The cross-region observable-bounded-async design exists in v2.3 §T6 but isn't shipped. | First paying Store customer with multi-region active-active or active-passive requirement. | v2.3 §T6 design; future post-MVP design doc. |
| §13.4 Postgres CDC adapter (and other Witness inputs) | Kafka is the only adapter at v0.1.0. Postgres CDC, S3 polling, webhooks are designed but not shipped. | Customer-driven, per-adapter (e.g., first paying Witness customer running Postgres). | `onde-adapters/adapters-postgres-cdc` (placeholder). |
| §13.5 Python/Go SDKs as products | Python verifier is a validation-gate test artefact, NOT a customer SDK. | First paying customer with non-Java producer requirement. | `onde-verify-python` (test only). |
| §13.6 Verifiable read replicas + native S3 tiering | v2.3 §T20 detailed protocol (~120 lines). Architecture is designed but not shipped. | First paying Store customer with a multi-TB chain that needs cold-tier S3 + read replicas. | v2.3 §T20 design; future post-MVP design doc. |
| §13.8 AutoPartition mode (former §T21) | v2.3 §T21 dynamic consumer scaling. | Customer-driven (first customer with consumer scale-out requirement that the manual-partition contract doesn't satisfy). | v2.3 §T21 design. |
| §13.11 Public Transparency Mode | v2.3 §T16. No paying customer driving the use case; removed entirely from v3.0 body. If a customer ever asks, returns as a separate "Onde Transparency" module in a future spec revision. | Specific external-publication requirement from a paying customer. | v2.3 §T16 design (deprecated). |
| §13.12 Privacy / selective disclosure primitives | See expanded narrative below. Year-2 deferral for cryptographic-engineering-depth reasons; v0.1.0 by-reference payloads (§5.2) cover basic privacy use cases. | Customer signal will drive prioritisation within year-2; whistleblower-protection / discovery-without-PII / regulatory-verification-without-PII customer pulls. | `docs/onde_technical_spec_v3.0.md` §5.2 (by-reference payloads); SPEC_DECISIONS D32-D40. |
| §13.13 Anomaly detection module (`onde-analyze`) | See expanded narrative below. Analytics work distinct from cryptographic primitives; speculative detectors before customer signal would anchor expectations on patterns that may not match real fraud profiles. | Year-2 evaluation post-customer-driven detector requirements. | n/a (placeholder concept; no repo yet). |

**§13.7, §13.9, §13.10 are removed in v3.1.0.** Query index (D45 / 09.09), aggregation
runtime (D44 / 09.08), and node-to-node mTLS (D46 / 09.10) all shipped at v0.1.0 and no
longer belong in the deferred-features section. Their implementation history is in
Appendix D and `docs/SPEC_DECISIONS.md`.

### §13.1 — Onde Connect: bilateral verifiable history exchange

> **§13.1 — Onde Connect: bilateral verifiable history exchange.**
> Onde Connect is the protocol for two organizations to exchange
> cryptographic proofs of business events that both parties
> signed, neither party can later alter, and any third party
> (auditor, regulator, court) can verify without trusting either
> organization. Connect is committed to v0.2.0 with a target
> launch of Q3 2026. Design document at
> `docs/onde-connect-design.md` (drafted during v0.1.0 launch
> month, referenced by sales conversations with prospects who
> need cross-organization fraud evidence — trade finance,
> reinsurance, B2B disputes, vendor invoice fraud). Connect is
> NOT a separate product; it is a platform extension of the same
> tamper-evident event integrity infrastructure (S1) applied to
> cross-organization scenarios per the wedge-then-platform
> logic (S20).

### §13.2 — Onde Contracts: cryptographic evidence for algorithmic decisions

> **§13.2 — Onde Contracts: cryptographic evidence for
> algorithmic decisions.** Contracts addresses algorithmic
> accountability — the increasingly regulated requirement that
> AI/ML model outputs, pricing engine decisions, algorithmic
> trading executions, and automated decisions be
> cryptographically provable. v0.2.0+ commitment, customer-driven
> timing. Reframed from prior "deterministic verifiable
> execution" framing under fraud-evidence wedge logic; the
> commercial positioning becomes "evidence for algorithmic
> decisions" rather than smart-contract-adjacent execution.

### §13.12 — Privacy / selective disclosure primitives

> **§13.12 — Privacy / selective disclosure primitives.**
> Zero-knowledge proofs, redactable signatures, and selective
> Merkle disclosure for use cases where parties need verifiable
> evidence without full content exposure (whistleblower
> protection, defendant-without-discovery contexts, regulatory
> verification without PII). Deferred to year-2 because:
> (a) the cryptographic engineering requires domain expertise
> that doesn't compress with current implementation velocity;
> (b) the commercial market is real but specialized (most
> v0.1.0 fraud-evidence customers don't need this);
> (c) the simpler by-reference payload mechanism (§5.2) covers
> basic privacy use cases at v0.1.0. Customer signal will drive
> prioritization within year-2.

### §13.13 — Anomaly detection module (`onde-analyze`)

> **§13.13 — Anomaly detection module (`onde-analyze`).**
> Pattern-based detection of fraud-indicative chain anomalies
> (rate changes, schema mismatches, causality graph
> inconsistencies). Deferred because anomaly detection is
> analytics work distinct from cryptographic primitives, and
> shipping speculative detectors before customer signal would
> anchor expectations on patterns that may not match real fraud
> profiles. Year-2 evaluation post-customer-driven detector
> requirements.

---

## §14 Appendices

### Appendix A — Module-to-Repository mapping

The canonical per-module table — license, distribution channel, MVP status — is in
`STRATEGY_DECISIONS.md` §6. This appendix carries only the technical mapping needed to read
the spec self-contained:

| Module | Repository | Coordinates |
|---|---|---|
| onde-protocol | `aryamind-tech/onde-protocol` | `ma.aryamind.onde:onde-protocol` |
| onde-verify | `aryamind-tech/onde-verify` | `ma.aryamind.onde:onde-verify` |
| onde-verify-wasm | `aryamind-tech/onde-verify-wasm` | (Cargo crate; not Maven) |
| onde-sdk-java-core | `aryamind-tech/onde-sdk-java` | `ma.aryamind.onde:onde-sdk-java-core` |
| onde-verify-python | `aryamind-tech/onde-verify-python` | (Python; PyPI publication post-MVP) |
| onde-witness | `aryamind-tech/onde-witness` | `io.onde:witness-server` (private channel) |
| onde-store | `aryamind-tech/onde-store` | `io.onde:store-server` (private channel) |
| onde-cli | `aryamind-tech/onde-cli` | `io.onde:onde-cli` (private channel) |
| onde-adapters | `aryamind-tech/onde-adapters` | `io.onde.adapters:adapters-*` (private channel) |
| onde-sdk-java-pro | `aryamind-tech/onde-sdk-java-pro` | `io.onde:onde-sdk-java-pro` (private channel) |
| onde-sdk-java-pro-spring-boot-starter | `aryamind-tech/onde-sdk-java-pro-spring-boot-starter` | `io.onde:onde-sdk-java-pro-spring-boot-starter` (private channel) |
| onde-connect | `aryamind-tech/onde-connect` | (placeholder; post-MVP) |
| onde-contracts | `aryamind-tech/onde-contracts` | (placeholder; post-MVP) |
| onde (meta) | `aryamind-tech/onde` | (docs only) |

### Appendix B — Decision log references

Every section of v3.0 representing a decision change from v2.3 cross-references the entry
in `docs/SPEC_DECISIONS.md` that drove the change. The full SPEC_DECISIONS.md log spans
D1–D41+; the entries directly relevant to v3.0 prose:

| Entry | Decision | v3.0 section |
|---|---|---|
| D13 | onde-core → onde-protocol rename + onde-store extraction | §2.1, §3, throughout |
| D14 | HashComputer goes to onde-protocol, not onde-verify | §3, §6.1 |
| D15 | Server-side classes in onde-core go to onde-store, not onde-protocol | §9.1 |
| D20 | SDK / CLI carry-over BUSL dependency on store-server (resolved post-07.06) | §6.1, §9.1 |
| D21 | Tiered module licensing (open verification + commercial generation) | §2.2 |
| D22 | onde-connect repositioning (audit D7-CRIT-1) | §13.1 |
| D25 + D31 | Onde Witness distribution model: per-adapter Docker images | §8.1 |
| D26 | OWP_SPECIFICATION.md is authoritative; v2.3 §T30 example proto is illustrative | §4.1 |
| D28 | Witness Analysis Extensions placement: inline within signed scope | §7.5, §8.1 |
| D29 | WASM verifier: Rust → wasm-pack, separate repo | §7.3 |
| D30 | verify-comparison: package not submodule; proof-level granularity | §7.1 |
| D32–D40 | Dual payload mode (PM.01, spec v2.4) | §5 |
| D41 | Store public API vs internal classification | §9.1 |
| D43 | Multi-segment Merkle architecture: rotation triggers (D43.1), within-segment anchor semantics (D43.2 R3), byte-identity preservation (D43.5), rotation seam atomicity (D43.6), leaf-prefix path encoding (D43.8), External Mode single-segment scope (D43.9) | §3.7, §4.2, §4.4 |
| D44 | Aggregation runtime architecture: three ordering modes (D44.1), `ReorderBuffer` interface + Caffeine impl + `AnomalyEmittingEvictionPolicy` (D44.2), idempotency token derivation (D44.3), `DeduplicationIndex` interface + Store-backed and Embedded impls (D44.4), `AggregationPartial` lifecycle event (D44.5), `@OndeAggregationProducer` runtime placement (D44.6), `Ordering.CAUSAL` consumer runtime (D44.7). **F-18 wiring closures (D44.8 + D44.9, prompt 09.07.1.3, 2026-05-10):** `AggregationProducerProcessor` emits `aggregation.partial` after each persisted checkpoint via the `PartialAggregationEmitter` SPI (default `DefaultPartialAggregationEmitter` over `OndeRuntime.emitLifecycle(...)`); checkpoint-then-emit ordering with emit failures isolated (D44.8); replay re-emission produces a byte-identical `AggregationPartial` proto payload via `PartialState.foldedInputHashes()` supplying a deterministic `received_hash` on the `recover()` path (D44.9). Spec patched to v3.1.4. | §3.7, §6.2, §9.2, §9.3 |
| D45 | Embedded query index architecture: three RocksDB column families (D45.1), index-as-chain replay invariant (D45.2), per-producer index isolation (D45.3), additive-extensible builder API (D45.4), restart rebuild from chain replay (D45.5), synchronous index writes (D45.6 LOCKED), public/internal package classification (D45.7) | §9.1, §13.7 |
| D46 | Node-to-node mTLS: cert generation per D46.1 (ECDSA P-256 self-signed X.509), `TrustEstablishmentPolicy` PUBLIC strategy + TOFC default (D46.2), trust-store-as-Onde-log (D46.3), trust-store distribution via cluster join (D46.4), cert rotation with retire TTL (D46.5), cert expiry auto-revoke (D46.6 NEW vs v2.3), compromise handling via chain-as-revocation-list (D46.7), `OndeNodeServer.start()` throw fix (D46.8), public/internal package classification (D46.9) | §9.1, §13.10 |
| D47 | Annotation runtime: `@OndeProducer` runtime via `ProducerInvoker` (D47.1, distinct from `AggregationProducerProcessor`), `@OndeConsumer` via extended `ConsumerDispatcher` (D47.2), `ChainHeadStore` + `ConsumerCheckpointer` interfaces in onde-sdk-java-core (D47.3 cycle-break mirroring D44.4; embedded impls use RocksDB not MapDB; D47.3 amended in v3.0.6.1 / prompt 09.11.1 — `StoreBackedChainHeadStore` persists the full `ChainHead` triple via the new `CasStore.compareAndSwapTriple` method, closing the 09.11 deviation 5 best-effort-zero gap), Spring Boot integration via `onde-sdk-java-pro-spring-boot-starter` sibling repository (D47.4 revised in v3.0.6, prompt 09.11.0a — supersedes the deviation-3 documentation-only approach shipped in 09.11), reflection default + opt-in compile-time scanner (D47.5), public/internal classification (D47.6). **F-16 wiring closures (D47.1c, D47.2c, D47.4c, D47.5c — prompt 09.07.1.1, 2026-05-09):** `OndeRuntime.emitLifecycle(...)` + `OndeAnnotationRegistrar` emit `producer.registered` once per producer-id (D47.1c); `ConsumerDispatcher.halted` + composed registrar reporter emit `consumer.error` AND halt the dispatcher on first handler exception (D47.2c); `OndeRuntime.shutdown()` / `AutoCloseable` + Spring `OndeRuntimeShutdownLifecycle` (`SmartLifecycle` + `DisposableBean`) emit `producer.suspended` per registered producer-id on graceful shutdown (D47.4c); spec §6.2 prose at lines 1056–1059 verified accurate post-fix (D47.5c). No spec version bump — wiring-fixes inside the existing D47 surface, not new architecture. The five `@Disabled` integration tests landed in `onde-sdk-java-pro-spring-boot-starter` (09.07.1) re-enabled and pass green. | §6.2 |
| D-CC | Three-way verifier conformance (Java + Python + WASM) on shared 28-fixture corpus (D-CC1), corpus stays in onde-verify-python (D-CC2), WASM runs via Node.js target not browser (D-CC3), customer-facing byte-identical guarantee in onde-verify README (D-CC4). Closes 09.02.1 / closes the validation-gate cross-impl item before 09.07. | §7.7 |
| D49 | Multi-party signing extension: REQUIRED_ALL + THRESHOLD event semantics (D49.1, D49.2), canonical preimage extension with multi_party_indicator + additional_signers + optional threshold_required (D49.3, NONE preserves D43.5 byte-identity), signature-list storage layer (D49.4), per-mode verification semantics with binary PASS/FAIL (D49.5), MultiPartyEventSigner + MultiPartySignedEvent.aggregate API in onde-sdk-java-core (D49.6), @OndeProducer.coSigners + thresholdSigners + thresholdRequired annotation surface with synchronous in-process aggregator (D49.7). Closes 09.13. Cross-impl conformance vectors at `onde-verify-python/tests/fixtures/multi-party-vectors.json` (Java + Python + WASM three-way agreement post-09.07.2 — see D-WASM-1). | §3.1, §3.3, §3.4, §6.1, §6.2 |
| D50 | External time anchoring: `external.time-anchor` lifecycle event with RFC 3161 token + chain-head digest + TSA identity + HLC (D50.1), TSA configuration surface with default DigiCert + FreeTSA + customer-TSA endpoints (D50.2), opt-in cadence-driven scheduler with non-blocking TSA-failure handling (D50.3), event-level verification with attribution `external_time_anchor_invalid` and HLC-vs-genTime consistency check (D50.4), bundled-roots + custom + JVM-fallback trust model with revocation deferred to v0.2.0 (D50.5), `onde anchor` CLI commands trigger / status / verify (D50.6). Closes 09.14. Cross-impl conformance vectors at `onde-verify-python/tests/fixtures/anchor-vectors.json` (Java + Python + WASM codec-layer three-way agreement post-09.07.2 — see D-WASM-2; full RFC 3161 token verification in WASM partial per D-WASM-3). | §3.7, §3.8, §7.4 |
| D-WASM | WASM verifier multi-party + anchor closure (closes F-15): D49 multi-party canonical preimage ported byte-for-byte to Rust (D-WASM-1), D50 ExternalTimeAnchor codec layer ported byte-for-byte to Rust (D-WASM-2), full RFC 3161 TimeStampToken verification in WASM partial for v0.1.0 with documented `EXTERNAL_TIME_ANCHOR_INVALID` reason for real-looking tokens (D-WASM-3, deferred to v0.1.x follow-up pending wasm32-friendly RFC 3161 / CMS Rust crate), bundled DigiCert + FreeTSA roots + browser-side `add_trust_root` API deferred to D-WASM-3 finalisation (D-WASM-4). Cross-impl conformance vectors C, D, E (multi-party) + F, G (anchor) reach three-way Java + Python + WASM agreement on documented `preimage_hex`, `expected_hash`, codec field values, and placeholder-token MALFORMED verdict. Closes 09.07.2. | §7.3 |
| D51 | Enumeration-based proofs of non-existence: model = walk supplied events, filter to HLC range, confirm none match (D51.1, cryptographic non-membership deferred to v0.2.0); five-primitive predicate language `SchemaHashMatches` / `IntendedAfterContains` / `SignedBy` / `PayloadContainsPattern` + `And` / `Or` composition, no NOT, no external resolution (D51.2 — `EventTypeMatches` and `SchemaHashMatches` collapse to one primitive at the implementation level since the on-event field is a 32-byte hash, not a string); `NonExistenceProver.prove(Path, Iterable<OndeEvent>, long, long, NonExistencePredicate)` API (D51.3 — events parameter added vs the prompt's draft signature because the `.owp` does not carry per-event payloads); range-coverage check throws `IllegalArgumentException` rather than returning false-positive PASS on out-of-range queries (D51.4); `onde non-existence verify` CLI with tiny `key=<hex>` AND/OR DSL (D51.5). Closes 09.15. Implemented in `io.onde.verify.nonexistence` (Apache 2.0) + `io.onde.cli.nonexistence` (proprietary). | §7.8 |
| D52 | Hardware-backed key management via PKCS#11: opt-in `Pkcs11EventSigner` in `onde-sdk-java-core` whose signature bytes are byte-identical to the software signer (D52.1, verifiers unchanged → D-CC unaffected); shared YAML configuration shape across Witness / Store / Spring starter with PIN sourced from env var, never inline (D52.2); on-HSM key generation via JCA `KeyPairGenerator.getInstance("EC", provider)` so the private scalar is created inside the token (D52.3); validated targets AWS CloudHSM + Google Cloud HSM + Azure Dedicated HSM + SoftHSM2, on-prem HSMs architecturally supported but unvalidated (D52.4); public `EventSigner` API unchanged so customer application code is identical regardless of where the key lives (D52.5); SoftHSM2-gated tests via `@EnabledIfSoftHsmAvailable` keep the build green when SoftHSM2 isn't installed (D52.6). Closes 09.16. Cross-impl conformance unchanged because the wire signature is unchanged. | §3.6, §6.1, §6.5 |
| D53 | Evidence summary presentation layer over `.owp` verification: `EvidenceSummary` record as a parallel projection of `VerificationReport` for non-developer audiences (D53.1); six-section content surface — header / chain of custody / cryptographic checks / event manifest / trust model / verifier footer (D53.2); evidence-grade visual discipline — serif body, status-only colour, grouped-hex hashes, no decorative gradients / shadows (D53.3); browser verifier `verify.aryamind.ma` upgrade to render the same HTML inline post-verification with `window.print()` Download-PDF button (D53.4); `onde evidence-package` CLI for multi-file ZIP bundling with chain-of-custody metadata (D53.5); custodian signing leverages D52's `Pkcs11EventSigner` when `--pkcs11-*` flags are set, software key path otherwise (D53.6); license boundary — single-file summary in open layer (Apache 2.0), multi-file bundling + custodian signing in proprietary `onde-cli` (D53.7); PDF rendering via `com.openhtmltopdf:openhtmltopdf-pdfbox` (D53.8 — pure Java, no native deps); golden-file HTML tests with volatile-field stripping plus PDF structural-validity tests via PDFBox (D53.9). Closes 09.17. Implemented in `io.onde.verify.evidence` (Apache 2.0) + `io.onde.cli.evidence` (proprietary) + `verify.aryamind.ma` (web). | §7.4, §7.9 |
| D48 | Post-09.06.5 implementation decisions consolidation: cross-reference entry collecting D44 (aggregation runtime), D45 (query index), D46 (mTLS), D47 (annotation runtime), D49 (multi-party signing), D50 (external time anchoring), D51 (proof of non-existence), D52 (PKCS#11 hardware keys) as the v0.1.0 commercial layer architecture. Each decision was implemented via a corresponding 09.x prompt with cross-impl harness validation where wire format was affected. Closes 09.12 v2. Numerically lower than D49–D52 because the consolidation slot was reserved at the five-review synthesis time but execution-time ordering shipped D49–D52 individually first. | This appendix; §13 cleanup; STRATEGY_DECISIONS S1, S5, S20, S21, S22 (via §11). |
| D54 | Resilience patterns. Witness-side (D54.1–D54.4, prompt 09.05): pattern selection per dependency (Resilience4j retry + per-attempt timeout around `EventSource.start` Kafka/CDC poll and `ProofWriter.write` S3/filesystem write; circuit breaker intentionally not used at the witness boundary in v0.1.0); optional `resilience:` YAML config block; `WitnessMetrics` SPI with five operational counters (`onde_witness_kafka_poll_retries_total`, `onde_witness_kafka_poll_failures_total`, `onde_witness_s3_write_retries_total`, `onde_witness_s3_write_failures_total`, `onde_witness_s3_write_timeouts_total`); decorator placement in `witness-core` so adapters and sinks remain free of resilience concerns. SDK-side closure (D54.5 deferred at 09.05; closed at 09.07.3 under D54.7–D54.9 as a no-op): the SDK does not ship a gRPC client in v0.1.0 (no `OndeClient`, no `ManagedChannel`, no protobuf stub), so there is no gRPC call site to wrap; integration with `onde-store` is in-process via `ProducerContext`. A forward-compatible kit ships under `io.onde.sdk.pro.resilience` (`DefaultGrpcResilienceConfig`, `RetryableSinkClassifier` with conservative don't-retry-unknown default per D54.8, `ResilientEventSink` decorator) for customers who later wire a remote `EventSink`; `OndeMetrics` (D47.6) gains `recordSinkRetry` / `recordSinkTimeout` / `recordSinkCircuitBreakerTransition` so Spring Boot starter Micrometer wrappers re-expose `onde_sdk_grpc_retries_total` / `onde_sdk_grpc_circuit_breaker_state` / `onde_sdk_grpc_timeouts_total` (D54.9). D54.6 documents the v3.1.1 → v3.1.2 spec patch for the witness-side increment; D54.7 closure required no spec version bump. Closes F-13. | §1, §6.2 |

#### Sidebar — design alternative considered: fastest-ack quorum replication (former §T23)

A "fastest-ack quorum" design — ack on the fastest M-of-N backups rather than waiting for
all backups in the active set — was considered and rejected. The rejection rationale
matters because every distributed-systems-literate prospect asks "why not Raft / quorum?"
within the first sales conversation; the answer must be in the canonical document.

The rejection: fastest-ack quorum violates Invariant I1 (every recorded event is durable on
all backups in the active set BEFORE the producer ack returns). With fastest-ack, an event
acknowledged on the first M backups can be lost if those M backups all fail before the
slower N−M backups receive it. The producer has been told "your event is durable" but the
event survives only on the first M nodes — a violation of "no silent data loss."

Onde's actual choice: **all-ack within the active set, with explicit DEGRADED tracking when
a backup is missing**. The active set is reconfigurable (T6.X) so a slow backup can be
removed via a CAS-in-etcd operation, but until the removal, every member must ack. This
trades latency (the slowest backup bounds write latency) for explicit durability semantics
(every ack means every-active-backup-has-it).

The full rationale is in v2.3 §T23 (retained as a design-history reference). The post-v0.1.0
roadmap may revisit quorum semantics if a paying customer's workload demonstrates the
all-ack latency cost in production.

### Appendix C — Glossary

- **Active set** — the set of backups currently included in the durability commitment for a
  given producer. Reconfigurable via CAS-in-etcd (T6.X).
- **Anchor** — a Merkle root checkpoint within a `ChainProof.anchors[]` array.
- **Boundary event** — for a multi-segment proof, the last leaf of segment N (whose append
  triggered rotation creating segment N+1's lifecycle event); seeds the within-segment
  Merkle inclusion path for that segment per D43.2 R3.
- **`.onde` contact card** — out-of-band cross-organisation trust establishment file
  (post-MVP, §13.1).
- **`.owp` proof file** — Onde Witness Proof; portable, verifiable, self-contained proof of
  a contiguous range of events.
- **Causal context** — runtime that propagates `intended_after` references across virtual
  threads in a producer (post-MVP, in `onde-sdk-java-pro`).
- **Chain hash** — the SHA-256 of an event's canonical preimage; the event's identity.
- **Compound event** — an event packing N sub-events under one chain-bound preimage (§3.7).
- **Content reference (`ContentRef`)** — a by-reference payload: URI + content hash + size +
  type; the chain records the cryptographic claim, content stays at the URI.
- **Durability levels** — REGIONAL (all active-set backups ack'd), DEGRADED (within grace
  period, some backups missing), WRITE_BLOCKED (grace expired, writes refuse).
- **External Mode** — Onde Witness ingestion: events come from external sources (Kafka, CDC,
  …), Witness signs and frames them as `.owp` files.
- **Fingerprint** — `producer_key_fingerprint` is the SHA-256 of the producer's
  DER-encoded public key; 32 bytes.
- **Hybrid Logical Clock (HLC)** — 64-bit signed integer encoding causal-time-bounded
  monotonic clock; per-producer monotonic; not authoritative wall-clock.
- **Intended-after (`intended_after`)** — list of predecessor event hashes the consumer
  must process before this event; protocol-level primitive for causal ordering.
- **Lifecycle event** — first-class event types for producer state changes: schema
  evolution, key compromise, suspend/decommission/transfer.
- **Multi-segment Merkle** — D43 protocol extension where a proof spanning multiple
  producer segments carries one anchor per segment; each non-final anchor's path proves
  the boundary event sits in that segment's tree. Native Mode only in v0.1.0 per D43.9.
- **Native Mode** — Onde Store ingestion: applications write events directly via the SDK,
  Store chain-hashes / signs / replicates them.
- **Preimage** — the byte sequence (per §3.3) that BOTH the SHA-256 hash AND the ECDSA
  signature cover.
- **Producer-owned log** — every event is written to the producer's own local disk; no
  event leaves the producer without the producer's explicit replication. The first of the
  Four Principles.
- **Segment rotation** — Onde Store's per-producer transition from one Chronicle Queue
  segment to the next, triggered by soft-cap byte threshold (default 128 MiB) or
  configurable UTC hour-of-day per D43.1. Each rotation seals the prior segment's Merkle
  tree and emits a `SegmentRotation` lifecycle event as leaf 0 of the new segment.
- **Validation gate** — the prompt 09.07 alignment audit + 09.06 cross-impl + license
  boundary + headers + LICENSE files + READMEs checks. Gates publication of v0.1.0
  artefacts.
- **Witness proof** — the `.owp` file produced by Onde Witness or by `onde witness` CLI
  against a Store chain.

### Appendix D — Change history

A summary of structural changes from v2.3 to v3.0. The full per-section drift audit is in
`docs/spec-v3.0-drift-report.md`; the resolved-findings narrative is in
`docs/spec-v2.3-to-v3.0-changelog.md`.

**Major changes:**

- Cover page rebuilt: title, version, date, domain.
- Module taxonomy expanded from 7 modules to 13 (added `onde-protocol`, `onde-verify-wasm`,
  `onde-sdk-java-pro`, `onde-adapters`, `onde-verify-python`).
- License model corrected: BUSL → proprietary commercial across `onde-witness`, `onde-store`,
  `onde-cli`, `onde-adapters`, `onde-connect`, `onde-contracts`, `onde-sdk-java-pro`.
- Distribution model added (§10): Maven Central + GitHub Releases for open layer; private
  direct delivery for commercial layer; **explicit no-Docker-Hub-at-any-tier** rule.
- Canonical encoding documented (§3.3) byte-precisely: fixed-size + length-prefixed binary,
  NOT "canonical CBOR" as some earlier prose claimed.
- §T1 Four Principles preimage formula corrected: was `payload + parent_hash + producer_seq
  + producer_pub_key`; now correct `parent_hash + hlc + schema_hash + producer_key_fingerprint
  + intended_after_count + intended_after + payload_length + payload`. The wrong v2.3 §T1
  formula was a stale documentation artefact, not a behaviour change — verified by
  Phase 2 investigation A: zero implementations match the wrong formula.
- EventSigner placement documented (§6.1): Apache 2.0 reference primitive in
  `onde-sdk-java-core` (moved out of proprietary in 07.06.2).
- Store public API split documented (§9.1): `io.onde.store.*` public, `io.onde.store.internal.*`
  internal; per D6 / D41 / `api-classification-FINAL.md`.
- Dual payload mode added (§5): inline + by-reference, both shipped at v0.1.0 (PM.01 /
  D32–D40).
- §13 "Out of MVP scope" added: 11 deferred features with explicit trigger-to-revisit
  columns.
- §T16 Public Transparency Mode removed entirely.
- §T9, §T20, §T21 substantially reduced to one-paragraph entries in §13.
- §T11/T12/T13 Aggregation reduced to §13.9 (annotation in core; runtime in pro
  placeholder).
- §T28 renamed "Cryptographic primitives": describes only what ships; mTLS portion moved
  to §13.10.
- New appendices A–D for self-contained reading.

**Cross-cutting sweeps:**

- Module names: "Onde Core" → "Onde Protocol"; "onde-core" → "onde-protocol";
  "onde-server" → "onde-store".
- License: "BUSL" / "Business Source License" → "proprietary commercial".
- URLs: `github.com/onde-io/*` → `github.com/aryamind-tech/*`.
- Domain: `onde.io` / `verify.onde.io` → `aryamind.ma/onde` / `verify.aryamind.ma`.
- GroupId: open-layer `io.onde:*` → `ma.aryamind.onde:*`; proprietary retains `io.onde:*`.
- Status: "v1 launch (week N work)" → "v0.1.0 (shipped)" or "post-MVP" per current reality.
- SDK: "onde-sdk-java" (single artefact) → "onde-sdk-java-core" (Apache) + "onde-sdk-java-pro"
  (proprietary, post-MVP placeholder) where relevant.

**What did NOT change between v2.3 and v3.0:**

- The cryptographic core: chain construction, signature scheme, Merkle tree, canonical
  preimage byte layout. (v2.3 §T22 already had the correct preimage layout; v3.0 just
  promotes it to a first-class section and corrects the v2.3 §T1 contradiction.)
- The `.owp` file format at the wire level (frozen at OWP_SPECIFICATION.md v1.0.0).
- The verification semantics (per-axis verdict, three depth levels).
- The four-principle architectural framing.

Code that verifies v2.3-produced `.owp` files continues to work against v3.0 specification.
The changes between v2.3 and v3.0 are documentation, not behaviour.

**v3.0 → v3.1.0 (2026-05-10) — cumulative consolidation entry (prompt 09.12 v2)**

The v3.0 → v3.0.x point-version churn (v3.0.1 through v3.0.11, twelve increments
across six weeks) is consolidated into a single coherent v3.1.0 entry representing
the post-09.06.5 v0.1.0-ready specification. Per the 09.12 v2 Phase 4 directive the
filename `onde_technical_spec_v3.0.md` is preserved (filename rename creates churn
for everyone with a stale link); only the document version inside this file is
bumped. The per-prompt point-version entries that previously occupied this section
(v3.0 → v3.0.1, v3.0.1 → v3.0.2, …, v3.0.10 → v3.0.11) have been rolled up into
this single narrative; the per-prompt validation evidence remains accessible via
`docs/SPEC_DECISIONS.md` (D43–D52, D-CC), per-repo commit history, and
`onde-verify-python/findings.md` closure log.

**Strategic context (locked in this prompt's STRATEGY_DECISIONS update).** v3.1.0
ships under the strategic positioning locked by the five-review synthesis:
- **S1 — Vision and platform identity** (rewritten): Onde is tamper-evident event
  integrity infrastructure; platform identity is deliberately broad to keep
  multiple wedges natural.
- **S5 — Commercial positioning for v0.1.0** (rewritten): fraud-investigation
  evidence and audit defense, evidence-language surface, insider-threat
  resilience differentiator.
- **S20 — Wedge-then-platform expansion logic** (new): defensive-necessity wedge
  first (v0.1.0), bilateral coordination (Connect, v0.2.0) and platform
  extensions (Contracts, traceability, supply chain, B2B disputes) follow.
- **S21 — Deep strategic compass** (new, internal): the underlying value
  proposition is reducing institutional ambiguity in disputed-history scenarios.
- **S22 — Language discipline across positioning layers** (new): buyer-facing
  language vs internal compass language vs technical documentation stay
  separated.

See `docs/STRATEGY_DECISIONS.md` §11 for the full prose.

**Architectural decisions absorbed in v3.1.0.** Each decision below was
implemented via its own 09.x prompt with cross-impl harness validation where wire
format was affected.

- **D43 — Multi-segment Merkle architecture** (prompt 09.06.5). Native Mode
  multi-segment Merkle support, additive wire-format extension preserving D43.5
  byte-identity. Touched §3.7 (SegmentRotation lifecycle event), §4.1
  (OWP_SPECIFICATION reference v1.0.0 → v1.0.2), §4.2 (per-segment anchors,
  within-segment inclusion proofs, External Mode single-segment scope D43.9,
  rotation seam atomicity D43.6), §4.4 (strengthened backward compatibility).
  Cross-impl harness 28/28 full agreement.
- **D44 — Aggregation runtime** (prompt 09.08). `ReorderBuffer` interface +
  Caffeine impl + `AnomalyEmittingEvictionPolicy`, `IdempotencyTokenDeriver`,
  `DeduplicationIndex` interface with Store-backed and Embedded impls,
  `AggregationPartial` lifecycle event, `@OndeAggregationProducer` runtime,
  `Ordering.CAUSAL` consumer runtime. Touched §6.2, §9.2, §9.3, §13.9 (now
  removed). T13 CRDT gossip layer remains out of scope.
- **D45 — Embedded query index** (prompt 09.09). Three RocksDB column families
  (D45.1), index-as-chain replay invariant (D45.2), per-producer isolation
  (D45.3), additive-extensible builder API (D45.4), restart rebuild from chain
  replay (D45.5), synchronous index writes (D45.6), public/internal package
  classification (D45.7). Public `QueryBuilder`/`QueryResult` API + `onde query`
  CLI subcommand. Touched §9.1; §13.7 now removed.
- **D46 — Node-to-node mTLS** (prompt 09.10). ECDSA P-256 self-signed X.509
  certs per node (D46.1), `TrustEstablishmentPolicy` PUBLIC strategy + TOFC
  default (D46.2), trust-store-as-Onde-log substrate (D46.3), trust-store
  distribution via cluster join (D46.4), cert rotation with retire TTL (D46.5),
  cert auto-revoke on expiry (D46.6 NEW vs v2.3), compromise handling
  (D46.7), `OndeNodeServer.start()` throw fix (D46.8), public/internal package
  classification (D46.9). CLI commands: `onde rotate-node-key`, `onde trust
  list-nodes`, `onde trust revoke-node`, `onde cluster join`. Touched §9.1;
  §13.10 now removed.
- **D47 — Annotation runtime** (prompts 09.11, 09.11.0a, 09.11.1). `@OndeProducer`
  runtime via `ProducerInvoker` (D47.1, distinct from
  `AggregationProducerProcessor`), `@OndeConsumer` via extended
  `ConsumerDispatcher` (D47.2), `ChainHeadStore` + `ConsumerCheckpointer`
  interfaces in `onde-sdk-java-core` (D47.3 cycle-break mirroring D44.4;
  D47.3 amended in 09.11.1 — `StoreBackedChainHeadStore` persists the full
  `ChainHead` triple via the new `CasStore.compareAndSwapTriple` method,
  closing the 09.11 deviation 5 best-effort-zero gap), Spring Boot integration
  via `onde-sdk-java-pro-spring-boot-starter` sibling repository (D47.4 revised
  in 09.11.0a), reflection default + opt-in compile-time scanner (D47.5),
  public/internal classification (D47.6). Touched §6.2 fully rewritten;
  resolves M1 contradiction in pre-09.11 §6.2 prose.
- **D-CC — Three-way verifier conformance** (prompt 09.02.1). Java + Python +
  WASM on shared 28-fixture corpus (D-CC1), corpus stays in
  `onde-verify-python` (D-CC2), WASM runs via Node.js target (D-CC3),
  customer-facing byte-identical guarantee in `onde-verify` README (D-CC4).
  Phase 3 ports D43.8 leaf-prefix path encoding into the WASM verifier;
  conformance now 28/28 three-way. Touched §7.7.
- **D49 — Multi-party signing** (prompt 09.13). REQUIRED_ALL + THRESHOLD event
  semantics (D49.1, D49.2), canonical preimage extension with
  `multi_party_indicator` + `additional_signers` + optional `threshold_required`
  (D49.3 — NONE preserves D43.5 byte-identity), signature-list storage layer
  (D49.4), per-mode verification semantics with binary PASS/FAIL (D49.5),
  `MultiPartyEventSigner` + `MultiPartySignedEvent.aggregate` API in
  `onde-sdk-java-core` (D49.6), `@OndeProducer.coSigners` +
  `thresholdSigners` + `thresholdRequired` annotation surface with synchronous
  in-process aggregator (D49.7). Touched §3.1, §3.3, §3.4, §6.1, §6.2.
  Cross-impl conformance vectors at
  `onde-verify-python/tests/fixtures/multi-party-vectors.json` (Java + Python;
  WASM gated to v0.2). OWP_SPECIFICATION patched 1.0.2 → 1.1.0.
- **D50 — External time anchoring** (prompt 09.14). `external.time-anchor`
  lifecycle event with RFC 3161 token + chain-head digest + TSA identity + HLC
  (D50.1), TSA configuration surface with default DigiCert + FreeTSA +
  customer-TSA endpoints (D50.2), opt-in cadence-driven scheduler with
  non-blocking TSA-failure handling (D50.3), event-level verification with
  attribution `external_time_anchor_invalid` (D50.4), bundled-roots + custom +
  JVM-fallback trust model (D50.5), `onde anchor` CLI commands trigger /
  status / verify (D50.6). Touched §3.7, §3.8, §7.4. Cross-impl conformance
  vectors gated to Java + Python; WASM v0.1 does not ship RFC 3161
  verification (`cross_impl_skip = ["wasm"]`). OWP_SPECIFICATION patched
  1.1.0 → 1.1.1 (new §7 anchor verification step).
- **D51 — Enumeration-based proofs of non-existence** (prompt 09.15).
  Walk-and-filter prover model (D51.1, cryptographic non-membership deferred
  to v0.2.0); five-primitive predicate language `SchemaHashMatches` /
  `IntendedAfterContains` / `SignedBy` / `PayloadContainsPattern` + `And` /
  `Or` (D51.2);
  `NonExistenceProver.prove(Path, Iterable<OndeEvent>, long, long, NonExistencePredicate)`
  API (D51.3); range-coverage check throws on out-of-range queries (D51.4);
  `onde non-existence verify` CLI with tiny `key=<hex>` AND/OR DSL (D51.5).
  Touched §7.8. Implemented in `io.onde.verify.nonexistence` (Apache 2.0) +
  `io.onde.cli.nonexistence` (proprietary). OWP_SPECIFICATION unchanged.
- **D52 — Hardware-backed key management via PKCS#11** (prompt 09.16). Opt-in
  `Pkcs11EventSigner` in `onde-sdk-java-core` whose signature bytes are
  byte-identical to the software signer (D52.1, verifiers unchanged → D-CC
  unaffected); shared YAML configuration shape across Witness / Store /
  Spring starter with PIN sourced from env var (D52.2); on-HSM key generation
  via JCA `KeyPairGenerator.getInstance("EC", provider)` (D52.3); validated
  targets AWS CloudHSM + Google Cloud HSM + Azure Dedicated HSM + SoftHSM2,
  on-prem HSMs architecturally supported but unvalidated (D52.4); public
  `EventSigner` API unchanged (D52.5); SoftHSM2-gated tests via
  `@EnabledIfSoftHsmAvailable` (D52.6). Touched §3.6, §6.1, §6.5.
  OWP_SPECIFICATION unchanged.
- **D48 — Post-09.06.5 implementation decisions consolidation** (prompt
  09.12 v2). Cross-reference entry consolidating D44–D47, D49–D52 as the
  v0.1.0 commercial layer architecture. See `docs/SPEC_DECISIONS.md` D48.

**§13 deferred-features cleanup (prompt 09.12 v2 Phase 3).** §13.7 (query
index, D45), §13.9 (aggregation, D44), §13.10 (mTLS, D46) removed — the
shipped features no longer belong in the deferred-features section. §13.1
(Onde Connect) updated to explicit v0.2.0 commitment with a Q3 2026 target
launch. §13.2 (Onde Contracts) reframed under fraud-evidence wedge logic as
"cryptographic evidence for algorithmic decisions" rather than
smart-contract-adjacent execution. New §13.12 (privacy / selective disclosure)
and §13.13 (anomaly detection module `onde-analyze`) added with explicit
year-2 deferral rationale.

**§6.2 narrative coherence (prompt 09.12 v2 Phase 5).** Verified post-09.11
+ post-09.13 §6.2 reads as a coherent narrative: single-party `@OndeProducer`
workflow first, multi-party `@OndeProducer` with `coSigners` and
`thresholdSigners` as extension, `@OndeConsumer` ordering modes (CHAIN,
CAUSAL, AGGREGATION), `@OndeAggregationProducer` workflow, and the
persistence-interface placement / discovery story. No rewrite required.

**OWP_SPECIFICATION cross-reference (prompt 09.12 v2 Phase 6).** OWP at
v1.1.1 with multi-party event semantics (D49, v1.1.0) and external-time
anchor verification step (D50, v1.1.1). Cross-references to this v3.1.0
spec point at the right sections. No backfill required.

**Findings closure (prompt 09.12 v2 Phase 8).** M1 (annotation runtime
contradiction §9.1 vs §6.2) RESOLVED via D47 + D49. M3 (mTLS gap §9.6 vs
§13.10) RESOLVED via D46 (= F-9 in `onde-verify-python/findings.md`). M2
(onde-cli delivery channel) and the spec-hygiene m1–m5 items surfaced for
the 09.07 alignment audit per the prompt's directive.

**Validation evidence rolled up (per-prompt evidence preserved in
SPEC_DECISIONS).** 28/28 cross-impl harness three-way agreement (Java +
Python + WASM); 120/120 onde-protocol tests; 96/96 onde-sdk-java-pro
tests; 381/381 onde-store tests; per-CLI suites green; per-finding closure
documented in `onde-verify-python/findings.md`.

**Tagging deferral.** v3.1.0 is the spec content version. The git tag
`v3.1.0` is NOT created in 09.12 v2 — tagging is gated on the 09.07
alignment audit closure plus the additional validation gate items per
existing methodology (per the 09.12 v2 anti-pattern rule "Don't tag
v3.1.0 in this prompt"). The v3.1.0 spec content is in place; the tag
will be cut by a later operation.

**Filename rationale.** Per the 09.12 v2 Phase 4 user directive: "Pragmatic
choice — bump the existing `onde_technical_spec_v3.0.md` to 'v3.1.0' within
the file (update the 'Document version' header line). Do NOT rename the
file (filename rename creates churn for everyone with a stale link)." The
filename `onde_technical_spec_v3.0.md` is preserved; the document version
inside the file is the source of truth.

**Per-prompt point-version churn rolled up here.** The pre-09.12-v2 Appendix D
contained twelve per-prompt entries (v3.0 → v3.0.1 through v3.0.10 → v3.0.11)
each replicating the per-prompt narrative also captured in
`docs/SPEC_DECISIONS.md` and the per-repo commit history. Per the 09.12 v2
Phase 4 user directive ("Replace the v3.0.x churn changelog entries in
Appendix D with one cumulative v3.1.0 entry") those entries have been
removed in favour of the consolidated narrative above; per-prompt evidence
remains accessible via `docs/SPEC_DECISIONS.md` (D43–D52, D-CC, D48), the
per-repo git history, and the `onde-verify-python/findings.md` closure log.

**v3.1.0 → v3.1.1 (2026-05-09) — evidence summary presentation layer (prompt 09.17, D53)**

Adds a presentation layer over the existing `.owp` verification: a parallel
`EvidenceSummary` projection of `VerificationReport` for non-developer audiences
(forensic accountants, attorneys, auditors), with HTML and PDF renderers, a
`onde-verify --summary html|pdf|both` opt-in CLI flag, an upgraded
`verify.aryamind.ma` browser surface that renders the same HTML inline post-
verification with a `window.print()` Download-PDF button, and a proprietary
`onde evidence-package` CLI for multi-file ZIP bundling with chain-of-custody
metadata and optional custodian signing (software key or PKCS#11 via D52's
`Pkcs11EventSigner`).

**Open / proprietary boundary (D53.7).** Single-file evidence summary is open
(Apache 2.0) — anyone should be able to produce that output from a `.owp` file.
Multi-file bundling with metadata and custodian signing is proprietary
(`onde-cli`) because it is operational work that benefits commercial customers.

**No wire format change.** The `.owp` format and the verification semantics are
unchanged — this is presentation-layer-only work. OWP_SPECIFICATION.md is bumped
v1.1.1 → v1.1.2 only to reference the evidence summary as a legitimate verifier
output mode (§7); the verification procedure bytes are unchanged so the
cross-implementation harness (D-CC) continues to pass without modification.

**Validation evidence.** onde-verify 145/145 tests (4 new CLI tests + 7 new
evidence-package tests); onde-cli 84/84 (4 new evidence-package tests);
onde-verify-wasm 11/11 Rust unit tests + 33/33 web static-asset smoke checks.
Spotless and checkstyle clean across all repos.

**Tag.** Not cut in 09.17. Tagging policy unchanged from 09.12 v2.

**v3.1.3 → v3.1.4 (2026-05-10) — F-18 closure: aggregation.partial production wire-up (prompt 09.07.1.3, D44.8 + D44.9)**

Closes the F-18 follow-up surfaced by 09.07.1.2 Phase 9 broader-codec
re-audit. `AggregationPartialCodec` (`onde-protocol`) gains a
production caller via the new `PartialAggregationEmitter` SPI in
`io.onde.sdk.pro.aggregation`, the `DefaultPartialAggregationEmitter`
production implementation, and the `AggregationProducerProcessor`
wire-up that fires `emitPartial(...)` after every persisted checkpoint
and once per replay during `recover()`. The default emitter routes
through `OndeRuntime.emitLifecycle(...)` — the same seam D47.1c
shipped for the F-16 closure — keeping all lifecycle event flows
through one entry point.

Two ordering rules locked at the spec level:

* **D44.8 — checkpoint-then-emit.** `AggregationProducerProcessor`
  calls `emitPartial(...)` ONLY AFTER `PartialAggregationStore.put(state)`
  returns successfully. Emit failures log/meter and continue; the
  checkpoint is the durable source of truth, the lifecycle event is
  observation. Failure-mode contract identical to F-17 D50.7
  (anchor emission) and F-16 D47.2c (consumer.error halt-asymmetry).

* **D44.9 — restart-replay byte-determinism.** A restart that
  re-loads the partial from RocksDB and re-emits via `recover()`
  produces a byte-identical `AggregationPartial` proto payload to the
  original emission. Determinism anchors on `aggregation_id` (from
  `correlationKey()`), `received_hash` (from the just-arrived event
  on the live path or the lex-sorted last folded input hash via the
  new `PartialState.foldedInputHashes()` accessor on the recover
  path), `waiting_for` (declared input order minus already-folded),
  and `partial_state` (the internal `OndeEventCodec`-based on-disk
  encoding from D44.5 — same codec, two transport layers).

The on-disk checkpoint format from D44.5 is UNCHANGED — format
version 1 stays. `PartialState.foldedInputHashes()` is an in-memory
derived accessor; the hashes are reconstructable on decode because the
full `OndeEvent` per slot was already encoded.

`AggregationProducerProcessor.Builder.partialEmitter(...)` defaults to
`PartialAggregationEmitter.noop()` for backward compat — pre-09.07.1.3
call sites and tests continue to work without passing an emitter.

**Validation.** `onde-sdk-java-pro` test count 153 → 157 (four new
tests in `AggregationPartialEmissionTest` exercising the four
contracts above); existing 153 tests stay green; F-16/F-17 wiring
intact. No on-disk format change, no wire-format change to existing
events, no cross-impl harness fixture refresh required.

**Tag.** Not cut in 09.07.1.3. Tagging policy unchanged.

**v3.1.4 → v3.1.5 (2026-05-11) — F-19 closure: witness-side anchor scaffolding removed (prompt 09.07.6, comprehensive production-wiring audit)**

Closes the F-19 finding surfaced by the prompt 09.07.6 comprehensive
production-wiring audit Phase 2. The witness-side D50 anchor
scaffolding shipped in 09.14 Phase 4 (`AnchorEmitter`,
`ChainHeadProvider`, `TsaClient`, `HttpTsaClient`,
`TimeAnchorScheduler`, `TimeAnchoringConfig` — all under
`io.onde.witness.core.anchor`) was declared as production-grade SPIs
but never had production implementations and was never wired into
`WitnessServerApplication.run(...)`. Same shape as the original F-17
finding before D50.7 closed it on the Store side.

Inspection during this audit established that wiring the witness-side
scheduler is structurally blocked at the v0.1.0 OWP file format
(`OWP_SPECIFICATION.md` v1.1.2): witness output files do NOT carry a
per-leaf `schema_hash` field, so anchor leaves emitted into the
Witness pipeline cannot be discovered by `OwpVerifier` or
`Rfc3161AnchorVerifier` from a witness `.owp` file. The Witness model
relies on file-level signatures over a Merkle tree of opaque payload
leaves; the per-event `schema_hash` discriminator that lets the Store
verifier recognise `EXTERNAL_TIME_ANCHOR` leaves does not exist on
the witness path.

Per the prompt 09.07.6 rule "either wire it or delete it", and given
that wiring would require a non-trivial OWP format bump, the
witness-side scaffolding was **deleted**. v0.1.0 anchoring ships only
on the Store-side (D50.7) where it is end-to-end verifiable. The
spec narrative in §2 was updated to read "periodic anchor scheduler
in Store" (was "in Witness and Store") and to record the F-19
deletion. Re-introduction is scheduled with a witness OWP format
bump (post-MVP, customer-driven).

**Files removed.**

* `onde-witness/witness-core/src/main/java/io/onde/witness/core/anchor/` (entire package — 6 files: `AnchorEmitter`, `ChainHeadProvider`, `HttpTsaClient`, `TimeAnchorScheduler`, `TimeAnchoringConfig`, `TsaClient`).
* `onde-witness/witness-core/src/test/java/io/onde/witness/core/anchor/TimeAnchorSchedulerTest.java`.
* `time_anchoring` YAML stanza, `toTimeAnchoringConfig()` accessor, and `TimeAnchoringSection` / `TsaEndpointSection` records from `WitnessServerConfig`.
* `time_anchoring` example block from `onde-witness/examples/sales-demo/witness-config.yaml`.

**Validation.** `onde-witness` `mvn -pl witness-core,witness-server -am test` passes (40 + 32 tests, 1 SoftHSM environment-skip). No cross-repo references to the removed package remained — checked via `grep -rln "import io\.onde\.witness\.core\.anchor"` returning empty. Store-side anchoring (D50.7) untouched.

**Tag.** Not cut in 09.07.6. Tagging policy unchanged.

**v3.1.5 → v3.1.6 (2026-05-11) — D20 documentation closure (prompt 08.05 verification)**

Closes the long-standing D20 carry-over (Apache `onde-sdk-java` /
`onde-cli` depending on commercial `io.onde:store-server` at compile
time) at the SPEC_DECISIONS layer. The boundary breach itself was
resolved in two earlier prompts and re-verified clean during 08.05;
this patch only updates `SPEC_DECISIONS.md` D20 from open to RESOLVED
and bumps the spec version so the closure is auditable in the
narrative.

How D20 actually closed (recap, no new behaviour in this patch):

1. **07.06 (SDK split, 2026-05-08)** moved `EventProducer` — the
   wrapper that constructed and held
   `io.onde.store.producer.ProducerContext` — from the Apache
   `onde-sdk-java` to the proprietary `onde-sdk-java-pro`. After the
   split, `onde-sdk-java-core` (Apache 2.0) has zero `io.onde.store.*`
   imports and depends only on `ma.aryamind.onde:onde-protocol`
   (re-verified via `mvn -o dependency:tree` during 08.05).
2. **09.03 (LICENSE files, 2026-05-08)** flipped `onde-cli` from
   Apache 2.0 to proprietary commercial per
   `STRATEGY_DECISIONS.md` §S6. The CLI's continued direct
   dependency on `io.onde:store-server` is now commercial →
   commercial — internally consistent, no licence-boundary breach.

Why no `ProducerContext` interface was extracted to `onde-protocol`
(the original D20 plan): post-07.06 there is no Apache 2.0 caller to
consume it, and `ProducerContext.open(...)` wires `SegmentManager`,
`CasStore`, RocksDB, segment paths, and a `KeyPair` directly — a
faithful interface would either omit the factory (forcing every
caller through commercial constructors) or re-expose commercial
types in the supposedly-Apache interface. Either path adds public
API surface to `onde-protocol` for no consumer benefit. D41 / PO.03
already narrowed `ProducerContext.segments()`'s return type to the
new `SegmentDirectory` PUBLIC interface so even commercial-to-
commercial callers do not see internal `SegmentManager` types in
PUBLIC method signatures.

**Validation.** Tests re-run during 08.05: `onde-sdk-java`
(28 / 28, 3 SoftHSM environment-skips), `onde-cli` (84 / 84, 1
skip), `onde-sdk-java-pro` (157 / 157), `onde-store` test counts
unchanged. `mvn -o dependency:tree` in `onde-sdk-java`: no
`io.onde:store-server` in the tree.

**Files changed.** `onde/docs/SPEC_DECISIONS.md` (D20 RESOLVED block
added; original observation retained as historical record),
`onde/docs/onde_technical_spec_v3.0.md` (this entry + version
header),
`onde/docs/findings.md` (08.05 closure record). No code changes
in any of the nine repos — D20 was already structurally closed by
07.06 + 09.03. D6-FINDING-1 (the second item the 08.05 prompt
contemplated) was already RESOLVED at PO.03 / D41 (2026-05-08); no
further action required for D6 in this patch.

**Tag.** Not cut in 08.05. Tagging policy unchanged.

---

**End of specification.**
