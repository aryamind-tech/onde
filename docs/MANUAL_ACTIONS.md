# MANUAL_ACTIONS.md — Operator Tasks Required Before v0.1.0 Launch

**Compiled:** 2026-05-11
**Last accuracy sweep:** 2026-05-11 (LAUNCH.04 Phase 3)
**Source:** Aggregated from the original audit-closure batch (16 prompts:
02, 05–19) plus the subsequent LAUNCH.02 / LAUNCH.03 / LAUNCH.04 Stage B
infrastructure work. Every code/doc deliverable shipped to the local
working tree; operator-only actions (deploys, account setup, key
generation, customer outreach, public registry pushes, etc.) were
deliberately deferred per the policy "edits + local commits are fine;
remote pushes, deploys, key gen, customer comms are operator-only."

Each section below names the originating prompt, the specific action
required, and where the relevant code/docs/scripts live. Run these in
roughly the order presented; cross-references between sections are
explicit. The §17 master sequencing captures the gating chain
(Stage A → B → C → D → E → F).

Companion docs:
- `docs/audit/push-checklist.md` — canonical push sequence (Tier 1
  audit-closure + Tier 2 Stage B closeout).
- `docs/audit/stage-b-completion.md` — single-page ledger of what
  shipped vs operator-pending in Stage B.
- `docs/pre-launch-checklist.md` — go/no-go before the irreversible
  GA promotion.

---

## 0. Pre-launch state snapshot

Stage A audit closure + Stage B infrastructure are **code-complete
locally**. The original audit-closure wave of unpushed commits was
pushed in batches between the audit and LAUNCH.02; the current
unpushed set is the Stage B closeout queue.

**Unpushed commits across the 11 repos (verified 2026-05-11
post-LAUNCH.04):**

| Repo | Unpushed | Contents |
|---|---|---|
| `onde` (meta) | 9 | MANUAL_ACTIONS rewrites, telemetry-receiver scaffold, pilot-inquiry function, Stage B completion summary, push-checklist update |
| `onde-witness` | 5 | bundled public key, keyless cosign, R2+GHCR, bundled-PEM smoke test, customer-docs polish, spotless |
| `onde-store` | 4 | bundled public key, keyless cosign, R2+GHCR, bundled-PEM smoke test, spotless |
| `onde-protocol` | 2 | Maven Central deploy workflow + Central Portal migration |
| `onde-sdk-java` | 2 | Maven Central deploy workflow + Central Portal migration |
| `onde-verify` | 2 | Maven Central deploy workflow + Central Portal migration |
| `onde-verify-wasm` | 2 | Playwright no-network deploy gate + spec footer v3.1.1 → v3.0 |
| `onde-cli` | 0 | in sync |
| `onde-sdk-java-pro` | 0 | in sync |
| `onde-sdk-java-pro-spring-boot-starter` | 0 | in sync |
| `onde-verify-python` | 0 | in sync |

**Total: 26 unpushed commits across 7 repos.** Push sequence and
verification commands in `docs/audit/push-checklist.md` §"Stage B
closeout push".

Skipped prompts per the original audit-closure batch:
- **00, 01** — already executed earlier
- **03 (07.01 Maven Central setup)** — now SUPERSEDED by §6 below
  (workflows + Central Portal migration shipped in LAUNCH.03 + 04)
- **04 (09.04 spec tag)** — still deferred per §3 below
- **20 (Maven Central 0.1.0 release)** — Stage E, still operator-only

Additional Stage B deliveries beyond the original batch:
- LAUNCH.02 — keyless cosign, license-issuer CLI + workflow, public key
- LAUNCH.03 — Maven Central deploy workflow, no-network gate, R2,
  same-org GHCR, telemetry receiver, pilot inquiry backend, Stage B
  summary doc
- LAUNCH.04 — Sonatype Central Portal migration (OSSRH sunset
  2025-06-30), spotless reformat, push-checklist closeout section

---

## 1. Decision required — Pkcs11EventSigner visibility — **CLOSED**

**Prompt:** 02 (07.06 verification) + retroactively in `onde-sdk-java`.

**Decision:** **ACCEPTED** as F-19 closure during LAUNCH.01 v2 Phase 1.
Local commit `cbba966` in `onde-sdk-java` widens
`Pkcs11EventSigner.privateKey()` from package-private to public; the
javadoc documents the broader caller set (Witness, Store, Spring
starter) and the security invariant (SunPKCS11 handle; key material
stays in the HSM). Required for Spring Boot starter compilation against
`OndeAutoConfiguration.java:265`.

**Code:** `/home/othman/projects/onde-sdk-java/src/main/java/io/onde/sdk/pkcs11/Pkcs11EventSigner.java`

F-19 disposition is logged in `onde-verify-python/findings.md`. No
further operator action required.

---

## 2. Push state (Tier 2 in `push-checklist.md`)

**Prompts:** 09.07.5 Phase 6 (Stage A audit-closure push, already
drafted) + LAUNCH.02 / 03 / 04 (Stage B closeout push, drafted in
LAUNCH.04 Phase 2).

**Required:** Push the 26 local commits across 7 repos to GitHub.
This is the **Stage B closeout push**; the original audit-closure
wave was already pushed in earlier sessions.

**Reference:** Full sequenced checklist at
`docs/audit/push-checklist.md`. Two sections to run:
1. **Stage A audit-closure push** — already complete in earlier sessions
   per the operator's progress (current unpushed counts reflect only
   Stage B work).
2. **Stage B closeout push** — added 2026-05-11 (LAUNCH.04). The
   section enumerates the per-repo `git push` commands in dependency
   order (protocol → sdk-java → verify → verify-wasm → witness →
   store → onde meta).

**Pre-push verification (verified 2026-05-11):**
- All 5 Maven repos `mvn -B -ntp verify` → BUILD SUCCESS
- `mvn -P release help:effective-pom` resolves on the 3 publishers
  (central-publishing-maven-plugin v0.10.0 wires into release profile)
- No uncommitted changes anywhere except `/home/othman/projects/onde-license-issuer/`
  (sibling staging tree; operator initialises with `git init` + `gh repo create`)
- `onde-verify-python/findings.md`: only F-7 (deferred per D43.4) +
  F-18 (deferred follow-up) remain OPEN.

---

## 3. Spec tag promotion (deferred per operator policy)

**Prompt:** 04 (09.04 spec tag) — operator-only.

The spec was collapsed back to the **v3.0 baseline** in LAUNCH.01 v2
Phase 0 (the v3.1.x internal churn never tagged publicly; see
`docs/audit/push-checklist.md` for the decision history).

**Required when ready:**
```bash
cd /home/othman/projects/onde
git tag -s spec-v3.0 -m "Onde technical specification v3.0"
git push origin spec-v3.0
```

Gated on:
- §2 Stage B closeout push complete
- §6 RC1 dry-run complete
- F-7 explicit acceptance signed off (per `docs/pre-launch-checklist.md`)

---

## 4. New repo creation (already done — verify only)

**Prompt:** 09.11.0a (earlier session).

`aryamind-tech/onde-sdk-java-pro-spring-boot-starter` is already created
and `HEAD == origin/main`. Verify visibility is **private** to match the
proprietary commercial tier per §10.3.

```bash
gh repo view aryamind-tech/onde-sdk-java-pro-spring-boot-starter
```

---

## 5. WASM verifier deployment (`verify.aryamind.ma`)

**Prompt:** 05 (07.03 verify-onde-io deployment).

**Code shipped locally:**
- `/home/othman/projects/onde-verify-wasm/.github/workflows/deploy-verify-site.yml`
- `/home/othman/projects/onde-verify-wasm/web/{index.html,main.js,style.css}`
- `/home/othman/projects/onde-verify-wasm/web/sample-payments.owp`
  + `sample-payments-tampered.owp`
- `/home/othman/projects/onde-verify-wasm/tests/web/canary.js`
  (cross-impl verdict canary — runs WASM directly, no browser)
- `/home/othman/projects/onde-verify-wasm/tests/web/no-network.test.js`
  (CI-only Playwright + Chromium gate — loads the page in a real
  browser, intercepts requests, FAILS the deploy if any cross-origin
  fetch leaks. Belt-and-suspenders alongside CSP `connect-src 'self'`.)

**Operator actions:**

1. Register `onde.io` (or use `verify.aryamind.ma` until owned).

2. Set up Cloudflare account; create Pages project named `verify-onde-io`
   (the workflow targets this name; update both if you rename).

3. Generate a Cloudflare API token scoped to **Pages — Edit** on the
   Aryamind account; bind GitHub repo secrets:
   ```bash
   gh secret set CLOUDFLARE_API_TOKEN  --repo aryamind-tech/onde-verify-wasm --body "<token>"
   gh secret set CLOUDFLARE_ACCOUNT_ID --repo aryamind-tech/onde-verify-wasm --body "<account-id>"
   ```

4. Configure DNS: `verify.onde.io` (or `verify.aryamind.ma`) CNAME to
   the Cloudflare Pages auto-generated `verify-onde-io.pages.dev`
   target.

5. **Creative-work prerequisites** — drop these binaries into
   `onde-verify-wasm/web/` (or `tests/web/fixtures/` for the canary
   fallback corpus) and commit:
   - `web/favicon.ico` — 32×32 + 16×16 ICO. Brand mark; not in scope
     for code. Index.html references it via `<link rel="icon"
     href="./favicon.ico">`.
   - `web/sample-payments.owp` — synthetic VALID proof file the demo
     loads when the visitor clicks "Try our valid sample". Already
     present.
   - `web/sample-payments-tampered.owp` — synthetic TAMPERED proof
     file for the "Try the tampered sample" demo path. Already present.

6. Trigger first deploy via `workflow_dispatch` on the
   `Deploy verify.onde.io` workflow, or push to `main` with a change
   under `web/**` / `src/**` / `Cargo.{toml,lock}` / `tests/web/**`.

7. **Browser-devtools verification (manual smoke after deploy lands):**
   open the deployed page, hit F12 → Network, hard-reload, then upload
   a sample .owp. Confirm zero requests target non-same-origin URLs.
   The CI step `No-outbound-network trust assertion` performs the same
   check programmatically and blocks the deploy on regression, so this
   step is post-deploy belt-and-suspenders.

---

## 6. Maven Central release (deferred per user instruction)

**Prompts:** 03 (07.01 setup) + 20 (Maven Central 0.1.0 release) — the
release **trigger** stays operator-only. The publishing infrastructure
itself (workflows, pom profiles, GPG plumbing) is code-complete.

**Publishing repos** (Apache 2.0 — public on Maven Central under
`ma.aryamind.onde`):
- `onde-protocol`
- `onde-sdk-java`
- `onde-verify`

NOT publishing to Maven Central (proprietary commercial tier):
- `onde-store`, `onde-witness`, `onde-sdk-java-pro`,
  `onde-sdk-java-pro-spring-boot-starter`, `onde-cli` — delivered via
  private channels (GHCR containers + signed tarballs per D55).

**Workflows in each publishing repo:**
- `.github/workflows/release.yml` — tag-triggered (`v*`). Dormant until
  the operator pushes a tag.
- `.github/workflows/maven-central-deploy.yml` — `workflow_dispatch`
  with `version` + `dry_run` inputs. Preferred path for the RC1 dry-run
  + GA promotion because it avoids creating tags during the dry-run
  cycle. Both modes upload to the Central Portal in `VALIDATED` state
  and stop — `autoPublish=false` on `central-publishing-maven-plugin`
  in the pom `release` profile, so the Publish click is always a
  separate manual step in the Central Portal UI.

**Publishing stack (all 3 repos):**
- Plugin: `org.sonatype.central:central-publishing-maven-plugin:0.10.0`
  (replaced `nexus-staging-maven-plugin:1.7.0` after OSSRH sunset on
  2025-06-30 — legacy `s01.oss.sonatype.org` endpoint is dead).
- Snapshot URL: `https://central.sonatype.com/repository/maven-snapshots/`
- Release upload URL: handled by the plugin directly to
  `https://central.sonatype.com/api/v1/publisher/upload`.
- Manual promotion UI: `https://central.sonatype.com/publishing/deployments`.

**Operator actions (sequential):**
1. **Sonatype Central Portal account** for the `ma.aryamind.onde`
   namespace. Sign in at `https://central.sonatype.com/` with the
   existing OSSRH credentials (if any) — Sonatype migrated all
   namespaces automatically before sunset. If no prior account, sign
   up + verify the namespace via the DNS-TXT or GitHub-account
   verification flow.

   Generate a **user token** under Account → Generate User Token; the
   token gives you a token-username + token-password pair (different
   from your login). This pair is what the workflows bind as
   `OSSRH_TOKEN_USER` + `OSSRH_TOKEN_PASSWORD` (legacy names kept for
   operator-memory continuity; the values come from the Central Portal,
   not legacy OSSRH).
2. Generate the Aryamind release GPG key — **DONE**. Existing key
   `92A0F90DEC2F81A258D257514E31F70388F04EA8`. Publish to
   `keys.openpgp.org` and `keyserver.ubuntu.com`.
3. Bind GitHub Actions secrets on each publishing repo:
   - `OSSRH_TOKEN_USER`     Central Portal user-token username
   - `OSSRH_TOKEN_PASSWORD` Central Portal user-token password
   - `GPG_PRIVATE_KEY`      ASCII-armored export of the key above
   - `GPG_PASSPHRASE`       passphrase for the signing key
   ```bash
   for repo in onde-protocol onde-sdk-java onde-verify; do
     gh secret set OSSRH_TOKEN_USER     --repo aryamind-tech/$repo --body "<token-user>"
     gh secret set OSSRH_TOKEN_PASSWORD --repo aryamind-tech/$repo --body "<token-password>"
     gh secret set GPG_PRIVATE_KEY      --repo aryamind-tech/$repo < release-key.asc
     gh secret set GPG_PASSPHRASE       --repo aryamind-tech/$repo --body "<passphrase>"
   done
   ```
4. **RC1 dry-run** (three repos, in dependency order):
   ```
   github.com → aryamind-tech/onde-protocol → Actions →
     "Maven Central Deploy (manual)" → Run workflow
       version = 0.1.0-RC1
       dry_run = true     # leaves the deployment in VALIDATED state for you to DROP
   ```
   Then repeat for `onde-sdk-java`, then `onde-verify`. After each run,
   visit https://central.sonatype.com/publishing/deployments, inspect
   the deployment contents, and **Drop** (not Publish) the deployment.
   This proves the pipeline end-to-end without committing the version
   to Maven Central.
5. **0.1.0 GA** (Stage E — IRREVERSIBLE). Same workflow with
   `version=0.1.0`, `dry_run=false`. After the workflow lands a fresh
   deployment in VALIDATED state, verify contents one more time, then
   click **Publish** in the Central Portal UI. Wait ~30 minutes for
   search.maven.org sync (Central Portal is faster than legacy OSSRH);
   verify resolvability from a fresh Maven project.

This is the only step in the launch sequence with no rollback. Treat
with appropriate care.

---

## 7. License key infrastructure (commercial layer)

**Prompts:** 09 (07.02 Witness private delivery) + 10 (08.01 Store
private delivery).

**Code shipped:**
- `onde-witness/witness-server/src/main/java/io/onde/witness/license/{LicenseKey,LicenseVerifier,LicenseVerificationException}.java`
- `onde-store/store-server/src/main/java/io/onde/store/license/...` (mirror)
- **Production** license-public-key PEMs (RSA-4096, SHA-256
  `445ebe2e11ae2c4f148ea1c88f8fc44850c03841657e79f1c5373e57665ed27a`)
  in both repos' `src/main/resources/license/`; byte-for-byte identical
  between the two. Placeholders replaced 2026-05-11.
- `LicenseVerifierTest.bundledPublicKeyParsesCleanly()` in both repos:
  smoke test that the bundled PEM parses cleanly (guards against
  accidental corruption during git ops).

**Operator actions:**

Issuance architecture: **GitHub Secrets path (Stage B §7 Option A).** The
RSA-4096 private key is generated interactively on a secure workstation,
uploaded to GitHub Secrets as `LICENSE_PRIVATE_KEY` on a dedicated
private repo (`aryamind-tech/onde-license-issuer`), and never persists on
the operator's disk after that one-time setup. License issuance happens
via a `workflow_dispatch` on that repo's GitHub Actions workflow; the
emitted JWT lands as a workflow-run artifact for operator download +
delivery to the customer.

The local-file mode (`--private-key <path>`) remains supported for local
testing + emergency offline issuance.

1. **Generate the Aryamind license-issuance keypair** — **DONE**
   (operator generated 2026-05-11; public key committed to both
   witness and store under §7-Code-shipped above).

   Reference (for rotation, key compromise, or fresh build):
   ```bash
   openssl genrsa -out license-issuer-private.pem 4096
   openssl rsa -in license-issuer-private.pem -pubout -out license-issuer-public.pem
   chmod 600 license-issuer-private.pem
   ```
2. **Create the operator infrastructure repo** + bind the secret —
   **OPERATOR PENDING**:
   ```bash
   # Create the private repo (one-time):
   gh repo create aryamind-tech/onde-license-issuer --private \
       --description "Aryamind operator infrastructure: license JWT issuance workflow"
   # Push the workflow + README from the local staging directory:
   cd /home/othman/projects/onde-license-issuer
   git init && git add . && git commit -m "initial setup"
   git remote add origin git@github.com:aryamind-tech/onde-license-issuer.git
   git push -u origin main
   # Bind the private key as a repo secret (PEM body, multi-line):
   gh secret set LICENSE_PRIVATE_KEY \
       --repo aryamind-tech/onde-license-issuer \
       < license-issuer-private.pem
   # Bind the cross-repo PAT so the workflow can read the issuer CLI
   # from the private `onde` meta-repo:
   gh secret set ONDE_CROSS_REPO_PAT \
       --repo aryamind-tech/onde-license-issuer \
       --body 'ghp_...your-existing-PAT...'
   ```
   The workflow file, README, and `.gitignore` are pre-staged for you at
   `/home/othman/projects/onde-license-issuer/` (LAUNCH.02 Stage B work).
3. **Commit the public key to witness + store** — **DONE 2026-05-11**:
   - `onde-witness/witness-server/src/main/resources/license/license-public-key.pem`
     (commit `db4fd32`)
   - `onde-store/store-server/src/main/resources/license/license-public-key.pem`
     (commit `ab34e16`)
   - SHA-256: `445ebe2e11ae2c4f148ea1c88f8fc44850c03841657e79f1c5373e57665ed27a`.
4. **Shred the local private key copy** once steps 2–3 are verified
   working — **OPERATOR PENDING** (gated on step 2):
   ```bash
   shred -uvz license-issuer-private.pem
   ```
   The only persistent copies thereafter are:
   - GitHub Secrets on `onde-license-issuer` (single source of truth for
     issuance)
   - 1Password "Aryamind License Issuer" vault item (cold backup)
5. **Issuer CLI** — **DONE.** Python CLI at
   `onde/tools/license-issuer/issue-license.py` supports both
   `--private-key <path>` (local-file mode) **and**
   `LICENSE_PRIVATE_KEY` env var (Mode B, used by the GitHub Actions
   workflow). RS256-signed JWT matches `LicenseVerifier` claim format
   (`customer_id` + `tier` + `exp` required; `topics` +
   `events_per_month` optional). Smoke-tested both modes — issue +
   verify roundtrip passes.
6. **Per-customer license issuance** (after Steps 1–4 are complete):
   ```text
   github.com → aryamind-tech/onde-license-issuer
     → Actions → "Issue Aryamind commercial license" → Run workflow
       customer_id      = acme-2026-q2-pilot
       tier             = pilot
       expires_in       = 90d
       topics           = 1
       events_per_month = 10000000
       customer_email   = ops@acme.example   # memo only
   ```
   The workflow emits `<customer-id>-license.jwt` as a workflow-run
   artifact (30-day retention) alongside a `delivery-memo.txt`. Operator
   downloads the artifact, delivers the JWT via the agreed channel
   (encrypted email, 1Password share, or customer secret-distribution
   system per D55), and records the delivery in the operator's 1Password
   audit vault.

   Renewal: re-run the workflow with a fresh `--expires-in`; customer
   rolls the `WITNESS_LICENSE_KEY` / `STORE_LICENSE_KEY` env var.

   See `onde/tools/license-issuer/README.md` and
   `onde-license-issuer/README.md` for the full operator playbook
   (delivery, renewal, compromise mitigation, key rotation).

---

## 8. Private container delivery infrastructure

**Prompts:** 09 (07.02) + 10 (08.01).

**Code shipped:**
- `onde-witness/.github/workflows/build-witness.yml` (build + SBOM +
  cosign + workflow artifact + optional GHCR push)
- `onde-store/.github/workflows/build-store.yml` (mirror)
- `onde-witness/docs/customer-onboarding/image-access.md` (6-step
  procedure)
- `onde-witness/docs/delivery-package/cli/README.md` (GPG verification
  recipe template)
- `onde-store/docs/delivery-package/cli/README.md` (mirror)

**Operator actions:**
1. **Cosign keypair** — **NOT NEEDED** (LAUNCH.02 Stage B decision:
   switched to **keyless cosign / Sigstore**). The build-witness.yml +
   build-store.yml workflows now use `cosign sign-blob` in keyless mode:
   cosign auto-discovers the GitHub Actions OIDC token, obtains a
   short-lived signing certificate from Sigstore's Fulcio, and anchors
   the signature in Rekor (the public Sigstore transparency log).
   - No `COSIGN_PRIVATE_KEY` / `COSIGN_PASSWORD` secrets needed.
   - No long-lived signing key for an attacker to compromise.
   - Customer verification proves "built by THIS workflow at THIS git
     ref", stronger than a key-based provenance claim.
   - Customer verification recipe is committed to
     `docs/delivery-package/SIGNING_KEY.txt` in both witness + store
     repos, and re-emitted per build to `cosign-status.txt` in the
     workflow-run artifacts (with the exact run-specific certificate
     identity strings).
2. **Generate Aryamind release GPG key** for Channel B `.tar.gz.asc`
   signatures — **KEY GENERATED, KEYSERVER PUBLICATION PENDING**.
   Existing key `92A0F90DEC2F81A258D257514E31F70388F04EA8`
   (key id `4E31F70388F04EA8`) is in the operator keyring and is the
   v0.1.0 release signing key. Documented in
   `onde-protocol/docs/release-gpg-key.md`. **Operator action remaining:**
   publish to public keyservers so customer `gpg --recv-keys`
   invocations resolve cleanly:
   ```bash
   gpg --send-keys 4E31F70388F04EA8 --keyserver keys.openpgp.org
   gpg --send-keys 4E31F70388F04EA8 --keyserver keyserver.ubuntu.com
   ```
3. **Replace `{ARYAMIND_SIGNING_KEY_FINGERPRINT}` placeholders** in
   delivery-package templates (per D55.2, prompt 09.07.4) — **DONE.**
   Real fingerprint substituted in
   `onde-witness/docs/delivery-package/cli/README.md` and
   `onde-store/docs/delivery-package/cli/README.md`. The full
   `SIGNING_KEY.txt` template and an exported
   `aryamind-release-key.asc` (the public key itself) now ship at the
   root of each delivery-package directory.
4. **Provision release storage on Cloudflare R2** —
   bucket `aryamind-onde-releases`. R2 was picked over AWS S3 per the
   operator decision "AWS is money, not yet" — it is S3-API-compatible
   (drop-in `aws s3 cp --endpoint-url ...`) and has free egress, which
   matters for customer downloads of multi-GB tarballs.

   One-time provisioning:
   - Create the bucket in Cloudflare dashboard → R2 → Create bucket.
     Name: `aryamind-onde-releases`. Region: auto.
   - Enable object versioning + indefinite retention (customers may
     need to audit historical builds for compliance).
   - Create an R2 API token scoped to the bucket with Object Read+Write.
   - Bind GitHub repo secrets on `onde-witness` AND `onde-store`:
     ```bash
     for repo in onde-witness onde-store; do
       gh secret set R2_ACCESS_KEY_ID     --repo aryamind-tech/$repo --body "<r2-access-key-id>"
       gh secret set R2_SECRET_ACCESS_KEY --repo aryamind-tech/$repo --body "<r2-secret-access-key>"
       gh secret set R2_ACCOUNT_ID        --repo aryamind-tech/$repo --body "<cloudflare-account-id>"
     done
     ```

   The `build-witness.yml` / `build-store.yml` workflows already
   include a `push_to_r2` boolean input (default `false`). Flip it to
   `true` per release-run to upload the signed bundle
   (tarball/archive + .sha256 + cosign sig/cert + cosign-status.txt +
   SBOM) to `s3://aryamind-onde-releases/{witness,store}/<version>/`.

   Customer-facing Channel B download URLs are generated per-customer
   as pre-signed R2 URLs (typically 7-day expiry) so revocation is a
   matter of letting the URL expire — no per-customer bucket policy
   churn.

5. **Provision private GHCR access** — no separate `aryamind-private`
   org needed. The existing `aryamind-tech` org has packages-default-
   private enabled; the build workflows push to
   `ghcr.io/aryamind-tech/{onde-witness,onde-store}:<version>` and
   inherit that visibility.

   Per-customer access pattern (one-time setup per pilot):
   - Add the customer's GitHub user (or team if their org has multiple
     engineers) as a Collaborator with `read:packages` scope on the
     witness/store package via the package settings UI.
   - Customer authenticates their CI with a Personal Access Token they
     generate themselves (Aryamind never holds the customer's token).
   - Revocation: remove the collaborator from the package settings.

   Rationale for collapsing the org split: at solo-operator scale a
   second org adds billing + user-management overhead without material
   security improvement. The customer's GitHub identity is the
   audit primitive either way.

   Secret bound on `onde-witness` AND `onde-store`:
   - `GHCR_PAT` — PAT belonging to a dedicated `aryamind-publisher`
     bot account (NOT a human's personal token) with `write:packages`
     scope. Used only by the build workflows' GHCR push step.

6. **Customer onboarding execution** — follow the 6-step procedure in
   `docs/customer-onboarding/image-access.md` per pilot.

---

## 9. Telemetry endpoint

**Prompts:** 09 + 10 (license / telemetry pair).

**Code shipped:**
- opt-in `TelemetryReporter` in both Witness and Store (default
  disabled — `telemetry.enabled: false` in `witness.yaml` / `store.yaml`).
- **Receiver:** Cloudflare Worker + D1 schema + basic-auth admin
  dashboard at `onde/tools/telemetry-receiver/`. Stack picked over a
  long-running VM because it matches the Cloudflare adoption for §5
  (verify.aryamind.ma) and §8.4 (R2), and the free tier covers
  v0.1.0 pilot volume indefinitely.

**Operator actions:**
1. Stand up the receiver per `onde/tools/telemetry-receiver/README.md`
   (one-time, ~15 minutes):
   ```bash
   cd onde/tools/telemetry-receiver
   wrangler login
   wrangler d1 create onde-telemetry              # paste id into wrangler.toml
   wrangler d1 execute onde-telemetry --file=schema.sql
   openssl rand -base64 32 | wrangler secret put ADMIN_PASSWORD
   wrangler deploy
   ```
   Map `telemetry.aryamind.ma` (or apex equivalent) as a Custom Domain
   in the Cloudflare dashboard (or uncomment the `routes` block in
   `wrangler.toml`).
2. Smoke-test the deployed endpoint with the curl recipe in the README
   (`POST /v1/witness` with a synthetic UUIDv4 snapshot). Confirm a
   204; visit `/admin` and see the test row.
3. The reporter is wired but **not scheduled** in v0.1.0 — periodic
   heartbeat scheduling is a follow-up (e.g., `ScheduledExecutorService`
   in `WitnessServerApplication`). Document in 0.1.x roadmap if
   customer audit-clause work warrants.

---

## 10. Kubernetes integration test plan execution

**Prompt:** 14 (10.06 K8s integration test plan).

**Code shipped:** complete artefact bundle at
`/home/othman/projects/onde-witness/docs/test-plans/k8s-rancher/`:
- `README.md` (~480 lines, customer-facing plan)
- `manifests/` (9 YAML files: namespace, Kafka, PVC, Witness deployment,
  license secret, producer Jobs, verify Job)
- `expected-output/` (4 fixtures showing PASS/FAIL/restart-resilience
  output)
- `.github/workflows/k8s-integration.yml` (kind-based nightly CI)

**Operator actions:**
1. **Issue a long-lived CI test pilot JWT** against the production
   license issuer (per §7 above); bind as GitHub secret
   `WITNESS_LICENSE_JWT_CI`.
2. **Run the plan locally once** on Rancher Desktop to validate it
   end-to-end (the prompt's 90-minute target). Capture real outputs
   to replace any indicative bits in `expected-output/`.
3. **Bind `LATEST_BUILD_RUN_ID`** secret to a known-green Witness build
   run id for the CI workflow's image fetch.
4. **Trigger the CI workflow** once to confirm green.

---

## 11. Performance benchmarks

**Prompt:** 16 (10.03 load testing suite).

**Code shipped:**
- JMH microbenchmarks in `onde-protocol/src/jmh/java/io/onde/protocol/bench/`
  (Signing, Verification, Hashing, Merkle — 4 classes, compile-verified)
- Component benchmark scripts in `onde-store/benchmarks/`,
  `onde-witness/benchmarks/`
- E2E pipeline benchmark in `onde-witness/benchmarks/e2e/`
- Regression CI workflow in `onde-protocol/.github/workflows/perf-regression.yml`
- `onde/docs/performance.md` with PLACEHOLDER numbers explicitly marked
  as indicative

**Operator actions:**
1. **Run JMH microbenchmarks on a reproducible cloud instance:**
   `mvn -P jmh test -DjmhFormat=json -DjmhOutput=microbench.json`.
   Commit the result as `onde-protocol/benchmarks/baseline/microbench.json`
   for regression CI.
2. **Run component benchmarks on representative hardware** (per the
   scenario YAMLs). Capture real numbers; replace the indicative
   placeholders in `onde/docs/performance.md`.
3. **Run E2E pipeline benchmark** (Kafka + Witness + Verify Job).
4. **Schedule periodic re-runs:** nightly on main, weekly comprehensive,
   pre-release manual trigger.

---

## 11.5. Sustained-load soak testing

**Prompt:** LAUNCH.05 (this prompt).

**Rationale:** Evidence-grade positioning targeting forensic accounting,
regulated finance, and supply-chain compliance buyers — "how long have
you run this continuously?" is the question they will ask. Short-burst
integration tests (§10 K8s) and JMH/component benchmarks (§11) cover
correctness + peak throughput; neither catches memory leaks, file
descriptor leaks, Chronicle Queue segment-count drift, TSA anchor
cadence across days, disk fill behaviour, or restart recovery at the
F-7 upper-bound segment size.

**Code shipped:**
- `onde/docs/test-plans/soak/` — full plan + orchestration + observability
- `scenarios/{01-baseline-24h, 02-restart-recovery-128mib, 03-disk-pressure, 04-tsa-anchor-cadence, 05-segment-rotation, 06-replication-catchup}.md`
- `orchestration/{driver.sh, load-generator.py, failure-injector.sh}` —
  shell + Python (kafka-python / requests) primitives
- `observability/docker-compose.yml` — Prometheus + Grafana, with
  provisioned datasource and a one-panel Soak Overview dashboard
- `expected-metrics/{baseline-24h.yml, thresholds.yml}` — placeholder
  shapes; operator fills with real numbers after the first run

**Operator actions:**

1. **Pre-pilot acceptance bar — MANDATORY before first pilot:**
   - Scenario 01 — 24h baseline sustained load. Capture
     `expected-metrics/baseline-24h.yml` from the driver output;
     commit it as the canonical baseline. Subsequent runs diff against
     it.
   - Scenario 02 — restart recovery at 128 MiB segment upper bound.
     Validates the F-7 deferral premise (~100 ms p50 restart). If p99
     exceeds 200 ms on representative hardware, the F-7 customer-signal
     trigger is met and Merkle checkpointing (D43.4 future work) moves
     onto the v0.1.x roadmap.

2. **Pre-first-paid-customer acceptance bar — recommended:**
   - Scenario 01 extended to 72h.
   - Scenarios 03 — 05 all green (disk pressure, TSA cadence, segment
     rotation). 03 and 05 can overlap with the extended 01 run.

3. **Host preparation** (`onde/docs/test-plans/soak/README.md`):
   - Dedicated Linux host, ≥ 8 GiB RAM, ≥ 100 GiB free disk on
     `/var/lib/onde`. Avoid sharing with anything that swaps memory or
     fights for FDs.
   - Install node_exporter on the host (NOT in compose); confirm
     `curl 127.0.0.1:9100/metrics | head` returns Prometheus text.
   - Bring up Prometheus + Grafana:
     `cd onde/docs/test-plans/soak/observability && docker compose up -d`.
     Grafana on http://127.0.0.1:3000, default `admin`/`admin`; change
     immediately.

4. **Run the driver** (per scenario):
   ```bash
   cd onde/docs/test-plans/soak/orchestration
   ./driver.sh \
       --scenario baseline-24h \
       --target witness \
       --rate 1000 \
       --payload-bytes 1024 \
       --duration 86400 \
       --metrics-out /tmp/soak-baseline-$(date -u +%Y%m%dT%H%M%SZ).yml
   ```
   Recommended: `nohup` or run inside `tmux`/`screen` so an SSH
   disconnect doesn't kill the run.

5. **Review + commit the metrics** after a healthy run:
   - Inspect `/tmp/soak-<scenario>-<ts>.yml`. Sanity-check trend lines
     in Grafana against the YAML's final snapshot.
   - Replace the corresponding `expected-metrics/baseline-*.yml`
     placeholder with the real numbers.
   - Commit. Subsequent runs diff against the committed baseline.

6. **Iterate** — the driver + load generator + failure injector are
   staging infrastructure, not production code. The first real run
   will surface rough edges; tweak the scripts and re-commit. The
   scenarios doc shape is the load-bearing artifact for customer
   conversations.

**Out of scope for this MANUAL_ACTIONS entry:**

- Cluster-wide chaos engineering (combined failure scenarios — separate
  workstream, post v0.1.x).
- Performance regression CI infrastructure that diffs new soak runs
  against the committed baseline (a `compare-metrics.py` script is
  v0.1.x follow-up; manual diff suffices for the first runs).

---

## 11.6. E2E pipeline scenarios

**Prompt:** LAUNCH.05 (this entry).

**Rationale:** the audit cycle proved wiring correctness, the
cross-impl harness proves verifier correctness on pre-generated
fixtures, the K8s plan proves container deployment, and §11.5 soak
proves sustained-load behaviour. None of those rigorously exercises
the **full pipeline as a system** against realistic shapes. E2E
scenarios close that gap. Six scenarios cover the four target buyer
profiles (forensic accounting, regulated finance, legal-tech,
pharma supply-chain).

**Code shipped:** `onde/docs/test-plans/e2e/`:

- `README.md` — index + run instructions + prerequisites
- `lib/` — `common.sh` helpers, parameterised `docker-compose.yml`,
  reused `onde-verify.jar` + signing key from `sales-demo`
- `scenarios/01-single-producer-happy-path/` — 1000 events, 1 `.owp`
- `scenarios/02-multi-anchor-store-side/` — Store-side anchor
  scheduler exercise at wall-clock 3s cadence via the new
  `AnchorRuntimeE2ETest` integration test in `onde-store`. Real
  `OndeNodeServer` + real `MockTsaServer` (BC-TSP on 127.0.0.1) +
  real wall-clock cadence + real chain integrity validation. F-E2E-1
  re-resolved (the initial "scope reduced to HLC range" framing was
  wrong-shaped — anchors are Store-side, not Witness-side).
- `scenarios/03-aggregation-runtime/` — invokes the new
  `AggregationRuntimeE2ETest` (real upstream producers + real
  `AggregationProducerProcessor` + real `DefaultPartialAggregationEmitter`,
  output chain re-walked for integrity) AND the existing
  `AggregationPartialEmissionTest` (F-18 closure unit invariants).
  Kafka-roundtrip aggregator container deferred to v0.1.x (F-E2E-2
  resolved, packaging-only deferral)
- `scenarios/04-restart-and-replay/` — SIGKILL Witness mid-stream,
  resume, 1000 events with zero duplicates / zero gaps (F-7 deferral
  validated at pipeline level)
- `scenarios/07-multi-node-cluster/` — wraps `ThreeNodeClusterIntegrationTest`
  in `onde-store` for Stage-C cadence: primary failover via etcd CAS,
  DEGRADED, WRITE_BLOCKED, chain integrity across failover, plus the
  LAUNCH.06 Item 7 in-JVM coordination throughput baseline written to
  `cluster-coordination-baseline.json`
- `scenarios/05-multi-party-signing/` — `MultiPartyProducerInvoker`
  at scale: 100 REQUIRED_ALL events × 3 ECDSA P-256 signers, full
  per-event signature validation + chain integrity walk (new
  `MultiPartySigningE2ETest` in `onde-sdk-java-pro`)
- `scenarios/06-long-archive-replay/` — 200-event Witness `.owp`
  re-verified three ways (immediate / clock-drift +6mo via
  `ONDE_VERIFY_NOW_OVERRIDE` / cold-storage path); all three produce
  identical `Result: VERIFIED` proving verifier time + location
  independence for v0.1.0 archives
- `results/e2e-run-*.md` — aggregate run summaries

**Latest run (2026-05-12):** all 6 scenarios PASS as full pipeline
exercises. No scope reductions remain.

- F-E2E-0 (harness regex bug): RESOLVED inline.
- F-E2E-1 (original scenario 02 wrong-shaped): RESOLVED — rewritten
  as `02-multi-anchor-store-side` against the existing Store-side
  anchor scheduler (D50.7–D50.12).
- F-E2E-2 (aggregation runtime exercised only at unit level):
  RESOLVED — real aggregator runtime harness
  `AggregationRuntimeE2ETest`; only the Kafka-roundtrip packaging
  container deferred to v0.1.x.
- LAUNCH.05.03 added scenarios 05 + 06 + the `ONDE_VERIFY_NOW_OVERRIDE`
  env var seam on `OndeVerifyCli` (test hook for the EvidenceSummary
  metadata; verdict path was already time-independent — the env var
  exists to prove time-independence in pipeline shape).

See `docs/test-plans/e2e/results/`.

**Operator actions:**

1. Re-run before each Stage C pre-GA validation pass:
   ```bash
   cd onde/docs/test-plans/e2e
   ./scenarios/01-single-producer-happy-path/run.sh
   ./scenarios/02-multi-day-hlc-range/run.sh
   ./scenarios/03-aggregation-runtime/run.sh
   ./scenarios/04-restart-and-replay/run.sh
   ```
2. Confirm each scenario emits `summary.yml` with `status: PASS`
   under `scenarios/<scenario>/results/<timestamp>/`.
3. Commit a fresh aggregate summary at
   `results/e2e-run-<timestamp>.md` for the run.

Operator triggers on-demand. Per-commit CI integration is out of
scope (the runs take ~3 minutes total wall-clock and would slow
every CI build without proportional value — Stage C validation is a
pre-GA gate, not a per-commit gate).

**Customer-disclosure items surfaced by E2E findings:**

- **F-E2E-1**: Witness `.owp` archives are not self-anchored in
  v0.1.0 (D50 architectural choice + F-19 closure); pair with the
  Store-side pipeline (where anchors ARE wired and now E2E-validated
  per scenario 02) or wait for the post-MVP Witness `.owp` format
  bump if forensic-temporal anchoring is a pilot requirement.
- **F-E2E-2**: `@OndeAggregationProducer` is a library, not a
  runnable container in v0.1.0; first customer needing a standalone
  container triggers the `onde-aggregator-cli` v0.1.x deliverable.
  Runtime *correctness in pipeline shape* is validated by
  `AggregationRuntimeE2ETest` (LAUNCH.05 second-pass).

---

## 12. Marketing site deployment

**Prompt:** 18 (10.01 marketing site).

**Code shipped:**
- `/home/othman/projects/onde/site/` — 15 files: 4 Phase 1 pages
  (index, verify, about, contact), 4 Phase 2 pages (witness, store,
  docs, press), shared `style.css` + `script.js`, blog posts (Phase 1
  + Phase 2 launch announcements), demo video script.
- `/home/othman/projects/onde/site/functions/pilot-inquiry.js` —
  Cloudflare Pages Function (Stage B §12 backend). Receives the pilot
  inquiry form POST, validates the fields, forwards to SendGrid, and
  returns a "thank you" HTML page. Honeypot field included for trivial
  bot defense.

**Operator actions:**
1. **Domain acquisition.** Register `onde.io` if available; otherwise
   start on `aryamind.ma/onde` and migrate later.
2. **Static-site host setup.** Cloudflare Pages — point at `site/`
   directory. Same Cloudflare account as `verify.onde.io` is fine.
   Pages Functions auto-discover `site/functions/*.js`; no extra
   config needed.
3. **Logo SVG creation.** Placeholders are in `site/assets/README.md`;
   actual logo SVG is creative work, not in scope for the codebase.
4. **Founder photo for press kit and about page.**
5. **Pilot inquiry backend — operator binding step.** The Cloudflare
   Pages Function is already wired; bind the secrets/vars on the
   Pages project (Cloudflare dashboard → Pages → Settings →
   Environment variables and secrets):
   - `SENDGRID_API_KEY` *(secret)* — SendGrid API key scoped to
     "Mail Send" only. Sign up at sendgrid.com; verify the
     `aryamind.ma` sender domain via DNS records.
   - `PILOT_INQUIRY_TO` *(plain)* — defaults to `pilots@aryamind.ma`
     if unset.
   - `PILOT_INQUIRY_FROM` *(plain)* — defaults to `forms@aryamind.ma`
     if unset. Must be a verified sender on SendGrid.

   Smoke-test after binding: submit the form on the deployed
   `/contact.html`, confirm a "Pilot inquiry received" page renders
   and that `pilots@aryamind.ma` receives the forwarded email.
6. **Demo video recording** (2-3 min per script in
   `site/blog/demo-video-script.md`). Storyboard + recording
   checklist are ready.
7. **Phase 1 launch announcement distribution** — LinkedIn (French +
   English), Hacker News (Show HN), Lobste.rs, relevant subreddits.
   Don't blast on day 1; queue warm-network outreach first.
8. **Phase 2 launch coordination** — gated on commercial layer pilot
   readiness (license issuer + delivery package shipped); typically
   2-4 weeks after Phase 1.

---

## 13. Customer onboarding execution

**Prompt:** 17 (10.04 onboarding playbook).

**Code shipped:** Two playbooks + shared content + 8 templates at
`/home/othman/projects/onde/docs/customer-success/`.

**Operator actions:**
1. **Legal review** of contract templates (MSA, SoW, Software License
   Terms, DPA, liability terms) — engage a Moroccan/EU commercial
   lawyer once; reuse for subsequent customers.
2. **E&O insurance** (~€200-500/year for solo consultant; required by
   most enterprise customer procurement teams).
3. **First-pilot outreach.** Use warm network introductions to forensic
   accounting firms, regulated financial services architects, pharma
   supply-chain leads, legal-tech, GovTech per the tier-1 customer
   profile in the playbook overlays.
4. **Execute the playbook stages** for each prospect: Discovery →
   Qualification → Proposal → Contract → Kickoff → Deployment →
   Validation → Wrap-up → Conversion.

---

## 14. Time-anchoring TSA configuration

**Prompt:** 09.07.1.2 (F-17 closure, prior session) + customer-pilot
guidance from prompt 17 (10.04).

**Default state:** Onde Store ships with time-anchoring **default-enabled**
using FreeTSA + DigiCert as bundled defaults. On first start, operators
see a stderr notice instructing them to configure a contracted TSA
before going live.

**Operator actions per pilot customer:**
1. Help customer pick an appropriate TSA for their jurisdiction (EU
   national TSA, DigiCert EU, Sectigo, Comodo, etc.). Guidance in
   `onde/docs/customer-success/shared/time-anchoring-config.md`.
2. Configure customer node with `timeAnchoring.tsaUrl=<customer-TSA>`
   override before go-live.
3. Customer egress allowlisting: production node must reach the TSA
   endpoint. Air-gapped deployments need a customer-internal TSA.

**No operator action for v0.1.0 launch itself** — bundled defaults are
intentional and the customer-facing notice is correct.

---

## 15. Documentation refinements after first customer

Per the playbook, the first customer pilot inevitably surfaces gaps in:
- Deployment guide assumptions (network, IAM, storage)
- Operations runbook procedures (the ones that get exercised under stress)
- Observability metric semantics (which alerts fire usefully, which
  are noise)
- Onboarding playbook step durations and stakeholder mapping

**Operator action:** after each pilot, update the relevant doc with
lessons learned. The first 2-3 customer engagements will produce the
biggest improvements.

---

## 16. Outstanding deferred findings (not launch blockers)

Aware-of items the operator should know about, **not blocking launch**:

| Finding | Status | Disposition |
|---|---|---|
| **F-7** | DEFERRED per D43.4 | Producer-restart Merkle replay is O(N) per active segment; ~100ms worst case at 128 MiB segments + 1 KiB events. Disclosed to pilot customers per `onde/docs/customer-success/witness-pilot-playbook.md`. Customer-signal-driven mitigation (Merkle checkpointing). |
| **F-15-PARTIAL** | RESOLVED under WASM-as-demo (09.07.5 reframe) | WASM verifier ships D49/D50 codec layer only; full RFC 3161 verification is in Java CLI + Python verifier. Marketing site (per prompt 18) routes evidence-grade verification to Java CLI. |
| **F-19** | RESOLVED 2026-05-11 by widening `Pkcs11EventSigner.privateKey()` to public | See §1. Operator decision: accept or roll back. |
| **F-MA-* (LAUNCH.07 meta-audit)** | 10 RESOLVED + 2 PROCESS commitments + 10 explicit deferrals | See `onde/docs/audit/meta-audit/CATALOG.md` (catalog) and `onde-verify-python/findings.md` LAUNCH.07 section (per-item F-MA-N status). Critical+High closed: META-INF/LICENSE bundling, Store helm StatefulSet+PVC, Witness :9090 retraction, MigrationOrchestrator mTLS, compliance/GDPR/data-residency pack. Defense-in-depth: Witness operations.md, GPG rotation runbook, JVM metrics binders, prometheus-rules cleanup. |

### LAUNCH.07 Pattern 1 — Witness operational-maturity asymmetry (v0.1.x framing)

Meta-audit surfaced asymmetry across 4 dimensions where Witness
operational tooling lags Store by roughly one LAUNCH cycle. This is a
**deliberate v0.1.0 scope choice**, not a regression — Store gets
production-grade operational artifacts (helm StatefulSet, observability
dir, alerts.yaml, comprehensive operations.md) because Store-side
anchoring is the primary v0.1.0 wedge; Witness operational tooling
rounds out in v0.1.x as Witness-targeted customers (forensic accounting
deep archives, supply-chain audit trails) generate signal.

LAUNCH.07.closeout shipped Witness `operations.md` as the first
operational-parity item. Remaining Witness asymmetries deferred to
v0.1.x:

- Witness helm chart + production deployment artifacts (catalog 7.4)
- Witness `observability/` directory (catalog 4.4 / 11.4)
- Witness HTTP `/metrics` + `/healthz` endpoints (catalog 6.1
  Option A; closeout shipped Option B retraction)

Customer-disclosure impact: pilots deploy Store with K8s automation;
Witness deploys via documented manual procedures with stderr-based
monitoring. This is honest disclosure, not a regression.

---

## 17. Master sequencing

Work through the stages in order. Items within a stage can run in
parallel unless noted.

### Stage A — Decisions + infrastructure + push (gates everything)

1. **§1** — Pkcs11 visibility: ACCEPTED via LAUNCH.01 v2 Phase 1.
   F-19 closure recorded in findings.md.
2. **§2-prep** — GitHub Packages snapshot repository setup
   (LAUNCH.01 v2 Phase 2). Snapshot-publish workflows on 5 publisher
   repos (onde-protocol, onde-sdk-java, onde-store, onde-sdk-java-pro,
   onde-verify) plus `<repositories>` entries in every consumer pom.
   Without this, downstream CI cannot resolve `0.1.0-SNAPSHOT`.
3. **§2** — Push 137+ commits across 10 repos in dependency order per
   `push-checklist.md`. Strict order: onde-protocol → onde-sdk-java →
   onde-store → onde-sdk-java-pro → terminal consumers → onde meta-repo
   last. Wait for snapshot-publish workflow green per publisher before
   pushing the next downstream repo.
4. **§3** — Spec tag promotion (`spec-v3.0`, NOT v3.1.x). Spec stayed
   at v3.0 baseline per LAUNCH.01 v2 Phase 0; decision history is in
   Appendix D. Tag after §2 push completes and after §6 RC1 dry-run.

### Stage B — Infrastructure (parallelizable, after Stage A)

Stage B is **code-side complete** as of 2026-05-11 (see also
`docs/audit/stage-b-completion.md`). Operator-bound items below.

5. **§7** — License key infrastructure: keypair generated, public key
   committed to Witness + Store, issuer CLI + onde-license-issuer
   workflow code-complete. Operator-bound: create the
   `aryamind-tech/onde-license-issuer` repo, bind `LICENSE_PRIVATE_KEY`
   + `ONDE_CROSS_REPO_PAT` secrets, shred local key copy.
6. **§8** — Private container delivery:
   - §8.1 **NOT NEEDED** — keyless cosign / Sigstore (no key material).
   - §8.2 **CODE-COMPLETE** — release GPG key
     `4E31F70388F04EA8` already in operator keyring. Operator-bound:
     publish to keys.openpgp.org + keyserver.ubuntu.com via
     `gpg --send-keys`.
   - §8.3 **COMPLETE** — real fingerprint substituted in delivery
     package templates; public key ships at `aryamind-release-key.asc`
     in both Witness and Store delivery directories.
   - §8.4 **READY TO DEPLOY** — Cloudflare R2 (not S3, per cost
     decision). Workflows include the `push_to_r2` opt-in step.
     Operator-bound: create R2 bucket `aryamind-onde-releases`, bind
     `R2_ACCESS_KEY_ID` / `R2_SECRET_ACCESS_KEY` / `R2_ACCOUNT_ID`.
   - §8.5 **SIMPLIFIED** — same `aryamind-tech` org with packages-
     default-private, no separate `aryamind-private` org. Build
     workflows push to `ghcr.io/aryamind-tech/{witness,store}`.
     Operator-bound: bind `GHCR_PAT` for an `aryamind-publisher` bot
     account; per-customer access via Collaborator-with-read:packages.
7. **§9** — Telemetry receiver: **READY TO DEPLOY**. Cloudflare
   Worker + D1 schema + admin dashboard at
   `onde/tools/telemetry-receiver/`. Operator-bound: `wrangler deploy`
   per the receiver's README + bind `ADMIN_PASSWORD`.

### Stage C — Validation (gates Stage E)

8. **§5** — `verify.aryamind.ma` static-site deployment (Cloudflare
   Pages, DNS, secrets binding, first deploy + browser-devtools
   verification).
9. **§10** — K8s integration test plan execution on Rancher Desktop
   plus CI wire-up via `kind`.
10. **§11** — Performance baselines on representative cloud hardware;
    commit `microbench.json` baseline for regression CI.
11. **§11.5** — Sustained-load soak. Scenario 01 (24h baseline) +
    Scenario 02 (restart recovery at 128 MiB upper bound) are the
    pre-pilot acceptance bar. Plan + orchestration + observability
    at `docs/test-plans/soak/`.
12. **§11.6** — E2E pipeline scenarios (4 scripted scenarios).
    Re-run all four green before each pre-GA validation pass. Plan
    + scenarios at `docs/test-plans/e2e/`.
13. **§6** (RC1 dry-run portion) — Sonatype Central Portal RC1
    staging for onde-protocol + onde-sdk-java + onde-verify.
    Inspect, drop. Proves the pipeline without committing 0.1.0.

### Stage D — Customer-facing readiness

12. **§12** — Marketing site deployment (Phase 1 minimal first; Phase 2
    after Stage E green). Pilot inquiry form **backend is code-
    complete** (`site/functions/pilot-inquiry.js` Cloudflare Pages
    Function); operator-bound: bind `SENDGRID_API_KEY` on the Pages
    project and verify the `aryamind.ma` sender domain on SendGrid.
13. **§13** — Customer onboarding kickoff: legal review of contract
    templates, E&O insurance, first warm-network outreach.
    **Operator-only** — no code-side preparation possible.

### Stage E — GA RELEASE (irreversible)

14. **§6** (GA portion) — Maven Central 0.1.0 promotion for the three
    open-layer artifacts. Wait for search.maven.org sync (~4 hours);
    verify resolvability from a fresh Maven project. **No rollback
    after this step.**

### Stage F — Launch + first pilot

15. **§14** — Time-anchoring TSA per-customer config (during each
    pilot kickoff, not pre-launch).
16. **§15** — Documentation refinements after each pilot.
17. **§16** — Outstanding deferred-finding tracking (F-7).

---

## Reference documents

- `onde/docs/audit/0.1.0-readiness.md` — 09.07 alignment audit closure
- `onde/docs/audit/push-checklist.md` — canonical push sequence
- `onde/docs/pre-launch-checklist.md` — go/no-go checklist
- `onde/docs/architectures/` — three reference architectures + comparison
  + flowchart
- `onde/docs/customer-success/` — Witness + Store pilot playbooks + shared
  procedures + 8 templates
- `onde/docs/performance.md` — performance reference (indicative numbers
  pending operator-run benchmarks)
- `onde-verify-python/findings.md` — full finding history with current
  status

---

## What `claude-code` did NOT touch in this batch

For transparency, these are explicitly out of scope per the operator
constraint "edits + local commits are fine; remote pushes, deploys,
key gen, customer comms are operator-only":

- Any `git push origin main` or `git push --tags` invocation
- Any `gh repo create` invocation
- Any `gh secret set` invocation
- Any `mvn deploy` invocation (Maven Central staging or release)
- Any actual cluster runs (kind, Rancher Desktop, real K8s)
- Any actual TSA / FreeTSA / DigiCert network requests
- Any GPG / cosign / RSA keypair generation
- Any cloud-account creation (Cloudflare, Sonatype Central, SendGrid,
  AWS)
- Any actual R2 / S3 bucket creation or `aws s3 cp` invocation
- Any Cloudflare Pages deploy or DNS change
- Any `wrangler deploy` invocation (telemetry receiver)
- Any actual customer pilot kickoff
- Any actual JMH or component benchmark runs
- Any actual Hacker News / LinkedIn / Lobste.rs / subreddit posting
- Any Sonatype Central Portal login or staging UI interaction
- Any actual demo video recording
- Any keyserver publication (`gpg --send-keys`)
- Any spec / release tag push

Every operator action in §§1-15 above maps to one or more of these
deliberately-deferred items.
