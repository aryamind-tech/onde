# Site assets — placeholder

This directory holds static assets referenced from the marketing site
(logos, favicons, architecture diagram exports, founder photo, social
preview images).

Asset creation is **deferred** &mdash; the prompt notes SVG creation is out
of scope for the code-only execution and is part of the operator manual
work. The site pages reference assets here by path so that dropping
real files in later "just works" without changing markup.

## Expected files (to be provided by operator)

| Path | Purpose | Referenced from |
| --- | --- | --- |
| `onde-wordmark-light.svg` | Wordmark, light backgrounds | `press.html` |
| `onde-wordmark-dark.svg` | Wordmark, dark backgrounds | `press.html` |
| `onde-square-light.png` | Square logo, light, social preview | `press.html` |
| `onde-square-dark.png` | Square logo, dark | `press.html` |
| `favicon.ico` | Browser tab favicon | (add `<link rel="icon">` to all pages once present) |
| `og-preview.png` | Open Graph social preview (1200x630) | (add `<meta property="og:image">` once present) |
| `founder-othman.jpg` | Founder photo for press kit | `press.html` |
| `architecture-witness.svg` | Witness architecture diagram | (optional embed on `witness.html`) |
| `architecture-store.svg` | Store architecture diagram | (optional embed on `store.html`) |

## Visual discipline

When the assets are produced, follow the same evidence-grade discipline
as the rest of the site (per 09.17 / D53.3):

- Serif type (Georgia or Times New Roman) for any text in the logo.
- Conservative palette &mdash; black on white, with at most one accent
  colour matching the existing CSS (`#1a73e8` for links is the only
  colour used elsewhere; the verification verdict colours `#1e7c34` /
  `#c5221f` / `#9d6402` are reserved for verifier output).
- No decorative gradients, no drop shadows, no rounded corners on the
  logo bounding shape.
- The wordmark is the literal text "Onde". A square mark may use a
  single geometric primitive (e.g., a chain link) but should be
  immediately readable as a chain-of-custody motif, not an abstract
  brand mark.

The marketing pages will continue to render legibly without these
assets &mdash; the discipline is to ship the site without waiting on
graphic design, and to enrich it as assets become available.
