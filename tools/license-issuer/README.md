# Aryamind License Issuer

Operator tool. Emits signed Aryamind commercial license JWTs for new Onde
pilot customers. Runs on Aryamind's secure workstation only; never on
customer infrastructure.

The emitted JWT is verified at runtime by `LicenseVerifier` in
`onde-witness/witness-server` and `onde-store/store-server`. The bundled
license-verification public key in those repos must be the operator's
counterpart to the private key consumed here — see
[`MANUAL_ACTIONS.md` §7](../../docs/MANUAL_ACTIONS.md) Stage B §7.1–§7.2.

## Setup (one-time per operator workstation)

```bash
cd onde
python3 -m venv ~/.aryamind/license-issuer-venv
source ~/.aryamind/license-issuer-venv/bin/activate
pip install -r tools/license-issuer/requirements.txt
```

Store the operator-generated `license-issuer-private.pem` in 1Password
(or your secret manager) and reference it via the absolute path in
`--private-key` invocations. **Never commit the private key.** Recommended
location for local invocations:

```
~/.aryamind/license-issuer-private.pem      # mode 0600
```

## Issue a license

The CLI accepts the private key from **either** of two sources — pick one:

### Mode A — local file (operator-workstation issuance)

```bash
python3 tools/license-issuer/issue-license.py issue \
    --customer-id "acme-2026-q2-pilot" \
    --tier pilot \
    --expires-in 90d \
    --topics 1 \
    --events-per-month 10000000 \
    --private-key ~/.aryamind/license-issuer-private.pem \
    --output acme-2026-q2-pilot.jwt
```

### Mode B — environment variable (GitHub Secrets / CI issuance)

Used by the workflow at
[`aryamind-tech/onde-license-issuer`](https://github.com/aryamind-tech/onde-license-issuer)
where the PEM body lives in the `LICENSE_PRIVATE_KEY` repo secret and is
injected into the runner's env for the duration of the issuance step
only. It never lands on disk.

```bash
export LICENSE_PRIVATE_KEY="$(cat ~/.aryamind/license-issuer-private.pem)"
python3 tools/license-issuer/issue-license.py issue \
    --customer-id "acme-2026-q2-pilot" \
    --tier pilot \
    --expires-in 90d \
    --output acme-2026-q2-pilot.jwt
unset LICENSE_PRIVATE_KEY
```

Outputs (both modes):

- The signed JWT written to `acme-2026-q2-pilot.jwt` (mode 0600).
- A JSON summary on stderr with the decoded claim values + TTL.

Argument reference:

| Flag | Required | Notes |
|---|---|---|
| `--customer-id` | yes | opaque customer identifier (e.g. `acme-2026-q2-pilot`) |
| `--tier` | yes | `pilot` / `starter` / `growth` / `enterprise` |
| `--expires-in` | yes | `90d` / `6mo` / `1y` or `2026-08-15` / `2026-08-15T00:00:00Z` |
| `--topics` | no (default 0) | licensed Kafka topic count cap (0 = unbounded, audit backstop) |
| `--events-per-month` | no (default 0) | licensed monthly event volume cap (0 = unbounded, audit backstop) |
| `--private-key` | one of (--private-key) or (LICENSE_PRIVATE_KEY env) | path to Aryamind license-issuer private PEM. omit to use env-var mode |
| `--output` | no | write JWT to file (mode 0600). default = stdout |
| `--issuer` | no | JWT `iss` claim. default = `aryamind-tech` |

## Sanity-check before delivery

After issuing, verify the token against the public key that ships in
`witness-server` / `store-server` to confirm a customer build of those
images will accept it:

```bash
python3 tools/license-issuer/issue-license.py verify \
    --token acme-2026-q2-pilot.jwt \
    --public-key ../../onde-witness/witness-server/src/main/resources/license/license-public-key.pem
```

If verification fails:

- "token expired" → re-issue with a longer `--expires-in`.
- "signature verification failed" → the bundled `license-public-key.pem`
  doesn't match the private key you signed with. Re-export the public
  half from your private key and commit it to both witness + store
  before re-issuing.

## JWT contract

Matches `LicenseVerifier.java` in onde-witness / onde-store:

```
Header:
  alg = RS256
  typ = JWT

Claims (required):
  customer_id : string   — opaque account id
  tier        : string   — pilot | starter | growth | enterprise
  exp         : int      — Unix timestamp (UTC). verifier refuses after this

Claims (optional):
  iat              : int     — Unix timestamp at issuance
  iss              : string  — issuer identifier (default: aryamind-tech)
  topics           : long    — licensed topic count (0 = unbounded)
  events_per_month : long    — licensed monthly events (0 = unbounded)
```

## Delivery to the customer

Per [D55 / §10.2.1](../../docs/onde_technical_spec_v3.0.md): deliver the
JWT to the customer's designated technical contact via:

1. **Encrypted email** (PGP-encrypted to the customer's published key), or
2. **1Password share** (time-bounded, audit-logged), or
3. **The customer's existing secret-distribution channel** if they have
   an internal one (Vault, AWS Secrets Manager, etc.).

The customer pastes the JWT into the `WITNESS_LICENSE_KEY` /
`STORE_LICENSE_KEY` environment variable (or `--license-key=<value>`
startup flag) and the runtime accepts the deployment.

## Renewal

When the JWT approaches expiry (default: 90 days for pilot tier):

1. Re-run `issue-license.py issue` with the same `--customer-id` and a
   fresh `--expires-in`.
2. Deliver the new JWT through the same channel as the original.
3. Customer rolls the env var / config secret. No image rebuild needed.

The witness/store runtime accepts any non-expired token from the
operator's signing key — there is no per-token revocation list at v0.1.0.

## License key compromise

If a customer's JWT leaks (e.g., committed to a public repo by mistake):

1. The token continues to be valid until its `exp` claim. v0.1.0 does NOT
   support revocation lists.
2. Mitigation: rotate the **operator's** license-issuance keypair (§7.1
   in MANUAL_ACTIONS), commit the new public key to witness + store,
   re-issue every active customer's JWT against the new key.
3. The compromised JWT becomes worthless against any rebuilt customer
   image, but it remains valid against any image they're still running
   with the old public key.

Per-token revocation is a v0.1.x feature (post-pilot signal).

## Out of scope

- Hosted issuance API. v0.1.0 is operator-CLI only.
- Per-token revocation lists. v0.1.x if needed.
- Web UI for issuance. CLI only.
- Storing issued JWTs in a database. The operator keeps a private ledger
  (1Password vault notes, audit spreadsheet, etc.) outside this tool.
