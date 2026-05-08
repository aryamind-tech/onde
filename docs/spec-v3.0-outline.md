# Spec v3.0 — Outline + Section Drafts (Phase 2 of prompt 09.04)

This document is the structural skeleton for `onde_technical_spec_v3.0.md`. It contains:

1. **Phase 2 investigation findings** (asks A + B + C from your approval message): the §T1
   formula search, the aggregation test-coverage check, the mTLS shipped-status check.
2. **Golden test vectors** for §3.3 canonical encoding (your Phase 2 ask B), reproducible
   without reading Java code.
3. **The v3.0 outline** — every section heading at every depth with a 2-3 sentence
   description of the content I plan to write.

**No prose has been written for the spec body itself.** Phase 3 (writing prose section by
section) is gated on your review of this outline.

---

## Phase 2 investigations

### Investigation A — search for code matching the WRONG §T1 hash formula

**Ask:** before writing v3.0 §3.3, search for any implementation matching v2.3 §T1's
formula (`SHA256(payload + parent_hash + producer_seq + producer_pub_key)`). If anything
implements it, write a finding; if §T22's formula is exclusive, treat §T1 as a stale artefact
and delete in v3.0.

**Method:** grep across all 13 repos for `producer_seq` / `producerSeq` and for any code
path computing a preimage that takes the public key directly (rather than its 32-byte SHA-256
fingerprint).

**Result:** **zero matches** for `producer_seq` / `producerSeq` anywhere in the codebase.
Every preimage caller goes through `HashComputer.preimage(parentHash, hlc, schemaHash,
producerKeyFingerprint, payload, intendedAfter)` — the §T22-correct formula. Verified
caller list:

| Caller                                                                  | What it does                                                  |
|-------------------------------------------------------------------------|---------------------------------------------------------------|
| `onde-protocol/test/io/onde/protocol/chain/HashComputerTest.java`        | Direct invariant tests of the preimage algorithm              |
| `onde-protocol/main/io/onde/protocol/codec/OndeEventCodec.java`         | Canonical event serializer                                    |
| `onde-verify/main/io/onde/verify/chain/ChainVerifier.java`              | Independent re-derivation for verification                    |
| `onde-verify/test/io/onde/verify/chain/ChainVerifierTest.java`          | Verifier conformance tests                                    |
| `onde-sdk-java/main/io/onde/sdk/EventSigner.java`                       | The Apache 2.0 reference signer (post-07.06.2)                |
| `onde-sdk-java/test/io/onde/sdk/EventSignerSmokeTest.java`              | Signer round-trip test                                        |
| `onde-store/main/io/onde/store/producer/ProducerContext.java`           | Producer-side write path                                      |
| `onde-store/test/io/onde/store/SingleNodeProducerIntegrationTest.java`  | End-to-end integration                                        |

**Finding for v3.0.** The wrong §T1 formula is a documentation-only stale artefact. **Safe
to delete in v3.0** without code-side remediation. No follow-up code finding required. The
v3.0 spec will state the corrected algorithm in §3.3 with the byte layout and golden
vectors below.

---

### Investigation B — Aggregation test coverage (T11/T12/T13 disposition)

**Ask:** read the Store test suite. If aggregation has test coverage in Store, keep T11/T12/T13
tightened to what tests verify; if architectural intent only, move to §13.

**Method:**
- Searched `onde-store/store-server/src/{main,test}` for any `*Aggregat*` source or
  `Aggregation` keyword usage.
- Cross-checked `onde-sdk-java` (Apache core) and `onde-sdk-java-pro` (proprietary) for
  aggregation runtime.

**Result:**

| Module                    | Aggregation surface                                                                                                  | Tests |
|---------------------------|----------------------------------------------------------------------------------------------------------------------|------:|
| onde-store (store-server) | **none** — zero aggregation source files in `main/` or `test/`                                                      |   0   |
| onde-sdk-java (core)      | `io.onde.sdk.annotations.OndeAggregationProducer` — declarative annotation only, no runtime                          |   0   |
| onde-sdk-java-pro         | `AggregationProducerProcessor`, `AggregationHandler`, `PartialAggregationStore` (RocksDB-backed) + 1 test class       |   1+  |

**Finding for v3.0.** The aggregation runtime is in `onde-sdk-java-pro`, which itself is a
**post-MVP placeholder repository** per `STRATEGY_DECISIONS.md` §6. The annotation contract
(`@OndeAggregationProducer`) is shipped in core, but the runtime that interprets it is not
shipped at v0.1.0.

**Per your gate ("if aggregation has test coverage [in Store v0.1.0], keep the chapters")**:
Store has zero aggregation coverage. Apply the second branch — **move T11/T12/T13 to §13
"Out of MVP scope"**, with one paragraph noting:
- The annotation contract (`@OndeAggregationProducer`) ships in `onde-sdk-java-core`.
- The runtime processor + 27-test placeholder ship in `onde-sdk-java-pro` (post-MVP).
- The protocol-level mechanics (compound events, intended_after) that aggregation builds on
  ship in `onde-protocol` v0.1.0 and are documented in §3 + §T22.

This means a customer building greenfield with v0.1.0 cannot use the `@OndeAggregationProducer`
annotation effectively — there is no runtime to interpret it. v0.1.0 ships the protocol
substrate; the aggregation product layer is post-MVP.

---

### Investigation C — mTLS shipped status

**Ask:** verify against the Store and Witness server code whether mTLS is enforced on any
internal endpoint. If shipped, keep §T28 tightened to actual behaviour; if partial/unshipped,
move to §13.

**Method:** read `OndeNodeServer`, `OndeNodeServerConfig`, `OndeNodeMain`, `BackupNodeServer`
for actual TLS wiring; check tests for `tlsEnabled(true)` usage.

**Result:**

```java
// onde-store/store-server/src/main/java/io/onde/store/OndeNodeServer.java:258-261
if (config.tlsEnabled()) {
    throw new IllegalStateException(
        "TLS support is not yet wired up — set tlsEnabled=false for dev or wait"
        + " for the mTLS prompt");
}
```

Every test path uses `.tlsEnabled(false)` (verified in
`ThreeNodeClusterIntegrationTest.java`). The config field exists; the parameter is plumbed
through `OndeNodeMain → OndeNodeServerConfig.Builder`; but the actual TLS wiring **throws**
on startup if `tlsEnabled=true`.

What IS shipped at v0.1.0:

| Capability                                                            | Status                                          |
|-----------------------------------------------------------------------|-------------------------------------------------|
| Per-node ECDSA P-256 identity (`NodeIdentity`)                        | Shipped — generates / loads / signs              |
| Event-level ECDSA P-256 signing (`EventSigner` in onde-sdk-java-core) | Shipped (since 07.06.2)                          |
| Event-level signature verification (`SignatureVerifier`)              | Shipped (in onde-verify)                         |
| Node-to-node mTLS handshake on cluster join                          | **NOT SHIPPED** — startup throws if enabled      |
| Node-to-node certificate exchange / trust store / rotation           | **NOT SHIPPED** — `node-trust` log not implemented |

**Finding for v3.0.** Production multi-node deployment without transport-layer mTLS is
single-network or VPN-protected per the v0.1.0 deployment guidance. Full mTLS is **post-MVP**.

**Per your gate ("if partial/unshipped, move to §13")**: move the §T28 mTLS portion to §13.
**Keep §T28 itself** for the parts that ARE shipped: the event-level cryptographic primitives,
the `NodeIdentity` per-node key, the producer-key fingerprint scheme, the schema_hash
binding. Replace the §T28 mTLS section with a one-paragraph forward note pointing at the §13
post-MVP entry.

This finding is also documented in v3.0's `findings.md` resolution section so security
reviewers know mTLS is on the roadmap, not silently absent.

---

## Golden test vectors for §3.3

Your Phase 2 ask B: at least one canonical golden vector with concrete field values, the
preimage bytes in hex, and the resulting SHA-256 hash, formatted so a Python or Go
implementer can reproduce byte-for-byte without reading Java source.

**I produced two vectors** (one minimal, one stress). Algorithm verified against
`HashComputer.preimage()` by code inspection. The Python that generated these is included in
v3.0 §3.3 as a *non-normative reference* implementation.

### Canonical algorithm (normative)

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

Where:
- `parent_hash` is 32 zero bytes for genesis events.
- `hlc` is the producer's hybrid logical clock value at write time. Negative values are
  legal (two's-complement encoding); `−1` encodes as `ff ff ff ff ff ff ff ff`.
- `schema_hash` is the SHA-256 of the canonical proto bytes of the event's schema. The
  well-known `ContentRefSchema.SCHEMA_HASH` flips the event into by-reference payload mode
  per §5.2.
- `producer_key_fingerprint` is the SHA-256 of the producer's DER-encoded
  `SubjectPublicKeyInfo` (per `KeyFingerprint.fingerprint(PublicKey)`). It is **NOT** the
  raw public key.
- `intended_after_total_bytes` MUST equal `len(intended_after) × 32`. Implementations that
  emit a different value produce mis-hashed preimages.
- `payload_length` is the byte length of `payload`; for inline events, the application bytes;
  for by-reference events (§5.2), the canonical protobuf encoding of `ContentRef`.

The first four fields are fixed-size and concatenate without length prefixes. Only
`intended_after` and `payload` are length-prefixed.

### Vector A — genesis parent, no intended_after, inline payload

**Inputs:**
```
parent_hash              = bytes(32)                  // 32 zero bytes (genesis sentinel)
hlc                      = 1234567890123              // signed int64 ≥ 0
schema_hash              = 0x01 0x02 ... 0x20         // 32 bytes [0x01..0x20]
producer_key_fingerprint = 0x40 0x41 ... 0x5f         // 32 bytes [0x40..0x5f]
payload                  = "hello world" UTF-8        // 11 bytes (0x68 0x65 0x6c 0x6c 0x6f 0x20 0x77 0x6f 0x72 0x6c 0x64)
intended_after           = []                         // count = 0, total_bytes = 0
```

**Preimage (123 bytes, hex):**
```
00000000000000000000000000000000
00000000000000000000000000000000
0000011f71fb04cb0102030405060708
090a0b0c0d0e0f101112131415161718
191a1b1c1d1e1f2040414243444546474
8494a4b4c4d4e4f50515253545556575
8595a5b5c5d5e5f000000000000000b
68656c6c6f20776f726c64
```

(linebreaks for display only — the actual byte sequence is contiguous)

**SHA-256(preimage) = event hash:**
```
21d1f9a9158537e13317990f95942f710ee272cd71faf88e0a6d7e08b063b573
```

### Vector B — non-genesis parent, two intended_after entries, longer payload

**Inputs:**
```
parent_hash              = 0102030405060708090a0b0c0d0e0f10
                           1112131415161718191a1b1c1d1e1f20
hlc                      = -1                         // signed int64; two's-complement = 0xFFFFFFFFFFFFFFFF
schema_hash              = a0a1a2a3a4a5a6a7a8a9aaabacadaeaf
                           b0b1b2b3b4b5b6b7b8b9babbbcbdbebf
producer_key_fingerprint = c0c1c2c3c4c5c6c7c8c9cacbcccdcecf
                           d0d1d2d3d4d5d6d7d8d9dadbdcdddedf
payload                  = "The quick brown fox jumps over the lazy dog" UTF-8  // 43 bytes
intended_after           = [
  e0e1e2e3e4e5e6e7e8e9eaebecedeeeff0f1f2f3f4f5f6f7f8f9fafbfcfdfeff,
  1111111111111111111111111111111111111111111111111111111111111111
]                                                     // count = 2, total_bytes = 64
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

### Implementation notes

- **Endianness.** All multi-byte integers are big-endian. Java's `DataOutputStream.writeLong`
  and `writeInt` produce big-endian. Python `struct.pack(">q", …)` and `struct.pack(">i", …)`
  match. Go `binary.BigEndian.PutUint64` / `PutUint32` match (with appropriate signed
  conversion for negative HLC values).
- **Signed-vs-unsigned.** Both length fields and HLC use **signed** Java types. In practice
  intended_after_total_bytes and payload_length are non-negative (Java throws if
  intended_after × 32 > Integer.MAX_VALUE), but implementations should still serialize using
  big-endian two's-complement to match Java semantics for any future negative use.
- **Cross-impl test.** A Python or Go implementation that produces the two preimage hex
  strings above for the listed inputs is conformant. Any byte-level divergence is a spec
  violation, NOT an implementation bug — the prose is precise enough that disagreement means
  the prose is wrong.

These vectors will be embedded in v3.0 §3.3 and committed to
`onde-verify-python/tests/fixtures/canonical-preimage-vectors.json` (or equivalent) for
automated cross-impl tests in 09.06.

---

## v3.0 outline

The numbering follows the prompt's proposed outline (§1–§14 + appendices) with adjustments
where the drift report identified missing sections or different chunking. Each entry is the
final v3.0 heading with 2-3 sentences describing what the section covers — content is not
written yet.

### §1 Introduction

#### §1.1 What is Onde
Single-paragraph product framing: cryptographic notarization of distributed events with
infrastructure-free verification. Three deployment tiers per `STRATEGY_DECISIONS.md` S13.
No marketing copy; just enough framing to set context for the spec.

#### §1.2 Onde acronym: Open Notarization for Distributed Events
One paragraph locking the acronym (S1). Used throughout the rest of the spec; first
appearance is here.

#### §1.3 Trust model: verify independently, no vendor trust required
The load-bearing commitment behind every license, distribution, and protocol decision: any
party with the public key can verify any `.owp` proof file without trusting Aryamind, the
producer, or any running infrastructure. Two-paragraph elaboration with a forward reference
to the full distribution model in §10.

#### §1.4 Document scope and audience
Who this spec is for: developers, architects, technical reviewers, third-party implementers.
What's in scope (protocol, format, modules, crypto, distribution model). What's out of scope
(marketing, legal terms, customer onboarding, attorney-reviewable templates) with a pointer
to where each lives.

#### §1.5 Versioning and stability commitments
Pre-1.0 caveat (S16); 1.0.0 commitments (S17); spec compatibility commitment (S18). Per-module
public-API definitions enumerated. Cross-reference to `docs/VERSIONING.md`.

### §2 Modular Architecture

#### §2.1 Module taxonomy
One-paragraph summary of the 13-repo bundle (10 production modules + onde-verify-python +
meta-repo). Cross-reference to `STRATEGY_DECISIONS.md` §6 for the canonical per-module table
(license, distribution, MVP status). The spec body lists the modules by **technical role**
(protocol / verification / SDK / store / witness / supporting) rather than re-printing the
strategic table.

#### §2.2 License gradient
The two-layer gradient (Apache 2.0 open + proprietary commercial). Why open verification is
strategic: collapses vendor-lock-in objection. Cross-reference to `STRATEGY_DECISIONS.md` S5
for full rationale.

#### §2.3 Module dependency rules (license boundary direction)
The one-way arrow: Apache 2.0 modules depend only on other Apache 2.0 modules; proprietary
modules MAY depend on Apache 2.0 modules but never the reverse. Verified post-PO.03 by
Signal A audit (zero `io.onde.store.*` imports in `onde-sdk-java-core`).

#### §2.4 GroupId convention `ma.aryamind.onde`
Open-layer artifacts publish to Maven Central under `ma.aryamind.onde:*`. Proprietary
modules retain pre-migration `io.onde:*` for private channel artifacts. Reasoning + the
verified-by-DNS-TXT-on-aryamind.ma claim.

### §3 Onde Protocol

#### §3.1 Event structure
The `OndeEvent` record: `parent_hash`, `hlc`, `schema_hash`, `producer_key_fingerprint`,
`payload`, `producer_signature`, `intended_after`. Each field's purpose, type, and
constraints. Two pages.

#### §3.2 Cryptographic chain construction
How `parent_hash` links events into a chain. Genesis sentinel (32 zero bytes). Chain-break
detection. Invariant I2 (no chain break after ack). Cross-reference to §4 (Merkle tree) for
the per-segment summarisation.

#### §3.3 Canonical encoding (normative)
**The byte-precise preimage layout** (the algorithm above). Implementation notes for
endianness, signedness, and cross-language correctness. **Both golden vectors** (Vector A +
Vector B) embedded inline. **Non-normative Python reference** included as a code block (the
algorithm reproduced from the script that generated the vectors). This section is the
load-bearing input for 09.06 (Python cross-impl) — must be unambiguous.

#### §3.4 Signature scheme: ECDSA-P256
The signing algorithm (`SHA256withECDSA` per JCA), DER encoding, the relationship between
preimage and signature scope, and the mandatory verification flow. Worked example: take a
preimage from §3.3, sign it, verify it.

#### §3.5 Hybrid Logical Clock semantics
What the `hlc` int64 means: monotonic per-producer, near-real-time but not authoritative,
two's-complement signed. Why HLC and not strict wall-clock or strict logical clock.

#### §3.6 Producer identity and key management
Producer key generation (ECDSA P-256), DER encoding, the `producer_key_fingerprint` (32-byte
SHA-256 of DER SubjectPublicKeyInfo). How rotation works. Forward reference to §3.7 for
revocation.

#### §3.7 Lifecycle events (schema migrations, key revocation, producer registration)
The protocol-level event types: `schema.evolved`, `key.compromised`,
`producer.registered/suspended/decommissioned`, etc. The event-type taxonomy that ships in
`onde-protocol`. Forward reference to T14/T15 detailed protocols.

### §4 OWP File Format

#### §4.1 File structure
The `[OWP1 magic 4B][CBOR header][protobuf payload]` layout per `OWP_SPECIFICATION.md`. Why
CBOR for the header (interop, tooling), why protobuf for the body (schema evolution).

#### §4.2 Segment rotation rules
When a Witness rolls a new `.owp` file: time-based, size-based, manual via CLI. Effect on
verification (each `.owp` is self-contained).

#### §4.3 Verification levels (chain-only vs full content)
Three verification depths: chain integrity only (proof against tampering), chain +
signatures (proof of producer attribution), chain + signatures + content (proof against
substitution). Which depth which customer needs.

#### §4.4 Backward compatibility commitments
v3.0+ verifiers must accept v3.0+ `.owp` files (S18). v0.1.0 wire format is frozen by
`OWP_SPECIFICATION.md` v1.0.0 (D26).

### §5 Payload Modes

#### §5.1 Inline payload (default)
The mode every event uses unless the schema_hash flips it. Simplest case; payload bytes are
the application bytes.

#### §5.2 By-reference payload (PM.01, shipped in v0.1.0)
The dual-payload-mode work confirmed shipped per Othman's 09.04 confirmation. Mode discovered
from `schema_hash == ContentRefSchema.SCHEMA_HASH`. Payload bytes are the canonical
protobuf encoding of `ContentRef { uri, content_hash, content_size, content_type }`. The
hash chain is unchanged — only the meaning of payload bytes differs. Cross-reference to
`audits/spec-v2.4-changelog.md` and SPEC_DECISIONS D32–D40.

#### §5.3 Choosing between modes
Three workload categories per the v2.4 changelog: small structured events (inline default),
large content events / customer-storage-of-record / privacy sovereignty (by-reference).
Pricing/operational implications.

### §6 Onde Verify

#### §6.1 Open-source verification library (Apache 2.0)
The `onde-verify` Java library. Maven coordinates `ma.aryamind.onde:onde-verify`. Public API:
`ChainVerifier`, `SignatureVerifier`, `MerkleTree`, `OwpVerifier`. No server dependencies.

#### §6.2 CLI tool
The `onde-verify-cli.jar` shaded artifact. CLI invocation, exit codes, output formats
(text + JSON), verbosity flags.

#### §6.3 WASM verifier (browser-based)
`onde-verify-wasm`: Rust crate compiled via `wasm-pack`, hosted at `verify.aryamind.ma`. Drag-
and-drop UX, no upload, no analytics. D29 rationale (Rust over Java→WASM for bundle size +
toolchain maturity).

#### §6.4 Verification result format
`VerificationResult` proto fields. Verdict semantics (VERIFIED / PARTIAL / FAILED). Per-check
attribution.

#### §6.5 Cross-implementation: Python reference verifier
`onde-verify-python` is a validation-gate test artifact, not a customer product. It exists
to keep the spec implementable. The v0.1.0 Python verifier ships only the dual-mode primitives
(D38); full verifier in 09.06.

### §7 Onde SDK Java Core (Apache 2.0)

#### §7.1 EventSigner — basic ECDSA-P256 signing primitive (open reference)
Moved to Apache 2.0 in 07.06.2 (2026-05-08). The reference primitive every alternate-language
producer must produce byte-compatible signatures against. Simple API: takes a preimage, returns
a DER-encoded ECDSA signature. Cross-reference to §3.3 (preimage) and §3.4 (signature
algorithm).

#### §7.2 Event builders
The `OndeEvent` record's compact constructor + builder helpers in core. What the SDK
constructs vs what the protocol type defines (the SDK is a thin convenience wrapper).

#### §7.3 Canonical serialization
The `OndeEventCodec` — wire format on chain. Cross-reference to the by-reference payload
case in §5.2.

#### §7.4 Signature verification of own events
`SignatureVerifier` round-trip: producer signs, producer can verify its own signature with
its public key. Useful in tests and for self-audit.

### §8 Onde Witness (proprietary, commercial)

#### §8.1 Architecture
Four modules: `witness-core` (SPI + default filesystem writer), `witness-sink-s3` (S3
output), `witness-server` (deployable), `witness-cli` (manual invocation). Per-adapter Docker
images (D25, D31). Adapter selection build-time; output sink runtime.

#### §8.2 Configuration schema
Cross-reference to `onde-witness/docs/configuration.md` for the YAML reference. Spec body
covers the design intent: identity, log, input adapter, output sink, rotation policy.

#### §8.3 Use case: existing-Kafka audit trail wedge
The Witness wedge sales motion (S12). What customers integrate, what changes, what doesn't.

#### §8.4 Operational guarantees and SLAs
Per-instance availability commitment (TBD per pilot agreement), throughput, latency,
durability. Reference to `STRATEGY_DECISIONS.md` for distribution-channel commitments.

### §9 Onde Store (proprietary, commercial)

#### §9.1 Architecture
The full Native Mode deployment. Multi-node: primary + backups, etcd coordination, SYNC
replication, fenced handover. Single-region for v0.1.0; multi-region post-MVP.

#### §9.2 Public API surface (`io.onde.store.*` vs `io.onde.store.internal.*`)
Per D6 / D41 (PO.03). 36 PUBLIC API types; 44 INTERNAL implementation types. Cross-reference
to `onde-store/docs/api-classification-FINAL.md` for the per-type table. Mention the three
narrow interfaces (`SegmentDirectory`, `MultiBackupStatus`, `OndeEventProtoCodec`) that
keep public method signatures clean of internal types.

#### §9.3 Causal ordering enforcement
How `intended_after` is enforced in the consumer reorder buffer. Modes per v2.3 §T10. Note
that the consumer-side runtime is in `onde-sdk-java-pro` (post-MVP).

#### §9.4 Lineage and aggregation guarantees
What v0.1.0 ships (compound events + intended_after on the chain) vs what's deferred to
SDK Pro (consumer reorder buffer, aggregation processor). One paragraph each; full detail of
the post-MVP aggregation is in §13.

#### §9.5 Use case: greenfield ordering/lineage wedge
The Store wedge sales motion (S12). What customers integrate (SDK), what they get (causal
ordering, durability, witness on-demand).

#### §9.6 Operational guarantees and SLAs
Three-node cluster availability, write throughput, fsync mode trade-offs, replication
latency. Reference to `docs/operations.md` and the Store deployment guide.

### §10 Distribution model

#### §10.1 Open layer: Maven Central + public GitHub + GitHub Releases
`ma.aryamind.onde:*` artifacts publish to Maven Central post-validation-gate (S11).
GitHub Releases hosts the `onde-verify-cli.jar` shaded binary. Static site at
`verify.aryamind.ma`.

#### §10.2 Commercial layer: private direct delivery only
Private container registry per-customer, OR signed tar archive. Both GPG-signed with the
release key `4E31F70388F04EA8`. No self-service; pull credentials provisioned per pilot.

#### §10.3 Explicit non-distribution
**No public Docker Hub at any tier.** **No Maven Central for commercial modules.** **No
public-tier free download of commercial.** Three-paragraph rationale for each (S10).

#### §10.4 GPG signing key fingerprint
`4E31F70388F04EA8`. The `gpg --verify` flow customers use to authenticate downloaded
artifacts. Cross-reference to `onde-protocol/docs/release-gpg-key.md`.

### §11 Versioning and stability

#### §11.1 Semantic versioning policy
Standard semver per `docs/VERSIONING.md`. The pre-1.0 caveat. The 1.0.0 commitments. The
6-month minimum notice for major bumps.

#### §11.2 Public API stability commitments per module
Per-module table: `onde-protocol` (every public type), `onde-verify` (every public type),
`onde-sdk-java-core` (every public type excluding `io.onde.sdk.pro.*`), `onde-store` (every
public type in `io.onde.store.*` excluding `io.onde.store.internal.*`), `onde-witness` (YAML
config schema + .owp output format).

#### §11.3 Spec compatibility (v3.0+ verifiers must accept v3.0+ .owp files)
S18. The spec major version's compatibility window. Why the wire format aims for
backward-compatible major bumps (long-term verifiability of archived proofs).

### §12 Compatibility and interop

#### §12.1 Cross-version compatibility
Forward and backward compatibility rules between protocol minor versions. The `version`
field in `OndeWitnessProof`.

#### §12.2 Cross-language compatibility
The reference set: a Python or Go implementation that conforms to §3.3 / §3.4 produces
byte-identical preimages and signatures the Java reference accepts. Test corpus
(`onde-verify-python/tests/fixtures/`) is the conformance harness.

#### §12.3 Reference implementations
Java (production: `onde-protocol`, `onde-verify`, `onde-sdk-java-core`). Rust (verifier:
`onde-verify-wasm`). Python (test artifact: `onde-verify-python`). Status of each.

### §13 Out of MVP scope

One section per deferred feature, one paragraph each, with explicit "post-MVP, customer-
driven" framing. The deferred surface that previously had detailed v2.3 sections moves here:

#### §13.1 Onde Connect (cross-organization protocol)
Spec sketch retained: `.onde` contact cards, gRPC trust handshake, cross-org consumer
routing. Not shipped at v0.1.0 — `onde-connect` is a placeholder repo per S13.

#### §13.2 Onde Contracts (deterministic verifiable execution)
Specialty post-MVP module. Smart-contract-style commitments with cryptographic execution
proofs. Not shipped at v0.1.0.

#### §13.3 Multi-region replication
v2.3 §T6 cross-region observable bounded async. Post-MVP — single-region only at v0.1.0.

#### §13.4 Postgres CDC adapter (and other Witness inputs)
Kafka is the only adapter at v0.1.0. Postgres CDC, S3 polling, webhooks, etc. activate
post-MVP customer-driven.

#### §13.5 Python/Go SDKs as products
The Python verifier exists as a validation-gate test artifact, NOT a customer SDK. Customer-
facing Python and Go SDKs are post-MVP.

#### §13.6 Verifiable read replicas + native S3 tiering (former §T20)
v2.3 §T20's detailed protocol (~120 lines). Post-MVP. The design lives in a separate
post-MVP design doc; one-paragraph summary here.

#### §13.7 Event query index (former §T9)
v2.3 §T9. Post-MVP.

#### §13.8 AutoPartition mode (former §T21)
v2.3 §T21. Post-MVP.

#### §13.9 Aggregation runtime (former §T11/T12/T13)
**Per investigation B.** The annotation contract (`@OndeAggregationProducer`) ships in
`onde-sdk-java-core` (Apache 2.0). The runtime processor + RocksDB-backed
`PartialAggregationStore` ship in `onde-sdk-java-pro`, which is itself a post-MVP placeholder.
Customers cannot use aggregation effectively at v0.1.0. The exactly-once semantics from v2.3
§T12 hold for the runtime when it ships; v0.1.0 has no implementation to test against.

#### §13.10 Node-to-node mTLS
**Per investigation C.** v0.1.0 ships event-level ECDSA cryptography (signing, verification,
fingerprint binding) but does NOT ship transport-layer mTLS for cluster communication.
Production deployment relies on private network or VPN isolation. Full mTLS handshake +
certificate rotation + node-trust log is post-MVP.

#### §13.11 Public Transparency Mode
v2.3 §T16. Removed entirely from v3.0 body per your decision. One sentence here for
historical traceability: "Public Transparency Mode (v2.3 §T16) is removed from the v3.0 spec
body. If a customer drives the requirement, it returns as a separate Onde Transparency
module in a future spec revision."

### §14 Appendices

#### Appendix A: Module-to-Repository mapping
Cross-reference to `STRATEGY_DECISIONS.md` §6. **Not duplicated** in spec body per your
decision. One-paragraph pointer + the two columns the spec needs (Module, Repository) for
self-contained reading.

#### Appendix B: Decision log references (D13–D41)
Cross-reference table mapping every spec section back to the SPEC_DECISIONS.md entry that
drove it. Auditor traceability.

#### Appendix C: Glossary
Definitions for: HLC, fingerprint, preimage, chain hash, segment, anchor, attestation,
Native Mode, External Mode, durability levels (REGIONAL / DEGRADED / WRITE_BLOCKED), causal
context, intended_after, lifecycle event, .onde contact card, .owp proof file, Witness
proof, validation gate.

#### Appendix D: Change history (v2.3 → v3.0)
Cross-reference to `spec-v2.3-to-v3.0-changelog.md` (Phase 4 deliverable). One paragraph
summary + link.

---

## Sections preserved from v2.3 (kept substantially intact)

These v2.3 sections remain in v3.0 with light updates only (class renames where D41 moved
types to internal packages, removal of "week-N" status notes, removal of OndePulse references):

| v2.3 Section                            | v3.0 location              | Update treatment                                        |
|-----------------------------------------|----------------------------|---------------------------------------------------------|
| T2 Formal System Model                  | folded into §3 / §9.1      | Rename `onde-server` → `onde-store`; remove gossip ring weekly notes |
| T3 Fault Model                          | §9.1                        | No change                                               |
| T4 Explicit Guarantee Model             | §9.1 / §9.6                 | No change                                               |
| T5 Write Path                           | §9.1                        | Light: cross-reference D41 internal/* package move      |
| T6.Y Operational Guards                 | §9.6                        | Light: cite `DiskSpaceGuard`, `NodeHealthState`, `PrimarySelfCheck` as PUBLIC |
| T8 Consumer Read Path                   | §9.1                        | Light: PullHandler is internal; ReadCache is public      |
| T15 Migration                           | §9.4 / §3.7                 | Light: class rename to `internal.migration.*`            |
| T17 Semantic Tagging                    | §9.4                        | No change; `TagRegistry` remains public                  |
| T18 Read Cache + Write Throttle         | §9.1                        | No change                                               |
| T18.5 Segment Merkle Trees              | §4.1                        | Light: SegmentMerkleTree internal, MerkleTree public     |
| T19 Key Revocation                      | §3.7                        | Light: class rename to `KeyCompromise*`                  |
| T22 CompoundEvent (incl. T22.5)         | §3.1 / §3.3                 | Keep T22.5 verbatim; codec in core, write builder in pro |
| T23 Rejected Quorum                     | §13 sidebar or omit          | Decision: keep as a one-paragraph "design alternatives considered" sidebar, or omit. Recommendation: omit (rationale in SPEC_DECISIONS) |
| T24/T25 Self-Describing / Global Graph  | §1.3 / §3.7                 | Light                                                   |
| T26 Schema Registry                     | §3.7                        | Light: class rename                                     |
| T29 etcd                                | §9.1                        | Light: EtcdCoordinator internal, CoordinationStore public |
| T31 Witness Analysis Extensions         | §6 / §8.1                   | Update per D28 field-6 placement + AnalysisSummary aggregator |
| T32 Component Stack                     | §9.1 (compressed)            | Major: drop the "Lines" column; add RocksDB; remove OndePulse |
| T33 Developer Experience                | §7                           | Major: split annotation surface (core, shipped) vs runtime processors (pro, placeholder) |
| T34 Reference Architecture              | §9.6                        | Major: replace module-taxonomy block with cross-reference; keep deployment specs; technical-only Day-One Checklist |

---

## Open structural decisions

Three structural questions where I'd like your call before writing prose:

**Q1. Where do the v2.3 §T31 Witness Analysis Extensions go?**
Currently sketched into §6 Verify and §8.1 Witness. The analysis extensions cover both
verifier-side interpretation (`AnalysisSummary` aggregator) and witness-side generation. Two
options:
- (a) Single section in §6 covering generation + interpretation, with §8 referencing it.
- (b) Split: generation in §8.1, interpretation in §6.4.
- Recommendation: **(b)** — matches the actual code split and the per-module purpose framing.

**Q2. Where do v2.3's "T23 Rejected Alternatives" sit in v3.0?**
v2.3 §T23 documents the rejected fastest-ack quorum design. Three options:
- (a) Keep as a one-paragraph "design alternatives considered" sidebar in §9.1.
- (b) Move to SPEC_DECISIONS.md as its own decision entry, omit from spec body.
- (c) Omit entirely (the rationale lives in V2.3-era audit docs).
- Recommendation: **(c)** — the spec body is for what shipped, not what was rejected. Audit
  trail lives in audits/.

**Q3. Should §13 "Out of MVP scope" be one consolidated section or 11 separate sub-sections?**
Currently planned as 11 sub-sections (§13.1 through §13.11), one paragraph each. Alternative:
single §13 with a compact table listing each deferred feature.
- Recommendation: **table format** for compactness; if a customer needs detail on a specific
  deferred feature, the table entry links to a separate post-MVP design doc.

---

## What's NOT in this outline

- **No prose for any section body.** Every entry above is a 2-3 sentence description of what
  the section will contain — not the section itself.
- **No grep-replace sweeps applied yet.** The 8 cross-cutting sweeps from the drift report
  (module names, license, URLs, domains, groupIds, status) execute during prose writing in
  Phase 3, not as a separate pass.
- **No commit yet.** This document and the Phase 2 investigation findings are uncommitted in
  the working tree, awaiting your structural review.

## Awaiting your decisions before Phase 3

1. The three open structural questions Q1 / Q2 / Q3 above.
2. Any restructuring of the outline you want before I commit to writing prose.
3. Confirmation of the §3.3 golden-vector format (currently inline in the spec body; an
   alternative is to keep the prose narrative in the spec and put the actual hex bytes in a
   companion JSON fixture file under `onde-verify-python/tests/fixtures/`. Recommendation:
   **both** — inline in spec for self-contained reading, JSON fixture for automated tests).
4. Confirmation that the Investigation A / B / C findings (T1 formula stale; aggregation
   moves to §13.9; mTLS moves to §13.10) are accepted as resolutions.

Once approved, Phase 3 writes the prose section by section. I'll commit after each major
section family (e.g., commit §1 + §2; then §3; then §4 + §5; then §6 + §7; etc.) so you can
review incrementally and the eventual `spec-v3.0` tag has a clean history.
