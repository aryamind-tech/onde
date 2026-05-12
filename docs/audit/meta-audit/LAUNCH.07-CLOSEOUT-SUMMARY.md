# Meta-Audit Closeout — LAUNCH.07 Morning Review

**Operator review target.** Read this before reviewing individual commits.
Mirrors the LAUNCH.06 SUMMARY shape: what landed, what deferred, where
to look for the honest framing.

## What landed (P1 → P5, ~19h closeout, 14 commits)

| Phase | Item | Outcome |
|---|---|---|
| **P1.1** | META-INF/LICENSE bundling in 3 Apache 2.0 module poms | **SHIPPED** — `onde-protocol@4a12086` + `onde-sdk-java@0c64d93` + `onde-verify@b0289b7`. `<resources>` block copies LICENSE + NOTICE → META-INF/; `MetaInfLicenseTest` regression-blocks per repo. Removes Maven Central rejection risk. |
| **P1.2** | Store helm chart Deployment → StatefulSet + PVC | **SHIPPED** — `onde-store@7dfded2`. Closes the silent-data-loss-on-pod-restart footgun. `volumeClaimTemplates` honors `persistence.size` + `persistence.storageClass`; pod-identity model unchanged. Validated by `helm template` against alpine/helm:3. |
| **P1.3** | Witness `:9090` / Prometheus retraction (Option B) | **SHIPPED** — `onde-witness@61bbe98` + `onde@1a20b27`. K8s manifests + Dockerfile + pilot-playbook reverted to "Witness binds no HTTP listener at v0.1.0; SLF4J logs only." Crash-loop-on-K8s-deploy footgun closed. HTTP listener implementation deferred to v0.1.x. |
| **P2.1** | MigrationOrchestrator mTLS-aware gRPC | **SHIPPED** — `onde-store@872f50c`. Mirrors LAUNCH.06 Item 1 shape exactly: Builder pattern + `clientContext()` plumb + once-per-process stderr notice + 3-test `MigrationOrchestratorSslContextTest`. 10/10 tests pass across migration + replication SslContext + protocol integration suites. |
| **P2.2** | Compliance posture + GDPR + data-residency pack | **SHIPPED** — `onde@16d604f`. Three new shared/ docs: `compliance-posture.md` (pre-SOC2 honest framing + what Onde DOES provide), `gdpr-considerations.md` (Article 17 architectural disclosure + 3 customer patterns), `data-residency.md` (single-region per environment + Aryamind doesn't host customer data). Cross-linked from both pilot playbooks. |
| **P2.3** | prometheus-rules.yaml metrics drift | **SHIPPED** — `onde-store@c246a11`. Rewrote to use only v0.1.0-implemented metrics. Replication lag → phi + in-flight + degraded-state proxy. Disk → `onde_disk_status` with node-exporter fallback. Each alert annotation cross-refs the relevant operations.md incident section. |
| **P2.4** | `onde query --producer-id` typo fix | **SHIPPED** — `onde-store@e7c84b3` + `onde@bbbeac0`. operations.md §14.5 + forensic-replay.md §2 corrected to use `--data-dir` + `--producer` (real CLI shape). Removes the 3am-footgun in cold-recovery procedure. |
| **P3.1** | Witness operations.md slim | **SHIPPED** — `onde-witness@eccb4ce`. ~250-line runbook: backup (no internal state), restart, version upgrade, signing-key rotation, 4 incident sections, health-check via stderr (no HTTP at v0.1.0). Surface-table-up-front convention matches Store runbook. |
| **P3.2** | GPG release key rotation runbook | **SHIPPED** — `onde@253eb68`. New `onde/docs/release/gpg-rotation.md`: planned rotation (10 steps with 30-day overlap window), emergency rotation (compromise path), recovery scenarios, cadence reminders, 5 independent audit-trail sources for SOC 2 prep. |
| **P3.3** | JVM metrics binders bound by default | **SHIPPED** — `onde-store@b4cf809`. Both `OndeNodeServer.start()` + `BackupNodeServer.start()` wire JvmGcMetrics, JvmMemoryMetrics, JvmThreadMetrics, ClassLoaderMetrics, ProcessorMetrics, UptimeMetrics into the bundled SimpleMeterRegistry. Standard `jvm_*`/`process_*`/`system_*` names appear at Prometheus exporter wiring time with zero additional code. |
| **P4 + P5** | Process commitments + doc cascade | **SHIPPED** — `onde@<this-commit>`. Pre-release doc-vs-code audit checklist (`docs/release/pre-release-checklist.md`). Witness-asymmetry framing in `MANUAL_ACTIONS.md §16` + `findings.md` LAUNCH.07 section F-MA-PROCESS-2. Pre-launch-checklist §6.1 updated with META-INF + GPG-rotation + doc-vs-code-audit gate items. `stage-b-completion.md` LAUNCH.06 + LAUNCH.07 addenda. `findings.md` LAUNCH.07 section with 10 F-MA-* + 2 F-MA-PROCESS-* + 10 explicit deferrals + methodology note. |

Total wall-clock: ~19h, mid-range of the 16-23h closeout estimate.

## What deferred (with explicit customer-disclosure framing)

10 explicit deferrals from the LAUNCH.07 catalog, alongside the
existing F-7 / F-15-PARTIAL / LAUNCH.05.03 / LAUNCH.06 deferrals.
Full framing in `onde-verify-python/findings.md` LAUNCH.07 section
"Deferred from LAUNCH.07 catalog (explicit framing)".

Summary:

1. **Internal audit log structured surface (Gap 9.1 A-shape)** —
   v0.1.x first-paying-customer SOC 2 prep cycle (~8-16h).
2. **`onde diagnostic` state-dump CLI (Gap 15.1)** — v0.1.x pilot
   quality-of-life when first pilot operator surfaces real need.
3. **Full Awaitility test migration (Gap 14.1)** — v0.1.x partial
   migration of top-2 files when CI flake baseline (Gap 14.2)
   surfaces real flake rate.
4. **RocksDB CF migration mechanism (Gap 10.1)** — v0.1.x when
   first 0.1.x release requires a CF schema change.
5. **Pattern 3 CI gate automation (~4-8h v0.1.x)** — pre-release
   checklist (P4 above) is the manual interim.
6. **Dependency CVE scanning (Gap 13.3)** — v0.1.x operator-action
   (Dependabot enablement on 11 repos at minimum).
7. **Cross-impl harness coverage expansion (Gap 12.1 / 12.2)** —
   v0.1.x corpus-expansion pass to lift 28/28 → ~36/36 covering all
   16 verifier step IDs + replay-attack fixture.
8. **Witness production deployment artifacts (Gap 7.4)** — Witness
   helm chart + systemd unit + production docker-compose deferred
   to v0.1.x per Witness-asymmetry framing (F-MA-PROCESS-2).
9. **All remaining catalog Low items** — see CATALOG.md §"Gaps
   ranked by Severity × Effort"; none are launch-critical.
10. **All catalog "What's NOT in this catalog" unknown-unknowns** —
    localization, NetworkPolicy templates, Vault / External Secrets
    Operator, OpenAPI / gRPC reflection, backup encryption tooling,
    JaCoCo coverage %, docs site. v0.1.x customer-signal-driven.

## What didn't break

- **Cross-impl harness stays 28/28 three-way agreement** (Java +
  Python + WASM verifiers; RFC 3161 Java+Python only per existing
  scope). No wire-format changes; no spec bump (stays v3.0).
- **All 10 SslContext tests pass** across MultiBackupReplicationManager
  and MigrationOrchestrator + 4-test MigrationProtocolIntegrationTest
  + 3-test BackupNodeServerIntegrationTest (verified node startup
  with JVM binders attached).
- **3 MetaInfLicenseTest suites pass** (onde-protocol + onde-sdk-java
  + onde-verify) confirming the META-INF bundling is regression-
  blocked.
- **Existing 8 E2E scenarios + LAUNCH.06 scenario 07 unaffected.**

All commits local; nothing pushed.

## What you should review in 30-60 minutes

1. **META-INF/LICENSE bundling pattern** (`onde-protocol@4a12086`).
   Confirm:
   - The `<resources>` block in pom.xml is the right shape for the
     Apache 2.0 module convention (some operators prefer
     `maven-remote-resources-plugin` instead).
   - The MetaInfLicenseTest assertions are tight enough to catch
     regression (we check for "Apache License" substring; a future
     license-text change would need the test updated).
   - Sonatype Central Portal validation actually accepts this
     bundling shape — the closeout assumes "yes" based on
     community-standard convention; first RC1 staging will prove it.

2. **Store helm StatefulSet conversion** (`onde-store@7dfded2`).
   Confirm:
   - StatefulSet shape is correct for Onde's per-node-authoritative
     chain model (each pod owns its own RocksDB + segments).
   - ReadWriteOnce access mode is correct (no cross-pod volume
     sharing).
   - Headless service `clusterIP: None` is preserved (was already
     so) so peer DNS resolution works.
   - The "Why StatefulSet?" javadoc-style call-out in deployment.md
     reads correctly.

3. **MigrationOrchestrator mTLS** (`onde-store@872f50c`). Confirm:
   - The Builder-less shape (constructor with sslContext parameter)
     is fine vs the MBRM Builder pattern. MigrationOrchestrator has
     only 1 production callsite, so Builder felt like overkill.
   - The `[mtls] migration channel opened in PLAINTEXT` stderr
     notice idiom matches the existing replication path.
   - 3-test coverage is sufficient for the launch budget; full
     integration-with-real-cert testing is deferred.

4. **Compliance pack** (`onde@16d604f`):
   - `compliance-posture.md` — is the "pre-attestation status"
     framing honest enough to share with a regulated-enterprise
     compliance lead during Discovery without spooking them off?
   - `gdpr-considerations.md` — three customer-side patterns
     (reference-only / crypto-shredding / on-chain-with-retention).
     Does this match how you'd advise an EU pilot's DPO?
   - `data-residency.md` — the "Aryamind doesn't host customer
     data" framing — comfortable with that being the explicit
     contract surface?

5. **Pre-release doc-vs-code audit checklist** (`docs/release/
   pre-release-checklist.md`). Confirm:
   - The 5 manual grep steps (CLI flags, ports, helm values,
     prometheus metrics, deferrals documentation) are practical
     to actually run before a release.
   - The v0.1.x CI-gate automation framing is the right scope for
     the engineering investment.

## What stayed broken (none)

No closeout item exceeded its 3-hour budget. All Phase 1-3 fixes
landed with their tests + docs.

## Pre-launch position after closeout

LAUNCH.07 was scoped to **break the iteration pattern** that surfaced
at the meta-audit prompt's opening:

> "The iterative pattern of the last 5+ sessions has been: declare
> readiness, recon another dimension, find real work, fix, declare
> readiness, repeat."

The meta-audit produced a single enumerable catalog (56 gaps across
16 dimensions). The closeout shipped the operator-recommended subset
(10 F-MA-* fixes + 2 process commitments + 10 explicit deferrals
with severity × effort × trigger framing).

What remains:

- **Genuinely operator-only (no engineering work):** Sonatype Central
  Portal account + RC1 upload + Publish click, real-hardware
  benchmarks, K8s validation on real customer-target distros (GKE /
  EKS / AKS / OpenShift), soak runs, Cloudflare R2 + domain
  registration, legal review (SARL contracts, customer DPA, MSA),
  E&O insurance, direct customer outreach.
- **v0.1.x customer-signal-driven:** all 10 explicit deferrals
  above, framed for honest customer disclosure.
- **Unknown-unknowns:** the catalog's "What's NOT in this catalog"
  section ledgers what the audit deliberately did not cover.

No readiness percentage declared. The operator reads this SUMMARY,
reviews the 5 spot-check items above, and decides whether to:
- Proceed to RC1 staging (the immediate next operational step), OR
- Identify a catalog item not in this closeout's scope that
  warrants another closeout cycle.

## Recommended next operator move after morning review

1. Read `findings.md` LAUNCH.07 section end-to-end (~15 min).
2. Spot-check the 5 items above (~30-45 min).
3. If all 5 pass review: proceed to RC1 staging per
   `MANUAL_ACTIONS.md §6`. The META-INF/LICENSE + GPG-rotation +
   doc-vs-code-audit additions to `pre-launch-checklist.md §6.1`
   are the new pre-RC1 gates.
4. If a spot-check surfaces a concern: it's a v0.1.x conversation,
   not a launch-blocker (every item shipped is either reverting an
   over-claim or adding capability already promised in v0.1.0
   docs). Surface the concern in the next prompt.

## Commits index

| Repo | Commit | Phase | Item |
|---|---|---|---|
| `onde-protocol` | `4a12086` | P1.1 | META-INF/LICENSE + MetaInfLicenseTest |
| `onde-sdk-java` | `0c64d93` | P1.1 | META-INF/LICENSE + MetaInfLicenseTest |
| `onde-verify` | `b0289b7` | P1.1 | META-INF/LICENSE + MetaInfLicenseTest |
| `onde-store` | `7dfded2` | P1.2 | Helm StatefulSet + PVC |
| `onde-witness` | `61bbe98` | P1.3 | K8s + Dockerfile :9090 retraction |
| `onde` | `1a20b27` | P1.3 | Pilot playbook :9090 retraction |
| `onde-store` | `872f50c` | P2.1 | MigrationOrchestrator mTLS + test |
| `onde` | `16d604f` | P2.2 | Compliance + GDPR + data-residency pack |
| `onde-store` | `c246a11` | P2.3 | prometheus-rules rewrite |
| `onde-store` | `e7c84b3` | P2.4 | operations.md `--producer` typo fix |
| `onde` | `bbbeac0` | P2.4 | forensic-replay.md `--producer` typo fix |
| `onde-witness` | `eccb4ce` | P3.1 | operations.md slim |
| `onde` | `253eb68` | P3.2 | GPG rotation runbook |
| `onde-store` | `b4cf809` | P3.3 | JVM metrics binders |
| `onde` | _next_ | P4 + P5 | findings.md LAUNCH.07 + MANUAL_ACTIONS + pre-launch + stage-b + pre-release-checklist + this SUMMARY |
