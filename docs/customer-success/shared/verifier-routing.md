# Verifier Routing — which verifier for which scenario (shared)

Onde ships three independent verifier implementations. They are NOT
interchangeable. Per spec v3.0 §7.3, the routing is:

- **Java CLI (`onde-verify`)** — authoritative.
- **Python verifier (`onde-verify-python`)** — reference
  implementation.
- **WASM verifier (`verify.aryamind.ma`)** — public marketing-site
  demo.

This document is the customer-facing routing matrix. Both pilot
playbooks reference it during the Validation stage and during the
post-pilot conversation about how the customer's auditors and
forensic investigators will verify the proofs.

References: spec v3.0 §7.3, `SPEC_DECISIONS.md` D-CC4 (cross-impl
conformance + customer-facing statement), `SPEC_DECISIONS.md` D-WASM-1
through D-WASM-3 (WASM scope), `STRATEGY_DECISIONS.md` S5 (anti-fraud
positioning).

---

## 1. Routing matrix

| Scenario                                              | Use this verifier                |
|-------------------------------------------------------|----------------------------------|
| Regulatory filing — proof attached to a regulator submission | Java CLI                  |
| Internal audit — finance, controls, or compliance review | Java CLI                     |
| Litigation — proof submitted as evidence in a dispute  | Java CLI                         |
| Insurance claim — proof submitted to an insurer        | Java CLI                         |
| Forensic investigation — fraud, internal misconduct, security incident | Java CLI         |
| M&A due diligence — buyer's auditors verify seller's records | Java CLI                  |
| Counterparty dispute — supplier, customer, partner challenges your records | Java CLI       |
| Audit preparation — internal dry-run before external audit | Java CLI                     |
| Integration into a Python audit pipeline               | Python verifier                  |
| Integration into a Python data-analysis dashboard      | Python verifier                  |
| Quick sanity check — operator confirms a `.owp` is valid | Java CLI (or WASM if no install) |
| Internal training — explain to engineers what verification looks like | WASM demo               |
| Sales demonstration — show prospect a working verifier | WASM demo                        |
| Casual exploration of the proof format                 | WASM demo                        |

## 2. Why three implementations exist

Three independent verifier implementations is itself an evidence-grade
property: the spec is unambiguous if and only if three independent
implementations produce byte-identical PASS/FAIL on the same fixture
corpus. Per `SPEC_DECISIONS.md` D-CC1 the three-way conformance is
checked in CI on every commit against a 28-fixture corpus. This is
the cross-impl invariant Onde ships to customers as a trust statement
(D-CC4).

The implementations are NOT redundant copies of each other — they are
deliberate divergences in scope, build technology, and deployment
posture. The routing matrix above selects on those properties.

## 3. Java CLI — authoritative

`onde-verify`, distributed as:

- `ma.aryamind.onde:onde-verify` from Maven Central (library form for
  embedding in customer Java applications).
- Shaded CLI jar from GitHub Releases (`onde-verify-cli-{version}.jar`,
  Apache 2.0).
- GraalVM native-image binary for operators who want a single-file
  binary with no JRE dependency.

**This is the production verification surface.** Full RFC 3161
TimeStampToken cryptographic verification: signature against the TSA's
signing certificate, certificate chain against configured trust
roots, timestamp covers the on-chain Merkle root. Every spec section
§4-§9 is implemented in this verifier.

When to use: **anywhere the verification result has consequences.**
Regulatory filings, internal audits, litigation, insurance claims,
forensic investigations, M&A due diligence. The default answer for
"how do I verify this `.owp`?" in any evidence context is "the Java
CLI."

The customer's auditor receives the `.owp` file plus the producer's
public key plus a one-line install command for the Java CLI:

```bash
# Apache 2.0; verify with no Aryamind involvement.
java -jar onde-verify-cli-0.1.0.jar verify --proof <file>.owp \
                                            --public-key <producer>.pem
```

Apache 2.0 license — the auditor does not need a relationship with
Aryamind to run it.

## 4. Python verifier — reference implementation

`onde-verify-python`, distributed via:

- PyPI: `pip install onde-verify` (Apache 2.0).

**Reference implementation.** Same conformance corpus as Java; same
PASS/FAIL on every fixture. Different Python-side cryptography stack
(cryptography.io, PyJWT, etc.) so a bug specific to the Java BouncyCastle
codepath would surface as Python passing where Java passes.

When to use: customer-side integration into a Python pipeline. The
common case is an audit dashboard or data-analysis notebook that
needs to verify a stream of `.owp` files programmatically and surface
results into a wider workflow. The Python verifier is the right tool
for that integration; using the Java CLI from a Python pipeline via
`subprocess` works but is awkward.

When NOT to use: the Python verifier is **reference, not
authoritative**. If a regulator asks "what verified your evidence?",
the answer is the Java CLI. If a forensic investigator needs to take
a verifier on a laptop into a deposition, the answer is the Java CLI.
Python is integration; Java is evidence.

## 5. WASM demo — `verify.aryamind.ma`

Browser-side WebAssembly verifier, deployed at
`https://verify.aryamind.ma`. Apache 2.0; source at `onde-verify-wasm`.

**This is a demo.** Per `SPEC_DECISIONS.md` D-WASM-3 the WASM scope
is intentionally narrower than the Java/Python implementations:

- It verifies `.owp` chain shape: parent-hash linkage, Merkle proof
  integrity, signature validity over the proof envelope.
- It does NOT perform full RFC 3161 TSA signature verification of
  external time anchors. (It surfaces "anchor present" / "no
  anchor" but not cryptographic validation of the anchor's TSA
  signature chain.)

Why narrower: full RFC 3161 verification would require either
shipping ~5 MB of certificate-handling code into the browser or
making backend round-trips, both of which defeat the demo's purpose
(*drag a `.owp` into a tab, see green or red, no install, no
account*).

When to use:
- Sales demonstrations.
- Internal training — show an engineer what verification looks like.
- Quick developer exploration during integration.
- Customers who want a no-install spot-check on a single `.owp` file
  during pilot kickoff.

When NOT to use:
- Forensic investigations.
- Regulatory filings.
- Any context where the verification result is itself going to be
  cited.
- A customer-internal portal where forensic investigators will run
  it to verify evidence — this would be misuse of the tool. If the
  customer wants an internal verification portal, point them at the
  Java CLI behind a thin web wrapper instead.

## 6. Honest-redirect script: "but I want browser verification of TSA-
signed anchors"

Occasionally a customer asks specifically for browser-side full
verification of TSA-signed anchors. The honest answer:

> Browser verification at `verify.aryamind.ma` is for chain-shape
> and signature validation. Full TSA signature + certificate-chain
> verification of external time anchors is performed by the Java
> CLI shipped with your delivery package — that's the authoritative
> verifier per spec §7.3.
>
> If you have a workflow that genuinely requires browser-side full
> anchor verification, we can scope a custom workstream post-pilot.
> Most customers find that the Java CLI behind a thin internal web
> wrapper covers the same use case with less code.

This is a customer-driven post-MVP item, NOT a v0.1.0 limitation.
The WASM scope is correct for a demonstration verifier; expanding it
to evidence-grade is a separate decision the customer's needs would
drive.

## 7. Anti-misuse — what NOT to ship internally

Customers occasionally see the WASM demo and want to deploy it
internally as their forensic verification portal. **Discourage this
during pilot kickoff.** The WASM demo is intentionally scope-limited;
deploying it as an internal forensic tool would be a functional
mismatch.

If the customer wants an internal web verification portal, the
recommended pattern is:

1. Java CLI runs as a service inside the customer's environment.
2. Thin web wrapper accepts `.owp` upload, invokes the CLI,
   surfaces the structured `VerificationReport` JSON to the user.
3. Forensic investigators use the wrapper.

This pattern preserves authoritative verification semantics while
giving the customer the no-install user experience they wanted from
the WASM demo. Aryamind has not productised this wrapper for v0.1.0;
customers who want it can build it (it's <200 lines of glue) or
engage Aryamind to scope a custom build.

## 8. Cross-impl conformance — the trust statement

For customers who ask "how do I know the verifier is correct?":

> Onde ships three independent verifier implementations (Java CLI,
> Python reference, browser WASM demo). They run against the same
> 28-fixture conformance corpus on every commit. CI fails the build
> if any two implementations disagree on any fixture. The corpus
> covers valid proofs, tampered proofs, and edge cases derived from
> the OWP specification. This three-way agreement is the property
> we offer in lieu of a formal proof of the spec — three independent
> readings of the spec, executed as code, agreeing byte-for-byte.

Source: `SPEC_DECISIONS.md` D-CC1 through D-CC4.

## 9. References

- Spec v3.0 §7.3 — verifier-roles framing (Java authoritative,
  Python reference, WASM demo).
- `SPEC_DECISIONS.md` D-WASM-1 through D-WASM-4 — WASM scope.
- `SPEC_DECISIONS.md` D-CC1 through D-CC4 — three-way conformance.
- `STRATEGY_DECISIONS.md` S5 — anti-fraud / evidence positioning.
- `architectures/augmentation.md` §"Which verifier should the audit
  team use?" — same routing in customer-facing form.
- `onde-verify/README.md` — Java CLI installation and usage.
- `onde-verify-python/README.md` — Python verifier installation
  and usage.
