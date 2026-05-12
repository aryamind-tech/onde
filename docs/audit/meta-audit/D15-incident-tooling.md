---
name: Meta-Audit D15 — Operational tooling for incident response
description: CLI commands, log analysis, state inspection, recovery tools available to operators
type: audit
---

# Meta-Audit Dimension 15 — Operational tooling for incident response

## Recon performed

Time spent: ~20 min.

Commands:
- `ls onde-cli/src/main/java/io/onde/cli/` — enumerated 14 CLI subcommand packages
- Read `OndeCli.java`, `ClusterCommand.java`, `NonExistenceCommand.java`, `TagCommand.java`, `OndeVerifyCli.java`, `VerifyContentCommand.java`
- Read operations.md "Tooling you should have on every node" section
- `grep -rln "diagnostic|inspect|dump|debug|recover|repair|rebuild.*chain"` in onde-cli

## Shipped state

- **`onde` CLI has 14 subcommand packages:** anchor, cluster, compare, evidence, key, migrate, nonexistence, query, rotate, spi, tag, trust, witness, plus the OndeCli root.
- **`onde-verify` CLI has 2 subcommands:** OndeVerifyCli (root), VerifyContentCommand (verify-content).
- **`onde cluster join`** exists as a guidance command (per D46.4 / prompt 09.10) — operator-side helper for cluster expansion.
- **`onde nonexistence`** exists for non-existence proofs (a key forensic primitive).
- **`onde tag`, `onde query`** for chain inspection by tag or HLC range.
- **`onde key` / `onde rotate`** for key management.
- **`onde trust`** for trust-store operations.
- **`onde compare`** likely for cross-impl verification.
- **`onde anchor`** for time-anchoring operations.
- **`onde migrate`** for cluster scale-out (D7-related; uses plaintext channel per D1 Gap 1.2).
- **`onde evidence`** for evidence-package generation (the customer-facing forensic-replay output).
- **operations.md** lists base-OS tooling required (`jcmd`, `nc`, `openssl`, etc.) and explicitly notes "JCmd is how you read the in-process metrics registry without an HTTP scrape endpoint at v0.1.0."

## Gaps surfaced

### Gap 15.1: No diagnostic / state-dump / health-inspect CLI subcommand

**Location:** No `onde diagnostic`, `onde dump`, `onde status`, `onde health` subcommand exists.

**Reality:** An operator at 3am with a misbehaving Store node needs to answer:
- "What's the current chain head hash on this node?"
- "What's the active-set state on this node?"
- "What's the phi-accrual value to each peer?"
- "How many events have been written in the last 5 minutes?"

Today: the operator either reads `kubectl logs` for bracketed-tag events, attaches `jcmd` to introspect the in-process meter registry, or `cat <dataDir>/cas/*` and parses RocksDB column families manually. There is no `onde diagnostic --node=node-1` that wraps these into one command.

**Severity:** **Medium.** Incident-response friction. Custom support engagements absorb the gap, but Aryamind on-call (Othman) at 3am has no shortcut.

**Customer-impact:** Customer ops team filing tickets that Aryamind support could deflect with a tool. Aryamind support engagement-cost per pilot is higher than it needs to be.

**Effort to close:**
- A (4-8h): Add `onde diagnostic` subcommand. Connects to node's gRPC port, fetches chain-head, active-set, phi values, recent-event-count from existing endpoints. Outputs a structured JSON or table. ~half-day.
- B (1-2h): Document the existing manual-inspection recipes (jcmd + RocksDB inspection) as a single "diagnostic runbook" section in operations.md. Cheap stop-gap.

**Proposed disposition:**
- Option 1 (close, A): Right shape; pilot-quality-of-life win.
- Option 2 (close, B): Cheap; documents what works today.
- Option 3 (defer): Acceptable for first pilot since Aryamind support is hand-held.

---

### Gap 15.2: No chain-repair / re-replicate-from-peer recovery CLI

**Location:** No `onde repair`, `onde re-replicate`, `onde rebuild-from-peer` subcommand.

**Reality:** operations.md §3.5 (LAUNCH.06 Item 3) "Primary node recovery" describes "etcd is authoritative; recovered node rejoins as follower" and §14.5 "Total cluster recovery from cold backup" describes 11 manual steps. But there's no scripted recovery primitive: "this node's segments are corrupt; rebuild from peers."

If a customer's node disk has a partial corruption (segment N is corrupt but earlier segments are fine), operator's options today:
1. Stop the node, restore from backup, re-replicate the gap from peers — multi-step manual procedure.
2. Stop the node, wipe its data dir, let it rejoin from scratch (full re-replicate from peers) — wasteful but simple.

A CLI primitive like `onde repair --from-peer=node-2 --segment-range=1234-1240` would let the operator scope the repair to the corrupt range only.

**Severity:** **Low-Medium.** Real but rare incident; the existing brute-force re-replicate works. Customer-impact is "we spent 30 minutes rebuilding when 30 seconds of CLI would have done it."

**Effort to close:**
- A (8-16h): Real implementation. Requires server-side segment-range RPC that doesn't exist yet (D54 / migration RPC is the closest cousin but is whole-shard-scoped). ~full-day.
- B (defer): Acceptable for v0.1.0; document the manual procedure in operations.md as part of §4 "Replacing a failed node."

**Proposed disposition:**
- Option 1 (defer-with-framing, B): Acceptable; not a launch blocker.
- Option 2 (close, A): Right long-term shape; out of v0.1.0 scope.
- Option 3 (document only): B-shape.

---

### Gap 15.3: No log-analysis helper for the bracketed-tag stream

**Location:** logging.md documents the `[license]`, `[mtls]`, `[disk-guard]`, `[node-health]`, `[mbrm]` etc. tags — but extracting structured fields from a multi-day journalctl/docker-logs stream is a regex exercise for each operator.

**Reality:** A common incident-investigation query: "show me every `[disk-guard] BLOCKED` event in the last 24 hours across the 3-node cluster." Operators reinvent the regex each time. An Aryamind-shipped `onde-cli log-grep` or even a Splunk SPL / Loki LogQL snippet bundle would lower friction.

**Severity:** **Low.** Operators can write their own.

**Effort to close:**
- A (1-2h): Ship sample log-aggregator queries: SPL, LogQL, CloudWatch Logs Insights for the top-10 incident-response patterns. Document in operations.md.
- B (free): Document operators-write-their-own.

**Proposed disposition:**
- Option 1 (close, A): Customer-quality-of-life win; ~1-2h doc.
- Option 2 (defer): Acceptable.
- Option 3 (document only): A.

---

### Gap 15.4: `onde-cli` is unaware of cluster topology — no multi-node-aware commands

**Location:** Every `onde-cli` subcommand connects to a single node (`--data-dir` for local file commands; or `--peer=host:port` for gRPC commands like cluster join).

**Reality:** Incident-response commands often want "all nodes in cluster X" or "the current primary in cluster X" semantics — neither is offered. Operator scripts a bash loop over node names. Not a blocker but a friction.

**Severity:** **Low.** Operator scripting can compensate.

**Effort to close:**
- A (4-8h): Add `--cluster-endpoint=etcd:2379` flag to relevant commands; CLI auto-discovers nodes via etcd and runs across all of them or against the current primary. Half-day budget; would require careful concurrency handling.
- B (defer): Operator scripts a bash loop.

**Proposed disposition:**
- Option 1 (defer, B): Acceptable for v0.1.0.
- Option 2 (close, A): Post-v0.1.0 quality-of-life win.
- Option 3 (document only): N/A.

## Dimensions not audited within D15

Within 20-min budget: did NOT inspect:
- `onde-cli` help text quality / discoverability (whether `onde --help` actually surfaces all 14 subcommands clearly)
- Per-subcommand failure-mode coverage (e.g., what happens when `onde cluster join` is invoked against a clusterJoinAllowed=false target — clean error message?)
- Whether `onde rotate` actually-rotates or is a manual-procedure wrapper
- `onde compare` purpose (cross-impl verification?) and operator usefulness
- Witness CLI capabilities (separate from Store CLI; recon noted only that witness-server is the production entry, witness CLI is scaffold)

## Summary

D15 surfaces **1 Medium gap (15.1 — no diagnostic state-dump CLI)** that's a ~half-day code add, **1 Low-Medium gap (15.2 — no chain-repair CLI)** with brute-force workaround, **1 Low gap (15.3 — no log-aggregator query bundle)**, **1 Low gap (15.4 — no cluster-aware CLI semantics)**.

The CLI surface is genuinely capable for routine operations (chain inspection, tagging, evidence packaging, cluster join, key/trust ops, migration, anchor ops, non-existence proofs). The gap is incident-response shortcuts: when an operator needs fast situational awareness, the workflow is "kubectl logs + jcmd + manual RocksDB inspection" rather than `onde diagnostic`.

Notable positive observation: 14 substantive CLI subcommand packages is a strong baseline for v0.1.0 — most fledgling stateful systems ship with 2-3.
