---
name: Meta-Audit D16 — Performance characterization at scale
description: Single-node perf baselines, memory/disk growth characterization, benchmark infrastructure
type: audit
---

# Meta-Audit Dimension 16 — Performance characterization at scale

## Recon performed

Time spent: ~20 min.

Commands:
- `ls onde-protocol/benchmarks/`, `ls onde-store/benchmarks/`, `ls onde-witness/benchmarks/`
- Read `performance.md` (Onde meta-repo single-source perf reference)
- Read `onde-store/benchmarks/in-jvm-baseline.md` (LAUNCH.06 Item 7 baseline)
- `ls benchmarks/scripts/` and `benchmarks/results/`
- Grep memory tuning (`Xmx`, `Xms`, heap) and disk-usage (`segment.size`, `retention`) across docs

## Shipped state

- **`performance.md` exists as the single perf reference** — explicitly framed as "ALL NUMBERS ARE PLACEHOLDERS, indicative only, derived from architecture review and order-of-magnitude estimates, not from measured runs." Each table is annotated `(PLACEHOLDER)`. Operator-honest framing.
- **In-JVM baseline shipped per LAUNCH.06 Item 7:** 444.9 eps / p50 1.9ms / p95 4.1ms / p99 5.8ms / max 47.6ms (10K events, all REGIONAL durability). Explicit disclosure of what it does NOT measure (inter-machine network, disk I/O at production scale, GC under sustained load).
- **Benchmark infrastructure exists:**
  - `onde-protocol/benchmarks/` — JMH microbenchmarks (hot crypto / hash / merkle paths)
  - `onde-store/benchmarks/scripts/` — `store-write-throughput.sh`, `verify-throughput.sh`
  - `onde-witness/benchmarks/` — docker-compose for benchmark harness
  - `onde-protocol/benchmarks/perf-regression.yml` — PR-gate JMH regression check (D5)
- **Memory pressure incident section** (operations.md §12) is well-developed: rule-of-thumb `-Xmx ≤ 50% of container limit`, heap-dump procedure, diagnostic steps.
- **Disk-usage management** is well-developed: `DiskSpaceGuard` with WARNING (>0.9) and BLOCKED (>0.99) transitions; documented in operations.md §9.
- **Capacity-planning guidance** present: "minimum 100 GiB per node," "2× retention buffer."

## Gaps surfaced

### Gap 16.1: No measured single-node throughput baseline

**Location:** `performance.md` is all PLACEHOLDERs. The only measured number is the in-JVM 3-node coordination baseline (LAUNCH.06 Item 7), which explicitly disclaims it is NOT real-hardware and NOT customer-publishable.

**Reality:** Aryamind does NOT have a number to give a prospect asking "what throughput should I plan for on a c5.xlarge?" The honest answer is "we have an in-JVM order-of-magnitude estimate; real-hardware numbers require operator-run benchmarks." For a forensic-accounting CTO comparing vendors, the absence of measured numbers is a credibility hit.

**Severity:** **Medium-High** for the target buyer profile. Already-deferred per LAUNCH.06's four-execution-gaps deferral (Item 7 companion). Repeated here for completeness.

**Customer-impact:** Sales-stage friction. Pilot proposals lean on "we'll measure on your hardware during week 1" — true but harder-to-position than "production-ready: X writes/sec p99 < Y ms on c5.xlarge."

**Effort to close:** Per the LAUNCH.06 Item 7 companion-deferral, four execution gaps block today (loadgen source absent, Store image build, /health endpoint, env-var adapter). Closing these is half-week of code + benchmark-run-on-real-hardware work. Operator-only ("Aryamind doesn't own real benchmark hardware yet"); blocked on infrastructure provisioning.

**Proposed disposition:**
- Already deferred per LAUNCH.06; tracked in findings.md.
- Option 1 (close, A): Pull forward — Aryamind provisions a benchmark-grade host, fixes the four execution gaps, runs the baseline. ~1-2 weeks operator + ~1 week code.
- Option 2 (defer): Current state. Pilot customers see "we measure on your hardware" framing.
- Option 3 (document only): N/A; already documented as deferral.

---

### Gap 16.2: No SDK-side latency characterization

**Location:** `performance.md` covers Witness throughput and Store write/read throughput, but the SDK's contribution to end-to-end latency (signing time, network round-trip, resilience-kit retry overhead) is uncharacterized.

**Reality:** Customer integration question: "When I call `producer.send(event)` from my Spring service, how long does that take in the typical case?" Today: order-of-magnitude estimate based on architecture review.

**Severity:** **Low-Medium.** SDK is in-process per D54.7 — latency is bounded by signature time + gRPC marshalling, easy to estimate but not measured. Customer-impact varies: high-throughput producers care; low-rate event sources don't.

**Effort to close:**
- A (1-2h): Add a JMH benchmark to `onde-sdk-java/src/jmh/` that times the `producer.send → EventSigner.sign → return` path. Capture p50/p95/p99. Document in performance.md.
- B (defer): Operator-run during pilot.

**Proposed disposition:**
- Option 1 (close, A): Cheap; useful data for Discovery conversations.
- Option 2 (defer): Acceptable.
- Option 3 (document only): A.

---

### Gap 16.3: No disk-growth-rate characterization

**Location:** `performance.md` doesn't quantify "X events @ Y bytes per event → Z bytes per day on disk including RocksDB amplification."

**Reality:** Customer capacity-planning question: "If I emit 50,000 events/day at 1 KB each, what's the disk burn?" The honest answer requires accounting for: raw payload (50 MB/day), Merkle tree overhead (~30%), RocksDB amplification (~2-3× under typical workloads), TSA-anchor entries (small but periodic), node-trust log entries (small).

Today: customer estimates from "100 GiB recommended for 30-day retention" — a single number with no formula.

**Severity:** **Low-Medium.** Customer-impact: capacity plans either over-provision (waste) or under-provision (hit disk-guard BLOCKED).

**Effort to close:**
- A (2-3h): Run the existing `store-write-throughput.sh` benchmark for N events; measure `du -sh <dataDir>` ratio to raw payload size. Document the amplification factor in performance.md.
- B (1h): Document the theoretical factors (Merkle overhead, RocksDB amplification) without measurement.

**Proposed disposition:**
- Option 1 (close, A or B): Useful pilot-quality-of-life.
- Option 2 (defer): Acceptable.
- Option 3 (document only): B.

---

### Gap 16.4: No GC tuning recommendations beyond `-Xmx`

**Location:** operations.md §12 covers `-Xmx` tuning rule-of-thumb. But Onde Store runs on `eclipse-temurin:21-jre-jammy` with default GC (G1) — no explicit recommendation for ZGC, no documentation of GC-mode trade-offs for the read-heavy / write-heavy workload mix.

**Reality:** For a low-latency forensic-grade application, ZGC (low-pause-time collector, available in JDK 17+) may be a better fit than G1 (default in JDK 21). The default works fine for v0.1.0 pilot scale; a customer running at the upper end of the throughput envelope may want ZGC.

**Severity:** **Low.** Operators familiar with JVM tuning know to consider ZGC; novices won't.

**Effort to close:**
- A (30 min): Add to operations.md §12 or to a `performance-tuning.md`: "Default JVM is G1GC; for sustained throughput > 5000 events/sec/node, consider `-XX:+UseZGC -XX:+ZGenerational`. Quantify with your benchmark."

**Proposed disposition:**
- Option 1 (close, A): Cheap polish.
- Option 2 (defer): Acceptable.
- Option 3 (document only): A.

---

### Gap 16.5: Witness has no measured throughput numbers (PLACEHOLDER-only)

**Location:** `performance.md` Witness section ("~5,000 events/sec, 1 partition / ~30,000 events/sec, 10 partitions / ~250,000 events/sec, 10 Witnesses (HA)") is PLACEHOLDER.

**Reality:** Same as Gap 16.1 but for Witness. Witness benchmarks exist (`onde-witness/benchmarks/`) but no published results.

**Severity:** **Medium.** Same buyer-profile credibility hit.

**Effort to close:** Operator-run benchmark against measured hardware. ~1-2 days.

**Proposed disposition:**
- Folded into LAUNCH.06 Item 7 deferral framing (real-hardware benchmarks are operator-action).
- Option 1 (close): Operator-provisioned hardware, run the existing `onde-witness/benchmarks/` harness, publish.
- Option 2 (defer): Current state.

## Dimensions not audited within D16

Within 20-min budget: did NOT inspect:
- Existing `onde-protocol/benchmarks/` JMH microbenchmark results (committed at `benchmarks/baseline/microbench.json` per the perf-regression workflow — D5 noted)
- `verify-throughput.sh` script accuracy / measurement methodology
- Whether the `perf-regression.yml` CI gate is actually-passing today (D5 didn't query CI history)
- Network-bound perf characterization (replication ack roundtrip vs. one-way latency)

## Summary

D16 surfaces **2 Medium-High gaps (16.1 + 16.5 — real-hardware benchmark numbers missing, already-deferred per LAUNCH.06)**, **3 Low-Medium gaps (16.2 SDK latency, 16.3 disk-growth, 16.4 GC tuning)**.

The perf surface is reflective of the audit pattern: framing is honest (PLACEHOLDER caveats), infrastructure exists (benchmarks/ + perf-regression CI), but real-hardware numbers are operator-action-blocked. The four-execution-gaps that block the full docker bench harness (per LAUNCH.06) are the gating factor; closing them is operator-infrastructure work, not Claude-code work.

Notable positive observation: performance.md's "PLACEHOLDER" honesty is the right framing for v0.1.0. It avoids the alternative (made-up numbers that age badly) while still giving prospects a ballpark.
