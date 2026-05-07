# Payload mode decision guide

Onde events come in two flavours: **inline** and **by-reference**.
This guide helps you decide which to use, and shows how to set up
common storage backends for the by-reference path.

## TL;DR

* Default to **inline**. It's self-contained, audit-friendly, and
  needs no external storage to verify.
* Switch to **by-reference** only when you have a specific reason:
  large content that's already stored elsewhere, sovereignty rules
  that prevent the content from flowing through Onde, or storage
  cost concerns.

## When to use inline

Inline events carry the full payload inside the chain entry. The
`.owp` file alone is sufficient for an auditor. No external
dependencies for verification.

Use inline when:

* **Events are small** (under ~1 MB). Trade records, claim events,
  access logs, audit annotations, lifecycle events — the typical
  Onde use case.
* **You don't already have authoritative storage** for the content.
  Onde's chain becomes the storage of record.
* **Auditors want the proof to be self-contained.** Most regulatory
  framings assume "the audit trail is the record". Inline matches
  that assumption with zero work.

## When to use by-reference

By-reference events record a fact ("this 100 MB document was
processed at HLC=X by producer Y") without carrying the bytes. The
chain binds a `ContentRef`: URI + content_hash + content_size +
content_type. Modifying the URI or the bytes (without updating both
sides in lock-step) is detectable.

Use by-reference when:

* **Content is large** (10 MB+) and embedding inflates `.owp` files
  beyond what's practical to ship to auditors.
* **You already have a storage layer of record** (S3 bucket,
  document store, DB) and don't want Onde duplicating the data.
* **Sovereignty rules** require the data to stay in a specific
  jurisdiction or system (GDPR, data residency).
* **Privacy** — Onde proves the event happened without ever seeing
  the content.

## When NOT to use by-reference

* The content's lifecycle is shorter than your audit window. If you
  retire an S3 object before the audit period ends, full
  verification fails — the chain is intact, but the content is
  gone. Audit trail proves the event happened; auditors who want to
  re-hash the content cannot.
* You don't control the storage. By-reference assumes you can
  guarantee the URI resolves to the same bytes for the audit
  window. If the storage is shared / mutable / third-party, prefer
  inline.

## Audit-window content preservation

If you choose by-reference, your storage layer becomes the
authoritative source of content for as long as your audit window
lasts. Practical guidance:

* **Lifecycle policies**: pin object retention to your audit window
  in S3 / GCS / Azure Blob.
* **Versioning**: enable bucket versioning so a future overwrite
  can be reverted to the audited version. The `content_hash` in the
  event identifies the right version.
* **Backups**: include the by-reference storage in your backup /
  DR plan with the same RPO as the Onde chain itself.
* **Decommission discipline**: when an event ages out of the audit
  window, retire its referenced content together (same automation,
  same approval). Orphans are confusing; missed deletions leak.

## API surfaces

### SDK (Java) — write a by-reference event

```java
// Hash the content as you stream it to your storage.
byte[] hash = OndeContent.hash(inputStreamToS3);
long size  = bytesUploaded;

// Record the event. The SDK encodes the ContentRef and routes
// through the by-reference write path.
producer.write()
    .contentRef("s3://my-bucket/orders/42.json", hash, size, "application/json")
    .send();
```

### Verifier (CLI) — full content verification

The default `onde-verify <file.owp>` command performs chain-only
verification. To verify content too, point the new
`verify-content` subcommand at a `ContentRef`:

```
$ onde-verify verify-content \
    --uri s3://my-bucket/orders/42.json \
    --hash 91a3...4b7e \
    --size 8421 \
    --content-type application/json
Onde Content Verification
=========================
URI:           s3://my-bucket/orders/42.json
Declared size: 8421
Declared hash: 91a3...4b7e

Outcome: VERIFIED
Result:  VERIFIED
```

### Server (Onde Store) — assisted fetch

If your consumer is thin and shouldn't carry resolver code itself,
the store offers an assisted-fetch surface:
`EventContentFetcher.fetch(eventHash)`. The store resolves the
`ContentRef`, verifies the hash, and reports the outcome. Over the
wire (gRPC / REST) is a follow-up — today the surface is a Java
service-layer method.

## Storage backend setup

### S3 / S3-compatible

The bundled `HttpContentResolver` works against S3 presigned URLs.
For full S3 support (IAM credentials, virtual-hosted addressing,
SSE-KMS), pull in the optional `onde-verify-aws` module:

```xml
<dependency>
  <groupId>io.onde</groupId>
  <artifactId>onde-verify-aws</artifactId>
  <version>0.2.0</version>
</dependency>
```

The module ships an `S3ContentResolver` registered via
`META-INF/services` that handles `s3://bucket/key` URIs.
Credentials follow the AWS default credential chain.

URI format the producer should record:
`s3://<bucket>/<key>` — the S3 resolver translates to
`https://<bucket>.s3.<region>.amazonaws.com/<key>` internally.

### GCS (Google Cloud Storage)

Not yet bundled. Implement and register `GcsContentResolver` via
`ServiceLoader` (`gs://bucket/object`). The resolver pattern
follows the same shape as `S3ContentResolver`.

### Azure Blob

Not yet bundled. Implement and register `AzureBlobContentResolver`
(`azblob://container/blob`). Same SPI.

### Local filesystem (testing, sealed-disk audit)

Use the bundled `FileContentResolver`. URI: `file:///absolute/path`.

```
$ onde-verify verify-content \
    --uri file:///mnt/audit-evidence/2026Q1/order-42.json \
    --hash ... --size ... --content-type application/json
```

## Cryptographic guarantee summary

* **Inline events**: chain hash binds the payload bytes directly.
  Modifying the bytes invalidates the chain.
* **By-reference events**: chain hash binds the canonical encoding
  of the `ContentRef` (URI + content_hash + content_size +
  content_type). Modifying any of those fields invalidates the
  chain.
* **Mode confusion**: impossible. The `schema_hash` in the event's
  preimage is bound by the producer's signature; flipping mode
  requires the producer's private key.
* **Storage divergence**: detectable but not preventable. If the
  customer's storage delivers different bytes (or no bytes) than
  the chain bound, full verification fails. The chain itself is
  intact — the customer's storage is the side that diverged.
