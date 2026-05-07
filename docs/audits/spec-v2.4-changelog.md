# Spec v2.4 — Dual Payload Mode (PM.01)

Recorded 2026-05-07 during autonomous execution of Prompt PM.01
("Dual Payload Mode (Inline + By-Reference)"). Spec v2.4 is a
backward-compatible additive revision of v2.3 — every v2.3 event
remains valid under v2.4, and v2.4 verifiers accept both v2.3 and
v2.4 events without configuration.

## Summary

Onde events MAY now carry their payload by reference. Producers who
already store content elsewhere (S3, customer DB, document store) can
record an event whose payload field encodes a `ContentRef` (URI +
content_hash + content_size + content_type) instead of the inline
bytes.

The chain hash binding is identical to inline events: the canonical
preimage in `HashComputer` is unchanged. Only the meaning of the
payload bytes differs (raw application content vs canonical encoding
of `ContentRef`).

Mode is recovered from the event's `schema_hash`: events declaring
the well-known `ContentRefSchema.SCHEMA_HASH` are by-reference,
all others are inline. Because `schema_hash` is in the preimage and
the preimage is signed by the producer, an attacker cannot flip an
event between modes without invalidating the signature.

## What changed

### Onde Protocol module (Apache 2.0)

* New proto file `src/main/proto/content_ref.proto` — defines
  `ContentRef` with fields `uri`, `content_hash`, `content_size`,
  `content_type`. Field numbers 1..4; `reserved 100 to 127` matches
  the cheap-vs-expensive evolution pattern used elsewhere.
* New package `io.onde.protocol.content`:
  - `ContentRef` — Java record mirroring the proto.
  - `ContentRefCodec` — magic-prefix (`OCR1`, 0x4F 0x43 0x52 0x31)
    encoder/decoder for the canonical payload bytes.
  - `ContentRefSchema` — well-known `SCHEMA_HASH` derived from the
    proto's FileDescriptorProto bytes at version 1.
  - `PayloadMode` enum — `INLINE` and `BY_REFERENCE`.
  - `OndeContent` — `hash(InputStream)` streaming SHA-256 helper,
    `payloadMode(OndeEvent)`, `contentRef(OndeEvent)`.

The `OndeEvent` record itself is unchanged. The hybrid design keeps
all 16 existing call sites working byte-for-byte and avoids the
binary-compat break that adding new record components would cause
(D32). Mode is observable from `schema_hash`, not from a new
component on the record.

### Onde Verify module (Apache 2.0)

* New package `io.onde.verify.content`:
  - `ContentResolver` — pluggable SPI keyed by URI scheme.
  - `FileContentResolver` (`file://`) — JDK-only.
  - `HttpContentResolver` (`http://`, `https://`) — JDK 11+
    `HttpClient`, no new dependencies.
  - `ContentResolverRegistry` — `ServiceLoader`-driven discovery
    plus pre-pended bundled defaults.
  - `ContentVerifier` — resolves a `ContentRef`, streams the bytes,
    recomputes SHA-256, compares against the declared hash; returns
    a structured `Result`.
  - `ContentResolutionException` — thrown by resolvers on transport
    or size errors.
* New CLI subcommand `onde-verify verify-content` — flags `--uri`,
  `--hash`, `--size`, `--content-type`, `--verbose`. Exit codes:
  0 verified, 1 mismatch, 2 usage error, 3 resolver error.

The default `onde-verify <file.owp>` command is unchanged. Per
SPEC_DECISIONS.md D26 the v1 `.owp` schema does not carry events,
so per-event content verification is necessarily a separate code
path operating against an out-of-band ref source rather than against
the proof file itself.

An `s3://` resolver lives in a separate optional module
`onde-verify-aws` (D32) — keeping the AWS SDK out of `onde-verify`
preserves the dependency-minimal, WASM-portable contract documented
in D29.

### Onde SDK Java (Apache 2.0)

* `EventProducer.WriteRequestBuilder` gains:
  - `.contentRef(ContentRef ref)` — attach a by-reference descriptor
    to the next write.
  - `.contentRef(uri, hash, size, contentType)` — convenience
    overload that constructs the ref inline.
* `.send()` validates that exactly one of `.payload` or
  `.contentRef` was set; routes by-reference writes through the new
  `ProducerContext.writeRefEvent`.

### Onde Store (BUSL 1.1)

* `ProducerContext.writeRefEvent(ContentRef, idempotencyToken,
  intendedAfter)` — write path for by-reference events. Encodes the
  ref via `ContentRefCodec`, overrides the active schema_hash to
  `ContentRefSchema.SCHEMA_HASH` for this single write, otherwise
  reuses the existing CAS / dedup / fsync machinery.
* New package `io.onde.store.content`:
  - `EventContentFetcher` — service-layer surface for the
    `GET /events/{id}/content` API. Looks up an event by hash,
    decodes its `ContentRef`, runs full content verification, and
    returns a structured `Result`.
* The transport binding (gRPC `FetchEventContent` RPC and the REST
  shim) is a follow-up — `EventContentFetcher` is intentionally
  transport-agnostic so those land independently (D32).

### Onde Witness (BUSL 1.1)

* No code change. Witness is transparent to inline vs by-reference
  payloads — `RawEvent.payload` bytes flow into `MerkleTree` leaves
  unchanged, and the `OndeWitnessProof` chain proof has no semantic
  awareness of payload mode. ProofPipeline javadoc is updated to
  document this transparency property.

### Python cross-implementation (Apache 2.0)

* New package `onde-verify-python` (skeleton; full verifier lands in
  09.06).
* `onde_verify.content` provides the dual-mode primitives that match
  the Java reference: `OCR1_MAGIC`, `ContentRef`, `PayloadMode`,
  `encode_content_ref`, `decode_content_ref`, `hash_content_stream`.
* `CONTENT_REF_SCHEMA_HASH` is a placeholder until the cross-impl
  harness pins the value from the Java side; the module's
  `assert_schema_hash_pinned()` raises if the placeholder is still
  in place.

## Verification levels

Spec v2.4 introduces two verification levels for events whose
payload is by-reference:

* **Chain-only** (default) — verify event signature, chain linkage,
  HLC; check that the `content_ref` is well-formed; do NOT fetch the
  referenced content. Use case: fast structural verification when
  the content has been retired but the proof of occurrence is still
  needed, or content fetch is impractical.
* **Full** — chain-only PLUS resolve the URI through the
  `ContentResolver` registry, recompute SHA-256, compare against the
  declared hash. Use case: complete audit, including content
  integrity.

The `onde-verify` CLI's existing `<file.owp>` behaviour is
chain-only by definition (the `.owp` doesn't carry events; D26).
Full verification is exposed via the new `verify-content`
subcommand, which the operator runs against an out-of-band ref
source (or via the `EventContentFetcher` service surface).

## Backward and forward compatibility

* **v2.3 events under v2.4 verifiers**: identical preimage, identical
  hash, identical signature. v2.3 is a strict subset of v2.4 — every
  v2.3 event is a v2.4 inline event with no protocol-level
  difference.
* **v2.4 events under v2.3 verifiers**: by-reference events declare
  `ContentRefSchema.SCHEMA_HASH`, which a v2.3 verifier doesn't
  recognise. Behaviour: the chain still verifies (preimage layout is
  unchanged); the verifier surfaces the payload bytes as opaque, the
  application that decodes them gets the canonical `ContentRef`
  encoding and can choose to upgrade or treat as opaque. Inline v2.4
  events are byte-identical to v2.3 inline events.

## Resolver interface

```java
public interface ContentResolver {
  boolean canResolve(URI uri);
  InputStream resolve(URI uri, long maxBytes) throws ContentResolutionException;
}
```

`maxBytes` is a hard upper bound enforced by both the resolver
(content-length pre-check on transports that expose it) and a
streaming wrapper that aborts before reading past the limit. The
default safety margin is 4 KiB above `ContentRef.contentSize` so
transport-level metadata doesn't trip the limit on tightly-sized
content.

Implementations register via
`META-INF/services/io.onde.verify.content.ContentResolver`. Customer
overrides win over bundled defaults (the `ServiceLoader` pass runs
first; bundled defaults are appended only if no implementation of
the same class is already present).

## Out of scope (unchanged from PM.01 prompt)

* Onde does not become a content store. Customer's existing storage
  is authoritative.
* Onde does not move content. By-reference events reference content;
  they don't transfer it.
* Garbage collection of orphaned content is the customer's
  responsibility.
* Encryption of referenced content is orthogonal — handled by the
  customer's storage layer.
* Content-addressable storage primitives (DHT, CAS) — by-reference
  uses location-addressed URIs, not content-addressed.
