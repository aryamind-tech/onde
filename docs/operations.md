# Onde — Operations Reference

Operator-facing reference for the metrics, health states, and failure modes a deployed Onde
node exposes. Maintained as part of prompt 02.10 ("Close All Gaps from Failure Scenario Audit").

This document is the source of truth for what each metric means, when it fires, and what an
operator should do about it. Code paths in `onde-core` and `onde-server` are responsible for
publishing the values; this document describes how to read them.

---

## 1. Metric reference

All metrics are tagged with `node_id`. Replication metrics additionally carry `producer_id`,
`shard_id`, and `backup_node_id`. Coordination metrics carry `producer_id` where applicable.

### 1.1 Storage / disk

| Metric                                  | Type   | Source                                       | Meaning                                                                                                                          |
| --------------------------------------- | ------ | -------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| `onde.disk.usage_ratio`                 | Gauge  | `DiskSpaceGuard`                             | Used / total bytes of the data directory's filesystem. Range `[0.0, 1.0]`.                                                       |
| `onde.disk.free_bytes`                  | Gauge  | `DiskSpaceGuard`                             | Free bytes on the data directory's filesystem.                                                                                   |
| `onde.disk.status`                      | Gauge  | `DiskSpaceGuard`                             | `0=OK`, `1=WARNING` (≥ 95% full), `2=BLOCKED` (≥ 99% full — writes refused).                                                     |

### 1.2 Node health

| Metric                                  | Type   | Source                                       | Meaning                                                                                                                          |
| --------------------------------------- | ------ | -------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| `onde.node.health_mode`                 | Gauge  | `NodeHealthState`                            | `0=OPERATIONAL`, `1=READ_ONLY` (corruption detected), `2=FAILED` (unrecoverable, e.g. RocksDB I/O error). One-way transitions.   |
| `onde.metadata.active_set.gap_count`    | Gauge  | `OndeNodeServer` startup audit (T0 02.08b)   | Number of events in the recent window that lack active-set metadata. Non-zero blocks proof generation for those events.          |

### 1.3 Replication

| Metric                                       | Type   | Source                            | Meaning                                                                                                                                                |
| -------------------------------------------- | ------ | --------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `onde.replication.in_flight_count`           | Gauge  | `ReplicationStreamClient`         | Replication events sent to the tagged backup but not yet acked. Persistent non-zero during steady-state writes ⇒ backup has stalled.                   |
| `onde.replication.hash_mismatch.count`       | Gauge  | `BackupNodeServiceImpl`           | Events received whose wire-stamped `hash` did not match the recomputed SHA-256 preimage. Non-zero suggests in-flight corruption or a malicious upstream. |

### 1.4 Coordination

| Metric                                                         | Type   | Source              | Meaning                                                                                                                                     |
| -------------------------------------------------------------- | ------ | ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| `onde.coordination.etcd.reachable`                             | Gauge  | `EtcdCoordinator`   | `1` if the most recent synchronous etcd RPC succeeded, `0` otherwise. Per T29 a `0` does not freeze the data plane; it only blocks joins / ring changes / promotions. |
| `onde.coordination.etcd.last_success_age_seconds`              | Gauge  | `EtcdCoordinator`   | Seconds since the last successful etcd RPC. Growing while `reachable=0` ⇒ sustained partition.                                              |
| `onde.coordination.promoter.etcd_unavailable_retries`          | Gauge  | `BackupPromoter`    | Number of poll ticks where the promoter could not reach etcd to claim primary ownership. Climbing during a suspected failover ⇒ blocked promotion. |

### 1.5 Hybrid Logical Clock

| Metric                                  | Type   | Source                | Meaning                                                                                                                          |
| --------------------------------------- | ------ | --------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| `onde.hlc.physical_skew_nanos`          | Gauge  | `HybridLogicalClock`  | Most recent `(HLC physical millis - wall millis) * 1e6`, in nanoseconds. Persistently large positive ⇒ wall-clock drifting slow. |
| `onde.hlc.backward_jump_count`          | Gauge  | `HybridLogicalClock`  | Wall-clock backward jumps observed. Each NTP step-correction or VM live-migration that lands in the past adds one.                |

---

## 2. Failure modes & operator actions

### 2.1 Disk full (`onde.disk.status == 2`)

**Symptoms:** writes return `RESOURCE_EXHAUSTED: DISK_FULL`. Backups receiving replication
also refuse new events with the same status (Gap A — backup parity).

**Action:** free space on the data directory's filesystem or extend it. The guard checks
on its own polling cadence (default 30 s); writes resume automatically once `usage_ratio`
drops below the warning threshold.

### 2.2 Segment corruption (`onde.node.health_mode == 1`)

**Symptoms:** a CRC mismatch was detected on read; the node has demoted itself to
`READ_ONLY`. Pulls continue to work; appends return `FAILED_PRECONDITION:
NODE_NOT_WRITABLE`.

**Action:** inspect the node's journal for the corruption log line. The mode is one-way —
restart the process after operator inspection to reset to `OPERATIONAL`. Failover the
primary role to a healthy replica before restart if writes are time-sensitive.

### 2.3 Storage failure (`onde.node.health_mode == 2`)

**Symptoms:** an unrecoverable RocksDB exception (I/O error, exhausted FDs, corrupt DB) was
caught on the append path. The node has escalated to `FAILED` (Gap B). Appends return
`INTERNAL: node entered FAILED mode`. Pulls still work.

**Action:** the underlying disk or DB is broken. Provision a replacement node, drain the
chain via pulls, then retire the failed node. `FAILED` is a terminal state; restart will
not recover automatically.

### 2.4 Replication stalled (`onde.replication.in_flight_count > 0` for > grace period)

**Symptoms:** the primary's pending-acks count is climbing on a particular backup. The
GracePeriodManager will trip into `DEGRADED` after the configured grace window, then into
`WRITE_BLOCKED` if the issue is not resolved.

**Action:** check the backup's own metrics — is it also `disk.status == BLOCKED`,
`health_mode > 0`? Restart the backup if it has hung. Stream resumption is automatic once
the backup acks again.

### 2.5 Hash mismatch on receive (`onde.replication.hash_mismatch.count > 0`)

**Symptoms:** a backup recomputed an event's preimage SHA-256 and got a different value
than the wire-stamped `hash`. The event was rejected. Either in-flight network corruption
(rare under TLS + gRPC framing) or a malicious upstream forging events.

**Action:** investigate the link between primary and backup. If the count climbs steadily,
treat as a security incident: capture network logs, verify the primary's signing key
fingerprint via the operator key registry, consider a fenced handover.

### 2.6 etcd partition (`onde.coordination.etcd.reachable == 0`)

**Symptoms:** existing producers continue to write and replicate (per T29) — the data
plane is unaffected. New backup joins, active-set reconfigurations, and primary promotions
are blocked.

**Action:** restore etcd connectivity. If a primary has died during the partition, the
`promoter.etcd_unavailable_retries` counter on the surviving backups will be climbing; once
etcd recovers, the next poll tick will promote.

### 2.7 Wall-clock anomaly (`onde.hlc.backward_jump_count` increasing)

**Symptoms:** the host's wall clock has stepped backwards. The HLC's monotonic invariant
is preserved (it never regresses), but durations measured against wall time become
unreliable for the affected interval.

**Action:** check NTP. The HLC will continue producing strictly-increasing values via the
logical counter; expect `physical_skew_nanos` to spike positive until wall catches up.

---

## 3. Health-mode escalation paths

```
                       segment CRC fail              CasStore I/O fail
   OPERATIONAL  ────────────────────────►  READ_ONLY  ─────────────────►  FAILED
        ▲                                       ▲                            │
        │                                       │ (escalation only;          │
        │                                       │  one-way)                  │
        └─── process restart + operator inspection ──────────────────────────┘
```

- `OPERATIONAL` — happy path. Writes accepted, reads accepted.
- `READ_ONLY` — fired by `OndeSegment` corruption listeners. Reads still served so
  consumers can drain the chain to a healthy replica.
- `FAILED` — fired by `OndeNodeServiceImpl.append` when `CasStore.compareAndSwap` raises
  `CasStoreException`. Terminal: requires process restart and operator inspection.

Both transitions emit a stderr log line (`[node-health] entering ...`) and trigger any
listeners registered via `NodeHealthState.onModeChange`.

---

## 4. Spec invariants this document references

- **I1** — no acked event is lost on primary loss.
- **I2** — no chain break in any committed log; `parent_hash` chain is continuous and
  append-only (enforced on the receive side by `ProducerContext.appendReplicatedEvent`).
- **I4** — no fork: only one valid generation of the primary per `producerId/shardId`.
- **I-3N-1** — REGIONAL durability requires acks from ALL backups in the active set, not a
  one-of-N quorum.
- **I-AS-3** — every appended event's active-set metadata matches the current generation.

See `docs/onde_technical_spec.docx` for the full invariant set.
