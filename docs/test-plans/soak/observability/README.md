# Soak observability stack

Local-host Prometheus + Grafana + node_exporter, brought up via
`docker compose`. Scrapes the Onde process's `/metrics` endpoint plus
the host's `node_exporter` for OS-level metrics (file descriptors,
disk, memory, load).

## Bring up

```bash
cd onde/docs/test-plans/soak/observability
docker compose up -d
```

Grafana → http://127.0.0.1:3000 (default login: `admin` / `admin`,
change immediately on first login).
Prometheus → http://127.0.0.1:9090

## Targets scraped

| Target | Endpoint | What |
|---|---|---|
| Onde process | `host.docker.internal:9090/metrics` | JVM heap, GC, FDs, Onde-domain counters (anchor count, segment count, error count) |
| node_exporter (host) | `host.docker.internal:9100/metrics` | OS FDs, disk, mem, network, load avg |

`host.docker.internal` works out-of-the-box on Docker Desktop + Rancher
Desktop. On native Linux without it, set
`extra_hosts: ["host.docker.internal:host-gateway"]` (already wired
in `docker-compose.yml`).

## node_exporter on host

The compose stack does NOT include node_exporter inside the compose
network — it must run on the host directly so its `/proc` and `/sys`
views are the host's, not the container's. Install + start:

```bash
# Debian / Ubuntu
sudo apt install prometheus-node-exporter
sudo systemctl enable --now prometheus-node-exporter
# or, manual:
wget https://github.com/prometheus/node_exporter/releases/download/v1.8.2/node_exporter-1.8.2.linux-amd64.tar.gz
tar xzf node_exporter-1.8.2.linux-amd64.tar.gz
./node_exporter-1.8.2.linux-amd64/node_exporter &
```

Confirm: `curl http://127.0.0.1:9100/metrics | head` returns
`# HELP go_gc_duration_seconds ...`.

## Dashboards

One provisioned dashboard ships:

- **Soak Overview** — JVM heap + GC, FDs, disk used, throughput,
  latency percentiles, Onde segment count + rotation timing, TSA
  anchor count, error count over time. Designed to be the single
  panel-view the operator watches during a soak run.

Customise + commit additional dashboards in `grafana/dashboards/`
and they'll be auto-provisioned on the next `docker compose up`.

## Tear down

```bash
docker compose down            # keep volumes (Grafana state retained)
docker compose down -v         # nuke volumes too
```
