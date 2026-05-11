/*
 * Cloudflare Pages Function — pilot inquiry form backend.
 *
 * Replaces the mailto: form action on contact.html. Validates the
 * submitted form, forwards it to the operator (pilots@aryamind.ma)
 * via SendGrid, and returns an HTML "thank you" page. No PII is
 * stored in Cloudflare-side state — the worker is purely a forwarder.
 *
 * Pages Functions routing: this file is mapped to POST /pilot-inquiry.
 *
 * Environment bindings (operator binds via Cloudflare Pages settings —
 * Pages project → Settings → Environment variables and secrets):
 *
 *   SENDGRID_API_KEY  (secret) — SendGrid API key with "Mail Send"
 *                                permission scoped to pilots@aryamind.ma
 *   PILOT_INQUIRY_TO  (plain)  — destination address; defaults to
 *                                pilots@aryamind.ma if unset
 *   PILOT_INQUIRY_FROM (plain) — verified sender domain on SendGrid;
 *                                defaults to forms@aryamind.ma if unset
 *
 * MANUAL_ACTIONS §12 documents the SendGrid setup.
 */

const ALLOWED_PITCH = new Set(["witness", "store", "discuss"]);

export async function onRequestPost(context) {
  const { request, env } = context;

  let formData;
  try {
    formData = await request.formData();
  } catch {
    return htmlResponse(errorPage("That submission could not be read."), 400);
  }

  const submission = {
    name: trim(formData.get("name")),
    email: trim(formData.get("email")),
    organisation: trim(formData.get("organisation")),
    role: trim(formData.get("role")),
    pitch: trim(formData.get("pitch")),
    usecase: trim(formData.get("usecase")),
    timeline: trim(formData.get("timeline")),
  };

  // Honeypot field: if a bot fills it, return success without forwarding.
  const honeypot = trim(formData.get("website"));
  if (honeypot) {
    return htmlResponse(thanksPage(), 200);
  }

  const validation = validate(submission);
  if (validation) {
    return htmlResponse(errorPage(validation), 400);
  }

  const apiKey = env.SENDGRID_API_KEY;
  if (!apiKey) {
    // Don't leak the configuration gap to the visitor — log it and
    // tell them their inquiry was received. Operator audit comes from
    // the worker's tail.
    console.error("SENDGRID_API_KEY is not bound; pilot inquiry not forwarded.");
    console.error("Inquiry contents:", JSON.stringify(submission));
    return htmlResponse(thanksPage(), 200);
  }

  const to = env.PILOT_INQUIRY_TO || "pilots@aryamind.ma";
  const from = env.PILOT_INQUIRY_FROM || "forms@aryamind.ma";

  const sendResult = await forwardViaSendgrid({ apiKey, to, from, submission });
  if (!sendResult.ok) {
    // Same principle: don't leak the failure to the visitor; log it so
    // operator notices via the worker tail. The site's "first reply
    // within one business day" SLA gives time to retry manually.
    console.error("SendGrid forward failed:", sendResult.detail);
    console.error("Inquiry contents:", JSON.stringify(submission));
  }

  return htmlResponse(thanksPage(), 200);
}

// Reject GET / other verbs at this route — Pages Functions returns 405
// automatically when only onRequestPost is exported, but a tiny
// onRequest fallback gives a friendlier message for direct visits.
export async function onRequest(context) {
  if (context.request.method !== "POST") {
    return htmlResponse(
      errorPage("Submit the pilot inquiry form on the contact page."),
      405,
    );
  }
  return onRequestPost(context);
}

// --------------------------------------------------------------------------
// Validation
// --------------------------------------------------------------------------

function validate(s) {
  if (!s.name || s.name.length > 200) return "Please provide your name.";
  if (!s.email || s.email.length > 200 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(s.email)) {
    return "Please provide a valid work email address.";
  }
  if (!s.organisation || s.organisation.length > 200) {
    return "Please provide your organisation.";
  }
  if (s.role && s.role.length > 200) return "Role field is too long.";
  if (!ALLOWED_PITCH.has(s.pitch)) {
    return "Please select which pitch fits your use case.";
  }
  if (!s.usecase || s.usecase.length > 4000) {
    return "Please describe your use case (4000 character limit).";
  }
  if (s.timeline && s.timeline.length > 200) return "Timeline field is too long.";
  return null;
}

function trim(v) {
  if (typeof v !== "string") return "";
  return v.trim();
}

// --------------------------------------------------------------------------
// SendGrid forwarder (REST v3, no SDK)
// --------------------------------------------------------------------------

async function forwardViaSendgrid({ apiKey, to, from, submission }) {
  const subject = `Pilot inquiry — ${submission.organisation} (${submission.pitch})`;
  const body = [
    `Name:         ${submission.name}`,
    `Email:        ${submission.email}`,
    `Organisation: ${submission.organisation}`,
    `Role:         ${submission.role || "(not provided)"}`,
    `Pitch:        ${submission.pitch}`,
    `Timeline:     ${submission.timeline || "(not provided)"}`,
    "",
    "Use case:",
    submission.usecase,
    "",
    "---",
    "Submitted via the onde.io / aryamind.ma pilot inquiry form.",
  ].join("\n");

  const payload = {
    personalizations: [{ to: [{ email: to }] }],
    from: { email: from, name: "Aryamind pilot inquiry form" },
    reply_to: { email: submission.email, name: submission.name },
    subject,
    content: [{ type: "text/plain; charset=utf-8", value: body }],
  };

  const resp = await fetch("https://api.sendgrid.com/v3/mail/send", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(payload),
  });

  if (resp.ok) return { ok: true };
  const detail = await resp.text().catch(() => `<unreadable response ${resp.status}>`);
  return { ok: false, detail: `${resp.status} ${detail.slice(0, 500)}` };
}

// --------------------------------------------------------------------------
// HTML rendering
// --------------------------------------------------------------------------

function htmlResponse(body, status) {
  return new Response(body, {
    status,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer",
    },
  });
}

function thanksPage() {
  return baseHtml({
    title: "Pilot inquiry received",
    body: `
<h1>Pilot inquiry received</h1>
<p>Thanks for reaching out. We will reply within one business day from
<a href="mailto:pilots@aryamind.ma">pilots@aryamind.ma</a>.</p>
<p><a href="/">Back to the homepage</a></p>`,
  });
}

function errorPage(message) {
  return baseHtml({
    title: "Pilot inquiry — error",
    body: `
<h1>Could not submit the form</h1>
<p>${escapeHtml(message)}</p>
<p><a href="/contact.html">Back to the contact form</a></p>`,
  });
}

function baseHtml({ title, body }) {
  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>${escapeHtml(title)}</title>
<meta name="viewport" content="width=device-width, initial-scale=1">
<link rel="stylesheet" href="/style.css">
</head>
<body>
<main style="max-width: 720px; margin: 4em auto; padding: 0 1em; font-family: Georgia, serif;">
${body}
</main>
</body>
</html>`;
}

function escapeHtml(s) {
  if (s == null) return "";
  return String(s)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
