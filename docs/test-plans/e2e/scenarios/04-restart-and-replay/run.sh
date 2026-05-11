#!/usr/bin/env bash
# Scenario 04 — restart and replay.
#
# Publish 500 events → SIGKILL Witness → restart → publish 500 more.
# All 1000 events must land in 10 .owp files with zero duplicates.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="04-restart-and-replay"
PROJECT="onde-e2e-04"
TOPIC="e2e-04-events"
HALF=500
EXPECTED_TOTAL=$((HALF * 2))
EXPECTED_FILES=10   # 1000 events / max_event_count 100

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

cleanup() {
    e2e_compose "${PROJECT}" logs witness > "${E2E_RESULTS_DIR}/witness.log" 2>&1 || true
    stop_stack "${PROJECT}"
}
trap cleanup EXIT INT TERM

log "scenario=${SCENARIO} project=${PROJECT} topic=${TOPIC}"

rm -rf "${E2E_SCENARIO_DIR}/output"
mkdir -p "${E2E_SCENARIO_DIR}/output"

start_kafka_and_witness "${PROJECT}"

# Phase 1: publish first half.
log "Phase 1: publish ${HALF} events"
publish_events "${PROJECT}" "${TOPIC}" "${HALF}"

# Wait for half the .owp files to land (5 files at rotation 100).
wait_for_owp_files 5 180
PRE_RESTART_COUNT="$(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' | wc -l)"
log "pre-restart .owp count = ${PRE_RESTART_COUNT}"

# Phase 2: SIGKILL Witness.
log "Phase 2: SIGKILL Witness container"
e2e_compose "${PROJECT}" kill -s KILL witness
# Wait for the container to fully exit before restart.
sleep 3

# Phase 3: restart Witness.
log "Phase 3: restart Witness"
e2e_compose "${PROJECT}" up -d witness
wait_for_witness_ready "${PROJECT}"

# Phase 4: publish second half.
log "Phase 4: publish ${HALF} more events"
publish_events "${PROJECT}" "${TOPIC}" "${HALF}"

# Wait for total .owp files to reach the expected count.
wait_for_owp_files "${EXPECTED_FILES}" 240

# Phase 5: verify every .owp file.
if ! verify_all_owp "${E2E_RESULTS_DIR}"; then
    fail "one or more .owp files failed verification across restart"
fi

# Phase 6: sum events covered must be exactly EXPECTED_TOTAL.
TOTAL_EVENTS="$(total_event_count "${E2E_RESULTS_DIR}")"
if [[ "${TOTAL_EVENTS}" -ne "${EXPECTED_TOTAL}" ]]; then
    if [[ "${TOTAL_EVENTS}" -gt "${EXPECTED_TOTAL}" ]]; then
        fail "duplicate events detected: ${TOTAL_EVENTS} > ${EXPECTED_TOTAL} (Witness committed Kafka offsets before flushing rotated .owp to disk)"
    else
        fail "lost events: ${TOTAL_EVENTS} < ${EXPECTED_TOTAL} (Witness committed Kafka offsets prematurely)"
    fi
fi

# Phase 7: confirm restart line appears in the captured log (witness.log
# captures the full container output from `compose logs witness`).
e2e_compose "${PROJECT}" logs witness > "${E2E_RESULTS_DIR}/witness.log" 2>&1
RESTART_COUNT="$(grep -c 'Witness server starting' "${E2E_RESULTS_DIR}/witness.log" || true)"
if [[ "${RESTART_COUNT}" -lt 2 ]]; then
    fail "expected ≥2 'Witness server starting' lines (one per restart); saw ${RESTART_COUNT}"
fi

OWP_COUNT="$(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' | wc -l)"

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "events_produced: ${EXPECTED_TOTAL}
events_verified: ${TOTAL_EVENTS}
owp_files: ${OWP_COUNT}
pre_restart_owp_files: ${PRE_RESTART_COUNT}
witness_starts_logged: ${RESTART_COUNT}"

log "Scenario ${SCENARIO} PASS"
