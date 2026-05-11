# Time Anchoring Configuration (shared)

External time anchoring is the procedure that pins each segment of an
Onde chain to a third-party-attested wall-clock time, via RFC 3161
TimeStampToken. It is what lets a verifier say: "this chain segment
existed by [date] and could not have been retrofitted later", which is
the property that makes Onde proofs admissible as evidence rather than
just internally-consistent log entries.

This document is the operator-facing configuration guidance for both
the Witness and Store wedges. Both playbooks reference it during the
Deployment stage.

References: `SPEC_DECISIONS.md` D50.7-D50.12 (production wiring),
spec v3.0 §7 (anchor verification surface), `onde-store/docs/
configuration.md` and `onde-witness/docs/configuration.md` for the
exact YAML schemas.

---

## 1. What ships in v0.1.0

**Time anchoring is default-enabled in v0.1.0** (per D50.8). When an
operator constructs `OndeNodeServerConfig` (Store) or
`WitnessServerConfig` (Witness) without explicitly configuring
`timeAnchoring`, the node:

- Wires `StoreTimeAnchorScheduler` (Store) or the equivalent on the
  Witness path.
- Anchors against **FreeTSA** as primary, **DigiCert** as fallback —
  the bundled defaults, per D50.8.
- Cadence: **24 hours** (slower than the 1h `DEFAULT_CADENCE` to keep
  unconfigured customers comfortably below FreeTSA / DigiCert quota).
- Redundancy: 1 (one TSA must succeed per anchor cycle).

On startup the node prints a one-line stderr notice (per D50.10):

```
[anchor] using bundled defaults: tsa=[freetsa.org, digicert] cadence=PT24H redundancy=1
[anchor] disable with .timeAnchoring(StoreTimeAnchoringConfig.disabled())
```

If the operator configures `timeAnchoring` explicitly — including
`disabled()` — the notice is suppressed; the operator already knows
what they wired.

The verifier ships with the matching trust roots (D50.11) so anchors
produced by the bundled defaults verify out-of-the-box against the
default `onde-verify` configuration.

## 2. Production customers SHOULD configure their own TSA

The bundled defaults are correct for "operator started a node with no
config", which is the v0.1.0 onboarding-friction default. For
production deployments, customers should configure the TSA explicitly:

- **The bundled FreeTSA endpoint is community infrastructure** with
  no SLA. Production deployments that depend on it have an
  unmanaged third-party dependency.
- **DigiCert's free tier is rate-limited.** Many small clusters can
  exhaust it collectively.
- **Customer-contracted TSAs are accountable.** If an anchor fails, a
  contracted TSA can be called; FreeTSA cannot.

The conversation during pilot kickoff is therefore: *"You can run on
the bundled defaults for the pilot itself, but before you go to
production we'll switch to a TSA you have a contract with."*

## 3. Recommended TSAs by jurisdiction

The following are TSAs Aryamind has confirmed work against the v0.1.0
verifier (the trust roots are in `TsaTrustStore.defaultBundledRoots()`
per D50.11; for any TSA outside this list, the customer adds the
TSA's CA roots via `verify.tsa_trust_roots`).

### EU customers

- **Customer's contracted national TSA.** Most EU member states have
  a designated national TSA accredited under eIDAS — this is usually
  the most defensible choice for EU regulatory contexts.
- **DigiCert EU TSA** — paid, bundled-roots compatible, broad
  acceptance.
- **Sectigo TSA** — paid, bundled-roots compatible.
- **Customer's existing PKI provider** — if the customer already has
  a relationship with Entrust, GlobalSign, or similar, their TSA
  endpoint usually works.

### US customers

- **DigiCert TSA** — bundled-roots compatible.
- **GeoTrust TSA** — bundled-roots compatible (DigiCert-owned).
- **Comodo TSA** — bundled-roots compatible (CA-specific
  configuration).
- **Customer's existing PKI provider** — same logic as EU.

### Air-gapped or sovereign-cloud customers

- **Customer-internal TSA.** Most customers in this category run
  their own TSA as part of their existing PKI; if they don't, this
  is a pre-pilot prerequisite. Trust roots for the customer-internal
  TSA must be provided to the verifier.
- **Disable anchoring for the pilot, plan it for production.**
  Acceptable as a pilot-only stance if the customer's air-gap
  posture is strict; flag in the pilot acceptance criteria as an
  explicit non-goal.

## 4. Cost expectations

- Most enterprise TSAs charge per-token, typically **€0.001 - 0.01
  per timestamp**.
- At the default 24h cadence, a Store node generates **365 anchors
  per year** — annual TSA cost on the order of **€0.50-3.50 per
  node**.
- At the alternative 1h cadence, **8760 anchors per year** — annual
  cost ≈ **€10-90 per node**.
- TSA cost is rounding error compared to the surrounding pilot fee
  (€15-100K) and ongoing license (€30K+/year). It almost never
  drives the configuration choice.

## 5. Egress requirements

Production Onde nodes must reach the configured TSA endpoint.
Network egress posture varies:

| Customer posture            | TSA wiring                              |
|-----------------------------|------------------------------------------|
| Open egress (typical SaaS)  | Any internet TSA, no configuration.      |
| Allow-listed egress          | Configure egress allowlist for the TSA endpoint. Provide the customer's network team the FQDN + port (typically 80 or 443). |
| Air-gapped, no egress        | Customer-internal TSA, OR anchoring disabled. |
| Hybrid (some nodes air-gapped, some open) | Per-node config — bundle defaults for open nodes, customer-internal TSA for air-gapped. |

Configure egress before configuring anchoring; a node that cannot
reach its TSA logs `[anchor] FAILED reason="connect"` and the chain
proceeds without the anchor — the chain is still cryptographically
sound, but the affected segment will not have a third-party time
attestation. This is observable via the `onde.anchor.success_total`
metric (see `onde-store/docs/observability/`).

## 6. Configuration recipe

### 6.1 Customer-contracted TSA on Store

```yaml
# onde-store node config
timeAnchoring:
  enabled: true
  cadence: PT1H              # hourly
  redundancy: 1
  tsaUrls:
    - https://tsa.example-customer-pki.com/tsa
  tsaTrustRoots:
    - /etc/onde/anchor/customer-tsa-ca-chain.pem
```

### 6.2 Bundled defaults explicit (e.g. for clarity in the pilot)

```yaml
timeAnchoring:
  enabled: true
  cadence: PT24H
  redundancy: 1
  tsaUrls:
    - https://freetsa.org/tsr
    - http://timestamp.digicert.com
  # tsaTrustRoots omitted — bundled roots cover both endpoints.
```

This produces the same behaviour as the no-config default, but makes
it visible in the operator's config repo. Recommended for production
clarity.

### 6.3 Disabled (air-gap, pilot-only)

```yaml
timeAnchoring:
  enabled: false
```

The startup notice in §1 is suppressed; chains will produce no
external time anchors. Document this explicitly in the pilot
acceptance criteria — verifiers running over the pilot's `.owp` files
will report "no external time anchor" for every segment, which is
correct under the configuration but should not surprise an auditor.

## 7. Witness-side note

Per `SPEC_DECISIONS.md` D50.13 (and `architectures/augmentation.md`),
**Witness-side anchor scaffolding was removed for v0.1.0**. The
v1.1.2 OWP file format does not carry the per-leaf schema-hash
discriminator the verifier needs to surface anchors from a Witness
file.

External time anchoring in v0.1.0 ships **only on the Store-side
path**. Witness customers who need third-party time attestation
should:

- Archive `.owp` files into a write-once / WORM store with a TSA-
  signed object timestamp at the storage layer (S3 Object Lock with
  external timestamping, or equivalent), OR
- Re-emit the `.owp` files via a Store deployment for full anchor
  coverage (the Witness pilot's typical conversion path).

Witness-side anchoring returns post-MVP behind a customer-driven OWP
format bump.

## 8. Verification of anchored chains

The Java CLI verifier (`onde-verify`, the authoritative implementation
per spec §7.3) performs **full RFC 3161 verification** of each
anchor: the TimeStampToken signature against the TSA's signing
certificate, the certificate chain against the configured trust
roots, and the timestamped digest against the on-chain Merkle root.

The Python verifier (reference implementation) performs the same
verification through a parallel code path — used for cross-impl
conformance and for integration into Python-based audit pipelines.

The browser WASM demo at `verify.aryamind.ma` does NOT perform full
TSA-signature verification (per D-WASM-3 / F-15-PARTIAL framing as
DEMO scope, not a limitation). Use the Java CLI for any scenario
where the verification result has consequences. See
`verifier-routing.md` for the full routing matrix.

## 9. References

- `SPEC_DECISIONS.md` D50.7 — Default Store-side anchor wiring.
- `SPEC_DECISIONS.md` D50.8 — Default-enabled bundled TSA list.
- `SPEC_DECISIONS.md` D50.10 — Operator-facing startup notice.
- `SPEC_DECISIONS.md` D50.11 — Bundled TSA roots in the verifier.
- `SPEC_DECISIONS.md` D50.13 — Witness-side anchor removal.
- `verifier-routing.md` — verifier selection per scenario.
- `onde-store/docs/configuration.md` — exact YAML schema.
- `architectures/augmentation.md` — Witness-side anchoring note.
