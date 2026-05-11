#!/usr/bin/env bash
# Failure-injection primitives for soak scenarios.
#
# Three actions:
#
#   sigkill        --pid-file <path>
#       SIGKILL the process whose PID is in the named file. For
#       scenarios 02 (restart recovery). Operator re-starts the
#       process via systemd / docker compose / direct invocation
#       — this script only does the kill, not the restart, so
#       restart timing is operator-controlled.
#
#   fill-disk      --target-pct <80|90|95> --mount <path> [--sparse-file <path>]
#       Fill the named mount point to the target percent. Uses a
#       sparse loopback file by default (so the test is reversible
#       by simple rm). For scenario 03.
#
#   net-partition  --host <name|ip> --duration <secs> [--allow-iptables]
#       Block egress to the named host for the duration. Reverses
#       cleanly at end-of-duration or on signal. For scenario 04
#       (TSA failover). REQUIRES root + --allow-iptables flag.
#
# Refuses to touch / partitions or critical mount points. Designed
# to be safe to run repeatedly on a dedicated soak host.
#
# Copyright (c) 2026 Aryamind SARL.

set -euo pipefail

ACTION="${1:-}"
shift || true

case "${ACTION}" in
    sigkill)        action_sigkill "$@";;
    fill-disk)      action_fill_disk "$@";;
    net-partition)  action_net_partition "$@";;
    -h|--help|"")
        cat <<EOF
Usage: $0 <action> [options]

Actions:
  sigkill       --pid-file <path>
  fill-disk     --target-pct <N> --mount <path> [--sparse-file <path>]
  net-partition --host <name|ip> --duration <secs> [--allow-iptables]

See scripts/failure-injector.sh source comments for the full
behaviour spec.
EOF
        exit 0
        ;;
    *)
        echo "unknown action: ${ACTION}" >&2
        exit 2
        ;;
esac

# ----------------------------------------------------------------
# action_sigkill
# ----------------------------------------------------------------

action_sigkill() {
    local pid_file=""
    while [[ $# -gt 0 ]]; do
        case "$1" in
            --pid-file) pid_file="$2"; shift 2;;
            *) echo "sigkill: unknown option $1" >&2; exit 2;;
        esac
    done
    [[ -z "${pid_file}" ]] && { echo "sigkill: --pid-file required" >&2; exit 2; }
    [[ -r "${pid_file}" ]] || { echo "sigkill: cannot read ${pid_file}" >&2; exit 2; }

    if [[ "$(id -u)" -eq 0 ]]; then
        echo "sigkill: refuses to run as root; the soak target should run as a non-root user" >&2
        exit 2
    fi

    local pid
    pid="$(cat "${pid_file}")"
    if ! kill -0 "${pid}" 2>/dev/null; then
        echo "sigkill: pid ${pid} (from ${pid_file}) is not alive" >&2
        exit 1
    fi

    echo "$(date -u +%FT%TZ) SIGKILL ${pid}"
    kill -9 "${pid}"
}

# ----------------------------------------------------------------
# action_fill_disk
# ----------------------------------------------------------------

action_fill_disk() {
    local target_pct="" mount="" sparse_file=""
    while [[ $# -gt 0 ]]; do
        case "$1" in
            --target-pct)  target_pct="$2";  shift 2;;
            --mount)       mount="$2";       shift 2;;
            --sparse-file) sparse_file="$2"; shift 2;;
            *) echo "fill-disk: unknown option $1" >&2; exit 2;;
        esac
    done
    [[ -z "${target_pct}" || -z "${mount}" ]] && {
        echo "fill-disk: --target-pct and --mount required" >&2; exit 2; }

    # Safety: refuse to fill /, /boot, /home, /var, /usr.
    case "${mount}" in
        /|/boot|/home|/usr|/var)
            echo "fill-disk: refuses to operate on critical mount '${mount}'" >&2
            exit 2 ;;
    esac
    [[ -d "${mount}" ]] || { echo "fill-disk: ${mount} not a directory" >&2; exit 2; }

    [[ -z "${sparse_file}" ]] && sparse_file="${mount}/.soak-fill.bin"

    local total_kb used_kb avail_kb
    read -r total_kb used_kb avail_kb < <(df -Pk "${mount}" | awk 'NR==2 {print $2, $3, $4}')

    # Bytes needed to push usage to target_pct.
    # target_used_kb = total_kb * target_pct / 100
    local target_used_kb add_kb
    target_used_kb=$(( total_kb * target_pct / 100 ))
    add_kb=$(( target_used_kb - used_kb ))
    if [[ "${add_kb}" -le 0 ]]; then
        echo "fill-disk: ${mount} already at or above ${target_pct}%" >&2
        return 0
    fi

    echo "$(date -u +%FT%TZ) fill-disk ${mount} → ${target_pct}% (writing ${add_kb} KiB to ${sparse_file})"
    # Write ZEROES so this consumes real bytes (sparse files would not
    # actually consume; we want the kernel-visible "used" to move).
    dd if=/dev/zero of="${sparse_file}" bs=1K count="${add_kb}" status=progress conv=notrunc
    sync
    df -h "${mount}"
    echo "remove with: rm ${sparse_file}"
}

# ----------------------------------------------------------------
# action_net_partition
# ----------------------------------------------------------------

action_net_partition() {
    local host="" duration="" allow_iptables=0
    while [[ $# -gt 0 ]]; do
        case "$1" in
            --host)            host="$2";    shift 2;;
            --duration)        duration="$2"; shift 2;;
            --allow-iptables)  allow_iptables=1; shift 1;;
            *) echo "net-partition: unknown option $1" >&2; exit 2;;
        esac
    done
    [[ -z "${host}" || -z "${duration}" ]] && {
        echo "net-partition: --host and --duration required" >&2; exit 2; }

    if [[ "${allow_iptables}" -ne 1 ]]; then
        echo "net-partition: refuses to mutate iptables without --allow-iptables" >&2
        exit 2
    fi
    if [[ "$(id -u)" -ne 0 ]]; then
        echo "net-partition: requires root (iptables)" >&2
        exit 2
    fi

    echo "$(date -u +%FT%TZ) net-partition blocking egress to ${host} for ${duration}s"
    iptables -A OUTPUT -d "${host}" -j REJECT

    cleanup() {
        echo "$(date -u +%FT%TZ) net-partition restoring egress to ${host}"
        iptables -D OUTPUT -d "${host}" -j REJECT 2>/dev/null || true
    }
    trap cleanup EXIT INT TERM

    sleep "${duration}"
}
