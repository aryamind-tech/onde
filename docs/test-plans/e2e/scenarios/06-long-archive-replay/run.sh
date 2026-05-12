#!/usr/bin/env bash
# Scenario 06 — long-archive forensic replay.
#
# Produce one Witness .owp from a 200-event stream, then verify it
# three ways:
#   A) immediate, default clock
#   B) clock-drift simulation via ONDE_VERIFY_NOW_OVERRIDE = now + 6 months
#   C) cold-storage replay (copy archive to a different path, verify)
#
# All three must PASS with identical Result: line and identical
# Events covered: count. That equality demonstrates verifier
# time- and location-independence for v0.1.0 Witness archives.

set -euo pipefail

E2E_SCENARIO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export E2E_SCENARIO_DIR

# shellcheck source=../../lib/common.sh
source "${E2E_SCENARIO_DIR}/../../lib/common.sh"

SCENARIO="06-long-archive-replay"
PROJECT="onde-e2e-06"
TOPIC="e2e-06-events"
EVENT_COUNT=200

E2E_RESULTS_DIR="$(scenario_results_dir "${SCENARIO}")"
export E2E_RESULTS_DIR
mkdir -p "${E2E_RESULTS_DIR}"

cleanup() {
    e2e_compose "${PROJECT}" logs witness > "${E2E_RESULTS_DIR}/witness.log" 2>&1 || true
    stop_stack "${PROJECT}"
}
trap cleanup EXIT INT TERM

log "scenario=${SCENARIO} project=${PROJECT} topic=${TOPIC} count=${EVENT_COUNT}"

rm -rf "${E2E_SCENARIO_DIR}/output"
mkdir -p "${E2E_SCENARIO_DIR}/output"

start_kafka_and_witness "${PROJECT}"
publish_events "${PROJECT}" "${TOPIC}" "${EVENT_COUNT}"
wait_for_owp_files 1 180

# Locate the single .owp file.
OWP_FILE="$(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' | head -1)"
if [[ -z "${OWP_FILE}" ]]; then
    fail "no .owp file produced"
fi
log "archive: ${OWP_FILE}"

# ---------------------------------------------------------------
# Verification A — immediate, default clock
# ---------------------------------------------------------------
log "Verification A: immediate"
A_OUT="${E2E_RESULTS_DIR}/verify-A-immediate.txt"
if ! run_verify_cli "${OWP_FILE}" "${A_OUT}"; then
    fail "Verification A (immediate) returned non-zero exit"
fi
A_RESULT="$(grep '^Result:' "${A_OUT}" || true)"
A_EVENTS="$(awk -F': *' '/^Events covered:/ {print $2}' "${A_OUT}")"
log "A: ${A_RESULT} / events=${A_EVENTS}"
if ! grep -q '^Result: VERIFIED' "${A_OUT}"; then
    fail "Verification A did not PASS"
fi

# ---------------------------------------------------------------
# Verification B — clock-drift simulation
#
# Set ONDE_VERIFY_NOW_OVERRIDE to (now + 6 months) in epoch seconds.
# date arithmetic differs between GNU and BSD coreutils; we cover
# both forms and fall back to a fixed +183 day offset using `date +%s`
# plus arithmetic if neither parser handles the relative form.
# ---------------------------------------------------------------
SIX_MONTHS_SEC=$((6 * 30 * 24 * 3600))
FUTURE_EPOCH=$(($(date +%s) + SIX_MONTHS_SEC))
log "Verification B: clock-drift ONDE_VERIFY_NOW_OVERRIDE=${FUTURE_EPOCH} (now + ${SIX_MONTHS_SEC}s)"

B_OUT="${E2E_RESULTS_DIR}/verify-B-clock-drift.txt"
if ! ONDE_VERIFY_NOW_OVERRIDE="${FUTURE_EPOCH}" \
        run_verify_cli "${OWP_FILE}" "${B_OUT}"; then
    fail "Verification B (clock-drift) returned non-zero exit — verifier verdict should not depend on Instant.now()"
fi
B_RESULT="$(grep '^Result:' "${B_OUT}" || true)"
B_EVENTS="$(awk -F': *' '/^Events covered:/ {print $2}' "${B_OUT}")"
log "B: ${B_RESULT} / events=${B_EVENTS}"

if [[ "${A_RESULT}" != "${B_RESULT}" ]]; then
    fail "Verdict mismatch: A=${A_RESULT} vs B=${B_RESULT} (clock-drift should not change verdict)"
fi
if [[ "${A_EVENTS}" != "${B_EVENTS}" ]]; then
    fail "Chain length mismatch: A=${A_EVENTS} vs B=${B_EVENTS}"
fi

# ---------------------------------------------------------------
# Verification C — cold-storage replay
# ---------------------------------------------------------------
COLD="${E2E_RESULTS_DIR}/cold-storage"
mkdir -p "${COLD}"
cp "${OWP_FILE}" "${COLD}/aged-archive.owp"
log "Verification C: cold-storage replay from ${COLD}/aged-archive.owp"

C_OUT="${E2E_RESULTS_DIR}/verify-C-cold-replay.txt"
if ! run_verify_cli "${COLD}/aged-archive.owp" "${C_OUT}"; then
    fail "Verification C (cold-storage) returned non-zero exit"
fi
C_RESULT="$(grep '^Result:' "${C_OUT}" || true)"
C_EVENTS="$(awk -F': *' '/^Events covered:/ {print $2}' "${C_OUT}")"
log "C: ${C_RESULT} / events=${C_EVENTS}"

if [[ "${A_RESULT}" != "${C_RESULT}" ]]; then
    fail "Verdict mismatch: A=${A_RESULT} vs C=${C_RESULT}"
fi
if [[ "${A_EVENTS}" != "${C_EVENTS}" ]]; then
    fail "Chain length mismatch: A=${A_EVENTS} vs C=${C_EVENTS}"
fi

if [[ "${A_EVENTS}" -ne "${EVENT_COUNT}" ]]; then
    fail "Chain length ${A_EVENTS} != expected ${EVENT_COUNT}"
fi

log "Scenario ${SCENARIO} PASS: 3 verifications consistent (immediate, +6mo clock, cold-replay)"

write_results_summary "${SCENARIO}" "PASS" "${E2E_RESULTS_DIR}" \
    "event_count: ${EVENT_COUNT}
chain_length_verified: ${A_EVENTS}
verifications:
  A_immediate: ${A_RESULT}
  B_clock_drift_plus_6mo: ${B_RESULT}
  C_cold_storage_replay: ${C_RESULT}
verdict_consistency: confirmed
clock_drift_epoch: ${FUTURE_EPOCH}"
