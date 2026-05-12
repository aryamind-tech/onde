#!/usr/bin/env bash
# Scenario 02 — multi-anchor Store-side time anchoring.
#
# Invokes the AnchorRuntimeE2ETest integration test in onde-store.
# That test boots a real OndeNodeServer with MockTsaServer + a short
# 3s cadence, lets the scheduler fire at wall-clock cadence for ~11
# seconds, then walks the producer chain validating anchor presence,
# anchor decode, chain integrity, and request-count matching.
#
# See README.md for the architectural framing — why the original
# Witness-side scope reduction (F-E2E-1) was wrong-shaped and what
# Store-side validation closes the gap.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="02-multi-anchor-store-side"
STORE_DIR="/home/othman/projects/onde-store"
TEST_CLASS="AnchorRuntimeE2ETest"

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

log "scenario=${SCENARIO} store=${STORE_DIR} test=${TEST_CLASS}"

cd "${STORE_DIR}"

TEST_LOG="${E2E_RESULTS_DIR}/mvn-test.log"
if ! mvn -B -ntp -Dtest="${TEST_CLASS}" test > "${TEST_LOG}" 2>&1; then
    tail -50 "${TEST_LOG}" >&2
    fail "${TEST_CLASS} did not pass"
fi

# Parse surefire summary.
SUMMARY_LINE="$(grep -E '^\[INFO\] Tests run: [0-9]+,.*--' "${TEST_LOG}" | tail -1)"
RAN="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$2); print $2}')"
FAILED="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$4); print $4}')"
ERRORS="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$6); print $6}')"
SKIPPED="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$8); print $8}')"
ELAPSED="$(echo "${SUMMARY_LINE}" | awk -F'elapsed:' '{print $2}' | awk '{print $1}')"

log "tests: ran=${RAN:-?} failed=${FAILED:-?} errors=${ERRORS:-?} elapsed=${ELAPSED:-?}s"

if [[ "${RAN:-0}" -ne 1 ]]; then
    fail "expected exactly 1 test method (${TEST_CLASS}.anchorSchedulerAtWallClockCadence), ran ${RAN}"
fi
if [[ "${FAILED:-0}" -ne 0 || "${ERRORS:-0}" -ne 0 ]]; then
    fail "tests reported failures=${FAILED} errors=${ERRORS}"
fi

# Surface the scheduler-side notice from the test log into the summary.
SCHEDULER_LINE="$(grep "store time anchor scheduler started" "${TEST_LOG}" | tail -1 || true)"

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "tests_run: ${RAN}
tests_elapsed_seconds: ${ELAPSED:-?}
test_class: ${TEST_CLASS}
scheduler_config: '${SCHEDULER_LINE}'
note: 'wall-clock anchor cadence at 3s, validated end-to-end with MockTsaServer'"

log "Scenario ${SCENARIO} PASS"
