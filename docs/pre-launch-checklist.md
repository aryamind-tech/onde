# Onde v0.1.0 — Final Pre-Launch Checklist

**Drafted:** 2026-05-10 (prompt 19, post-audit-cycle overlay applied).
**Last refreshed:** 2026-05-11 (LAUNCH.04 Phase 4 — Stage B closeout + Stage C gates).
**Spec at:** v3.0 (`docs/onde_technical_spec_v3.0.md`; the v3.1.x internal churn was collapsed back to the v3.0 baseline in LAUNCH.01 v2 Phase 0 and never tagged publicly).
**OWP_SPECIFICATION at:** v1.1.2 (no bump through the audit cycle — wire format unchanged).
**Findings inventory closure:** F-1 through F-19 RESOLVED, F-7 deferred per D43.4 (customer-signal-driven).
**Validation gate:** three-way cross-impl harness, 28/28 fixtures, full agreement (Java + Python + WASM).

This is the canonical go/no-go gate the operator works through before
v0.1.0 goes public. Items are TODO checkboxes — the checklist itself is
in scope (and shipped); the actual ticking-off (Maven Central RC1
staging, repo pushes, spec tag cut, customer pilot kickoff) is operator
manual and tracked in `MANUAL_ACTIONS.md` (the final operator-facing
artefact in this MVP wave).

If any box fails, launch is blocked until it's resolved. The strategy
correctness checks (especially the negative checks in §4) are
non-negotiable: a failed Docker Hub absence check, or a commercial
module accidentally on Maven Central, blocks launch absolutely.

---

## Table of contents

1. Validation gate sign-off (post-audit-cycle expansion)
2. F-7 explicit deferral acceptance
3. F-15-PARTIAL acceptance under WASM-as-demo
4. Open layer correctness
5. Commercial layer correctness
6. Distribution correctness — open layer (incl. Maven Central RC1)
7. Distribution correctness — commercial layer (negative checks)
8. Spec tag promotion
9. Push state verification (all 11 repos)
10. onde.io marketing site verification
11. Pilot inquiry pipeline
12. Sales readiness
13. Launch artefacts
14. Operational readiness
15. Strategy artefacts
16. Operator awareness items
17. Deferred items explicit list
18. What's done locally vs. operator action
19. Launch decision

---

## 1. Validation gate sign-off

The validation gate from the original 10.05 was conceptually "Python
cross-impl + spec-code alignment audit." Reality of what shipped is
broader. Each item below is a concrete, verifiable check.

- [ ] Python cross-impl verifier (09.06) reports zero disagreements
      against Java verifier on the 28-fixture corpus
- [ ] WASM verifier (09.02.1, 09.07.2) achieves three-way agreement
      with Java + Python on the same 28 fixtures (no
      `cross_impl_skip = ["wasm"]` declarations remain)
- [ ] Spec/code alignment audit (09.07) closed cleanly with disposition
      documented in `onde/docs/audit/0.1.0-readiness.md`
- [ ] Audit corrigendum landed acknowledging F-14 → F-16 reconnaissance
      discovery (per 09.07.5; recorded in `0.1.0-readiness.md` §
      "Corrigendum (post-09.07.1.1)")
- [ ] All findings RESOLVED in `onde-verify-python/findings.md`
      (F-1 — F-19) **except F-7 which is correctly deferred per D43.4**
      (producer-restart O(N) Merkle replay; customer-signal-driven)
- [ ] F-13 SDK-side closed under D54.7 as no-op + forward kit (09.07.3)
- [ ] F-16 lifecycle event emission wiring closed (09.07.1.1) —
      D47.1c / D47.2c / D47.4c / D47.5c shipped; five previously
      `@Disabled` integration tests re-enabled and green
- [ ] F-17 production time-anchoring emitter closed (09.07.1.2) —
      `DefaultStoreAnchorEmitter` wired into `OndeNodeServer.start(...)`;
      `OndeNodeServerConfig.Builder` defaults `timeAnchoring` to enabled
      with FreeTSA primary + DigiCert fallback at 24h cadence
- [ ] F-18 closed (09.07.1.3) — `PartialAggregationEmitter` SPI shipped
      with `DefaultPartialAggregationEmitter` production wiring;
      D44.8 checkpoint-then-emit + D44.9 replay byte-determinism locked
- [ ] F-19 (Pkcs11 visibility) closed by widening `privateKey()` to
      public (per 02 verification cycle)
- [ ] M2 onde-cli delivery channel locked to D55 three-channel
      architecture (09.07.4) — Maven Central CLI jar +
      `verify-cli` GitHub Releases binary + delivery-package tarball
- [ ] Spec hygiene m1–m5 reconciled (per 09.12 v2 + 09.07)
- [ ] Cross-impl harness CI green: both `cross-impl-harness.yml`
      AND `wasm-conformance.yml` passing on every push to main
- [ ] Broader-codec audit re-run (per 09.07.1.2 Phase 9 +
      09.07.1.3 Phase 6) confirmed no remaining "codec exists but
      never called" instances in `onde-protocol`

---

## 2. F-7 explicit deferral acceptance

Producer-restart Merkle replay is O(N) per active segment. Per D43.4,
this is acceptable for v0.1.0 with the rationale captured below.

- 128 MiB segments + ~1 KiB events ≈ 131K hash operations per restart
- Worst-case ~100 ms restart latency on commodity hardware
- Mitigation (Merkle checkpointing) is customer-signal-driven; ship
  cost is non-zero (incremental persistence layer, additional
  invariants), risk warrant absent at v0.1.0

Sign-off:

- [ ] F-7 disposition reviewed and accepted by operator
- [ ] Customer onboarding playbook (10.04 — see
      `docs/customer-success/witness-pilot-playbook.md` and
      `store-pilot-playbook.md`) discloses F-7 to pilot customers
- [ ] No customer signal received warranting pre-launch mitigation
      (i.e. no pilot has flagged restart latency as a blocker)

---

## 3. F-15-PARTIAL acceptance under WASM-as-demo

Per 09.07.5 reframe and the WASM-as-demo strategic decision documented
in spec §7.3 verifier-roles split:

- WASM verifier ships codec-layer support for D49 (multi-party) +
  D50 (anchors); full RFC 3161 verification is in Java + Python
- Three-way cross-impl agreement preserved on the documented fixture
  corpus (28/28)
- Customer-facing artefacts route evidence-grade verification to the
  Java CLI; the WASM verifier is positioned as a marketing-site demo

Sign-off:

- [ ] §7.3 spec patch landed with verifier-roles framing
      (`docs/onde_technical_spec_v3.0.md` §7.3, recorded under
      `10997bf docs(spec): §7.3 verifier-roles framing`)
- [ ] `onde-verify` README cross-compat section matches verifier-roles
      framing
- [ ] `verify.onde.io` site copy explicitly frames the WASM verifier
      as marketing-site demo, not authoritative (verified in
      `site/verify.html` text)

---

## 4. Open layer correctness

For each open module — `onde-protocol`, `onde-verify`,
`onde-verify-wasm`, `onde-verify-python`, `onde-sdk-java-core`:

- [ ] LICENSE file at repo root contains exact Apache License 2.0 text
- [ ] NOTICE file present with correct copyright
      (`Copyright 2024-2026 Aryamind Tech` or equivalent)
- [ ] Every source file has Apache 2.0 copyright header
- [ ] CI passes on main branch (each repo's primary workflow)
- [ ] README accurately describes module purpose, install method, usage
- [ ] No dependencies with incompatible licenses (verify via OWASP DC
      or `mvn license:aggregate-third-party-report`)
- [ ] No reference to BUSL anywhere in any open repo (BUSL was the
      prior plan; must be fully removed — both in code and docs)
- [ ] No reference to "court-admissible", "legally binding", or
      "blockchain" in any README, javadoc, or marketing copy

---

## 5. Commercial layer correctness

For each commercial module — `onde-witness`, `onde-store`,
`onde-sdk-java-pro`, `onde-sdk-java-pro-spring-boot-starter`,
`onde-cli`, `onde-adapters`, `onde-connect`, `onde-contracts`:

- [ ] Repo is PRIVATE on GitHub (verify via `gh repo view`)
- [ ] LICENSE file contains proprietary commercial terms (per 09.03)
- [ ] Every source file has proprietary copyright header
- [ ] CI passes on main branch (private CI)
- [ ] No accidental public exposure: no public GitHub Pages, no
      public Pages branch, no public artefacts on any release
- [ ] License key validation is functional (Witness, Store fail to
      start without valid key — see
      `docs/customer-success/shared/license-verification.md`)
- [ ] Telemetry is opt-in and disabled by default
- [ ] The new `onde-sdk-java-pro-spring-boot-starter` repo's
      visibility matches the commercial-channel rule
      (PRIVATE, owned by `aryamind-tech`)

---

## 6. Distribution correctness — open layer

### 6.0 Stage C real-environment validation gates

These gates run AFTER the Stage B closeout push lands (§9 above)
and BEFORE the §6.1 RC1 staging. They prove that the staged
infrastructure works under real load against real systems, not
just locally + in CI.

K8s integration plan (test plan ships at
`onde-witness/docs/test-plans/k8s-rancher/`):

- [ ] K8s integration test plan executed locally on Rancher Desktop
      (the prompt 14 / 10.06 90-minute target) and captured
      expected-output fixtures match real outputs
- [ ] CI workflow `onde-witness/.github/workflows/k8s-integration.yml`
      triggered once and green via `kind`
- [ ] `WITNESS_LICENSE_JWT_CI` secret bound to a long-lived CI test
      pilot JWT (issued via `onde-license-issuer`)

Performance baselines (benchmarks ship at
`onde-protocol/src/jmh/java/`, `onde-witness/benchmarks/`,
`onde-store/benchmarks/`):

- [ ] JMH microbenchmarks run on a reproducible cloud instance;
      `microbench.json` committed at
      `onde-protocol/benchmarks/baseline/microbench.json` for the
      regression CI workflow to consume
- [ ] Component benchmarks run on representative hardware; real
      numbers replace the indicative placeholders in
      `onde/docs/performance.md`
- [ ] E2E pipeline benchmark (Kafka + Witness + Verify Job) run at
      least once; `onde-witness/benchmarks/e2e/` outputs captured

Sustained-load soak (plan + orchestration at
`onde/docs/test-plans/soak/`). **Pre-pilot acceptance bar:**

- [ ] **Scenario 01** — 24h baseline sustained load on a dedicated
      host. Capture `soak/expected-metrics/baseline-24h.yml` and
      commit. Heap / FD / disk-growth trend lines stay within the
      acceptance bars in `soak/scenarios/01-baseline-24h.md`.
- [ ] **Scenario 02** — restart recovery at 128 MiB segment upper
      bound. 10-iteration p50 ≤ 100 ms, p99 ≤ 200 ms. Validates the
      F-7 deferral premise (D43.4).

E2E pipeline scenarios (plan + harness at
`onde/docs/test-plans/e2e/`). **Re-run before every pre-GA pass:**

- [ ] **E2E-01** — single-producer happy path (1000 events, 1 `.owp`,
      verify CLI VERIFIED)
- [ ] **E2E-02** — Store-side multi-anchor (`AnchorRuntimeE2ETest`:
      3s wall-clock cadence, MockTsaServer, ≥3 anchors emitted +
      decoded + chain-integrity validated)
- [ ] **E2E-03** — aggregation runtime (4 `AggregationPartialEmissionTest`
      methods pass; F-18 closure validated)
- [ ] **E2E-04** — restart and replay (1000 events across SIGKILL,
      10 `.owp` files, zero duplicates, zero gaps; F-7 deferral
      validated at pipeline level)
- [ ] **E2E-07** — multi-node cluster coordination
      (`ThreeNodeClusterIntegrationTest` 9 methods: primary
      failover via etcd CAS, DEGRADED, WRITE_BLOCKED, chain
      integrity, LAUNCH.06 Item 7 in-JVM throughput baseline)
- [ ] **E2E-05** — multi-party signing (`MultiPartySigningE2ETest`:
      100 REQUIRED_ALL events × 3 signers, every signature verifies
      with chain integrity walked end-to-end)
- [ ] **E2E-06** — long-archive forensic replay (immediate +
      clock-drift +6mo + cold-storage; identical `Result: VERIFIED`
      across the three replay conditions)
- [ ] Aggregate summary at `docs/test-plans/e2e/results/e2e-run-*.md`
      committed for the pre-GA run.

**Pre-first-paid-customer (recommended):**

- [ ] Scenario 01 extended to 72h.
- [ ] Scenario 03 — disk pressure 80% / 90% / 95% checkpoints.
- [ ] Scenario 04 — TSA anchor cadence across 72h, with FreeTSA →
      DigiCert failover exercised.
- [ ] Scenario 05 — segment rotation under sustained load (overlaps
      with 01).

Customer-facing demo surface:

- [ ] `verify.aryamind.ma` (or `verify.onde.io`) Cloudflare Pages
      site is deployed and the WASM verifier works end-to-end
      against the bundled sample-payments .owp fixtures
- [ ] `no-network.test.js` deploy gate green on the first real
      deploy run (verifies zero cross-origin requests; D-WASM trust
      assertion)

---

### 6.1 Maven Central RC1 staging

> **Operator action — see `MANUAL_ACTIONS.md`.** The RC1 staging
> dry-run defined in 07.01 has not been executed; per user constraints
> the Sonatype workflow is operator-manual.

- [ ] `io.onde:onde-protocol:0.1.0-RC1` staged at Sonatype OSSRH
      (07.01 dry-run completed)
- [ ] `io.onde:onde-verify:0.1.0-RC1` staged
- [ ] `io.onde:onde-sdk-java-core:0.1.0-RC1` staged
- [ ] `io.onde:onde-verify-cli:0.1.0-RC1` staged (per D55 channel A)
- [ ] RC1 staging dropped successfully (proves the CI workflow
      without committing a permanent version number)
- [ ] All RC1 artefacts have valid GPG signatures (verify via
      `gpg --verify <artefact>.asc`)
- [ ] All RC1 artefacts have source jar + javadoc jar
- [ ] Sonatype credentials scoped to release-only (no admin) and
      stored in a password manager, not the repo
- [ ] **LAUNCH.07 Gap 13.1**: Each Apache 2.0 module jar contains
      `META-INF/LICENSE` + `META-INF/NOTICE`. Verify with
      `unzip -l target/*.jar | grep -iE "META-INF/(LICENSE|NOTICE)"`.
      Regression-blocked by `MetaInfLicenseTest` per repo; CI signal
      confirms.
- [ ] **LAUNCH.07 Gap 5.1**: `onde/docs/release/gpg-rotation.md` is
      present and the operator has reviewed §5 rotation cadence
      reminders (calendar entries set at 365 / 335 / 395 days from
      key issuance).
- [ ] **LAUNCH.07 Pattern 3 (pre-release doc-vs-code audit)**: Run
      `onde/docs/release/pre-release-checklist.md` §1 grep checks
      against the release-candidate binary. Each step's grep must
      produce zero unresolved drifts. Particular attention to:
      - `--<flag>` references against `<binary> --help` output
      - `:9090` / `/healthz` / `/metrics` claims against actual
        HTTP listeners
      - helm `.Values.X.Y` references against template consumers
      - prometheus-rules `onde_<metric>_<name>` against the
        implemented list in metrics.md

### 6.2 Maven Central GA (post-RC1)

> **Operator action — see `MANUAL_ACTIONS.md`.** GA happens after RC1
> shake-out and after this checklist has been worked through end to
> end with no blocker.

- [ ] `io.onde:onde-protocol:0.1.0` resolvable from Maven Central
- [ ] `io.onde:onde-verify:0.1.0` resolvable from Maven Central
- [ ] `io.onde:onde-sdk-java-core:0.1.0` resolvable from Maven Central
- [ ] `io.onde:onde-verify-cli:0.1.0` resolvable from Maven Central
- [ ] All GA artefacts have valid GPG signatures
- [ ] All GA artefacts have source jar + javadoc jar

### 6.3 Other open-layer distribution

- [ ] `verify.onde.io` is live and the WASM verifier works in Chrome,
      Firefox, Safari (current versions) on desktop and mobile
      (operator-tested per 07.03)
- [ ] `verify-cli` binary attached to a GitHub Release for direct
      download (per D55 channel B)
- [ ] Public GitHub repos for open modules visible and well-formed
      (`onde-protocol`, `onde-verify`, `onde-verify-wasm`,
      `onde-verify-python`, `onde-sdk-java`)
- [ ] **NO Docker Hub repository for any open module.** Open modules
      are libraries and CLIs, distributed via Maven Central + GitHub
      Releases only. (This is a *negative* check; absence is the
      goal.)

---

## 7. Distribution correctness — commercial layer

These are the critical negative checks. **Every box must be a verified
"absent."** A single false-positive here is a launch-blocker.

- [ ] **NO public Docker Hub repository named
      `aryamind/onde-witness`**
- [ ] **NO public Docker Hub repository named `aryamind/onde-store`**
- [ ] **NO public Docker Hub repository named
      `aryamind/onde-sdk-java-pro`**
- [ ] **NO public Docker Hub repository named `aryamind/onde-cli`**
- [ ] **NO public Docker Hub repository for ANY commercial module
      under any namespace** (search Docker Hub by both `aryamind`
      and `onde` prefixes)
- [ ] **NO commercial module published to Maven Central** (search
      `https://central.sonatype.com/` for `io.onde:onde-witness`,
      `io.onde:onde-store`, `io.onde:onde-sdk-java-pro`,
      `io.onde:onde-cli`)
- [ ] **NO public GitHub repo for any commercial module** (verify
      via `gh repo view aryamind-tech/<module>` returns private)
- [ ] **NO BUSL references anywhere** (was prior plan; should be
      fully removed)

Affirmative commercial-channel checks:

- [ ] `onde-witness` deliverable via Channel A (private container
      registry) AND Channel B (signed tar archive — see
      `docs/customer-success/shared/cli-delivery-channels.md`)
- [ ] `onde-store` deliverable via Channel A and Channel B (08.01)
- [ ] `onde-cli` distribution channels documented per D55 + the
      delivery-package `cli/README.md` template (07.04)
- [ ] License key validation works (Witness, Store fail to start
      without valid key — verified via 07.02 dry-run)
- [ ] Default time-anchoring TSA is FreeTSA + DigiCert fallback with
      operator-facing startup notice (per F-17 / D50.10)
- [ ] PGP signing key for Channel B fingerprint published in
      `SIGNING_KEY.txt` template at root of delivery package (per
      09.07.4 D55.2; placeholder
      `{ARYAMIND_SIGNING_KEY_FINGERPRINT}` resolved at packaging time)

---

## 8. Spec tag promotion

> **Operator action — see `MANUAL_ACTIONS.md` §3.** No spec tag has
> been cut. The operator promotes `spec-v3.0` AFTER this checklist
> signs off and the RC1 dry-run completes.

- [ ] `spec-v3.0` git tag created in `onde` meta-repo
- [ ] Tag points at HEAD of main, no uncommitted changes
- [ ] Spec body version, Appendix D changelog, and `pom.xml`
      metadata across publishing modules are consistent
- [ ] Tag pushed to remote (`git push origin spec-v3.0`)
- [ ] OWP_SPECIFICATION at v1.1.2 — no companion tag needed (the
      OWP version is embedded in spec Appendix and tracked alongside
      the main tag)

---

## 9. Push state verification

> **Operator action — see `MANUAL_ACTIONS.md` and the canonical
> push sequence at `onde/docs/audit/push-checklist.md` (already
> shipped by 09.07.5 Phase 6).**

The push-checklist documents the dependency order, per-repo
`git push` invocation, post-push CI green-wait, and a per-section
breakdown for the Tier 1 audit-closure push (already complete) +
Tier 2 Stage B closeout push.

Current local state (verified 2026-05-11 post-LAUNCH.04 — operator
should re-run `git log @{upstream}..HEAD --oneline` before pushing
to confirm):

| Repo | Local commits ahead of remote |
|------|-------------------------------|
| `onde` (meta) | 9 |
| `onde-witness` | 5 |
| `onde-store` | 4 |
| `onde-protocol` | 2 |
| `onde-sdk-java` | 2 |
| `onde-verify` | 2 |
| `onde-verify-wasm` | 2 |
| `onde-cli` | 0 |
| `onde-sdk-java-pro` | 0 |
| `onde-sdk-java-pro-spring-boot-starter` | 0 |
| `onde-verify-python` | 0 |

**Total: 26 commits across 7 repos** — all Stage B closeout work
(LAUNCH.02 + 03 + 04). The audit-closure wave from the original
batch has already been pushed in earlier sessions.

Push state sign-off:

- [ ] Walk `onde/docs/audit/push-checklist.md` "Stage B closeout
      push" section end-to-end in dependency order (protocol →
      sdk-java → verify → verify-wasm → witness → store → onde meta)
- [ ] All 7 repos push cleanly; `git status -sb` reports no
      `[ahead N]` on any
- [ ] CI green on every repo's primary workflow after each push
      (`gh run list --limit 1 --json conclusion`)
- [ ] No new red runs on the sibling repos that depend on the
      pushed ones (`onde-cli`, `onde-sdk-java-pro`,
      `onde-sdk-java-pro-spring-boot-starter`, `onde-verify-python`)
- [ ] Cross-impl conformance workflows still green:
      `onde-verify-python/.github/workflows/cross-impl-harness.yml`
      AND `onde-verify-wasm/.github/workflows/wasm-conformance.yml`
- [ ] `onde-sdk-java-pro-spring-boot-starter` remains private at
      `https://github.com/aryamind-tech/onde-sdk-java-pro-spring-boot-starter`

---

## 10. onde.io marketing site verification

Per 10.01 (marketing site source shipped in `site/`):

- [ ] Hero question / surface positioning matches locked language
      (anti-fraud, evidence-infrastructure framing — verified in
      `site/index.html`)
- [ ] Dual pitch surfaces both Witness wedge AND Store wedge
      (per 10.04 / 10.01 dual-pitch architecture)
- [ ] `verify.onde.io` subdomain has explicit verifier-roles framing
      (Java authoritative / Python reference / WASM marketing-site
      demo per spec §7.3)
- [ ] No "court-admissible" / "blockchain" / overreaching claims
      anywhere on the site
- [ ] Spec linked at the tagged version (`spec-v3.1.6`), not "main"
      or "current" — operator updates the link AFTER the tag is cut
- [ ] Demo video recorded and embedded on home page
- [ ] Press kit available at `onde.io/press` (verified in
      `site/press.html`)
- [ ] Contact form (`site/contact.html`) routes to a real
      `pilots@onde.io` mailbox

---

## 11. Pilot inquiry pipeline

- [ ] Contact form working end-to-end (test with the operator's
      personal email — recommend
      `chahbouneothman@gmail.com` as the smoke-test address)
- [ ] Inquiry routing distinguishes Witness pilot inquiries from
      Store pilot inquiries (different sales conversations per
      10.04 dual-pitch playbooks)
- [ ] First-customer onboarding playbook (10.04) ready to execute
      for both pitch paths:
  - `docs/customer-success/witness-pilot-playbook.md`
  - `docs/customer-success/store-pilot-playbook.md`
- [ ] Pilot SOW template ready
      (`docs/customer-success/templates/acceptance-document.md`,
      `kickoff-agenda.md`, etc.)
- [ ] Discovery email template ready
      (`docs/customer-success/templates/discovery-email.md`)

---

## 12. Sales readiness (Stage D)

- [ ] `onde.io` (or `aryamind.ma/onde`) marketing site live and
      rendering correctly
- [ ] `verify.aryamind.ma` (or `verify.onde.io`) embedded on home page
- [ ] Demo video recorded and embedded
- [ ] Pilot inquiry form submits to a real address and works
      end-to-end — the form action is wired to
      `site/functions/pilot-inquiry.js` (Cloudflare Pages Function +
      SendGrid). Smoke-test by submitting via the deployed form and
      confirming a forwarded email lands at `pilots@aryamind.ma`.
- [ ] Othman is monitoring `pilots@aryamind.ma` with 24-hour
      response SLA documented
- [ ] Pilot SOW template ready (per 10.04 onboarding playbook)
- [ ] Commercial license agreement template legal-reviewed
      (Moroccan / EU commercial lawyer; see MANUAL_ACTIONS §13).
      Required for first paid signature.
- [ ] **E&O (errors and omissions) insurance bound** — €200-500/yr
      for solo consultant scale; required by most enterprise
      procurement teams. Operator can launch Phase 1 without it,
      but Phase 2 commercial conversion needs it in place.
- [ ] Pricing positioned correctly on the marketing site:
  - Witness pilot: €15-30K
  - Store enterprise: €100K+/year
  (per locked strategy STRATEGY_DECISIONS.md)

---

## 13. Launch artefacts

- [ ] Release blog post drafted and reviewed (English)
- [ ] Distribution channels identified with submission times
      planned (HN Show, IndieHackers, /r/programming, Lobsters,
      tech-stack-specific subreddits)
- [ ] LinkedIn post drafted (English + French versions)
- [ ] Press kit available at `onde.io/press`
- [ ] First 5–15 warm-network outreach targets identified by name
      (Cegedim, Orange, CGI alumni, etc.)
- [ ] Outreach message templates ready in French and English
      (per 10.04 discovery-email template)

---

## 14. Operational readiness

- [ ] On-call procedure documented (Othman is on-call for any
      production customer issue during pilot phase)
- [ ] Backup procedures tested for both Witness (config + state)
      and Store (full data backup — see 08.03 Store operations
      runbook in `onde-store/docs/operations/`)
- [ ] License-key issuance procedure tested end-to-end
      (synthetic customer; see
      `docs/customer-success/shared/license-verification.md`)
- [ ] Image-delivery procedure (Channel A + Channel B from 07.02)
      tested end-to-end with a synthetic customer
- [ ] Monitoring infrastructure for telemetry endpoint
      (`telemetry.onde.io`) is live and ingesting (or
      explicitly deferred — telemetry is opt-in and absent at
      first pilot is acceptable)
- [ ] Store observability dashboards (08.04) deployed in the
      operator's monitoring stack — Grafana JSON exports shipped
      under `onde-store/docs/observability/`

---

## 15. Strategy artefacts

- [ ] `STRATEGY_DECISIONS.md` is current and reflects the
      actually-shipped configuration (S1 — S22)
- [ ] `SPEC_DECISIONS.md` reflects the locked architecture and
      licensing (D1 — D55, including F-16 / F-17 / F-18 closures
      D47.1c–D47.5c, D50.7–D50.13, D44.8 + D44.9, D54.7–D54.9,
      D55)
- [ ] Spec v3.1.6 reflects the locked architecture and licensing
      (per 09.04 outline + the post-09.04 audit-cycle bumps)
- [ ] CHANGES.md (in mvp-prompts) is current

---

## 16. Operator awareness items

These are intentional first-startup behaviours that the operator
should expect (NOT launch regressions). The customer onboarding
playbook (10.04) accommodates both messages.

- [ ] First-startup operators see TSA bundled-defaults notice
      (per F-17 / D50.10) — fires on bundled defaults, silent
      under customer-configured TSAs
- [ ] First-startup operators see plaintext-gRPC warning if
      `tlsEnabled=false` (per D46.8 — throws unless explicitly
      acknowledged via the documented escape hatch)
- [ ] Both warning paths are documented in the customer onboarding
      playbook so pilot customers see them as expected, not as
      bugs

---

## 17. Deferred items explicit list

Items deferred to v0.1.x or later (NOT launch blockers, but the
operator should be aware and the public docs should disclose
correctly):

- **F-7** — producer-restart Merkle replay (per D43.4;
  customer-signal-driven mitigation)
- **F-15-PARTIAL deeper in-browser RFC 3161 verification** — per
  WASM-as-demo decision; not a gap, operator-awareness item
- **`onde-sdk-java-pro` Spring starter v0.1.1 enhancements** —
  expanded auto-configuration, observability hooks, Spring Boot
  3.2 / 3.3 matrix verification
- **Multi-region replication** — out of MVP scope; spec §13
  deferred-features queue
- **Onde Connect** — post-MVP per spec §13.1
- **Onde Contracts** — post-MVP per spec §13.2
- **Postgres CDC adapter** — post-MVP per spec §13.3
- **Spec §13.4 — §13.13 entries** — variously deferred with
  documented trigger; placeholder repos exist where applicable
  (`onde-connect/`, `onde-contracts/`)

---

## 18. What's done locally vs. what needs operator action

This section is the honest launch picture as of the prompt 19
draft date (2026-05-10). It separates "code-and-docs work that
is complete in local commits" from "operator-manual actions that
have NOT happened and require live system access."

### 18.1 Done locally (committed but not yet pushed)

**Stage A — original audit-closure batch (already pushed):**

- All audit closures (F-1 — F-19, except F-7 deferred)
- Spec at v3.0 with full Appendix D changelog
- OWP_SPECIFICATION at v1.1.2 (no bump needed)
- Three-way cross-impl harness 28/28 fixtures
- Spring Boot starter F-16 closures (`OndeRuntimeShutdownLifecycle`,
  five `@Disabled` tests re-enabled)
- F-17 production wiring (`DefaultStoreAnchorEmitter`,
  `HttpStoreTsaClient`, `MockTsaServer` test scaffolding)
- F-18 closure (`PartialAggregationEmitter` SPI +
  `DefaultPartialAggregationEmitter`)
- F-19 closure (`Pkcs11EventSigner.privateKey()` widened to public)
- D55 onde-cli three-channel delivery architecture (07.04)
- 10.01 marketing site source under `site/`
- 10.02 reference architecture under `docs/architectures/`
- 10.03 customer-facing performance reference under
  `docs/performance.md`
- 10.04 dual-pitch onboarding playbooks under
  `docs/customer-success/`
- 10.06 K8s integration test plan
- 08.01 — 08.05 Store private delivery, deployment, operations,
  observability, internal package
- 07.02 — 07.06 Witness private delivery, verify.aryamind.ma
  deployment, customer-facing docs, Witness config reference,
  SDK split verification

**Stage B closeout — committed but NOT yet pushed (26 commits,
7 repos, see push-checklist.md):**

- License issuer CLI env-var mode + GitHub Actions workflow
  staged at `/home/othman/projects/onde-license-issuer/`
- Production license public key (RSA-4096, SHA-256
  `445ebe2e11ae2c4f148ea1c88f8fc44850c03841657e79f1c5373e57665ed27a`)
  committed byte-for-byte into both witness-server and store-server
  resources; `bundledPublicKeyParsesCleanly()` smoke test wired
- Keyless cosign (`cosign sign-blob --yes`) via Sigstore/Fulcio in
  both `build-witness.yml` + `build-store.yml`
- R2 release-storage upload step (`push_to_r2` opt-in, S3-compatible
  endpoint, default false) in both build workflows
- GHCR push target switched from `aryamind-private` → `aryamind-tech`
  org with packages-default-private; per-customer Collaborator
  access pattern documented
- Telemetry receiver Cloudflare Worker + D1 schema + basic-auth
  admin dashboard at `onde/tools/telemetry-receiver/`
- Pilot inquiry Cloudflare Pages Function at
  `onde/site/functions/pilot-inquiry.js` (SendGrid forwarder,
  honeypot defense)
- No-network deploy gate (Playwright + Chromium request interception)
  at `onde-verify-wasm/tests/web/no-network.test.js`, wired into
  `deploy-verify-site.yml`
- Maven Central deploy workflow_dispatch (`maven-central-deploy.yml`)
  in all 3 publishers, alongside the existing tag-triggered
  `release.yml`
- Sonatype Central Portal migration (LAUNCH.04) — OSSRH was
  sunset 2025-06-30; pom + workflows now use
  `central-publishing-maven-plugin 0.10.0` with
  `server-id: central` and the `OSSRH_TOKEN_USER` /
  `OSSRH_TOKEN_PASSWORD` secret names
- Stage B completion ledger at
  `onde/docs/audit/stage-b-completion.md`
- Push checklist (`docs/audit/push-checklist.md`) extended with a
  Stage B closeout section

### 18.2 Operator action — NOT yet executed

The following are the launch-critical operator-manual steps. See
`MANUAL_ACTIONS.md` for the checklist of how to execute each one;
each entry below cross-references the section there.

**Push + account-creation prerequisites (gate everything else):**

| Action | MANUAL_ACTIONS.md section |
|--------|---------------------------|
| Push 7 repos with Stage B closeout commits per `push-checklist.md` | §2 + `push-checklist.md` Stage B closeout |
| Create `aryamind-tech/onde-license-issuer` private repo + push staged tree | §7 step 2 |
| Bind `LICENSE_PRIVATE_KEY` + `ONDE_CROSS_REPO_PAT` on `onde-license-issuer` | §7 step 2 |
| Cloudflare account + R2 bucket `aryamind-onde-releases` + R2_* secrets on witness/store | §8.4 |
| Cloudflare account + Pages projects for `site/` and `onde-verify-wasm/web/` | §5 + §12 |
| Bind `CLOUDFLARE_API_TOKEN` + `CLOUDFLARE_ACCOUNT_ID` on `onde-verify-wasm` | §5 |
| Bind `SENDGRID_API_KEY` on the `site/` Pages project + verify aryamind.ma sender domain | §12 |
| Bind `GHCR_PAT` (aryamind-publisher bot) on witness/store | §8.5 |
| Sonatype Central Portal account + namespace verification | §6 step 1 |
| Bind `OSSRH_TOKEN_USER` + `OSSRH_TOKEN_PASSWORD` + GPG secrets on 3 publishers | §6 step 3 |
| `gpg --send-keys 4E31F70388F04EA8` to keys.openpgp.org + keyserver.ubuntu.com | §8.2 |
| `wrangler deploy` of telemetry receiver + `ADMIN_PASSWORD` secret | §9 |
| Add favicon.ico + verified sample-payments .owp fixtures to verify-wasm/web | §5 step 5 |
| Shred local copy of license-issuer-private.pem | §7 step 4 |

**Stage C validation (gates Stage E GA):**

| Action | MANUAL_ACTIONS.md section |
|--------|---------------------------|
| K8s integration test plan executed on Rancher Desktop | §10 |
| K8s CI workflow green via `kind` | §10 |
| JMH microbenchmarks run + `microbench.json` baseline committed | §11 |
| Component + E2E benchmarks run + real numbers in `docs/performance.md` | §11 |
| Soak scenario 01 (24h baseline) + baseline-24h.yml committed | §11.5 |
| Soak scenario 02 (restart recovery at 128 MiB upper bound) — F-7 deferral validation | §11.5 |
| E2E scenarios 01-06 all green; aggregate summary committed | §11.6 |
| Sonatype Central Portal RC1 staging dry-run + DROP for 3 publishers | §6 step 4 |
| First Cloudflare Pages deploy of `site/` and `onde-verify-wasm/web/` lands green | §5 + §12 |

**Stage D customer-facing readiness (parallel to Stage C):**

| Action | MANUAL_ACTIONS.md section |
|--------|---------------------------|
| Commercial license agreement template legal-reviewed | §13 + §12 |
| E&O insurance bound | §13 + §12 |
| Demo video recorded + embedded on marketing site | §12 |
| First 5–15 warm-network outreach targets identified | §13 |
| Outreach message templates ready (FR + EN) | §13 (10.04 template) |

**Stage E GA (IRREVERSIBLE — after Stage C green):**

| Action | MANUAL_ACTIONS.md section |
|--------|---------------------------|
| Sonatype Central Portal GA Publish for `onde-protocol` + `onde-sdk-java-core` + `onde-verify` | §6 step 5 |
| Cut `spec-v3.0` git tag and push | §3 |
| Press kit publication on marketing site `/press` | §12 |
| LinkedIn launch posts (FR + EN) | §13 |
| Hacker News / Lobste.rs / relevant subreddit submissions | §13 |

**Stage F first pilot:**

| Action | MANUAL_ACTIONS.md section |
|--------|---------------------------|
| License key issuance for first pilot (run `onde-license-issuer` workflow) | §7 step 6 |
| Channel A or Channel B image delivery dry-run with synthetic customer | §8 |
| First pilot kickoff (discovery → SoW → deployment per playbook) | §13 |
| TSA per-pilot configuration | §14 |

---

## 19. Launch decision

If every box above is checked and every operator-manual action
has been executed per `MANUAL_ACTIONS.md`, **launch is approved**.

If any box fails, **launch is delayed until it's resolved**. There
is no "ship anyway" path — the strategy correctness checks
(especially section 7) are non-negotiable.

A failed check on Docker Hub presence (e.g., a public repo
accidentally exists for a commercial module) is the most critical
failure mode and must be remediated before any public announcement.

### Acceptance criteria

- All boxes in §§1 — 17 checked
- §18.2 operator-manual actions all executed per MANUAL_ACTIONS.md
- Strategy compliance verified by an independent re-read of
  STRATEGY_DECISIONS.md
- Launch goes live only after sign-off recorded in this file
  (operator initials + date next to the launch decision line)

### Out of scope for this checklist

- Post-launch growth tracking (separate workstream)
- Sales outreach execution (begins immediately after launch,
  separate workstream — templates ready per 10.04)
- Performance benchmarks beyond what 10.03 produced
- v0.1.1 planning (spec §13 deferred-features queue is the
  starting point for the post-launch backlog)

---

## Cross-references

- `onde/docs/audit/0.1.0-readiness.md` — alignment audit closure
  (do not duplicate here; this file links to it)
- `onde/docs/audit/push-checklist.md` — canonical 11-repo push
  sequence (do not duplicate here; this file links to it)
- `onde/docs/audit/spec-to-code.md` + `code-to-spec.md` — full
  alignment-audit traversal tables
- `onde/docs/SPEC_DECISIONS.md` — D1 — D55 with full F-16 / F-17 /
  F-18 closure detail
- `onde/docs/STRATEGY_DECISIONS.md` — S1 — S22 with the locked
  licensing and distribution strategy
- `onde-verify-python/findings.md` — F-1 — F-19 status table with
  per-finding closure detail
- `onde/docs/customer-success/witness-pilot-playbook.md` +
  `store-pilot-playbook.md` — dual-pitch onboarding playbooks
- `onde/MANUAL_ACTIONS.md` — operator-manual launch actions (final
  artefact in this MVP wave; ships after this checklist)

---

**Launch decision recorded:** _________________ (operator initials,
date, go / no-go)
