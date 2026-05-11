# Expected-metrics fixtures

Placeholder shapes that the operator's first real soak run fills in
with baseline numbers. Subsequent runs compare against these values to
detect regressions.

## Files

- `baseline-24h.yml` — populated by scenario 01's first successful
  24h run. The driver writes a candidate file to
  `/tmp/soak-baseline-<ts>.yml`; the operator reviews, sanity-checks,
  and copies it here.
- `thresholds.yml` — generic acceptance thresholds applied to every
  soak run regardless of scenario. Tightened over time as baselines
  prove out.

## Workflow

1. Run scenario (e.g. `./orchestration/driver.sh --scenario baseline-24h ...`).
2. Driver writes `/tmp/soak-<scenario>-<timestamp>.yml`.
3. Operator reviews the YAML; if it represents a healthy soak,
   replace the corresponding `baseline-*.yml` (or `thresholds.yml`)
   in this directory with the real numbers.
4. Commit. The next soak run can then `diff` against the baseline.

## Diff tooling (post-v0.1.0 roadmap)

A `compare-metrics.py` script that walks the current run's YAML and
the baseline, flags any metric whose end-of-run value falls outside
`baseline * tolerance` is a v0.1.x follow-up. Manual diff is
sufficient for the first few runs.
