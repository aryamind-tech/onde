/*
 * Onde telemetry receiver — Cloudflare Worker (MANUAL_ACTIONS §9).
 *
 * Receives opt-in anonymous telemetry snapshots from customer-deployed
 * Witness and Store nodes. Persists them in a Cloudflare D1 (SQLite)
 * table for the operator (Othman) to inspect via the basic-auth /admin
 * route. v0.1.0 has TelemetryReporter wired but NOT scheduled, so this
 * endpoint is dormant until a customer opts in (telemetry.enabled=true
 * in witness.yaml / store.yaml).
 *
 * Endpoints:
 *   POST /v1/witness  ingest a witness snapshot
 *   POST /v1/store    ingest a store snapshot
 *   GET  /admin       basic-auth-gated HTML dashboard
 *   GET  /healthz     200 OK liveness probe (no auth)
 *
 * Payload shape (mirror of TelemetrySnapshot.toJson() in onde-witness /
 * onde-store):
 *   {
 *     "instance_id":         "<UUIDv4>",
 *     "version":             "0.1.0-kafka",
 *     "topic_count":         5,
 *     "event_volume_bucket": "1e6-1e7",
 *     "error_count":         0
 *   }
 *
 * Headers logged for debugging only (never re-shared):
 *   CF-Connecting-IP, CF-Ray
 *
 * Copyright (c) 2026 Aryamind SARL. All rights reserved.
 */

const MAX_BODY_BYTES = 4 * 1024;
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const VERSION_RE = /^[A-Za-z0-9._+-]{1,64}$/;
const BUCKET_RE = /^(0|0-1e3|1e3-1e4|1e4-1e5|1e5-1e6|1e6-1e7|1e7-1e8|1e8-1e9|1e9\+)$/;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/healthz") {
      return text("ok", 200);
    }
    if (request.method === "POST" && url.pathname === "/v1/witness") {
      return ingest(request, env, "witness");
    }
    if (request.method === "POST" && url.pathname === "/v1/store") {
      return ingest(request, env, "store");
    }
    if (request.method === "GET" && url.pathname === "/admin") {
      return adminDashboard(request, env);
    }
    return text("not found", 404);
  },
};

// --------------------------------------------------------------------------
// Ingest path
// --------------------------------------------------------------------------

async function ingest(request, env, side) {
  const contentType = request.headers.get("Content-Type") || "";
  if (!contentType.includes("application/json")) {
    return text("Content-Type must be application/json", 415);
  }

  // Defensive body-size cap to keep the worker cheap.
  const raw = await request.text();
  if (raw.length > MAX_BODY_BYTES) {
    return text("payload too large", 413);
  }

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return text("invalid JSON", 400);
  }

  const validation = validate(body);
  if (validation) {
    return text(`validation error: ${validation}`, 400);
  }

  try {
    await env.DB.prepare(
      `INSERT INTO telemetry_snapshots
         (received_at, side, instance_id, version, topic_count,
          event_volume_bucket, error_count, source_ip, request_id)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    )
      .bind(
        new Date().toISOString(),
        side,
        body.instance_id,
        body.version,
        Math.floor(body.topic_count),
        body.event_volume_bucket,
        Math.floor(body.error_count),
        request.headers.get("CF-Connecting-IP"),
        request.headers.get("CF-Ray"),
      )
      .run();
  } catch (err) {
    // The worker is best-effort. Log and 500 so the customer node's
    // TelemetryReporter records a non-2xx and moves on (it never retries).
    console.error("D1 insert failed:", err && err.message);
    return text("storage error", 500);
  }

  return new Response(null, { status: 204 });
}

function validate(body) {
  if (!body || typeof body !== "object") return "body must be a JSON object";
  if (typeof body.instance_id !== "string" || !UUID_RE.test(body.instance_id)) {
    return "instance_id must be a UUIDv4 string";
  }
  if (typeof body.version !== "string" || !VERSION_RE.test(body.version)) {
    return "version must be a short identifier string";
  }
  if (
    typeof body.topic_count !== "number" ||
    !Number.isFinite(body.topic_count) ||
    body.topic_count < 0 ||
    body.topic_count > 1e6
  ) {
    return "topic_count must be a non-negative number <= 1e6";
  }
  if (
    typeof body.event_volume_bucket !== "string" ||
    !BUCKET_RE.test(body.event_volume_bucket)
  ) {
    return "event_volume_bucket must be one of the canonical bucket labels";
  }
  if (
    typeof body.error_count !== "number" ||
    !Number.isFinite(body.error_count) ||
    body.error_count < 0
  ) {
    return "error_count must be a non-negative number";
  }
  return null;
}

// --------------------------------------------------------------------------
// Admin dashboard
// --------------------------------------------------------------------------

async function adminDashboard(request, env) {
  if (!checkBasicAuth(request, env)) {
    return new Response("Auth required", {
      status: 401,
      headers: { "WWW-Authenticate": 'Basic realm="onde-telemetry-admin"' },
    });
  }

  const witness = await env.DB.prepare(
    `SELECT received_at, instance_id, version, topic_count,
            event_volume_bucket, error_count
       FROM telemetry_snapshots WHERE side = ?
       ORDER BY received_at DESC LIMIT 100`,
  )
    .bind("witness")
    .all();

  const store = await env.DB.prepare(
    `SELECT received_at, instance_id, version, topic_count,
            event_volume_bucket, error_count
       FROM telemetry_snapshots WHERE side = ?
       ORDER BY received_at DESC LIMIT 100`,
  )
    .bind("store")
    .all();

  const html = renderHtml(witness.results || [], store.results || []);
  return new Response(html, {
    status: 200,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer",
    },
  });
}

function checkBasicAuth(request, env) {
  const header = request.headers.get("Authorization");
  if (!header || !header.startsWith("Basic ")) return false;
  let decoded;
  try {
    decoded = atob(header.slice(6));
  } catch {
    return false;
  }
  const expected = `admin:${env.ADMIN_PASSWORD || ""}`;
  if (decoded.length !== expected.length) return false;
  // Constant-time compare.
  let diff = 0;
  for (let i = 0; i < decoded.length; i++) {
    diff |= decoded.charCodeAt(i) ^ expected.charCodeAt(i);
  }
  return diff === 0;
}

function renderHtml(witnessRows, storeRows) {
  const renderRows = (rows) =>
    rows.length === 0
      ? '<tr><td colspan="6"><em>no snapshots</em></td></tr>'
      : rows
          .map(
            (r) => `<tr>
            <td>${escapeHtml(r.received_at)}</td>
            <td class="mono">${escapeHtml(r.instance_id)}</td>
            <td>${escapeHtml(r.version)}</td>
            <td class="num">${r.topic_count}</td>
            <td>${escapeHtml(r.event_volume_bucket)}</td>
            <td class="num">${r.error_count}</td>
          </tr>`,
          )
          .join("\n");

  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>Onde telemetry admin</title>
<style>
  body { font: 14px/1.4 Georgia, serif; max-width: 1100px; margin: 2em auto; padding: 0 1em; }
  h1, h2 { font-weight: normal; }
  table { width: 100%; border-collapse: collapse; font-size: 13px; margin-bottom: 2em; }
  th, td { text-align: left; padding: 6px 10px; border-bottom: 1px solid #ddd; }
  th { background: #f5f5f5; font-weight: bold; }
  .mono { font-family: Menlo, Consolas, monospace; font-size: 12px; }
  .num { text-align: right; }
  .meta { color: #666; font-size: 12px; }
</style>
</head>
<body>
  <h1>Onde telemetry admin</h1>
  <p class="meta">Last 100 snapshots per side. Snapshots are opt-in (customer config). Server time: ${new Date().toISOString()}.</p>

  <h2>Witness (${witnessRows.length})</h2>
  <table>
    <thead><tr><th>received_at</th><th>instance_id</th><th>version</th><th>topics</th><th>bucket</th><th>errors</th></tr></thead>
    <tbody>${renderRows(witnessRows)}</tbody>
  </table>

  <h2>Store (${storeRows.length})</h2>
  <table>
    <thead><tr><th>received_at</th><th>instance_id</th><th>version</th><th>topics</th><th>bucket</th><th>errors</th></tr></thead>
    <tbody>${renderRows(storeRows)}</tbody>
  </table>
</body>
</html>`;
}

function escapeHtml(s) {
  if (s === null || s === undefined) return "";
  return String(s)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function text(msg, status) {
  return new Response(msg + "\n", {
    status,
    headers: { "Content-Type": "text/plain; charset=utf-8" },
  });
}
