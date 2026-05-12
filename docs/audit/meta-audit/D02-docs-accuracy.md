---
name: Meta-Audit D2 — Customer-facing documentation accuracy
description: Recon of drift between shipped reality and customer-facing playbooks, runbooks, and marketing
type: audit
---

# Meta-Audit Dimension 2 — Customer-facing documentation accuracy

## Recon performed

Time spent: ~30 min.

Commands:
- `find onde/docs/customer-success -name "*.md"` — enumerated 17 customer-facing files
- `grep -nE "TODO|FIXME|XXX|placeholder|TBD"` across operations.md, deployment.md, witness configuration.md, store/witness pilot playbooks
- `grep -nE "production-ready|battle-tested|enterprise-grade"` in customer-success and marketing site
- Verified CLI command surface: `onde-cli`, `witness-cli`, `onde-verify` against doc references
- Read `operations.md` "v0.1.0 surface" disclosure table (excellent honest framing already present)
- Read `customer-success/store-pilot-playbook.md` §4.3 common-questions

## Shipped state

- **operations.md has a strong "What exists / What does NOT exist" table** at the top (lines 26-37). This is honest framing: HTTP `/cluster-status`, `rocksdb-checkpoint` CLI, `/livez`/`/readyz`, `onde rotate-node-key`, Prometheus scrape endpoint, Admin API to evict nodes — all listed as NOT-yet-shipped. The runbook is self-aware of its own surface.
- **Pilot playbook §4.3 has clean "common-questions" disclosures** for multi-region (not in v0.1.0), Python SDK (not in v0.1.0), 5-node clusters (yes, with cost note), license duration (pilot+4wk), etcd (required).
- **Marketing site (`onde.io/store.html`)** lists "evidence-grade" / "forensic" framing but stops short of over-claim ("always available" / "battle-tested" / etc. — grep returns zero hits).
- **`verify.html` explicitly steers customers away from misusing the WASM demo for forensic scenarios** (line 64) — good defensive framing.
- **Witness configuration.md has a "Planned, not yet implemented" section** for unshipped fields (line 12-18).

## Gaps surfaced

### Gap 2.1: `onde query --producer-id` flag in operations.md does not exist

**Location:** `onde-store/docs/operations.md:790`

```bash
onde query --producer-id=$PRODUCER_ID --json | jq '.events | length'
```

The actual flag name in `QueryCommand.java:74` is `--producer`, not `--producer-id`. Running this command from §14.5 "Total cluster recovery from cold backup" (LAUNCH.06 Item 6c) will fail with `Unknown option: --producer-id`.

**Severity:** **Medium.** The command appears in a disaster-recovery procedure step. An on-call engineer following the runbook at 3am during a cold-backup recovery would hit this immediately at step 7, get a CLI usage error, and waste minutes (or panic) before realizing it's a doc typo. Low blast radius (no data loss), high friction at the worst possible moment.

**Customer-impact:** Operators following the §14.5 walkthrough during a real incident. The DR walkthrough was just added in LAUNCH.06.

**Effort to close:**
- A (5 min): Edit operations.md:790 — `--producer-id=$PRODUCER_ID` → `--producer=$PRODUCER_ID`.

**Proposed disposition:**
- Option 1 (close, strongly recommended): A-shape. Trivial fix; immediately removes 3am footgun. Same commit could grep the rest of customer-facing docs for `--producer-id` and fix any other instances.
- Option 2 (defer): N/A — too cheap to defer.
- Option 3 (document): N/A.

---

### Gap 2.2: WitnessCli is a scaffold but not customer-visible — verify the labeling

**Location:** `onde-witness/witness-cli/src/main/java/io/onde/witness/cli/WitnessCli.java:35-38`

```java
System.out.println(
    "onde-witness scaffold: implementation lands in week-6 sub-prompt 06.03.");
```

The `onde-witness` CLI binary still emits the scaffold placeholder. However, the deployment shape per `configuration.md:5` is `witness-server.jar /path/to/config.yaml` — operators run the server directly, not the CLI. WitnessCli was originally scoped (per its javadoc) for sales-demo "point Witness at Kafka and see .owp files appear."

**Severity:** **Low-Medium.** Risk: if a customer or curious prospect runs `onde-witness --help` after install (a natural exploratory thing to do), they get a placeholder message that reads "this isn't done yet." Confidence-damaging at zero engineering benefit. The CLI shipping at all and emitting that message is worse than it not shipping.

**Customer-impact:** First-impression friction for any prospect/developer who tries the CLI. Existing operators using witness-server.jar are unaffected.

**Effort to close:**
- A (15-30 min): Remove WitnessCli from the build artifact list (drop the binary `name` from the assembly or the picocli main-class). Customers will not have an `onde-witness` command at all; they invoke `java -jar witness-server.jar`.
- B (1-2h): Rewrite the scaffold into a minimal thin wrapper that just delegates to `witness-server.jar`'s main with the same args. Provides a discoverable CLI without the placeholder text.
- C (15 min, doc-only): Change the placeholder text to "Use `java -jar witness-server.jar <config-path>` to run Witness. See witness configuration reference: …"

**Proposed disposition:**
- Option 1 (close, A or C): A is correct hygiene; C is a 15-minute fix that addresses the friction without removing a discoverable entry point.
- Option 2 (defer): Acceptable — pilot operators are typically guided by Aryamind support; the placeholder isn't a launch blocker.
- Option 3 (document only): Note in pilot-playbook that operators run `witness-server.jar` directly; the CLI is sales-demo-scoped. Same effect as Option 1-C.

---

### Gap 2.3: Single TBD remains in pilot playbook (multi-region)

**Location:** `onde/docs/customer-success/store-pilot-playbook.md:404`

```
multi-region pilot when v0.x ships multi-region (timing TBD;
flag interest for product roadmap).
```

The "timing TBD" is honest — multi-region is deferred to v0.2.0 per shipped framing. But customer-facing material with a literal "TBD" in a pricing/scope discussion can read as unpolished.

**Severity:** **Low.** Honest framing; the TBD is on a deliberate-defer item that no customer can hold us to. Could be reframed as "v0.2.0 (target H2 2026)" or "post-v0.1.0; flag interest for product roadmap input" without committing to a date.

**Customer-impact:** Cosmetic. Prospects reading the playbook may consider "TBD" less reassuring than "post-v0.1.0; roadmap input welcomed."

**Effort to close:**
- A (5 min): Reword to remove "TBD" — e.g., "multi-region is a v0.2.0 roadmap item (target H2 2026 if customer demand warrants); flag interest for product roadmap input."

**Proposed disposition:**
- Option 1 (close, recommended): A-shape. Trivial reword removes a minor polish issue without committing to a date.
- Option 2 (defer): Acceptable.
- Option 3 (document only): N/A — same as Option 1.

---

### Gap 2.4: operations.md backup procedure "no online checkpoint CLI" is accurate but worth double-checking the post-stop fsync state

**Location:** `onde-store/docs/operations.md:75-80` (§1 Backup procedure, offline)

```
⚠️ At v0.1.0 there is **no online checkpoint CLI**. The supported backup is a
filesystem copy taken while the node process is stopped.
```

The recon for this dimension didn't verify whether a `systemctl stop onde-store` (or `docker stop`) actually fsyncs the segment + RocksDB state before exit, or whether there's a graceful-shutdown window that operators need to respect. The runbook assumes "stop the process, then copy." If shutdown is not clean (e.g., kill -9 because of a hung shutdown), the copied state may include uncommitted RocksDB WAL segments.

**Severity:** **Low.** The runbook implicitly assumes graceful shutdown. v0.1.0 is single-region with 3-node sync replication, so a botched single-node backup is recoverable from the other two nodes. But the runbook does not explicitly warn the operator against using `kill -9` mid-backup.

**Customer-impact:** Operators who don't understand the shutdown contract may produce backups with internal-state corruption. Detectable on restore (chain-integrity check), but discovery happens at recovery time.

**Effort to close:**
- A (30 min): Add a §1.1 sub-section to operations.md "Graceful shutdown before backup — what 'stopped' means" with explicit guidance: use SIGTERM not SIGKILL, wait for the process to exit (no 30s timeout), verify exit code 0.

**Proposed disposition:**
- Option 1 (close): A-shape. Cheap defensive guidance.
- Option 2 (defer): Acceptable since recovery from other nodes is the safety net.
- Option 3 (document only): Same as Option 1.

---

### Gap 2.5: License-verification customer doc not sample-read

**Location:** `onde/docs/customer-success/shared/license-verification.md`

D2 recon ran out of time before sample-reading this file end-to-end. Brief inspection showed it's present; full doc-vs-code drift check NOT performed.

**Severity:** Unknown — would need 15-min recon to surface.

**Effort to recon:** 15-30 min for a sample-read pass on the remaining shared/ docs:
- `time-anchoring-config.md`
- `license-verification.md`
- `verifier-routing.md`
- `discovery-qualification.md`
- `cli-delivery-channels.md`
- (and the templates/ files for accuracy of customer-facing references)

**Proposed disposition:**
- Option 1 (recon-extension): Allocate +30 min in the audit budget; would likely surface 1-3 additional doc-drift Mediums.
- Option 2 (defer recon): Log as "uncovered; ~30 min to audit." Operator decides whether to chase.

## Dimensions not audited within D2

Within 30-min budget: did NOT inspect:
- The 5 unaudited shared/ docs above (Gap 2.5)
- Marketing-site claim accuracy for `blog/phase-1-launch.md` and `blog/phase-2-launch.md` (would add ~15 min)
- pkcs11-setup.md (Store and Witness) accuracy against shipped code (would add ~20 min)
- Templates accuracy for customer-success/templates/* (would add ~15 min)

## Summary

D2 surfaces **1 Medium command-drift bug (Gap 2.1) that is a 5-minute fix and removes an on-call footgun**, **1 Low-Medium scaffold-hygiene issue (Gap 2.2)**, **2 Low polish items (Gaps 2.3, 2.4)**, and **1 unaudited dimension (Gap 2.5)**. Gap 2.1 is the obvious immediate close.

Notable positive observation: operations.md and pilot-playbook both have explicit "what's NOT shipped" disclosure tables. This audit pattern is already established in the codebase — the LAUNCH.06 deferrals continue an existing convention rather than introducing one.
