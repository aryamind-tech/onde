---
name: Meta-Audit D9 — Compliance and regulatory attestation surfaces
description: What v0.1.0 can show a SOC2 / ISO 27001 / GDPR / FedRAMP auditor
type: audit
---

# Meta-Audit Dimension 9 — Compliance and regulatory attestation

## Recon performed

Time spent: ~20 min.

Commands:
- `grep -rln "AuditLog|audit_log|audit\\.event|securityEvent|auditEntry"` in Store + Witness mains
- `grep -rn "retention|gdpr|right.*forgotten|deletion request"` in mains
- `ls onde/docs/compliance/`, `ls onde/docs/security/` — both nonexistent
- `find onde -name "privacy*" -o -name "DPA*"` — nothing
- `grep -rln "sub-processor|subprocessor|DPIA|data processing agreement|data residency"` across docs
- Read `customer-success/shared/forensic-replay.md` for auditor-facing material
- Read enumerated `discovery-qualification.md`, `discovery-summary.md` for compliance question coverage

## Shipped state

- **Onde's data model is append-only by design** — every event hash is signed, chained, and verifiable. This is the wedge: "evidence that hasn't been altered." It's an intentional architectural feature, not a gap.
- **`customer-success/shared/forensic-replay.md` exists** as an auditor-facing replay walkthrough. Documents HLC-range queries, .owp export, cross-impl verification, evidence-summary PDF (LAUNCH.06 Item 6b).
- **External time anchoring via RFC 3161** (FreeTSA + DigiCert) provides notary-trust for the chain's timestamps, an evidence-grade primitive forensic auditors recognize.
- **Cross-impl harness 28/28** three-way agreement (Java + Python + WASM) is an evidence-grade primitive that survives auditor-skepticism.
- **License verification at startup with audit-friendly stderr** (`[license] verified: customer=X, tier=Y, expires_at=Z`) — operator-visible.
- **`MtlsHandshake.java` records Subject DN on cert acceptance** — at least one auditable record of trust-establishment.

## Gaps surfaced

### Gap 9.1: No internal audit log for security-relevant operations

**Location:** No `AuditLog`, `audit_log`, `audit.event`, `securityEvent` matches in any main source set.

**Reality:**
- License verification: logs to stderr with customer-id + tier + expiry (good — but stderr is not audit-grade).
- mTLS trust-on-first-connect: writes to per-node `node-trust/log.dat` (per D46.3). This IS an audit log of trust decisions — narrow scope, but it exists.
- Key rotation: per operations.md §5, requires operator to manually swap key files; no internal event emitted.
- Failed authentications, denied gRPC calls: no central log.
- Configuration changes: there's no admin API in v0.1.0, so the only "config change" is restart-with-different-flags. No event emitted.

For a SOC2 Type 2 audit specifically, the auditor expects:
- Append-only audit trail of key-operations (key generation, key rotation, key compromise declarations).
- Trail of license-verification events.
- Trail of mTLS trust-establishment decisions.
- Operator-action correlation (who restarted what, when).

v0.1.0 has fragments — `node-trust/log.dat` for trust, `compromise/*` chain for D33 key-compromise declarations, `journalctl` / `kubectl logs` for the rest. But there's no consolidated audit-trail surface.

**Severity:** **Medium-High** for the target buyer profile. SOC2 / ISO 27001 customers will list this as a finding in their own audit prep.

**Customer-impact:** Compliance-lead pilot customer asks "show me the audit trail for the past 90 days of trust-establishments and license-verifications" — Aryamind composes the answer from disparate sources rather than a single surface.

**Effort to close:**
- A (8-16h): Add a structured `AuditLog` SLF4J marker scheme; emit JSON-formatted security events for: license-verify success/fail, mTLS-trust accept/reject, key-rotation start/end, key-compromise declaration, etcd-promote-fail, primary-promotion. Document the schema in compliance.md. Customer can ingest into their SIEM.
- B (2-4h): Document what _is_ already auditable and where to find it: `node-trust/log.dat` schema, `compromise/<producer>/` chain shape, journalctl/kubectl-logs grep patterns for license verifications.
- C (defer): Document as v0.1.x; first pilot customer's compliance team gets a hand-held audit-prep walkthrough.

**Proposed disposition:**
- Option 1 (close, B): Realistic v0.1.0 minimum. Documents what exists; doesn't add code. ~2-4h.
- Option 2 (close, A): Right long-term answer; ~half-week of code work. Post-pilot.
- Option 3 (defer-with-framing, C): Acceptable if the first pilot is not compliance-heavy.

---

### Gap 9.2: No compliance-posture document for prospects / pilot customers

**Location:** `onde/docs/compliance/` doesn't exist. `onde/docs/security/` doesn't exist. No `privacy-policy.md`, no `data-processing-addendum.md`, no `subprocessor-list.md`.

**Reality:** Aryamind is pre-certification (no SOC2, no ISO 27001, no FedRAMP). For a solo-operator SARL targeting forensic accounting / regulated finance, the prospect's compliance lead WILL ask "what's your compliance posture?" The honest answer requires preparation.

**Severity:** **Medium-High.** Already counted in D6 Gap 6.4. Repeated for completeness.

**Effort/disposition:** See D6 Gap 6.4.

---

### Gap 9.3: GDPR right-to-be-forgotten is architecturally incompatible with the chain; not customer-disclosed

**Location:** No mention in pilot playbooks or configuration docs.

**Reality:** Onde's value proposition is "append-only, tamper-evident chain." This is fundamentally incompatible with GDPR Article 17 (right to erasure) if PII is included in event payloads. A customer who deletes one event from the chain breaks every subsequent event's hash. There are workarounds (per-event payload encryption with per-subject keys, then key destruction; "crypto-shredding") but they're not documented.

**Severity:** **Medium-High.** A GDPR-aware DPO will reject Onde immediately if PII goes onto the chain unencrypted. Pilot pre-qualification needs to surface this.

**Customer-impact:** Discovery-stage friction with EU customers. Conversely, EU pilots that go forward without the discussion may hit a regulator complaint later. Costly either way.

**Effort to close:**
- A (1-2h): Author `customer-success/shared/gdpr-considerations.md` covering: (1) what should NOT go onto the chain (raw PII, deletable financial records); (2) what CAN go onto the chain (hashed/encrypted-with-customer-key event references, immutable transaction records that have legal-retention obligations anyway); (3) crypto-shredding pattern for hybrid use; (4) DPA contract surface ("Aryamind is not a sub-processor; customer hosts the chain").
- B (30 min): Add a §4.3 row to both playbooks: "How does Onde handle GDPR right-to-erasure?" → "Onde is append-only by design; full erasure breaks the chain. Recommended patterns: (a) put references to data on the chain, not the data itself; (b) use crypto-shredding (encrypt-then-discard-key) for hybrid use. We don't recommend Onde for raw-PII event capture."

**Proposed disposition:**
- Option 1 (close, A + B): Comprehensive disclosure. Pre-empts DPO rejection.
- Option 2 (close, B alone): Cheap minimum; can be elaborated post-first-EU-pilot.
- Option 3 (defer): Risky — EU pilots will surface this; better surfaced first by Aryamind.

---

### Gap 9.4: Data residency story not formalized

**Location:** Mentioned only in passing in `discovery-qualification.md:75-85` ("Who can block the deal? data residency review"). No formal answer.

**Reality:** The honest answer is: "Aryamind does not host customer data; the .owp files and the Store chain live on customer-controlled infrastructure (customer's S3 bucket, customer's K8s cluster). Aryamind hosts only the Maven Central artifacts (via Sonatype), the GitHub Releases (via GitHub), and the optional telemetry endpoint (default-disabled). For air-gapped customers, even Maven Central can be mirrored internally."

This is a strong story but it's not written down.

**Severity:** **Low-Medium.** Customer compliance team asks; Aryamind answers ad-hoc.

**Effort to close:**
- A (1h): Author `customer-success/shared/data-residency.md` (or section in compliance-posture.md from Gap 9.2).
- B (15 min): Add a §4.3 row.

**Proposed disposition:**
- Option 1 (close, A): Recommended; bundles with Gap 9.2 and 9.3 into a single compliance-posture writeup.
- Option 2 (close, B): Cheap shortcut.
- Option 3 (defer): Acceptable.

## Dimensions not audited within D9

Within 20-min budget: did NOT inspect:
- Whether the License JWT's `customer_id` claim can serve as a SOC2 customer-identifier audit primitive (likely yes but not documented)
- Witness's existing log format for audit-grade structured logging (the SLF4J binding "defaults to JSON on stdout" per configuration.md — could be ingested into a SIEM directly)
- KMS / HSM integration for customer-controlled-key compliance posture (PKCS11 is shipped — that's a strong compliance primitive for the right buyer)

## Summary

D9 surfaces **3 Medium-High gaps (9.1 audit log, 9.2 compliance posture [D6 Gap 6.4 ref], 9.3 GDPR disclosure)** and **1 Low-Medium gap (9.4 data residency)**. All four are doc-creation gaps, not code gaps. The shipped architecture (append-only chain, customer-hosted .owp, mTLS, RFC 3161, cross-impl verifier) provides strong compliance primitives — they just aren't packaged into a "here's our compliance posture" disclosure for the buyer.

Notable positive observation: `customer-success/shared/forensic-replay.md` is an auditor-facing artifact that does exactly what an evidence-grade audit handoff needs. It's the right shape; Aryamind needs 3-4 more docs in the same shape (audit-trail-surfaces, GDPR-considerations, data-residency, compliance-posture) to round out the compliance-disclosure stack for the wedge identity.
