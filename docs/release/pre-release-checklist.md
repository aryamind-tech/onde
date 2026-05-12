# Pre-Release Checklist

Operator-driven gate items to run BEFORE any Maven Central, GitHub
Release, or container-image release.

This complements `pre-launch-checklist.md` (which is the stage-by-stage
launch readiness gate) by focusing on the per-release procedure that
runs every time a tag or RC ships. Both are mandatory.

## 1. Doc-claims-vs-code audit (LAUNCH.07 Pattern 3)

The LAUNCH.07 meta-audit surfaced "customer-facing doc claims a
capability that's not shipped" 4 times across the codebase. The
class is preventable but only by an explicit pre-release check.

### Step 1.1 — Grep CLI flag references in customer-facing docs

```bash
# Find every flag claimed in customer-facing materials
grep -rnE "\\-\\-[a-z][a-z0-9-]+" \
    onde/docs/customer-success/ \
    onde-store/docs/ \
    onde-witness/docs/ \
    onde-cli/docs/ 2>/dev/null \
  | grep -v "audit/meta-audit" \
  | sort -u
```

For each flag found:

1. Identify the binary (`onde`, `onde-store`, `onde-witness`,
   `onde-verify`, etc.) the flag belongs to.
2. Run `<binary> --help` against the v0.1.0 binary that will be
   released — NOT against the maintainer's current local state which
   may have unmerged changes.
3. Confirm the flag exists with the exact spelling claimed in the
   doc. Mismatch → fix the doc OR cancel the release.

Past incidents the check would catch (per LAUNCH.07 catalog):
- `onde query --producer-id` (real flag is `--producer`) →
  Gap 2.1, fixed in `bbbeac0` / `e7c84b3`.
- `onde query --shard-id` (no such flag; shard is set at daemon
  startup) → fixed in `bbbeac0`.

### Step 1.2 — Grep port / endpoint claims in customer-facing docs

```bash
grep -rnE ":[0-9]{2,5}|/healthz|/health\\b|/metrics|/readyz|/actuator|prometheus" \
    onde/docs/customer-success/ \
    onde-store/docs/ \
    onde-witness/docs/ \
    onde-store/deploy/ \
    onde-witness/deploy/ 2>/dev/null \
  | grep -v "audit/meta-audit" \
  | sort -u
```

For each port / endpoint claim:

1. Boot the actual v0.1.0 binary in a test container.
2. Confirm a listener exists on the claimed port:
   `nc -vz <container> <port>` and / or `curl http://<container>:<port>/<path>`.
3. If the doc claims an endpoint that doesn't respond → fix the
   doc OR cancel the release.

Past incidents the check would catch:
- Witness pilot playbook + Dockerfile + K8s test plan claimed
  `:9090` / Prometheus / `:8080` / metrics / `/healthz` — Witness
  v0.1.0 has no HTTP listener. Gap 6.1; fixed in `61bbe98` /
  `1a20b27`.
- Store helm chart exposed `metrics.port: 9090` with no listener.
  Gap 7.3; deferred per v0.1.x Prometheus-exporter wiring.

### Step 1.3 — Grep helm values / K8s config keys for consumer existence

```bash
grep -rnE "[a-z][a-z0-9-]+\\.[a-z][a-z0-9-]+" \
    onde-store/deploy/helm/onde-store/values.yaml \
    onde-store/deploy/helm/onde-store/templates/ 2>/dev/null \
  | grep -oE "\\{\\{[^}]+\\}\\}" \
  | sort -u
```

For each `.Values.X.Y` reference in a template, confirm:

1. The value is declared in `values.yaml` (not silently `nil`).
2. The value is actually consumed by the rendered manifest (not
   declared in values.yaml then ignored by the template).

Past incidents the check would catch:
- Store helm chart had `persistence.size` + `persistence.storageClass`
  in values.yaml but the deployment.yaml used `emptyDir` regardless.
  Gap 7.1; fixed in `7dfded2` (StatefulSet + volumeClaimTemplates).

### Step 1.4 — Cross-check prometheus-rules.yaml / alerts against
implemented metric names

```bash
# Extract metric names referenced in rules / alerts
grep -oE "onde_[a-z_]+\\b" \
    onde-store/deploy/observability/prometheus-rules.yaml \
    onde-store/docs/observability/alerts.yaml 2>/dev/null \
  | sort -u
```

Match each against the implemented list in
`onde-store/docs/observability/metrics.md` (NOT the "Anticipated
metrics — NOT implemented" section).

Past incidents the check would catch:
- `onde_replication_lag_seconds`, `onde_compaction_pending_bytes`,
  `onde_active_set_size` referenced in prometheus-rules but not
  implemented. Gap 7.2; fixed in `c246a11`.

### Step 1.5 — Document any deferrals discovered

If any check surfaces a drift that the operator chooses NOT to fix
this release (genuine deferral, not laziness), the release notes for
this version MUST disclose:

- The drift class (doc claims X; v0.1.0 ships Y instead).
- The customer-disclosure framing (what the operator tells the
  customer when they ask).
- The v0.1.x trigger / v0.2.0 target.

`onde-verify-python/findings.md` is the deferred-findings ledger.

## 2. Apache 2.0 META-INF/LICENSE bundling check (LAUNCH.07 Gap 13.1)

Each Apache 2.0 module's jar must contain LICENSE + NOTICE in META-INF.
The `MetaInfLicenseTest` test class in each repo regression-blocks this;
the pre-release manual check is the second line of defense.

```bash
for repo in onde-protocol onde-sdk-java onde-verify; do
    cd "/home/othman/projects/$repo"
    mvn -B -ntp -DskipTests package -q
    jar=$(find target -name "*.jar" -not -name "*sources*" -not -name "*javadoc*" | head -1)
    contents=$(unzip -l "$jar" 2>/dev/null | grep -iE "META-INF/(LICENSE|NOTICE)" || true)
    if [ -z "$contents" ]; then
        echo "FAIL: $repo jar missing META-INF/LICENSE — block release"
    else
        echo "OK:   $repo → $contents"
    fi
done
```

Expected output: 3 OK lines. Any FAIL → fix the resources block in
that repo's pom.xml before tagging.

## 3. Snapshot publish verification (LAUNCH.07 Gap 5.4)

Each `snapshot-publish.yml` workflow run must result in an actual
artifact upload (not a green build that silently uploaded nothing).
Until the snapshot-publish.yml workflows include the post-upload
verification step themselves (deferred to v0.1.x), the manual check is:

```bash
for repo in onde-protocol onde-sdk-java onde-store onde-sdk-java-pro; do
    metadata_url="https://maven.pkg.github.com/aryamind-tech/$repo/ma/aryamind/onde/${repo}/0.1.0-SNAPSHOT/maven-metadata.xml"
    last_modified=$(curl -sI "$metadata_url" | grep -i "^last-modified" | sed 's/last-modified: //I')
    echo "$repo: last published $last_modified"
done
```

Confirm the timestamps match the latest workflow run.

## 4. Cross-impl harness 28/28 three-way agreement

```bash
cd /home/othman/projects/onde-verify-python && python -m pytest -q
```

Expect: all green. Any failure → block release until investigated;
cross-impl disagreement is a wire-format-level concern that requires
a spec review.

## 5. Release-notes draft

Per `RELEASE_NOTES_TEMPLATE.md`:

- Highlights (1-3 sentences customer-facing).
- Breaking changes (with migration steps; "None" if so).
- New features.
- Improvements.
- Bug fixes.
- Deprecations.
- Internal changes.

Cross-link this release-notes doc from:
- The GitHub Release body.
- The Maven artifact `<description>` (if practical).
- The customer-onboarding pack for active pilots.

## 6. v0.1.x automation roadmap

Pattern 3 (the manual doc-vs-code audit above) is documented to be
automated as a CI gate in v0.1.x. The implementation would:

- Run all four steps above against the v0.1.0 binary in a fresh
  container per PR.
- Block PR merge on any drift discovery.
- Surface drift as a comment on the PR with the specific
  doc/code mismatch.

~4-8h engineering for the GitHub Actions workflow + integration with
the existing CI gates. Out of scope for v0.1.0 launch.

## See also

- `pre-launch-checklist.md` — stage-by-stage launch gate
- `MANUAL_ACTIONS.md` — operator-side launch tasks (Sonatype, GPG,
  domain, etc.)
- `gpg-rotation.md` — GPG release-key rotation procedure
- `RELEASE_NOTES_TEMPLATE.md` — release-notes scaffold
- `audit/meta-audit/CATALOG.md` — LAUNCH.07 meta-audit catalog with
  the source patterns
