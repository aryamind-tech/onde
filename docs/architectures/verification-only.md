# Verification-Only Mode

Onde Verify integrated into the customer's audit / compliance / dispute-resolution
workflow. No Onde generation infrastructure deployed; the customer is a downstream
consumer of `.owp` files received from a counterparty.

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
A: Both compile from the same canonical OWP specification. The browser verifier
(WebAssembly) and the Java CLI must produce byte-identical PASS/FAIL outcomes for the
spec test vectors — this is enforced by a CI cross-compatibility check that fires on
every release. Both tools verify locally without uploading the file.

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
