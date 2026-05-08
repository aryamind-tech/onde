# Release Notes Template

Use this template for every Onde module release. Even the first `0.1.0` release gets release
notes — it sets the precedent.

Save the filled-in template at `docs/release-notes/<version>.md` in the per-module repo, and
attach it to the GitHub Release. Open-layer modules also publish to Maven Central; the
release notes link from the Maven artifact's `<description>` if practical.

---

# `<Module Name>` `<Version>` — `<YYYY-MM-DD>`

## Highlights

`<1-3 sentences describing the most important things in this release. Lead with what
matters to a customer running the prior version.>`

## Breaking changes

`<List any breaking changes. If none, write "None.">`

For each breaking change:

- **What broke**: name the API, file format, configuration field, or behaviour
- **Why**: short rationale (linked to a SPEC_DECISIONS entry where applicable)
- **Migration**: explicit step-by-step for a customer running the prior version

## New features

- `<Feature>` — `<description>`

## Improvements

- `<Improvement>` — `<description>` (`<metric or measurement, where applicable>`)

## Bug fixes

- `<Issue>` — `<description>` (`<linked issue / PR>`)

## Deprecations

- `<Deprecated API>` — `<replacement and removal timeline per Onde versioning policy>`

## Internal changes

- `<Change>` — `<description>`

(Internal changes don't affect public API but may be visible in metrics, logs, or
behaviour. Listing them helps customers troubleshoot when something looks different after
upgrade.)

## Compatibility

- **Compatible with**: `<other Onde module versions>` (per
  [`VERSIONING.md`](VERSIONING.md) compatibility matrix)
- **Requires**: Java `<version>`, `<other dependency versions>`
- **OWP format version**: `<format version produced and consumed>`

## Upgrading

`<Step-by-step upgrade procedure for a customer running the immediately prior version.
For Stabilizing-tier modules: usually just bump the version and rebuild. For Active-tier:
may require config changes, schema migrations, or operational steps.>`

## Verification

`<For commercial modules: how a customer confirms they're running the new version.
Usually log line on startup, /version endpoint, or `--version` CLI output. For open
modules: Maven coordinate confirms it.>`

## Contributors

`<Names of external contributors, if any. Internal Aryamind contributions don't need
naming individually unless the contributor wants to be acknowledged.>`

---

## Notes for fillers

- Lead the file with **what changed for the customer**, not **what we did**. "Causal
  reordering now resilient under partition rebalance" is better than "refactored
  ReorderBuffer."
- For commercial modules, link to the customer-specific delivery notes for any operational
  steps that aren't suitable for public documentation.
- Be concrete about deprecation timelines — "removed in 0.3.0" is better than "removed in
  a future version."
- The `Highlights` section is the only thing some customers will read. Make it count.
