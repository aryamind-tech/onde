---
name: Meta-Audit D4 — Error handling and observability under failure
description: Recon of production exception/log sites vs operations runbook actionable coverage
type: audit
---

# Meta-Audit Dimension 4 — Error handling and observability under failure

## Recon performed

Time spent: ~30 min.

Commands:
- `grep -rn "log\\.error|LOG\\.error"` across Store + Witness mains
- `find */src/main -name "*Exception.java"` — enumerated 14 Store + 3 Witness exception classes
- `grep -rn "System\\.err"` — enumerated explicit stderr notice sites
- Read operations.md §§6-12 (incident catalog: high replication lag, cluster won't form, RocksDB compaction stalling, disk filling up, mTLS handshake failure, network partition / split-brain, memory pressure / OOMKilled)
- Read observability/metrics.md (29 implemented + 15 anticipated-not-implemented)
- Read observability/alerts.yaml (PromQL with runbook links + opt-in tags)
- Read observability/grafana-dashboard.json metric references

## Shipped state

- **Operations.md has a complete incident catalog** (§§6-12, plus §14.5 total-cluster-recovery): each section has Symptoms / Likely causes / Diagnostic steps / Resolution / Prevention. Format is exemplary for an on-call runbook.
- **metrics.md is 100% accurate against shipped code.** All 29 emitted metrics in source (`grep "Counter\\.builder|Gauge\\.builder|Timer\\.builder"`) appear in metrics.md by exact name. Anticipated-not-implemented section explicitly enumerates the 15 unshipped metrics and gives workarounds for each.
- **alerts.yaml has runbook annotations linking every alert to operations.md section.** Self-aware about exporter prereq (in-process Micrometer; operator must wire Prometheus). Opt-in-only metrics tagged with `requires_optin: "true"`.
- **Exception classes carry operator-actionable messages** (verified: `DiskFullException` includes current usage ratio + remediation step; `WriteUnavailableException` maps to gRPC `Status.UNAVAILABLE` with clear description; `EtcdUnavailableException` documents T29 invariant — etcd outage does not freeze data plane).
- **Stderr-notice idiom is used deliberately for one-shot operational notices** (mTLS-disabled fallback, anchor scheduler errors, telemetry endpoint failures). These are visible in journalctl/docker-logs without requiring SLF4J configuration.
- **Witness uses SLF4J (LOG.error) for crash + offset-commit failures only.** Witness has narrower runtime surface (single-process Kafka consumer + file emitter) so the error catalog is smaller.

## Gaps surfaced

### Gap 4.1: 12 of 14 Store exception classes are not symptom-referenced in operations.md

**Location:** Cross-reference between `*Exception.java` classes and operations.md text.

| Exception | Referenced in ops.md? | Symptom in catalog? |
|---|---|---|
| LicenseVerificationException | No | Yes (§7 cluster won't form, license-key cause) |
| SegmentFullException | No | Implicit in §9 disk fill |
| DiskFullException | Yes (1×) | Yes (§9) |
| NodeNotWritableException | No | Implicit in §9 |
| CasStoreException | No | No |
| MigrationFreezeException | No | No |
| WrongPassphraseException | No | No |
| WriteUnavailableException | Yes (1×) | Yes (§6 high replication lag, grace-period expiry) |
| EtcdUnavailableException | No | Yes (§7) |
| RocksDbIndexException | No | No |
| SegmentRotationOccurredException | No | No |
| CorruptedSegmentException | No | Implicit in §14.5 chain-integrity step |
| MigrationLockException | No | No |
| ProofPipelineException (Witness) | No (no Witness ops.md) | No |

5 exception classes (CasStoreException, MigrationFreezeException, WrongPassphraseException, RocksDbIndexException, SegmentRotationOccurredException, MigrationLockException) have no matching incident section.

**Severity:** **Low-Medium.** Operators don't search by exception class name, they search by symptom. The exception messages themselves are operator-actionable (verified above). But for `WrongPassphraseException` specifically — if an operator hits this during a restart, there is no incident section on "node won't start: passphrase rejected" with diagnostic steps (check env var, check key file integrity, check that the key file matches the passphrase).

**Customer-impact:** A small number of legitimate failure modes (passphrase failure on restart, migration freeze conflict, segment rotation race) don't have step-by-step recovery sections. On-call would have to infer from the exception message.

**Effort to close:**
- A (1-2h): Add 3 incident sections to operations.md: §X "Node won't start — passphrase rejected", §Y "Migration freeze conflict", §Z "RocksDB index corruption / re-build required." Each follows the symptom-cause-diagnostic-resolution-prevention pattern.
- B (30 min): Add a "Exception → incident-section" appendix table to operations.md so on-call hitting `WrongPassphraseException` can grep to find the right section quickly.

**Proposed disposition:**
- Option 1 (close, A or B): A is more thorough; B is the cheap version. B alone is sufficient for v0.1.0; A is post-pilot polish.
- Option 2 (defer): Acceptable. Exception messages are self-actionable; on-call can resolve without ops.md crossref.
- Option 3 (document only): B-shape table.

---

### Gap 4.2: Witness has no operations runbook

**Location:** `onde-witness/docs/` contains `configuration.md`, `pkcs11-setup.md`, `customer-onboarding/image-access.md`, `delivery-package/cli/README.md`, `test-plans/` — but NO `operations.md`.

**Severity:** **Medium.** Customers deploying Witness in production (the regulated-customer pilot model is "Onde Witness + .owp emission to S3") will need an on-call runbook. Witness has a narrower surface than Store, but failure modes still exist: Kafka consumer lag, signing-key rotation, S3 credential expiry, output-rotation stuck on disk full, ProofPipelineException recovery, schema-hash registry inconsistency.

**Customer-impact:** Witness pilot customers have no operations-side documentation to reference during incidents. Aryamind support absorbs every on-call escalation directly. Doesn't scale beyond 2-3 customers.

**Effort to close:**
- A (4-8h): Author `onde-witness/docs/operations.md` mirroring the Store runbook's shape: §Backup (witness-output files), §Restore, §Upgrade, §Key rotation, §Incident-Kafka-lag, §Incident-output-rotation-stuck, §Incident-license-expiry, §Health verification.
- B (2-3h): Slim version — author a short ops.md covering only the top 3-5 failure modes that pilots are most likely to hit.

**Proposed disposition:**
- Option 1 (close): A or B. B is the realistic minimum for first pilot; A is post-second-pilot.
- Option 2 (defer-with-framing): Document on the pilot playbook that Witness operations are Aryamind-supported during pilots; full Witness operations runbook lands in v0.1.x post-first-pilot. Acceptable for the 2-3 pilot customers.
- Option 3 (document only): Note in pilot-playbook + add a "witness operations runbook is post-MVP; contact support" line in configuration.md.

---

### Gap 4.3: No structured-log schema documented for downstream log aggregation

**Location:** `onde-store/docs/observability/logging.md` exists, but recon ran out of time to check whether it documents JSON log fields, MDC keys, or how to ingest into a customer's existing aggregator (ELK, Datadog, Splunk).

**Severity:** Unknown — likely Low to Medium depending on what `logging.md` contains.

**Effort to recon:** 10 min.

**Proposed disposition:**
- Option 1 (recon-extension): Read logging.md; surface any gaps as Gap 4.3a/4.3b in a re-audit pass.
- Option 2 (defer recon): Log as "uncovered."

---

### Gap 4.4: No alerts.yaml for Witness

**Location:** `onde-witness/docs/` — no `observability/` directory at all (`ls` confirmed only Store has the observability subdir).

**Severity:** **Low-Medium.** Same root cause as 4.2 — Witness operational maturity is behind Store. Witness emits no Micrometer metrics in the customer-facing path (it's a Kafka consumer + file emitter), so the alerting need is smaller. But operators wanting Kafka-lag alerts, output-rotation-failure alerts, or signing-key-validity alerts have nothing to copy.

**Customer-impact:** Customers wiring monitoring for Witness pilots improvise from generic Kafka-consumer alerts; they get less Onde-specific signal.

**Effort to close:**
- A (2-4h): Author `onde-witness/docs/observability/{metrics.md, alerts.yaml, logging.md}` mirroring the Store shape. Requires first instrumenting Witness with Micrometer metrics (currently uses SLF4J only) — actual code work, not just docs.
- B (1h): Document existing Witness log-event signals customers can parse from SLF4J to wire their own alerts ("LogEvent X means …; alert on N occurrences in M minutes").

**Proposed disposition:**
- Option 1 (close): A is the right shape but ~half-day of code work plus docs. B is the realistic 1h interim.
- Option 2 (defer-with-framing): Document Witness observability as v0.1.x; pilots have hand-held support during incidents.
- Option 3 (document only): B-shape.

## Dimensions not audited within D4

Within 30-min budget: did NOT inspect:
- `logging.md` contents (Gap 4.3)
- Witness `WitnessServerApplication.run()` error-path coverage
- SDK-side error handling (`ResilientEventSink` failure semantics) — would tie into D11/D6 cross-cutting
- gRPC `Status` code mapping for client-visible errors (whether `Status.UNAVAILABLE` vs `Status.FAILED_PRECONDITION` etc. are correctly assigned across the surface)

## Summary

D4 surfaces **1 Medium gap (4.2 — Witness has no operations runbook)** that is real customer-impact work, **1 Low-Medium gap (4.1 — 5 exception classes without incident-section mapping)** that is a 30-min table addition, **1 Low-Medium gap (4.4 — Witness has no alerts.yaml / observability/)** that overlaps with 4.2, and **1 unaudited area (4.3 — logging.md contents)**.

Notable positive observations: metrics.md, alerts.yaml, grafana-dashboard.json, and operations.md form a coherent, audited-against-shipped-code observability stack on the Store side. The runbook-link annotation pattern in alerts.yaml is exemplary. Anticipated-but-not-implemented metrics are honestly enumerated.

The asymmetry between Store (mature operations docs) and Witness (no ops docs) is the dominant gap.
