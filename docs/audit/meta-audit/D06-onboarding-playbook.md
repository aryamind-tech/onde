---
name: Meta-Audit D6 — Customer onboarding playbook completeness
description: Pilot playbook coverage of likely customer-scenario surprises
type: audit
---

# Meta-Audit Dimension 6 — Customer onboarding playbook completeness

## Recon performed

Time spent: ~30 min.

Commands:
- Read TOC of `store-pilot-playbook.md` (14 top-level sections, ~1050 lines)
- Read TOC of `witness-pilot-playbook.md` (14 top-level sections, ~830 lines)
- Sampled §7.4 "Common deployment surprises and resolutions" in both playbooks
- Grep'd both playbooks for: Java version, JDK, firewall, egress, TSA, mTLS, KMS, SSO, OIDC, SAML, LDAP, OAuth, SCIM, Kerberos, SOC2, FedRAMP, HIPAA, PCI, GDPR, air-gap
- Read `docs/customer-success/shared/discovery-qualification.md` for prequalification coverage
- Cross-checked witness-pilot-playbook §7.3 claim "Witness exposes Prometheus on :9090" against actual Witness code

## Shipped state

- **Both playbooks cover Stage 0 → Stage 9** (Wedge → Engagement-shape → Stage-map → Proposal → Contract → Kickoff → Deployment → Validation → Pilot-wrap-up → Conversion-or-exit). 14 sections each.
- **§4.3 "Common proposal-stage questions"** in both: multi-region, Python SDK, 5-node clusters, license duration, etcd, GDPR.
- **§7.3/§7.4 "Common deployment surprises"** are real-scenario-aware: Store covers etcd-sharing, TSA-egress-blocked, networked-storage latency, non-Java producers, load-profile-exceeds-3-node. Witness covers Kafka-mTLS, S3-KMS-encryption, FreeTSA-DNS-blocked-irrelevant, non-Prometheus monitoring.
- **§11 "Known v0.1.0 limitations" is honest**: F-7 producer-restart, single-region only, Java SDK only, F-15-PARTIAL not-actually-a-limitation, D50.13 Witness anchoring removed.
- **§7.2 "Minimal reference config"** in each playbook gives copy-paste-ready Store config / Witness YAML.

## Gaps surfaced

### Gap 6.1: CRITICAL — Witness pilot playbook claims `:9090` Prometheus endpoint that does not exist

**Location:** `onde/docs/customer-success/witness-pilot-playbook.md:554`

> Witness exposes Prometheus on `:9090`

**Reality:**
- Witness Java code has zero HTTP listeners (`grep "HttpServer|Jetty|Spark|HttpHandler|ServerSocket|InetSocketAddress"` in witness-server + witness-core returns nothing).
- WitnessServerApplication uses `SimpleMeterRegistry` (in-process Micrometer only).
- The Witness Dockerfile `EXPOSE 8080 9090` is metadata-only; no listener is wired.
- The K8s test-plan manifest at `onde-witness/docs/test-plans/k8s-rancher/manifests/32-witness-deployment.yaml` (described as "customer-facing" in its README:3) has startup/liveness probes targeting `/healthz` on port `9090`.

Consequence: if a pilot customer follows the K8s test plan, the pod startup probe gets connection-refused on `:9090`, fails 30× in 150s, and enters CrashLoopBackOff. The pilot fails on Day 1.

**Severity:** **Critical.** Direct deployment-blocking drift between customer-facing materials and shipped binary. This is the kind of gap the LAUNCH.07 audit was designed to surface — exactly the iteration-pattern problem the prompt named.

**Customer-impact:** First pilot customer attempting K8s deployment per the test plan. Affects both Witness pilot customers (per-tested topology) and any customer expecting to wire Prometheus per the playbook.

**Effort to close:**
- A (4-8h): Wire a real Micrometer Prometheus exporter + simple `/healthz` endpoint inside WitnessServerApplication. Open ports 8080 (metrics) and 9090 (health) via JDK's built-in `com.sun.net.httpserver.HttpServer` (zero new deps). Add tests.
- B (1-2h): Remove `:9090` claim from witness-pilot-playbook + remove `EXPOSE` from Dockerfile + remove probes from the K8s manifest. Document Witness observability as "SLF4J logs only at v0.1.0; metrics/health endpoints in v0.1.x." Explicit deferral framing.
- C (defer-with-customer-disclosure): Same as B + explicit F-MN-style finding in `onde-verify-python/findings.md`.

**Proposed disposition:**
- Option 1 (close, B is the realistic v0.1.0 path; A is the right long-term shape): B reverts the over-claim, leaves Witness in a coherent state (no HTTP endpoints, no probe expectations, SLF4J observability). 1-2h budget. The Witness pilot doesn't need real-time metrics to succeed; Aryamind support absorbs Witness incidents during the first pilot.
- Option 2 (close, A): The right long-term answer. 4-8h. Out of scope for a single closeout-style commit but appropriate for v0.1.x.
- Option 3 (document only): Same as B.

---

### Gap 6.2: No coverage of customer Java version mismatch

**Location:** Neither playbook discusses what happens if the customer's Java production environment is JDK 11 or 17 rather than 21.

**Reality check:** The Witness/Store Docker images both `FROM eclipse-temurin:21-jre-jammy` — the runtime is bundled. So customer Java version doesn't matter for the server side. But for SDK integration (Spring Boot starter, direct Java API), the customer's application needs Java 21 to consume `io.onde:onde-sdk-java` if compiled targeting 21.

**Severity:** **Medium.** Spring Boot 3 already requires Java 17+, so most modern Spring Boot customers are on 17 or 21. But customers on Spring Boot 2 / Java 11 / Java 8 (still common in enterprise) would hit a `UnsupportedClassVersionError` at runtime.

**Customer-impact:** A prospect's "we use Spring Boot 2.7 and Java 11" disclosure during Discovery would today get a "let me check" rather than a clear "Java 11 needs an SDK target backport; this is v0.1.x work."

**Effort to close:**
- A (30-60 min): Add a §4.3 row to both playbooks: "What Java version does our SDK require?" → "Java 21; Spring Boot 3.x. If customer is on Java 11/17, that's a v0.1.x backport conversation."
- B (30 min): Add to `discovery-qualification.md` a checklist item "Customer's producer Java version: must be 21 (or accept v0.1.x backport timeline)."

**Proposed disposition:**
- Option 1 (close, A + B): Cheap; pre-empts a real Discovery surprise.
- Option 2 (defer): Acceptable; first pilot is likely a green-field engagement on modern Java.
- Option 3 (document only): A.

---

### Gap 6.3: No coverage of customer SSO/IdP integration

**Location:** Neither playbook discusses how Onde integrates with the customer's identity provider (Okta, Azure AD, Google Workspace, ADFS, etc.).

**Reality check:** Onde has no SSO/IdP integration in v0.1.0. There's no user concept at all in the data plane — producers authenticate via key-pair, the operator is whoever has the license JWT, and there's no admin UI to gate behind SSO. So "SSO integration" is largely a non-event.

But customers expect this question to be answered. A compliance lead at a regulated enterprise will ask "how does this integrate with our IdP?" during Discovery and a non-answer reads as immature.

**Severity:** **Medium.** Customer-management gap, not technical gap. The right answer is "v0.1.0 has no user-facing auth surface to gate; SSO becomes relevant when we ship an admin UI / API in v0.x."

**Customer-impact:** Discovery-stage friction; prospects expecting SSO discussion get unprepared "we don't have that yet." Costs trust.

**Effort to close:**
- A (30 min): Add a §4.3 row in both playbooks: "How does this integrate with our SSO/IdP?" → "v0.1.0 has no user-facing auth surface to gate (no admin UI, no per-user API; producers use key-pair). SSO integration becomes relevant once an admin surface ships in v0.x."

**Proposed disposition:**
- Option 1 (close, recommended): A. 30-min doc. Pre-emptive.
- Option 2 (defer): Acceptable; can be addressed Discovery-call by Discovery-call.
- Option 3 (document only): A.

---

### Gap 6.4: No coverage of customer compliance audit timeline (SOC2, ISO 27001, PCI, FedRAMP, HIPAA)

**Location:** Neither playbook discusses what Aryamind can show a compliance auditor / DPO / risk officer.

**Reality check:** Only mention is `witness-pilot-playbook.md:336` — "Customer will require GDPR / data processing addenda." That's a contract surface, not a runbook for "what does the auditor need from us."

**Severity:** **Medium-High** for the target buyer profile (regulated-enterprise compliance leads). The wedge identity is forensic accounting + regulated industries — these customers' compliance teams WILL ask for Aryamind's SOC2 report, ISO 27001 cert, FedRAMP authorization status, sub-processor list, encryption-at-rest statement, vulnerability disclosure policy. Aryamind has none of these for v0.1.0 (pre-revenue solo-founder; certifications take 6-18 months and €€€).

The honest answer is "we're pre-certification; here's what we have today" (SBOM, signed artifacts, third-party code review chain, EU-only data-residency since we don't host customer data, etc.). But the playbook doesn't pre-script this conversation.

**Customer-impact:** Discovery-stage friction with enterprise compliance leads; the kind of question that ends a deal if Aryamind appears unprepared.

**Effort to close:**
- A (1-2h): Author `customer-success/shared/compliance-posture.md` — a single page covering: certification status (pre-certification; documented in writing), data residency (we don't host customer data; .owp files live in customer's S3), encryption (artifact-level signatures; in-cluster mTLS), vulnerability disclosure policy, sub-processor list (none for v0.1.0; Aryamind is the sole operator), what evidence we can produce TODAY (SBOM, signed artifacts, cross-impl harness 3-way agreement, code review trail).
- B (30 min): Add a §4.3 row in both playbooks: "What's your compliance posture? Can you show us a SOC2 report?" → "We're pre-certification (€€€ + 6-18mo work). Here's what we have today: [bullet list]. Happy to add specific evidence requests to your delivery package."

**Proposed disposition:**
- Option 1 (close, A + B): The dedicated compliance-posture page is the right shape. The §4.3 row is the shortcut.
- Option 2 (defer): Risky — compliance leads will ask, and an unprepared answer is deal-killing.
- Option 3 (document only): A is the disclosure shape.

---

### Gap 6.5: No coverage of air-gapped deployment beyond brief pricing mention

**Location:** `store-pilot-playbook.md:390` and `witness-pilot-playbook.md:284` mention air-gapped deployments as pricing inputs ("Hybrid, air-gap, or on-prem with restrictive policy → upper band") but no playbook section covers what air-gapped delivery actually entails.

**Reality check:**
- License JWT: shipping is fine, JWT verification is offline (LicenseVerifier has bundled public key).
- Image distribution: `deployment.md:107` references the build-store.yml tarball as "fallback for air-gapped customers." Plausible.
- Maven artifacts: needed for SDK integration during build. Air-gapped customers would mirror Maven Central into an internal Nexus/Artifactory and consume from there. Doable.
- TSA endpoints: FreeTSA/DigiCert are external; air-gapped customers either accept no time anchoring (`timeAnchoring.enabled: false`) or contract a customer-internal TSA. The Store config supports this; the playbook deployment surprises mentions it.
- etcd: customers supply their own. Fine.

So air-gapped is largely doable; the playbook just hasn't enumerated it.

**Severity:** **Low-Medium.** Air-gapped is a regulated-industry common requirement (defense, healthcare, classified). Aryamind would benefit from a "Air-gapped pilot variant" section that pre-answers the recurring questions.

**Effort to close:**
- A (1-2h): Author `customer-success/shared/air-gapped-deployment.md` covering: image delivery (Channel B signed tarball), license delivery (offline JWT), Maven mirror, TSA choices (internal TSA or anchor-disabled with documented trade-off), validation-pipeline impact (the cross-impl harness needs no Internet; Aryamind ships fixtures).
- B (30 min): Add a §4.3 row to both playbooks.

**Proposed disposition:**
- Option 1 (close, A + B): A is the comprehensive shape; B is the shortcut.
- Option 2 (defer-with-framing): Acceptable; first pilot is unlikely to be air-gapped. Drives the writeup when first such prospect surfaces.
- Option 3 (document only): A.

## Dimensions not audited within D6

Within 30-min budget: did NOT inspect:
- `customer-success/shared/discovery-qualification.md` end-to-end (sampled only)
- `customer-success/shared/time-anchoring-config.md` for completeness
- `customer-success/shared/cli-delivery-channels.md` for accuracy
- `customer-success/templates/*` (8 template files: discovery-summary, discovery-call-agenda, discovery-email, retrospective, kickoff-agenda, pilot-completion-report, weekly-status-report, acceptance-document)
- K8s test plans for Store (Witness's k8s-rancher plan was sample-checked)

## Summary

D6 surfaces **1 Critical gap (6.1 — Witness :9090 claim drifts from shipped code, deploy-blocking on K8s test plan)**, **3 Medium gaps (6.2 Java version, 6.3 SSO, 6.4 compliance)**, **1 Low-Medium gap (6.5 air-gapped)**.

Gap 6.1 is the dimension's standout finding and exactly the pattern LAUNCH.07 was meant to surface: a customer-facing playbook over-promising a shipped capability, with a customer-facing K8s manifest that depends on that capability. Either the implementation lands (Option A: ~4-8h Micrometer + HttpServer wiring) or the over-claim retracts (Option B: ~1-2h doc/Dockerfile/manifest cleanup with explicit deferral framing).
