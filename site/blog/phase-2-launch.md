# Onde Witness and Onde Store are pilot-ready

*Draft &mdash; ships with the Phase 2 commercial-layer release.
Length target: 1000&ndash;1500 words.*

---

The open verification layer of Onde has been public since Phase 1.
Anyone with the producer's public key can verify an Onde proof file
without trusting Aryamind, without trusting the producer, and without
running any Onde infrastructure. That foundation is the part of the
trust model that has to be open for the rest of the system to mean
anything, and it will remain Apache 2.0.

Today we are announcing that the commercial layer of Onde is
pilot-ready. Two products, two distinct customer paths, both built on
the same open verification primitive: **Onde Witness** for teams that
already run Kafka and need cryptographic audit trail, and **Onde
Store** for teams building greenfield event-driven systems where
ordering, lineage, and exactly-once aggregation must be defensible
from day one.

## The anchor question

The question Onde answers is the one auditors, regulators, and
counterparties keep asking the operators of event-driven systems:
when something goes wrong, can you prove your records were never
altered between the original event and the artefact you're handing
over?

Generic audit-log products struggle with this question because the
system that recorded the events is the same system asked to prove
the events weren't altered. The proof is only as good as the
trustworthiness of the recorder. Onde inverts that: the proof file
is portable, the verification primitive is open source, and the
proof is independently verifiable by anyone with the public key.

The two commercial products are different paths to producing those
proof files.

## Onde Witness &mdash; cryptographic verification next to your Kafka

Most regulated enterprises that need defensible event records already
operate Kafka. They have invested in producers, consumers, schema
registry, observability. Replacing the bus is not on the table. What
they need is a way to add cryptographic verification on top of what
is already running.

Witness is that wedge. It runs as a separate process next to your
Kafka cluster. It consumes from the topics you nominate via the
standard consumer protocol, applies the canonical preimage, signs
each event, batches into chain segments, periodically anchors the
chain to one or more external Time Stamping Authorities under
[RFC 3161](https://datatracker.ietf.org/doc/html/rfc3161), and writes
the resulting `.owp` proof files to a sink you control (S3, NFS,
local disk, anything you can mount).

Application code does not change. Kafka producer/consumer behaviour
does not change. From the cluster's point of view, Witness is
observational. The proof files it produces are what your auditor or
regulator examines.

The pilot offer is deliberately small: one Kafka topic, one Witness
instance, one week from kickoff to first verifiable proof in
production, &euro;15&ndash;30K depending on environment access and
integration scope. The decision point at the end of the pilot is
binary &mdash; convert to production deployment under commercial
license, or stop. There is no automatic renewal.

The buyer profile is clear: data platform leads, compliance engineers,
and audit-defensive operators in financial services, telco,
healthcare, and the public sector. The trigger is usually a recent
audit finding or a regulatory request that exposed the gap between
"we have logs" and "we can prove these logs are what was originally
recorded."

Read more on the [Witness page](https://onde.io/witness).

## Onde Store &mdash; ordering, lineage, and aggregation as first-class properties

The second wedge reaches a different buyer. They are not retrofitting
&mdash; they are building. The system on the table is greenfield, or
a major rebuild of an existing event-driven system, and ordering and
lineage are part of the regulatory or business-correctness
specification, not an operational preference.

Onde Store is the event store for these systems. Causal ordering is
enforced by the store, not advised: writes that violate the declared
causal order are rejected, not silently re-ordered. Lineage queries
return the cryptographic chain back to the originating events.
Aggregates over event streams are computed deterministically, with
a cryptographic proof that the aggregate corresponds to exactly the
events claimed. Replication is synchronous and chain-integrity-aware:
a corrupted replica is detected by the chain check rather than
silently masked.

The use cases are concentrated in domains where event ordering is
part of the contract: insurance claim workflows where the order of
notice, evidence, decision, and payment matters; healthcare event
sequencing where causal precedence is part of clinical correctness;
clearing, settlement, and reconciliation pipelines where the chain
from origination to settled state must be defensible; regulated
data systems where lineage is part of the obligation.

The deployment is heavier than Witness &mdash; four to six weeks from
kickoff to production, &euro;50&ndash;100K initial license,
&euro;100K+/year enterprise license thereafter. The lock-in is also
stronger; Store is the event store, not an observer of one. The
buyer profile is correspondingly senior: architects, engineering
leads, CTOs at companies designing event-driven systems where
ordering matters.

Read more on the [Store page](https://onde.io/store).

## Both wedges, the same verification layer

This is the strategic point that makes the platform coherent: both
Witness and Store produce `.owp` proof files in the same OWP file
format, verifiable by the same open-source verifiers. Auditors and
regulators do not need a separate license per product. A team that
starts with a Witness pilot and later expands into a Store deployment
gets the same verification surface, the same evidence summary
format, the same trust root.

The verification primitive is open. The production layer is
commercial. The boundary is intentional.

## Time anchoring stays in the public surface

Every proof carries an external RFC 3161 time anchor on a configurable
cadence (default daily). The default deployment uses FreeTSA and
DigiCert; production customers configure their contracted TSA. Each
anchor verifies independently against the TSA's certificate chain,
by anyone, with no Onde infrastructure required.

This is one of the things that distinguishes Onde from the broader
class of products marketed as "audit logs". Most don't external-
anchor. Onde does, by default, on every chain. The marketing surface
should reflect that, because it is a real differentiator that buyers
recognise once they understand it.

## How the pilot motion works

Both products are sales-led. There is no Docker Hub image, no
self-serve trial, no <code>helm install</code> from a public chart.
Pilots are scoped through a discovery call (30 minutes for Witness,
60 minutes for Store), proposed in writing within five business days
of the call, and delivered directly under commercial license.

Source disclosure is available to paying customers under NDA on
request, as part of the commercial license agreement. We do not run
a SaaS; you deploy Onde under your own infrastructure controls.

## Who Onde is for

Concretely:

- Compliance leads at regulated enterprises who keep being asked to
  prove records weren't altered and currently can only point at
  application logs.
- Data platform leads operating Kafka who have been asked to add
  audit trail and would like to do so without an application
  rewrite.
- Architects designing the next claims, settlement, or healthcare
  workflow who recognise that event ordering and lineage are part of
  the correctness specification, not an after-thought.
- Engineering leads and CTOs at companies whose product depends on
  the integrity of an event history that will outlive the current
  generation of infrastructure choices.

If your situation maps to any of these, the fastest path to a real
conversation is the [pilot inquiry form](https://onde.io/contact).
First reply within one business day; first call within the following
week. We do not sell broadly &mdash; we sell to the small number of
buyers for whom the cryptographic property is load-bearing. If
that's you, get in touch.

## What is not in this announcement

A few things deliberately are not in this announcement and will not
be in any Onde marketing material:

- We do not call Onde a "fraud detection" product. Fraud detection
  is a different category with established competitors (Featurespace,
  SAS Fraud, others). Onde is the substrate underneath those
  systems &mdash; the cryptographic record that lets you prove what
  actually happened, regardless of what an analytical layer
  concluded.
- We do not call Onde "blockchain" or "distributed ledger". Onde is
  not a consensus system. The mental model is wrong, and the
  audience drawn by that language is the wrong audience.
- We do not call Onde proofs "court-admissible". Only courts decide
  admissibility. Our claim is that Onde proofs are cryptographically
  defensible &mdash; a technical property &mdash; and that whether
  they are admissible in a given proceeding is a question for
  counsel.
- We do not publish container images on Docker Hub. The commercial
  layer is delivered directly to paying customers under commercial
  license; there is no public registry path.

These boundaries are deliberate. They keep the conversation honest
and route prospects to the right place.

## Thanks

The reviewers, advisors, and warm-network introductions who have
made the pilot conversations possible &mdash; thank you. Phase 2 is
the moment the commercial conversation begins in earnest. If you
are reading this and have a use case, write to
[pilots@onde.io](mailto:pilots@onde.io). The first reply is mine.

&mdash; Othman Chahboune, Founder, Aryamind SARL
