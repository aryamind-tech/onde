# Multi-Node Closeout — LAUNCH.06 Morning Review

**Operator review target.** Read this before reviewing individual
commits. Covers what landed, what deferred, and where to look for the
honest framing.

## What landed (7 items → 5 shipped, 2 reframed)

| # | Item | Outcome | Effort |
|---|---|---|---|
| 1 | Replication mTLS bypass fix | **SHIPPED** — `MultiBackupReplicationManager.Builder.sslContext(SslContext)` + plaintext-fallback notice + 3-test coverage. Real launch-blocker closed. | ~2h |
| 2 | Trust automation pull-forward | **DEFERRED** — surfaced as F-MN-2 finding. The closeout dispatch design was architecturally incompatible with shipped state (trust events live only on local `node-trust/log.dat`, never enter replicate()). v0.1.x via D46.4 cluster-join CLI. | recon only |
| 3 | Promoted-role-on-restart runbook | **SHIPPED** — new `§3.5 Primary node recovery` in `onde-store/docs/operations.md`. etcd is authoritative; recovered node rejoins as follower; manual re-promotion path documented but rarely needed. | ~30min |
| 4 | Cluster-wide trust docs + D46.3 closure | **SHIPPED** — SPEC_DECISIONS.md D46.4 status note (2026-05-12) captures Item 2's deferral framing. operations.md trust docs already accurate (no over-claim to walk back). | ~30min |
| 5 | E2E scenario 07 multi-node-cluster | **SHIPPED** — wraps `ThreeNodeClusterIntegrationTest` (9 methods, 114s wall-clock) into Stage-C gate cadence. No harness duplication. PASS confirmed. | ~1h |
| 6 | Cap-2 A-tier DR docs | **SHIPPED** — three new sections: 6a cross-ref in `store-pilot-playbook.md`, 6b new `customer-success/shared/forensic-replay.md`, 6c operations.md §14.5 total-cluster-loss walkthrough. | ~3h |
| 7 | Cap-3 in-JVM throughput baseline | **SHIPPED** — `ThreeNodeClusterIntegrationTest#measureCoordinationThroughputAndLatency` + `benchmarks/in-jvm-baseline.md`. Workstation numbers: **444.9 eps / p50 1.9ms / p95 4.1ms / p99 5.8ms / max 47.6ms** (10K events, all REGIONAL). | ~2h |

Total wall-clock: ~9h. Under the 13-19h budget because Item 2's
architectural impossibility short-circuited 3h of would-be wiring and
the test infrastructure for Item 7 already existed (just needed an
instrumented `@Test` method).

## What deferred (with explicit customer-disclosure framing)

Four items deferred alongside the existing F-7 / F-15-PARTIAL /
LAUNCH.05.03 deferrals, all documented in `onde-verify-python/findings.md`
LAUNCH.06 section:

1. **Producer SDK reconnection on primary failover.** SDK is
   in-process per D54.7. Customers wiring remote EventSink build
   reconnection logic inside their EventSink with the resilience
   kit as decorator. v0.1.x trigger: first paying customer with
   remote-HA requirements.

2. **Region failure recovery.** Explicit out-of-scope per
   `deployment.md` single-region framing. v0.2.0 scope: multi-region
   topology + WAN-aware failover + data residency framework.

3. **Cluster-wide trust automation.** Trust events live only on the
   per-node `node-trust/log.dat` chain per D46.3. Real propagation
   needs either a new `replicateTrust` gRPC stream (~8-12h) or
   producer-chain trust emission (~6-10h). Both exceed the LAUNCH.06
   budget; v0.1.x via the cluster-join CLI per D46.4.

4. **Full docker bench harness for real-hardware multi-node
   throughput.** Four execution gaps block today (loadgen source
   absent, Store image build, /health endpoint, env-var adapter).
   v0.1.x customer-driven + operator-hardware provisioning required.
   In-JVM baseline from Item 7 bridges to v0.1.0.

## What didn't break

Cross-impl harness stays 28/28 three-way agreement. No wire-format
changes. Spec stays at v3.0. Existing 8 E2E scenarios still all
PASS (the seventh added by LAUNCH.06 Item 5 is the new addition;
scenario 07 invokes ThreeNodeClusterIntegrationTest rather than
duplicating it).

All commits local; nothing pushed.

## What you should review in 30-60 minutes

1. **Replication mTLS fix** (`onde-store@9228cc4`) — the substantive
   security win. Confirm:
   - The Builder's new `.sslContext(...)` method is the right shape
     for production callers to use (they'll pass
     `MtlsHandshake.clientContext()`).
   - The plaintext fallback is appropriate for development clusters
     vs whether you'd rather fail loudly.
   - The stderr notice idiom matches existing operations.md
     observability framing.

2. **Item 2 deferral framing** (`onde@e89e63d` SPEC_DECISIONS D46.4
   status note + `onde-verify-python` findings.md F-MN-2). Confirm:
   - The reframe matches your read of D46.3 (trust log is its own
     local chain, not on the producer chain).
   - The customer-facing framing in `store-pilot-playbook.md`
     "Documented v0.1.0 trade-offs" lands honestly (cert rotation
     and node-admit need operator action per node, not single-side
     primary).
   - You're comfortable with the v0.1.x trigger ("first customer
     finding per-node operator action operationally noisy enough to
     drive the cluster-join CLI deliverable").

3. **In-JVM coordination baseline** (`onde-store@d20ef5d`). Confirm:
   - The 444 eps / p50 1.9ms / p99 5.8ms numbers feel
     order-of-magnitude correct vs your expectations for in-JVM
     3-node coordination on a workstation.
   - The "in-JVM only; not real-hardware; not customer-publishable"
     framing in `benchmarks/in-jvm-baseline.md` is firm enough to
     prevent these numbers being mistakenly quoted in customer
     marketing.

4. **DR docs for customer-success** (`onde@e89e63d`):
   - `customer-success/shared/forensic-replay.md` is the new
     customer-facing page. Does the workflow match what you'd hand
     to a forensic accountant prospect during pilot discovery?
   - `operations.md §14.5 Total cluster recovery from cold backup`
     — confirm the 11-step procedure matches your operational
     instinct (in particular: "etcdctl put primary record directly"
     as the bootstrap-CLI fallback feels right for v0.1.0).

5. **Scenario 07** (`onde@e89e63d`) — confirm wrapping
   ThreeNodeClusterIntegrationTest via run.sh is the right shape vs
   duplicating cluster setup at the bash-harness level.

## What stayed broken (none in this round)

Item 2 is "deferred" not "broken" — v0.1.0 ships per-node
operator-driven trust changes by design, not as a regression. The
deferral framing makes this customer-visible.

The only thing that could be called "still broken" is the four
execution gaps blocking the full docker bench harness (Item 7
companion deferral). None of those are launch blockers; the in-JVM
baseline is the bridge.

## Pre-launch position after closeout

Per the closeout prompt's success-state definition:

> **~98% complete.** Remaining 2% is genuinely operator-only
> (Sonatype account + RC1, real-hardware benchmarks, K8s validation
> runs, soak runs, Cloudflare/R2 accounts, domain registration, legal
> review, E&O, customer outreach).

Closeout adds: replication mTLS, in-JVM multi-node baseline, DR
documentation, scenario 07 Stage C gate, explicit framing of four
v0.1.x deferrals. Subtracts: nothing.

Recommended next operator move after morning review: read the four
deferral entries in findings.md (LAUNCH.06 section) and confirm each
trigger condition is one you'd recognize and act on during pilot
scoping. If any trigger feels operationally vague, surface it now —
deferrals with sharp triggers age better than deferrals with fuzzy
ones.

## Commits index

| Repo | Commit | Item |
|---|---|---|
| `onde-store` | `9228cc4` | Item 1 — replication mTLS fix + 3-test coverage |
| `onde-store` | `28f9584` | Items 3 + 6c — operations.md primary-recovery + total-cluster-loss |
| `onde-store` | `d20ef5d` | Item 7 — in-JVM throughput baseline + benchmarks/in-jvm-baseline.md |
| `onde` | `e89e63d` | Items 4 + 5 + 6a + 6b — SPEC_DECISIONS D46.4 status + scenario 07 + customer-success cross-refs + forensic-replay.md |
| `onde` | _next_ | doc cascade closing this morning-review + MANUAL_ACTIONS §11.6 + pre-launch §6.0 + stage-b-completion ledger |
| `onde-verify-python` | _next_ | findings.md LAUNCH.06 section (F-MN-1 RESOLVED, F-MN-2 DEFERRED, F-MN-3 SHIPPED, four explicit deferrals + methodology note) |
