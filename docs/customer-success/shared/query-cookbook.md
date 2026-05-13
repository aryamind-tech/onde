# Query API Cookbook

Practical recipes for the `OndeQueryService` RPCs. See
`onde-store/docs/query-api.md` for the full contract and error-code
table. Every snippet below is the Java SDK shape; the proto definitions
in `io.onde.proto.query` generate equivalent stubs for any gRPC-capable
language.

The seven RPCs cover the common patterns:

| Pattern | RPC |
|---|---|
| All events of type X in time window | `QueryByEventType` |
| All events with producer_seq in range | `QueryBySequence` |
| All events under schema H in time window | `QueryBySchema` |
| Intersection of any two of the above | `QueryComposed` |
| Count without fetching hashes | `CountByEventType` / `CountBySequence` / `CountBySchema` |

All seven respect:

- `producer_id` routing (primary-only in v0.1.x)
- cursor-based pagination (opaque, `[1B version][1B rpc][raw key]`)
- `expand_payload` flag (query RPCs only — Count returns a scalar)

---

## Recipe 1 — Recent payment events with full payload

"Give me the 100 most-recently-indexed `payment.processed` events,
with their full payloads, for dashboard rendering."

```java
ManagedChannel channel = NettyChannelBuilder
    .forAddress("primary.example.com", 9091)
    .useTransportSecurity()
    .build();
OndeQueryServiceGrpc.OndeQueryServiceBlockingStub stub =
    OndeQueryServiceGrpc.newBlockingStub(channel);

QueryEventsResponse page = stub.queryByEventType(
    QueryByEventTypeRequest.newBuilder()
        .setProducerId("payments")
        .setEventType("payment.processed")
        .setFromHlc(t1)
        .setToHlc(t2)
        .setPageSize(100)
        .setExpandPayload(true)   // saves a round-trip vs hash-only + Pull
        .build());

for (OndeEventProto ev : page.getEventsList()) {
    Payment p = Payment.parseFrom(ev.getPayload());
    // render in dashboard
}
```

**Why `page_size=100` here:** with `expand_payload=true` each response
event carries the full envelope (payload + signature + chain metadata).
At ~1 KB per event, page=100 produces ~100 KB responses — well within
the gRPC 4 MiB default frame. Larger pages risk hitting the client-
side inbound limit.

---

## Recipe 2 — Count events of a type in the current quarter

"How many `audit.completed` events landed between 2026-04-01 and
2026-06-30?"

```java
long fromHlc = hlcOf(LocalDate.of(2026, 4, 1));
long toHlc   = hlcOf(LocalDate.of(2026, 6, 30));

CountResponse r = stub.countByEventType(
    CountByEventTypeRequest.newBuilder()
        .setProducerId("compliance")
        .setEventType("audit.completed")
        .setFromHlc(fromHlc)
        .setToHlc(toHlc)
        .build());

System.out.println("Q2 audits: " + r.getCount());
```

The Count RPCs return a scalar without ever materialising hash bytes
on the wire. They are the right choice for monitoring dashboards,
quota enforcement, and rollup reports where the answer is a number,
not a list of events.

---

## Recipe 3 — Combined filter: events of type X under schema Y

"Give me all `payment.processed` events that use schema version 2
(`schema_hash = ...`), so I can verify the schema migration cleanly
landed."

```java
QueryEventsResponse page = stub.queryComposed(
    QueryComposedRequest.newBuilder()
        .setProducerId("payments")
        .setFirst(
            Filter.newBuilder()
                .setEventType(
                    EventTypeFilter.newBuilder()
                        .setEventType("payment.processed")))
        .setSecond(
            Filter.newBuilder()
                .setSchema(
                    SchemaFilter.newBuilder()
                        .setSchemaHash(ByteString.copyFrom(schemaV2Hash))))
        .setPageSize(500)
        .build());
```

The server runs each dimension separately, intersects in-memory, and
returns the matching event hashes sorted by HLC. If either dimension
matches more than 100 000 events the RPC returns `RESOURCE_EXHAUSTED`
— add a tighter time window to narrow.

Pair with `expand_payload=true` if you need the payloads; same page
size guidance applies (50–100 with expand_payload).

---

## Recipe 4 — Pagination loop with cursor

"Drain all events of a type, page by page, into a local file."

```java
ByteString cursor = ByteString.EMPTY;
while (true) {
    QueryEventsResponse page = stub.queryByEventType(
        QueryByEventTypeRequest.newBuilder()
            .setProducerId(producerId)
            .setEventType("metric.collected")
            .setFromHlc(0L)
            .setToHlc(Long.MAX_VALUE)
            .setPageSize(1000)
            .setCursor(cursor)
            .build());
    appendToFile(page.getEventHashesList());
    if (page.getNextCursor().isEmpty()) break;
    cursor = page.getNextCursor();
}
```

The cursor is opaque — never decode or modify it. Clients that store
the cursor between sessions get a future-proof seek point: the server
prepends a 1-byte version byte so future key-layout changes invalidate
stale cursors cleanly (with `INVALID_ARGUMENT`).

Concurrent writes during a sweep may produce events at higher HLCs
than the cursor's last-seen HLC; those events appear in subsequent
pages (correct, LSM-weakly-consistent semantics). Events at HLCs
already passed are never re-emitted in the same scan.

---

## Recipe 5 — Range query by sequence (compliance reconciliation)

"Reconcile our internal ledger against Onde for batch IDs 10 000
through 10 099."

```java
QueryEventsResponse page = stub.queryBySequence(
    QueryBySequenceRequest.newBuilder()
        .setProducerId("batch-ingest")
        .setFromSeq(10_000L)
        .setToSeq(10_099L)
        .setPageSize(100)
        .setExpandPayload(true)
        .build());

assertEquals(100, page.getEventsCount());
for (OndeEventProto ev : page.getEventsList()) {
    reconcileWithLedger(ev);
}
```

`producer_seq` is monotonic per-producer. Sequence ranges are the
right primitive when your downstream consumer is processing-rate-
bound (compliance batches, ETL windows) rather than wall-clock-bound.

---

## Recipe 6 — Conditional fetch: count first, then page

"Only run the expensive paginated drain if there are more than 10 events
in scope."

```java
CountResponse c = stub.countByEventType(
    CountByEventTypeRequest.newBuilder()
        .setProducerId("payments")
        .setEventType("payment.flagged")
        .setFromHlc(t1)
        .setToHlc(t2)
        .build());

if (c.getCount() < 10) {
    return; // not worth a paginated drain
}

// proceed with the QueryByEventType pagination
```

This pattern is cheap because `CountByEventType` skips value
materialisation — it's a keys-only RocksDB iteration.

---

## Error handling reference

| Status | When | Client action |
|---|---|---|
| `INVALID_ARGUMENT` | empty event_type, inverted range, page_size > 1000, malformed cursor, cursor RPC mismatch, same-kind filters on QueryComposed | Fix the request |
| `NOT_FOUND` | `producer_id` doesn't match the producer served by this node | Re-discover the primary; node may have failed over |
| `FAILED_PRECONDITION` | Producer has no attached `IndexManager` | Operational issue — the server is misconfigured |
| `RESOURCE_EXHAUSTED` | `QueryComposed` dimension > 100 000 hashes | Narrow the filter and retry |
| `UNAVAILABLE` | Node is a backup | Re-discover the primary |
| `INTERNAL` | Unexpected | Retry; surface to operator if persistent |

---

## Performance baselines

Single-machine in-JVM measurements (operational telemetry, not SLA —
pin per pilot from representative hardware):

- `QueryByEventType` / corpus = 10 K / page = 100 → p99 ≈ 3.3 ms
- Full sweep 10 K events at page=1000 → ≈ 387 ms wall (≈ 25 800
  events/s)
- `expand_payload=true` adds ~5–15 ms at corpus = 10 K
- `CountBy*` over a narrow HLC range → sub-millisecond
- `QueryComposed` (event_type × schema) on 1 K-event corpus → low ms

See `onde-store/benchmarks/query-baseline.md` for the full methodology
and tables.
