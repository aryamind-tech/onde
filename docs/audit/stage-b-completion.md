# Stage B Completion Summary

**Compiled:** 2026-05-11
**Last refreshed:** 2026-05-11 (LAUNCH.04 Phase 5)
**Per:** `docs/MANUAL_ACTIONS.md` §17 (Stages A–F)

Stage B is **CLOSED** on the Claude-Code-task side. This document is
the single-page resumption reference: what landed where, what the
operator still owns, and where to look in the codebase for each piece.

Companion docs:
- `docs/MANUAL_ACTIONS.md` — section-by-section operator playbook
- `docs/audit/push-checklist.md` — Stage B closeout push sequence
- `docs/pre-launch-checklist.md` — go/no-go gates per stage

---

## What Claude Code shipped

| Stage B item | Status | Location | Commit(s) |
|---|---|---|---|
| §7 issuer CLI — env-var mode | DONE | `onde/tools/license-issuer/issue-license.py` (`_resolve_private_key()`) | `onde@c664cb4` |
| §7 issuer GitHub Actions workflow | DONE (local-only) | `onde-license-issuer/.github/workflows/issue-license.yml` (sibling staging tree; operator runs `git init` + `gh repo create --source=. --private --push`) | local-only |
| §7 production license public key bundled | DONE | `onde-witness/witness-server/src/main/resources/license/license-public-key.pem` + mirror in `onde-store/store-server/...` (RSA-4096, SHA-256 `445ebe2e11ae2c4f148ea1c88f8fc44850c03841657e79f1c5373e57665ed27a`) | `onde-witness@db4fd32`, `onde-store@ab34e16` |
| §7 LicenseVerifier docstring refresh + bundled-PEM shape test | DONE | `LicenseVerifier.java` + `LicenseVerifierTest.bundledPublicKeyParsesCleanly()` in both repos | `onde-witness@72234c8` + `c404cf4` (spotless), `onde-store@c18d5f7` + `e8e663c` (spotless) |
| §8.1 keyless cosign | DONE | `build-witness.yml:175-215` + `build-store.yml:127-186` — `cosign sign-blob --yes` keyless via GitHub OIDC + Fulcio + Rekor | `onde-witness@497d310`, `onde-store@42df2dc` |
| §8.3 delivery-package fingerprint substitution | DONE | `onde-witness/docs/delivery-package/cli/README.md` + mirror in `onde-store/`; `aryamind-release-key.asc` shipped in both delivery dirs | `onde-witness@85e38b4`, `onde-store@964f774` |
| §8.4 R2 release storage workflows | DONE (gated `push_to_r2=false` until R2 secrets bound) | `build-witness.yml` + `build-store.yml` — `aws-actions/configure-aws-credentials@v4` + `aws s3 cp` against R2 S3-compatible endpoint | `onde-witness@1db134b`, `onde-store@415c3a9` |
| §8.5 same-org GHCR strategy | DONE | `build-witness.yml` + `build-store.yml` — push target `ghcr.io/aryamind-tech/...` (was `aryamind-private/...`) | `onde-witness@1db134b`, `onde-store@415c3a9` |
| §9 telemetry receiver scaffold | DONE (ready for `wrangler deploy`) | `onde/tools/telemetry-receiver/{src/worker.js, schema.sql, wrangler.toml, README.md}` — Cloudflare Worker + D1 + basic-auth admin dashboard | `onde@10ff760` |
| §12 pilot-inquiry form backend | DONE (ready for `SENDGRID_API_KEY` binding) | `onde/site/functions/pilot-inquiry.js` — Cloudflare Pages Function, honeypot, SendGrid forwarder | `onde@794e50b` |
| §6 Maven Central deploy workflow | DONE | `maven-central-deploy.yml` in `onde-protocol` + `onde-sdk-java` + `onde-verify` — `workflow_dispatch` with version + dry_run inputs, sibling to existing tag-triggered `release.yml` | `onde-protocol@bc4f0e5`, `onde-sdk-java@4343fa7`, `onde-verify@cebd0cb` |
| §6 **Sonatype Central Portal migration** (LAUNCH.04) | DONE | OSSRH sunset 2025-06-30 — pom.xml + both workflows migrated to `central-publishing-maven-plugin 0.10.0`, `server-id: central`, secret names `OSSRH_TOKEN_USER` / `OSSRH_TOKEN_PASSWORD`. `mvn -P release validate` → BUILD SUCCESS on all 3 publishers. | `onde-protocol@4fa0ee2`, `onde-sdk-java@7594349`, `onde-verify@7d37e45` |
| §5 no-network deploy gate | DONE | `onde-verify-wasm/tests/web/no-network.test.js` — Playwright + Chromium request interception, wired into `deploy-verify-site.yml` | `onde-verify-wasm@51b680b` |
| Stage B documentation drift sweep | DONE | `onde-witness/docs/customer-onboarding/image-access.md` + `docs/test-plans/k8s-rancher/README.md` updated for new GHCR target; `onde-verify-wasm/web/index.html` spec footer v3.1.1 → v3.0 | `onde-witness@350aa5a`, `onde-verify-wasm@aa62575` |
| MANUAL_ACTIONS.md rewrites | DONE | `onde/docs/MANUAL_ACTIONS.md` §5/§6/§8/§9/§12/§17 + LAUNCH.04 §0/§1/§2/§3/§7/§8.2 accuracy sweep | `onde@ee10626, 5e6fbbd, 9d08bad, 10ff760, 794e50b, d05327d, 63c56b9, 0c2305e` |
| push-checklist Stage B closeout section | DONE | `onde/docs/audit/push-checklist.md` — per-repo push order + pre-/post-push verification | `onde@874161e` |
| pre-launch-checklist Stage C/D gates | DONE | `onde/docs/pre-launch-checklist.md` — §6.0 K8s + perf + Pages deploy gates, §12 E&O insurance, §18 split into Stage A/B/operator queues | `onde@98d950e` |
| §11.5 sustained-load soak environment | DONE | `onde/docs/test-plans/soak/{README.md, scenarios/, orchestration/{driver.sh, load-generator.py, failure-injector.sh}, observability/docker-compose.yml + Prometheus + Grafana, expected-metrics/}` — 6 scenarios, configurable rate/payload/duration driver, failure injectors (SIGKILL / disk-fill / net-partition with safety guards), local observability stack with provisioned Soak Overview dashboard, placeholder baseline-24h.yml + thresholds.yml. Operator's first 24h run produces the real baseline. | `onde@00e322a` |
| §11.6 E2E pipeline scenarios | DONE (all 7 PASS as full pipeline exercises) | `onde/docs/test-plans/e2e/{README.md, lib/, scenarios/{01,02,03,04,05,06,07}, results/}` + tests `AggregationRuntimeE2ETest`, `AnchorRuntimeE2ETest`, `MultiPartySigningE2ETest`, `ThreeNodeClusterIntegrationTest#measureCoordinationThroughputAndLatency` + `ONDE_VERIFY_NOW_OVERRIDE` hook. Scenario 07 (LAUNCH.06) wires `ThreeNodeClusterIntegrationTest` into Stage-C cadence (primary failover, DEGRADED, WRITE_BLOCKED, chain integrity, plus the in-JVM coordination throughput baseline). F-E2E-0/1/2 RESOLVED; LAUNCH.06 Item 2 (cluster-wide trust automation) DEFERRED to v0.1.x with explicit framing in `SPEC_DECISIONS.md` D46.4 status note. | `onde@<commits>` |
| LAUNCH.06 replication mTLS bypass fix | DONE | `onde-store/.../internal/replication/MultiBackupReplicationManager` — Builder.sslContext(SslContext) optional field; channelFor() honours it via `NettyChannelBuilder.sslContext(...)` when present, else falls back to `usePlaintext()` with a once-per-process stderr notice. New `MultiBackupReplicationManagerSslContextTest` (3 tests). Closes the security gap where server-side mTLS was wired but replication-client channels opened in plaintext. | `onde-store@9228cc4` |
| LAUNCH.06 in-JVM 3-node coordination baseline | DONE | `onde-store/store-server/src/test/.../ThreeNodeClusterIntegrationTest#measureCoordinationThroughputAndLatency` captures throughput + p50/p95/p99/max latency, writes `target/cluster-coordination-baseline.json`. First-run numbers on workstation: 444.9 eps / p50 1.9ms / p95 4.1ms / p99 5.8ms (10K events all REGIONAL). Full docker harness at `onde-store/benchmarks/` remains v0.1.x deferred — four execution gaps (loadgen source, Store image build, /health endpoint, env-var adapter) documented in `benchmarks/in-jvm-baseline.md`. | `onde-store@d20ef5d` |

**Local-verify status (LAUNCH.04 Phase 2, 2026-05-11):**

| Repo | `mvn -B -ntp verify` | Notes |
|---|---|---|
| `onde-protocol` | BUILD SUCCESS (7.1s) | spotless + checkstyle clean |
| `onde-sdk-java` | BUILD SUCCESS (3.5s) | spotless + checkstyle clean |
| `onde-verify` | BUILD SUCCESS (8.8s) | spotless + checkstyle clean |
| `onde-witness` | BUILD SUCCESS (11.5s, 4 modules) | spotless reformat applied (commit `c404cf4`) |
| `onde-store` | BUILD SUCCESS (10.1s, 1 module) | spotless reformat applied (commit `e8e663c`) |

`mvn -P release help:effective-pom` resolves on all 3 publishers
with `central-publishing-maven-plugin 0.10.0` correctly wired into
the release profile's deploy phase.

---

## What the operator already did (pre-Stage-B)

- **§7.1** Aryamind license-issuance RSA-4096 keypair generated locally.
- **§7.2** Public key handed to assistant for commit to Witness + Store
  resources (2026-05-11).
- **§8.2** Release GPG key generated and present in operator keyring
  (`92A0F90DEC2F81A258D257514E31F70388F04EA8` / key id
  `4E31F70388F04EA8`). Keyserver publication remains pending.

---

## What the operator still owns (Stage B operator queue)

These are infrastructure / account / business actions that Claude
cannot prepare further. Each item is gated by an external system
(GitHub, Cloudflare, Sonatype, SendGrid, GPG keyservers, customer-
facing channels).

### Push (gates Stage C)
- Push the 26 Stage B closeout commits across 7 repos per
  `docs/audit/push-checklist.md` § "Stage B closeout push"
  (`onde-protocol` → `onde-sdk-java` → `onde-verify` →
  `onde-verify-wasm` → `onde-witness` → `onde-store` → `onde` meta).

### Account-side
- Create `aryamind-tech/onde-license-issuer` private repo and push
  the staged tree at `/home/othman/projects/onde-license-issuer/`.
- **Sonatype Central Portal** account (not OSSRH — sunset 2025-06-30)
  for `ma.aryamind.onde` namespace. Sign in at
  `https://central.sonatype.com/` with the existing OSSRH credentials
  if any (Sonatype auto-migrated namespaces); otherwise sign up +
  verify the namespace via DNS-TXT or GitHub-account flow.
- SendGrid account + verified `aryamind.ma` sender domain (§12).
- Cloudflare R2 bucket `aryamind-onde-releases` with object versioning
  + indefinite retention (§8.4).
- Cloudflare account + DNS for `verify.aryamind.ma` (§5) +
  `telemetry.aryamind.ma` (§9) + apex marketing domain (§12).
- Dedicated `aryamind-publisher` GitHub bot account for `GHCR_PAT`
  (§8.5).

### Secret-binding
- `OSSRH_TOKEN_USER` + `OSSRH_TOKEN_PASSWORD` + `GPG_PRIVATE_KEY` +
  `GPG_PASSPHRASE` on the 3 Maven publisher repos (§6).
- `LICENSE_PRIVATE_KEY` + `ONDE_CROSS_REPO_PAT` on
  `onde-license-issuer` (§7).
- `R2_ACCESS_KEY_ID` + `R2_SECRET_ACCESS_KEY` + `R2_ACCOUNT_ID` on
  `onde-witness` + `onde-store` (§8.4).
- `GHCR_PAT` on `onde-witness` + `onde-store` (§8.5).
- `CLOUDFLARE_API_TOKEN` + `CLOUDFLARE_ACCOUNT_ID` on
  `onde-verify-wasm` (§5).
- `SENDGRID_API_KEY` (+ optional `PILOT_INQUIRY_TO` /
  `PILOT_INQUIRY_FROM`) on the Pages project for `site/` (§12).
- `ADMIN_PASSWORD` on the telemetry Worker (§9, via
  `wrangler secret put`).

### Deploy actions (push the green button)
- `gpg --send-keys 4E31F70388F04EA8` to `keys.openpgp.org` and
  `keyserver.ubuntu.com` (§8.2).
- `wrangler deploy` for the telemetry Worker (§9).
- First Cloudflare Pages deploy for `site/` + `onde-verify-wasm/web/`
  (the workflow runs on push to main once the secrets are bound).
- Shred local copy of `license-issuer-private.pem` once the
  `LICENSE_PRIVATE_KEY` secret on `onde-license-issuer` is verified
  working end-to-end (§7 step 4).

### Validation (Stage C — gates Stage E GA)
- §10 K8s integration test plan execution on Rancher Desktop +
  CI green via `kind`.
- §11 JMH microbenchmarks + component + E2E benchmarks on
  representative cloud hardware; `microbench.json` baseline
  committed for the regression CI workflow.
- §11.5 sustained-load soak — minimum scenario 01 (24h baseline) +
  scenario 02 (restart recovery at 128 MiB upper bound) before first
  pilot. Capture `soak/expected-metrics/baseline-24h.yml` from the
  first healthy run.
- §6 RC1 dry-run via `maven-central-deploy.yml` on the 3 publishers
  (`dry_run=true`, then DROP the deployment in the Central Portal UI).

### Customer-facing (Stage D — parallel to Stage C)
- Marketing site Phase 1 launch (after `site/` + `verify-wasm`
  Pages deploys land).
- §13 commercial license agreement legal review.
- §13 E&O insurance procurement.
- §13 first warm-network outreach.

### GA (Stage E — IRREVERSIBLE)
- §6 Maven Central 0.1.0 Publish for `onde-protocol` +
  `onde-sdk-java-core` + `onde-verify` (manual click in Central
  Portal UI after RC1 dry-run + Stage C green).
- §3 cut + push `spec-v3.0` git tag.
- §13 launch announcement (LinkedIn FR + EN, HN Show, Lobste.rs).

### Stage F first pilot
- §7 step 6 first license issuance via `onde-license-issuer` workflow.
- §8 Channel A or Channel B image delivery dry-run with synthetic
  customer.
- §14 TSA per-pilot configuration.

---

## What Claude Code can still do

**Nothing planned.** The audit cycle is closed; the infrastructure
is staged; the next surface of code/config work appears only when:

- A Stage C validation surfaces friction (e.g., K8s manifest needs a
  config tweak; perf benchmark reveals a regression; RC1 dry-run
  fails at the Central Portal validation step).
- A customer pilot surfaces a deployment / runbook / observability
  gap that the playbook didn't anticipate.
- A v0.1.x roadmap item lands (Merkle checkpointing per F-7, telemetry
  heartbeat scheduling per §9 v0.1.x roadmap, etc.).

Until then, Claude's role transitions to **on-demand support during
operator stages** — not executing planned phases.

---

## Closing note

Stage B is **CLOSED** on the Claude-Code-task side. The remaining
items are infrastructure / business work that does not block further
Claude Code phases. Stage C is gated on the operator's account setup
work (Sonatype Central Portal + Cloudflare R2 + Cloudflare Pages +
SendGrid + GHCR bot); once those secrets are bound, the RC1 dry-run
runs end-to-end and the validation phases (K8s + perf) can execute
in parallel with Stage D customer outreach.

---

## LAUNCH.06 closeout addendum (2026-05-12)

- 5 items shipped (replication mTLS, primary-recovery + total-
  cluster-loss runbook, scenario 07, in-JVM 3-node baseline, DR docs
  pack); 2 reframed/deferred (cluster-wide trust automation, full
  docker bench harness). See `multi-node-readiness/SUMMARY.md` for
  the full morning-review artifact and `findings.md` LAUNCH.06
  section for the deferral framing.

## LAUNCH.07 meta-audit closeout addendum (2026-05-12)

Systematic recon across 16 production-readiness dimensions produced
`audit/meta-audit/CATALOG.md` with 56 surfaced gaps; closeout shipped
the operator-recommended subset (~19h budget):

| Phase | Items | Commits |
|---|---|---|
| **P1 (Critical)** | META-INF/LICENSE in 3 Apache 2.0 jars; Store helm StatefulSet+PVC; Witness :9090 retraction | `onde-protocol@4a12086` / `onde-sdk-java@0c64d93` / `onde-verify@b0289b7` / `onde-store@7dfded2` / `onde-witness@61bbe98` / `onde@1a20b27` |
| **P2 (High + leverage)** | MigrationOrchestrator mTLS; compliance-posture + GDPR + data-residency pack; prometheus-rules rewrite; `--producer-id` typo fix | `onde-store@872f50c` / `onde@16d604f` / `onde-store@c246a11` / `onde-store@e7c84b3` / `onde@bbbeac0` |
| **P3 (Defense)** | Witness operations.md; GPG rotation runbook; JVM metrics binders | `onde-witness@eccb4ce` / `onde@253eb68` / `onde-store@b4cf809` |
| **P4 + P5 (Process + Cascade)** | Pre-release doc-vs-code audit checklist; Witness asymmetry framing; findings.md F-MA-* + MANUAL_ACTIONS + pre-launch-checklist + this file + LAUNCH.07-CLOSEOUT-SUMMARY.md | (this commit) |

10 F-MA-* fixes resolved; 2 cross-cutting process commitments
documented (F-MA-PROCESS-1 + F-MA-PROCESS-2); 10 explicit deferrals
to v0.1.x with severity × effort × trigger framing.

Cross-impl harness stays 28/28 three-way agreement. No wire-format
changes. Spec stays v3.0. All commits local; nothing pushed.

Next operator move: read `multi-node-readiness/SUMMARY.md` (LAUNCH.06)
and `meta-audit/LAUNCH.07-CLOSEOUT-SUMMARY.md` (LAUNCH.07). The
catalog's "What's NOT in this catalog" section + the LAUNCH.07
section in `findings.md` ledger the remaining surface honestly.
