---
name: Meta-Audit CATALOG
description: Master ranked catalog of gaps surfaced across 16 dimensions
type: audit
---

# Meta-Audit Catalog

**Compiled:** 2026-05-12 (LAUNCH.07).
**Recon-only output.** No code changes; no readiness verdicts. The operator reads this and decides the complete scope.

## Summary

| Metric | Value |
|---|---|
| Dimensions audited | 16 of 16 |
| Dimensions skipped (out of time) | 0 |
| Total time spent on recon | ~6.5 hours |
| Total gaps surfaced (counted across dimensions; some cross-referenced) | 56 |
| Unique gaps after de-dup (cross-refs collapsed) | ~47 |
| **Critical** severity gaps | 3 |
| **High** severity gaps | 2 |
| **Medium-High** severity gaps | 5 |
| **Medium** severity gaps | 14 |
| **Low-Medium** severity gaps | 10 |
| **Low** severity gaps | 13 |
| Estimated total close-everything effort | ~80-130 hours |
| Estimated "close only Critical + High" effort | ~14-26 hours |

Severity definitions used throughout:
- **Critical** — Deploy-blocking, data-loss-causing, or actively wrong customer-facing claim that will fail on first pilot.
- **High** — Real customer-impact blocker for the first production engagement (e.g., Maven Central release rejection, security gap).
- **Medium-High** — Pre-empts a stakeholder rejection (compliance lead, procurement, DPO) during Discovery / pilot scoping.
- **Medium** — Operational friction; customer-management gap; CI flake risk.
- **Low-Medium** — Polish; defense-in-depth; small drift that customer would notice but not be blocked by.
- **Low** — Cosmetic; tech-debt; documentation polish.

## Gaps ranked by Severity × Effort

### Critical

| ID | Dimension | Description | Severity | Effort | Proposed |
|----|-----------|-------------|----------|--------|----------|
| 6.1 | D6 onboarding | Witness `:9090` Prometheus claim drifts from shipped code; K8s test plan probes will CrashLoopBackOff | Critical | A: 4-8h (wire HttpServer) / **B: 1-2h (retract claim + document deferral)** | B for v0.1.0 |
| 7.1 | D7 deployment | Store helm chart silently uses `emptyDir`; data lost on every pod restart | Critical | A: 4-6h (add PVC template, StatefulSet conversion) / **B: 1-2h (rename field + load disclosure)** | **A** strongly recommended; can't ship with silent-data-loss footgun |
| 13.1 | D13 licensing | Apache 2.0 module jars (`onde-protocol`, `onde-sdk-java-core`, `onde-verify`) do NOT bundle LICENSE in META-INF — Maven Central release risk | Critical-ish (High packaging-wise) | A: 1-2h (add `<resources>` block) | A — before any Maven Central deploy |

### High

| ID | Dimension | Description | Severity | Effort | Proposed |
|----|-----------|-------------|----------|--------|----------|
| 1.1 | D1 security | `MigrationOrchestrator.openChannel()` uses plaintext gRPC (same class as LAUNCH.06 mTLS fix) | High | A: 1.5-3h (mirror LAUNCH.06 Item 1 shape) | A — close before launch |
| 9.1 | D9 compliance | No internal audit log for security-relevant operations (license-verify, mTLS trust, key-rotation) — SOC2-style audit asks unanswered | Medium-High | A: 8-16h (AuditLog SLF4J marker scheme) / B: 2-4h (document what exists) | **B** for v0.1.0; A in v0.1.x |

### Medium-High

| ID | Dimension | Description | Severity | Effort | Proposed |
|----|-----------|-------------|----------|--------|----------|
| 6.4 | D6 onboarding | No compliance-posture document for prospects (SOC2 / ISO 27001 / FedRAMP status) | Medium-High | A: 1-2h (compliance-posture.md) | A — pre-empts deal-killing Discovery friction |
| 9.2 | D9 compliance | No compliance-posture document (cross-ref D6 Gap 6.4) | Medium-High | Counted in 6.4 | Folded into 6.4 |
| 9.3 | D9 compliance | GDPR right-to-erasure architecturally incompatible with chain — not customer-disclosed | Medium-High | A: 1-2h (gdpr-considerations.md) | A — pre-empts EU pilot rejection |
| 16.1 | D16 performance | No measured real-hardware single-node throughput baseline (PLACEHOLDER only) — already deferred LAUNCH.06 | Medium-High | A: 1-2wk operator + 1wk code (close 4 execution gaps) | **Defer** per existing LAUNCH.06 framing |
| 16.5 | D16 performance | No measured Witness throughput (PLACEHOLDER) — same class as 16.1 | Medium-High | Same as 16.1 | **Defer** per existing |

### Medium

| ID | Dimension | Description | Severity | Effort | Proposed |
|----|-----------|-------------|----------|--------|----------|
| 1.4 | D1 security | LicenseVerifier has no revocation mechanism | Medium | A: 4-8h (CRL) / **B: 2-3h (file-deny-list)** / C: defer | C for v0.1.0 |
| 2.1 | D2 docs | `onde query --producer-id` in operations.md §14.5 — flag doesn't exist (real flag is `--producer`) | Medium | **A: 5 min** | A — trivial 3am-footgun removal |
| 4.2 | D4 errors | Witness has no operations runbook | Medium | A: 4-8h (mirror Store) / **B: 2-3h (slim version)** | B; A in post-pilot polish |
| 5.1 | D5 release | GPG key rotation procedure not documented or rehearsed | Medium | A: 2-4h (doc + rehearse) / **B: 1-2h (doc only)** | A or B before launch |
| 5.6 | D5 release | License-issuer workflow has no per-issuance audit trail beyond 90d GH Actions retention | Medium | A: 1-2h (commit-back CSV) | A — pilot-scale audit hygiene |
| 6.2 | D6 onboarding | No coverage of customer Java version mismatch (JDK 11/17 backport) | Medium | A: 30-60 min (4.3 row + qualif doc) | A |
| 6.3 | D6 onboarding | No coverage of SSO/IdP integration (the right answer is "we have no surface to gate") | Medium | A: 30 min (§4.3 row) | A |
| 7.2 | D7 deployment | `prometheus-rules.yaml` references `onde_replication_lag_seconds` which is NOT implemented (always returns no-data) | Medium | A: 30 min (rewrite rules to use implemented metrics) | A — silent-broken-alerts is worse than no alerts |
| 7.4 | D7 deployment | Witness has no production deployment artifact (no Helm chart, no systemd, no deployment.md) | Medium | A: 8-12h (full mirror of Store) / **B: 2-4h (Helm chart only)** | B for v0.1.0 |
| 10.1 | D10 upgrade | No documented RocksDB CF migration mechanism — first non-trivial 0.1.x ship blocks here | Medium | A: 4-8h (runner) / **B: 1-2h (cf_meta version tracking)** / C: defer | B is cheapest defensive |
| 12.1 | D12 harness | 8 of 16 verifier step IDs have no tampering fixture (28/28 → could be 36/36 with half-day budget) | Medium | A: 4-8h (8 fixtures) / **B: 2-3h (4 high-value fixtures)** | B |
| 12.2 | D12 harness | No replay-attack fixture (duplicate event) | Medium | A: 1-2h (multi-event corpus + tamper) | A — canonical attack class |
| 13.2 | D13 licensing | No third-party license aggregation report (procurement-friendliness gap) | Medium | A: 1-2h (mvn license:aggregate) | A or B (defer to SBOM tools) |
| 13.3 | D13 licensing | No dependency CVE scanning in CI | Medium | A: 4-8h (OWASP DC) / **B: 30min × 11 repos (Dependabot)** | B minimum |
| 14.1 | D14 tests | 48 Thread.sleep sites in tests; zero Awaitility; real CI-flake risk on slower runners | Medium | A: 4-8h (full migrate) / **B: 1-2h (top 2 files)** / C: 1h (raise timeouts) | B |
| 15.1 | D15 tooling | No `onde diagnostic` state-dump CLI subcommand for incident response | Medium | A: 4-8h | A — pilot-quality-of-life; or defer |

### Low-Medium

| ID | Dimension | Description | Severity | Effort | Proposed |
|----|-----------|-------------|----------|--------|----------|
| 1.2 | D1 security | CLI `MigrateCommand` opens plaintext channel | Low-Medium | A: 1-2h (TLS flags) / **B: 30min (doc constraint)** | B for v0.1.0 |
| 1.3 | D1 security | LicenseVerifier doesn't check `nbf` / `iat` JWT claims | Low | A: 15-30 min | A — cheap defense-in-depth |
| 2.2 | D2 docs | WitnessCli is a scaffold emitting placeholder text | Low-Medium | A: 15-30 min (drop binary) / **C: 15 min (change text)** | C |
| 3.1 | D3 config | Witness `telemetry:` block not documented as YAML config | Low-Medium | A: 15-30 min | A |
| 3.2 | D3 config | Store telemetry baked-in field not listed in deployment.md "Config knobs surfaced through code" table | Low | A: 5 min | A |
| 4.1 | D4 errors | 5-6 exception classes (WrongPassphrase, MigrationLock, RocksDbIndex, etc.) have no symptom-section in operations.md | Low-Medium | A: 1-2h (incident sections) / **B: 30 min (exception→section table)** | B |
| 4.4 | D4 errors | Witness has no alerts.yaml / observability/ directory (cross-ref to 4.2) | Low-Medium | Counted in 4.2 | Folded into 4.2 |
| 5.2 | D5 release | No Sonatype credential rotation runbook | Low-Medium | A: 30 min | A — pre-empts 12-month-out incident |
| 5.3 | D5 release | K8s integration workflow dormant ("secrets X placeholder") | Low-Medium | A: 2-4h (bind secrets) / B: free (label as deferred) | B for v0.1.0 |
| 5.4 | D5 release | Snapshot-publish has no post-upload verification | Low | A: 15-30 min × 4 workflows | A — bug already happened once |
| 6.5 | D6 onboarding | No air-gapped deployment guide | Low-Medium | A: 1-2h (doc) | A or defer |
| 7.3 | D7 deployment | Store helm chart exposes `metrics` port 9090 with no listener (cosmetic; no probes fail) | Low-Medium | A: 4-8h (wire scrape endpoint) / **B: 1-2h (remove field)** | B |
| 7.5 | D7 deployment | Store docker-compose `:9091:9090` mapping advertises non-listener port | Low | Folded into 7.3 | Folded into 7.3 |
| 9.4 | D9 compliance | Data residency story not formalized (mentioned in passing) | Low-Medium | A: 1h (data-residency.md) | A — bundles with 6.4 |
| 10.2 | D10 upgrade | `.owp` format version not exposed via CLI inspect | Low-Medium | A: 1-2h (`onde inspect`) | A or defer |
| 10.4 | D10 upgrade | No `.owp` backward-compat test corpus convention | Low-Medium | A: 1-2h (legacy-corpus dir + fixture) | A — establish discipline now |
| 11.1 | D11 observability | No JVM metrics binding by default | Low-Medium | A: 1-2h (Micrometer bindings) | A — every-Java-service expectation |

### Low

| ID | Dimension | Description | Severity | Effort | Proposed |
|----|-----------|-------------|----------|--------|----------|
| 1.5 | D1 security | `BackupNodeServer.start()` is hardcoded plaintext but test-only | Low | A: 15 min (javadoc note) | A |
| 2.3 | D2 docs | "TBD" in pilot playbook (multi-region) | Low | A: 5 min reword | A |
| 2.4 | D2 docs | operations.md backup procedure doesn't warn against `kill -9` mid-backup | Low | A: 30 min | A or defer |
| 2.5 | D2 docs | 5 unaudited shared/ customer-success docs | Unknown | 30 min recon | Recon-extension if budgeted |
| 3.5 | D3 config | TSA endpoint URLs not visible to operators | Low | A: 10-15 min | A |
| 4.3 | D4 errors | logging.md content unaudited (Gap-class unknown) | Unknown | 10 min recon | (later resolved during D11; logging.md is comprehensive — non-gap) |
| 5.5 | D5 release | cosign keyless depends on Sigstore Rekor availability — no fallback doc | Low | A: 15 min | A or defer |
| 8.2 | D8 auth | Witness doesn't verify producer signatures end-to-end; not customer-disclosed | Low | A: 15 min (doc) | A |
| 10.3 | D10 upgrade | SegmentHeader reserved-zone allocation rationale not documented | Low | A: 15 min (javadoc) | A or defer |
| 10.5 | D10 upgrade | No SDK-server compat matrix | Low | A: 30 min (table) | A or defer |
| 11.3 | D11 observability | No OpenTelemetry customer-wiring guide | Low | A: 1-2h (doc) | A or defer |
| 12.3 | D12 harness | No HLC-truth-of-content fixture (conceptual disclosure) | Low | A: 1h (fixture + doc) | A or defer |
| 12.4 | D12 harness | T10 missing from tampering numbering | Low | A: 5 min | A or defer |
| 12.5 | D12 harness | No D49 multi-party tampering fixture | Low-Medium | A: 2-3h | A or defer |
| 13.4 | D13 licensing | No SPDX identifier in pom.xml `<licenses>` | Low | A: 5 min × 5 modules | A |
| 14.2 | D14 tests | No CI flake-rate baseline | Low-Medium | A: 1h (gh run list) | A or defer |
| 14.3 | D14 tests | Testcontainers Docker prereq not documented for contributors | Low | A: 15 min | A |
| 14.4 | D14 tests | No @Timeout on long-running integration tests | Low | A: 30 min | A or defer |
| 15.2 | D15 tooling | No chain-repair / re-replicate-from-peer CLI primitive | Low-Medium | A: 8-16h | Defer |
| 15.3 | D15 tooling | No bundled log-aggregator queries (SPL / LogQL / CW Insights) | Low | A: 1-2h | A or defer |
| 15.4 | D15 tooling | onde-cli not cluster-topology-aware | Low | A: 4-8h | Defer |
| 16.2 | D16 perf | No measured SDK-side latency JMH | Low-Medium | A: 1-2h | A or defer |
| 16.3 | D16 perf | No disk-growth-rate characterization | Low-Medium | A: 2-3h | A or defer |
| 16.4 | D16 perf | No GC tuning recommendations beyond `-Xmx` | Low | A: 30 min | A or defer |

## Findings requiring decision (Critical + High)

The five gaps below require an operator close-or-defer decision before launch:

### Critical 6.1 — Witness `:9090` claim drifts; K8s probes will CrashLoopBackOff

**Decision needed:** Close (A: 4-8h wire HttpServer for /healthz + Prometheus) or Reframe-and-defer (B: 1-2h retract claim + remove EXPOSE + remove probes + explicit deferral in playbook).

**My reading:** B for v0.1.0. A is the right long-term shape but pulling forward isn't necessary if Witness pilot customers can be told "no automated probes; check stderr logs." The on-the-wall drift is what's harmful; close that.

### Critical 7.1 — Store helm chart `emptyDir` silently loses data on pod restart

**Decision needed:** Close (A: 4-6h add PVC / StatefulSet conversion) or Reframe-and-disclose (B: 1-2h rename `persistence` field, document loudly).

**My reading:** A. This is "production helm chart silently destroys data." The chart header already promises "08.02 StatefulSet conversion" — pull it forward. The silent-data-loss footgun is incompatible with the evidence-grade wedge identity. ~5h budget.

### Critical 13.1 — Apache 2.0 jars missing META-INF/LICENSE — Maven Central rejection risk

**Decision needed:** Close (A: 1-2h add `<resources>` block to 5 module poms).

**My reading:** Close. Before any Maven Central deploy attempt, the META-INF/LICENSE in the jar is community-standard for Apache 2.0 redistribution. Cheap; protects RC1 release.

### High 1.1 — MigrationOrchestrator plaintext gRPC

**Decision needed:** Close (A: 1.5-3h mirror LAUNCH.06 Item 1) or Defer with framing.

**My reading:** Close. Same class as LAUNCH.06 Item 1 which was already prioritized. Migration channel carries event payloads — same threat model as replication. ~2h budget.

### Medium-High 6.4 / 9.2 / 9.3 — Compliance posture + GDPR not documented

**Decision needed:** Close (A: 2-4h `compliance-posture.md` + `gdpr-considerations.md`) or defer to first-customer-ask.

**My reading:** Close. Deal-killing during Discovery if a regulated-enterprise compliance lead asks and Aryamind composes ad-hoc. ~3h budget pre-empts a future deal-loss. Bundles cleanly: one short doc per topic.

## Recommended close-set for v0.1.0 (operator-decidable)

If the operator wants a single closeout-shape commit-set similar to LAUNCH.06, the catalog suggests:

| Gap | Effort | Why |
|---|---|---|
| 7.1 (helm PVC) | 4-6h | Critical data-loss footgun |
| 13.1 (META-INF/LICENSE) | 1-2h | Maven Central blocker |
| 1.1 (MigrationOrchestrator plaintext) | 1.5-3h | High security; same class as L06 |
| 6.1 (Witness :9090 reframe) | 1-2h | Critical drift; B-shape disclosure |
| 6.4+9.2+9.3 (compliance-posture pack) | 2-4h | Medium-High Discovery pre-emption |
| 7.2 (rewrite prometheus-rules.yaml) | 30 min | Silent-broken-alerts removal |
| 2.1 (`--producer-id` → `--producer` fix) | 5 min | Trivial 3am-footgun |
| 4.2 (Witness ops.md slim) | 2-3h | First-pilot ops-runbook deficit |
| 5.1 (GPG rotation runbook) | 1-2h | Pre-empts future emergency |
| 11.1 (JVM metrics binding) | 1-2h | Every-Java-service expectation |

**Total estimated:** ~15-26 hours. Comparable to LAUNCH.06's 9-hour budget plus the structurally-similar items.

## Methodology observations

Several patterns repeated across dimensions and are worth surfacing as cross-cutting:

### Pattern 1 — Store mature, Witness less mature

Asymmetry across D4 (no Witness ops runbook), D7 (no Witness Helm chart / systemd / deployment.md), D11 (no Witness observability/), D6 (Witness has the :9090 drift). Witness operational maturity is consistently ~1 LAUNCH-cycle behind Store. Whether this is a deliberate scope choice or a backlog item should be operator-confirmed.

### Pattern 2 — "Configuration field exists in YAML / values.yaml but is silently ignored by the implementation"

Surfaced 3 times: D7 Gap 7.1 (`persistence.storageClass`, `persistence.size` ignored — emptyDir used instead), D6 Gap 6.1 (Witness :9090 expectation vs. no HTTP listener), D7 Gap 7.3 (Store `metrics.port` exposed but no listener). The convention "config field declared → consumer must use it; if not used yet, mark explicitly as `# not implemented in v0.1.0`" would prevent this class.

### Pattern 3 — "Customer-facing doc claims a capability that v0.1.0 doesn't fully ship"

Surfaced 4 times: D2 Gap 2.1 (`onde query --producer-id` wrong), D6 Gap 6.1 (Witness Prometheus), D7 Gap 7.2 (prometheus-rules references unshipped metrics), D7 Gap 7.3 (Store metrics port). All four would be caught by a "doc says X → grep code for X" CI gate.

### Pattern 4 — "Mature framing of what's not shipped" pattern is well-established

Operations.md "v0.1.0 surface" table, metrics.md "Anticipated but not implemented" section, logging.md "Tracing — NOT shipped" section, configuration.md "Planned, not yet implemented" section. The convention is solid; the gaps in Patterns 2-3 above are precisely the cases where this convention was NOT applied.

### Pattern 5 — Higher gap density in customer-success / operational-maturity dimensions vs. crypto-correctness dimensions

D6 (4 actionable gaps), D7 (4 actionable gaps), D9 (4 actionable gaps), D5 (5 actionable gaps), D13 (3 actionable gaps) — these dominate.

By contrast: D8 (0 unique gaps; cross-refs only), D10 (mostly Lows; the system is well-versioned), D12 (Mediums but corpus is real strength — could be 36/36 not 28/28).

The takeaway: the foundational crypto / chain integrity / cross-impl verification work is genuinely solid. The remaining work is operational packaging — release pipeline polish, customer-success doc gaps, deployment-artifact fidelity, compliance disclosure.

## What's NOT in this catalog

This meta-audit deliberately did NOT cover:

### Operator-runtime concerns (always-operator scope per prompt)
- Sonatype Central Portal account setup + namespace claim + RC1 actual upload + Publish click
- GitHub Releases asset publication
- Real-hardware benchmark provisioning + soak-run execution
- K8s validation runs on real customer-target K8s distros (GKE / EKS / AKS / OpenShift)
- Cloudflare R2 + domain registration + DNS
- Legal review (EU SARL contracts, customer DPA, MSA)
- E&O insurance
- Direct customer outreach (Discovery calls, pilot proposals)

### Already-deferred-with-framing v0.1.x items
- F-7 (Producer-restart Merkle replay O(N))
- F-15-PARTIAL (full RFC 3161 cert-chain validation in non-Java verifiers)
- LAUNCH.05.03 deferrals
- LAUNCH.06 deferrals: Producer SDK reconnection on primary failover (D54.7); region failure recovery (v0.2.0); cluster-wide trust automation (D46.4 cluster-join CLI); full docker bench harness for real-hardware multi-node throughput.

### Dimensions I didn't think to audit (unknown unknowns)
The 16 dimensions are what I could enumerate. Plausible adjacent dimensions not covered:
- **Localization / i18n** — error messages, log messages, CLI output are all English-only. Some regulated-enterprise customers (EU, JP) may want localized error strings for their ops teams.
- **Accessibility** — the marketing site's verify.html and the verifier output may have a11y gaps; not surveyed.
- **Network policy / NetworkPolicy resources** for K8s deployments — the helm chart ships no NetworkPolicy templates; some K8s security policies require them.
- **Secrets management integration** — the helm chart assumes Kubernetes Secrets; integration with Vault, Sealed Secrets, External Secrets Operator, AWS Secrets Manager / GCP Secret Manager / Azure Key Vault is not covered.
- **OpenAPI / gRPC reflection** — Onde's gRPC services use generated stubs but don't ship `.proto` Public API docs for customers building integrations; D54.7 in-process SDK reduces this need but it's worth confirming.
- **Backup encryption at rest** — operations.md §1 mentions encrypting tarballs but doesn't ship encryption tooling; customer-supplied (KMS / age / GPG).
- **Test-coverage-by-line metrics** — JaCoCo or equivalent isn't shipped; coverage % is unknown. May matter for compliance audits.
- **Documentation site / search** — docs.onde.io is mentioned in `onde-store.service` but the actual published doc site (vs. raw GitHub markdown) wasn't audited.

The catalog explicitly acknowledges this set is "what we found in the dimensions we looked at," not "the complete remaining work."

## Final disposition

This catalog is the input to the operator's decision. The recommended-close-set above (15-26h) is one possible bound; the operator may pick a wider or narrower scope.

The audit explicitly does NOT declare a readiness percentage. Completeness is whatever the operator decides after reading this.

---

**End of catalog.** Per-dimension findings in sibling files D01-D16.
