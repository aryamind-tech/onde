# The Onde verification layer is public

*Draft &mdash; ships with the Phase 1 open-layer release.
Length target: 600&ndash;1000 words.*

---

When something goes wrong &mdash; a disputed transaction, a regulator
request, a litigation hold, a partner claim &mdash; can you prove your
records were never altered between the original event and the artefact
you're handing over?

That question is the reason Onde exists. Today we're publishing the
open verification layer of the Onde platform &mdash; the part of the
system that anyone, anywhere, can use to verify that an Onde proof
file is authentic and untampered, without trusting Aryamind, without
trusting the producer, and without running any Onde infrastructure.

## What's available today

Three verifier implementations are public, all under the Apache 2.0
license, all producing byte-identical results from the same canonical
preimage definition:

- **The Java CLI verifier** &mdash; the authoritative implementation,
  intended for evidence-grade verification (forensic, audit,
  regulatory, litigation, insurance handoffs). Published as
  `ma.aryamind.onde:onde-verify` on Maven Central from version
  `0.1.0`. The standalone CLI JAR is signed and published via GitHub
  Releases at
  [aryamind-tech/onde-verify](https://github.com/aryamind-tech/onde-verify).

- **The Python reference verifier** &mdash; for cross-implementation
  conformance validation and integration into Python data pipelines.
  Source at
  [aryamind-tech/onde-verify-python](https://github.com/aryamind-tech/onde-verify-python).

- **The WebAssembly browser verifier** &mdash; a public demonstration
  of the verification primitive, hosted at
  [verify.aryamind.ma](https://verify.aryamind.ma/). Drop a `.owp`
  file onto the page and watch verification run client-side. No
  upload, no telemetry, no account.

The three are independent on purpose. No single piece of code is the
trust root. Cross-implementation conformance is a property of the
specification, not of any one implementation.

## Why "open verification" matters

Generic audit-log products have a structural problem: the system that
recorded the events is the same system asked to prove the events
weren't altered. The proof is only as good as the trustworthiness of
the recorder, which is exactly what is being audited.

Onde's verification layer breaks that loop. The proof file
(`.owp`) is portable. Anyone with the producer's public key &mdash;
the auditor, the regulator, the counterparty, the insurer, your
own legal team &mdash; can verify it independently. The verifier is
open source: you can read every line of cryptographic code that
produces the verdict. There is no licensed component standing
between the proof and the answer.

This is a deliberate boundary. The cryptographic primitive is the
piece that has to be open for the trust model to work. The
production layer that *generates* proofs is commercial, but the
verification layer that *checks* proofs is and will remain Apache
2.0.

## Time anchoring is built in

Every Onde proof carries a cryptographic chain hash. On a configurable
cadence (default daily), the chain is anchored to one or more
external Time Stamping Authorities under
[RFC 3161](https://datatracker.ietf.org/doc/html/rfc3161). The default
deployment uses FreeTSA and DigiCert; production customers configure
their contracted TSA.

The result: the proof file you hand to an auditor isn't just
verifiable against the producer's claim about when events happened.
It's verifiable against external time evidence, by anyone, with no
Onde infrastructure required. Each anchor verifies independently
against the TSA's certificate chain.

This is one of the things that distinguishes Onde from the broad
class of products marketed as "audit logs". Most don't external-
anchor. Onde does, by default, on every chain.

## Try the verifier

Visit [verify.aryamind.ma](https://verify.aryamind.ma/) and drop the
sample `.owp` file (linked on the page). You'll see the verification
flow run end-to-end in your browser. Then drop the tampered sample
&mdash; same file with one byte modified. The verifier reports the
failure with first-failure attribution.

If you want to verify in your own environment, the standalone CLI is
the place to start:

```bash
java -jar onde-verify-0.1.0.jar verify path/to/proof.owp
java -jar onde-verify-0.1.0.jar verify path/to/proof.owp --summary html > summary.html
java -jar onde-verify-0.1.0.jar verify path/to/proof.owp --summary pdf  > summary.pdf
```

The `--summary` output renders an evidence summary &mdash; producer key
fingerprint, chain integrity, signature verification, time-anchor
verification, chain of custody &mdash; in a format suitable for
attaching to an audit, regulatory submission, or legal filing.

## What's next

The commercial layer of Onde is in the final stages of pilot
preparation:

- **Onde Witness** sits next to your existing Kafka cluster and
  produces verifiable `.owp` proof of every event &mdash; without
  application code changes. One-week pilot, &euro;15&ndash;30K, ideal
  for compliance-driven audit retrofit.
- **Onde Store** is the event store for greenfield builds where
  causal ordering, lineage, and exactly-once aggregation must be
  cryptographically defensible from day one.

We are scheduling pilot conversations now. If your situation maps to
either wedge, the fastest path to a real conversation is the pilot
inquiry form at [onde.io/contact](https://onde.io/contact). First
reply within one business day; first call within the following week.

## Thanks

Onde is engineering work I have wanted to do for years. The team and
the warm-network reviewers who have read the specification and
challenged the architecture have made it materially better. The
release of the open verification layer is the foundation event &mdash;
it's the public thing that has to exist before the commercial
conversation can begin in earnest. The conversation begins now.

&mdash; Othman Chahboune, Founder, Aryamind SARL
