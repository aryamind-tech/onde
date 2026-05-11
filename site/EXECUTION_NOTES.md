# Marketing site — execution notes (10.01, code-only run)

This document records what was produced under prompt 10.01 in the
code-only execution, what is intentionally deferred, and what the
operator must do manually before the site is live.

## What was produced

### Phase 1 pages (4)
- `index.html` — home with hero, anchor question, demo embed, dual-pitch
  funnel, time-anchoring section, open-layer CTA
- `verify.html` — open verification layer marketing, three verifiers,
  Maven coordinates, verifier-roles statement (post-audit-cycle overlay)
- `about.html` — Aryamind SARL, founder bio, GPG key, public artifacts
- `contact.html` — direct channels, pilot inquiry form, response SLA

### Phase 2 pages (4)
- `witness.html` — Witness wedge, €15-30K pilot, architecture, use cases
- `store.html` — Store wedge, €50-100K initial, ordering/lineage/aggregation
- `docs.html` — documentation index (open layer + commercial high-level +
  gated portal pointer)
- `press.html` — press kit (one-liner, 300-word description, founder bio,
  logo placeholders, boilerplate language including phrasings to avoid)

### Shared
- `style.css` — evidence-grade aesthetic (Georgia serif, conservative
  palette, no decorative gradients/shadows/rounded corners) — matches
  the verify.aryamind.ma WASM demo page styling from 09.17 / D53.3
- `script.js` — minimal JS: lazy iframe load, pilot form validation
- `assets/README.md` — placeholder for logos, favicon, OG image, founder
  photo, architecture diagrams (SVG creation deferred per prompt)

### Blog drafts
- `blog/phase-1-launch.md` — 838 words, in target range 600–1000
- `blog/phase-2-launch.md` — 1493 words, in target range 1000–1500
- `blog/demo-video-script.md` — 2:30 script + storyboard, 6 beats,
  recording checklist for operator

## Critical execution rules followed

- [x] No `git push` performed (operator manual)
- [x] No tags created
- [x] No domain registration, no DNS, no actual publish — operator manual
- [x] No LinkedIn, Hacker News, Lobste.rs, or Reddit submissions —
      operator manual
- [x] No demo video recorded — script + storyboard only, recording
      deferred to operator
- [x] Post-audit-cycle overlays applied:
  - Anti-fraud anchor question on hero (`index.html`)
  - Dual-pitch funnel on home (Witness + Store cards side by side)
  - Verifier-roles statement on `verify.html` callout
  - Time-anchoring as a marketing surface on `index.html` and in blog
    posts (real differentiator, not buried)
  - F-15-PARTIAL not mentioned anywhere (correct scope per overlay)
  - F-7 not mentioned anywhere (operational detail, not marketing)
  - Phase 1 vs Phase 2 site structure preserved (Witness/Store pages
    only ship in Phase 2; Phase 1 home would not link to them)

## What the operator must do before the site is live

### Domain and DNS (out of scope for code-only run)
- Acquire `onde.io` (or use `aryamind.ma/onde` as fallback per
  STRATEGY_DECISIONS.md until the domain lands)
- Configure DNS: A/AAAA for `onde.io`, CNAME for `verify.onde.io` →
  `verify.aryamind.ma` (or migrate the WASM demo)
- TLS certificate (Cloudflare, Let's Encrypt — operator preference)

### Static hosting (out of scope for code-only run)
- Deploy `/site` to Cloudflare Pages, Netlify, GitHub Pages, or
  equivalent
- The site is fully static — no server, no database, no SSR
- Set CSP, X-Content-Type-Options, Referrer-Policy headers via the
  static host's edge config (mirror the headers used on
  verify.aryamind.ma per 07.03)

### Pilot inquiry form backend (REQUIRED before launch)
**The form currently has `action="mailto:pilots@onde.io"` as a
fallback so the form works end-to-end during local testing.** This
is unsuitable for production because it depends on the visitor
having a configured mail client and exposes the form data over
`mailto:` (no validation, easy to spoof, no audit trail).

The operator must wire one of the following before launch:
1. **Cloudflare Pages Functions** (recommended if hosting on CF) —
   small Worker that validates payload, rate-limits per IP, and
   forwards to `pilots@onde.io` via a transactional mail provider
   (Postmark, SES, etc.).
2. **Formspree, Basin, or equivalent** — hosted form endpoint.
   Acceptable for v1 if the privacy policy is set up correctly
   (no third-party tracking).
3. **Custom inbound mail handler** — small service hosted alongside
   the site that accepts POST, validates, logs, and forwards.

Whichever path is chosen, replace the `action` attribute in
`contact.html` with the new endpoint and remove `enctype="text/plain"`
(it was set for the `mailto:` fallback).

The operator should also:
- Set up `pilots@onde.io`, `security@onde.io`, `press@onde.io`,
  `hello@onde.io` mailboxes (or aliases to a single inbox).
- Set up a daily monitoring routine for `pilots@onde.io` (24-hour
  response SLA per the contact-page promise).
- Add a honeypot field to the form HTML (hidden field that should
  remain empty; reject submissions where it's filled) — anti-spam.

### Demo video (deferred to operator)
The script + storyboard at `blog/demo-video-script.md` is ready.
Operator records per the checklist in that file, hosts at
`assets/onde-demo.mp4` (or equivalent), and embeds on `index.html`
in place of the current iframe (or alongside it — the iframe is the
interactive demo, the video is the explanatory walkthrough).

### Logo and image assets (deferred to operator)
Per prompt: SVG creation is operator manual. The wordmark on the
header is plain text "Onde" set in the site's serif font, which is
acceptable for v1 launch. When logo SVGs are produced:
- Drop into `/site/assets/` with the filenames listed in
  `assets/README.md`.
- Add `<link rel="icon" href="./assets/favicon.ico">` to all pages.
- Add `<meta property="og:image" content="./assets/og-preview.png">`
  to `index.html`.

### Distribution (operator manual)
The blog posts at `blog/phase-1-launch.md` and `blog/phase-2-launch.md`
are drafts. The operator decides:
- Phase 1 post: publish to onde.io blog, then submit Show HN, then
  post to Othman's LinkedIn (Moroccan + French network).
- Phase 2 post: publish to onde.io blog, post to LinkedIn (English
  + French version), Lobste.rs (technical post). HN may be unnecessary
  for Phase 2 if Phase 1 already used the HN attention budget.
- Do NOT submit to crypto/blockchain forums (wrong audience).
- Do NOT submit to generic developer aggregators with non-
  infrastructure audience.

### Negative-space launch-day check
Per the prompt acceptance criteria:
- [ ] No public Docker Hub repositories exist for any module —
      operator verifies the negative as a launch-day check.
- [ ] No mention of Docker Hub, public container registries, or
      `docker pull` commands appears anywhere on the marketing site
      (verified during this code-only run; operator re-verifies if
      any copy changes are made before launch).

## Repos and commit

- Repo: `/home/othman/projects/onde` (PRIMARY meta-repo)
- Local commit only; no push, no tags.
- Commit SHA recorded in the task report after `git commit` lands.

## Aesthetic reference

The site CSS is a deliberate match to the verify.aryamind.ma demo
page styling produced under 09.17 / D53.3. If a future change to
the demo page CSS is made, the marketing site CSS should be updated
to keep the two surfaces consistent. The shared discipline is:
serif body (Georgia), conservative palette, no decorative gradients
/ shadows / rounded corners, spec-document feel.
