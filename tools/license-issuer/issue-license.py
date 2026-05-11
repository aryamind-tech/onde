#!/usr/bin/env python3
"""
aryamind-license-issuer — emit a signed Aryamind commercial license JWT.

Operator tool that runs on Aryamind's secure workstation when a new pilot
contract is signed. NEVER runs on customer infrastructure. The private key
stays on Aryamind's secret-managed storage (1Password / HSM / sealed
filesystem) — this CLI only consumes a path to it.

The emitted JWT is verified at runtime by `LicenseVerifier` in
onde-witness/witness-server and onde-store/store-server. JWT spec
(matched against `LicenseVerifier.java`):

  Algorithm:   RS256 (RSA-SHA256). Header { "alg": "RS256", "typ": "JWT" }.
  Required claims:
    customer_id   string — opaque customer identifier from Aryamind sales
    tier          string — license tier: pilot | starter | growth | enterprise
    exp           int    — Unix timestamp; verifier refuses tokens past this
  Optional claims:
    topics            long — licensed Kafka topic count cap (0 = unbounded)
    events_per_month  long — licensed monthly event volume cap (0 = unbounded)

Usage:

  python3 issue-license.py \\
      --customer-id "acme-2026-q2-pilot" \\
      --tier pilot \\
      --expires-in 90d \\
      --topics 1 \\
      --events-per-month 10000000 \\
      --private-key ~/.aryamind/license-issuer-private.pem \\
      --output acme-2026-q2-pilot.jwt

Then deliver the .jwt file (or its contents) to the customer's designated
technical contact via encrypted email or 1Password share, alongside the
relevant onboarding documents.

Verifying the emitted token locally before delivery (sanity check):

  python3 issue-license.py --verify \\
      --token acme-2026-q2-pilot.jwt \\
      --public-key onde-witness/witness-server/src/main/resources/license/license-public-key.pem

The license-public-key.pem bundled in the source tree is the production
public key once Stage B §7.2 lands the operator-generated keypair. The
placeholder PEM that ships in source is rejected by the verifier at
build-time tests (see LicenseVerifierTest).

Requirements:
  pip install PyJWT cryptography

Copyright (c) 2026 Aryamind SARL. All rights reserved.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import re
import sys
from pathlib import Path

try:
    import jwt as pyjwt
except ImportError as e:  # pragma: no cover
    sys.stderr.write(
        "missing dependency: PyJWT. install via:\n"
        "  pip install -r tools/license-issuer/requirements.txt\n"
    )
    raise SystemExit(2) from e


SUPPORTED_TIERS = ("pilot", "starter", "growth", "enterprise")
SUPPORT_CONTACT = "support@onde.io"


def _parse_duration(spec: str) -> dt.timedelta:
    """Parse '90d' / '6mo' / '1y' / '2026-08-15T00:00:00Z' (absolute) /
    '2026-08-15' (date-only, assumes 00:00 UTC) into a timedelta-from-now.

    Returns the timedelta; the caller converts to a UTC instant.
    """
    spec = spec.strip()
    # ISO instant (with or without trailing Z)
    iso_match = re.fullmatch(r"\d{4}-\d{2}-\d{2}(?:T\d{2}:\d{2}:\d{2}(?:Z|\+00:00)?)?", spec)
    if iso_match:
        if "T" not in spec:
            spec = spec + "T00:00:00+00:00"
        elif spec.endswith("Z"):
            spec = spec[:-1] + "+00:00"
        target = dt.datetime.fromisoformat(spec)
        if target.tzinfo is None:
            target = target.replace(tzinfo=dt.timezone.utc)
        return target - dt.datetime.now(dt.timezone.utc)
    # Relative duration
    rel = re.fullmatch(r"(\d+)(d|w|mo|y)", spec)
    if not rel:
        raise ValueError(
            f"unsupported --expires-in value {spec!r}; "
            "use Nd / Nw / Nmo / Ny / YYYY-MM-DD / YYYY-MM-DDTHH:MM:SSZ"
        )
    n, unit = int(rel.group(1)), rel.group(2)
    days = {"d": 1, "w": 7, "mo": 30, "y": 365}[unit] * n
    return dt.timedelta(days=days)


def _read_private_key(path: Path) -> bytes:
    if not path.exists():
        raise SystemExit(
            f"private key not found at {path}. "
            "the Aryamind license-issuer private key stays on the operator's "
            "secret-managed workstation (e.g., 1Password 'Aryamind License Issuer' "
            "item). it is NEVER committed to a repository."
        )
    return path.read_bytes()


def _resolve_private_key(args: argparse.Namespace) -> bytes:
    """Resolve the private key from one of three sources, in order of precedence:

    1. ``--private-key`` (or default ``--private-key-file``) when explicitly passed
       on the command line — operator-workstation local-file mode.
    2. The ``LICENSE_PRIVATE_KEY`` environment variable (PEM contents, NOT a path) —
       GitHub Secrets / CI-issuance mode (Stage B §7 Option A).
    3. Hard fail with operator-actionable guidance.

    Mode 2 is the load-bearing path for the issuance GitHub Actions workflow at
    aryamind-tech/onde-license-issuer; the secret is injected as the PEM body
    (multi-line) and never lands on disk in the runner.
    """
    if args.private_key:
        return _read_private_key(Path(args.private_key).expanduser())
    env_pem = os.environ.get("LICENSE_PRIVATE_KEY")
    if env_pem:
        if "BEGIN" not in env_pem or "PRIVATE KEY" not in env_pem:
            raise SystemExit(
                "LICENSE_PRIVATE_KEY env var does not look like a PEM private key. "
                "Expected the full PEM body including the BEGIN/END markers. "
                "On GitHub Actions, paste the PEM (newlines preserved) into the "
                "repository secret named LICENSE_PRIVATE_KEY."
            )
        return env_pem.encode("utf-8")
    raise SystemExit(
        "no private key source available. supply one of:\n"
        "  --private-key <path>          local file (operator-workstation mode)\n"
        "  LICENSE_PRIVATE_KEY env var   PEM contents (CI / GitHub Secrets mode)\n"
        "the Aryamind license-issuer private key stays on the operator's secret-"
        "managed storage (1Password / GitHub Secrets); it is NEVER committed to a "
        "repository or stored at a predictable path in any image."
    )


def _read_public_key(path: Path) -> bytes:
    if not path.exists():
        raise SystemExit(f"public key not found at {path}")
    return path.read_bytes()


def issue(args: argparse.Namespace) -> int:
    if args.tier not in SUPPORTED_TIERS:
        sys.stderr.write(
            f"warning: --tier {args.tier!r} is not in the canonical set "
            f"{SUPPORTED_TIERS}. proceeding anyway; verifier accepts any non-blank string.\n"
        )

    private_key = _resolve_private_key(args)
    issued_at = dt.datetime.now(dt.timezone.utc)
    expires_at = issued_at + _parse_duration(args.expires_in)
    if expires_at <= issued_at:
        raise SystemExit(
            f"computed expiry {expires_at.isoformat()} is in the past; "
            "check --expires-in."
        )

    claims: dict[str, object] = {
        "customer_id": args.customer_id,
        "tier": args.tier,
        "iat": int(issued_at.timestamp()),
        "exp": int(expires_at.timestamp()),
        # audit-clause backstops (verifier reads as optional)
        "topics": int(args.topics),
        "events_per_month": int(args.events_per_month),
    }
    if args.issuer:
        claims["iss"] = args.issuer

    token = pyjwt.encode(claims, private_key, algorithm="RS256")

    output_path = Path(args.output) if args.output else None
    if output_path:
        output_path.write_text(token + "\n")
        output_path.chmod(0o600)
        print(f"wrote signed JWT to {output_path} (mode 0600)", file=sys.stderr)
    else:
        sys.stdout.write(token + "\n")

    print(
        json.dumps(
            {
                "customer_id": args.customer_id,
                "tier": args.tier,
                "issued_at": issued_at.isoformat(),
                "expires_at": expires_at.isoformat(),
                "topics": int(args.topics),
                "events_per_month": int(args.events_per_month),
                "ttl_days": (expires_at - issued_at).days,
            },
            indent=2,
        ),
        file=sys.stderr,
    )
    return 0


def verify(args: argparse.Namespace) -> int:
    public_key = _read_public_key(Path(args.public_key).expanduser())
    token_text = Path(args.token).read_text().strip() if Path(args.token).is_file() else args.token
    try:
        decoded = pyjwt.decode(
            token_text, public_key, algorithms=["RS256"], options={"require": ["exp"]}
        )
    except pyjwt.ExpiredSignatureError:
        sys.stderr.write(
            f"VERIFICATION FAILED: token expired. contact {SUPPORT_CONTACT} for a replacement.\n"
        )
        return 1
    except pyjwt.InvalidTokenError as e:
        sys.stderr.write(f"VERIFICATION FAILED: {e}\n")
        return 1
    print(json.dumps(decoded, indent=2, sort_keys=True))
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        prog="aryamind-license-issuer",
        description=(
            "Emit a signed Aryamind commercial license JWT (operator tool — runs on "
            "Aryamind's secure workstation, never on customer infrastructure)."
        ),
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    sub = parser.add_subparsers(dest="cmd")

    issuep = sub.add_parser("issue", help="emit a signed license JWT (default)")
    issuep.add_argument(
        "--customer-id",
        required=True,
        help='opaque customer identifier from Aryamind sales (e.g., "acme-2026-q2-pilot")',
    )
    issuep.add_argument(
        "--tier",
        required=True,
        help=f"license tier ({'/'.join(SUPPORTED_TIERS)})",
    )
    issuep.add_argument(
        "--expires-in",
        required=True,
        help=(
            "expiry: relative (90d, 4w, 6mo, 1y) or absolute "
            "(YYYY-MM-DD / YYYY-MM-DDTHH:MM:SSZ, UTC)"
        ),
    )
    issuep.add_argument(
        "--topics",
        default="0",
        help="licensed Kafka topic count cap (0 = unbounded; audit backstop, not enforced)",
    )
    issuep.add_argument(
        "--events-per-month",
        default="0",
        help="licensed monthly event volume cap (0 = unbounded; audit backstop, not enforced)",
    )
    issuep.add_argument(
        "--private-key",
        default=None,
        help=(
            "path to Aryamind license-issuer private key (PEM) — operator-workstation mode. "
            "if omitted, the CLI reads the PEM body from the LICENSE_PRIVATE_KEY environment "
            "variable instead (GitHub Secrets / CI-issuance mode). exactly one source is "
            "required"
        ),
    )
    issuep.add_argument(
        "--output",
        help="write the JWT to this file (mode 0600). defaults to stdout if omitted",
    )
    issuep.add_argument(
        "--issuer",
        default="aryamind-tech",
        help='JWT "iss" claim (default: aryamind-tech)',
    )

    verifyp = sub.add_parser(
        "verify", help="sanity-check a JWT against a public-key PEM (mirrors LicenseVerifier)"
    )
    verifyp.add_argument(
        "--token",
        required=True,
        help="path to .jwt file or the raw token string",
    )
    verifyp.add_argument(
        "--public-key",
        required=True,
        help="path to license-public-key.pem (e.g., onde-witness bundled key)",
    )

    args = parser.parse_args(argv)
    cmd = args.cmd or "issue"
    if cmd == "issue":
        # If no subcommand was given, argparse left the top-level args without
        # the issue-specific fields. Re-parse with explicit subcommand.
        if args.cmd is None:
            args = parser.parse_args(["issue", *(argv or sys.argv[1:])])
        return issue(args)
    if cmd == "verify":
        return verify(args)
    parser.error(f"unknown subcommand {cmd!r}")
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
