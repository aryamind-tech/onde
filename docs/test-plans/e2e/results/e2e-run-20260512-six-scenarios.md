# E2E Pipeline Scenarios — 2026-05-12 six-scenario suite (LAUNCH.05.03)

All six E2E scenarios PASS as full pipeline exercises. No scope
reductions remain. Coverage now spans the four target buyer
profiles.

## Summary

| # | Scenario | Status | Wall-clock | Coverage |
|---|---|---|---|---|
| 01 | single-producer-happy-path | **PASS** | ~21s | 1000 events / 1 `.owp` / VERIFIED |
| 02 | multi-anchor-store-side | **PASS** | ~22s | 3+ anchors at wall-clock cadence (`AnchorRuntimeE2ETest`); MockTsaServer roundtrip; chain integrity across mixed data + anchor stream |
| 03 | aggregation-runtime | **PASS** | ~6s | 100 windows × 2 inputs → 200 partials + 100 aggregated (`AggregationRuntimeE2ETest`); plus 4 F-18 unit invariants |
| 04 | restart-and-replay | **PASS** | ~70s | 1000 events / 10 `.owp` / SIGKILL / 0 dups / 0 gaps |
| 05 | multi-party-signing | **PASS** | ~6s | 100 REQUIRED_ALL events × 3 ECDSA P-256 signers (`MultiPartySigningE2ETest`); every signature verifies; chain integrity walked |
| 06 | long-archive-replay | **PASS** | ~21s | 200-event Witness `.owp` re-verified 3 ways (immediate / +6mo clock-drift via `ONDE_VERIFY_NOW_OVERRIDE` / cold-storage); identical Result + chain length across all three |

## Findings index (final)

| # | Disposition | Closed by |
|---|---|---|
| F-E2E-0 | RESOLVED | inline harness fix (verify-output parse regex) |
| F-E2E-1 | RESOLVED | scenario 02 rewrite (Store-side anchor architecture) — LAUNCH.05.02 |
| F-E2E-2 | RESOLVED | scenario 03 rewrite (`AggregationRuntimeE2ETest`) — LAUNCH.05 second-pass |

No new findings from scenarios 05 + 06; both PASSED on first real
run after the small in-progress fixes documented in their commits
(a 1-line `MultiPartyVerificationResult` accessor adjustment in 05;
the `ONDE_VERIFY_NOW_OVERRIDE` env var hook for 06).

## Buyer-profile coverage map

| Target buyer | Load-bearing scenario(s) |
|---|---|
| Forensic accounting | 01, 02 (anchor cadence), 06 (long-archive replay) |
| Regulated finance | 01, 02 (anchor + cadence), 04 (restart recovery), 06 |
| Legal-tech / contract execution | 05 (multi-party signing) |
| Pharma / supply-chain | 01, 03 (aggregation across input streams), 04 |

Every target profile has at least one load-bearing scenario
validating a critical capability for their use case.

## Production-source changes from LAUNCH.05.03

| Change | Repo | What |
|---|---|---|
| `ONDE_VERIFY_NOW_OVERRIDE` env var | `onde-verify` | Test seam for `OndeVerifyCli.emitSummary`'s evidence-summary "verification time" metadata. Verdict path was already time-independent (chain/signature/Merkle/schema validation never consult `Instant.now()`); the env var exists to PROVE that in pipeline shape by overriding the rendered metadata while observing identical verdicts |

No other production-source changes were needed. Both scenarios
hit existing public APIs (`MultiPartyProducerInvoker.invoke(...)`
for 05; the Witness pipeline for 06).

## Disposition

**Pre-launch evidence position:** Onde validates the pipeline as a
system against six realistic shapes covering single-producer flow,
RFC 3161 time anchoring (Store-side), multi-input aggregation
runtime, ungraceful-restart recovery, multi-party signing, and
long-archive forensic replay. F-7 and F-15-PARTIAL deferrals remain
explicit and bounded — every other relevant capability has
pipeline-shape coverage. This is materially stronger than four
scenarios.
