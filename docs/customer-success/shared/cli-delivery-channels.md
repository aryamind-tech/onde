# onde-cli Delivery Channels (shared)

The proprietary `onde-cli` jar reaches operators through three
distribution channels per `SPEC_DECISIONS.md` D55. Both pilot
playbooks reference this document during the Kickoff stage to confirm
the channel choice with the customer's operations team.

References: `SPEC_DECISIONS.md` D55, spec v3.0 §10.2.1.

---

## 1. The three channels

### Channel 1 — Container-embedded

The Witness container image (`io.onde:witness-server`) and the Store
container image (`io.onde:store-server`) include `onde-cli` at a known
path inside the image:

```
/opt/onde/bin/onde-cli.jar
```

Operators with shell access to a running container invoke the CLI via
`kubectl exec` or `docker exec`:

```bash
kubectl exec -n onde onde-witness-pod-abc -- \
    java -jar /opt/onde/bin/onde-cli.jar verify --proof /var/witness/output/proof.owp \
                                                --public-key /etc/onde/witness/public.pem
```

No separate installation is required. The CLI version inside the
container is pinned to the image's release version — if the customer
wants to use a newer CLI than the image ships, switch to Channel 2.

GPG verification is not required for Channel 1 — the embedded jar is
covered by the same chain of custody as the surrounding image, which
the customer verified at delivery time per `license-verification.md`
§5.

### Channel 2 — Standalone signed jar

The customer's pilot delivery package includes `onde-cli-{version}.jar`
plus its detached PGP signature `onde-cli-{version}.jar.asc` in a
`cli/` subdirectory of the package archive (per `license-
verification.md` §1).

Install the jar wherever convenient — typical convention:

```bash
sudo mkdir -p /usr/local/lib/onde
sudo cp cli/onde-cli-{version}.jar /usr/local/lib/onde/
sudo cp cli/onde-cli-{version}.jar.asc /usr/local/lib/onde/

# Verify
gpg --verify /usr/local/lib/onde/onde-cli-{version}.jar.asc \
            /usr/local/lib/onde/onde-cli-{version}.jar

# Wrapper script
cat <<'EOF' | sudo tee /usr/local/bin/onde
#!/usr/bin/env bash
exec java -jar /usr/local/lib/onde/onde-cli.jar "$@"
EOF
sudo chmod +x /usr/local/bin/onde
```

GPG verification is **mandatory** for Channel 2 (per D55.3). See
`license-verification.md` §3-4 for the verification recipe; the
expected fingerprint is the Aryamind release key documented in
`SIGNING_KEY.txt` at the root of the delivery package.

### Channel 3 — Customer-internal Maven repository

For customers running mature internal Maven infrastructure (Nexus,
Artifactory, GitHub Packages with authentication), the delivery
package can be re-published to the customer's private Maven and
operators install via standard Maven mechanisms.

Aryamind does NOT manage Channel 3 — it is customer infrastructure.
The customer's release engineering team imports the jar from the
delivery package and pushes it to their internal Maven on whatever
cadence they prefer.

The "no Maven Central for proprietary artefacts" rule (spec §10.3) is
unchanged — Channel 3 is the customer's own private Maven, never
`repo.maven.apache.org`.

## 2. Channel selection matrix

| Customer scenario                              | Recommended channel        |
|------------------------------------------------|----------------------------|
| Single-cluster Witness pilot                   | Channel 1 (embedded)       |
| Multi-cluster Store deployment                  | Channel 2 (standalone jar) |
| Audit workstation use                           | Channel 2 (standalone jar) |
| Forensic-investigator laptops                   | Channel 2 (standalone jar) |
| Air-gapped pilot                                | Channel 2 (standalone jar) |
| Customer-internal Maven infra                   | Channel 3                  |

Mixed combinations are explicitly allowed and common: a Witness pilot
might use Channel 1 inside the cluster (operators shelling into the
Witness pod) and Channel 2 on a separate audit workstation.

## 3. Channel-1 selection rationale

Channel 1 is friction-minimising for the common case: operators
already shell into the cluster for routine maintenance, the CLI is
right there at a known path, no additional tooling install.

Channel 1 breaks down when:
- Shell access to the cluster is intentionally restricted by
  compliance policy.
- The CLI must run on machines that do not have container access
  (audit workstations, forensic laptops, jump hosts in a different
  network zone).
- Air-gap policy forbids the operator workstation from connecting to
  the cluster's container runtime.

In any of those cases, switch to Channel 2.

## 4. Channel-2 selection rationale

Channel 2 is the canonical answer for all "CLI runs away from the
cluster" scenarios. The standalone jar runs anywhere with a JRE
(Java 11+). The GPG verification step is the customer's
opportunity to assert that the binary they just unpacked is the
binary Aryamind signed.

For air-gapped customers, Channel 2 is the only option — there is no
container shell into a cluster the operator workstation cannot reach.

For multi-region or multi-cluster deployments, Channel 2 is more
ergonomic than Channel 1 because the operator does not have to choose
*which* cluster's CLI version is canonical when running cross-cluster
operations.

## 5. Channel-3 selection rationale

Channel 3 is documented for completeness because some prospective
customers run mature internal Maven infrastructure and prefer to
treat `onde-cli` as just another internal dependency. Documenting it
explicitly avoids a sales-time surprise.

For most pilot customers, Channel 3 is overkill — the standalone jar
covers the same use case with less customer-side infrastructure.
Channel 3 becomes worthwhile when the customer is rolling Onde out
across many teams with their own deployment pipelines, and the CLI
becomes one of dozens of internal tools the customer's release
engineering already manages.

## 6. Confirming the choice during kickoff

The pilot kickoff agenda (see `templates/kickoff-agenda.md`) includes
a "CLI delivery" line item. Confirm with the customer's operations
lead:

- Will operators run CLI commands by shelling into containers, or
  from separate workstations?
- Is the cluster reachable from those workstations, or is there an
  air gap?
- Does the customer have a working internal Maven repository they
  want to use?

The answers map to Channel 1 / 2 / 3 / mixed via the matrix in §2.
Document the choice in the kickoff notes and in the deployment
configuration repo.

## 7. References

- `SPEC_DECISIONS.md` D55 — onde-cli delivery channels.
- `SPEC_DECISIONS.md` D55.1 — three channels defined.
- `SPEC_DECISIONS.md` D55.2 — channel selection guidance.
- `SPEC_DECISIONS.md` D55.3 — GPG verification mandatory for
  Channel 2.
- Spec v3.0 §10.2.1 — distribution rules for proprietary artefacts.
- `license-verification.md` — full GPG verification procedure.
- `templates/kickoff-agenda.md` — kickoff agenda with channel-choice
  line item.
