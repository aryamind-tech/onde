# Onde Versioning Policy

This document is the source of truth for how Onde modules version, what counts as a breaking
change, and what customers can commit to. Authored 2026-05-08; subject to revision before
the first `1.0.0` release.

## Scheme

Onde follows [Semantic Versioning 2.0](https://semver.org):

- **MAJOR** — incompatible API changes
- **MINOR** — new functionality, backward-compatible
- **PATCH** — backward-compatible bug fixes

Example: `0.2.1` means major 0, minor 2, patch 1.

## Pre-1.0 caveat

Every Onde module is currently in pre-1.0 (`0.x.y`). Per semver, the `0.x` range allows
breaking changes between minor versions (`0.1.x → 0.2.x` is permitted to break compatibility).

In practice, Onde minimises breaking changes even in pre-1.0. When they happen, they are
flagged in release notes and (where possible) preceded by deprecation in a prior minor
version. Customers running production pilots get advance written notice via direct delivery
channels before any breaking change ships.

The `1.0.0` release commits to:

- **Public API stability** — no breaking changes within a major version
- **Long-term support window** — the precise commitment is decided closer to the date and
  documented per-module before `1.0.0` ships
- **Minimum 6 months notice** before any major version bump

## Module versioning

Modules version independently. Different modules ship at different cadences depending on
maturity.

| Module                  | Tier                | Current version    | Stability     | Versioning track |
|-------------------------|---------------------|--------------------|---------------|------------------|
| `onde-protocol`         | Apache 2.0 / open   | `0.1.0-SNAPSHOT`   | Stabilizing   | Slow cadence — every change ripples through verifiers in any language. |
| `onde-verify`           | Apache 2.0 / open   | `0.1.0-SNAPSHOT`   | Stabilizing   | High stability priority. Verifiers must read every prior `.owp` file format the protocol has produced. |
| `onde-verify-wasm`      | Apache 2.0 / open   | `0.1.0-SNAPSHOT`   | Stabilizing   | Mirrors `onde-verify`. |
| `onde-sdk-java-core`    | Apache 2.0 / open   | `0.1.0-SNAPSHOT`   | Stabilizing   | Tracks `onde-protocol` releases. |
| `onde-witness`          | Proprietary / commercial | `0.1.0-SNAPSHOT` | Active     | Active development; minor versions ship as customer engagements drive features. |
| `onde-store`            | Proprietary / commercial | `0.1.0-SNAPSHOT` | Active     | Same. |
| `onde-sdk-java-pro`     | Proprietary / commercial | `0.1.0-SNAPSHOT` | Experimental | Placeholder at MVP; advanced features ship customer-driven. |
| `onde-cli` (operator)   | Proprietary / commercial | `0.1.0-SNAPSHOT` | Active     | Tracks Witness / Store releases. |
| `onde-adapters/*`       | Proprietary / commercial | `0.1.0-SNAPSHOT` | Active (Kafka) / Experimental (others) | Per-adapter cadence. |
| `onde-connect`          | Proprietary / commercial | `0.1.0-SNAPSHOT` | Experimental | Post-MVP roadmap; placeholder repo today. |
| `onde-contracts`        | Proprietary / commercial | `0.1.0-SNAPSHOT` | Experimental | Post-MVP roadmap; placeholder repo today. |

### Stability tiers

- **Stabilizing** — public API surface is committed; minor changes are additive. Acceptable to
  depend on for production. Breaking changes only happen at major version boundaries; minor
  versions ship at most quarterly.
- **Active** — public API is stable but configuration and operational surface evolves with
  customer feedback. Acceptable to depend on for production with the customer-pilot
  engagement model. Minor versions ship monthly.
- **Experimental** — changes possible without notice until graduation to "active." Not
  intended for production deployment except as part of a paid pilot with explicit risk
  acknowledgement.

## What constitutes a breaking change

### MAJOR (breaking)

- Removing a public API
- Renaming a public method, class, or field
- Changing a public method's signature in an incompatible way
- Changing the `.owp` file format such that prior verifiers cannot read new files
- Changing wire protocol semantics
- Removing a configuration option without a migration path
- Changing default behaviour in a way that affects existing deployments

### MINOR (additive)

- Adding new public APIs
- Adding new configuration options with safe defaults
- Adding new metric or log fields
- Adding new event types or schema versions (with backward-compatible reads)
- Performance improvements that don't change documented behaviour

### PATCH (fixes)

- Bug fixes that don't change documented behaviour
- Security patches (may be released out-of-band)
- Documentation updates
- Dependency updates that don't affect public API or transitive surface

## OWP format versioning

The `.owp` file format follows its own versioning per
[`OWP_SPECIFICATION.md`](https://github.com/aryamind-tech/onde-verify/blob/main/OWP_SPECIFICATION.md):

- **Format major** (currently `1`) — breaks reading older `.owp` files. A bump requires
  every verifier (Java, WASM, Python, etc.) to upgrade in lockstep.
- **Format minor** — additive fields; older verifiers ignore unknown fields per the
  forward-compatibility rules in the spec.

A new format major requires a verifier upgrade to read new files. A new format minor does
not. Module versioning and OWP format versioning are decoupled — a module's `2.x` release can
still produce format `1.x` files, and vice versa, as long as the spec allows it.

## Deprecation policy

When deprecating a public API:

1. Mark with `@Deprecated(forRemoval = true, since = "<minor-version>")`
2. Document the replacement in javadoc / rustdoc
3. Document in the release notes for the version that introduces the deprecation
4. Maintain the deprecated API for at least one minor version (Stabilizing-tier modules) or
   one minor cycle (~1 month, Active-tier modules)
5. Remove only at the next major version boundary (Stabilizing tier) or the next minor
   version (Active / Experimental tiers)

Example timeline for a Stabilizing-tier module:

- `0.5.0` — introduce new API, mark old as `@Deprecated(forRemoval = true)`
- `0.5.0` – `0.9.x` — both APIs work; deprecation warnings emitted from the old API
- `1.0.0` — deprecated API removed

Pre-1.0 (current state), the deprecation timeline is shorter — minimum one minor release for
Stabilizing modules, may be removed in the very next minor for Active modules. Customer
pilots get explicit written notice on a per-customer basis when a removal is planned.

## Release cadence

| Tier          | Patch       | Minor       | Major       |
|---------------|-------------|-------------|-------------|
| Stabilizing   | as needed   | quarterly   | annually    |
| Active        | as needed   | monthly     | annually    |
| Experimental  | as needed   | as needed   | as needed   |

Patches release as needed for security and critical bug fixes. The "as needed" policy means
no fixed schedule but a commitment to ship within a few business days for Severity 1 issues
on Active-tier modules used by paying customers.

## Long-term support

**Pre-1.0** (current state): no formal LTS commitment. The latest minor of each module is
the supported version. Customer-specific arrangements may be made via the commercial
license agreement.

**Post-1.0**: LTS commitment to be decided per-module before `1.0.0` ships. Likely 12-18
month support window per major version for Stabilizing-tier modules; shorter for Active-tier.

## How to know what version to use

- Always use the latest patch within your chosen minor version (security + bug fixes are
  free; no API risk)
- For **new** deployments: use the latest stable minor of each module
- For **upgrades**: read release notes for the target version, paying particular attention
  to the "Breaking changes," "Deprecations," and "Upgrading" sections
- For commercial modules: your delivery notes from Aryamind name the supported combination

## Compatibility matrix

For `0.1.x`, all Onde modules at `0.1.x` are **mutually compatible**. There is no version
skew between modules within the same minor.

This matrix will gain rows as versions diverge. The maintenance discipline:

- When a new minor of any module ships, document its compatible-with set
- When a breaking change lands in a Stabilizing-tier module, every dependent module gets a
  bump as well, and the matrix is updated to show the new pinned set

| Module set at version    | Compatible with |
|--------------------------|-----------------|
| All Onde modules at `0.1.x` | each other (0.1.x) |

## Communication channels

Customers find version information at the following authoritative sources:

- **GitHub Releases page** — definitive for the open layer (per repo, e.g.
  `https://github.com/aryamind-tech/onde-verify/releases`)
- **Maven Central** — per-artifact version history for `ma.aryamind.onde:*`
- **Customer-specific delivery notes** — for commercial modules. Version history for
  Witness, Store, sdk-java-pro, the operator CLI, and adapters is communicated directly to
  paying customers; per [`STRATEGY_DECISIONS.md`](../STRATEGY_DECISIONS.md), commercial
  modules are not on Docker Hub or any public container registry.
- **`aryamind.ma/onde/changelog`** — aggregated changelog for the open layer (publishes
  with the marketing site post-launch). Until then, GitHub Releases is canonical.

## See also

- [`docs/RELEASE_NOTES_TEMPLATE.md`](RELEASE_NOTES_TEMPLATE.md) — template applied to every
  release
- [`STRATEGY_DECISIONS.md`](../STRATEGY_DECISIONS.md) — phased launch sequence (Phase 1 open
  layer first, Phase 2 commercial layer ~3 weeks later) — informs which versions ship in
  which order
