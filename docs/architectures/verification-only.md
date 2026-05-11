# Verification-Only Mode

Onde Verify integrated into the customer's audit / compliance / dispute-resolution
workflow. No Onde generation infrastructure deployed; the customer is a downstream
consumer of `.owp` files received from a counterparty.

## Positioning — independent verification, no vendor relationship required

Verification-Only Mode is the **Apache 2.0 only** tier: zero commercial Onde
components, zero infrastructure, zero ongoing relationship with Aryamind. It exists
because the entire commercial pitch of [Augmentation Mode](augmentation.md) (Witness
wedge) and [Full Mode](full.md) (Store wedge) collapses if customers must trust
Aryamind's interpretation of every cryptographic claim. The two-layer license gradient
([STRATEGY_DECISIONS.md S5.1](../STRATEGY_DECISIONS.md)) splits the verification path
(Apache 2.0, free, forkable, replaceable) from the generation path (proprietary
commercial), and Verification-Only Mode is what the open layer looks like in
production deployment.

This mode is the trust-anchor for the dual-pitch sales motion: when a Witness or Store
prospect asks *"what happens if Aryamind disappears?"*, the answer is **Verification-
Only Mode** — historical `.owp` files remain verifiable forever using software the
customer already controls.

## Verifier roles (per spec §7.3)

Onde ships **three** verifier implementations. They are NOT interchangeable substitutes
— each has a defined role, and choosing the right one for the job is a Verification-
Only Mode operator's first decision:

| Verifier                    | Role          | Repository / artefact                    | When to use                                                                                          |
|-----------------------------|---------------|------------------------------------------|------------------------------------------------------------------------------------------------------|
| **Java verifier**           | AUTHORITATIVE | `ma.aryamind.onde:onde-verify` (Maven Central) + shaded CLI jar (GitHub Releases) + GraalVM native-image binary | **All evidence work** — fraud investigation, regulatory filing, formal audit defense, dispute resolution. Full feature surface (every spec §4-§9 section), full RFC 3161 TimeStampToken cryptographic verification (TSA signature + CMS cert chain). |
| **Python verifier**         | REFERENCE     | `aryamind-tech/onde-verify-python` (validation-gate test artefact, not a customer-facing product) | Cross-implementation conformance only — exists so the spec stays implementable. The very fact that two independent implementations agree byte-for-byte on the corpus is the core conformance evidence. |
| **WASM verifier**           | DEMO          | `verify.aryamind.ma` (browser, drag-and-drop, no install, no upload) | Ad-hoc spot-checks, sales demos, "show me a `.owp` is intact" interactions. **NOT for evidence work** — full RFC 3161 cryptographic verification is intentionally out of scope (D-WASM-3); the WASM verifier surfaces `EXTERNAL_TIME_ANCHOR_INVALID` for real TSA-signed tokens and directs the operator to the Java verifier. |

The cross-impl conformance harness asserts byte-for-byte identical PASS/FAIL outcomes
across all three implementations on the documented corpus (28 single/multi-segment
fixtures + multi-party + anchor cross-impl vectors). Where the WASM demo's narrower
crypto surface produces an `EXTERNAL_TIME_ANCHOR_INVALID` verdict that Java would
resolve to a TSA-signed `VERIFIED`, that divergence is by design and is documented in
the verdict's reason string.

**The rule for an audit firm:** start with the Java verifier. The WASM tool exists for
the moments when an auditor wants to confirm *something* in their browser without
installing anything; the moment the verification result becomes evidence, switch to
Java.

## Who this is for

- **Audit firms** receiving `.owp` files from auditees as evidence in a regulatory
  filing or compliance review
- **Compliance teams** verifying proofs delivered by upstream business units that run
  Witness or Store internally
- **Regulators** receiving cryptographic evidence of an institution's activity over a
  reporting period
- **Counterparties** in B2B exchanges where one side runs Onde and the other side just
  needs to confirm the proofs they receive are valid

This mode requires zero commercial Onde components, zero infrastructure, zero ongoing
relationship with Aryamind.

## What you get

- Cryptographic proof verification — signatures, hash chain, Merkle proofs, file format
- Three usage forms:
  - **CLI** — `java -jar onde-verify-X.Y.Z-cli.jar file.owp` (or the GraalVM
    native-image binary attached to GitHub Releases)
  - **Java library** — `ma.aryamind.onde:onde-verify` from Maven Central; embed in any
    Java workflow
  - **Browser** — drag a `.owp` onto `verify.aryamind.ma` and see verdict in seconds
- Comparison engine — compare two `.owp` streams to verify equivalence (e.g. proving a
  data migration was complete and faithful between two systems)
- Open-source: source code on GitHub
  ([`aryamind-tech/onde-verify`](https://github.com/aryamind-tech/onde-verify)), Apache
  2.0 license, no commercial agreement needed

## What you don't get

- **The ability to generate `.owp` files** — that's [Augmentation Mode](augmentation.md)
  (Witness) or [Full Mode](full.md) (Store + `onde witness` CLI)
- **Storage or archival of `.owp` files** — the customer keeps proofs in whatever
  storage their compliance regime requires
- **A relationship with Aryamind** — there is no commercial license to sign; no support
  contract; no NDA. The verifier is software, the algorithm is published, the trust
  anchor is mathematical

## Architecture

```
   ┌─────────────────────────────┐
   │ Counterparty's system       │
   │ (running Witness or Store)  │
   └──────────────┬──────────────┘
                  │ delivers .owp via
                  │ email / S3 / SFTP / regulator portal
                  ▼
            ┌──────────────┐
            │ .owp file    │
            └──────┬───────┘
                   │
            ┌──────┴───────────────────────┐
            │                              │
            ▼                              ▼
     ┌──────────────┐              ┌──────────────┐
     │ onde-verify  │              │ onde-verify  │
     │ CLI / lib    │              │ in browser   │
     │ (audit dept) │              │ (ad-hoc)     │
     └──────┬───────┘              └──────┬───────┘
            │                              │
            ▼                              ▼
       VERIFIED  /  FAILED + attribution per check
```

## Components

| Component                  | License     | Deployment                                    |
|----------------------------|-------------|-----------------------------------------------|
| `ma.aryamind.onde:onde-verify` | Apache 2.0 | Maven Central jar (Java library); GitHub Release CLI binary |
| `verify.aryamind.ma` (post-launch) | Apache 2.0 | Browser-side WebAssembly verifier — no install required |

That's the entire footprint.

## Data flow

1. Counterparty produces `.owp` files using their Onde Witness or Onde Store deployment
   (Augmentation or Full Mode).
2. Counterparty delivers the `.owp` files via your existing channel (email, SFTP, S3
   bucket, regulator portal — the file format is agnostic to delivery method).
3. Customer runs `onde-verify` against each file:
   ```bash
   java -jar onde-verify-0.1.0-SNAPSHOT-cli.jar payments-2026-Q1.owp
   # → VERIFIED / FAILED with per-check attribution
   ```
4. Verifier reports: signature valid, chain intact, Merkle proof correct, no tampering;
   plus the producer-key fingerprint for attribution.
5. Customer files the verification result into their own audit system; no further Onde
   interaction needed.

## Integration effort

| Phase                                          | Calendar time |
|------------------------------------------------|---------------|
| Download + install the verify CLI (one-time)   | < 1 day       |
| Integrate into existing audit workflow         | 1-3 days (script the verification step) |
| Train audit team on reading verification output | < 1 day       |

**Total: days, not weeks.** Verification-Only Mode has the lowest possible integration
cost because there is no Onde infrastructure to operate.

## Operational footprint

**For the customer:** none. The verifier runs on demand against received files, leaves
no state between runs (it doesn't even open files for write). No daemon, no service, no
cluster.

**For audit teams:** the verifier integrates with whatever evidence-management tool the
team already uses. The CLI emits machine-parseable JSON output (`--json` flag) suitable
for piping into a SIEM or audit workflow.

## Cost considerations

**License: zero.** Apache 2.0, public Maven Central artifact, public GitHub release
binary, public browser tool. There is no Aryamind commercial relationship in this mode.

**Infrastructure: zero.** Verification is local; no cloud spend, no container, no
storage other than whatever you use for the `.owp` files themselves.

**Optional:** if your audit team wants formal vendor support for the verification tool
(e.g. for a regulator who insists on a vendor SLA), Aryamind sells separate
verification-support engagements. Most customers don't need this — the verifier is
small enough and stable enough that internal support suffices.

## Migration path

This mode is a **destination**, not usually a starting point — it's where you stay if
you're a downstream consumer.

If your role expands and you start producing events that need to be verifiable, the
forward path is to **Augmentation Mode** (if you have existing event infrastructure) or
**Full Mode** (if you're building greenfield). The verifier you already trust continues
to work for the proofs you produce yourself.

## Common questions

**Q: Do I need a license for the verifier?**
A: No. It's Apache 2.0. Embed in any product, modify, redistribute — Apache 2.0 grants
are permissive.

**Q: What if Aryamind goes out of business?**
A: The verifier and protocol are Apache 2.0. The source is on GitHub, mirrored,
forkable. Verification continues to work for proofs you've already received, and for any
proofs your counterparty produces in the future, regardless of Aryamind's vendor
status. This is the entire reason verification is open.

**Q: Can the verifier be wrong?**
A: The verifier implements the OWP specification. If a counterparty produces an `.owp`
that the verifier rejects, the failure attribution names the specific check that failed
— signatures, chain hash, Merkle root, schema. You can audit the verifier's source code
or write your own conformant verifier (the spec is published; the canonical Java
implementation is one of several possible).

**Q: How do I get the producer's public key?**
A: The `.owp` file embeds the producer's public-key fingerprint. The counterparty
delivers their public key out-of-band (typically as a one-time PEM file at the start of
the relationship). Pin the public key on your side; the verifier confirms each `.owp`
was signed by the pinned key.

**Q: Is the browser verifier as trustworthy as the CLI?**
A: Both compile from the same canonical OWP specification and the cross-impl
conformance harness enforces byte-identical PASS/FAIL on the documented fixture corpus.
However, per spec §7.3 the **Java CLI is the authoritative verifier** and the **WASM
browser tool is a demo** with intentionally narrower crypto scope. For evidence work
(fraud investigation, regulatory filing, formal audit, dispute resolution), use the
Java CLI. The browser tool is for spot-checks and demonstrations; it surfaces
`EXTERNAL_TIME_ANCHOR_INVALID` for real RFC 3161 TSA-signed tokens and directs the
operator to the Java verifier for full anchor verification. Both tools verify locally
without uploading the file.

**Q: When would I use the Python verifier?**
A: You generally wouldn't, as a customer. `onde-verify-python` is the validation-gate
test artefact — it exists to keep the spec implementable by forcing two independent
implementations to agree byte-for-byte on the conformance corpus. It is not packaged
for customer consumption (no PyPI release, no CLI binary). If you have a Python audit
toolchain and want native Python access, raise that as a customer signal — a
customer-grade Python SDK is post-MVP and ships only behind explicit demand.

## Reference deployment

A concrete example. **Audit firm receiving daily `.owp` files from a regulated
financial-services client.**

- Client delivers `.owp` daily via SFTP to the audit firm's storage
- Audit firm runs a nightly cron job:
  ```bash
  for f in /audit/incoming/*.owp; do
    java -jar /opt/onde-verify-0.1.0-SNAPSHOT-cli.jar \
      --public-key /audit/keys/client-public.pem \
      --json "$f" >> /audit/results/$(date +%Y%m%d).jsonl
  done
  ```
- Result lines feed the firm's existing evidence-management dashboard
- Anomalies (FAILED verifications) trigger a ticket for follow-up with the client
- Total Aryamind interaction: zero. The audit firm has no commercial relationship with
  Aryamind because none is needed.

## See also

- [Augmentation Mode](augmentation.md) — generate `.owp` from existing Kafka
- [Full Mode](full.md) — generate `.owp` from native Onde Store
- [Comparison matrix](comparison.md) — side-by-side capabilities
- [Which mode is right for me?](which-mode.md) — self-evaluation flowchart
- [`onde-verify` README](https://github.com/aryamind-tech/onde-verify) — the verification
  library + CLI
- [`onde-verify-wasm` README](https://github.com/aryamind-tech/onde-verify-wasm) — the
  browser WebAssembly verifier
