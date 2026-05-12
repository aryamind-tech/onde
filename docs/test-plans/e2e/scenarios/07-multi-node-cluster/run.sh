#!/usr/bin/env bash
# Scenario 07 — multi-node cluster coordination.
#
# Invokes the existing ThreeNodeClusterIntegrationTest in onde-store —
# @Test methods covering primary failover, DEGRADED semantics,
# WRITE_BLOCKED, chain integrity across failover, plus the LAUNCH.06
# Item 7 in-JVM throughput baseline.
#
# Scenario PASSES if the test class passes end-to-end. No duplication
# of cluster setup — the existing harness uses real etcd via
# Testcontainers and is the canonical multi-node coverage.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="07-multi-node-cluster"
STORE_DIR="/home/othman/projects/onde-store"
TEST_CLASS="ThreeNodeClusterIntegrationTest"

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

log "scenario=${SCENARIO} store=${STORE_DIR} test=${TEST_CLASS}"
log "(invokes existing 3-node cluster integration test — no harness duplication)"

cd "${STORE_DIR}"

TEST_LOG="${E2E_RESULTS_DIR}/mvn-test.log"
if ! mvn -B -ntp -pl store-server -Dtest="${TEST_CLASS}" test > "${TEST_LOG}" 2>&1; then
    tail -60 "${TEST_LOG}" >&2
    fail "${TEST_CLASS} did not pass"
fi

SUMMARY_LINE="$(grep -E '^\[INFO\] Tests run: [0-9]+,.*--' "${TEST_LOG}" | tail -1)"
RAN="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$2); print $2}')"
FAILED="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$4); print $4}')"
ERRORS="$(echo "${SUMMARY_LINE}" | awk -F'[:,]' '/Tests run/ {gsub(/ /,"",$6); print $6}')"
ELAPSED="$(echo "${SUMMARY_LINE}" | awk -F'elapsed:' '{print $2}' | awk '{print $1}')"

log "tests: ran=${RAN:-?} failed=${FAILED:-?} errors=${ERRORS:-?} elapsed=${ELAPSED:-?}s"

if [[ "${RAN:-0}" -lt 4 ]]; then
    fail "expected ≥4 cluster integration test methods, ran ${RAN}"
fi
if [[ "${FAILED:-0}" -ne 0 || "${ERRORS:-0}" -ne 0 ]]; then
    fail "tests reported failures=${FAILED} errors=${ERRORS}"
fi

# Surface the LAUNCH.06 Item 7 baseline JSON into the scenario results.
BASELINE_SRC="${STORE_DIR}/store-server/target/cluster-coordination-baseline.json"
if [[ -f "${BASELINE_SRC}" ]]; then
    cp "${BASELINE_SRC}" "${E2E_RESULTS_DIR}/cluster-coordination-baseline.json"
    log "captured Item-7 baseline: ${E2E_RESULTS_DIR}/cluster-coordination-baseline.json"
fi

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "tests_run: ${RAN}
tests_elapsed_seconds: ${ELAPSED:-?}
test_class: ${TEST_CLASS}
note: 'multi-node coordination Stage-C gate; ThreeNodeClusterIntegrationTest is the canonical harness, scenario 07 wires it into the e2e/ cadence without duplication'"

log "Scenario ${SCENARIO} PASS"
