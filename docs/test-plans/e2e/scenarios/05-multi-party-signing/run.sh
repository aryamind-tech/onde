#!/usr/bin/env bash
# Scenario 05 — multi-party signing pipeline E2E.
#
# Invokes MultiPartySigningE2ETest in onde-sdk-java-pro. That test
# exercises the production MultiPartyProducerInvoker path: real
# ECDSA P-256 keypairs, real chain head store, 100 multi-party
# events × 3 signers each, full per-event signature verification
# via the production MultiPartySignatureVerifier, chain integrity
# walked end-to-end.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="05-multi-party-signing"
SDK_PRO_DIR="/home/othman/projects/onde-sdk-java-pro"
TEST_CLASS="MultiPartySigningE2ETest"

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

log "scenario=${SCENARIO} sdk-pro=${SDK_PRO_DIR} test=${TEST_CLASS}"

cd "${SDK_PRO_DIR}"

TEST_LOG="${E2E_RESULTS_DIR}/mvn-test.log"
if ! mvn -B -ntp -Dtest="${TEST_CLASS}" test > "${TEST_LOG}" 2>&1; then
    tail -50 "${TEST_LOG}" >&2
    fail "${TEST_CLASS} did not pass"
fi

SUMMARY_LINE="$(grep -E '^\[INFO\] Tests run: [0-9]+,.*--' "${TEST_LOG}" | tail -1)"
RAN="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$2); print $2}')"
FAILED="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$4); print $4}')"
ERRORS="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$6); print $6}')"
ELAPSED="$(echo "${SUMMARY_LINE}" | awk -F'elapsed:' '{print $2}' | awk '{print $1}')"

log "tests: ran=${RAN:-?} failed=${FAILED:-?} errors=${ERRORS:-?} elapsed=${ELAPSED:-?}s"

if [[ "${RAN:-0}" -ne 1 ]]; then
    fail "expected exactly 1 test method, ran ${RAN}"
fi
if [[ "${FAILED:-0}" -ne 0 || "${ERRORS:-0}" -ne 0 ]]; then
    fail "tests reported failures=${FAILED} errors=${ERRORS}"
fi

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "tests_run: ${RAN}
tests_elapsed_seconds: ${ELAPSED:-?}
test_class: ${TEST_CLASS}
event_count: 100
signers_per_event: 3
mode: REQUIRED_ALL"

log "Scenario ${SCENARIO} PASS"
