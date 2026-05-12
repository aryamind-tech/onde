# GPG Release Key Rotation

Operator runbook for rotating the Aryamind release GPG signing key.
Closes LAUNCH.07 meta-audit Gap 5.1 ("GPG key rotation procedure not
documented") by making the previously-tacit procedure explicit.

## When to rotate

| Trigger | Urgency | Path |
|---|---|---|
| **Suspected compromise** | Emergency | Emergency rotation (§3); customer notification |
| **Confirmed compromise** | Emergency | Emergency rotation + revocation (§3) |
| **Annual cycle** | Scheduled | Planned rotation (§2) |
| **Operator personnel change** | Scheduled | Planned rotation (§2) |
| **Approaching key expiry** | Scheduled (60-90d ahead) | Planned rotation (§2) |
| **Algorithm hardening** (e.g. RSA-4096 → Ed25519) | Scheduled | Planned rotation (§2) |

## 1. Inputs

- Current key fingerprint (published in `onde/site/about.html` and
  `onde-witness/docs/delivery-package/cli/README.md`).
- Repository secrets `GPG_PRIVATE_KEY` + `GPG_PASSPHRASE` configured
  across all publishing repos (per `MANUAL_ACTIONS.md` §6 / §10):
  - `onde-protocol`
  - `onde-sdk-java`
  - `onde-verify`
  - (and any future Apache 2.0 modules signed for Maven Central)
- Access to `keys.openpgp.org` (anonymous publish; no account needed)
- Access to the Aryamind release-engineering 1Password / Bitwarden
  / Vault entry holding the existing passphrase

## 2. Planned rotation

The overlap window is the safety net: the new key is published and
verified BEFORE the old key is revoked, so any customer pulling
artifacts mid-rotation can still verify against either fingerprint.

### Step 1 — Generate the new keypair

Interactively on a secure workstation (no CI, no shared host):

```bash
# Choose Ed25519 + Ed25519 for compactness, or RSA-4096 if your
# customer's policy requires it. Default to Ed25519 unless told
# otherwise. Cert capability + 2-year expiry is recommended.
gpg --quick-generate-key \
    "Aryamind Release Signing <releases@aryamind.ma>" \
    ed25519 cert,sign 2y

# Capture the new fingerprint (16 hex pairs, no spaces)
gpg --list-secret-keys --with-colons --fingerprint releases@aryamind.ma \
    | awk -F: '/^fpr:/ {print $10; exit}'
```

Record the new fingerprint. Save the passphrase to the Aryamind
release-engineering password manager BEFORE doing anything else.

### Step 2 — Cross-sign for continuity

Sign the new key with the old key so existing keyring chains can
follow the transition:

```bash
# Replace OLD_FP / NEW_FP with the fingerprints
gpg --default-key OLD_FP --sign-key NEW_FP
```

### Step 3 — Publish the new key

```bash
gpg --keyserver keys.openpgp.org --send-keys NEW_FP

# Verify visibility (may take 30-60s for keyserver propagation)
gpg --keyserver keys.openpgp.org --recv-keys NEW_FP
```

### Step 4 — Stage the GitHub secrets

Export the new private key + passphrase to ASCII for the workflow
secrets:

```bash
gpg --export-secret-keys --armor NEW_FP > /tmp/release-key.asc
```

Stage but **do NOT yet flip the active secret**. Stash under a
shadow name first so the active publishing path stays on the old key:

```bash
for repo in onde-protocol onde-sdk-java onde-verify; do
    gh secret set GPG_PRIVATE_KEY_NEW --repo aryamind-tech/$repo \
        < /tmp/release-key.asc
    gh secret set GPG_PASSPHRASE_NEW --repo aryamind-tech/$repo \
        --body "<new passphrase>"
done
```

⚠️ Zero `/tmp/release-key.asc` immediately after upload (`shred -u`).
Never commit it; never copy to long-term storage.

### Step 5 — Test publish a SNAPSHOT with the new key

Temporarily flip `GPG_PRIVATE_KEY` → new key on one repo
(e.g. `onde-protocol`):

```bash
gh secret set GPG_PRIVATE_KEY --repo aryamind-tech/onde-protocol \
    < /tmp/release-key.asc   # if not yet shredded; otherwise re-export
gh secret set GPG_PASSPHRASE --repo aryamind-tech/onde-protocol \
    --body "<new passphrase>"
```

Trigger the `snapshot-publish.yml` workflow manually and confirm:
- Workflow succeeds end-to-end.
- The resulting GitHub Packages artifact's `.asc` signature verifies
  against the new key (`gpg --verify *.asc *.jar`).

If the SNAPSHOT verifies cleanly, proceed. If not, roll back the
secret to the old key while debugging.

### Step 6 — Flip the production secrets

Once Step 5 verifies clean, flip the remaining repos:

```bash
for repo in onde-sdk-java onde-verify; do
    gh secret set GPG_PRIVATE_KEY --repo aryamind-tech/$repo \
        < /tmp/release-key.asc
    gh secret set GPG_PASSPHRASE --repo aryamind-tech/$repo \
        --body "<new passphrase>"
done
```

### Step 7 — Publish the new fingerprint

Update the fingerprint everywhere it's published:

- `onde/site/about.html` — public fingerprint
- `onde-witness/docs/delivery-package/cli/README.md` — Channel B
  verification recipe
- `onde-store/docs/delivery-package/` — same
- `onde/docs/MANUAL_ACTIONS.md` §6 / §10 — operator reference

Open a PR (or single commit per repo) containing the new fingerprint
and a short note: "GPG release signing key rotated YYYY-MM-DD. Old
fingerprint <OLD_FP> remains valid until <REVOCATION_DATE>;
overlapping verification window 30 days."

### Step 8 — Customer-facing release notes

Add a section to the next release notes (per
`RELEASE_NOTES_TEMPLATE.md`):

> ### Signing key rotation
>
> The Aryamind release signing key was rotated on YYYY-MM-DD. New
> fingerprint: `<NEW_FP>`. Old fingerprint `<OLD_FP>` remains valid
> for 30 days (overlap window); after `<REVOCATION_DATE>` only the
> new key signs Aryamind releases. The new key is cross-signed by
> the old, so existing keyring chains follow the transition without
> manual trust steps.
>
> Customer action: re-fetch the new key from `keys.openpgp.org` via
> `gpg --recv-keys <NEW_FP>` before `<REVOCATION_DATE>`.

### Step 9 — Revoke the old key (30 days later)

After the overlap window:

```bash
# Generate a revocation certificate from the old key (you should
# already have one stashed from key generation; if not, generate now)
gpg --output revoke-OLD_FP.asc --gen-revoke OLD_FP

# Apply the revocation locally
gpg --import revoke-OLD_FP.asc

# Push the revocation to keys.openpgp.org
gpg --keyserver keys.openpgp.org --send-keys OLD_FP
```

Verify the revocation propagated:

```bash
gpg --refresh-keys --keyserver keys.openpgp.org
gpg --list-keys OLD_FP   # should now show [revoked]
```

### Step 10 — Remove the staged shadow secrets

```bash
for repo in onde-protocol onde-sdk-java onde-verify; do
    gh secret delete GPG_PRIVATE_KEY_NEW --repo aryamind-tech/$repo
    gh secret delete GPG_PASSPHRASE_NEW --repo aryamind-tech/$repo
done
```

## 3. Emergency rotation (suspected / confirmed compromise)

Compress steps 1-7 of the planned procedure into a single day. Skip
the 30-day overlap window — revoke the old key immediately after the
new key is published.

### Compressed sequence

1. Generate new keypair (planned §1) — minutes
2. Skip cross-signing (compromised key is no longer trusted)
3. Publish new key to keyservers (planned §3) — minutes
4. Generate + apply revocation certificate for the OLD key NOW
   (don't wait 30 days):
   ```bash
   gpg --output revoke-OLD_FP.asc --gen-revoke OLD_FP
   gpg --import revoke-OLD_FP.asc
   gpg --keyserver keys.openpgp.org --send-keys OLD_FP
   ```
5. Flip GitHub secrets to the new key across all repos in one shot
   (planned §4-6)
6. Publish new fingerprint everywhere (planned §7)
7. **Customer notification** — emergency security advisory to all
   active license holders. Direct email per
   `customer-success/shared/cli-delivery-channels.md`. Subject line
   should be unambiguous; include the new fingerprint inline.
8. Re-sign any in-flight releases with the new key. Any release
   signed with the compromised key before this point should be
   treated as suspect — customers MUST re-verify against the new
   key + match by digest.

## 4. Recovery scenarios

### Lost passphrase / lost private key (no compromise)

The signing key material is gone but not exposed to an attacker.

1. Generate a new keypair as in planned §1.
2. Cross-signing skipped (the old key can't sign anymore).
3. Publish new key (planned §3).
4. Update secrets (planned §4-6).
5. Publish revocation if you still have a revocation certificate
   stashed (planned §9). Otherwise, mark the old key as compromised
   in your customer notification — the absence of a revocation
   certificate means future customer verifications must rely on the
   keyserver's "expired" status (once the old key passes its
   built-in expiry) rather than an explicit revocation.

Lesson: always export a revocation certificate at key-generation time
and store it offline.

### Forgot to update one of the repo secrets

The `release.yml` / `maven-central-deploy.yml` workflow on that repo
will fail with a GPG signing error at the `mvn deploy` step. Fix:
re-run Step 4 / Step 6 of the planned procedure for that specific
repo, then re-trigger the workflow.

### New key fails first SNAPSHOT publish

Diagnosis: confirm the exported `.asc` is the SECRET key
(`--export-secret-keys --armor`), not the public key
(`--export --armor`). Confirm the passphrase matches. The Sonatype
Central Portal validation also requires the public key be on
`keys.openpgp.org` — verify with `gpg --recv-keys NEW_FP` from a
clean keyring.

## 5. Rotation cadence reminder

Set a calendar reminder in the operator's primary calendar:

- **365 days from issuance** — "Plan GPG release key rotation"
- **335 days from issuance** — "Run §2 Planned rotation procedure"
- **365 days from issuance + 30** — "Revoke old key per §2 step 9"

## 6. Auditability

Every rotation event is auditable via:

- Git history of the fingerprint-update commits across consumer repos
  (the new fingerprint commit is a permanent record).
- `keys.openpgp.org` history (the new key was published; the old key
  was revoked).
- GitHub repository secret audit log (Settings → Audit log →
  `secret_created` / `secret_updated` / `secret_destroyed` events
  for `GPG_PRIVATE_KEY`).
- Aryamind release-engineering password manager entry creation /
  rotation timestamps.

For the v0.1.x SOC 2 preparation, all five sources together form the
rotation audit trail.

## 7. References

- `MANUAL_ACTIONS.md` §6 / §10 — initial key setup
- `RELEASE_NOTES_TEMPLATE.md` — where to announce the rotation
- LAUNCH.07 meta-audit Gap 5.1 — this runbook closes
- `customer-success/shared/cli-delivery-channels.md` — customer
  notification channels
- `onde/site/about.html` — public fingerprint publication
