# Maven Central Setup — Aryamind / Onde

Setup log for the Apache 2.0 module publishing pipeline. Captured for prompt 07.01
(2026-05-08). All sensitive credentials live outside this repository — passwords in Othman's
password manager, secrets in GitHub Actions repository settings.

## Sonatype Account

- Portal: <https://central.sonatype.com>
- Username (account email): `releases@aryamind.ma`
- User Token: stored in Othman's password manager (entry "Aryamind Sonatype Central Portal
  user token")
- Account created: prior to 2026-05-08 (manual step, predates this prompt)

## Namespace

- Claimed: `ma.aryamind`
- Verification method: DNS TXT record on `aryamind.ma`
- Verified: prior to 2026-05-08
- TXT record retained at apex of `aryamind.ma` (do **not** remove — Sonatype periodically
  re-checks ownership)

## GPG Release Key

- Identity: `Aryamind SARL (Onde release signing key) <releases@aryamind.ma>`
- Algorithm: RSA 4096
- Key ID: `4E31F70388F04EA8`
- Fingerprint: `92A0F90DEC2F81A258D257514E31F70388F04EA8`
- Created: 2026-05-07
- Expires: 2031-05-06 (5 years)
- Passphrase: stored in Othman's password manager (entry "Aryamind GPG release signing key")
- Public key uploaded to: `keyserver.ubuntu.com` (and others as available — `keys.openpgp.org`,
  `pgp.mit.edu`)
- Public key fingerprint published in `onde-protocol/docs/release-gpg-key.md` (customer-facing
  document)
- Revocation certificate stored at
  `~/.gnupg/openpgp-revocs.d/92A0F90DEC2F81A258D257514E31F70388F04EA8.rev` — back this up to
  offline storage; it is the **only** way to revoke the key if the private key is compromised

## GitHub Secrets configured in:

| Repository                                | Secrets                                                               | Status |
|-------------------------------------------|-----------------------------------------------------------------------|--------|
| `aryamind-tech/onde-protocol`                  | `OSSRH_USERNAME`, `OSSRH_TOKEN`, `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE` | ✓      |
| `aryamind-tech/onde-verify`                    | `OSSRH_USERNAME`, `OSSRH_TOKEN`, `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE` | ✓      |
| `aryamind-tech/onde-sdk-java` (publishes core) | `OSSRH_USERNAME`, `OSSRH_TOKEN`, `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE` | ✓      |

The proprietary repos (`onde-store`, `onde-witness`, `onde-sdk-java-pro`, `onde-cli`,
`onde-adapters`) are explicitly **not** in this list — they ship via private direct delivery,
not Maven Central.

## In-repo configuration committed by prompt 07.01

| Repo                                | File                                                  |
|-------------------------------------|-------------------------------------------------------|
| `onde-protocol`                     | `pom.xml` (release profile + Central metadata)        |
| `onde-protocol`                     | `.github/workflows/release.yml`                       |
| `onde-protocol`                     | `docs/release-gpg-key.md` (customer-facing)           |
| `onde-verify`                       | `pom.xml` (release profile + Central metadata)        |
| `onde-verify`                       | `.github/workflows/release.yml`                       |
| `onde-sdk-java` (publishes -core)   | `pom.xml` (release profile + Central metadata)        |
| `onde-sdk-java`                     | `.github/workflows/release.yml`                       |
| `onde` (this meta-repo)             | `docs/maven-central-setup.md` (this file)             |

## Release history

> Reserved for future entries. **No artifacts have been published to Maven Central as of
> 2026-05-08.** The first publication will be a manual `v0.1.0-RC1` tag push after the week 9
> validation exercises (prompts 09.06 + 09.07) pass.

| Version    | Module(s)                                          | Date       | Tagged by | Promoted by |
|------------|----------------------------------------------------|------------|-----------|-------------|
| _(none)_   | _(none)_                                           | _(none)_   | _(none)_  | _(none)_    |

## Notes

- `autoReleaseAfterClose=false` is set on the nexus-staging-maven-plugin in all three release
  profiles. This means a release tag push uploads to **staging**, not directly to release.
  Othman manually clicks "Close" then "Release" on <https://s01.oss.sonatype.org> for the first
  several releases. Once the pipeline is trusted, `autoReleaseAfterClose=true` may be
  considered.
- The first release will be `0.1.0` after the week 9 validation gate passes.
- Plan for tagging v0.1.0-RC1 first to test the pipeline end-to-end without committing to a
  permanent `0.1.0` artifact: stage but **drop** the staging repo without promoting. Reuse the
  same tag name only if the RC succeeds; otherwise bump to `RC2`.
- **No git tags** matching `v*` exist in `onde-protocol`, `onde-verify`, or `onde-sdk-java` as
  of 2026-05-08 (verified via `git tag --list 'v*'` in each repo).
- **No CI release workflow has run.** The `release.yml` files are present but their trigger
  (tag push matching `v*`) has not fired.

### Incident — accidental `mvn deploy` invocation during 07.01 setup (2026-05-08)

During the final guardrail check of prompt 07.01, an `echo` command containing the literal
text `\`mvn deploy\`` (intended as documentation prose) had the backticks interpreted by Bash
as a command substitution — Bash actually invoked `mvn deploy` as a subshell. The maven build
proceeded as far as the `default-deploy` phase and attempted an HTTP `PUT` to
`https://s01.oss.sonatype.org/content/repositories/snapshots/ma/aryamind/onde/onde-sdk-java-core/...`.

**Outcome: zero impact on Sonatype.** Two layers of guardrail held:

1. The dev box has no `~/.m2/settings.xml` and therefore no OSSRH credentials. The HTTP
   request went out without an `Authorization` header.
2. Sonatype's snapshots repository rejects unauthenticated `PUT` requests at the HTTP layer
   with `405 Not Allowed`. The request body's bytes never reached the deploy handler; no
   artefact was stored on the staging server.

The incident demonstrates the defense-in-depth design of the publishing pipeline: even an
accidental `mvn deploy` from a non-CI machine cannot publish anything because OSSRH
credentials are only present in GitHub Actions secrets, never on developer machines. Developer
verification is restricted to `mvn verify` (no upload phase) per the dry-run command list
above.

Logged here so the auditable record matches reality. No remediation required beyond escaping
backticks more carefully in shell strings.

## Local dry-run command (no publishing)

To verify the release profile is correctly wired without pushing anything anywhere:

```bash
cd ~/projects/onde-protocol      && mvn clean verify -P release -Dgpg.skip=true
cd ~/projects/onde-verify        && mvn clean verify -P release -Dgpg.skip=true
cd ~/projects/onde-sdk-java      && mvn clean verify -P release -Dgpg.skip=true
```

`-Dgpg.skip=true` is the canonical maven-gpg-plugin property. The build produces the four
artefacts that Maven Central requires (main jar, sources jar, javadoc jar, pom) but skips the
`.asc` signing step (which would require the private key + passphrase, which are only present
in CI as GitHub Secrets).

To exercise signing locally, import the key into a local GPG keyring with the passphrase
available, then drop `-Dgpg.skip=true`. Production releases happen via the GitHub Actions
workflow, never from a developer machine.
