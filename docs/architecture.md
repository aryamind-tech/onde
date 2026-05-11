# Onde Architecture Overview

A 1-page architecture summary for technical evaluators. Covers the three deployment tiers,
the license gradient, the module relationships, and the data flow for each tier.

Onde is tamper-evident event integrity infrastructure. Where fraud detection tells you
something suspicious happened, Onde helps prove what actually happened — *cryptographically
defensible*, *evidence-grade*, and verifiable independently of Aryamind. The anchor question
this architecture answers is: *when something goes wrong, can you prove your records were
never altered between event and artefact?*

For the formal model, invariants, and component-stack-level detail, see the technical
specification at `docs/onde_technical_spec_v2.3.docx` (or whichever later version is current).

## The three deployment tiers

Onde supports three deployment models. Customers pick whichever matches their existing
infrastructure and risk posture.

### Tier 1 — Augmentation (Onde Witness)

**Use when:** you have existing event infrastructure (Kafka, similar) and need to add
cryptographic verifiability without replacing it.

```
  Kafka topic ─►  Onde Witness  ─►  .owp files  ─►  customer-owned storage
                  (consumes,                          (S3, filesystem,
                   signs, batches)                     archive)
                                                         │
                                                         ▼
                                               Onde Verify (anywhere,
                                               anyone, any time)
```

- Witness is a stateless service deployed alongside Kafka
- Source events stay where they are; Witness only reads
- `.owp` files land in customer-owned storage (S3, filesystem) — those *are* the audit trail
- Verification is fully decoupled — auditors run open-source `onde-verify` without
  touching Witness or Aryamind infrastructure

**Pilot pricing:** €15-30K for a 1-week, 1-Kafka-topic engagement. Conversion: €30-100K/year.

### Tier 2 — Full (Onde Store + Witness CLI)

**Use when:** you're building greenfield and want a verifiable event store as your primary
event infrastructure, not as augmentation.

```
  Application ─►  Onde SDK ─►  Onde Store  ─►  ┌─────────────────┐
                              (3-node cluster) │ chain-hashed    │
                                               │ signed events   │
                                               │ + Merkle trees  │
                                               └────────┬────────┘
                                                        │
                              onde witness CLI ◄────────┤
                              (range query → .owp)      │
                                                        │
                              consumer ◄────────────────┘
                              (.intendedAfter aware)
```

- Application code uses the Onde SDK to write events directly to Store
- Store provides strong durability (sync replication with fencing), causal ordering,
  exactly-once aggregation, and queryable history
- The `onde witness` CLI subcommand produces `.owp` proofs for arbitrary time ranges
  on demand
- Consumers are causal-aware (`intendedAfter` predecessors) and read directly from Store

**Pilot/initial license:** €50-100K. Conversion: €100K+/year.

### Tier 3 — Verification-Only

**Use when:** you receive `.owp` files from a partner and need to verify them, but you don't
operate any Onde infrastructure yourself.

```
  partner.owp ─►  Onde Verify (library / CLI / browser)  ─►  PASS / FAIL
```

- Apache 2.0 verifier — no licence, no support contract, no dependency on Aryamind
- Three forms: Java library (Maven Central), standalone CLI binary (GitHub Releases),
  in-browser WebAssembly verifier (`verify.aryamind.ma`)
- Auditors typically operate at this tier even when their auditees use Tier 1 or Tier 2

**Cost:** zero. By design.

## Module relationships

```
                ma.aryamind.onde:onde-protocol  (Apache 2.0)
                              │
                              ▼
                ma.aryamind.onde:onde-verify    (Apache 2.0)
                              │
                ┌─────────────┴──────────────┐
                ▼                             ▼
     ma.aryamind.onde:                 io.onde:store-server
     onde-sdk-java-core                (proprietary commercial)
     (Apache 2.0)                              │
                │                              │
                ▼                              ▼
     io.onde:onde-sdk-java-pro    io.onde:witness-server
     (proprietary commercial)     (proprietary commercial,
                                   per-adapter image flavour)
                                              │
                                              ▼
                                   io.onde:onde-cli
                                   (proprietary commercial,
                                    operator tooling)
```

The license gradient is one-way: proprietary modules consume Apache 2.0 modules, never the
other way around. Pre-launch the proprietary `onde-store` carries an `EventSigner` import
from Apache `onde-sdk-java-core` — that one Apache primitive is what allows third-party
producers in any language to mint signature-compatible events.

## Data flow at protocol level

Every event:

1. Application supplies `payload` bytes and `intendedAfter` causal predecessors
2. Producer reads its current chain head (`parentHash`), HLC tick, schema hash, and
   producer key fingerprint
3. `HashComputer.preimage(...)` materialises the canonical bytes
4. `EventSigner.sign(preimage)` produces a DER ECDSA P-256 signature
5. The complete `OndeEvent` (hash, parentHash, hlc, schemaHash, fingerprint, payload,
   signature, intendedAfter) is appended to the producer's chain
6. Witness or Store batches recent events, computes a Merkle root over the batch, signs
   the file-level commitment, and emits a `.owp` proof file
7. Anyone with the producer's public key can verify the `.owp` using `onde-verify`

The same canonical preimage is used by every implementation in every language. That's the
contract; alternate-language verifiers must produce byte-identical preimages or the system
breaks. Hence onde-protocol is open and fully specified.

## License gradient — why the split exists

The two-layer licence model (Apache 2.0 verification + proprietary engine) is deliberate and
locked by [`STRATEGY_DECISIONS.md`](../STRATEGY_DECISIONS.md):

- **Verification must be open.** A commercial verifier means customers must trust
  Aryamind's interpretation of every cryptographic claim. That collapses the entire pitch.
  Open verification is the differentiator against incumbents (AWS QLDB, Hyperledger, etc.)
  who have brand and distribution Aryamind does not.
- **The protocol must be open.** Without an open protocol, third-party verifiers cannot
  exist. Closing the protocol does not protect the moat — it eliminates the moat.
- **The minimal SDK must be open.** Third-party producers (Python, Go, etc.) need a
  reference signer to produce signature-compatible events; a closed signer forces every
  alternate-language implementation to reinvent crypto with high risk of subtle bugs.
- **Witness, Store, and operator tooling are commercial.** Operating these at production
  scale with the durability and integrity guarantees customers need is the actual
  engineering work. Customer relationships, operational sophistication, and ongoing
  support are the moat — not protocol secrecy.

## What's in v1, what's roadmap

**v1 launch — open layer (Apache 2.0):**

- `onde-protocol` — Maven Central
- `onde-verify` (library + CLI) — Maven Central + GitHub Releases binary
- `onde-verify-wasm` — `verify.aryamind.ma` static site
- `onde-sdk-java-core` — Maven Central

**v1 launch — commercial layer (proprietary):**

- Onde Witness (Kafka adapter flavour) — private direct delivery
- Onde Store — private direct delivery
- Onde CLI — private direct delivery
- `onde-sdk-java-pro` — bundled with commercial license

**Post-MVP — customer-driven roadmap:**

- Postgres CDC adapter
- S3 polling adapter
- Webhook adapter
- Multi-region replication
- Onde Connect (cross-organisation event exchange)
- Onde Contracts (deterministic verifiable execution)
- Python / Go SDKs (when first non-Java integration customer signs)
- Hosted Witness (SaaS variant — only after 3+ self-hosted customers ask)

The discipline rule: ideas move from roadmap to v1 only when a paying customer drives
the requirement, never on architectural cleanliness alone.
