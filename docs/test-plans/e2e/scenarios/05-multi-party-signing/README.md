# Scenario 05 — Multi-party signing pipeline E2E

Validates the `@OndeProducer`-driven multi-party signing runtime
(D49) in pipeline shape: three ephemeral signers (primary +
two co-signers) co-sign 100 events through the production
`MultiPartyProducerInvoker`, the chain head store advances, and
the entire stream verifies cleanly via the production
`MultiPartySignatureVerifier`.

## What the test exercises

`onde-sdk-java-pro/src/test/java/io/onde/sdk/pro/multiparty/MultiPartySigningE2ETest.java`
runs the production invocation path end-to-end:

- Three ephemeral ECDSA P-256 keypairs (test-only, in-memory, never
  committed).
- Real `MultiPartySignerRegistry` with two co-signers registered.
- Real `MultiPartyProducerInvoker` wired to a real
  `EmbeddedChainHeadStore`, real `EventSigner`, real
  `HybridLogicalClock`, real `OndeMetrics`.
- 100 invocations of `invoker.invoke(producerId, shard, schema,
  payload, coSignerAliases, 0)` — the same path
  `@OndeProducer(coSigners=...)` annotation users hit at runtime.
- Per invocation: real preimage construction
  (`HashComputer.preimageMultiParty()`), real ECDSA signatures
  from all three signers, real chain head advance, real
  `MultiPartyMode.REQUIRED_ALL` event emit.

## Walk + assertions

After all 100 events land, the test walks the captured event
stream and asserts:

| Check | Acceptance |
|---|---|
| Chain integrity | every event's `parentHash` linked from GENESIS forward; 100 unbroken links |
| Multi-party mode | every event `MultiPartyMode.REQUIRED_ALL` |
| Additional signer count | every event carries exactly 2 additional signers |
| Signature count | every event carries exactly 3 signatures (primary + 2 co-signers) |
| Signer ordering (D49.3) | `additionalSigners[0]` == co1 fingerprint; `additionalSigners[1]` == co2 fingerprint — the canonical preimage embeds this order, so a mismatch would surface as a verification failure |
| Per-event signature verification | every event passes `MultiPartySignatureVerifier.verify(...)` with the live fingerprint→pubkey map |
| Chain head store consistency | `headStore.getHead(producerId, shard).hash()` equals the last event's hash |

## Differs from `MultiPartyProducerInvokerTest`

The existing `MultiPartyProducerInvokerTest` produces a single
multi-party event + verifies it. This scenario validates the path
**at scale (100 events) with chain integrity** — the customer
pipeline shape: a chain of approvals, contracts, or governance
decisions, every entry co-signed by the required parties.

## Out of scope for v0.1.0

- 3+ party signing (D49 spec allows; v0.1.x customer-driven).
- Threshold signing under contention (the existing
  `MultiPartyProducerInvokerTest.thresholdInvokeProducesVerifiableEvent`
  covers the single-event threshold path; scaling that to chain
  integrity stays v0.1.x).
- Off-chain / distributed signature collection (all signers
  co-located in this test).
- Signer key rotation mid-chain.

## Run

```bash
./run.sh
```

Wall-clock: ~6s total (Maven startup dominates; test itself runs
in ~1.2s for 100 events).
