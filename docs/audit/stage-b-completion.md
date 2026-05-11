# Stage B Completion Summary

**Compiled:** 2026-05-11
**Per:** `docs/MANUAL_ACTIONS.md` §17 (Stages A–F)

Stage B closed on the Claude-Code-task side. This document is the
single-page index of what landed where, what the operator still owns,
and where to look in the codebase for each piece.

---

## What Claude Code shipped

| Stage B item | Status | Location | Commit(s) |
|---|---|---|---|
| §7 issuer CLI — env-var mode | DONE | `onde/tools/license-issuer/issue-license.py` (`_resolve_private_key()`) | `onde@c664cb4` |
| §7 issuer GitHub Actions workflow | DONE | `onde-license-issuer/.github/workflows/issue-license.yml` (sibling repo, not yet pushed — operator creates `aryamind-tech/onde-license-issuer`) | local-only |
| §7 production license public key bundled | DONE | `onde-witness/witness-server/src/main/resources/license/license-public-key.pem` + mirror in `onde-store/store-server/...` (RSA-4096, SHA-256 `445ebe2e11ae2c4f148ea1c88f8fc44850c03841657e79f1c5373e57665ed27a`) | `onde-witness@db4fd32`, `onde-store@ab34e16` |
| §7 LicenseVerifier docstring refresh + bundled-PEM shape test | DONE | `LicenseVerifier.java` + `LicenseVerifierTest.bundledPublicKeyParsesCleanly()` in both repos | `onde-witness@72234c8`, `onde-store@c18d5f7` |
| §8.1 keyless cosign | DONE | `build-witness.yml:175-215` + `build-store.yml:127-186` — `cosign sign-blob --yes` keyless via GitHub OIDC + Fulcio + Rekor | `onde-witness@497d310`, `onde-store@42df2dc` |
| §8.3 delivery-package fingerprint substitution | DONE | `onde-witness/docs/delivery-package/cli/README.md` + mirror in `onde-store/`; `aryamind-release-key.asc` shipped in both delivery dirs | `onde-witness@85e38b4`, `onde-store@964f774` |
| §8.4 R2 release storage workflows | DONE (gated `push_to_r2=false` until R2 secrets bound) | `build-witness.yml` + `build-store.yml` — `aws-actions/configure-aws-credentials@v4` + `aws s3 cp` against R2 S3-compatible endpoint | `onde-witness@1db134b`, `onde-store@415c3a9` |
| §8.5 same-org GHCR strategy | DONE | `build-witness.yml` + `build-store.yml` — push target `ghcr.io/aryamind-tech/...` (was `aryamind-private/...`) | `onde-witness@1db134b`, `onde-store@415c3a9` |
| §9 telemetry receiver scaffold | DONE (ready for `wrangler deploy`) | `onde/tools/telemetry-receiver/{src/worker.js, schema.sql, wrangler.toml, README.md}` — Cloudflare Worker + D1 + basic-auth admin dashboard | `onde@<see §9 commit>` |
| §12 pilot-inquiry form backend | DONE (ready for SENDGRID_API_KEY binding) | `onde/site/functions/pilot-inquiry.js` — Cloudflare Pages Function, honeypot, SendGrid forwarder | `onde@794e50b` |
| §6 Maven Central deploy workflow | DONE | `maven-central-deploy.yml` in `onde-protocol` + `onde-sdk-java` + `onde-verify` — `workflow_dispatch` with version + dry_run inputs, sibling to existing tag-triggered `release.yml` | `onde-protocol@bc4f0e5`, `onde-sdk-java@4343fa7`, `onde-verify@cebd0cb` |
| §5 no-network deploy gate | DONE | `onde-verify-wasm/tests/web/no-network.test.js` — Playwright + Chromium request interception, wired into `deploy-verify-site.yml` | `onde-verify-wasm@51b680b` |
| Stage B documentation drift sweep | DONE | `onde-witness/docs/customer-onboarding/image-access.md` + `docs/test-plans/k8s-rancher/README.md` updated for new GHCR target; `onde-verify-wasm/web/index.html` spec footer v3.1.1 → v3.0 | `onde-witness@350aa5a`, `onde-verify-wasm@aa62575` |
| MANUAL_ACTIONS.md §6/§5/§8/§9/§12/§17 rewrites | DONE | `onde/docs/MANUAL_ACTIONS.md` | `onde@ee10626`, `5e6fbbd`, `9d08bad`, `<§9 commit>`, `794e50b`, `d05327d` |

---

## What the operator already did (pre-Stage-B)

- **§7.1** Aryamind license-issuance RSA-4096 keypair generated locally.
- **§7.2** Public key handed to assistant for commit to Witness + Store
  resources.
- **§8.2** Release GPG key generated and present in operator keyring
  (`92A0F90DEC2F81A258D257514E31F70388F04EA8` / key id
  `4E31F70388F04EA8`).

---

## What the operator still owns (Stage B operator queue)

These are infrastructure / account / business actions that Claude
cannot prepare further. Each item is gated by an external system
(GitHub, Cloudflare, Sonatype, SendGrid, GPG keyservers, customer-
facing channels).

### Account-side
- Create `aryamind-tech/onde-license-issuer` private repo and push
  the staged tree at `/home/othman/projects/onde-license-issuer/`.
- Bind `LICENSE_PRIVATE_KEY` + `ONDE_CROSS_REPO_PAT` secrets on that
  repo, then shred the local private-key copy.
- Sonatype OSSRH account for `ma.aryamind.onde` namespace
  (Maven Central, Stage C / §6).
- SendGrid account + verified `aryamind.ma` sender domain (§12).
- Cloudflare R2 bucket `aryamind-onde-releases` (§8.4).
- Cloudflare account + DNS for `verify.aryamind.ma` (§5) and
  `telemetry.aryamind.ma` (§9).

### Secret-binding
- `OSSRH_USERNAME` + `OSSRH_TOKEN` + `GPG_PRIVATE_KEY` + `GPG_PASSPHRASE`
  on the 3 Maven publisher repos (§6).
- `R2_ACCESS_KEY_ID` + `R2_SECRET_ACCESS_KEY` + `R2_ACCOUNT_ID` on
  `onde-witness` + `onde-store` (§8.4).
- `GHCR_PAT` (dedicated `aryamind-publisher` bot account) on
  `onde-witness` + `onde-store` (§8.5).
- `CLOUDFLARE_API_TOKEN` + `CLOUDFLARE_ACCOUNT_ID` on
  `onde-verify-wasm` (§5).
- `SENDGRID_API_KEY` on the Pages project for `site/` (§12).
- `ADMIN_PASSWORD` on the telemetry Worker (§9, via
  `wrangler secret put`).

### Deploy actions (push the green button)
- `gpg --send-keys 4E31F70388F04EA8` to `keys.openpgp.org` and
  `keyserver.ubuntu.com` (§8.2).
- `wrangler deploy` for the telemetry Worker (§9).
- First Cloudflare Pages deploy for `site/` + `onde-verify-wasm/web/`.
- RC1 dry-run of `maven-central-deploy.yml` on the 3 publishers
  (`dry_run=true`, then DROP the staging) — Stage C §6.

### Validation (Stage C — gates GA)
- §10 K8s integration test plan execution on Rancher Desktop.
- §11 performance benchmarks on representative cloud hardware.

### Customer-facing (Stage D)
- §13 legal review of contract templates; E&O insurance procurement;
  first warm-network outreach.

### GA (Stage E — IRREVERSIBLE)
- §6 Maven Central 0.1.0 promotion (manual click in Sonatype UI after
  staging via `maven-central-deploy.yml`).

---

## Closing note

Stage B is complete on the Claude-Code-task side. The remaining
items are infrastructure / business work that does not block further
Claude Code phases. Stage C is gated on the operator's account
setup work above; once Sonatype OSSRH + Cloudflare R2 + Cloudflare
Pages secrets are bound, the RC1 dry-run can run end-to-end and the
validation phases (K8s + perf) can execute in parallel with Stage D
customer outreach.
