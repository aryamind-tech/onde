# Operator Stage Execution Playbook — Onde v0.1.0 Launch

Compiled 2026-05-11. Covers Stages C through F (everything after the
Claude-Code-driven Stages A and B). This is operator-driven work; no
prompt to hand to Claude Code. Treat as a sequenced checklist.

---

## Quick-glance status

- ✅ Stage A: Decisions + infrastructure + push (complete)
- ✅ Stage B: Infrastructure staged (license issuer, R2 workflows,
  telemetry receiver, pilot form backend, soak environment, all
  workflows ready)
- ⏳ **Stage C: Validation testing** ← you are here
- ⏳ Stage D: Customer-facing readiness (parallel with late C)
- ⏳ Stage E: GA RELEASE (irreversible)
- ⏳ Stage F: Launch announcement + first pilot

---

## On the question: are full integration tests useful as a final audit?

**Short answer: yes, but the term "integration tests" is ambiguous and
the answer depends on which kind.**

There are three distinct things people mean by "full integration tests
as final audit":

### 1. End-to-end scenarios on a single laptop (IntelliJ runs)

**Useful: VERY.** This is the highest-ROI activity remaining. It's
not redundant with anything else. Reasons:

- The audit cycle proved correctness of individual components and the
  cross-impl harness (28/28 three-way agreement).
- K8s integration tests prove the container-deployed path.
- Soak tests prove sustained-load behavior.
- Performance benchmarks prove throughput numbers.
- **Nothing proves a developer can sit down with the published
  artifacts + docs and actually get the system running in a realistic
  workflow.**

The class of bugs this catches:
- README quickstart steps that no longer match reality
- Default config that's correct but surprising
- Error messages that are technically right but unhelpful
- Missing prerequisite mentioned nowhere in docs
- Spring starter that auto-configures but doesn't behave intuitively
- CLI argument syntax that's documented one way but works another

You won't find architectural bugs here. You'll find the friction that
makes first-customer onboarding painful. This is the audit you
genuinely haven't done yet.

**Estimated effort: 3-5 hours one-time.** Capture findings in
LAPTOP_RUN_NOTES.md. Triage after: critical fix before pilot, friction
items v0.1.1 backlog.

### 2. Cross-component integration scenarios

**Useful: MODERATELY.** Examples: producer SDK → Witness pipeline →
verify chain; Witness → S3 archive → forensic verify weeks later;
multi-party signing with two producers + one consumer.

Most of these are already exercised by:
- Cross-impl harness 28/28 fixtures (verifier-path correctness)
- K8s 10.06 test plan manifests (producer → Witness → verify)
- Soak scenarios (sustained pipeline behavior)
- F-16 / F-17 / F-18 closures (specific feature wiring)

What's NOT exercised:
- Spring Boot starter consumer subscribing to producer events through
  Witness archive, verifying entire chain end-to-end
- Multi-party scenario with the actual @OndeMultiPartyProducer
  annotation (D49)
- Aggregation runtime with real correlation keys over hours of input
- Time-anchor verification through TSA + WASM verifier replay

These are mostly subsumed by the laptop run if you exercise them as
scenarios. Don't make them a separate test suite — make them part of
the laptop run plan.

### 3. Final code-audit / dependency-audit sweep

**Useful: LOW.** The methodology audit ran three cycles (F-16, F-17,
F-18, F-19) and surfaced the structural anti-pattern. The
comprehensive 09.07.6 audit covered codecs, SPIs, config fields,
lifecycle hooks, schema hashes, CLI subcommands, and test-only
callers. Running another structural audit now would mostly re-find
what the prior cycles found.

What MIGHT be worth (each one 30-60 min, low expected yield):
- Dependency CVE scan via `mvn dependency:tree` + cross-reference
  against NVD/OSV — catches known vulnerabilities in transitive deps
- License compliance scan via `mvn license:check` — confirms all
  transitive deps have compatible licenses (Apache 2.0 for open
  layer; whatever is acceptable for commercial layer)
- Static analysis pass via SpotBugs / SonarQube on the production
  source — catches low-severity bugs that don't fail tests

**Honest recommendation: skip dedicated audit; trust the prior
audit cycle plus reactive triage from real-environment failures.**

### My honest recommendation

For the laptop-run question specifically: **yes, do it. Treat it as
the final pre-launch validation pass.** It's not redundant with K8s
testing or soak testing or performance benchmarking; it catches a
different bug category (developer-experience and documentation drift).

For dedicated "final audit" beyond the laptop run: **no, skip.**
Diminishing returns. Better to launch and let real customer feedback
surface what matters than spend another week looking for theoretical
bugs.

---

## Stage C — Validation testing (gates Stage E GA release)

All four items must complete before Maven Central GA promotion. Order
shown is recommended sequencing; some items run in parallel.

### C.1 — Laptop run (IntelliJ exercises) — DO THIS FIRST

**Why first**: surfaces friction that affects every downstream stage.
Better to discover "Spring starter has a confusing default" before K8s
testing, soak testing, and customer onboarding playbook lock-in.

**Setup**:
- WSL/Linux desktop or VM with 8+ GB RAM
- IntelliJ IDEA Ultimate preferred (Spring Boot run-config support);
  Community works for Exercises A–C
- `/home/othman/projects` is NOT a Maven project (no parent pom —
  intentional, so each Onde repo stays an independent git
  submodule-style root). To get one IntelliJ window across all
  four repos:
    1. File → Open → `/home/othman/projects/onde-verify/pom.xml`
       → "Open as Project" → trust project.
    2. In the Maven tool window (right gutter), click `+` ("Add
       Maven Project") and select each of:
         /home/othman/projects/onde-witness/pom.xml
         /home/othman/projects/onde-store/pom.xml
         /home/othman/projects/onde-sdk-java/pom.xml
         /home/othman/projects/onde-sdk-java-pro-spring-boot-starter/pom.xml
       Each shows up as a "Linked Maven Project" — sibling root,
       not child module. No wrapper pom needed.
    3. Sync (the elephant icon). All four roots now share one
       Project view, one Run Configurations picker, one indexer.
  Alternative if you'd rather keep them separated: open each repo
  in its own IntelliJ window. Run Configurations still work the
  same; you just alt-tab between windows instead of switching
  configs in one picker.
- Project SDK: JDK 21 (Project Structure → SDKs; the IntelliJ-managed
  one is fine — no `JAVA_HOME` juggling)
- Local Kafka via docker-compose (single broker, no auth, no SSL).
  Bring it up from a Terminal tool window inside IntelliJ so logs
  stay co-located.
- LAPTOP_RUN_NOTES.md open in a split editor for friction capture

**Run-configuration discipline for all four exercises**:
- Use Run → Edit Configurations to create named configs; do NOT
  build jars and shell out to `java -jar`. The point of this pass
  is to exercise the developer experience an IDE user would have.
- Store configs under each module's `.idea/runConfigurations/`
  (Edit Configurations → check "Store as project file") so they
  survive across IntelliJ restarts and are visible in
  LAPTOP_RUN_NOTES.md citations.
- For every config, fill in: Main class, Module classpath, Working
  directory (set to the module root, not the project root), VM
  options, Program arguments, Environment variables. Capture
  surprises about which of those needed non-default values — that
  IS the friction signal.
- Prefer IntelliJ's hot-reload + debugger over restart cycles:
  attach the debugger from the start, set breakpoints in the
  pipeline boundary classes (`OwpFileReader`, `WitnessServer`
  startup, `OndeRuntime.invokeProducer`) and step through the first
  real event. The audit verified correctness; this pass is about
  noticing what's hard to observe.

**Four exercises** (~3-5 hours total):

**Exercise A — Verify .owp fixtures from IntelliJ (~30 min)**
```
CLI surface at v0.1.0 (confirmed via recon — see
/tmp/verify-cli-recon.md for full citations):
- The ROOT command `OndeVerifyCli` IS the .owp verifier. It takes
  the .owp path as a positional argument (OndeVerifyCli.java:77-81)
  and orchestrates OwpFileReader.read() → OwpVerifier.verify() →
  text/JSON render → exit code (0=VERIFIED / 1=FAILED /
  2=USAGE / 3=FILE_ERROR). No `verify` subcommand prefix.
- The sibling subcommand `verify-content` (VerifyContentCommand.java)
  handles a different path: verifying a single ContentRef by
  (uri, hash, size, content-type).

Goal: validate one valid .owp fixture, see it pass; validate a
tampered fixture, see it fail with the expected axis + attribution.
Drive it from the IDE — both as a CLI Run Configuration and as a
JUnit test, since each surfaces different DX signals.

Path 1 — Application Run Configuration on the root command:
  Run Configuration: Application
    Name:           OndeVerify — valid V01
    Main class:     io.onde.verify.cli.OndeVerifyCli
    Module:         onde-verify.main
    Working dir:    $MODULE_WORKING_DIR$
    Program args:   /home/othman/projects/onde-verify-python/\
                    tests/corpus/valid/V01-vector-a-genesis-single-leaf.owp
                    (just the path — NO `verify` prefix)
    VM options:     -ea
                    (add --verbose / --json / --strict to Program
                     args as you want richer output)

  Duplicate (right-click → Copy Configuration):
    Name:           OndeVerify — tampered T05
    Program args:   /home/othman/projects/onde-verify-python/\
                    tests/corpus/tampered/T05-header-byte-flip.owp

  Run each from the toolbar picker. IntelliJ shows the exit code
  in the Run window (0 for V01, 1 for T05). Add --json to one
  config to compare the structured renderer's output against the
  human-readable text renderer.

Path 2 — JUnit smoke under onde-verify (faster iteration):
  An existing OwpVerifierTest (src/test/java/io/onde/verify/
    OwpVerifierTest.java) already exercises the API path with
    hand-crafted fixtures and asserts on attribution axis. It
    does NOT iterate the corpus at onde-verify-python/tests/corpus/.

  Optional 10-minute addition: create FixtureSmokeTest.java in
  the same package — @ParameterizedTest over the corpus dirs:
      /home/othman/projects/onde-verify-python/tests/corpus/valid/
      /home/othman/projects/onde-verify-python/tests/corpus/tampered/
  Read each via OwpFileReader.read(path), verify via
  OwpVerifier.verify(file), assert valid/* → Result.VERIFIED,
  tampered/* → Result.FAILED + a check() that matches the
  filename's failure hint.

  Run from the gutter ▶. Per-fixture green/red is the fastest
  regression signal and the test ships as a regression repro.

Path 3 — verify-content subcommand (different code path):
  Run Configuration: Application
    Name:           OndeVerify — verify-content smoke
    Main class:     io.onde.verify.cli.OndeVerifyCli
    Module:         onde-verify.main
    Working dir:    $MODULE_WORKING_DIR$
    Program args:   verify-content --uri <uri-from-a-known-ref> \
                    --hash <sha256-hex> --size <bytes> \
                    --content-type application/onde.witness.v1 \
                    --verbose
    VM options:     -ea

  Pull a real (uri, hash, size) triple from a fixture's content
  references (cheapest: print one from inside Path 2's test and
  paste it). Exit codes: 0=VERIFIED / 1=mismatch / 2=usage /
  3=resolver.

Look for (capture in LAPTOP_RUN_NOTES.md as you go):
- Root command text/JSON output: does it communicate WHAT was
  verified in a form a pilot operator (not a developer) could
  read? renderText lives in OndeVerifyCli.java:316-381.
- Does the FAIL report point at the right axis + attribution
  for each tampered T0x? Compare against OwpVerifierTest's
  attribution assertions for shape.
- Are OwpParseException / IOException messages helpful for
  someone unfamiliar with .owp, or do they leak internal field
  names from the parser?
- verify-content CLI: error messages on mismatch — actionable?
- Did any IntelliJ config field surprise you (test working dir
  defaults to module root vs project root, classpath scope,
  VM option propagation)?

```

**Exercise B — Witness local with docker-compose Kafka (~60-90 min)**
```
Goal: run Witness locally from IntelliJ, point at local Kafka,
produce events, get a .owp out, verify it via the Exercise A
config. All driven by Run Configurations; no packaged jar.

Pre-step (IntelliJ Terminal tool window):
  cd /home/othman/projects/onde-witness/deploy/local
  docker-compose up -d kafka

Run Configuration: Spring Boot (Ultimate) OR Application (Community)
  Name:           Witness — local
  Main class:     io.onde.witness.server.WitnessServerApplication
  Module:         onde-witness.witness-server.main
  Working dir:    $MODULE_WORKING_DIR$
  Active profiles: local        (Ultimate field; Community: set
                                 -Dspring.profiles.active=local in
                                 VM options instead)
  VM options:     -ea
                  -Dspring.profiles.active=local
                  -Dlogging.level.io.onde=DEBUG
                  -Xmx2g
  Environment:    KAFKA_BOOTSTRAP_SERVERS=localhost:9092
                  ONDE_WITNESS_OUTPUT_DIR=$MODULE_WORKING_DIR$/var/owp
                  (override whatever the local profile expects;
                   document any surprise in LAPTOP_RUN_NOTES.md)
  Before launch: + Run External Tool → `docker-compose ps` to
                 confirm kafka is up before Witness boots (saves
                 the "why did it crash on startup" cycle)

Run in Debug mode (Shift+F9). Set breakpoints in the Witness
startup path and the first event handler so the first event
through the pipeline gives you a visible "it works" moment.

Produce events:
- Option 1: Terminal tool window → kafka-console-producer
- Option 2 (preferred — keep it inside IntelliJ): add a tiny
  @Test method under onde-witness/witness-server/src/test/java
  that uses KafkaTemplate to send 10-100 events to the configured
  topic. Run it via the gutter ▶. This is the IntelliJ-native
  way and it also lives in source control as a repro.

Stop Witness via the red ■ in the Run window (sends SIGTERM →
exercises clean shutdown). Locate the .owp under
ONDE_WITNESS_OUTPUT_DIR, then run the Exercise A config (Program
args: verify <that path>) to verify it.

Look for:
- Is the default config sensible or does it require many overrides?
- Are startup logs reassuring or alarming?
- Does Witness handle Kafka unavailability gracefully? (Test by
  stopping kafka, re-running the config — what's the failure mode?)
- Is the .owp output path obvious or buried?
- Time anchoring: does the bundled-default notice fire as expected?
- Does the IntelliJ "Endpoints" tool window (Ultimate) usefully
  surface what Witness exposes?
```

**Exercise C — Store + SDK @OndeProducer (~90-120 min)**
```
Goal: run Store standalone in IntelliJ, then exercise
@OndeProducer through a JUnit test inside the SDK module —
no separate Maven project scaffolding, no jar packaging.

Run Configuration: Application
  Name:           Store — local
  Main class:     io.onde.store.OndeNodeMain
  Module:         onde-store.store-server.main
  Working dir:    $MODULE_WORKING_DIR$
  VM options:     -ea
                  -Dlogging.level.io.onde=INFO
                  -Donde.store.grpc.port=50051
                  -Donde.store.data-dir=$MODULE_WORKING_DIR$/var/store
                  -Xmx2g
  Environment:    (any local-mode toggles the store-server expects;
                   capture missing-default surprises)

Run in Debug mode. Then drive the SDK side from a JUnit test
rather than a fresh Maven project:

1. Open onde-sdk-java in the same IntelliJ window.
2. Create onde-sdk-java/src/test/java/io/onde/sdk/smoke/
   ProducerSmokeTest.java — a small @Test that:
   - Boots OndeRuntime pointing at localhost:50051
   - Calls a @OndeProducer-annotated method 100 times in a loop
   - Records latency per call into a simple histogram (or just
     Stopwatch around the loop)
3. Run it via the gutter ▶. IntelliJ resolves the Pro classpath
   from the module's pom; you do NOT scaffold a separate project.
4. Use the Exercise A config to verify the resulting chain by
   passing the chain's exported .owp path as a program arg.

If you prefer a CLI-shape exercise instead of @Test, add a
second Application Run Config:
  Name:           SDK — produce-loop smoke
  Main class:     io.onde.sdk.smoke.ProducerSmokeMain  (write it)
  Module:         onde-sdk-java.main
  VM options:     -Donde.store.url=localhost:50051
                  -Donde.producer.id=test-producer
                  -Donde.producer.topic=test-events
                  -Donde.producer.count=100

Look for:
- Annotation requires what fields? Discoverable from IDE
  autocomplete + javadoc, or do you have to grep source?
- What happens if producerId conflicts with an existing chain?
  (Re-run the test — does Store reject or append?)
- Is the chain visible somewhere customer-readable? Could a
  pilot operator inspect it without grep'ing the data-dir?
- Latency per produce call (the histogram / Stopwatch output):
  feels snappy or sluggish? Note p50 / p99 even informally.
- Does IntelliJ's debugger step cleanly from the @OndeProducer
  call site through the runtime into the Store RPC? If the
  stack trace is opaque, that's a DX bug worth a friction note.
```

**Exercise D — Spring Boot starter sample app (~60-90 min)**
```
Goal: exercise the Spring Boot starter through the EXISTING
SampleProducerApp that already ships under the starter's test
sources. No start.spring.io scaffolding, no fresh project —
just an IntelliJ Spring Boot Run Configuration.

Existing sample:
  onde-sdk-java-pro-spring-boot-starter/src/test/java/
    io/onde/sdk/pro/spring/sample/SampleProducerApp.java
  (already @SpringBootApplication with a @OndeProducer-annotated
   PaymentProducer and a @OndeConsumer-annotated PaymentConsumer)

Run Configuration: Spring Boot
  Name:           Starter sample — SampleProducerApp
  Main class:     io.onde.sdk.pro.spring.sample.SampleProducerApp
  Module:         onde-sdk-java-pro-spring-boot-starter.test
                  (test classpath — that's where the sample lives)
  Working dir:    $MODULE_WORKING_DIR$
  Active profiles: local
  VM options:     -ea
                  -Dspring.profiles.active=local
                  -Donde.store-url=localhost:50051
                  -Donde.producer-id=spring-test
                  -Donde.license.jwt=$CONFIG_DIR$/dev-license.jwt
                  (or whichever dev-license mechanism the starter
                   currently honors — capture if unclear)
                  -Dlogging.level.io.onde=DEBUG
  Environment:    SPRING_OUTPUT_ANSI_ENABLED=ALWAYS
  Enable JMX: ☑   (so IntelliJ's Endpoints tool window can introspect
                   /actuator/onde without you crafting curl commands)

Drive the producer either from:
- The IntelliJ HTTP Client (Tools → HTTP Client → Create Request
  in HTTP Client) hitting a REST endpoint you add to the sample,
  OR
- A @SpringBootTest in the same module that @Autowire-s the
  PaymentProducer and calls processPayment(...) in a loop.

Verify the resulting chain via the Exercise A config (point at
the .owp the starter writes through Store).

Look for:
- Did auto-configuration actually fire? Spring's startup banner
  in the IntelliJ Run window — does it say "Onde initialized"?
- /actuator/onde — what does the IntelliJ Endpoints tool window
  (Ultimate) show? If you have to curl it manually that's friction.
- License JWT validation: where does the test JWT come from for
  dev without a real license? If the answer is "read this 200-line
  doc", that's a DX bug.
- Spring shutdown via the Run window's ■: do producer.suspended
  events emit per F-16? Watch the log in the Run window;
  re-run Exercise A's verify on the resulting .owp to confirm
  the chain closed cleanly.
- Hot-reload story: edit SampleProducerApp, hit Build → Build
  Project (Ctrl+F9) while running — does devtools restart fire?
  Or do you have to stop/start? That's a pilot DX signal.
```

**Output**: LAPTOP_RUN_NOTES.md with structured friction inventory:

```markdown
## Critical (fix before pilot)
- [ ] [item 1 with repro steps]

## Friction (v0.1.1 backlog)
- [ ] [item 2]

## Documentation gaps
- [ ] [item 3]

## What worked well (keep these)
- [ ] [item 4]
```

After laptop run, decide which critical items to fix before
continuing. Most will be docs/config; deeper bugs are rare given the
audit cycle.

### C.2 — K8s integration tests (Rancher Desktop, ~90 min run)

Already documented at `onde-witness/docs/test-plans/k8s-rancher/`.
Execute per that README; capture real outputs to replace placeholder
fixtures in `expected-output/`.

Prerequisites:
- Rancher Desktop installed and running
- License JWT issued via aryamind-tech/onde-license-issuer
  (workflow_dispatch with customer_id=ci-test, tier=ci-pilot)
- LATEST_BUILD_RUN_ID secret bound for the CI workflow's image fetch

Run locally first, then trigger the workflow in CI once green.

### C.3 — Performance benchmarks (real hardware, ~3-4 hours)

Already shipped in onde-protocol/src/jmh/, onde-store/benchmarks/,
onde-witness/benchmarks/. Run per `onde/docs/performance.md`.

Output: replace placeholder numbers with real measurements. Commit
the baseline JSON to `onde-protocol/benchmarks/baseline/`.

Watch for: any number significantly worse than the indicative
placeholders. Investigate root cause; fix or document.

### C.4 — Soak test runs (24h minimum, 72h ideal)

Environment staged at `onde/docs/test-plans/soak/`. Execute scenario
01 (24h baseline) at minimum; scenario 02 (restart recovery at 128
MiB segment upper bound) is the F-7 deferral validation.

Prerequisites:
- Dedicated soak host (not your laptop; can be a small VPS, Hetzner
  cloud server, or spare workstation)
- Prometheus + Grafana docker-compose running
- Network egress allowlisted for FreeTSA + DigiCert (TSA cadence
  scenario)

**Minimum acceptable**: scenario 01 24h baseline + scenario 02
restart recovery. Both must pass thresholds in
`expected-metrics/thresholds.yml`.

**Recommended pre-pilot**: scenarios 01 (72h) + 03 (disk pressure)
+ 04 (TSA cadence) + 05 (segment rotation).

If any scenario surfaces a real bug, fix before continuing to Stage
E. Probably zero real bugs given the audit cycle; possibly some
config tuning surfaces.

### C.5 — Sonatype Central Portal setup + RC1 dry-run (~2-3 hours +
1-3 day account verification wait)

**Account creation**:
1. Register at `https://central.sonatype.com/`
2. Verify email
3. Claim namespace `ma.aryamind.onde` (or `io.onde` if you have the
   domain by then)
4. Verify domain ownership via DNS TXT record (24-48 hour
   propagation typical)
5. Generate user token (Settings → User Token → Generate)

**GitHub secrets binding** (in onde-protocol, onde-sdk-java,
onde-verify):
```bash
gh secret set OSSRH_TOKEN_USER --repo aryamind-tech/onde-protocol
gh secret set OSSRH_TOKEN_PASSWORD --repo aryamind-tech/onde-protocol
gh secret set GPG_PRIVATE_KEY --repo aryamind-tech/onde-protocol \
    < <(gpg --armor --export-secret-keys 4E31F70388F04EA8)
gh secret set GPG_PASSPHRASE --repo aryamind-tech/onde-protocol

# Repeat for onde-sdk-java and onde-verify
```

**RC1 dry-run**:
1. Go to onde-protocol Actions tab
2. Run workflow: maven-central-deploy.yml
   - version: 0.1.0-RC1
   - dry_run: true
3. Watch workflow complete
4. Log into central.sonatype.com → Deployments
5. Inspect the staged 0.1.0-RC1 artifacts
6. Click DROP (not Release)
7. Repeat for onde-sdk-java and onde-verify

This proves the pipeline works without committing to a release. If
anything fails, fix and re-run RC1 (RC2, RC3, ...). When clean,
ready for Stage E.

---

## Stage D — Customer-facing readiness (parallel with late Stage C)

These can run while Stage C is in progress. None gates GA except
that the marketing site should be live before launch announcement.

### D.1 — Domain registration

Decide: `onde.io` if available (~$30-60/year via Namecheap, Porkbun,
Cloudflare Registrar), `aryamind.ma/onde` as fallback.

If `onde.io` taken: try `onde.dev`, `onde.app`, or rely on
`verify.aryamind.ma` as the public face.

### D.2 — Cloudflare account + DNS + R2 bucket

1. Cloudflare account (free tier sufficient)
2. Add domain (DNS hosting)
3. Create Pages project pointing at onde site repo
4. Generate API token scoped to Pages + DNS
5. Create R2 bucket `aryamind-onde-releases`
6. Generate R2 credentials (access key + secret)

**Secret bindings**:
```bash
# For verify.aryamind.ma deploy
gh secret set CLOUDFLARE_API_TOKEN --repo aryamind-tech/onde-verify-wasm
gh secret set CLOUDFLARE_ACCOUNT_ID --repo aryamind-tech/onde-verify-wasm

# For release storage
gh secret set R2_ACCESS_KEY_ID --repo aryamind-tech/onde-witness
gh secret set R2_SECRET_ACCESS_KEY --repo aryamind-tech/onde-witness
gh secret set R2_ACCOUNT_ID --repo aryamind-tech/onde-witness
# Repeat for onde-store
```

### D.3 — Marketing site Phase 1 deployment

1. Logo SVG (operator creative; or commission ~$200-500 via Fiverr/99designs)
2. Founder photo for about page + press kit
3. Favicon (derive from logo)
4. Pages deployment via the staged workflow
5. Verify all 4 Phase 1 pages render (index, verify, about, contact)
6. SendGrid account (free tier 100 emails/day sufficient) for pilot
   inquiry form backend
7. Bind SENDGRID_API_KEY secret

**Don't post launch announcements yet.** Site is ready but the
announcement is Stage F.

### D.4 — Legal review + business operations

These take longest in wall-clock time; start early.

1. **MSA / SoW / License Terms / DPA** — engage Moroccan/EU
   commercial lawyer. Cost: ~€1,500-3,000 one-time for the template
   set. Time: 2-4 weeks back-and-forth.
2. **E&O insurance** — solo consultant E&O via Hiscox or local
   broker. Cost: ~€200-500/year. Time: 1-2 weeks underwriting.
3. **Bank account ready** for receiving customer payments (SARL
   account at Attijariwafa / BMCE / etc. — probably already done).
4. **Tax registration** for Aryamind SARL with IS / IR — probably
   already done.

### D.5 — Warm-network outreach list

Build before announcement. Categories per S20:
- Forensic accounting firms (BDO, Mazars, regional French firms)
- Regulated financial services architects (asset managers,
  insurance, payment institutions)
- Pharma supply-chain leads (Sanofi, Roche, regional French)
- Legal-tech founders (your network via LinkedIn)
- GovTech procurement contacts (French national + EU)

Aim for 20-30 named contacts. Don't message yet; queue for Stage F.

---

## Stage E — GA RELEASE (irreversible final step)

Execute only when ALL Stage C items are GREEN.

1. **Confirm validation gates passed**:
   - LAPTOP_RUN_NOTES critical items resolved
   - K8s integration tests green
   - Performance benchmarks within acceptable thresholds
   - Soak scenarios 01 + 02 (minimum) passed thresholds
   - Sonatype RC1 dry-run successful and dropped

2. **Final pre-launch checklist sweep**:
   - Open `onde/docs/pre-launch-checklist.md`
   - Walk every item, verify GREEN
   - Note any unresolved → STOP, do not proceed

3. **Maven Central GA promotion** (per repo, in order):
   - onde-protocol first (foundation)
   - onde-sdk-java second
   - onde-verify third

   Per repo:
   ```
   1. Actions → maven-central-deploy.yml → Run workflow
      - version: 0.1.0
      - dry_run: false
   2. Wait for workflow complete (~5-10 min)
   3. Log into central.sonatype.com → Deployments
   4. Inspect 0.1.0 staging
   5. Click RELEASE (irreversible)
   6. Wait ~10-30 min for repo.maven.org sync
   7. Verify resolvability from a fresh Maven project:
      mvn dependency:get \
        -Dartifact=ma.aryamind.onde:onde-protocol:0.1.0
   8. Wait ~4 hours for search.maven.org sync
   ```

4. **Spec tag promotion** (after all 3 repos released):
   ```bash
   cd /home/othman/projects/onde
   git tag -s spec-v3.0 -m "Onde technical spec v3.0 — initial launch baseline"
   git push origin spec-v3.0
   ```

5. **Cosign verification check** (post-GA):
   - Pull a Witness or Store container image from GHCR
   - Run customer verification command
   - Confirm signature validates via Sigstore transparency log

---

## Stage F — Launch announcement + first pilot outreach

After Stage E confirmed and 4-hour search.maven.org sync verified.

### F.1 — Launch announcement (staggered over 24-48h)

**Day 1 (morning, your timezone)**:
- LinkedIn post (French + English) — your primary professional network
- Blog post live at `aryamind.ma/blog` or `onde.io/blog` (already
  staged in onde/site/blog/)

**Day 1 (afternoon)**:
- Hacker News submission (Show HN: Onde — cryptographic event
  verification)
- Be available to respond to comments for 4-6 hours

**Day 2**:
- Lobste.rs submission (if karma allows)
- r/programming (be respectful of self-promotion rules)
- r/java, r/devops, r/cryptography (relevant subreddits)

**Day 3+**:
- Direct outreach via warm network (D.5 list)
- Personalized message, not blast

### F.2 — First pilot kickoff

Use the customer onboarding playbook at
`onde/docs/customer-success/`. Stages: Discovery → Qualification →
Proposal → Contract → Kickoff → Deployment → Validation → Wrap-up
→ Conversion.

First pilot likely 4-8 weeks elapsed from first contact to signed
contract. First deployment 2-4 weeks after contract signature.

---

## Stage G — Post-launch operational

After first pilot lands.

### G.1 — Per-customer time-anchoring TSA configuration

Per pilot, help customer pick appropriate TSA (EU national, DigiCert
EU, Sectigo). Configure `timeAnchoring.tsaUrl` override before
go-live. Air-gapped customers need internal TSA.

### G.2 — Documentation iteration

After 2-3 pilot engagements, refresh:
- Deployment guide (network/IAM/storage assumptions)
- Operations runbook (procedures exercised under real stress)
- Observability docs (which alerts fire usefully)
- Onboarding playbook (stakeholder mapping reality)

### G.3 — Deferred-finding revisit

- F-7: revisit only if pilot customer surfaces producer-restart
  latency concern
- Future audit cycle: as v0.1.x features land, re-run the 09.07.6
  comprehensive wiring audit

---

## Realistic calendar

If you have ~10 hours/week for Onde (LEAPILOT continues):

- **Weeks 1-2**: Stage C laptop run + K8s tests + performance + soak
  prep
- **Weeks 3-4**: Stage C soak runs + Sonatype account + RC1 dry-run
- **Weeks 4-5**: Stage D (parallel) — domain, Cloudflare, marketing
  site, legal review starts
- **Week 5-6**: Legal review completes; warm-network list built
- **Week 6-7**: Stage E GA release + Stage F launch announcement
- **Week 7+**: First pilot conversations begin (Stage F.2)

If you have full-time bandwidth for 2 weeks: launch in ~3 weeks
(legal review is the bottleneck regardless).

If pilot conversations move fast: first pilot signed ~12 weeks after
GA. Realistic first pilot deployment: 16-20 weeks after GA.

---

## When to come back to Claude Code

You'll likely surface 3-8 issues during Stages C-D that need code
work:

- Laptop run friction → small fix prompts
- K8s test surfacing config bug → fix prompt
- Soak run surfacing latent leak → investigation + fix prompt
- Performance benchmark below threshold → investigation prompt
- Sonatype rejection (namespace, signing, metadata) → config prompt
- Pilot customer's first integration question → docs refinement
  prompt

Each is 30 min to 2 hours of Claude Code work. Reactive, not
planned. Hold Claude Code in standby until you have a specific
friction to address.

The audit cycle is done. The infrastructure is staged. The launch
mechanics are documented. What's left is execution.

---

## One honest framing worth holding

You're moving from "engineering velocity" to "operator velocity."
These are different speeds. AI-assisted engineering compressed 6
months of work into ~3 months. AI doesn't compress legal review,
DNS propagation, Sonatype account verification, or customer pilot
conversations the same way.

The remaining work is the work it is. It takes the calendar it
takes. The thing to optimize now is **not skipping validation
steps under launch pressure.** Every Stage C item exists because
its absence is a real risk class. The temptation will be to launch
without one of them ("soak is just a 24h wait, customers will
forgive a memory leak we discover at week 4"). Don't.

The audit's most important methodology lesson — codec exists ≠
feature wired — generalizes here too: **infrastructure staged ≠
infrastructure validated.** Workflows ready to run aren't
substitutes for workflows that have actually run cleanly under
realistic load.

Trust the staged work. Validate before promotion. Launch when
genuinely ready.
