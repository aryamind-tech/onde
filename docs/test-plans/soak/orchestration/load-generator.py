#!/usr/bin/env python3
"""
Configurable-rate event generator for Onde soak testing.

Two targets supported:

  --target witness    Produces events into a Kafka topic that an Onde
                      Witness consumes. Requires `kafka-python` (install
                      in a venv: `pip install kafka-python`).

  --target store      POSTs events to the Onde Store HTTP ingest API.
                      Requires `requests` (`pip install requests`).

The generator targets a fixed event-per-second rate using a token-
bucket-ish scheduler so that backpressure doesn't burst-fire missed
slots; it just drops the slot and continues. Operator sees the drop
count at end-of-run.

Payload shape is deterministic and reproducible across runs given the
same seed.

Copyright (c) 2026 Aryamind SARL.
"""

from __future__ import annotations

import argparse
import json
import os
import random
import signal
import string
import sys
import time
from typing import Callable


def make_payload(rng: random.Random, size_bytes: int) -> bytes:
    """Deterministic-given-seed payload of the requested size."""
    # A realistic shape: small JSON header + opaque random suffix.
    header = {
        "ts": int(time.time() * 1_000_000),
        "seq": rng.randint(0, 2**63 - 1),
        "kind": "soak.event.v1",
    }
    header_bytes = json.dumps(header, separators=(",", ":")).encode("utf-8")
    if size_bytes <= len(header_bytes):
        return header_bytes[:size_bytes]
    suffix_len = size_bytes - len(header_bytes) - 1
    suffix = "".join(rng.choices(string.ascii_letters + string.digits, k=suffix_len))
    return header_bytes + b"\n" + suffix.encode("ascii")


def send_witness_factory(args: argparse.Namespace) -> Callable[[bytes], None]:
    """Returns a function that publishes one event into Kafka."""
    try:
        from kafka import KafkaProducer  # type: ignore[import-not-found]
    except ImportError:
        sys.stderr.write(
            "ERROR: kafka-python is required for --target witness.\n"
            "Install: `pip install kafka-python`\n"
        )
        sys.exit(2)
    producer = KafkaProducer(
        bootstrap_servers=args.kafka_bootstrap,
        acks="all",
        linger_ms=0,
        request_timeout_ms=10_000,
    )
    topic = args.kafka_topic

    def _send(payload: bytes) -> None:
        producer.send(topic, payload).get(timeout=10)

    return _send


def send_store_factory(args: argparse.Namespace) -> Callable[[bytes], None]:
    """Returns a function that POSTs one event to the Store HTTP API."""
    try:
        import requests  # type: ignore[import-not-found]
    except ImportError:
        sys.stderr.write(
            "ERROR: requests is required for --target store.\n"
            "Install: `pip install requests`\n"
        )
        sys.exit(2)
    url = args.store_url
    session = requests.Session()

    def _send(payload: bytes) -> None:
        resp = session.post(
            url, data=payload, headers={"Content-Type": "application/octet-stream"}
        )
        resp.raise_for_status()

    return _send


def run(args: argparse.Namespace) -> int:
    rng = random.Random(args.seed)
    if args.target == "witness":
        send = send_witness_factory(args)
    else:
        send = send_store_factory(args)

    sent = 0
    failed = 0
    dropped = 0
    period = 1.0 / max(args.rate, 1)
    end_at = time.monotonic() + args.duration
    next_slot = time.monotonic()

    stop = {"flag": False}

    def handle_term(_signum, _frame):
        stop["flag"] = True

    signal.signal(signal.SIGTERM, handle_term)
    signal.signal(signal.SIGINT, handle_term)

    started = time.monotonic()
    last_report = started
    while not stop["flag"] and time.monotonic() < end_at:
        now = time.monotonic()
        if now < next_slot:
            time.sleep(next_slot - now)
        elif now > next_slot + 5 * period:
            # Drop slots if we've fallen >5 slots behind to avoid burst-firing.
            drop_count = int((now - next_slot) / period)
            dropped += drop_count
            next_slot = now

        payload = make_payload(rng, args.payload_bytes)
        try:
            send(payload)
            sent += 1
        except Exception as e:  # pragma: no cover
            failed += 1
            if failed % 100 == 1:
                sys.stderr.write(f"send failure #{failed}: {e}\n")
        next_slot += period

        # Periodic stderr report every 30 s.
        if time.monotonic() - last_report >= 30:
            elapsed = time.monotonic() - started
            rate_actual = sent / elapsed if elapsed > 0 else 0
            sys.stderr.write(
                f"[{int(elapsed)}s] sent={sent} failed={failed} dropped={dropped} "
                f"rate≈{rate_actual:.1f}/s\n",
            )
            sys.stderr.flush()
            last_report = time.monotonic()

    elapsed = time.monotonic() - started
    sys.stderr.write(
        f"end: sent={sent} failed={failed} dropped={dropped} elapsed={elapsed:.0f}s\n"
    )
    return 0 if failed == 0 else 1


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--target", choices=("witness", "store"), required=True)
    p.add_argument("--rate", type=int, default=1000, help="events per second")
    p.add_argument("--payload-bytes", type=int, default=1024)
    p.add_argument("--duration", type=int, default=86400, help="seconds")
    p.add_argument("--seed", type=int, default=42)
    p.add_argument(
        "--kafka-bootstrap",
        default=os.environ.get("KAFKA_BOOTSTRAP", "127.0.0.1:9092"),
    )
    p.add_argument("--kafka-topic", default="onde-soak")
    p.add_argument(
        "--store-url",
        default=os.environ.get("STORE_URL", "http://127.0.0.1:8080/v1/events"),
    )
    args = p.parse_args(argv)
    return run(args)


if __name__ == "__main__":
    raise SystemExit(main())
