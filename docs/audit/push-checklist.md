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
