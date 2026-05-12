---
name: Meta-Audit D5 — Build and release pipeline robustness
description: Recon of failure modes in Maven Central, container build, license issuer, R2 push pipelines
type: audit
---

# Meta-Audit Dimension 5 — Build and release pipeline robustness

## Recon performed

Time spent: ~30 min.

Commands:
- Enumerated `.github/workflows/` across all 9 buildable repos
- Read `onde-protocol/maven-central-deploy.yml` (canonical Maven Central deploy via workflow_dispatch)
- Read `onde-protocol/release.yml` (tag-triggered sibling)
- Read `onde-protocol/snapshot-publish.yml` (per-push snapshot to GitHub Packages)
- Read `onde-store/build-store.yml` (Docker image + cosign + SBOM + R2 + GHCR)
- Read `onde-witness/build-witness.yml` (same shape + per-adapter flavor matrix)
- Read `onde-license-issuer/issue-license.yml` (operator-driven license JWT issuance)
- Read `onde-witness/k8s-integration.yml` (nightly K8s regression)
- Read `onde-protocol/perf-regression.yml` (JMH per-PR regression gate)
- Grep'd all `secrets.X` references across workflows

## Shipped state

- **Maven Central uses Sonatype Central Portal** (post-OSSRH-sunset 2025-06-30) via `central-publishing-maven-plugin` with `autoPublish=false` — guaranteed no accidental auto-publish; operator clicks PUBLISH manually.
- **Dual deploy path:** `maven-central-deploy.yml` (workflow_dispatch with dry_run input) + `release.yml` (tag-triggered). workflow_dispatch is the preferred RC1 dry-run path (no tag created).
- **Version-format validation** is regex-gated in maven-central-deploy.yml (`^[0-9]+\\.[0-9]+\\.[0-9]+(-(RC|M)[0-9]+)?$`).
- **Snapshot publish to GitHub Packages on every push to main** for onde-protocol, onde-sdk-java, onde-store, onde-sdk-java-pro. Downstream repos pull via `<repositories>` entry in pom.xml.
- **Container builds (Witness, Store) sign with keyless cosign** (Sigstore/Rekor, GitHub Actions OIDC identity). cosign-status.txt + verification recipe shipped in artifact.
- **CycloneDX SBOM generated for each container** (`anchore/sbom-action@v0`).
- **R2 upload + GHCR push are gated behind workflow_dispatch booleans** (`push_to_r2`, `push_to_ghcr`) — default false, so accidental publication on tag push won't leak artifacts.
- **License issuer runs in a private repo** (`aryamind-tech/onde-license-issuer`) with `LICENSE_PRIVATE_KEY` secret never landing on disk. Cross-repo PAT (`ONDE_CROSS_REPO_PAT`) pulls issuer CLI from meta-repo.
- **Operator next-step notice in maven-central-deploy.yml** explicitly distinguishes dry-run vs production paths.
- **JMH perf regression gate** on PRs touching hot crypto/hash/merkle paths; >20% regression fails the PR.
- **Nightly K8s integration** runs against `kind` (NOT Rancher Desktop) for Witness; explicitly marked "WRITTEN BUT NOT YET TRIGGERED" pending secret binding.

## Gaps surfaced

### Gap 5.1: GPG key rotation procedure not documented

**Location:** No found. `MANUAL_ACTIONS.md` §6 binds `GPG_PRIVATE_KEY` + `GPG_PASSPHRASE` secrets, but there's no runbook for "rotate the signing key" — e.g., when the current key approaches its expiry, when a key is suspected compromised, when the operator wants to switch from RSA-4096 to Ed25519.

**Severity:** **Medium.** The signing key is the trust root for every Maven Central artifact. If it's compromised, the operator needs a tested rollover procedure that:
- Generates a new key with the same identity
- Adds it to keyservers
- Updates `GPG_PRIVATE_KEY` and `GPG_PASSPHRASE` secrets
- Publishes the new fingerprint (which is in `site/about.html` per recon)
- Cross-signs the new key with the old one (so existing consumers can trust the transition)
- Documents what customers verifying old vs new signatures should do

**Customer-impact:** Direct: none today (no released artifacts yet). Indirect: post-launch, if rotation is unrehearsed, an emergency rotation will be slow and error-prone.

**Effort to close:**
- A (2-4h): Author `onde/docs/operations/gpg-key-rotation.md` (or section in MANUAL_ACTIONS) covering: keygen, keyserver publish, secret update, fingerprint announcement, cross-sign, customer verification recipe. Test the procedure end-to-end on a throwaway key before launch.
- B (1-2h): Document the procedure without test-running it.

**Proposed disposition:**
- Option 1 (close, A or B): A is the operationally honest choice; rehearsed procedures save 3am hours. B is the realistic v0.1.0 minimum.
- Option 2 (defer): Acceptable — no signed artifacts have been published yet. Rotation rehearsal can land before the second pilot.
- Option 3 (document only): A or B.

---

### Gap 5.2: No documented procedure for Sonatype credential rotation / expiry

**Location:** Same as 5.1 — `MANUAL_ACTIONS.md` §6 binds `OSSRH_TOKEN_USER` + `OSSRH_TOKEN_PASSWORD` but no rotation runbook.

Central Portal user tokens may have expiry policies (Sonatype's docs are unclear; tokens generated 2025-Q4 onward typically rotate annually). An expired token mid-release would fail the upload step with a 401.

**Severity:** **Low-Medium.** First release uses fresh tokens — unlikely to expire near-term. Becomes Medium at the 12-month mark.

**Customer-impact:** Direct: release-day delay if token is expired and operator doesn't know. Indirect: lacking the runbook, operator improvises under time pressure.

**Effort to close:**
- A (30 min): Add to MANUAL_ACTIONS §6 a sub-section: "Sonatype token rotation — when, how, and what changes in workflow." Include a calendar reminder template ("rotate Sonatype tokens N months from issuance").

**Proposed disposition:**
- Option 1 (close): A-shape. Cheap and prevents a real future incident.
- Option 2 (defer): Acceptable for v0.1.0; revisit at month 9.
- Option 3 (document only): Same as Option 1.

---

### Gap 5.3: K8s integration workflow is dormant (secret placeholders unbound)

**Location:** `onde-witness/.github/workflows/k8s-integration.yml` header note:

> Status: WRITTEN BUT NOT YET TRIGGERED. The `${{ secrets.X }}` placeholders below resolve to empty strings until an operator binds the listed repository secrets…

**Severity:** **Low-Medium.** Nightly K8s regression is a real value-add for catching topology-specific drift (manifests, image-pull configs, RBAC). v0.1.0 ships claiming K8s support; an untested K8s path is a customer-impact risk.

**Customer-impact:** Customers deploying on K8s may hit issues not caught in single-host docker-compose CI. The README's "Internal regression CI" promise is not yet fulfilled.

**Effort to close:**
- A (2-4h): Bind the listed secrets, run the workflow once manually, confirm it passes, then let the nightly cron take over. Documented as a one-time operator task.
- B (free for v0.1.0): Change the workflow header to "Not enabled for v0.1.0; bind secrets per MANUAL_ACTIONS §N to activate" — explicit deferral framing.

**Proposed disposition:**
- Option 1 (close, A): Operator-task; bind the secrets and let CI run. Maps to MANUAL_ACTIONS template.
- Option 2 (defer-with-framing, B): Acceptable for v0.1.0 launch; promote to "activate before first K8s pilot."
- Option 3 (document only): B-shape disclosure.

---

### Gap 5.4: Snapshot-publish pipeline has no failure-mode runbook

**Location:** Every snapshot-publish.yml runs on push-to-main. The onde-protocol workflow comment notes that prior "successful" runs produced no upload (silent failure mode in maven-deploy-plugin 3.1.x with `-DaltSnapshotDeploymentRepository`); fixed to use `-DaltDeploymentRepository`.

**Severity:** **Low.** The specific bug is fixed. But the failure mode (workflow green, no upload, downstream stale resolves to old snapshot) was real and easy to miss. There's no documented "how to verify a snapshot publish actually published" check.

**Customer-impact:** Internal-only; affects downstream onde-store/witness/cli builds resolving against `0.1.0-SNAPSHOT`. Not customer-visible.

**Effort to close:**
- A (15-30 min): Add a "verify snapshot upload" step to each snapshot-publish.yml that asserts the artifact actually appeared on `maven.pkg.github.com` (`curl -sI` the metadata URL and check timestamp). Fail the workflow if not.

**Proposed disposition:**
- Option 1 (close, A): Defensive depth, ~20-min addition to 4 workflows.
- Option 2 (defer): Acceptable since the bug is already fixed; the regression check would catch a re-occurrence but isn't strictly required.
- Option 3 (document only): Add a note in MANUAL_ACTIONS about post-merge sanity-checking the snapshot publish.

---

### Gap 5.5: cosign keyless signing depends on Sigstore Rekor availability

**Location:** `build-store.yml:152` + `build-witness.yml`:

```yaml
cosign sign-blob --yes --output-signature ... --output-certificate ...
```

Keyless cosign requires Sigstore's Fulcio (CA) + Rekor (transparency log) to be online during the build. Sigstore has had outages (notably 2023-Q3 multi-hour). If an outage hits mid-release, the build fails. There's no fallback path.

**Severity:** **Low.** Sigstore outages are rare. The fallback would be to sign with a static GPG key (operator-controlled) instead of keyless OIDC, which contradicts the "no static signing key in CI" decision.

**Customer-impact:** Release-day delay if Sigstore is down. Operator can re-run the workflow when service is restored.

**Effort to close:**
- A (15 min): Add to MANUAL_ACTIONS or the operator runbook a "Sigstore Rekor is unreachable" troubleshooting note: check `status.sigstore.dev`, re-run workflow when green.
- B (defer): Acceptable; Sigstore's SLA is publicly published and outages are visible.

**Proposed disposition:**
- Option 1 (close, A): Cheap note.
- Option 2 (defer-with-framing): B-shape. Acceptable.
- Option 3 (document only): A-shape.

---

### Gap 5.6: License-issuer workflow has no per-issuance audit trail beyond GitHub Actions logs

**Location:** `onde-license-issuer/issue-license.yml` — issues a JWT artifact + writes `delivery-memo.txt` (the latter is workflow-internal, not pushed to any audit log).

**Severity:** **Medium.** When Aryamind issues a license to "acme-2026-q2-pilot" for tier=growth, the only audit trail is the GitHub Actions run log (which has 90-day retention by default for private repos). After 90 days, there's no record of "who got which tier when" without re-fetching from each customer's deployment.

**Customer-impact:** Indirect. Affects Aryamind operational discipline more than customers — but customer dispute resolution ("we have growth tier, you claim we have pilot") depends on the audit trail.

**Effort to close:**
- A (1-2h): Add a step to issue-license.yml that appends a row to a long-lived audit log (e.g., commit `audit/issuances.csv` to onde-license-issuer with customer_id, tier, exp, jwt-jti, run-url, timestamp). Privacy-clean (no PII beyond opaque customer-id).
- B (free, defer): Document that the operator should manually maintain a spreadsheet outside CI.

**Proposed disposition:**
- Option 1 (close, A): Pilot-scale audit hygiene; 1-2h commit-back-to-repo pattern is straightforward.
- Option 2 (defer): B-shape. Acceptable until customer count exceeds ~5.
- Option 3 (document only): B-shape.

## Dimensions not audited within D5

Within 30-min budget: did NOT inspect:
- onde-cli release workflow (does it have one? recon showed only `ci.yml` for onde-cli)
- onde-adapters release workflow (same — only `ci.yml`)
- Witness `build-witness.yml` cosign + R2 path full read (sampled, not end-to-end)
- onde-verify maven-central-deploy detail (assumed same shape as onde-protocol; not verified)
- pom.xml `release` profile correctness against Central Portal requirements (GPG signing, javadoc + sources jars, valid pom metadata)

## Summary

D5 surfaces **2 Medium gaps (5.1 GPG rotation runbook missing, 5.6 license-issuer audit trail thin)**, **3 Low-Medium gaps (5.2, 5.3, 5.4)**, and **1 Low gap (5.5)**. The Medium gaps are operationally important — both are "no incident has happened yet, but when it does, recovery is improvised."

Notable positive observations: dual-path Maven Central (workflow_dispatch + tag-trigger) with dry_run input, version-format regex validation, `autoPublish=false`, cosign keyless signing, SBOM-per-image, gated R2/GHCR pushes. The release pipeline is genuinely well-engineered. The gaps are operational/documentation completeness, not pipeline correctness.
