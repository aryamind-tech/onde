---
name: Meta-Audit D1 — Security surface beyond replication mTLS
description: Recon of plaintext/insecure usages, license validation, key handling, secret logging
type: audit
---

# Meta-Audit Dimension 1 — Security surface beyond replication mTLS

## Recon performed

Time spent: ~30 min.

Commands:
- `grep -rn "usePlaintext|TRUST_ALL|InsecureTrustManager"` across Store/Witness/SDK/CLI main sources
- `grep -rn "System.getenv|System.getProperty"` across all server-side mains
- `grep -rn "log\\..*password|secret|token|key|passphrase"` in server mains
- Read `LicenseVerifier.java` for JWT claim handling
- Read `PassphraseProvider.java`, `NodeIdentity.java`, `NodeCertManager.java`
- Read `BackupNodeServer.java:188-194`, `OndeNodeServer.java:464-476`, `MigrationOrchestrator.java:411-426`, `MigrateCommand.java:209-217`

## Shipped state

- **mTLS via TlsConfig + OndeNodeServer.start(sslContext) is wired.** When `tlsEnabled=true` and a TlsConfig is provided, `NettyServerBuilder.sslContext(sslContext)` is honored (OndeNodeServer.java:470-471). When null, plaintext fallback with `[mtls]` stderr notice (LAUNCH.06 Item 1 idiom).
- **MultiBackupReplicationManager honors sslContext** post-LAUNCH.06.
- **Witness exposes no inbound gRPC.** WitnessServerApplication is a Kafka consumer + file emitter — no network surface to harden on the Witness side. (Architectural attack-surface win.)
- **NodeIdentity private key is encrypted at rest** with a passphrase resolved via `ONDE_KEY_PASSPHRASE` env or interactive TTY. NodeCertManager sets file mode `0600` on key materials (NodeCertManager.java:315-317).
- **PassphraseProvider never logs and zeroes char[] on use** (per its javadoc — verified `grep` returns zero results for passphrase-in-log patterns).
- **License JWT uses RS256, validates signature + `exp`** (LicenseVerifier.java:114, 147-159).
- **KeyCompromiseRegistry exists** as a producer-side key-compromise declaration mechanism (T19 / prompt 04.03).

## Gaps surfaced

### Gap 1.1: MigrationOrchestrator opens plaintext channel to peer node

**Location:** `onde-store/store-server/src/main/java/io/onde/store/internal/migration/MigrationOrchestrator.java:425`

```java
return NettyChannelBuilder.forAddress(host, port).usePlaintext().build();
```

The migration orchestrator (used during a shard split or node scale-out, T_? — sends segment chunks + transfer headers to a peer) opens the gRPC channel hardcoded plaintext. There is no Builder for sslContext analogous to the LAUNCH.06 fix for `MultiBackupReplicationManager`.

**Severity:** **High.** Migration traffic carries full segment chunks (raw event payloads + chain state) to a peer node. If the migration channel is plaintext on an untrusted network, payloads are eavesdroppable and could be MITM-rewritten by an attacker (note: the target verifies its post-migration chain head against the source's gen+CAS, so wholesale tampering would be detected, but partial tampering within a chunk before the post-migration verify is a real attack surface).

**Customer-impact:** Customers running multi-node clusters across untrusted network segments (multi-AZ on a non-private subnet, cross-rack on commodity hardware) lose confidentiality of event payloads during scale-out operations. Existing mTLS docs imply "node-to-node traffic is mTLS-protected" — migration is a counterexample.

**Effort to close:**
- A (1.5-3h): Mirror LAUNCH.06 Item 1's `MultiBackupReplicationManager` shape — add `MigrationOrchestrator` constructor parameter `SslContext replicationSslContext`, plumb from `OndeNodeServer.startWithMultiBackup` callsite, fall back to plaintext-with-stderr-notice when null. 2-3 unit tests mirror `MultiBackupReplicationManagerSslContextTest`.
- B (4-6h): Same as A + audit all internal gRPC clients in store-server for similar plaintext fallback (defensive-completeness pass).

**Proposed disposition:**
- Option 1 (close, recommended): A-shape fix. Mirrors a pattern already shipped and tested, ~2h budget.
- Option 2 (defer): Document as "migration channel inherits its security from the network layer in v0.1.0; v0.1.x will adopt the same mTLS plumbing as replication." Customer-visible in `operations.md` and pilot-playbook. Requires customers running cross-untrusted-AZ to put migration behind a VPN/private link during scale-out.
- Option 3 (document only): N/A — too security-relevant to leave silent.

---

### Gap 1.2: CLI `MigrateCommand` opens plaintext channel to coordination node

**Location:** `onde-cli/src/main/java/io/onde/cli/migrate/MigrateCommand.java:216`

```java
return NettyChannelBuilder.forAddress(host, port).usePlaintext().build();
```

The CLI `migrate` subcommand (operator-initiated scale-out trigger) connects to the source node's gRPC port in plaintext. Same problem class as Gap 1.1, but operator-side and over the control-plane.

**Severity:** **Medium.** Lower than 1.1 because the CLI is operator-controlled and typically runs from a jump host on a trusted segment. But customer pilots running the CLI from a CI runner or shared admin workstation may not have that trust assumption.

**Customer-impact:** Operator tooling that connects to mTLS-only nodes will fail (the server will reject plaintext). Operators must either run the CLI on the same host as the node (loopback plaintext OK) or v0.1.0 effectively forbids running migrate over the network.

**Effort to close:**
- A (1-2h): Add `--tls-cert/--tls-key/--ca` flags to MigrateCommand; build sslContext via the same `MtlsHandshake.clientContext()` API customers use for replication wiring.
- B (30min-1h, defer-shape): Document the constraint explicitly in CLI help + pilot playbook ("migrate must run on a node or over a trusted bastion").

**Proposed disposition:**
- Option 1 (close): A-shape, ~1-2h. Removes operator footgun and aligns CLI with server posture.
- Option 2 (defer-with-framing, recommended for v0.1.0): B-shape. Document constraint; v0.1.x adds full TLS CLI flags. Pilot ops are not yet hardened to the point where CLI-from-anywhere is expected.
- Option 3 (document only): Same as Option 2.

---

### Gap 1.3: LicenseVerifier does not validate `nbf` or `iat` JWT claims

**Location:** `onde-store/store-server/src/main/java/io/onde/store/license/LicenseVerifier.java` — `verify()` checks only `exp`; no `getNotBefore()` or `getIssueTime()` calls.

**Severity:** **Low.** A license issued with a future `iat` or `nbf` could be accepted before its intended validity window. This is only an attack vector if (a) someone steals an unissued license JWT from the issuer infrastructure or (b) the license issuer accidentally backdates `iat` and the customer redistributes early. Both are edge cases. The license issuer is operator-only (Aryamind SARL), so the threat model is narrow.

**Customer-impact:** Effectively none for v0.1.0. A defense-in-depth gap that a SOC2 auditor might flag during a future certification.

**Effort to close:**
- A (15-30min): Add `claims.getNotBeforeTime()` and `claims.getIssueTime()` checks against `now` in `LicenseVerifier.verify()`. 1-2 unit tests with fixture JWTs.

**Proposed disposition:**
- Option 1 (close): A-shape. Cheap defense-in-depth.
- Option 2 (defer): Document in `MANUAL_ACTIONS.md` license-issuance section ("ensure iat ≤ now when issuing"). Acceptable for v0.1.0 since issuance is operator-controlled.
- Option 3 (document): Same as Option 2.

---

### Gap 1.4: LicenseVerifier has no revocation mechanism

**Location:** `onde-store/store-server/src/main/java/io/onde/store/license/LicenseVerifier.java` — no JWT ID (jti) tracking, no CRL, no revocation endpoint.

**Severity:** **Medium.** If a customer's license is exfiltrated (e.g., a contractor leaves with a license file), the only remediation is to wait for `exp` to elapse. There is no kill-switch.

**Customer-impact:** Aryamind cannot terminate a customer's license mid-term. Mitigation in practice: licenses are tier-bounded by maxNodes/maxEvents, and the issuer can refuse to issue replacements at next renewal. But there's no recourse for active misuse.

**Effort to close:**
- A (4-8h): Add a CRL fetch in LicenseVerifier (HTTPS GET against a hosted JSON file with revoked jtis); cache + signed-CRL pattern. Requires Aryamind to host and sign the CRL.
- B (2-3h): Add `jti` claim required and a local file-based deny-list (`~/.onde/license-deny-list.txt`) — operator-deployed manually if Aryamind notifies them. Cheaper, no network dependency, but trust-of-operator.
- C (defer): Document as v0.1.x. Pilot tier customers are under contract; license-misuse is contract-litigation, not crypto.

**Proposed disposition:**
- Option 1 (close): A or B. A is correct but requires hosted infra. B is a reasonable interim.
- Option 2 (defer-with-framing): C — most realistic for v0.1.0. Operator-controlled pilots (≤10 customers) don't require automated revocation; renewal cycle is the kill-switch.
- Option 3 (document only): Same as Option 2.

---

### Gap 1.5: BackupNodeServer.start() is hardcoded plaintext but is test-only

**Location:** `onde-store/store-server/src/main/java/io/onde/store/BackupNodeServer.java:190`

```java
grpcServer = NettyServerBuilder.forPort(config.port()).addService(service)...
```

No `sslContext` plumb. However, `grep -rn "BackupNodeServer\\.start"` in `src/main` returns zero callers — all 20+ callsites are under `src/test`. `OndeNodeMain.main` exclusively uses `OndeNodeServer.start(config)`.

**Severity:** **Low.** This is effectively test scaffolding that lives in `src/main` for visibility. No production code path uses it.

**Customer-impact:** None — customers never invoke this entrypoint.

**Effort to close:**
- A (15-30min): Move BackupNodeServer to `src/testFixtures` (Maven test-jar) or annotate clearly as "test-only entrypoint." Mechanically straightforward but touches many test sites.
- B (free): Add a javadoc note "test-only entrypoint; production uses OndeNodeServer.start" and leave it.

**Proposed disposition:**
- Option 1 (close): B-shape doc-only is sufficient. A-shape is dimension-creep.
- Option 2 (defer): Acceptable.
- Option 3 (document only, recommended): B-shape javadoc note. Zero risk and matches the LAUNCH.06 disclosure pattern.

---

### Gap 1.6: Node identity key file is encrypted only when passphrase resolves; no enforced policy

**Location:** `onde-store/store-server/src/main/java/io/onde/store/internal/crypto/NodeIdentity.java` — `loadOrCreate(keyFile, passphraseSupplier)` uses passphrase always (good). But `PassphraseProvider.resolve()` will *throw* if no env-var and no TTY (good fail-closed).

This is actually shipped correctly. Logged as a non-gap for completeness.

**Severity:** N/A (no gap).

## Dimensions not audited within D1

Within 30-min budget: did NOT inspect:
- SDK-side TLS posture for `ResilientEventSink` / remote producer paths (D54.7 says SDK is in-process for v0.1.0, so deferred dimension)
- License issuer signing-key handling (operator-side, out of scope per prompt)
- Anchor TSA client TLS (`HttpStoreTsaClient`) — would add ~20 min, flagged for D5 if release-pipeline overlaps

## Summary

D1 surfaces **2 actionable security findings (1.1 High, 1.2 Medium)**, **2 lower-severity findings (1.3 Low, 1.4 Medium)**, **1 doc-only finding (1.5 Low)**. The High finding (migration plaintext) is the closest analog to LAUNCH.06 Item 1 and is the obvious candidate for a single-item closeout if the operator wants one substantive security commit before launch.
