# Compliance Posture — Onde v0.1.0

**Audience.** Customer compliance leads, DPOs, security/risk officers,
procurement-stage prospects asking "what's your compliance posture?"
Pre-empts the Discovery-stage compliance-question class that otherwise
gets answered ad-hoc.

**Honest framing.** Aryamind is pre-revenue (solo founder/operator).
Formal compliance attestations cost €€€ and 6-18 months. Onde v0.1.0
does NOT carry SOC 2 / ISO 27001 / FedRAMP attestations. What it DOES
carry is the evidence-grade primitives a customer compliance team can
use to build their own attestation story on top.

## Current attestation status

| Standard | Status | v0.1.x trigger / v0.2.0 target |
|---|---|---|
| **SOC 2 Type I** | Not yet pursued | First paying customer signal → SOC 2 Type I gap analysis |
| **SOC 2 Type II** | Not yet pursued | v0.2.0 cycle; ~12-18 months from Type I scope-lock |
| **ISO/IEC 27001** | Not yet pursued | v0.2.0 target; bundles with SOC 2 Type II prep |
| **FedRAMP** | Out of scope | Not a v0.x target market. Defense / classified-data customers should expect v1.x discussion |
| **HIPAA BAA-enabled** | Out of scope for v0.1.0 | v0.1.x if pharma / healthcare customer signal warrants |
| **GDPR (data processor)** | See [gdpr-considerations.md](gdpr-considerations.md) | Disclosed architectural constraint — append-only chain ↔ Article 17 |
| **PCI-DSS** | N/A | Onde does not handle cardholder data |

## What Onde provides for a compliance audit today

These are the primitives an auditor / compliance lead can consume now:

### Cryptographic integrity primitives

- **Append-only signed chain.** Every event is producer-signed
  (Ed25519 or PKCS#11 HSM-backed); every entry is hash-chained to
  the prior entry. Mutating one event invalidates every subsequent
  hash — chain integrity is constructive, not promised.
- **Cross-implementation verification (28/28 three-way agreement).**
  Java + Python + WASM verifiers agree byte-for-byte on PASS / first-
  failure-step / attribution across the published corpus. Verifier
  diversity is the evidence-grade primitive: a customer's auditor can
  use whichever implementation they trust and reach the same verdict.
- **RFC 3161 time anchoring.** Store-side anchoring via FreeTSA and
  DigiCert (configurable). External notary signs the chain head at
  cadence; auditors can verify the anchor independently against the
  TSA's certificate chain.
- **Multi-party signature support (D49).** Threshold signing across
  named producer parties — useful when a single producer key is too
  much trust concentration.
- **Cosign keyless signing on every release artifact.** Sigstore /
  Rekor transparency log records every signed artifact + GitHub
  Actions OIDC identity. Customer can reproduce the trust chain to
  the GitHub Actions workflow ref + commit SHA.
- **CycloneDX SBOM per container image.** Released alongside every
  Witness / Store image build.

### Customer-controlled deployment

- **No SaaS dependency at runtime.** Onde Store + Witness run
  entirely within customer infrastructure. Aryamind does not host
  customer event data. The `.owp` files live in customer-controlled
  S3 / filesystem / persistent volumes.
- **License JWT verification is offline.** No call-home for license
  validation; the JWT signature is verified against the bundled
  public key at startup. Aryamind cannot remotely disable a deployed
  Onde instance during the license window.
- **Customer-managed signing keys.** Private keys never leave
  customer infrastructure. PKCS#11 HSM backing is shipped (D52);
  AWS CloudHSM / Azure HSM / SoftHSM2 are operator-supported paths.

### Audit-trail primitives

- **per-node mTLS trust log.** Every TOFC trust-establishment is
  recorded in `node-trust/log.dat` per D46.3 — an append-only audit
  trail of which peer certs this node has accepted.
- **License verification events emitted at startup.** `[license]
  verified: customer=…, tier=…, expires_at=…` lines on stderr at
  every boot. Operators ingest into their SIEM via standard log-
  aggregation pipelines.
- **Operational state-transitions emitted via bracketed-tag stderr
  lines.** `[mtls]`, `[disk-guard]`, `[node-health]`, `[time-
  anchoring]`, `[startup-audit]`, `[mbrm]` — documented in
  `onde-store/docs/observability/logging.md` "Important events to
  monitor" table.

## What Onde does NOT yet provide

Honest disclosure of gaps that a compliance audit will surface:

- **No SOC 2 attestation report.** Pre-certification per above.
- **No third-party penetration test report.** Will commission with
  first paying customer scope.
- **No automated dependency CVE scanning in CI** (LAUNCH.07 Gap 13.3
  — Dependabot enablement on the v0.1.x close list).
- **No formal data classification framework.** Customer payload
  contents are opaque to Onde by design; data-classification policy
  is a customer responsibility.
- **No automated PII detection.** Customer responsibility — Onde
  records what the producer commits.
- **No consolidated internal-audit-log surface for security-relevant
  operations.** Per-event signing + mTLS trust log + license events
  exist as fragments (see above); a single `AuditLog` SLF4J marker
  scheme is v0.1.x (LAUNCH.07 Gap 9.1).

## Customer responsibilities

The compliance posture above is shared between Aryamind (publisher of
the verifiable software) and the customer (operator of the deployment).
Customer responsibilities at v0.1.0:

- **Operational access control.** Who can `kubectl exec` into a Store
  pod? Who has the signing-key passphrase? Who can read the license
  JWT? Customer's RBAC / IAM / secret-management.
- **Backup encryption at rest.** Operations runbook §1 documents the
  backup procedure; encryption-at-rest of the backup tarball is
  customer's choice (KMS-encrypted bucket, age, GPG, Vault Transit).
- **Network security policy.** Inter-node mTLS is wired by Onde;
  network-segmentation, NetworkPolicy resources, perimeter firewall
  rules are customer policy. v0.1.0 helm chart does not ship a
  NetworkPolicy template (LAUNCH.07 catalog "What's NOT" section).
- **Audit log retention beyond Onde's chain.** Onde's chain covers
  "evidence of business events"; operator commands (who ran what
  `kubectl exec`, who rotated which key) live in the customer's SIEM
  and are out of Onde's scope.

## Roadmap

| Milestone | Compliance target |
|---|---|
| **v0.1.0 launch (now)** | Documented posture (this doc) + customer-disclosure conventions |
| **v0.1.x (first paying customer signal)** | SOC 2 Type I gap analysis + remediation start. Internal audit-log surface (LAUNCH.07 Gap 9.1 A-shape). |
| **v0.2.0** | SOC 2 Type II audit cycle initiated. ISO 27001 prep bundles in. |
| **v1.0.0+** | Standing SOC 2 Type II + ISO 27001; FedRAMP discussion for defense / classified prospects. |

## How to use this document

- **Discovery-stage:** share with prospect's compliance lead during
  qualification. Frame Aryamind's pre-certification status alongside
  the customer-controlled-deployment story.
- **Pilot kickoff:** review jointly with customer's risk / security
  team. Document any specific evidence requests as part of the
  pilot's acceptance criteria.
- **Pilot validation:** the §"What Onde provides" primitives map to
  specific evidence items the customer's auditor can verify.

## See also

- [`gdpr-considerations.md`](gdpr-considerations.md) — GDPR Article 17
  ↔ append-only chain architectural disclosure
- [`data-residency.md`](data-residency.md) — single-region v0.1.0
  scope; multi-region v0.2.0 framing
- [`forensic-replay.md`](forensic-replay.md) — auditor-facing replay
  walkthrough
- `onde-store/docs/operations.md` — operational runbook (what
  operators can show an auditor on the day)
