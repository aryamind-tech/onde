---
name: Meta-Audit D11 — Observability + monitoring integration
description: Metrics export, health endpoints, tracing, customer-facing observability docs
type: audit
---

# Meta-Audit Dimension 11 — Observability + monitoring integration

## Recon performed

Time spent: ~20 min.

Commands:
- `grep -rn "/health|/healthz|/livez|/readyz|HealthCheck"` in Store + Witness mains
- `grep -rln "OpenTelemetry|opentelemetry|Span\\b|tracer\\b"` in mains
- Read `onde-store/docs/observability/logging.md` (164 lines, 11 sections)
- `grep -rn "JvmGcMetrics|JvmMemoryMetrics|JvmThreadMetrics|ProcessorMetrics"` in mains
- Read logging.md "Tracing — NOT shipped at v0.1.0" section
- Read logging.md "Important events to monitor" table

## Shipped state

- **No HTTP health endpoints (`/health`, `/livez`, `/readyz`)** — confirmed in code; operations.md §"v0.1.0 surface" lists them as "What does NOT exist."
- **No OpenTelemetry tracing** — explicitly disclosed in logging.md (no dep, no Tracer/Span calls, no observability.tracing config). Customer wiring path documented.
- **No JVM metrics binding** — `JvmGcMetrics`, `JvmMemoryMetrics`, `JvmThreadMetrics`, `ProcessorMetrics` are NOT registered. metrics.md "Metric counts at v0.1.0" notes "no histograms or timers at v0.1.0."
- **logging.md is comprehensive** (164 lines, 11 sections): format conventions, slf4j-simple + System.err.printf hybrid, bracketed-tag taxonomy (8 prefixes: `[license]`, `[telemetry]`, `[mtls]`, `[time-anchoring]`, `[startup-audit]`, `[node-health]`, `[disk-guard]`, `[mbrm]`), log levels, important-events-to-monitor table, tracing explicit-not-shipped section, log aggregation patterns per deploy path, structured-logger swap instructions.
- **The bracketed-tag pattern is excellent for log-aggregator stream-grouping** — `index=onde "[disk-guard]" "BLOCKED"` style recipes.

## Gaps surfaced

### Gap 11.1: No JVM metrics binding by default

**Location:** No `JvmGcMetrics().bindTo(registry)`, etc. in OndeNodeServer or BackupNodeServer.

**Reality:** Operators want JVM GC pauses, heap usage, thread counts, classloader counts. These are first-class Micrometer bindings that take ~5 lines of code to wire. Customers running production Java services expect them; their absence will be the first observation in any pilot ops review.

**Severity:** **Low-Medium.** Operators can wire them manually (instructions implicit in metrics.md "Wiring an external scrape endpoint" — operator's exporter wires whatever Micrometer registry they want). But the friction is unnecessary.

**Customer-impact:** Pilot operations team has to glue together JVM metrics from JMX or add their own binding. Friction.

**Effort to close:**
- A (1-2h): Bind `JvmGcMetrics`, `JvmMemoryMetrics`, `JvmThreadMetrics`, `ProcessorMetrics`, `UptimeMetrics` in OndeNodeServer's bundled meter registry. Document in metrics.md as auto-wired. Mirror in Witness.
- B (30 min): Document in metrics.md / operations.md a one-liner snippet for operators to add at their exporter wiring point.

**Proposed disposition:**
- Option 1 (close, A): Cheap; auto-wires what every Java service expects.
- Option 2 (close, B): Cheaper; defers to operator wiring.
- Option 3 (document only): B-shape.

---

### Gap 11.2: No HTTP `/healthz` endpoint

**Location:** Already counted as part of D6 Gap 6.1 (Witness K8s probe failure) and D7 Gap 7.3 (Store helm metrics port). Repeated for completeness.

**Reality:** Both Witness and Store expose no HTTP listener. K8s deployments today rely on gRPC-based liveness (Store) or no probes (Witness K8s test-plan manifest, except for the over-claimed :9090). No `/healthz` for liveness/readiness in K8s.

**Severity:** Counted in D6 Gap 6.1 (Critical for Witness) and D7 Gap 7.3 (Low-Medium for Store).

**Effort/disposition:** See D6 Gap 6.1 and D7 Gap 7.3.

---

### Gap 11.3: No OpenTelemetry tracing — disclosed but no customer-side wiring guide

**Location:** logging.md "Tracing — NOT shipped" section ends with "treat tracing as 'customer wiring' only" — but there's no actual recipe for customer wiring.

**Reality:** Customer wanting distributed tracing of "request entered SDK → producer.send → gRPC → server side → CAS write → ack" needs to wire opentelemetry-instrumentation-grpc on both client and server. Onde doesn't block trace-context propagation but doesn't help with it either.

**Severity:** **Low.** Customer's existing OTel JVM agent (Datadog APM, NewRelic, Honeycomb's Beeline) can be auto-instrumented at the JVM level without Onde-specific wiring. The gap is documentation, not code.

**Customer-impact:** A customer asking "how do we get end-to-end traces through Onde?" today gets "use OTel auto-instrumentation, we don't block context propagation." That's actually a fine answer but isn't written down.

**Effort to close:**
- A (1-2h): Author a section in logging.md (or a new `tracing.md`): "Wiring OpenTelemetry against Onde at v0.1.0." Covers: OTel JVM agent setup on producer-side JVM, OTel agent setup on Store JVM, propagation via gRPC metadata, what spans the customer will see (gRPC client send / server receive / their own producer-side application spans).
- B (15 min): Add a one-paragraph "for tracing, use OTel JVM agent" note in logging.md.

**Proposed disposition:**
- Option 1 (close, A): Comprehensive doc. ~1-2h.
- Option 2 (close, B): Cheap pointer.
- Option 3 (defer): Acceptable; customer asks drive the writeup.

---

### Gap 11.4: Witness has no observability/ directory

**Location:** Already counted in D4 Gap 4.4. Repeated for completeness.

**Severity:** Counted in D4 Gap 4.4 (Low-Medium).

## Dimensions not audited within D11

Within 20-min budget: did NOT inspect:
- Grafana dashboard JSON cell-by-cell against the actual emitted metrics (D4 sampled this; assume coherent)
- Log-aggregator example configs for ELK / Loki / Splunk / CloudWatch (logging.md mentions them as patterns; no full samples shipped)
- The SDK's exception → log mapping (does the SDK emit telemetry on remote send failures? Tying into the resilience-kit telemetry).

## Summary

D11 surfaces **1 Low-Medium gap (11.1 — no JVM metrics binding)** that's a 1-2h code addition, **1 Low gap (11.3 — no OTel customer-wiring guide)** that's a 1-2h doc, and **2 cross-references (11.2 → D6/D7, 11.4 → D4)**.

The observability story for Store is genuinely strong: 29 emitted metrics + 15 anticipated-not-implemented disclosed + bracketed-tag log convention + alerts.yaml with runbook links + grafana-dashboard.json + logging.md with stream-grouping recipes. The dimension has high doc density and low drift — exemplary among the surveyed dimensions.

The Witness side is the asymmetry: zero observability docs, the over-claimed :9090 (D6 Gap 6.1), no metrics binding wired beyond the in-process SimpleMeterRegistry. This is consistent with the overall Store-mature / Witness-less-mature pattern seen across multiple dimensions.
