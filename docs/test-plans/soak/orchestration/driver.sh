#!/usr/bin/env bash
# Soak test driver.
#
# Orchestrates a single soak scenario: starts the load generator,
# polls Onde metrics, captures the host state, optionally injects
# failures, and emits a single-file YAML summary the operator commits
# under ../expected-metrics/ after the run.
#
# This script is staging infrastructure — it is meant to be readable
# + tweakable by the operator. The first real soak run will surface
# rough edges; iterate on this file based on what's discovered.
#
# Copyright (c) 2026 Aryamind SARL.

set -euo pipefail

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
SOAK_ROOT="$( cd "${SCRIPT_DIR}/.." && pwd )"

# ----------------------------------------------------------------
# Defaults
# ----------------------------------------------------------------

SCENARIO=""
TARGET="witness"                          # witness | store
RATE=1000                                 # events/sec
PAYLOAD_BYTES=1024
DURATION_SECS=86400                       # 24h
SAMPLE_INTERVAL_SECS=60
METRICS_OUT=""
ONDE_METRICS_URL="http://127.0.0.1:9090/metrics"
NODE_METRICS_URL="http://127.0.0.1:9100/metrics"
SEGMENT_SIZE_MIB=64
RESTART_ITERATIONS=0
TARGET_FILLS=""                           # e.g. "80,90,95"
DATA_PARTITION=""

# ----------------------------------------------------------------
# argparse
# ----------------------------------------------------------------

usage() {
    cat <<EOF
Usage: $0 --scenario <name> --target <witness|store> [options]

Required:
  --scenario <name>     one of: baseline-24h | restart-recovery-128mib |
                                disk-pressure | tsa-anchor-cadence |
                                segment-rotation | replication-catchup
  --target <which>      witness | store (default: witness)

Common options:
  --rate <events/sec>             load gen rate (default: 1000)
  --payload-bytes <n>             event payload size (default: 1024)
  --duration <secs>               total run duration (default: 86400)
  --sample-interval <secs>        metrics poll interval (default: 60)
  --metrics-out <path>            output YAML path (default: /tmp/soak-<scenario>-<ts>.yml)
  --onde-metrics-url <url>        Onde /metrics endpoint (default: http://127.0.0.1:9090/metrics)
  --node-metrics-url <url>        node_exporter /metrics endpoint (default: http://127.0.0.1:9100/metrics)

Scenario-specific:
  --segment-size-mib <n>          Chronicle blockSize override (scenarios 02, 05)
  --restart-iterations <n>        kill -9 + restart loop count (scenario 02)
  --target-fills <csv>            checkpoint fills like "80,90,95" (scenario 03)
  --data-partition <path>         partition path for df monitoring (scenario 03)

  -h, --help                      show this help and exit
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --scenario)            SCENARIO="$2";            shift 2;;
        --target)              TARGET="$2";              shift 2;;
        --rate)                RATE="$2";                shift 2;;
        --payload-bytes)       PAYLOAD_BYTES="$2";       shift 2;;
        --duration)            DURATION_SECS="$2";       shift 2;;
        --sample-interval)     SAMPLE_INTERVAL_SECS="$2"; shift 2;;
        --metrics-out)         METRICS_OUT="$2";         shift 2;;
        --onde-metrics-url)    ONDE_METRICS_URL="$2";    shift 2;;
        --node-metrics-url)    NODE_METRICS_URL="$2";    shift 2;;
        --segment-size-mib)    SEGMENT_SIZE_MIB="$2";    shift 2;;
        --restart-iterations)  RESTART_ITERATIONS="$2";  shift 2;;
        --target-fills)        TARGET_FILLS="$2";        shift 2;;
        --data-partition)      DATA_PARTITION="$2";      shift 2;;
        -h|--help)             usage; exit 0;;
        *)                     echo "unknown option: $1" >&2; usage; exit 2;;
    esac
done

[[ -z "${SCENARIO}" ]] && { echo "ERROR: --scenario required" >&2; usage; exit 2; }
[[ -z "${METRICS_OUT}" ]] && METRICS_OUT="/tmp/soak-${SCENARIO}-$(date -u +%Y%m%dT%H%M%SZ).yml"

# ----------------------------------------------------------------
# Helpers
# ----------------------------------------------------------------

now()    { date -u +%Y-%m-%dT%H:%M:%SZ; }
log()    { echo "[$(now)] $*" >&2; }

# Pull a single Prometheus metric value. Returns empty on failure.
# Usage: prom_metric <url> <metric_name>
prom_metric() {
    local url="$1" name="$2"
    curl -fsS "${url}" 2>/dev/null \
      | awk -v n="${name}" '$0 !~ /^#/ && $1 ~ "^"n"($|{)" { print $NF; exit }' \
      || true
}

snapshot_host() {
    cat <<EOF
  disk_used_pct: $(df -P "${DATA_PARTITION:-/}" | awk 'NR==2 {gsub("%",""); print $5}')
  disk_free_kb: $(df -P "${DATA_PARTITION:-/}" | awk 'NR==2 {print $4}')
  mem_used_kb: $(awk '/MemTotal/ {t=$2} /MemAvailable/ {a=$2} END {print t-a}' /proc/meminfo)
  fds_open: $(ls /proc/*/fd 2>/dev/null | wc -l)
  load_avg_1m: $(awk '{print $1}' /proc/loadavg)
EOF
}

snapshot_onde() {
    local heap fd_open gc_p99 anchor_count segment_count
    heap=$(prom_metric "${ONDE_METRICS_URL}" "jvm_memory_used_bytes")
    fd_open=$(prom_metric "${ONDE_METRICS_URL}" "process_open_fds")
    gc_p99=$(prom_metric "${ONDE_METRICS_URL}" "jvm_gc_pause_seconds_max")
    anchor_count=$(prom_metric "${ONDE_METRICS_URL}" "onde_anchor_total")
    segment_count=$(prom_metric "${ONDE_METRICS_URL}" "onde_segment_count")
    cat <<EOF
  jvm_heap_bytes: ${heap:-null}
  process_open_fds: ${fd_open:-null}
  jvm_gc_pause_seconds_max: ${gc_p99:-null}
  onde_anchor_total: ${anchor_count:-null}
  onde_segment_count: ${segment_count:-null}
EOF
}

# ----------------------------------------------------------------
# Main flow
# ----------------------------------------------------------------

log "Scenario: ${SCENARIO}"
log "Target:   ${TARGET}"
log "Output:   ${METRICS_OUT}"
log "Duration: ${DURATION_SECS}s ($(( DURATION_SECS / 3600 ))h)"
log "Rate:     ${RATE} events/sec × ${PAYLOAD_BYTES}B"

# Emit header. Each scenario block under "samples" is a YAML list item.
{
    echo "# Soak test result — ${SCENARIO}"
    echo "# Generated by orchestration/driver.sh"
    echo "scenario: ${SCENARIO}"
    echo "target: ${TARGET}"
    echo "started_at: $(now)"
    echo "host:"
    echo "  hostname: $(hostname)"
    echo "  kernel: $(uname -r)"
    echo "parameters:"
    echo "  rate_events_per_sec: ${RATE}"
    echo "  payload_bytes: ${PAYLOAD_BYTES}"
    echo "  duration_secs: ${DURATION_SECS}"
    echo "  sample_interval_secs: ${SAMPLE_INTERVAL_SECS}"
    echo "  segment_size_mib: ${SEGMENT_SIZE_MIB}"
    echo "  data_partition: ${DATA_PARTITION:-(none)}"
    echo ""
    echo "t0:"
    echo " host:"
    snapshot_host
    echo " onde:"
    snapshot_onde
    echo ""
    echo "samples:"
} > "${METRICS_OUT}"

log "t=0 snapshot written"

# Start load generator. Background; track PID for cleanup.
LOADGEN_LOG="/tmp/soak-${SCENARIO}-loadgen.log"
log "Spawning load generator (log: ${LOADGEN_LOG})"

python3 "${SCRIPT_DIR}/load-generator.py" \
    --target "${TARGET}" \
    --rate "${RATE}" \
    --payload-bytes "${PAYLOAD_BYTES}" \
    --duration "${DURATION_SECS}" \
    > "${LOADGEN_LOG}" 2>&1 &
LOADGEN_PID=$!

cleanup() {
    log "Cleanup: stopping load gen (pid ${LOADGEN_PID})"
    kill -TERM "${LOADGEN_PID}" 2>/dev/null || true
    wait "${LOADGEN_PID}" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

# Sampling loop.
SAMPLES=0
END_AT=$(( $(date +%s) + DURATION_SECS ))
while [[ $(date +%s) -lt ${END_AT} ]]; do
    sleep "${SAMPLE_INTERVAL_SECS}"
    SAMPLES=$((SAMPLES + 1))
    {
        echo "  - at: $(now)"
        echo "    host:"
        snapshot_host | sed 's/^/  /'
        echo "    onde:"
        snapshot_onde | sed 's/^/  /'
    } >> "${METRICS_OUT}"
    log "Sample ${SAMPLES} written"
done

# End-of-run footer.
{
    echo ""
    echo "tN:"
    echo " host:"
    snapshot_host
    echo " onde:"
    snapshot_onde
    echo ""
    echo "ended_at: $(now)"
    echo "samples_count: ${SAMPLES}"
} >> "${METRICS_OUT}"

log "Run complete. Metrics: ${METRICS_OUT}"
log "Next: review the YAML, replace expected-metrics placeholder if this is the canonical baseline."
