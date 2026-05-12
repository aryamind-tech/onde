# Scenario 06 — Long-archive forensic replay

The core evidence-infrastructure value claim is "produce records;
verify years later." This scenario validates that claim within
v0.1.0 scope: a `.owp` archive produced today must remain verifiable
when a forensic verifier returns at a later date, from a different
location, under different system-clock conditions.

## What the scenario actually tests

We do NOT literally wait months. We simulate three replay conditions
that exercise the failure modes a long-elapsed forensic replay would
hit:

1. **Immediate verify** — produce + archive + verify in the same
   session. Baseline; if this doesn't PASS, nothing else matters.

2. **Clock-drift simulation** — re-verify the same archive bytes
   with `ONDE_VERIFY_NOW_OVERRIDE` set to 6 months in the future.
   Exercises whether any verification path silently depends on
   `Instant.now()`.

3. **Cold-storage replay** — copy the archive to a different
   absolute filesystem path (a "cold archive vault" simulation),
   reopen + verify. Exercises whether any verification path has
   an implicit working-directory or in-memory state dependency.

If all three produce the same PASS verdict with the same chain
length, the verifier is demonstrated to be **time-independent and
location-independent** for v0.1.0 `.owp` archives — exactly the
property a customer needs for the "verify years later" claim.

## Why time-independence is genuine for v0.1.0 .owp archives

Per the recon underlying this scenario:

- Chain integrity / signature / Merkle / schema verification never
  consult wall-clock time. They're pure functions of the archive
  bytes + the producer's public key.
- `Rfc3161AnchorVerifier` validates the TSA cert against the
  **TSP token's `genTime`** (cert.notBefore ≤ token.genTime ≤
  cert.notAfter), NOT against verifier's `Instant.now()`. So even
  if an anchor were present, cert validity is bounded by the
  token's own time, not by verifier wall-clock.
- Per F-19 closure, Witness `.owp` archives in v0.1.0 don't carry
  per-leaf `schema_hash`, so anchor leaves aren't even surfaced in
  Witness output (anchors are Store-side per scenario 02). That
  removes the only remaining time-touching path on the Witness
  archive surface.

The single place `Instant.now()` is consulted is the rendered
EvidenceSummary's "verification time" metadata field (a `RenderContext`
field at `OndeVerifyCli.emitSummary` line 209). That field is
**rendered-only**; the verdict + chain length + signature counts
do not consult it. The `ONDE_VERIFY_NOW_OVERRIDE` env var (added
in this prompt as a fix-on-the-spot test seam, see
`onde-verify@<commit>`) forces a specific value for that metadata.
We use the env var to demonstrate that overriding "now" doesn't
change the verdict — that IS the time-independence proof.

## Acceptance assertions

| Check | Acceptance |
|---|---|
| Witness produces exactly 1 `.owp` for 200 events | rotation=200 |
| **Verification A (immediate)** | `Result: VERIFIED`, chain length = 200 |
| **Verification B (clock-drift)** | `ONDE_VERIFY_NOW_OVERRIDE=<+6mo epoch>` → `Result: VERIFIED`, chain length = 200, identical verdict to A |
| **Verification C (cold-storage)** | archive copied to a different absolute path → `Result: VERIFIED`, chain length = 200, identical verdict to A |
| Verdict consistency | all three runs produce identical `Result:` line and identical `Events covered:` count |

## Out of scope for v0.1.0

- **Real time elapsed.** Months don't actually pass.
- **TSA cert-chain validation across cert expiry** — per F-15-PARTIAL
  framework, full RFC 3161 cert-chain validation is post-v0.1.0
  customer-driven; the verifier currently bounds cert validity to
  the TSP token's `genTime`, not verifier-side wall-clock.
- **Cross-version forward-compat.** "Verifier v0.2.0 reads `.owp`
  from v0.1.0" is v0.2.0 scope. This scenario validates same-version
  replay only.
- **Schema_hash GC.** Assumes schemas remain registered indefinitely.
  Schema lifecycle is v0.1.x customer-signal-driven.
- **Store-side chain anchors in the archive.** Witness `.owp` v0.1.0
  doesn't carry anchors (F-19 / `.owp` schema_hash absence). Anchor
  evidence is on the Store-side path (scenario 02). For pilots
  needing forensic-temporal evidence, both pipelines run together.

## Run

```bash
./run.sh
```

Wall-clock ~30s (mostly Kafka startup + waiting for archive).
