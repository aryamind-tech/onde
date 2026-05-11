# License key delivery and binary verification (shared)

This document covers the procedure both pilots follow to:

1. Take delivery of the customer's license key for the proprietary
   modules (Witness or Store).
2. Take delivery of the proprietary jars / container images themselves.
3. Verify the integrity of the delivered binaries against Aryamind's
   release-signing key.

Witness customers and Store customers follow the same procedure, with
different artefacts. Use this as the canonical reference; both
playbooks point here rather than restating the steps.

References: `STRATEGY_DECISIONS.md` S5.1 (license gradient),
`SPEC_DECISIONS.md` D55 (onde-cli channels), prompt 07.02 (Witness
private delivery), prompt 08.01 (Store private delivery).

---

## 1. What is delivered

A pilot delivery package is a single tarball or zip transmitted out-
of-band (signed S3 link, customer's secure file-exchange portal, or
encrypted USB if the customer is air-gapped). Contents:

```
onde-{wedge}-{version}-pilot-{customer}.tgz
├── README.md                     -- install + verify recipe
├── SIGNING_KEY.txt               -- Aryamind release key fingerprint
├── LICENSE.txt                   -- proprietary commercial license
├── license/
│   ├── license.dat               -- customer's license key (binary)
│   └── license-public-key.pem    -- public key for license verification
├── containers/                   -- Witness or Store images (oci tar)
│   └── *.tar
├── cli/
│   ├── onde-cli-{version}.jar    -- standalone CLI jar (D55 Channel 2)
│   └── onde-cli-{version}.jar.asc -- detached PGP signature
├── verify/
│   └── onde-verify-{version}.jar -- shaded Java verifier CLI
└── docs/
    ├── installation.md
    ├── configuration-reference.md
    └── runbook.md
```

The `license.dat` file is the customer-specific key. The
`license-public-key.pem` file is the static public key shipped with
the proprietary modules to validate `license.dat` at runtime — every
customer gets the same public key file; it is not secret. Both must
be present at the configured `licensePath` for the proprietary module
to start.

The Apache 2.0 verifier (`onde-verify-*.jar`) is in the package as a
convenience even though it is also published openly via Maven Central
+ GitHub Releases — pilot customers should not have to chase down a
separate download to verify their own proofs.

## 2. Out-of-band transmission

Aryamind transmits the package via one of the following channels,
chosen during contract signature:

| Channel                                  | When to use                          |
|------------------------------------------|--------------------------------------|
| Pre-signed S3 link (24h expiry)          | Default. Customer downloads, verifies. |
| Customer's secure file-exchange portal   | Customer's vendor risk policy requires it. |
| Encrypted USB courier                     | Air-gapped customer. |
| Customer's private artifact registry     | Customer pre-mirrored; we push to their registry. |

In all cases the package is itself signed; transmission integrity is
secondary to signature verification.

## 3. Verify the package signature

Before unpacking the tarball into customer infrastructure, verify the
detached signature on the package:

```bash
gpg --verify onde-{wedge}-{version}-pilot-{customer}.tgz.asc \
            onde-{wedge}-{version}-pilot-{customer}.tgz
```

Expected output:

```
gpg: Signature made [date]
gpg: Good signature from "Aryamind Release Key <release@aryamind.ma>"
Primary key fingerprint: <fingerprint from SIGNING_KEY.txt>
```

The fingerprint must match `SIGNING_KEY.txt` and the value published
at `https://aryamind.ma/release-gpg-key.pub` (per spec §10.4 and
`onde-protocol/docs/release-gpg-key.md`). If the fingerprint does
not match, **stop**: contact Aryamind on a separate channel before
proceeding. Mismatch indicates either a transit attack or a key
rotation that was not pre-announced.

This verification is mandatory, not optional. Per D55.3:

> A proprietary anti-fraud CLI delivered out-of-band is exactly the
> artefact most worth verifying — customers who would not check a
> GPG signature on `onde-cli` would not check it on anything.

## 4. Verify the standalone CLI jar (D55 Channel 2)

After unpacking, also verify the CLI jar inside the package:

```bash
cd cli/
gpg --verify onde-cli-{version}.jar.asc onde-cli-{version}.jar
```

Same expected fingerprint, same hard-stop on mismatch.

The container images (Witness or Store) carry the CLI jar embedded at
`/opt/onde/bin/onde-cli.jar` per D55 Channel 1 — the embedded copy is
trusted by the same chain of custody as the surrounding image, so a
separate verification step is not required for Channel 1 use. If the
operator wants to belt-and-braces verify the embedded copy, extract
it from the image and run `sha256sum` against the `cli/onde-cli-
{version}.jar` from the package; the bytes will match.

## 5. Verify container images

Container images are shipped as `oci tar` archives in `containers/`
(NOT pulled from Docker Hub or any public registry — proprietary
modules per `STRATEGY_DECISIONS.md` S5.1 do not publish to public
registries).

Load each image and verify its embedded signature using `cosign` if
the customer has it, or via the digest recorded in the package
manifest:

```bash
# Load
docker load -i containers/witness-server-{version}.tar

# Confirm digest matches the manifest
docker inspect --format='{{.Id}}' io.onde/witness-server:{version}
# Compare against the digest in containers/MANIFEST.txt
```

Push to the customer's private registry from there. The image MUST
NOT be re-tagged or pushed to a public registry; doing so violates
the proprietary license (see `LICENSE.txt`).

## 6. Install the license key

The license key is two files in a directory the proprietary module
reads at startup. The directory location is configurable; the default
is `/etc/onde/license/`.

```bash
sudo mkdir -p /etc/onde/license
sudo cp license/license.dat            /etc/onde/license/
sudo cp license/license-public-key.pem /etc/onde/license/
sudo chown -R onde:onde /etc/onde/license
sudo chmod 0640 /etc/onde/license/license.dat
sudo chmod 0644 /etc/onde/license/license-public-key.pem
```

Configure the module to read from this path. For Witness:

```yaml
# witness-config.yaml
license:
  path: /etc/onde/license/license.dat
  public_key_path: /etc/onde/license/license-public-key.pem
```

For Store, the same fields under the top-level `license` block in the
node config. Refer to `onde-witness/docs/configuration.md` and
`onde-store/docs/configuration.md` for the exact YAML schema.

The first start logs whether license validation succeeded:

```
[license] OK customer="<customer name>" expires="2027-05-09" wedge="witness"
```

A failure logs:

```
[license] INVALID reason="<reason>" — refusing to start
```

Common failure causes:
- License file missing → check the path.
- License signature does not validate against the public key →
  redownload; transmission corruption.
- License expired → renew the license; the customer's contract has
  lapsed.
- License wedge mismatch (Store license used to start Witness or
  vice versa) → confirm the right license file was deployed.

## 7. License rotation

Pilot licenses are valid for the pilot duration plus a 4-week grace
window (so a 1-week Witness pilot ships with a 5-week license, a 6-
week Store pilot ships with a 10-week license). Conversion to a
multi-year license replaces `license.dat` with a new file; the
`license-public-key.pem` does not change between the pilot and
conversion licenses.

Rotation is hot — the proprietary module re-reads the license file on
SIGHUP and on a 1-hour polling cadence. No restart is required for
license rotation. Restart IS required if the public key file changes
(rare, only on a major key rotation announced in advance per S16
breaking-change protocol).

## 8. License key custody on the customer side

Recommend (in the kickoff conversation) that the customer:

- Stores `license.dat` in their secrets-management infrastructure
  (Vault, AWS Secrets Manager, Kubernetes Secret, similar) and
  injects it at deployment time.
- Treats the license file as moderately sensitive — not as sensitive
  as a private key, but it identifies the customer and contains
  contract metadata.
- Does NOT commit `license.dat` to a public source repository (the
  proprietary module will refuse to start with an obviously-leaked
  license, but the customer's contract terms also forbid
  redistribution).

`license-public-key.pem` is not sensitive and may be committed to
configuration repos.

## 9. Air-gapped deployments

For air-gapped customers (financial services with no internet egress,
defense, classified environments), the entire package transits via
encrypted USB courier. The verification chain is identical; the GPG
public key of the Aryamind release key must be pre-staged on the
verification workstation (provided to the customer's security team
prior to the pilot via a separate channel — typically an in-person
hand-off at a kickoff meeting, or via the customer's existing PGP
key-exchange protocol).

Time anchoring in air-gapped environments requires either a customer-
internal TSA (the customer's PKI provider typically operates one) or
explicit anchoring disable; see `time-anchoring-config.md` for the
configuration recipe.

## 10. References

- `SPEC_DECISIONS.md` D55 — onde-cli delivery channels.
- `SPEC_DECISIONS.md` D55.3 — GPG verification requirement for
  Channel 2.
- Spec v3.0 §10.2.1 / §10.3 — distribution rules for proprietary
  artefacts.
- Spec v3.0 §10.4 — release GPG key fingerprint and rotation.
- `STRATEGY_DECISIONS.md` S5.1 — two-layer license gradient.
- `onde-protocol/docs/release-gpg-key.md` — Aryamind release key
  publication.
- Prompt 07.02 — Witness private delivery infrastructure.
- Prompt 08.01 — Store private delivery infrastructure.
