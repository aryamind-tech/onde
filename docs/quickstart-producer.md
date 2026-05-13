# Producer Quickstart (≤ 30 minutes)

This guide walks a developer from `git clone` to a running Spring Boot
application **producing** tamper-evident events through the Onde SDK,
queryable via the F1 query surface. It bridges the gap surfaced in the
ergonomics recon Q9.6: the existing top-level [`quickstart.md`](quickstart.md)
covers verification (consuming an existing `.owp`), but does not show
producer integration.

Time budget: ~30 minutes on a clean dev workstation with Java 21,
Maven 3.9+, and Git already installed.

---

## Prerequisites

- JDK 21+ (`java -version` should report 21 or above — virtual threads
  are required by F-STORE-QUERY-ERGONOMICS item 6)
- Maven 3.9+
- Git
- ~500 MB free disk for local builds and event storage

This guide pins specific commits so the commands stay valid across
edits. If you're following along after the v0.1.0 release ships,
substitute the released-version coordinates from
[`STRATEGY_DECISIONS.md`](STRATEGY_DECISIONS.md) §6.

---

## Step 1 — Build dependencies (~5 min)

The producer SDK and starter aren't on Maven Central yet (gated on the
v0.1.0 validation gate per [`VERSIONING.md`](VERSIONING.md)). Build
locally:

```bash
cd ~/projects
git clone git@github.com:aryamind-tech/onde-protocol.git
git clone git@github.com:aryamind-tech/onde-sdk-java.git
git clone git@github.com:aryamind-tech/onde-sdk-java-pro.git
git clone git@github.com:aryamind-tech/onde-sdk-java-pro-spring-boot-starter.git

# Build in dependency order. Skip-tests is safe here — every repo's
# CI runs the full suite on every commit, so anything on main is green.
(cd onde-protocol && mvn -q install -DskipTests)
(cd onde-sdk-java && mvn -q install -DskipTests)
(cd onde-sdk-java-pro && mvn -q install -DskipTests)
(cd onde-sdk-java-pro-spring-boot-starter && mvn -q install -DskipTests)
```

Each repo installs to your local `~/.m2/repository`. Total install
time on a fresh laptop is ~3-5 minutes.

---

## Step 2 — Generate a producer signing key (~2 min)

Onde signs every event with an ECDSA P-256 key. For the quickstart use
a software key (PKCS#11 / HSM setup is covered in
[`onde-cli/README.md`](https://github.com/aryamind-tech/onde-cli)).

```bash
mkdir -p ~/onde-quickstart/{data,keys}
cd ~/onde-quickstart

# OpenSSL generates a P-256 keypair and emits PKCS#8 unencrypted PEM
# — the format Onde's EventSigner reads directly.
openssl ecparam -genkey -name prime256v1 -noout -outform PEM \
  | openssl pkcs8 -topk8 -nocrypt -outform PEM \
  > keys/producer-key.pem

chmod 600 keys/producer-key.pem
```

Verify:
```bash
head -1 keys/producer-key.pem    # expect: "-----BEGIN PRIVATE KEY-----"
```

---

## Step 3 — Create the Spring Boot project (~8 min)

Create the project structure:
```bash
cd ~/onde-quickstart
mkdir -p src/main/java/io/example src/main/resources
```

`pom.xml`:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.5</version>
    </parent>

    <groupId>io.example</groupId>
    <artifactId>onde-quickstart</artifactId>
    <version>0.1.0-SNAPSHOT</version>

    <properties>
        <java.version>21</java.version>
        <onde.version>0.1.0-SNAPSHOT</onde.version>
    </properties>

    <dependencies>
        <dependency>
            <groupId>ma.aryamind.onde</groupId>
            <artifactId>onde-sdk-java-pro-spring-boot-starter</artifactId>
            <version>${onde.version}</version>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter</artifactId>
        </dependency>
    </dependencies>
</project>
```

`src/main/resources/application.yml`:
```yaml
onde:
  signing:
    type: software
    key-path: ${HOME}/onde-quickstart/keys/producer-key.pem
  store:
    mode: embedded
    embedded-data-dir: ${HOME}/onde-quickstart/data
  runtime-mode: REFLECTION
spring:
  threads:
    virtual:
      enabled: true            # Java 21 Loom; Onde uses virtual threads for heavy call sites
logging:
  level:
    io.onde: INFO
```

`src/main/java/io/example/QuickstartApp.java`:
```java
package io.example;

import io.onde.protocol.event.OndeEvent;
import io.onde.sdk.annotations.OndeConsumer;
import io.onde.sdk.annotations.OndeProducer;
import io.onde.sdk.annotations.Ordering;
import io.onde.sdk.pro.producer.EventProducer;
import io.onde.sdk.pro.runtime.OndeRuntime;
import io.onde.store.producer.ProducerContext;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.security.KeyPair;

@SpringBootApplication
public class QuickstartApp {

    public static void main(String[] args) {
        SpringApplication.run(QuickstartApp.class, args);
    }

    @Bean
    ProducerContext producerContext(@org.springframework.beans.factory.annotation.Value("${onde.store.embedded-data-dir}")
                                    String dataDir,
                                    java.security.KeyPair kp) throws java.io.IOException {
        return ProducerContext.open(
            Path.of(dataDir).resolve("payments"),
            "payments", 0, 64L * 1024 * 1024, kp);
    }

    @Bean
    EventProducer eventProducer(ProducerContext ctx) {
        return EventProducer.wrap(ctx);
    }

    @Component
    public static class PaymentService {

        private final EventProducer producer;

        public PaymentService(EventProducer producer) {
            this.producer = producer;
        }

        @OndeProducer
        public void recordPayment(byte[] payment) throws java.io.IOException {
            // F-STORE-QUERY-ERGONOMICS item 1: eventType makes this event queryable
            // via QueryByEventType on the F1 surface.
            producer.write()
                .payload(payment)
                .eventType("payment.processed")
                .send();
        }
    }

    @Component
    public static class PaymentAuditor {

        @OndeConsumer(from = "payments", ordering = Ordering.CHAIN)
        public void onPayment(OndeEvent event) {
            System.out.println("audit: " + new String(event.payload()) + " @ hlc=" + event.hlc());
        }
    }

    @Bean
    CommandLineRunner generatePayments(PaymentService payments) {
        return args -> {
            for (int i = 0; i < 5; i++) {
                payments.recordPayment(("payment-" + i + ":$" + (100 * (i + 1))).getBytes());
            }
            System.out.println("5 payments recorded — check ~/onde-quickstart/data/");
        };
    }
}
```

---

## Step 4 — Run it (~5 min)

```bash
cd ~/onde-quickstart
mvn -q spring-boot:run
```

Expect output similar to:
```
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

... [Spring Boot startup logs] ...
audit: payment-0:$100 @ hlc=...
audit: payment-1:$200 @ hlc=...
audit: payment-2:$300 @ hlc=...
audit: payment-3:$400 @ hlc=...
audit: payment-4:$500 @ hlc=...
5 payments recorded — check ~/onde-quickstart/data/
```

The 5 audit lines print *during* the application startup — Onde's
`@OndeConsumer` and `@OndeProducer` are wired automatically by the
Spring starter's `OndeBeanPostProcessor`.

After the app exits, the producer chain is persisted in
`~/onde-quickstart/data/payments/`. RocksDB CAS state lives under
`cas/`; Chronicle Queue segments live under `segments/`.

---

## Step 5 — Verify the chain (~5 min)

Use the open-source `onde-verify` CLI to produce a `.owp` of these
events and verify them. (At v0.1.0 the simpler path is the embedded
verifier — the full Witness-based proof generation requires the Onde
Witness binary, covered in
[`quickstart.md`](quickstart.md) Option 3.)

For now, inspect with the existing query helpers:
```bash
cd ~/projects/onde-cli
mvn -q -DskipTests package
java -jar target/onde-cli-*.jar query \
  --data-dir ~/onde-quickstart/data/payments \
  --producer payments \
  --type "payment.processed" \
  --json
```

Expect a JSON array of 5 event hashes. Item 1 (eventType propagation)
is what makes this query succeed; without it the array would be empty
because the `cf_type_time` index would have no entries.

---

## Step 6 — Next steps (~5 min)

You now have a working producer + consumer + queryable chain. Where to
go from here:

| Goal | Pointer |
|---|---|
| Add full Witness-generated `.owp` proofs | `onde-witness/examples/sales-demo/` |
| Query with the fluent SDK client (Item 2, follow-up) | `onde-store/docs/query-api.md` and the SDK's `OndeQueryClient` (when shipped) |
| Multi-party signing (M-of-N) | Annotate co-signer beans with `@MultiPartySigner(alias = "...")` (item 15) and declare on `@OndeProducer` |
| Production deployment | `onde-store/docs/deployment.md` + `operations.md` |
| Custom payload types (Protobuf, JSON) | `PayloadCodec<T>` SPI (item 5, follow-up) |
| Async/reactive callers | Spring starter README "Virtual threads and reactive callers" (item 6) |
| Cluster operations | `onde-cli cluster status` (item 11, follow-up) |

---

## Troubleshooting

**Symptom:** `QueryByEventType` returns empty after writing events.
**Cause:** Pre-item-1 SDK didn't propagate `eventType` through the
builder. **Fix:** Ensure your `onde-sdk-java-pro` is at commit
`76c81b5` or later (`feat(sdk): eventType propagation through
WriteRequestBuilder`).

**Symptom:** `Could not transfer metadata` warnings during `mvn install`.
**Cause:** GitHub Packages requires auth headers; metadata fallback is
to local cache. **Fix:** Confirm you've run `mvn install` in dependency
order (protocol → core → pro → starter); local resolution succeeds
even when remote metadata 401's.

**Symptom:** `IllegalStateException: signing.key-path must point at...`
**Cause:** `application.yml`'s `key-path` doesn't resolve. **Fix:**
Use absolute paths (the example uses `${HOME}/...` which Spring resolves
at runtime).

**Symptom:** Bean factory wire-failure for `MultiPartySignerRegistry`.
**Cause:** Spring couldn't find the registry's `ApplicationContext`
dependency. **Fix:** Auto-wired by item 15's `@Bean
ondeMultiPartySignerRegistry` — present in starter versions including
`45eb5dd` and later.

---

## Pinned versions for reproducibility

This guide validated against:
- `onde-protocol@6478c23+`
- `onde-sdk-java@<core release>`
- `onde-sdk-java-pro@53831f3` (after item 6 SDK side)
- `onde-sdk-java-pro-spring-boot-starter@45eb5dd` (after items 6+12)
- `onde-cli@<latest>` (CLI side commands)

If commands fail on a newer revision, file an issue with the actual
output and the git rev of each repo so the doc can be re-pinned.

This is F-STORE-QUERY-ERGONOMICS item 16. The 5-minute browser
quickstart at [`quickstart.md`](quickstart.md) remains the lighter
on-ramp; this doc is the deeper path for developers ready to write
their own producer code.
