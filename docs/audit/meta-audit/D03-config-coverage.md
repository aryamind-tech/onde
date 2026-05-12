---
name: Meta-Audit D3 — Configuration surface coverage
description: Bidirectional check between documented config fields and consumed config fields
type: audit
---

# Meta-Audit Dimension 3 — Configuration surface coverage

## Recon performed

Time spent: ~25 min.

Commands:
- `find */src/main -name "*Config*.java"` to enumerate config records (Store + Witness)
- Read `OndeNodeMain.Args.parse()` switch statement (lines 220-234)
- Cross-referenced against `onde-store/docs/deployment.md` §"CLI flags accepted by OndeNodeMain" table (lines 201-216)
- Cross-referenced `--license-key`/env-var table (lines 221-233)
- Cross-referenced "Config knobs surfaced through code, not flags" table (lines 235-251)
- Read Witness `WitnessServerConfig` record + `WitnessConfigLoader` (FAIL_ON_UNKNOWN_PROPERTIES = true)
- Read Witness `configuration.md` "Planned, not yet implemented" section (lines ~460-500)
- Spot-checked `telemetry`/`resilience` block doc coverage on Witness

## Shipped state

- **Store CLI flags are exhaustively documented in deployment.md and exactly match `Args.parse()`.** Direct 1:1 mapping for `--port`, `--data-dir`, `--node-id`, `--producer-id`, `--shard-id`, `--key-file`, `--tls`, `--pkcs11-*` (4 flags). Env-var table maps to flags. "Config knobs surfaced through code, not flags" table is honest about what isn't CLI-overridable yet.
- **Store has explicit "no YAML loader yet" framing** (deployment.md:252-257) listing fields anticipated in 08.02 template (`cluster.peers`, `replication.mode`, `phi_accrual.threshold`, `rocksdb.*`, `chronicle.*`, `client_auth: REQUIRED`) as not-yet-shipped.
- **Witness `WitnessConfigLoader` is strict** (`FAIL_ON_UNKNOWN_PROPERTIES = true`) — typos and stale-design YAML keys fail at startup with a clear exception. Excellent operator-safety property.
- **Witness configuration.md has a thorough "Planned, not yet implemented" section** listing: encrypted signing keys, filename templates, S3 SSE/storage-class, proof_pipeline tuning, observability runtime config, per-output rotation override, generic env-var override pattern, witness-side time_anchor stanza (F-19 removal).
- **Witness telemetry stanza** is wired into the record but is "Aryamind-managed telemetry sink. Placeholder until the endpoint is provisioned" — same pattern as Store telemetry.

## Gaps surfaced

### Gap 3.1: Witness `telemetry:` and `resilience:` blocks have inconsistent doc coverage

**Location:** `onde-witness/docs/configuration.md`

- `resilience:` block IS documented (kafka_poll example at line 216-221).
- `telemetry:` block is NOT documented as a top-level config field, even though it's accepted by the loader and has a `disabled()` default. A customer reading the doc end-to-end will not learn that telemetry is opt-in via YAML; they'd have to read `WitnessServerConfig.java`.

**Severity:** **Low-Medium.** Customers shouldn't need to set this (default disabled, "placeholder until endpoint is provisioned"). But the asymmetry (resilience documented, telemetry not) suggests a doc-pass that missed the field. A customer who finds `telemetry: { enabled: true, endpoint: ... }` in source could enable telemetry without realizing the endpoint is a placeholder.

**Customer-impact:** Operators who source-read the config record may attempt to enable telemetry against a non-existent endpoint, then file a "telemetry doesn't work" support ticket.

**Effort to close:**
- A (15-30 min): Add a `telemetry:` subsection to Witness configuration.md mirroring the `resilience:` shape, explicitly stating "disabled by default; the Aryamind endpoint is not yet provisioned." Or add it to the "Planned, not yet implemented" list.

**Proposed disposition:**
- Option 1 (close, recommended): A-shape, ~20-min doc edit. Removes the silent surface.
- Option 2 (defer): Acceptable but cheap to fix.
- Option 3 (document only): Same as Option 1.

---

### Gap 3.2: Store-side `StoreTelemetryConfig` similarly not documented as YAML/flag

**Location:** `onde-store/store-server/src/main/java/io/onde/store/telemetry/StoreTelemetryConfig.java` — `record StoreTelemetryConfig(boolean enabled, String endpoint)`.

`OndeNodeMain` instantiates `TelemetryReporter(StoreTelemetryConfig.disabled())` unconditionally (line ~89 of OndeNodeMain.java). There is NO operator-accessible way to flip telemetry on in v0.1.0 from CLI/env-var/YAML; the source comment says "Real operator opt-in arrives via the store.yaml loader landing in 08.02; for v0.1.0 the runtime always boots with telemetry off."

This is actually correctly documented in operations.md/deployment.md by omission, AND the comment in OndeNodeMain explicitly notes "telemetry always disabled in v0.1.0." So this is consistent. But the deployment.md "Config knobs surfaced through code, not flags" table (lines 241-251) does NOT list `telemetry.enabled` as one of those baked-in fields — it's silent.

**Severity:** **Low.** Behavior is consistent (telemetry stays off). The gap is that the operator doesn't see a row "telemetry: disabled (hardcoded in v0.1.0)" in the baked-in table.

**Customer-impact:** None functionally. Operators may wonder "is Onde phoning home?" without explicit doc-line confirmation.

**Effort to close:**
- A (5 min): Add a row to the "Config knobs surfaced through code, not flags" table in deployment.md: `telemetry.enabled | false (hardcoded)` with note "opt-in lands with store.yaml loader; v0.1.0 never makes outbound telemetry calls."

**Proposed disposition:**
- Option 1 (close, recommended): A-shape. Cheap polish, makes "no phone-home" provably explicit.
- Option 2 (defer): Acceptable.
- Option 3 (document only): Same as Option 1.

---

### Gap 3.3: No detected gaps for Store CLI flags (positive observation)

**Verified:** Every flag in `OndeNodeMain.Args.parse()` switch statement (lines 220-234) appears in deployment.md:201-216. Every env-var in the entrypoint table maps to a real CLI flag. PKCS#11 flags are coherently documented (mutually exclusive with `--key-file`, PIN never on CLI).

No drift in this direction.

---

### Gap 3.4: No detected gaps for Witness YAML schema vs doc (positive observation)

**Verified:** WitnessConfigLoader uses `FAIL_ON_UNKNOWN_PROPERTIES = true`, so stale-doc fields would fail-fast at startup. The doc's "Planned, not yet implemented" section explicitly cross-references this behavior. Customers cannot accidentally pass deprecated/scaffold fields without an immediate clear error.

This is a defense-in-depth pattern worth noting. Whether other configs do the same (e.g., the eventual Store YAML loader) is not in v0.1.0 scope.

---

### Gap 3.5: `OndeNodeServerConfig.defaultBundledTimeAnchoring()` endpoint list not visible to operators

**Location:** Referenced in deployment.md:247 as `timeAnchoring.endpoints | FreeTSA primary + DigiCert fallback | OndeNodeServerConfig.defaultBundledTimeAnchoring()`. Operators are told the defaults exist but cannot see the actual URLs without reading the source.

**Severity:** **Low.** Operators in restrictive-egress environments (FedRAMP, air-gapped) need to know which TSA endpoints to allowlist. The current doc tells them "FreeTSA + DigiCert" but doesn't give them the exact URLs.

**Customer-impact:** Network admins building egress allowlists may misconfigure (allowlist `freetsa.org` instead of the actual sub-path used by the client, or miss the DigiCert URL).

**Effort to close:**
- A (10-15 min): Add to deployment.md or operations.md the actual bundled TSA URLs (read them out of `defaultBundledTimeAnchoring()` source and surface as a "Egress requirements" sub-section).

**Proposed disposition:**
- Option 1 (close, recommended): A-shape. Network-admin-friendly polish.
- Option 2 (defer): Acceptable.
- Option 3 (document only): Same as Option 1.

## Dimensions not audited within D3

Within 25-min budget: did NOT inspect:
- Witness input/output type-driven sub-fields (Kafka security, S3 endpoint_override) for completeness vs the `WitnessInputResolver` / `WitnessOutputResolver` classes — would add ~20 min
- SDK config records (`OndeSdkConfig`, `ResilientEventSinkConfig`) — D54.7 says SDK is in-process for v0.1.0 so these are less customer-facing, but worth a pass
- Verify CLI config (verifier-routing, time-anchor trust anchor) — would add ~15 min

## Summary

D3 surfaces **2 Low-Medium telemetry-related doc gaps (Gaps 3.1, 3.2)** that are 15-30-min edits each, **1 Low TSA-endpoint visibility gap (Gap 3.5)**, and **two positive observations (Gaps 3.3, 3.4)** confirming that the v0.1.0 config surface is honest about its own scope.

Notable: WitnessConfigLoader's `FAIL_ON_UNKNOWN_PROPERTIES = true` is an exemplary pattern. The post-v0.1.0 Store YAML loader should adopt the same posture.
