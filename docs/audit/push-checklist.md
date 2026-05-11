# Push Checklist — v0.1.0 Pre-Launch

All audit-closure work is in local-only commits per the operator override
during the audit closure phase (prompts 09.07.1 → 09.07.5 plus 09.07.1.1).
This checklist documents the canonical push sequence the operator runs when
ready to publish.

**Drafted:** 2026-05-10 (prompt 09.07.5 Phase 6).
**Pre-condition:** F-16 closure (prompt 09.07.1.1) has landed locally; all
previous audit-closure commits are present in their respective repos but not
yet pushed.

---

## Pre-push verification

Before pushing anything, confirm each of these holds:

- [ ] All audit closures landed locally:
  - F-13 (09.07.3) — SDK-side resilience as no-op + forward kit
  - F-14 (09.07.1) — Spring Boot integration test scaffolding
  - F-15 (09.07.2) + F-15-PARTIAL reframe (09.07.5) — WASM verifier scope
  - F-16 (09.07.1.1) — lifecycle event emission wiring
  - M2 (09.07.4) — onde-cli delivery channel docs
  - Spec hygiene m1-m5 (09.07) — closed inline during the audit
- [ ] `onde-verify-python/findings.md` has zero OPEN findings other than:
  - F-7 (correctly deferred per D43.4 — producer-restart O(N) Merkle replay,
    customer-signal-driven)
  - F-18 (deferred follow-up — `AggregationPartialCodec` has no production
    caller; same anti-pattern as F-17, surfaced post-09.07.1.2 broader-codec
    re-audit)
  - (F-17 RESOLVED 2026-05-10 via 09.07.1.2 — production wire-up of the
    Store-side anchor scheduler shipped under D50.7-D50.12)
- [ ] All test suites green locally on each repo (`mvn verify` / `cargo test`
      / `pytest` as applicable per repo)
- [ ] No `@Disabled` test annotations remaining post-F-16 closure
- [ ] Cross-impl harness 28/28 three-way agreement
      (`python3 onde-verify-python/tools/run_cross_impl.py`)
- [ ] Spec at v3.0 (filename `docs/onde_technical_spec_v3.0.md`; document
      version header reads v3.0; post-v3.0 architectural additions absorbed
      in place with chronological decision history in Appendix D)
- [ ] OWP_SPECIFICATION at v1.1.2 (no bump — D50.7-D50.12 are internal
      wiring; OWP wire format unchanged)

---

## Repository push order

The push order matters because some repos publish artefacts that downstream
repos consume during CI. Push in this dependency order:

1. **`onde-protocol`** — protocol primitives, no upstream Onde deps
2. **`onde-verify`** — depends on onde-protocol
3. **`onde-verify-python`** — depends on conceptual spec only
4. **`onde-verify-wasm`** — depends on conceptual spec only
5. **`onde-sdk-java`** — depends on onde-protocol
6. **`onde-store`** — depends on onde-protocol + onde-sdk-java
7. **`onde-sdk-java-pro`** — depends on onde-sdk-java + onde-store
8. **`onde-sdk-java-pro-spring-boot-starter`** — **NEW REPO**, requires
   `gh repo create` step before first push (see below)
9. **`onde-witness`** — depends on onde-protocol + onde-sdk-java
10. **`onde-cli`** — depends on multiple
11. **`onde`** (meta-repo) — references all the above; push last

---

## New repository creation step

`onde-sdk-java-pro-spring-boot-starter` does not yet exist on GitHub. Create
it before its first push:

```bash
cd /home/othman/projects/onde-sdk-java-pro-spring-boot-starter

# Confirm no remote configured yet
git remote -v

# Create the GitHub repo (PRIVATE — matches onde-sdk-java-pro visibility per
# §10.3 commercial-channel rule). Source the local working tree as origin.
gh repo create aryamind-tech/onde-sdk-java-pro-spring-boot-starter \
    --private \
    --description "Spring Boot 3.x auto-configuration for the Onde annotation runtime" \
    --source=. \
    --remote=origin

# First push includes all 09.11.0a closure commits + 09.07.1 + 09.07.1.1
# additions (lifecycle integration tests + DisposableBean shutdown wiring).
git push -u origin main
```

---

## Standard push for existing repos

For each existing repo (positions 1-7, 9-11 in the order above):

```bash
cd /home/othman/projects/<repo-name>

# Confirm clean working tree
git status

# Confirm we're on main and up to date with remote (do NOT pull — local has
# the closure commits)
git checkout main
git fetch origin

# Verify the commits about to push (sanity check)
git log @{upstream}.. --oneline

# Push
git push origin main

# Verify CI green on GitHub before proceeding to next repo
gh run list --limit 1
```

Wait for the most recent CI run on each repo to go green before moving on to
the next one. If any push triggers a CI failure, stop and triage before
pushing the dependent repos.

---

## Post-push verification

After all 11 pushes complete:

- [ ] All 11 repos show clean push to `main`
- [ ] CI green on every repo (each repo's primary workflow passes)
- [ ] Cross-impl conformance workflows green on the meta-conformance level:
  - `onde-verify-python/.github/workflows/cross-impl-harness.yml`
  - `onde-verify-wasm/.github/workflows/wasm-conformance.yml`
- [ ] No GitHub Actions failures on any repo
- [ ] `onde-sdk-java-pro-spring-boot-starter` is visible at
      `https://github.com/aryamind-tech/onde-sdk-java-pro-spring-boot-starter`
      with the correct private visibility

---

## Stage B closeout push (LAUNCH.02 + LAUNCH.03 + LAUNCH.04)

A second wave of local-only commits landed after the original audit
closure. These are the Stage B infrastructure pieces (license issuance,
container signing, R2 release storage, telemetry receiver scaffold,
marketing form backend) plus the LAUNCH.04 Sonatype Central Portal
migration. They are queued behind the audit-closure push above.

**Pre-push verification — Stage B closeout** (run on 2026-05-11):

- [x] All 7 repos compile + tests pass:
  - `onde-protocol` — `mvn -B -ntp verify` BUILD SUCCESS
  - `onde-sdk-java` — `mvn -B -ntp verify` BUILD SUCCESS
  - `onde-verify` — `mvn -B -ntp verify` BUILD SUCCESS
  - `onde-witness` — `mvn -B -ntp verify` BUILD SUCCESS (4 modules)
  - `onde-store` — `mvn -B -ntp verify` BUILD SUCCESS (1 module, ~5 min)
- [x] `mvn -P release help:effective-pom` resolves on the 3 publishers
  (central-publishing-maven-plugin v0.10.0 wires correctly into the
  release profile's deploy phase)
- [x] No uncommitted changes anywhere except `onde-license-issuer/`
  (sibling staging tree — not yet a git repo, operator initialises it)

**Push order (Stage B closeout):**

Same dependency order as the audit-closure push above. Within each
repo, the closeout commits sit on top of any audit-closure commits
already pushed. Run after the audit-closure section completes; do
NOT interleave.

```bash
# 1. onde-protocol (Maven publisher; no Onde deps)
git -C /home/othman/projects/onde-protocol push origin main
# Confirms: workflow_dispatch maven-central-deploy.yml + Central Portal migration

# 2. onde-sdk-java (depends on protocol via GitHub Packages)
git -C /home/othman/projects/onde-sdk-java push origin main
# Confirms: same 2 commits as protocol

# 3. onde-verify (depends on protocol via GitHub Packages)
git -C /home/othman/projects/onde-verify push origin main
# Confirms: same 2 commits as protocol

# 4. onde-verify-wasm (independent — Rust + JS only)
git -C /home/othman/projects/onde-verify-wasm push origin master
# Confirms: Playwright no-network gate + spec footer v3.1.1 → v3.0

# 5. onde-witness (depends on protocol/verify via GitHub Packages)
git -C /home/othman/projects/onde-witness push origin main
# Confirms: 6 commits — bundled key, keyless cosign, R2 upload, GHCR
# same-org, bundled-PEM smoke test, customer docs polish, spotless

# 6. onde-store (depends on protocol/verify/witness-core)
git -C /home/othman/projects/onde-store push origin main
# Confirms: 5 commits — bundled key, keyless cosign, R2 upload, GHCR
# same-org, bundled-PEM smoke test, spotless

# 7. onde meta-repo (docs only; pushes last so docs cross-refs to all
#    the above are valid once the references are visible on origin)
git -C /home/othman/projects/onde push origin main
# Confirms: ~9 commits — MANUAL_ACTIONS §5/§6/§8/§9/§12/§17 rewrites,
# telemetry receiver, pilot inquiry function, Stage B completion doc,
# push-checklist update
```

**Post-push verification:**

- [ ] All 7 repos: `git status -sb` shows `## main...origin/main`
  (no `[ahead N]`)
- [ ] CI runs green on every pushed repo (check
  `gh run list --limit 1 --json conclusion,name`)
- [ ] No new red runs on previously-green sibling repos
  (`onde-cli`, `onde-sdk-java-pro`, `onde-sdk-java-pro-spring-boot-starter`,
  `onde-verify-python` — these depend on the pushed repos and may rebuild)

**Outstanding (operator queues, NOT part of this push):**

- `aryamind-tech/onde-license-issuer` private repo creation + initial
  push (sibling staging tree at `/home/othman/projects/onde-license-issuer/`
  is ready: `git init -b main`, `gh repo create --source=. --private --push`)

---

## What this checklist does NOT cover

These are the next steps in the launch sequence, separate from this checklist:

- **Spec tag promotion** (`v3.0` git tag in onde meta-repo) — gated on this
  checklist's completion plus 07.01 RC1 dry-run, performed in a later
  operation
- **Maven Central publication** — handled by 07.01 (Sonatype RC1 dry-run +
  drop + procedure) and the eventual real release
- **Customer-facing artefact publication** (marketing site, onboarding
  playbook, evidence-package CLI delivery to first pilot customers) —
  separate work in 10.x prompts
- **PGP signing key publication** — the `{ARYAMIND_SIGNING_KEY_FINGERPRINT}`
  placeholder in delivery-package templates (per 09.07.4 D55.2) gets resolved
  to the real fingerprint at packaging time

---

## Next prompt in sequence

After this checklist completes successfully:

→ **07.01** — Sonatype RC1 dry-run + drop + procedure documentation. RC1 is
the first practice run of the full Maven Central publication pipeline; it
shakes out PGP signing, Sonatype staging behaviour, deploy plugin
configuration, and the release-then-drop reversibility before the real
publication.
