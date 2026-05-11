#!/usr/bin/env bash
# Shared E2E helpers. Sourced by every scenario's run.sh.
#
# Conventions:
#
#   E2E_LIB_DIR        absolute path to this lib/ directory
#   E2E_SCENARIO_DIR   absolute path to the calling scenario's directory
#   E2E_RESULTS_DIR    where the scenario writes its outputs
#   E2E_TOPIC          Kafka topic for this scenario
#
# All helpers exit non-zero on failure so `set -euo pipefail` in the
# caller propagates the failure.

E2E_LIB_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# -------------------------------------------------------------------
# logging
# -------------------------------------------------------------------

log() {
    echo "[$(date -u +%FT%TZ)] $*" >&2
}

fail() {
    echo "[$(date -u +%FT%TZ)] FAIL: $*" >&2
    exit 1
}

# -------------------------------------------------------------------
# scenario plumbing
# -------------------------------------------------------------------

scenario_results_dir() {
    # Each run gets its own timestamped subdirectory under results/.
    local scenario="$1"
    local stamp
    stamp="$(date -u +%Y%m%dT%H%M%SZ)"
    echo "${E2E_SCENARIO_DIR}/results/${stamp}"
}

# Bring up the compose stack for this scenario (Kafka + Witness).
# Uses a per-scenario compose project name so multiple scenarios can
# coexist on the same host (sequentially or in different terminals).
e2e_compose() {
    local project="$1"
    shift
    HOST_UID="$(id -u)" HOST_GID="$(id -g)" \
    E2E_LIB_DIR="${E2E_LIB_DIR}" \
    E2E_SCENARIO_DIR="${E2E_SCENARIO_DIR}" \
        docker compose \
            -f "${E2E_LIB_DIR}/docker-compose.yml" \
            -p "${project}" \
            "$@"
}

# Start Kafka + Witness; wait until Witness is consuming.
start_kafka_and_witness() {
    local project="$1"
    log "compose up: project=${project}"
    e2e_compose "${project}" up -d zookeeper kafka witness
    wait_for_kafka_ready "${project}"
    wait_for_witness_ready "${project}"
}

stop_stack() {
    local project="$1"
    log "compose down: project=${project}"
    e2e_compose "${project}" down -v --remove-orphans >/dev/null 2>&1 || true
}

wait_for_kafka_ready() {
    local project="$1"
    local i
    for i in $(seq 1 60); do
        if e2e_compose "${project}" exec -T kafka \
                kafka-topics --bootstrap-server localhost:9092 --list \
                >/dev/null 2>&1; then
            log "Kafka ready (attempt ${i})"
            return 0
        fi
        sleep 2
    done
    fail "Kafka did not become ready within 120s"
}

wait_for_witness_ready() {
    local project="$1"
    # Witness logs "Witness server starting: instance=..., input=..."
    # on a successful start. Poll the container log for that line.
    local i
    for i in $(seq 1 30); do
        if e2e_compose "${project}" logs witness 2>&1 \
                | grep -q "Witness server starting"; then
            log "Witness ready (attempt ${i})"
            return 0
        fi
        sleep 2
    done
    e2e_compose "${project}" logs witness >&2
    fail "Witness did not log readiness line within 60s"
}

# Publish a stream of JSON events to the Kafka topic via the running
# Kafka container's kafka-console-producer.
#
# Args:
#   $1  compose project name
#   $2  topic
#   $3  event count
#   $4  (optional) HLC-base epoch-seconds for the embedded timestamp;
#       defaults to "now". The witness derives HLC from wall clock; we
#       just write the requested timestamp into the JSON payload so a
#       verifier can spot-check the temporal range.
publish_events() {
    local project="$1"
    local topic="$2"
    local count="$3"
    local ts_base="${4:-$(date -u +%s)}"

    log "publish ${count} events to topic '${topic}' (ts_base=${ts_base})"

    # Build the producer payload as a single stdin stream.
    local i payloads=""
    for i in $(seq 1 "${count}"); do
        # Spread timestamps by 1 second per event for deterministic
        # ordering when ts_base is specified explicitly. The witness
        # HLC tracks wall clock, NOT the embedded payload timestamp;
        # the payload-side timestamp is for verifier spot-checks.
        local ts_iso
        ts_iso="$(date -u -d "@$((ts_base + i))" +%FT%TZ)"
        payloads+="$(printf '{"event_id":%d,"ts":"%s"}' "${i}" "${ts_iso}")
"
    done

    printf '%s' "${payloads}" | e2e_compose "${project}" exec -T kafka \
        kafka-console-producer \
            --bootstrap-server localhost:9092 \
            --topic "${topic}"
    log "publish complete"
}

# Wait for at least `expected_count` .owp files to land in the scenario
# output directory. Polls for up to `timeout_secs` seconds.
wait_for_owp_files() {
    local expected_count="$1"
    local timeout_secs="${2:-120}"
    local elapsed=0
    while [[ "${elapsed}" -lt "${timeout_secs}" ]]; do
        local found
        found="$(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' 2>/dev/null | wc -l)"
        if [[ "${found}" -ge "${expected_count}" ]]; then
            log "found ${found} .owp file(s) (waited ${elapsed}s)"
            return 0
        fi
        sleep 2
        elapsed=$((elapsed + 2))
    done
    fail "expected ${expected_count}+ .owp files within ${timeout_secs}s; found $(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' 2>/dev/null | wc -l)"
}

# Run onde-verify CLI against a single .owp file. Returns 0 on success;
# captures stdout to the named output path.
run_verify_cli() {
    local owp_file="$1"
    local output_path="$2"
    shift 2
    if ! java -jar "${E2E_LIB_DIR}/onde-verify.jar" "${owp_file}" "$@" \
            > "${output_path}" 2>&1; then
        return 1
    fi
    return 0
}

# Verify all .owp files under E2E_SCENARIO_DIR/output. Writes per-file
# verdicts to ${E2E_RESULTS_DIR}/verify-<basename>.txt and returns
# 0 iff every file verified.
verify_all_owp() {
    local results_dir="$1"
    local fail_count=0
    local owp_count=0
    while IFS= read -r owp; do
        owp_count=$((owp_count + 1))
        local base
        base="$(basename "${owp}" .owp)"
        if run_verify_cli "${owp}" "${results_dir}/verify-${base}.txt"; then
            log "verify ${base}: PASS"
        else
            log "verify ${base}: FAIL"
            fail_count=$((fail_count + 1))
        fi
    done < <(find "${E2E_SCENARIO_DIR}/output" -name '*.owp' | sort)

    if [[ "${owp_count}" -eq 0 ]]; then
        fail "no .owp files found under ${E2E_SCENARIO_DIR}/output"
    fi
    log "verified ${owp_count} .owp file(s), ${fail_count} failure(s)"
    return "${fail_count}"
}

# Sum the per-file "Events covered: N" counts across every verify-*.txt
# log. The verify CLI prints that header near the top of its text
# output (see onde-verify text formatter).
total_event_count() {
    local results_dir="$1"
    awk -F': *' '/^Events covered:/ {sum += $2} END {print sum+0}' \
        "${results_dir}"/verify-*.txt 2>/dev/null
}

# Write a YAML summary file at the end of the scenario.
write_results_summary() {
    local scenario="$1"
    local status="$2"   # PASS | FAIL
    local results_dir="$3"
    local extra="${4:-}"

    cat > "${results_dir}/summary.yml" <<EOF
scenario: ${scenario}
status: ${status}
ended_at: $(date -u +%FT%TZ)
results_dir: ${results_dir}
${extra}
EOF
    log "summary: ${results_dir}/summary.yml"
}
