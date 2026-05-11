#!/usr/bin/env bash
# Scenario 02 — multi-day HLC range.
#
# 1500 events split into 3 daily batches (payload-side timestamps).
# Witness HLC is wall-clock-derived; the payload ts is for verifier
# spot-checks only. See README.md for the scope-reduction rationale.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="02-multi-day-hlc-range"
PROJECT="onde-e2e-02"
TOPIC="e2e-02-events"
BATCH_SIZE=500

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

# Three daily batches.
NOW="$(date -u +%s)"
DAY=86400
publish_events "${PROJECT}" "${TOPIC}" "${BATCH_SIZE}" "$((NOW - 3 * DAY))"
publish_events "${PROJECT}" "${TOPIC}" "${BATCH_SIZE}" "$((NOW - 2 * DAY))"
publish_events "${PROJECT}" "${TOPIC}" "${BATCH_SIZE}" "$((NOW - 1 * DAY))"

wait_for_owp_files 1 240

if ! verify_all_owp "${E2E_RESULTS_DIR}"; then
    fail "one or more .owp files failed verification"
fi

TOTAL_EVENTS="$(total_event_count "${E2E_RESULTS_DIR}")"
EXPECTED=$((BATCH_SIZE * 3))
if [[ "${TOTAL_EVENTS}" -ne "${EXPECTED}" ]]; then
    fail "expected ${EXPECTED} events; verifier reported ${TOTAL_EVENTS}"
fi

OWP_COUNT="$(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' | wc -l)"

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "events_produced: ${EXPECTED}
events_verified: ${TOTAL_EVENTS}
owp_files: ${OWP_COUNT}
batches: 3
batch_size: ${BATCH_SIZE}
day_spread: 3"

log "Scenario ${SCENARIO} PASS"
