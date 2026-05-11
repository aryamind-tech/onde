#!/usr/bin/env bash
# Scenario 01 — single-producer happy path.
#
# Kafka producer (1000 JSON events) → Witness → .owp archive → verify CLI → PASS.
#
# Acceptance:
#   - Witness writes exactly one .owp file (max_event_count=1000, count=1000)
#   - onde-verify reports VERIFIED with Events=1000

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="01-single-producer-happy-path"
PROJECT="onde-e2e-01"
TOPIC="e2e-01-events"
EVENT_COUNT=1000

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"
mkdir -p "${E2E_SCENARIO_DIR}/output"

cleanup() {
    e2e_compose "${PROJECT}" logs witness > "${E2E_RESULTS_DIR}/witness.log" 2>&1 || true
    stop_stack "${PROJECT}"
}
trap cleanup EXIT INT TERM

log "scenario=${SCENARIO} project=${PROJECT} topic=${TOPIC} count=${EVENT_COUNT}"
log "results=${E2E_RESULTS_DIR}"

# Fresh state.
rm -rf "${E2E_SCENARIO_DIR}/output"
mkdir -p "${E2E_SCENARIO_DIR}/output"

start_kafka_and_witness "${PROJECT}"

publish_events "${PROJECT}" "${TOPIC}" "${EVENT_COUNT}"

wait_for_owp_files 1 180

if ! verify_all_owp "${E2E_RESULTS_DIR}"; then
    fail "one or more .owp files failed verification"
fi

# Spot-check the per-file event count.
TOTAL_EVENTS="$(total_event_count "${E2E_RESULTS_DIR}")"
if [[ "${TOTAL_EVENTS}" -ne "${EVENT_COUNT}" ]]; then
    fail "expected ${EVENT_COUNT} events across .owp files; verifier reported ${TOTAL_EVENTS}"
fi

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "events_produced: ${EVENT_COUNT}
events_verified: ${TOTAL_EVENTS}
owp_files: $(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' | wc -l)"

log "Scenario ${SCENARIO} PASS"
