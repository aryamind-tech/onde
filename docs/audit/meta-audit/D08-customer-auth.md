---
name: Meta-Audit D8 — Integration with customer authentication
description: Recon of SSO/OIDC/SAML/LDAP/OAuth integration surface (and lack thereof)
type: audit
---

# Meta-Audit Dimension 8 — Integration with customer authentication

## Recon performed

Time spent: ~15 min.

Commands:
- `grep -rln "OIDC|SAML|LDAP|OAuth|Kerberos|Active Directory|SSO|adfs|okta"` across Store, Witness, SDK, CLI, Verify mains and docs
- `grep -rn "ServerInterceptor|CallCredentials|Authorization|Principal"` for gRPC-layer auth surfaces
- Verified producer auth model (key-pair / EventSigner)

## Shipped state

- **No customer-IdP integration surface in v0.1.0.** Zero matches across Store + Witness + SDK + CLI + Verify mains for OIDC / SAML / LDAP / OAuth / Kerberos.
- **The only auth surfaces shipped:**
  - **Producer auth** — key-pair (Ed25519 reference signer + PKCS#11 HSM-backed). No human-user concept; producer-id is opaque + key-pair-bound.
  - **Inter-node auth** — mTLS via D46 TOFC (Trust-On-First-Connect). Self-signed per-node X.509 certs.
  - **License-tier auth** — JWT verification at startup (RS256). The license JWT is operator-issued; no end-user auth.
  - **No admin UI, no admin API, no per-user permission model** — there is no surface to gate behind SSO.
- **Multi-party signing exists (D49)** but is producer-to-producer threshold signing for the event payload, not user authentication.

## Gaps surfaced

### Gap 8.1: No customer-facing disclosure that Onde has no auth integration surface in v0.1.0

**Location:** No mention in `customer-success/store-pilot-playbook.md`, `witness-pilot-playbook.md`, `discovery-qualification.md`, or any deployment guide.

This is structurally identical to D6 Gap 6.3 — surfaced there. Repeated for completeness in this dimension.

**Severity:** Already counted in D6 Gap 6.3 (Medium).

**Effort/disposition:** See D6 Gap 6.3.

---

### Gap 8.2: Onde Witness doesn't authenticate producer event signatures end-to-end

**Location:** `onde-witness/witness-core/src/main/java/io/onde/witness/core/EventChainBuilder.java:78`

```
v1 leaf model: SHA-256(payload). No producer-key [verification]
```

The Witness leaf computation hashes the raw payload — it does NOT verify producer signatures before adding the event to the chain. The verifier downstream (`onde-verify` CLI / WASM) does verify producer signatures, but Witness itself takes Kafka messages at face value.

**Severity:** **Low.** This is intentional per the v1 leaf model — Witness's role is to bundle events into chained .owp files, not to authenticate producers. The downstream Java CLI verifier validates producer signatures (verified through the cross-impl harness 28/28 corpus).

But it should be explicit somewhere customer-facing: "Witness trusts Kafka messages as-given; producer-signature verification is the verifier's job." A customer who assumes Witness rejects unsigned events would be wrong.

**Customer-impact:** Low. The trust model is correct end-to-end (signature checked at verify time). But customer documentation doesn't make explicit that Witness is a passive bundler, not an active validator.

**Effort to close:**
- A (15 min): Add a paragraph to `witness-pilot-playbook.md` §11 or `configuration.md`: "Witness's role is to bundle events into chained .owp files; it does NOT verify producer signatures itself. The Java CLI verifier does. If your threat model requires inline producer-key validation, that's currently the verifier's responsibility."

**Proposed disposition:**
- Option 1 (close, A): 15-min doc.
- Option 2 (defer): Acceptable; arguably already implied by the architecture.
- Option 3 (document only): A.

## Dimensions not audited within D8

Within 15-min budget: did NOT inspect:
- Whether the License JWT's `customer_id` claim is mapped anywhere to a customer-side identity system (it's opaque per the issuer-CLI design)

## Summary

D8 surfaces **1 gap (8.1) that is already counted in D6 Gap 6.3** and **1 new Low-severity gap (8.2 — Witness signature-verification model not customer-disclosed)**.

The core observation: Onde v0.1.0 has no user-facing auth surface to integrate with customer IdPs. This is a deliberate scope choice (admin UI / API is post-v0.1.0). The recon-only finding is that this scope choice is NOT customer-disclosed in the pilot playbooks — addressed in D6 Gap 6.3 with a §4.3 pre-scripted answer.
