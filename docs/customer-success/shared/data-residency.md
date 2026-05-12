# Data Residency — Onde v0.1.0

**Audience.** Customer compliance leads, infrastructure architects,
procurement-stage prospects asking "where does our data live?"

**Honest framing.** Onde v0.1.0 ships single-region. Customer chooses
the region. Onde runs entirely within customer infrastructure and
does not move customer data cross-border on its own behalf.

## v0.1.0 single-region

The customer chooses the region in which Onde runs. Onde Store +
Witness are deployed on the customer's infrastructure (on-premises,
customer-VPC, customer-K8s, customer-managed bare-metal). The chain
data, `.owp` files, signing keys, and trust logs all live where the
customer deployed them.

**Aryamind hosts the following only:**

- **Maven Central artifacts** — Apache 2.0 modules (onde-protocol,
  onde-sdk-java, onde-verify, onde-verify-wasm, onde-verify-python).
  Published to Sonatype Central Portal; redistributed by the Maven
  Central CDN. Customer build pipeline pulls these at build time;
  zero runtime dependency.
- **GitHub Releases** — Commercial module signed tarballs
  (onde-store, onde-witness, onde-cli, onde-sdk-java-pro). Customer
  pulls during onboarding; loaded into customer image registry or
  node-local cache. Zero runtime dependency.
- **License issuer** — Aryamind-operated GitHub Action that signs
  customer license JWTs. The customer_id claim is opaque (per the
  issuer-CLI design). Aryamind records issuance events for renewal
  tracking; nothing about customer event data.
- **Telemetry endpoint (optional, default-disabled)** — Aryamind
  endpoint at `telemetry.aryamind.ma`. Never called unless operator
  flips `telemetry.enabled=true` (and the endpoint is not yet
  provisioned for v0.1.0 — confirmed in deployment.md "Config knobs
  surfaced through code"). When provisioned, telemetry payloads are
  anonymized deployment-scale metrics; no customer event data.

**Aryamind does NOT host:**

- Customer event payloads.
- Customer chain state.
- Customer signing keys or private material.
- Customer `.owp` archives.
- Customer access logs, query history, or operator commands.

## v0.1.x — single-region per environment

If a customer operates multiple environments (e.g., EU + US legal
entities; EU + APAC), each environment runs its own Onde deployment.
v0.1.0 does NOT replicate across environments — each is independent.

**Implications for the customer:**

- A subject access request in the EU environment queries the EU
  chain. The US chain is irrelevant.
- A regulator audit in the EU jurisdiction sees EU events only.
- License JWT is per-environment per Aryamind's renewal procedure;
  the customer can request multi-environment licensing under one
  contract (operator action).

## v0.2.0 — multi-region (roadmap)

Multi-region replication is **deferred to v0.2.0**. Requires:

- WAN-aware replication semantics (LAUNCH.06 deferred F-MN findings:
  region failure recovery; cluster-wide trust automation).
- Per-chain data residency configuration (which regions may store
  this chain; which may NOT).
- Customer DPA amendment specifying acceptable replication topology
  (EU-stays-in-EU, EU-replicates-to-US-with-SCC, etc.).
- Multi-region license tier.

**Discovery-stage:** if a customer requires multi-region replication
from day one, scope the pilot as v0.1.0 single-region with a roadmap
discussion. Multi-region pilot is a separate engagement once v0.2.0
ships.

## Cross-border transfer

**Onde does not initiate cross-border transfers.** Personal data on
the chain does not leave the customer's chosen region without the
customer explicitly configuring multi-region (post-v0.2.0).

**Transfer scenarios out of v0.1.0 scope:**

- Aryamind hosting customer event data (we don't).
- Onde-driven backup-to-foreign-region (operator-controlled; the
  backup destination is whatever the operator points the backup
  procedure at — Aryamind doesn't pick).
- Cross-region replication (post-v0.2.0).

**Transfer scenarios within v0.1.0 scope:**

- License JWT issuance: Aryamind operates from Morocco (EU adequacy
  status pending; SARL contract documents the lawful basis). The
  license JWT contains only opaque customer_id + tier + expiry; no
  customer event data crosses borders during issuance.
- Customer-success interactions: standard email/contract channels.
  No customer event data transmitted.

## Discovery-stage talking points

- "v0.1.0 is single-region per customer environment. Your region,
  your data, your operational control."
- "Aryamind hosts the published artifacts you pull; we don't host
  your runtime data."
- "If you have an EU-stays-in-EU requirement, v0.1.0 satisfies it
  by default — Onde doesn't move data anywhere on its own."
- "Multi-region is a v0.2.0 conversation when you need cross-region
  replication; until then, run one deployment per region you operate
  in."

## See also

- [`compliance-posture.md`](compliance-posture.md) — broader
  compliance attestation status
- [`gdpr-considerations.md`](gdpr-considerations.md) — GDPR Article
  17 architectural disclosure
- `onde-store/docs/deployment.md` — operator deployment procedure
- LAUNCH.06 deferred F-MN items: region failure recovery,
  cluster-wide trust automation, full docker bench for real-hardware
  multi-node throughput
