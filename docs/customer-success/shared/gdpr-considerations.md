# GDPR Considerations — Onde v0.1.0

**Audience.** EU customer DPOs, compliance leads, legal counsel
scoping a pilot. Pre-empts the Discovery-stage rejection that
otherwise happens after Aryamind hits "we don't have a good answer"
on Article 17.

**Honest architectural framing.** Onde's value proposition is an
append-only, cryptographically chained record. Chain integrity is
constructive — mutating one event invalidates every subsequent hash.
This is incompatible with the most literal reading of GDPR Article
17 (right to erasure). The framing below shows the patterns that
make Onde GDPR-deployable without abandoning the chain.

## Onde is data-storage-agnostic by design

Onde records cryptographic proof that events occurred in a specific
order with specific signatures. The *content* of each event is
opaque to Onde — the producer commits a byte payload that Onde
hashes, signs into a chain entry, and stores. Onde does not parse,
classify, or interpret the payload.

**Implication:** Onde inherits the GDPR posture of whatever the
customer chooses to commit. If a customer commits a SHA-256 hash of
a personal data record, Onde stores the hash — not the data. The
"right of access" and "right to erasure" obligations on the data
itself live in the customer's primary data store (the database that
holds the actual personal data).

## Right to erasure (Article 17)

### Architectural constraint

Deleting a single event from the chain would break every subsequent
event's chain integrity. The chain is forward-cryptographically-linked
specifically so that mid-chain edits are detectable; Onde cannot
selectively forget an event without abandoning the integrity
guarantee.

### Customer-side patterns

Three patterns make Onde GDPR-compatible. The customer chooses based
on their threat model + retention obligations.

**Pattern A — Reference-only on chain (recommended).**
Commit a hash or stable identifier of the personal data, not the
data itself. The actual personal data lives in the customer's
primary store where deletion is straightforward.

```
on chain:  H(record_id || timestamp)   // 32 bytes, opaque to Onde
primary:   record_id → {actual personal data}
```

When a data subject requests erasure: delete the record from the
primary store. The chain still proves "event H was committed at HLC
N by producer P" but H is now content-free — the chain proves a
*procedure* occurred, not that the personal data exists.

**Pattern B — Crypto-shredding (encrypt-then-discard-key).**
Encrypt personal data with a per-subject key before committing the
ciphertext to the chain. Store the per-subject key separately. To
honor erasure: destroy the per-subject key. The ciphertext on the
chain remains; it is now content-free because no one (Aryamind
included) can recover the plaintext.

```
on chain:  E_K_subject(personal_data)
keystore:  subject_id → K_subject   (customer-managed)
```

This is the strongest pattern when the chain must demonstrably
contain *something subject-specific* (e.g., a regulator requires
"prove transaction T occurred for subject S without revealing S to
unauthorized auditors").

**Pattern C — On-chain personal data with retention obligation.**
Acceptable ONLY when legal-retention obligation (financial-records
retention law, KYC retention, anti-fraud retention) overrides Article
17. The customer's DPA must document the lawful basis. The pilot
playbook §4.3 Common questions has the proposal-stage talking
points.

### What Aryamind does NOT recommend

**Do not commit raw PII to the chain "to make GDPR conversations
easier later."** It does not. Plan Pattern A or B from day one.

## Right of access (Article 15)

Onde provides the query primitive:

```bash
onde query --producer <id> --from <hlc-start> --to <hlc-end> --json
```

For a subject access request the customer's workflow is:

1. Identify the subject's hash / identifier (subject_id).
2. Query the chain for all events tied to that identifier.
3. Combine with the primary-store contents (Pattern A) or decrypted
   payload (Pattern B) for the response.

The DSAR workflow is a customer responsibility; Onde provides the
chain-query API.

## Lawful basis & DPA

**Onde is a software publisher, not a data processor for chain
contents.** The customer deploys Onde inside their infrastructure;
Aryamind has no runtime access to customer event data. Aryamind's
processor responsibilities are limited to:

- License JWT issuance (we record the opaque customer_id at
  issuance; see the license-issuer's audit memo).
- Optional telemetry (default-disabled per
  `StoreTelemetryConfig.disabled()`; never enabled without operator
  opt-in).
- Customer-success interactions (sales, support tickets — handled
  via the customer's chosen channel; standard EU SCC + DPA available
  on request).

The customer's DPA with Aryamind is provided separately during
contract stage. v0.1.0 contract includes:

- Aryamind as software publisher, NOT a sub-processor of
  customer event data
- EU SCCs where applicable
- Sub-processor list: Aryamind operates as a sole-operator SARL at
  v0.1.0; no third-party sub-processors handle customer data because
  Aryamind doesn't handle customer data
- 72-hour breach notification (Article 33) for security incidents
  affecting the licensed software (not customer data)

## Cross-border transfer

**v0.1.0 is single-region deployment.** Customer chooses the region
in which Onde runs. Onde does not move data cross-border on the
customer's behalf.

**v0.2.0 multi-region** will require:

- Per-chain data residency configuration
- WAN-aware replication semantics
- Customer DPA amendment for cross-region replication scenarios

See [`data-residency.md`](data-residency.md) for the data-residency
roadmap.

## Data minimization

Onde does not require fields beyond what the chain envelope demands:
producer ID (opaque), schema hash, payload (customer-controlled),
signature, HLC, prev-hash. The producer controls payload content
and field structure. Best-practice: commit hashes / references of
personal data, not the data itself.

## Discovery-stage talking points

Use these when an EU customer compliance lead raises GDPR concerns:

- "Onde records *proof* that events occurred, not the events
  themselves. The personal data stays where you already keep it."
- "Right to erasure is honored at the primary-store level. The
  chain holds a content-free reference that no longer points to
  recoverable personal data after erasure."
- "If your threat model requires personal-data-on-chain, the
  crypto-shredding pattern keeps the chain whole while still
  honoring erasure via key destruction."
- "Aryamind is the software publisher, not a processor of your
  event data. The DPA reflects that scope."

## See also

- [`compliance-posture.md`](compliance-posture.md) — broader
  compliance attestation status
- [`data-residency.md`](data-residency.md) — single-region v0.1.0
  scope; multi-region v0.2.0 framing
- [`forensic-replay.md`](forensic-replay.md) — Article 15 (right of
  access) workflow
- Pilot playbooks `store-pilot-playbook.md` §4.3 and
  `witness-pilot-playbook.md` §4.3 — Discovery-stage common
  questions including GDPR
