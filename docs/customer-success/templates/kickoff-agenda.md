# Kickoff agenda — template

Used after contract signature, before deployment begins. The kickoff
sets expectations, confirms the deployment shape, and surfaces any
operational decisions the customer needs to make before Aryamind can
execute.

Length target:
- Witness pilot kickoff: 60 minutes (the engagement is short).
- Store pilot kickoff: 90-120 minutes (more decisions to make).

Send the agenda to the customer 48 hours before the call along with
the proposal as reference.

---

## Template — kickoff agenda

> Subject: Onde [Witness / Store] pilot kickoff — [Customer Name]
>
> Welcome. The pilot officially starts on [date]. The kickoff call
> on [date / time] confirms the deployment shape and surfaces any
> decisions you need to make on your side before we begin.
>
> **Attendees recommended**
>
> - **Aryamind:** Othman Chahboune.
> - **Customer technical sponsor + integration lead** (required —
>   they own the deployment work on your side).
> - **Customer security / compliance representative** (required for
>   pilots in regulated environments).
> - **Customer operations lead** (recommended — owns the
>   onde-cli channel decision).
> - **Business sponsor** (optional — typically dials in for the
>   opening 15 minutes).
>
> **Agenda**
>
> 1. **Opening — recap the pilot shape** (10 min)
>    - Scope, acceptance criteria, timeline (from the signed proposal).
>    - Confirm we're aligned on what success looks like.
>    - Confirm the named contacts on both sides for the duration.
>
> 2. **Deployment shape confirmation** (15-30 min depending on wedge)
>    - **[Witness]** Confirm Kafka topic, consumer group name,
>      `.owp` storage destination (S3 bucket / filesystem path),
>      Witness placement (which Kubernetes namespace / VM host).
>    - **[Store]** Confirm cluster topology (3 nodes), node
>      placement, producer applications to integrate, network
>      between application and cluster.
>
> 3. **License key delivery and binary verification** (10 min)
>    - Walk through `shared/license-verification.md`.
>    - Confirm transmission channel for the delivery package
>      (default: pre-signed S3 link).
>    - Confirm the customer-side recipient of the package.
>    - Confirm that the customer's security team has the Aryamind
>      release GPG public key (or will fetch it from
>      `https://aryamind.ma/release-gpg-key.pub`).
>
> 4. **Time anchoring configuration** (10 min)
>    - Walk through `shared/time-anchoring-config.md`.
>    - Confirm: bundled defaults for the pilot (FreeTSA + DigiCert,
>      24h cadence) OR customer-contracted TSA OR disabled
>      (air-gap).
>    - For Store pilots specifically: TSA endpoint reachable from
>      the Store nodes? Egress allowlist required?
>    - **[Witness]** Note that Witness-side anchoring is removed
>      in v0.1.0 per D50.13; Witness pilots that need third-party
>      time attestation use the storage-layer recipe in §7 of
>      `time-anchoring-config.md`.
>
> 5. **onde-cli delivery channel** (10 min)
>    - Walk through `shared/cli-delivery-channels.md`.
>    - Confirm Channel 1 (container-embedded), Channel 2
>      (standalone signed jar), Channel 3 (customer Maven), or a
>      mixed combination.
>    - Confirm the workstations / hosts where the CLI will be
>      installed.
>
> 6. **Verifier routing** (5 min)
>    - Walk through `shared/verifier-routing.md`.
>    - Confirm: Java CLI is the authoritative verifier for any
>      evidence-grade scenario. WASM demo is for sales /
>      training only.
>    - **[Witness]** Confirm that the customer's auditor will
>      receive the `.owp` files plus the producer public key plus
>      the Java CLI (Apache 2.0 — no Aryamind relationship
>      needed).
>
> 7. **Operational scoping notes** (10 min)
>    - One v0.1.0 documented limitation worth surfacing now:
>      **producer-restart Merkle replay is O(N) over the active
>      segment**. With 128 MiB segments and typical 1 KiB events,
>      worst-case restart latency is ~100ms. Acceptable for
>      v0.1.0 production workloads. If your sustained event rate
>      makes restart latency a measurable operational concern,
>      flag it now and we can scope the Merkle-checkpoint
>      mitigation as a post-v0.1.0 follow-on.
>    - Other constraints: see the wedge-specific playbook §"Known
>      v0.1.0 limitations".
>
> 8. **Communication and cadence** (5 min)
>    - **[Witness]** Daily 15-minute standup during the
>      deployment days; written daily status summary; final
>      handoff call at end of week.
>    - **[Store]** Weekly 30-minute checkpoint; written weekly
>      status report; mid-pilot review at week 3; final
>      acceptance review at the end.
>    - Channel: Slack Connect (preferred) or email + scheduled
>      calls.
>
> 9. **Action items and exit** (5 min)
>    - Confirm the action items from this call.
>    - Confirm next contact: [date].
>
> Best,
> Othman

---

## Internal notes — running kickoff

- The customer is paying; Aryamind is delivering. The kickoff sets
  professional tone — be on time, have everything ready, send
  artifacts within hours not days.
- Watch for "we need to do X before we start" surprises — security
  review not scheduled, license team hasn't seen the delivery
  channel, operations team wasn't briefed on which workstations the
  CLI lands on. Surface these in section 9 with a date.
- Confirm Slack Connect channel is set up before the call ends so
  follow-up communication flows immediately.
- Send the kickoff notes (action items, decisions, named contacts)
  within 24 hours after the call.

## Kickoff outputs

By end of the call, the following are confirmed in writing:

- [ ] Named contacts on both sides for the duration.
- [ ] Deployment topology (Witness placement OR Store cluster
      shape).
- [ ] Delivery package transmission channel.
- [ ] Time anchoring choice (bundled / customer TSA / disabled).
- [ ] CLI delivery channel(s).
- [ ] Communication cadence and channel.
- [ ] Action items with owners and dates.
- [ ] Acknowledgement of F-7 (producer-restart O(N) Merkle replay)
      as a documented v0.1.0 trade-off.

These are filed in the customer's pilot folder along with the
discovery summary, proposal, and signed contract.

## References

- `../shared/license-verification.md`
- `../shared/time-anchoring-config.md`
- `../shared/cli-delivery-channels.md`
- `../shared/verifier-routing.md`
- `../witness-pilot-playbook.md` §"Kickoff (Stage 5)" or
- `../store-pilot-playbook.md` §"Kickoff (Stage 5)"
