# Scenario 02 — Multi-day HLC range

Produce 1500 events whose embedded payload timestamps span 3 simulated
days (500 events at day -3, 500 at day -2, 500 at day -1). Verify the
Witness archive captures the full chain with HLC monotonicity preserved
across the wall-clock spread.

## Original prompt scope vs current scope

LAUNCH.05 originally called this "Multi-anchor temporal" and asked for
3 external time anchors to be emitted across the chain. **In v0.1.0,
Witness does NOT emit external time anchors** — the `D50 external time
anchoring (RFC 3161)` path is shipped on the **Store side only**, via
`DefaultStoreAnchorEmitter` per F-17 closure. The Witness-side TSA
config was removed in prompt 09.07.6 (F-19 / spec/code alignment
audit); re-introduction is tied to a Witness `.owp` schema bump
(post-MVP, customer-driven).

This is **finding F-E2E-1** (logged in `onde-verify-python/findings.md`
under LAUNCH.05). Scope reduction is the right call: shipping
Witness-side TSA in this session would require an `.owp` schema bump
+ verifier changes + customer-facing migration — far outside the ≤2h
fix-on-the-spot bound.

Reduced scenario 02 still exercises:
- Chain continuity across a wide range of payload timestamps
- Verifier behaviour on 1500-event archives (≥ the 1000-event scenario 01)
- HLC monotonicity at scale

For a real multi-anchor temporal scenario, run a Store-side E2E once
the Store pipeline has a runnable docker harness (post-launch).

## Steps

1. Bring up Compose stack (project `onde-e2e-02`).
2. Publish 500 events with embedded timestamps at day -3 from now.
3. Publish 500 events at day -2.
4. Publish 500 events at day -1.
5. Wait for the single .owp file (rotation == 1500).
6. Verify with onde-verify CLI. Confirm:
   - `Result: VERIFIED`
   - `Events covered: 1500`
7. Spot-check the verifier-reported Time range straddles the three
   wall-clock day groups.

## Success criteria

| Check | Acceptance |
|---|---|
| `.owp` file count | exactly 1 |
| Verify verdict | `Result: VERIFIED` |
| Total events | exactly 1500 |
| Verifier `Time range` | start and end timestamps differ by ≥ 1 second (witness HLC is wall-clock-derived; 1500 events at ≥1ms tick → spread ≥1s) |

## Out of scope

- Asserting 3 anchor leaves in the archive — Witness doesn't emit them
  in v0.1.0 (see F-E2E-1).
- Programmatic HLC injection — Witness derives HLC from real wall
  clock; the test stays compatible by writing wall-clock timestamps
  into the JSON payload only (payload-side, not HLC-side).
