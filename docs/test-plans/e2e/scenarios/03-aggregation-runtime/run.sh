#!/usr/bin/env bash
# Scenario 03 — aggregation runtime (real pipeline-shape harness).
#
# Executes AggregationRuntimeE2ETest — a minimal aggregator runtime
# that exercises the FULL @OndeAggregationProducer pipeline:
#
#   - two upstream `EventProducer`s writing real OndeEvents into
#     real Chronicle Queue chains via the production send() path
#   - `AggregationProducerProcessor` consuming both streams over a
#     100-correlation-window batch
#   - `DefaultPartialAggregationEmitter` writing `aggregation.partial`
#     lifecycle events to the aggregator's output chain (real
#     ProducerContext.writeLifecycleEvent path, not a capture mock)
#   - aggregated output events written via `outputProducer.write().send()`
#   - chain re-opened post-run; every event walked + chain integrity
#     asserted (parentHash linkage) + partial-vs-data counts checked
#
# Plus the existing AggregationPartialEmissionTest — F-18 closure
# invariants at unit level (per-checkpoint emission, completion
# ordering, replay byte-determinism, store-then-emit ordering).
#
# Both classes must PASS for the scenario to PASS.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="03-aggregation-runtime"
SDK_PRO_DIR="/home/othman/projects/onde-sdk-java-pro"
TEST_PATTERN="AggregationRuntimeE2ETest,AggregationPartialEmissionTest"

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

log "scenario=${SCENARIO} sdk-pro=${SDK_PRO_DIR}"
log "test pattern: ${TEST_PATTERN}"

cd "${SDK_PRO_DIR}"

TEST_LOG="${E2E_RESULTS_DIR}/mvn-test.log"
if ! mvn -B -ntp -Dtest="${TEST_PATTERN}" test > "${TEST_LOG}" 2>&1; then
    tail -40 "${TEST_LOG}" >&2
    fail "${TEST_PATTERN} did not pass"
fi

# Aggregate counts across all test classes. Each surefire "Tests run: X"
# line covers one class; sum them so the assertion reflects the full
# scenario, not just the last class.
RAN_TOTAL=0
FAILED_TOTAL=0
ERROR_TOTAL=0
SKIPPED_TOTAL=0
while IFS= read -r line; do
    R="$(echo "$line" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$2); print $2}')"
    F="$(echo "$line" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$4); print $4}')"
    E="$(echo "$line" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$6); print $6}')"
    S="$(echo "$line" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$8); print $8}')"
    RAN_TOTAL=$((RAN_TOTAL + ${R:-0}))
    FAILED_TOTAL=$((FAILED_TOTAL + ${F:-0}))
    ERROR_TOTAL=$((ERROR_TOTAL + ${E:-0}))
    SKIPPED_TOTAL=$((SKIPPED_TOTAL + ${S:-0}))
done < <(grep -E "^\[INFO\] Tests run: [0-9]+,.*--" "${TEST_LOG}")

log "tests: ran=${RAN_TOTAL} failed=${FAILED_TOTAL} errors=${ERROR_TOTAL} skipped=${SKIPPED_TOTAL}"

# Expect: 1 runtime test + 4 unit tests = 5 total. The unit-level
# tests stay on the scenario so the F-18 closure invariants are
# re-checked alongside the runtime harness on every Stage C run.
if [[ "${RAN_TOTAL}" -lt 5 ]]; then
    fail "expected ≥5 test methods, ran ${RAN_TOTAL}"
fi
if [[ "${FAILED_TOTAL}" -ne 0 || "${ERROR_TOTAL}" -ne 0 ]]; then
    fail "tests reported failures=${FAILED_TOTAL} errors=${ERROR_TOTAL}"
fi

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "tests_run: ${RAN_TOTAL}
tests_failed: ${FAILED_TOTAL}
tests_errors: ${ERROR_TOTAL}
tests_skipped: ${SKIPPED_TOTAL}
test_classes:
  - AggregationRuntimeE2ETest      # pipeline-shape harness (100 windows × 2 inputs → 200 partials + 100 outputs)
  - AggregationPartialEmissionTest # F-18 closure unit invariants (4 methods)"

log "Scenario ${SCENARIO} PASS"
