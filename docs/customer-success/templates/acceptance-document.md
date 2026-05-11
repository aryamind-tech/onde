# Acceptance Document — template

Signed by both parties at the end of the pilot. Triggers the final
50% invoice. Becomes the reference document for the post-pilot
relationship — case studies, public references, and future support
conversations cite it.

Length target: 2-4 pages. The detail is in the supporting evidence
package; the document itself is concise.

---

# Onde [Witness / Store] Pilot — Acceptance Document

**Customer:** [Customer name]
**Aryamind contract reference:** [Statement of Work reference]
**Pilot start date:** YYYY-MM-DD
**Pilot end date:** YYYY-MM-DD
**Pilot version:** Onde [Witness / Store] v0.1.0
**Document date:** YYYY-MM-DD

---

## 1. Summary

[Two or three sentences. What was deployed, what evidence was
generated, what was verified. Plain English.]

## 2. Acceptance criteria — verification

The following acceptance criteria were defined in the Statement of
Work dated [date]. Each is verified individually.

### 2.1 [Criterion 1, verbatim from SoW]

- **Status:** Met / Met with caveat / Not met
- **Evidence:** [reference to the evidence package; e.g. "see
  `evidence/witness-deployment-2026-05-15.log` lines 47-89, and
  `evidence/owp-output/payments-2026-05-15.owp` (verified using
  `onde-verify-cli` 0.1.0)"]
- **Notes:** [if "met with caveat", explain. If "not met", explain
  + remediation plan + impact on acceptance.]

### 2.2 [Criterion 2]

[Same shape.]

### 2.3 [Criterion N]

[Same shape.]

## 3. Verification — evidence-grade output

The pilot generated [N] `.owp` proof files covering [event volume,
e.g. "12.4 million events"] from [topic name(s) / producer name(s)],
spanning [time range].

A representative sample of these files was independently verified
using **the Java CLI verifier** (`onde-verify` 0.1.0, Apache 2.0)
per `shared/verifier-routing.md` — the authoritative verifier per
spec v3.0 §7.3:

```
$ java -jar onde-verify-cli-0.1.0.jar verify \
        --proof <file>.owp \
        --public-key <producer>.pem
[verify] OK chain=intact merkle=valid signature=valid time-anchor=[present|absent]
```

[Time anchor: present / absent / not configured (e.g. air-gap)]

The verification was performed [by Aryamind / by the customer's
team / by an independent third party — name them]. The verification
log is included in the evidence package at `evidence/verification-
{date}.log`.

[For Witness pilots, add:]
> Witness-side third-party time anchoring is removed in v0.1.0 per
> `SPEC_DECISIONS.md` D50.13. Time attestation for these `.owp`
> files is provided by [the customer's storage-layer recipe per
> `shared/time-anchoring-config.md` §7 / not configured for the
> pilot]. The forward path post-MVP is described in the pilot
> retrospective.

[For Store pilots, add:]
> External time anchoring per `SPEC_DECISIONS.md` D50.7 was
> configured against [bundled defaults / customer-contracted TSA]
> with [24h / 1h / other] cadence. [N] anchor events were emitted
> during the pilot; all verified successfully via the Java CLI's
> full RFC 3161 verification.

## 4. Cross-implementation conformance statement

For audit-defense and regulatory contexts, Aryamind discloses the
following property of the verifier set per `SPEC_DECISIONS.md` D-CC1
through D-CC4:

> Onde ships three independent verifier implementations (Java CLI,
> Python reference verifier, browser WASM demo). On every commit,
> all three are run in CI against the same 28-fixture conformance
> corpus. CI fails if any two implementations disagree on any
> fixture. The Java CLI used to verify the proofs in this pilot is
> the authoritative implementation per spec §7.3.

This statement is included in the evidence package as
`evidence/cross-impl-statement.md`.

## 5. Documented v0.1.0 limitations

The customer acknowledges the following documented v0.1.0 trade-off
(per `SPEC_DECISIONS.md` Q3 / F-7):

> **Producer-restart Merkle replay.** Producer-restart Merkle tree
> recomputation is O(N) over the active segment. With 128 MiB
> segments and typical 1 KiB events, worst-case restart latency is
> ~100ms — acceptable for v0.1.0 production workloads. Customers
> with sustained event rates that make restart latency a measurable
> operational concern can engage Aryamind for the Merkle-checkpoint
> mitigation (post-v0.1.0 work, customer-driven prioritisation).

The pilot's observed restart behaviour was [within this envelope /
specifically measured at N ms / not measured in this pilot].

[For Witness pilots, also acknowledge:]
> **Witness-side anchoring removed in v0.1.0** (per
> `SPEC_DECISIONS.md` D50.13). Time attestation for Witness `.owp`
> files in v0.1.0 is via storage-layer recipe (see §3 above);
> Witness-side anchoring returns post-MVP behind a customer-driven
> OWP format bump.

## 6. Operational handoff

The following deliverables were transferred to the customer:

- [ ] Onde [Witness / Store] container images, digest pinned.
- [ ] Customer license key and license public key.
- [ ] Configuration as code (committed to customer's
      `[repo]`).
- [ ] `onde-cli` jar via [Channel 1 / Channel 2 / Channel 3 / mixed]
      with verified GPG signature.
- [ ] `onde-verify` CLI jar (Apache 2.0).
- [ ] Generated `.owp` files covering the pilot window, in customer-
      controlled storage at [path].
- [ ] Operator runbook (`docs/runbook.md` from delivery package,
      adapted for customer environment).
- [ ] Documentation: deployment guide, configuration reference,
      verifier routing matrix.

## 7. Evidence package

The complete evidence package is delivered at [path or secure
download link] and contains:

- The `.owp` files above (or representative sample for very large
  pilots).
- Verification logs from the Java CLI runs.
- Deployment logs (redacted of sensitive operational detail).
- Acceptance test scripts and outputs.
- This Acceptance Document.

The evidence package is itself signed by Aryamind's release GPG key
for chain-of-custody purposes.

## 8. Post-pilot relationship

The pilot's conclusion does not create an automatic ongoing support
obligation. Post-pilot options are discussed in the retrospective
and (if the customer proceeds) covered by a separate Statement of
Work or multi-year agreement. The customer's deployment will continue
to operate against the existing license through its expiry date
([date]).

If the customer chooses NOT to proceed with a post-pilot agreement:

- The deployed software continues to operate through the license
  expiry date.
- After expiry, the proprietary modules will refuse to start; the
  customer retains the `.owp` files generated during the pilot
  (these are the customer's property).
- The Apache 2.0 verifier (`onde-verify`) continues to operate
  indefinitely — the verifiability of the pilot's `.owp` files
  survives the Onde vendor lifecycle.

## 9. Sign-off

By signing below, both parties agree that the pilot has been
delivered against the acceptance criteria above [with / without]
caveats noted in §2, and that the final 50% pilot fee is now due
per the payment terms in the Statement of Work.

| Party     | Name | Title | Signature | Date |
|-----------|------|-------|-----------|------|
| Customer  |      |       |           |      |
| Aryamind  |      |       |           |      |

---

## Internal notes — preparing the document

- Fill out this template in the week leading up to the acceptance
  meeting; do not present a half-completed document to the customer.
- The §2 status entries should be defensible — if any criterion is
  "Met with caveat", the caveat must be documented honestly with
  what it means for the customer's downstream use of the proofs.
- The §6 checklist must be checked against actual delivery, not
  anticipated delivery.
- The §7 evidence package must exist and be downloadable BEFORE the
  acceptance meeting; do not present an acceptance document with a
  promise to deliver evidence later.

## References

- `../shared/verifier-routing.md` — Java CLI as authoritative
  verifier.
- `../shared/time-anchoring-config.md` — anchoring configuration
  and Witness-side note.
- `SPEC_DECISIONS.md` Q3 / F-7 — producer-restart trade-off.
- `SPEC_DECISIONS.md` D50.13 — Witness-side anchor removal.
- `SPEC_DECISIONS.md` D-CC1-D-CC4 — cross-impl conformance.
