# Onde telemetry receiver

Operator-side Cloudflare Worker that receives the opt-in anonymous
telemetry snapshots emitted by customer-deployed Witness and Store
nodes. Persists snapshots in a Cloudflare D1 (SQLite-on-edge) table
behind a basic-auth-gated `/admin` HTML dashboard.

This is **operator infrastructure**, not customer-facing. v0.1.0 ships
with `TelemetryReporter` wired but NOT scheduled — the endpoint is
dormant until a customer flips `telemetry.enabled: true` in their
`witness.yaml` / `store.yaml`.

## Architecture

```
┌────────────────────┐  HTTPS POST  ┌──────────────────────────┐
│ customer Witness/  │ ───────────► │ Cloudflare Worker        │
│ Store TelemetryRep │              │  POST /v1/witness        │
└────────────────────┘              │  POST /v1/store          │
                                    │  GET  /admin (basic auth)│
                                    └──────────────┬───────────┘
                                                   ▼
                                    ┌──────────────────────────┐
                                    │ Cloudflare D1 (SQLite)   │
                                    │  telemetry_snapshots     │
                                    └──────────────────────────┘
```

## Endpoints

| Method | Path           | Auth        | Purpose                                |
|--------|----------------|-------------|----------------------------------------|
| POST   | `/v1/witness`  | none        | ingest one Witness snapshot            |
| POST   | `/v1/store`    | none        | ingest one Store snapshot              |
| GET    | `/healthz`     | none        | 200 OK liveness probe                  |
| GET    | `/admin`       | basic auth  | last-100-snapshot HTML dashboard       |

Ingest endpoints are open (no auth). Snapshots are not sensitive —
no payload data, no topic names, just a UUIDv4 instance id + version
+ counts + a log-bucket label. The receiver validates the shape
strictly; malformed bodies get a 400 and are not stored.

Admin dashboard requires HTTP Basic auth (`admin` / `<ADMIN_PASSWORD>`).

## Payload shape

Mirror of `TelemetrySnapshot.toJson()` in `onde-witness` / `onde-store`:

```json
{
  "instance_id":         "9a8b7c6d-1234-4abc-def0-1234567890ab",
  "version":             "0.1.0-kafka",
  "topic_count":         5,
  "event_volume_bucket": "1e6-1e7",
  "error_count":         0
}
```

`event_volume_bucket` must be one of: `0`, `0-1e3`, `1e3-1e4`,
`1e4-1e5`, `1e5-1e6`, `1e6-1e7`, `1e7-1e8`, `1e8-1e9`, `1e9+`.

## One-time deployment (operator-only)

Prereqs: Cloudflare account, `wrangler` CLI installed
(`npm install -g wrangler` — version 3.x or later).

```bash
cd onde/tools/telemetry-receiver

# 1. Authenticate wrangler with your Cloudflare account.
wrangler login

# 2. Create the D1 database. Capture the printed database_id and paste
#    it into wrangler.toml where the placeholder lives.
wrangler d1 create onde-telemetry

# 3. Apply the schema.
wrangler d1 execute onde-telemetry --file=schema.sql

# 4. Generate an admin password and bind it as a worker secret.
ADMIN_PW="$(openssl rand -base64 32)"
echo "$ADMIN_PW" | wrangler secret put ADMIN_PASSWORD
# Save ADMIN_PW in 1Password ("Aryamind telemetry admin" item).
unset ADMIN_PW

# 5. Deploy the worker.
wrangler deploy

# 6. Map the custom domain. In the Cloudflare dashboard:
#      Workers & Pages → onde-telemetry-receiver → Settings →
#      Triggers → Custom Domains → Add Custom Domain
#      → telemetry.aryamind.ma
#    (or whatever apex domain is provisioned).
#    Or uncomment the `routes` block in wrangler.toml and re-deploy.

# 7. Smoke-test from the operator workstation:
curl -fsS -X POST https://telemetry.aryamind.ma/v1/witness \
    -H "Content-Type: application/json" \
    -d '{"instance_id":"00000000-0000-4000-8000-000000000000","version":"0.0.0-test","topic_count":0,"event_volume_bucket":"0","error_count":0}'
# expect: 204 No Content

# 8. Verify the admin dashboard.
curl -fsS https://telemetry.aryamind.ma/admin -u admin:"$(echo $ADMIN_PW)"
# expect: HTML page with the test row visible

# 9. Delete the test row (optional — keeps the dashboard clean):
wrangler d1 execute onde-telemetry --command \
    "DELETE FROM telemetry_snapshots WHERE instance_id = '00000000-0000-4000-8000-000000000000';"
```

## Local development

```bash
wrangler dev                      # serves on http://localhost:8787
wrangler d1 execute onde-telemetry --local --file=schema.sql
```

## Updating the worker

```bash
wrangler deploy                   # picks up src/worker.js changes
wrangler d1 execute onde-telemetry --file=schema.sql  # if schema changed
```

## Schema migrations

Future schema changes: write a numbered migration SQL file
(`migrations/0001-add-column.sql`) and apply via
`wrangler d1 execute onde-telemetry --file=migrations/0001-add-column.sql`.

## Cost

Cloudflare Workers free tier: 100k requests/day. D1 free tier: 5M reads,
100k writes per day, 5GB storage. At v0.1.0 pilot scale (single-digit
customers, hourly heartbeats not yet scheduled) the receiver runs
well inside free tier indefinitely.
