#!/usr/bin/env bash
# Scenario 03 — aggregation runtime.
#
# Exercises AggregationProducerProcessor + DefaultPartialAggregationEmitter
# via the existing onde-sdk-java-pro test class AggregationPartialEmissionTest.
# See README.md for the scope-reduction rationale (F-E2E-2).

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="03-aggregation-runtime"
SDK_PRO_DIR="/home/othman/projects/onde-sdk-java-pro"

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

log "scenario=${SCENARIO} sdk-pro=${SDK_PRO_DIR}"

cd "${SDK_PRO_DIR}"

# Run the F-18 closure test class. Output captures the BUILD SUCCESS
# + Tests run / passed counts for the summary.
TEST_LOG="${E2E_RESULTS_DIR}/mvn-test.log"
if ! mvn -B -ntp -Dtest=AggregationPartialEmissionTest test > "${TEST_LOG}" 2>&1; then
    tail -40 "${TEST_LOG}" >&2
    fail "AggregationPartialEmissionTest did not pass"
fi

# Extract the per-class summary line:
#   "Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: ..."
SUMMARY_LINE="$(grep -E '^\[INFO\] Tests run: [0-9]+,' "${TEST_LOG}" | tail -1 || true)"
RAN="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$2); print $2}')"
FAILED="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$4); print $4}')"
ERRORS="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$6); print $6}')"
SKIPPED="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$8); print $8}')"

log "tests: ran=${RAN:-?} failed=${FAILED:-?} errors=${ERRORS:-?} skipped=${SKIPPED:-?}"

if [[ "${RAN:-0}" -lt 4 ]]; then
    fail "expected ≥4 test methods, ran ${RAN}"
fi
if [[ "${FAILED:-0}" -ne 0 || "${ERRORS:-0}" -ne 0 ]]; then
    fail "tests reported failures=${FAILED} errors=${ERRORS}"
fi

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "tests_run: ${RAN}
tests_failed: ${FAILED}
tests_errors: ${ERRORS}
tests_skipped: ${SKIPPED}
test_class: AggregationPartialEmissionTest
scope_note: 'SDK-level integration; Kafka-roundtrip aggregator is F-E2E-2'"

log "Scenario ${SCENARIO} PASS"
