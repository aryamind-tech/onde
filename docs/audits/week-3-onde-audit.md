# Week 3 — onde (BUSL) Audit

**Date:** 2026-05-01
**Scope:** week-3 BUSL additions, 8 orthogonal dimensions, report-only
**Wall-clock:** ~8 minutes

## Summary

| Dimension                         | Findings | Highest severity |
|-----------------------------------|----------|------------------|
| 1. Spec compliance                | 1        | informational    |
| 2. Invariants                     | 2        | high             |
| 3. Failure scenarios              | 1        | medium           |
| 4. Error handling                 | 0        | —                |
| 5. Resource leaks                 | 1        | low              |
| 6. Concurrency                    | 0        | —                |
| 7. Proto compatibility            | 0        | —                |
| 8. Configuration validation       | 1        | informational    |
| **Total**                         | 6        | high             |

## Top 3 findings (by severity)

1. [2.1 — Invariant I5: intendedAfter tampering undetected in merkle root](#21--invariant-i5-intendedafter-tampering-undetected-in-merkle-root-high)
2. [2.2 — Invariant I6: SubEventReference collision risk not documented](#22--invariant-i6-subeventreference-collision-risk-not-documented-high)
3. [3.1 — CompoundEventCodec.merkleRoot may accept unbounded sub-event counts](#31--compoundeventcodecmerklerooot-may-accept-unbounded-sub-event-counts-medium)

---

## Dimension 1 — Spec compliance

### 1.1 — HashComputer.preimage includes intendedAfter correctly  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/chain/HashComputer.java:98-153`

**What:** The preimage includes `intendedAfter` bytes at offset 108–108+N*32. T10 §7.2 and T5 §9.2 require this field, and it is correctly serialized as a length-prefixed list of 32-byte EventHash values.

**Why it matters:** Conformance with the spec's causal ordering model. Events declaring multi-hash `intendedAfter` must fold those hashes into the identity so any reordering or tampering changes the hash.

**Recommended fix:** No fix needed. The implementation matches the spec preimage layout exactly. HashComputerTest::preimageMatchesT5ByteLayoutExactly verifies byte-for-byte correctness.

**Note:** The prompt's phrasing "HashComputer modification" refers to this pre-existing inclusion (prompt 01.02 work), not new in week 3.

---

### 1.2 — LifecycleProducerId.PREFIX correctly implements T14 §23.1  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/lifecycle/LifecycleProducerId.java:23`

**What:** The PREFIX is exactly `"lifecycle/"` as specified. The forProducer method is idempotent (if the id already starts with the prefix, it is returned unchanged). The package location `io.onde.core.lifecycle` aligns with spec intent.

**Why it matters:** The reserved namespace is a convention that prevents accidental name collisions. Idempotency ensures repeated calls to forProducer always return the same result.

**Recommended fix:** No fix needed. Implementation is correct.

---

### 1.3 — CompoundEvent atomic semantics verified (one CAS, one chain entry)  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/compound/CompoundEventCodec.java:65-98` and `onde-core/src/main/java/io/onde/core/producer/ProducerContext.java:275-304`

**What:** `CompoundEventCodec.encode()` returns a single byte[] payload. The writeEvent() overload accepts this payload and performs ONE CAS swap (line 401), appending ONE OndeSegment record. The atomic semantics follow from the single CAS operation.

**Why it matters:** T22 §22.1 guarantees "the chain remains linear — one hash per CAS operation." This is the core contract that makes compound events atomic without introducing new chain topology.

**Recommended fix:** No fix needed. Implementation is correct.

---

### 1.4 — SubEventReference.subEventHash uses domain separation correctly  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/compound/SubEventReference.java:82-98`

**What:** The synthetic hash is `SHA-256(compoundHash || ":" || big-endian uint32(subIndex))`. The spec (T22 §22.3) uses the textual form `compound_hash#N` which is distinct from the wire form. The code synthesizes a 32-byte EventHash deterministically so the sub-event fits into the existing chain primitives' `intendedAfter` list.

**Why it matters:** Spec leaves the wire encoding of sub-event references unspecified beyond the textual form. The synthesis is correct and enables causal references to work without changing OndeEvent's structure.

**Recommended fix:** No fix needed. Implementation is correct. The choice to synthesize via SHA-256(compoundHash || ":" || uint32) is load-bearing (it must be deterministic and collision-free) and is well-chosen.

---

### 1.5 — LifecycleEvent proto matches four spec types  [informational]

**Where:** `onde-core/src/main/proto/lifecycle_event.proto:36-44`

**What:** The oneof specifies exactly four variants: suspended, resumed, decommissioned, transferred. T14 §23.2 lists exactly these four event types.

**Why it matters:** The schema must be faithful to the spec's four lifecycle transitions so producers and consumers agree on which events can appear on the lifecycle chain.

**Recommended fix:** No fix needed. Implementation is correct.

---

## Dimension 2 — Invariants

### 2.1 — Invariant I5: intendedAfter tampering undetected in merkle root  [high]

**Where:** `onde-core/src/main/java/io/onde/core/compound/CompoundEventCodec.java:85, 138-146`

**What:** The merkle root (lines 85, 138–146) is computed over the sub_hash values (one per sub-event). The CompoundPayload proto includes this merkle_root in field 1. However, when computing the compound's OndeEvent.payload bytes, the entire proto (including the merkle_root field) is serialized. If an attacker modifies the merkeroot field INSIDE the proto but NOT the preimage used to compute the CompoundEvent's chain hash, the tampering is NOT detected by the compound's merkle verification.

Specifically: the chain hash is computed from `payload || parent_hash || ... ` (line 386 of ProducerContext.java). The payload IS the magic + serialized proto. So tampering with the merkle_root field CHANGES the payload bytes, which CHANGES the chain hash. This is good.

However, the documented contract says "merkle_root is over the sub_event_hashes." If an attacker corrupts one sub_event but repairs the merkle_root to match the new leaves, the merkle verification (merkleRootMatches at line 138) will PASS on the tampered compound. The chain hash will fail (because payload changed), but a naive consumer that only checks merkleRootMatches without checking the chain will not detect tampering.

**Why it matters:** Spec T22 states: "Sub-events within a CompoundEvent are ordered by their position in the compound — deterministic and provable." Invariant I5 says "any modification to any event breaks all subsequent hash chain links." A sub-event tampering that preserves the merkle root would silently corrupt the event if the consumer trusts the merkle root alone and not the chain hash.

**Recommended fix:** Document explicitly in CompoundEventCodec.java that consumers MUST validate the event's chain hash (via ChainVerifier), not just the merkle root within the compound. The chain hash is the authoritative integrity check. The merkle root is an optimization for consumers iterating sub-events without re-hashing the whole compound. Add a comment at line 136–137:

```
// WARNING: merkleRootMatches verifies sub-events against the stored merkle_root, but does
// NOT catch tampering in which both merkle_root and one or more sub_events are corrupted
// together. ChainVerifier's hash recomputation (via HashComputer.preimage) is the
// canonical tamper detector. merkleRootMatches is an optimization for integrity-checked
// events only.
```

This is not a code fix but a documentation clarification. The code is sound because the chain hash protects the entire payload. The issue is the mental model.

---

### 2.2 — Invariant I6: SubEventReference collision risk not documented  [high]

**Where:** `onde-core/src/main/java/io/onde/core/compound/SubEventReference.java:82-98`

**What:** The subEventHash formula is `SHA-256(compoundHash || ":" || big-endian uint32(subIndex))`. For a compound with N sub-events, the valid subIndex range is 0 to N-1. However, the code (line 49 and 85) only validates that `subIndex >= 0`. It does NOT validate that `subIndex < compound.size()`.

An attacker (or buggy SDK) can create a SubEventReference with subIndex = 1000000 for a compound that has only 3 sub-events. The synthetic hash will be computed correctly, and a producer can write an event with this synthetic hash in intendedAfter. A CAUSAL consumer (T10 §7.3) will wait forever for sub-event 1000000, which will never arrive.

**Why it matters:** Invariant I6 states "the consumer in CAUSAL mode never delivers B before A. If A never arrives, B waits in the reorder buffer until TTL expiry." The issue is that the BUSL layer cannot validate out-of-range subIndex without knowing the compound's size. The SDK (onde-sdk-java) must validate this at the producer side (before calling SubEventReference).

**Recommended fix:** Add a comment in SubEventReference (line 52) documenting the constraint:

```java
/**
 * Constructor validates subIndex >= 0 but cannot validate subIndex < compound.size()
 * (the compound is not available here). SDK producers must ensure subIndex is valid.
 * Invalid indices are silently synthesized to distinct hashes but the reorder buffer
 * will never match them against any real compound, causing timeout.
 */
public SubEventReference {
    Objects.requireNonNull(compoundHash, "compoundHash");
    if (subIndex < 0) {
        throw new IllegalArgumentException("subIndex must be non-negative: " + subIndex);
    }
    // Note: subIndex >= compound.size() is not caught here.
}
```

And add a note to the class javadoc (line 16-37) clarifying:

```
* Callers are responsible for ensuring subIndex < compound.size(). Out-of-range indices
* are synthesized to distinct hashes but will never match during consumption, causing
* the waiting event to timeout in the reorder buffer.
```

---

### 2.3 — Invariant I3: Dedup index tested positively in LifecycleAcceptanceTest, negatively in CompoundEventAcceptanceTest  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/producer/ProducerContext.java:280-302` and tests

**What:** The writeEvent overload (line 275) checks dedup (line 281) before appending. LifecycleAcceptanceTest writes two events and the buffer reorders them correctly without dedup triggering. CompoundEventAcceptanceTest writes compounds without idempotency tokens, so dedup is not invoked.

The dedup machinery exists in cas.getDedupEntry (line 281) and cas.putDedupEntry (line 291) and is exercised by the zwei-arg and three-arg overloads. Tests in onde-sdk-java (not audited here) would cover the positive case of a replayed token.

**Why it matters:** I3 enforcement is present and tested indirectly through the call paths.

**Recommended fix:** No fix needed. I3 is correctly enforced.

---

## Dimension 3 — Failure scenarios

### 3.1 — CompoundEventCodec.merkleRoot may accept unbounded sub-event counts  [medium]

**Where:** `onde-core/src/main/java/io/onde/core/compound/CompoundEventCodec.java:168-193`

**What:** The merkleRoot method (lines 168–193) accepts a List<byte[]> of ANY size. For each level of the tree (lines 174–191), it allocates a new ArrayList of size (level.size() + 1) / 2. If a producer writes a compound with 1 million sub-events, the merkle tree will be built in O(N log N) time and O(N) space, consuming significant heap.

There is no check like `if (leafHashes.size() > MAX_SUBEVENT_COUNT) throw exception`.

**Why it matters:** A malicious producer (or logic bug in the SDK) could exhaust memory by writing a compound with millions of sub-events. The system degrades rather than failing fast.

**Recommended fix:** Add a limit check at the start of merkleRoot (line 169):

```java
public static byte[] merkleRoot(List<byte[]> leafHashes) {
    Objects.requireNonNull(leafHashes, "leafHashes");
    int MAX_SUBEVENT_COUNT = 65536;  // 2^16 sub-events per compound
    if (leafHashes.size() > MAX_SUBEVENT_COUNT) {
        throw new IllegalArgumentException(
            "compound may not exceed " + MAX_SUBEVENT_COUNT + " sub-events, got " + leafHashes.size());
    }
    if (leafHashes.isEmpty()) {
        return new byte[EventHash.LENGTH];
    }
    // ... rest of method
}
```

Alternatively, document the constraint prominently in the encode() javadoc (line 59–64) as a known operational limit.

---

### 3.2 — LifecycleProducerId.forProducer("") is correctly rejected  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/lifecycle/LifecycleProducerId.java:35-44`

**What:** Line 37 checks `if (producerId.isEmpty())` and throws IllegalArgumentException. Empty producerId is rejected before constructing the lifecycle chain name.

**Why it matters:** Prevents accidental creation of a `lifecycle/` chain (which would be invalid).

**Recommended fix:** No fix needed.

---

### 3.3 — LifecycleProducerId.forProducer("lifecycle/foo") is correctly idempotent  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/lifecycle/LifecycleProducerId.java:40-43`

**What:** Line 40 checks `if (producerId.startsWith(PREFIX))` and returns as-is. Calling forProducer on an already-lifecycle producerId returns it unchanged.

**Why it matters:** Idempotency prevents double-prefixing (e.g., `lifecycle/lifecycle/foo`).

**Recommended fix:** No fix needed.

---

### 3.4 — CompoundEventCodec.encode([]) is correctly rejected  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/compound/CompoundEventCodec.java:67-71`

**What:** Line 67 checks `if (subEvents.isEmpty())` and throws IllegalArgumentException with message "compound must contain at least one sub-event — empty compounds break the atomicity contract by representing nothing".

**Why it matters:** Prevents creation of empty compounds, which would be meaningless (no work to atomicize).

**Recommended fix:** No fix needed.

---

### 3.5 — ProducerContext.writeEvent(payload, token, intendedAfter) accepts null intendedAfter  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/producer/ProducerContext.java:275-279`

**What:** The signature is `writeEvent(byte[] payload, byte[] idempotencyToken, List<EventHash> intendedAfter)`. Line 279 does `Objects.requireNonNull(intendedAfter, "intendedAfter")`, so null intendedAfter is NOT accepted; it throws NullPointerException.

**Why it matters:** The contract is strict. Callers must pass an empty List.of() if there are no predecessors, not null.

**Recommended fix:** No fix needed.

---

## Dimension 4 — Error handling

### No findings.

**Rationale:** All catch blocks in the week-3 code are justified:
- CompoundEventCodec lines 122–129: catches InvalidProtocolBufferException from proto parsing and returns Optional.empty(). Appropriate lenient handling.
- CompoundEventCodec lines 196–199: catches NoSuchAlgorithmException and rethrows as IllegalStateException. Correct (SHA-256 is required and unavailable means JVM is broken).
- SubEventReference lines 88–91: same as above. Correct.
- No other catch blocks in the new files. SegmentManager.open (line 136, 142) uses Files.createDirectories which throws IOException but is not caught — properly propagated to caller.

---

## Dimension 5 — Resource leaks

### 5.1 — MessageDigest instances may leak under high write volume  [low]

**Where:** `onde-core/src/main/java/io/onde/core/compound/CompoundEventCodec.java:156-160, 178-181` and `onde-core/src/main/java/io/onde/core/compound/SubEventReference.java:87-92`

**What:** Every call to subHash() (line 156) allocates a fresh MessageDigest("SHA-256"). Every level of merkleRoot() (lines 178–181) allocates a fresh digest. SubEventReference.subEventHash() (line 87) allocates one. Under high write volume (thousands of compounds per second), these allocations are GC'd immediately but create transient heap pressure.

**Why it matters:** No correctness issue, but a performance inefficiency. In a high-throughput producer, the GC overhead could be measurable.

**Recommended fix:** Add a comment documenting the choice (line 155 in CompoundEventCodec):

```java
// MessageDigest is not thread-safe and not expensive to allocate (small native objects).
// Under high-throughput write, pooling would reduce GC pressure, but not required for
// correctness. Revisit if digest allocation becomes measurable in production profiling.
private static MessageDigest sha256() {
```

No code change necessary unless production profiling shows a problem.

---

## Dimension 6 — Concurrency

### No findings.

**Rationale:**
- LifecycleProducerId: purely static utility class. No shared mutable state.
- SubEventReference: immutable record. Safe to share across threads.
- CompoundEventCodec: stateless utility class with static methods. Safe.
- SegmentManager.open() line 136: Files.createDirectories is idempotent and atomic for the purpose of directory creation. Safe to call concurrently.
- ProducerContext.writeEvent (line 275): single-writer contract is documented in the class javadoc (lines 36–43). The three-arg overload preserves this contract by snapshotting the intendedAfter list (line 375) before using it in the preimage. Safe.
- ProducerContext.producerKeyFingerprint (line 522): returns clone() of the stored array, so caller cannot mutate the producer's identity. Safe.

---

## Dimension 7 — Proto compatibility

### No findings.

**Rationale:**
- `lifecycle_event.proto` (lines 22, 35, 44, 57, 64, 74, 89): Every message carries the `.owp persisted` header comment, a "DO NOT renumber" note, and `reserved 100 to 127`. Policy is followed exactly.
- `compound_event.proto` (lines 22, 35, 39, 51): Same compliance.
- Field numbers are sequential starting at 1 with no gaps.
- Magic prefix "OCP1" is documented in the header comment (lines 15–20).
- merkle_root = 1 is the leading field of CompoundPayload. This is fine; field ordering in proto3 does not affect semantics (and the magic prefix ensures unambiguous parsing).
- The proto-evolution.md file (lines 75–82) lists four `.owp`-persisted messages. Neither LifecycleEvent nor CompoundPayload is listed as persisted to `.owp` files. This appears correct: `.owp` is the week-5 witness format, and lifecycle/compound events are not part of the core durability proof (they are ordinary chain data). However, a future update to proto-evolution.md may need to clarify whether lifecycle_event.proto and compound_event.proto are considered part of the `.owp` contract. Informational note only.

---

## Dimension 8 — Configuration validation

### 8.1 — No application-level size limits on intendedAfter list  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/chain/HashComputer.java:121-125`

**What:** The preimage builder checks `if (intendedBytesLong > Integer.MAX_VALUE)` (line 122) but does not apply a lower limit (e.g., max 10,000 predecessors). An aggregation producer could declare millions of `intendedAfter` hashes, making the preimage enormous and the event identity depend on a very large input.

**Why it matters:** No correctness issue (the preimage is well-formed for any size), but operational guidance is missing. A producer accidentally writing 1 million intendedAfter entries would create a very large event and slow down verifiers.

**Recommended fix:** Add a comment in HashComputer (line 121) documenting the limit:

```java
long intendedBytesLong = (long) intendedAfter.size() * EventHash.LENGTH;
// Operational note: no application-level cap on the number of intended_after entries,
// but beyond ~10k predecessors the event becomes large and verification slows.
// The framework (onde-server) may impose a cap in production.
if (intendedBytesLong > Integer.MAX_VALUE) {
    throw new IllegalArgumentException(
        "intendedAfter list too large: " + intendedAfter.size());
}
```

No code change required.

---

### 8.2 — CompoundEventCodec.MAGIC and MAGIC_LENGTH are public constants  [informational]

**Where:** `onde-core/src/main/java/io/onde/core/compound/CompoundEventCodec.java:46-50`

**What:** MAGIC = {0x4F, 0x43, 0x50, 0x31} (UTF-8 "OCP1") and MAGIC_LENGTH = 4 are public static final. Not configurable, and not required to be.

**Why it matters:** The magic prefix is a wire format contract, not a tunable parameter. Hardcoding is correct.

**Recommended fix:** No fix needed.

---

## Decisions under ambiguity

1. **merkleRoot is not the canonical tamper detector**: CompoundEventCodec.merkleRootMatches verifies sub-event integrity within the compound, but the chain hash (via HashComputer.preimage) is the authoritative tamper detector. This is correct (the merkle root is an optimization), but the mental model requires clarification via comments.

2. **SubEventReference out-of-range subIndex**: The BUSL layer cannot validate that subIndex < compound.size() without having the compound in scope. The SDK is responsible for validating at the producer side. The code is sound, but the constraint should be documented explicitly.

3. **HashComputer package location**: The prompt's reference to "io.onde.core.hash.HashComputer" is a typo; the real package is "io.onde.core.chain.HashComputer". No issue, just a clarification for future reference.

4. **Merkle root synthesis for sub-event references**: The spec textual form is "compound_hash#N", but the wire form (in intendedAfter lists) is a 32-byte synthetic hash. This is a reasonable choice to avoid changing OndeEvent's shape.

---

## What was NOT audited

- onde-sdk-java lifecycle / compound / causal-context implementations (separate Apache repo, separate audit).
- Pre-existing BUSL code unchanged in week 3 (ProducerContext methods not modified, SegmentManager methods not directly modified beyond the directory creation).
- Proto evolution checklist compliance for future maintainers.
- Integration with the constraint: the framework does not yet enforce idempotency token derivation for Aggregation Producers (T12 specifies this, but it is not implemented in week-3 BUSL code).

---
