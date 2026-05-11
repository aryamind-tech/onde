# Soak orchestration

Operator-runnable shell + Python scripts that drive the soak
scenarios.

## Files

| File | Role |
|---|---|
| `driver.sh` | Top-level entry. Sets up environment, spawns load gen, polls metrics, captures end-of-run summary. |
| `load-generator.py` | Configurable-rate event generator. Targets Kafka (Witness path) OR Store HTTP API. |
| `failure-injector.sh` | SIGKILL / disk-fill / network-partition primitives. Called from scenario scripts and from `driver.sh --inject ...`. |

## Prerequisites

- Linux host (failure-injector relies on `kill -9`, `dd`, `iptables`)
- Python 3.11+
- `kafka-python` (load gen for Witness path):
  `pip install kafka-python` — install in a venv to keep host clean
- `requests` (load gen for Store HTTP path)
- `curl`, `jq` (driver polling)
- Optional: `pv` for rate-limited disk fill

## Usage

```bash
# Show all options
./driver.sh --help

# Run scenario 01 (baseline 24h) against a local Witness
./driver.sh --scenario baseline-24h --target witness \
    --rate 1000 --payload-bytes 1024 --duration 86400

# Run scenario 02 (restart recovery)
./driver.sh --scenario restart-recovery-128mib --target witness \
    --rate 1000 --segment-size-mib 128 --restart-iterations 10
```

## Output

Each run writes to `/tmp/soak-<scenario>-<timestamp>.yml` with:

- t=0 snapshot (host state + Onde metrics)
- Periodic samples (1/min by default; tunable via `--sample-interval`)
- End-of-run summary (min/p50/p99/max per metric)
- Acceptance verdict per scenario's success criteria

Operator commits the final file under `../expected-metrics/` (after
manual review).

## Safety notes

- `failure-injector.sh sigkill` only kills processes matching the
  configured PID file. Refuses to run as root (operator's recovery
  path should not require root for SIGKILL — Onde's PID file is
  user-owned).
- `failure-injector.sh fill-disk` uses a sparse loopback file by
  default and limits itself to a configured mount point. Does NOT
  fill the host `/` partition.
- `failure-injector.sh net-partition` uses `iptables` and REQUIRES
  root. Refuses to run unless `--allow-iptables` is explicitly
  passed.
