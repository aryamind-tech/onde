# Onde Performance Reference

> **All numbers in this document are PLACEHOLDERS — indicative only,
> derived from architecture review and order-of-magnitude estimates,
> not from measured runs.** Each table is annotated to that effect.
> Operators must run the benchmark suites to obtain the actual numbers
> for their hardware and workload. See "How to reproduce" below.
>
> When a real benchmark run lands, replace the relevant table values
> and remove the "indicative" note for that section. The "What affects
> performance" / "What does NOT" sections are architectural claims that
> hold regardless of absolute numbers and need no PLACEHOLDER caveat.

These numbers, once measured, come from controlled benchmarks.
Production performance depends on hardware, network, and workload
characteristics. Use them as ballpark expectations, not guarantees.

---

## Onde Witness throughput

> **Indicative; actual numbers from operator-run benchmarks.** The
> values below are architectural estimates pending real
> [`witness-throughput`](../../onde-witness/benchmarks/) runs.

Reference setup: 3-broker Kafka cluster (KRaft), 1 Witness instance,
c5.large equivalent (2 vCPU, 4 GiB RAM), 1 KB events.

| Workload                                       | Sustained throughput (PLACEHOLDER) |
|------------------------------------------------|------------------------------------|
| 1 KB events, 1 partition, 1 Witness            | ~5,000 events/sec                  |
| 1 KB events, 10 partitions, 1 Witness          | ~30,000 events/sec                 |
| 1 KB events, 10 partitions, 10 Witnesses (HA)  | ~250,000 events/sec                |

End-to-end latency (Kafka enqueue → event present in a sealed `.owp`),
PLACEHOLDER target: p99 < 5 s under sustained load.

---

## Onde Store throughput

> **Indicative; actual numbers from operator-run benchmarks.** The
> values below are architectural estimates pending real
> [`store-write-throughput`](../../onde-store/benchmarks/) runs.

Reference setup: 3-node Store cluster, c5.xlarge equivalent (4 vCPU,
8 GiB RAM), synchronous replication, 1 KB payloads.

| Operation                  | Throughput (PLACEHOLDER) | p99 latency (PLACEHOLDER) |
|----------------------------|--------------------------|---------------------------|
| Write (1 KB payload)       | ~5,000/sec/node          | < 50 ms                   |
| Read (single event by id)  | ~50,000/sec/node         | < 10 ms                   |
| Range query (1,000 events) | ~500/sec/node            | < 100 ms                  |

Replication overhead (PLACEHOLDER): roughly 20 % CPU and a single-digit
% throughput cost per additional sync replica beyond the primary, on
typical low-latency cloud LANs.

---

## Onde Verify throughput

> **Indicative; actual numbers from operator-run benchmarks.** The
> values below are architectural estimates pending real
> [`verify-throughput`](../../onde-store/benchmarks/) runs.

Reference setup: single CPU core, `.owp` files containing 1,000 events
of 1 KB each.

| File size                  | Verification time (PLACEHOLDER) |
|----------------------------|---------------------------------|
| 1 KB events × 1,000        | ~50 ms                          |
| 1 KB events × 10,000       | ~500 ms                         |
| 1 KB events × 100,000      | ~5 s                            |

Verification is CPU-bound (signature + Merkle inclusion). It scales
near-linearly with cores when verifying multiple files in parallel.

---

## Microbenchmark reference (per-operation)

> **Indicative; actual numbers from operator-run JMH benchmarks.** See
> [`onde-protocol/BENCHMARKS.md`](../../onde-protocol/BENCHMARKS.md)
> to reproduce.

Reference setup: single CPU core, JDK 21, JMH default forks/iterations.

| Operation                              | Throughput (PLACEHOLDER) |
|----------------------------------------|--------------------------|
| ECDSA P-256 sign (1 KB payload)        | ~3,000 ops/sec           |
| ECDSA P-256 verify (1 KB payload)      | ~6,000 ops/sec           |
| SHA-256 chain hash (1 KB payload)      | ~500,000 ops/sec         |
| Merkle tree build (10,000 leaves)      | ~50 ms                   |
| Merkle inclusion proof gen (10K)       | < 1 ms                   |
| Merkle inclusion proof verify (10K)    | < 0.1 ms                 |

ECDSA dominates the producer write path and the verifier read path —
it is the fastest place to look when investigating throughput
regressions.

---

## Cross-implementation parity

The Java verifier and the WASM verifier produce **byte-identical
results** for the same input (this is a correctness invariant, not a
performance claim — see the Verify spec). Performance differs:

> **Indicative; pending cross-implementation benchmark.**

- WASM ECDSA verification is typically 2–3× slower in absolute time
  than the JVM equivalent (driven by browser/runtime crypto).
- SHA-256 hashing is comparable (within ~30 %) on modern engines that
  expose hardware-accelerated digests.
- Merkle math is comparable; CPU bound on both sides.

---

## What affects performance

These are **architectural** claims and hold regardless of the absolute
numbers above:

- **Event payload size.** Hash and signature work scale with payload
  bytes; expect roughly linear increase in per-event CPU.
- **Network latency between Store nodes.** Synchronous replication
  pays the round-trip on every write. A 5 ms RTT adds ~5 ms p50 to
  every write.
- **Disk speed.** RocksDB compaction can become the bottleneck on
  slow storage, especially under bursty write load. SSD strongly
  recommended.
- **CPU core count for ECDSA.** Signing and verification are
  CPU-bound; per-event work parallelises well across producers and
  verifiers respectively.
- **Kafka consumer group rebalancing.** Witness throughput dips
  briefly during rebalance events; expected behaviour.
- **`.owp` segment size policy.** Larger segments amortise per-segment
  Merkle work but increase recovery time after a crash.
- **TLS overhead.** Mutual TLS to Store nodes adds small but
  measurable latency to every write; budget ~1 ms p50 over a quiet
  LAN.

## What does NOT significantly affect performance

- **Number of producers** (within reason — well below the broker
  partition count). Onde events are independent at the protocol layer.
- **Schema complexity.** Event payloads are opaque to Onde; the
  producer-supplied schema hash is a fixed-size 32 bytes regardless of
  what schema it represents.
- **Verification frequency.** Verifiers are read-only and never touch
  the producer or Store write path.
- **Total chain length on the read path** for a single inclusion
  proof. Inclusion proofs are O(log N) in segment size, not O(chain).
- **Number of verifiers attached to the same `.owp` corpus.** Verify
  is a stateless read; verifiers do not contend.

---

## How to reproduce

This document quotes results from three benchmark suites. To regenerate
real numbers from your own hardware:

1. **Microbenchmarks** (per-operation, JMH): see
   [`onde-protocol/BENCHMARKS.md`](../../onde-protocol/BENCHMARKS.md).
   Run with `mvn -P jmh test-compile exec:java`.
2. **Component benchmarks** (Witness ingest, Store write, verify
   throughput): see
   [`onde-store/benchmarks/`](../../onde-store/benchmarks/) and
   [`onde-witness/benchmarks/`](../../onde-witness/benchmarks/).
   Each ships a docker-compose stack and a driver script.
3. **End-to-end pipeline**: see
   [`onde-witness/benchmarks/e2e/`](../../onde-witness/benchmarks/e2e/).

All benchmark drivers emit results conforming to the v1 envelope at
[`onde-store/benchmarks/schema.json`](../../onde-store/benchmarks/schema.json),
so a single reporting tool can ingest results from any suite.

When publishing your own numbers, please follow the hygiene guidance
in `BENCHMARKS.md`: dedicated host, frequency scaling disabled, at
least three runs aggregated, server-class hardware (not a laptop).
