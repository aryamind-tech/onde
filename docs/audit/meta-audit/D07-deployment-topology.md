---
name: Meta-Audit D7 — Deployment topology variations
description: What deployment shapes v0.1.0 actually supports vs what docs imply
type: audit
---

# Meta-Audit Dimension 7 — Deployment topology variations

## Recon performed

Time spent: ~30 min.

Commands:
- Enumerated `deploy/` directories in onde-store, onde-witness
- Read Store `deploy/README.md`, `docker-compose.yml`, `helm/onde-store/{Chart.yaml,values.yaml,templates/{deployment,service,configmap}.yaml}`, `systemd/onde-store.service`
- Read Store `docs/deployment.md` Phases 1-9 (single-host docker-compose, K8s helm, bare-metal systemd, validation, common failures)
- Read Store `deploy/observability/prometheus-rules.yaml`
- Enumerated Witness deploy artifacts: only `examples/sales-demo/docker-compose.yml`, `benchmarks/docker/*`, `docs/test-plans/k8s-rancher/manifests/`
- Cross-checked Witness K8s manifest probes against Witness binary HTTP listener (no listener — see D6 Gap 6.1)

## Shipped state

- **Store has 3 deployment paths shipped:** docker-compose (3-node single-host dev/pilot), Helm (K8s production-shape), systemd (bare-metal). Each is documented in `deploy/README.md` and `docs/deployment.md` (Phases 4-6).
- **Store systemd unit has security hardening defaults** (`NoNewPrivileges`, `ProtectSystem=strict`, `PrivateTmp`, runs as `onde:onde`). Good.
- **Store helm chart explicitly defers ingress/HPA/PDB/StatefulSet conversion** to 08.02, documented in chart header.
- **Store deployment.md Phase 5 has anti-affinity sample** for operators to add via values override.
- **Witness has docker-compose for sales-demo only**, plus a customer-facing K8s test-plan with manifests, plus benchmark-internal docker-compose files.

## Gaps surfaced

### Gap 7.1: CRITICAL — Store helm chart silently uses `emptyDir` instead of PVC; data lost on every pod restart

**Location:**
- `onde-store/deploy/helm/onde-store/values.yaml`:
  ```yaml
  persistence:
    enabled: true
    storageClass: ""
    size: "100Gi"
  ```
- `onde-store/deploy/helm/onde-store/templates/deployment.yaml:76-79`:
  ```yaml
  {{- if .Values.persistence.enabled }}
  - name: data
    emptyDir: {}
  {{- end }}
  ```

The values.yaml exposes `storageClass` and `size` fields. The deployment.yaml ignores both and creates an ephemeral `emptyDir: {}` volume. The chart has no PVC template (no `volumeClaimTemplates`, no PersistentVolumeClaim resource at all).

**Consequence:**
- Pod restart (OOM, node drain, version upgrade, kubectl-rollout) wipes `/var/onde` — segments, RocksDB chain state, node-trust log, signing keys.
- A 3-replica Deployment that experiences any pod restart loses the entire data set for that pod. The other 2 replicas can re-replicate ONLY if they hadn't also restarted within the replication-replay window — and the v0.1.0 operations.md §3.5 promises that recovered nodes rejoin as followers, which depends on local chain state being intact.
- The `deployment.md` Phase 5 table claims `persistence.size | 100Gi` as a tunable — the value is silently ignored.

**Severity:** **Critical.** Production-deployed Helm chart guarantees data loss on the first pod restart. Forensic-grade event chain → "your evidence is gone after a rolling upgrade."

**Customer-impact:** Any K8s pilot following the deployment.md Phase 5 walkthrough. Discovered when the customer's first pod restart wipes the chain. The "evidence-grade" wedge identity becomes uncredentialed.

**Effort to close:**
- A (4-6h): Add a real `PersistentVolumeClaim` template (or convert Deployment → StatefulSet with `volumeClaimTemplates`). Honor `persistence.storageClass` and `persistence.size`. Add a helm test that verifies the PVC binds. Update deployment.md if needed.
- B (1-2h, defer-with-disclosure): Remove `storageClass`/`size` from values.yaml; rename `persistence.enabled` to make ephemeral nature explicit (`storage.useEphemeral` or similar); document loudly in deployment.md "v0.1.0 helm chart uses emptyDir; production deployments must override with a PVC values block — sample below." This makes the gap operator-visible.
- C (defer-with-customer-disclosure): Add F-MN-style finding in `findings.md`; v0.1.x ships the proper StatefulSet+PVC chart.

**Proposed disposition:**
- Option 1 (close, A): The right shape. Maps to "08.02 StatefulSet conversion" that the chart header already promises is "deferred until 08.02." Pull it forward.
- Option 2 (close, B): Cheap stop-gap. Surfaces the gap as operator-visible warning rather than silent data loss. Acceptable interim.
- Option 3 (document only): B-shape. Acceptable but the silent-data-loss footgun stays in the chart.

---

### Gap 7.2: Store deploy/observability/prometheus-rules.yaml references metrics that are NOT implemented at v0.1.0

**Location:** `onde-store/deploy/observability/prometheus-rules.yaml`

```yaml
- alert: OndeStoreReplicationLagHigh
  expr: max by (cluster) (onde_replication_lag_seconds) > 5
```

`onde_replication_lag_seconds` is in the "Anticipated metrics — NOT implemented at v0.1.0" list per `onde-store/docs/observability/metrics.md:252+`. The alert always returns `no data`. The same file's `onde_active_set_size` is correctly the Prom-translated form of `onde.cluster.active_set_size` — implemented. So the rules file is mixed: some alerts work, some don't.

**Severity:** **Medium.** Operators wiring this rule file get silently broken alerts. Worse than no alerts: gives a false sense of monitoring coverage.

**Customer-impact:** Pilot customer's monitoring team imports prometheus-rules.yaml expecting "we're covered" — operations team finds out during the first incident that the lag alert never fired.

**Effort to close:**
- A (30 min): Rewrite prometheus-rules.yaml to use only metrics that are implemented at v0.1.0. The replication-lag concept maps to `onde_replication_in_flight_count` + `onde_replication_phi` per the metrics.md workaround section. Add a comment block at the top: "Audited against shipped metrics 2026-MM-DD; references only v0.1.0-implemented names."
- B (15 min): Annotate each rule with `# REQUIRES METRIC NOT IN v0.1.0 — see metrics.md` so operators know what works vs what doesn't.

**Proposed disposition:**
- Option 1 (close, A): The correct fix. metrics.md has the workarounds documented; transplant them into the rules file.
- Option 2 (close, B): Cheap stop-gap.
- Option 3 (document only): B-shape.

---

### Gap 7.3: Store helm chart exposes `metrics` containerPort 9090, but no listener exists

**Location:**
- `onde-store/deploy/helm/onde-store/values.yaml`: `metrics.port: 9090` ("Prometheus scrape port for the metrics endpoint (08.04)")
- `templates/deployment.yaml`: `containerPort: {{ .Values.metrics.port }}` (named `metrics`)
- `templates/service.yaml`: exposes port `metrics`

But `onde-store/docs/operations.md:29` is explicit: "Prometheus HTTP scrape endpoint on `:9090`" is in the "What does NOT exist" column.

**Severity:** **Low-Medium.** Lower than Gap 6.1 (Witness :9090 in K8s probes) because the Store helm chart has NO probes targeting this port. Pods stay running. But customers wiring Prometheus to scrape `:9090` get connection-refused, then file a "metrics broken" ticket.

**Customer-impact:** Same pattern as 6.1 but operator-visible (no CrashLoopBackOff) — operator discovers via Prometheus targets-down rather than via pod crash.

**Effort to close:**
- A (4-8h): Wire a Micrometer Prometheus exporter inside OndeNodeServer, opening JDK `HttpServer` on the configured `metrics.port`. Same general shape as Witness Gap 6.1's Option A.
- B (1-2h): Remove `metrics.port` from values.yaml; remove `metrics` port from deployment.yaml + service.yaml; remove `metrics ports 9091..9093 ditto` from deploy/README.md and the deployment.md Phase 5 references. Document Store observability as "Micrometer in-process via JMX/jcmd at v0.1.0; Prometheus exporter in v0.1.x."

**Proposed disposition:**
- Option 1 (close, A): The right long-term answer. Bundles with Gap 6.1 (both Witness and Store get a small HttpServer for /metrics + /healthz).
- Option 2 (close, B): Cheap stop-gap.
- Option 3 (document only): B-shape; align with operations.md which already discloses this honestly.

---

### Gap 7.4: Witness has no production deployment manifest

**Location:** `onde-witness/` ships:
- `examples/sales-demo/docker-compose.yml` — labeled "sales-demo," not production
- `benchmarks/docker/docker-compose.witness.yml` — internal benchmark scaffolding
- `docs/test-plans/k8s-rancher/manifests/32-witness-deployment.yaml` — test-plan-shaped, not Helm-chart-shaped

There is NO:
- Witness Helm chart (no `Chart.yaml`, no `values.yaml`)
- Witness systemd unit
- Witness production docker-compose
- Witness `deployment.md` operator guide

**Severity:** **Medium.** First Witness pilot customer wanting K8s deployment will use the K8s test-plan manifests directly. These manifests have the :9090 probe drift (Gap 6.1), no anti-affinity, no resource limits beyond example values, no production-grade defaults. Bare-metal Witness customers have no systemd unit to copy.

**Customer-impact:** Witness deployment is essentially operator-provisioned per-customer rather than from a chart. Doesn't scale beyond hand-held pilots.

**Effort to close:**
- A (8-12h): Author `onde-witness/deploy/{Dockerfile, docker-compose.yml, helm/onde-witness/, systemd/}` mirroring Store's deploy shape. Plus `onde-witness/docs/deployment.md` mirroring Store's Phases 1-9.
- B (2-4h): Slim version — author Helm chart only (most-likely K8s pilot path), document systemd + docker-compose as "manual; see config.yaml" for v0.1.0.

**Proposed disposition:**
- Option 1 (close, A): Full mirror. Realistic post-first-pilot when Witness operational maturity catches up to Store.
- Option 2 (close, B): Realistic v0.1.0 minimum (Helm chart + minimal deployment.md).
- Option 3 (defer-with-framing): Document Witness deployment as "manual / Aryamind-supported during first pilot" with a v0.1.x trigger ("second Witness pilot requests automated deploy").

---

### Gap 7.5: Store docker-compose `:9091:9090` mapping advertises a non-listener port

**Location:** `onde-store/deploy/docker-compose.yml` — each node maps `"9091:9090"`, `"9092:9090"`, `"9093:9090"` to host.

Same root issue as Gap 7.3. With no listener on container port 9090, the host-side mapping silently does nothing. The deploy/README.md:71 advertises "metrics ports 9091..9093 ditto" as if metrics are exposed.

**Severity:** **Low.** Subsumed by Gap 7.3.

**Effort to close:** Same as Gap 7.3 Option B: drop the port mapping.

**Proposed disposition:** Folded into Gap 7.3 resolution.

## Dimensions not audited within D7

Within 30-min budget: did NOT inspect:
- Whether the Store helm chart works on OpenShift (security-context restrictions, SCCs)
- Whether the docker-compose works on Apple Silicon (linux/amd64 image platform)
- Cloud-specific manifests (EKS-specific IAM, AKS-specific identity, GKE-specific workload identity) — none shipped, but customer asks may surface
- Witness `examples/sales-demo/docker-compose.yml` for accuracy

## Summary

D7 surfaces **1 Critical gap (7.1 — helm chart silent data loss via emptyDir-instead-of-PVC)**, **1 Medium gap (7.2 — prometheus-rules references unshipped metrics)**, **1 Medium gap (7.4 — Witness has no production deployment artifact)**, **1 Low-Medium gap (7.3 — Store :9090 over-claim, same class as 6.1)**, and **1 Low gap (7.5 — docker-compose port-mapping cosmetic)**.

Gap 7.1 is the dimension's standout. It is structurally identical to Gap 6.1 (drift between deploy artifact and shipped code) but with worse customer-impact (data loss vs. crash-loop). Both are exactly the iteration-pattern gap LAUNCH.07 was scoped to surface.
