---
name: Meta-Audit D13 — License and packaging hygiene
description: LICENSE files, pom.xml license declarations, META-INF bundling, third-party license audit
type: audit
---

# Meta-Audit Dimension 13 — License and packaging hygiene

## Recon performed

Time spent: ~25 min.

Commands:
- Enumerated LICENSE files across 11 repos (Apache 2.0 modules + commercial modules)
- Read each pom.xml `<licenses>` block for Apache 2.0 modules
- Inspected actual built jar contents: `unzip -l target/*.jar | grep META-INF/LICENSE`
- Checked for `NOTICE` files
- Cross-referenced top-level LICENSE filenames (`LICENSE`, `LICENSE.txt`, `LICENSE.md`)

## Shipped state

- **Top-level LICENSE files present in all 11 repos** (using filename variants `LICENSE`, `LICENSE.txt`, `LICENSE.md`).
- **Apache 2.0 modules:** `onde-protocol`, `onde-sdk-java`, `onde-verify`, `onde-verify-wasm`, `onde-verify-python` — confirmed Apache 2.0 in both top-level LICENSE and pom.xml `<licenses>` block.
- **Commercial modules:** `onde-store`, `onde-witness`, `onde-sdk-java-pro`, `onde-cli` — confirmed "ARYAMIND COMMERCIAL SOFTWARE LICENSE" header at top of LICENSE file. (onde-sdk-java-pro-spring-boot-starter uses LICENSE.md format — confirmed Aryamind commercial.)
- **NOTICE files present** for all 5 Apache 2.0 modules.
- **pom.xml `<licenses>` block** uses canonical `Apache License, Version 2.0` name + correct URL.

## Gaps surfaced

### Gap 13.1: HIGH — Apache 2.0 module jars do not bundle LICENSE in META-INF

**Location:** Verified by `unzip -l` against built jars:

- `onde-protocol-0.1.0-SNAPSHOT.jar` META-INF contents:
  - MANIFEST.MF
  - maven/ma.aryamind.onde/onde-protocol/pom.xml
  - maven/ma.aryamind.onde/onde-protocol/pom.properties
  - **NO LICENSE, NO NOTICE**
- `onde-sdk-java-core-0.1.0-SNAPSHOT.jar` — same shape, **NO LICENSE, NO NOTICE**.
- `onde-verify-0.1.0-SNAPSHOT.jar` (non-shaded) — same shape, **NO LICENSE, NO NOTICE**.

Maven Central's documentation states the artifact "must contain a license file." More precisely, the *binding* requirement is the pom.xml `<licenses>` block (which is satisfied). But the community-standard for Apache 2.0 distribution is to include `META-INF/LICENSE` and `META-INF/NOTICE` in each jar. Some auditing tools (Apache RAT, FOSSA, Black Duck) will flag the absence.

**Severity:** **High.** Multiple risks:
1. Some Sonatype Central Portal validations may reject the artifact.
2. Customer compliance scanners (FOSSA, Black Duck, Snyk Open Source) integrated into customer CI will flag "missing LICENSE in artifact" — a red flag for enterprise procurement.
3. Apache 2.0 §4 ("Redistribution") requires "you must give any other recipients of the Work or Derivative Works a copy of this License." Bundling LICENSE in the artifact is the canonical way to comply.

**Customer-impact:** Maven Central release may fail validation. Enterprise customers' open-source-license scanners flag the artifact. Compliance lead at a pilot customer sees the gap and questions release-engineering maturity.

**Effort to close:**
- A (15-30 min per repo × 5 modules = 1-2h): Add to each Apache 2.0 module's pom.xml a `<resources>` block that copies the top-level `LICENSE` and `NOTICE` into `META-INF/`. Or use the `maven-remote-resources-plugin` Apache pattern. Or simply copy to `src/main/resources/META-INF/LICENSE` and `src/main/resources/META-INF/NOTICE`.

```xml
<build>
  <resources>
    <resource>
      <directory>${basedir}</directory>
      <targetPath>META-INF</targetPath>
      <includes>
        <include>LICENSE</include>
        <include>LICENSE.txt</include>
        <include>NOTICE</include>
      </includes>
    </resource>
    <resource>
      <directory>src/main/resources</directory>
      <filtering>false</filtering>
    </resource>
  </resources>
</build>
```

- B (5 min per repo): Symlink/copy `src/main/resources/META-INF/LICENSE` from the top-level LICENSE. Mechanical.

**Proposed disposition:**
- Option 1 (close, A or B): Strongly recommended before any Maven Central deploy. Removes a real release-blocking risk.
- Option 2 (defer): Risk of release-day failure or post-publish compliance-scanner flagging.
- Option 3 (document only): N/A — this is a packaging fix, not a doc gap.

---

### Gap 13.2: No third-party license aggregation document

**Location:** No `THIRD_PARTY_LICENSES.md` or `licenses/` directory in any repo. No `mvn license:aggregate-third-party-report` artifact committed.

**Reality:** Each repo's pom.xml lists its direct dependencies. Transitively, the deployed jars depend on protobuf-java (BSD-3), bcprov-jdk18on (MIT with attribution), netty-shaded (Apache 2.0), Micrometer (Apache 2.0), RocksDB (Apache 2.0 + GPLv2 dual), etc. Customer compliance teams will ask for this list.

**Severity:** **Medium.** Enterprise customer procurement asks: "Give us a SPDX SBOM or an aggregated third-party license report." Today: Aryamind composes ad-hoc. The CycloneDX SBOM shipped per build (D5 recon) covers identification but not license-name extraction.

**Customer-impact:** Procurement / OSPO friction during pilot scoping.

**Effort to close:**
- A (1-2h): Add `mvn license:aggregate-third-party-report` to each Apache 2.0 module's release profile; commit the generated `target/site/aggregate-third-party-report.html` into `onde-protocol/docs/` (or similar). Per-release artifact, refresh every version bump.
- B (free): The CycloneDX SBOM already lists every dep + version. Customers can run their own license extraction against the SBOM. Document this in the customer-onboarding pack.

**Proposed disposition:**
- Option 1 (close, A): Recommended for enterprise procurement-friendliness.
- Option 2 (close, B): Cheap; defers to customer's SBOM tools.
- Option 3 (defer): Acceptable until first procurement-driven request.

---

### Gap 13.3: No dependency CVE check in CI

**Location:** No `org.owasp:dependency-check-maven` plugin invocation found in any pom.xml; no `dependency-check.yml` workflow.

**Reality:** Onde depends on bcprov-jdk18on, protobuf-java, netty, jackson, RocksDB, etcd-java, micrometer, etc. — common attack-surface deps with regular CVEs. Today: no automated CVE alerting; Othman manually upgrades when CVEs surface.

**Severity:** **Medium.** Enterprise customers will ask "do you scan dependencies for CVEs?" The honest answer today is "manually." That's not deal-killing but is procurement friction.

**Customer-impact:** Procurement / SecOps friction. A new CVE landing on a transitively-bundled lib means Aryamind discovers it via customer report or news cycle rather than CI.

**Effort to close:**
- A (4-8h): Add `dependency-check-maven` to each Apache 2.0 + commercial module's pom.xml; add a nightly workflow that runs it and opens GitHub issues on new CVEs above CVSS threshold. Initial setup includes baselining accepted CVEs (some are false positives or in-test-only deps).
- B (1-2h): Add Dependabot (GitHub-native, free) to each repo. Less rich than OWASP DC but zero infrastructure to run.

**Proposed disposition:**
- Option 1 (close, A): The right shape. ~half-day.
- Option 2 (close, B): Cheap minimum — turn on Dependabot. ~30min × 11 repos.
- Option 3 (defer): Acceptable until first CVE incident; then mandatory.

---

### Gap 13.4: No SPDX identifier in pom.xml `<licenses>` block

**Location:** Each Apache 2.0 module's pom.xml has:

```xml
<license>
  <name>Apache License, Version 2.0</name>
  <url>https://www.apache.org/licenses/LICENSE-2.0.txt</url>
  <distribution>repo</distribution>
</license>
```

No SPDX identifier (e.g., `<comments>SPDX-License-Identifier: Apache-2.0</comments>`).

**Severity:** **Low.** SBOM tooling and SPDX-aware scanners benefit from the explicit identifier. Without it, scanners infer the SPDX ID from the name string — works ~99% of the time but introduces brittleness.

**Effort to close:**
- A (5 min × 5 modules): Add `<comments>SPDX-License-Identifier: Apache-2.0</comments>` to each pom.xml.

**Proposed disposition:**
- Option 1 (close, A): Trivial polish.
- Option 2 (defer): Acceptable.
- Option 3 (document only): N/A.

## Dimensions not audited within D13

Within 25-min budget: did NOT inspect:
- WASM (`onde-verify-wasm`) Rust dependencies and their licenses — Rust ecosystem has its own license-checking via `cargo deny`
- Python (`onde-verify-python`) requirements.txt for license-compatibility (PyPI deps are typically MIT/BSD/Apache; collisions rare)
- License-header presence in every source file (Aryamind uses checkstyle with header rule — recon assumes this is enforced)
- onde-license-issuer Python script license handling

## Summary

D13 surfaces **1 High gap (13.1 — Apache 2.0 jars missing META-INF/LICENSE)** that is a 1-2h packaging fix and a real Maven Central release risk, **2 Medium gaps (13.2 third-party license report, 13.3 CVE scanning)** that are enterprise-procurement-friendliness gaps, and **1 Low gap (13.4 SPDX identifier)**.

Gap 13.1 is the dimension's standout finding and should be addressed before any Maven Central deploy. It is a release-blocker risk, not just a polish item.

Notable positive observation: licensing hygiene is otherwise clean — every repo has a LICENSE file, every Apache 2.0 module has pom.xml `<licenses>` correctly declared, NOTICE files exist for all open modules, the proprietary/open split is consistent across the codebase.
