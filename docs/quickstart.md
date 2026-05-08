# Quickstart

Three things you can try in 60 seconds.

## 1. Verify a `.owp` file (post-launch, in your browser)

After the verify static site lands at `verify.aryamind.ma` (per prompt 07.03):

1. Visit <https://verify.aryamind.ma>.
2. Drag a `.owp` file onto the page.
3. See **PASS** (with attribution to the producer key fingerprint) or **FAIL** with
   per-check diagnostic.

Verification is fully local — the file never leaves your browser. The verifier compiles
the open-source `onde-verify` library to WebAssembly. No upload, no server, no trust in
Aryamind required.

## 2. Verify a `.owp` file from the command line

After the validation gate, the CLI binary publishes to GitHub Releases. Until then, build
locally:

```bash
git clone https://github.com/aryamind-tech/onde-verify.git
cd onde-verify
mvn -DskipTests package
java -jar target/onde-verify-0.1.0-SNAPSHOT-cli.jar your-file.owp
```

Successful verification prints `VERIFIED` plus the producer attribution; failure prints the
specific check that failed and a one-line diagnostic. Exit code matches: `0` for verified,
`1` for failed.

## 3. Run Onde Witness against your Kafka

The 60-second end-to-end demo — Kafka events flowing through Onde Witness into verifiable
proof files, all in containers:

```bash
git clone https://github.com/aryamind-tech/onde-witness.git
cd onde-witness/examples/sales-demo
docker compose up
```

Within seconds, `.owp` files appear in `./output/`. Run `./validate-demo.sh` afterwards to
see the open-source verifier confirm them automatically.

The demo includes a synthetic event producer so it works without a real Kafka cluster. To
point Witness at your own Kafka, edit `examples/sales-demo/witness-config.yaml` (full field
reference at
[`onde-witness/docs/configuration.md`](https://github.com/aryamind-tech/onde-witness/blob/main/docs/configuration.md))
and re-run `docker compose up`.

## What's next?

| Goal                                              | Where to look                                                              |
|---------------------------------------------------|----------------------------------------------------------------------------|
| Production-deploy Witness against real Kafka     | `onde-witness/docs/configuration.md` + (post-08.02) deployment guide       |
| Embed the Verify library in your own Java app    | [`onde-verify` README](https://github.com/aryamind-tech/onde-verify)       |
| Produce events from your application via the SDK | [`onde-sdk-java` README](https://github.com/aryamind-tech/onde-sdk-java)   |
| Understand the deployment tiers                  | [`docs/architecture.md`](architecture.md) (this repo)                      |
| Start a customer engagement                      | Email `pilots@aryamind.ma`                                                 |

## Trouble?

- The demo's `docker compose up` step needs Docker Desktop or a compatible engine running.
  On Linux, ensure your user is in the `docker` group.
- The build steps require JDK 21 and Maven 3.9+. `java -version` and `mvn -version` should
  both report 21+ / 3.9+.
- Maven Central artifacts (`ma.aryamind.onde:*`) are not yet published — the `0.1.0` release
  is gated on the validation-gate exercises in week 9. Until then every quickstart routes
  through `git clone` + `mvn install`.
