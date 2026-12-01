# CYBNEXIS Phase 4 Batch 7 — Collector Deployment Hardening Report

**Validation date:** 2026-11-27  
**Scope:** Cross-process encrypted-spool coordination and independent NetFlow
v9 packaging only. No database schema, credentials, security policy,
retained spool data, or unrelated protocol behavior was changed.

## Assessment

Batch 7 implemented and synthetically verified the two requested deployment
gaps. Independent JVMs coordinated spool operations on Windows 10/JDK 21.0.12
over local NTFS, and the standalone NetFlow v9 artifact was launched outside
the Maven test classpath and processed a generated packet. These results do
not qualify other operating systems/filesystems, real exporters, live mTLS,
central database persistence, OIDC, or operational deployment.

**Overall deployment readiness remains NOT QUALIFIED FOR PILOT DEPLOYMENT.
Phase 4 Step 5 remains PARTIAL.**

## Initial source audit

Before Batch 7, `EncryptedSpool` serialized mutations with Java `synchronized`
methods/instance state only. This could not coordinate distinct JVMs sharing
a path. Capacity checks, temporary-file creation and final moves, quarantine,
ACK deletion, replay, and directory scans could therefore race across
processes. Lock metadata and a shared key/cap policy also did not exist.

NetFlow v9 already had an independent main class and listener, but Maven's
default executable selected IPFIX. There was no NetFlow v9 executable
classifier or dedicated launch procedure, so operators could not build and
select a protocol-specific runnable artifact through the documented package
process.

## Pipeline and locking model

```text
IPFIX / NetFlow v9 / RFC 5424 Syslog exporter
  -> protocol-specific UDP listener, validation and normalization
  -> bounded in-process work queue
  -> AES-256-GCM encrypted temporary record
  -> atomic temporary-to-.enc transition
     (OS file lock + same-JVM overlap coordination)
  -> authenticated central HTTPS ingestion and checksum ACK
  -> conditional spool deletion / serialized replay
```

Protocol parsing, listener/queue semantics, AES-GCM format, checksum
calculation, central authentication, and ACK contract were preserved.

### Locking and capacity behavior

- `SpoolDirectoryLock` canonicalizes the directory and combines a fair
  process-local `ReentrantLock` with an OS-backed Java NIO `FileLock`.
  The local lock avoids Java's same-JVM overlapping-file-lock exception;
  the OS lock coordinates distinct processes.
- `.cybnexis-spool.lock` protects capacity accounting and directory
  mutations, including admissions, temporary/final transitions, quarantine,
  ACK, and conditional replay deletion. Replay has a separate
  `.cybnexis-spool-replay.lock`, so only one replay consumes/delivers a
  snapshot at a time.
- Lock acquisition is bounded to 10 seconds. Timeout, interruption, or
  unsupported locking fails closed; spool admission reports a lock failure
  instead of accepting an unpersisted record. The process OS releases a
  held lock after termination.
- The `.cybnexis-spool.policy` marker stores the configured capacity and a
  SHA-256 fingerprint of the key, never the key. A process using the same
  directory with a different cap or key is rejected at initialization.
- Capacity includes actual `.enc`, `.tmp`, and `.corrupt` sizes and reserves
  encrypted record bytes before writing. Lock files, the policy marker, and
  its temporary metadata are excluded from the cap. Existing retained
  encrypted records are not rewritten.
- Successful replay deletes a record only if its current bytes still match
  the bytes read for that replay. Quarantine selects a unique name rather
  than overwriting an existing corrupt record.

The tested guarantee is limited to Windows 10/JDK 21.0.12/local NTFS. Linux,
macOS, NFS/SMB, cross-host use, provider-specific file-lock semantics, power
loss/directory-entry durability, and disk-full behavior remain unqualified.
Do not treat Java NIO portability as evidence for those environments.

### Independent NetFlow v9 artifact

The Maven `netflow-v9` profile produces:

`ipfix-collector/target/cybnexis-ipfix-collector-0.1.0-SNAPSHOT-netflow-v9.jar`

The built artifact was 2,959,217 bytes and contained four nested
`BOOT-INF/lib/*.jar` runtime libraries. Its Spring Boot manifest uses
`org.springframework.boot.loader.launch.JarLauncher` and selects
`com.cybnexis.collector.netflowv9.NetflowV9CollectorApplication`. The regular default JAR remains IPFIX; the
`syslog` profile remains separate. Launchers are
[run-netflow-v9.ps1](../ipfix-collector/scripts/run-netflow-v9.ps1) and
[run-netflow-v9.sh](../ipfix-collector/scripts/run-netflow-v9.sh).

Set `CYBNEXIS_NETFLOWV9_ENABLED=true` to launch. When enabled, supply
`CYBNEXIS_COLLECTOR_ID`, `CYBNEXIS_DEPLOYMENT_ID`,
`CYBNEXIS_CENTRAL_BASE_URL`, `CYBNEXIS_NETFLOWV9_SPOOL_KEY_HEX`, and
`CYBNEXIS_NETFLOWV9_EXPORTER_ALLOWLIST`. TLS keystore/truststore settings
must be provisioned through approved secure channels when HTTPS is used.
The listener defaults to loopback and UDP 2055; `CYBNEXIS_NETFLOWV9_PORT`
and `CYBNEXIS_NETFLOWV9_BIND_ADDRESS` select approved deployment values.
Additional queue, template, spool, and health settings are documented in the
[collector README](../ipfix-collector/README.md). The launcher contains no
credential or secret values. An interactive `stop` command and the JVM
shutdown hook close the listener; the package smoke test exercised `stop`.
The Windows launcher rejected startup when
`CYBNEXIS_NETFLOWV9_ENABLED` was absent; the package smoke test loaded the
provided listener, identity, spool and central endpoint configuration.
The POSIX launcher was reviewed but not executed on this Windows host.

## Cross-process validation

All six tests launch independent child JVMs, not threads that share one JVM:

| Test | Result | Evidence |
|---|---|---|
| Capacity-boundary admissions race | PASS | Exactly one of two JVMs admitted a record; the other received capacity rejection; final bytes equaled the cap. |
| Concurrent process writers | PASS | Two child JVMs wrote 80 total records; all records remained; adding bytes to the lock file did not affect spool accounting. |
| Concurrent replay | PASS | Two replayers contended while a mock central response was held; exactly one request/replay succeeded and the record was removed once. |
| Concurrent ACK and replay | PASS | ACK occurred while a replay response was held; conditional replay handling did not restore or delete changed data. |
| Process termination while holding lock | PASS | A competing admission timed out as a lock failure; forcibly terminating the holder released the OS lock and a later admission succeeded. |
| Restart with interrupted temporary write | PASS | A killed writer left a temporary record; the restarted spool accounted for and quarantined it without replaying it as a valid event. |

Final complete-suite component results: `EncryptedSpoolCrossProcessTest` 6/6
and `EncryptedSpoolTest` 16/16 passed, 0 failures/errors/skips. The complete
collector suite includes and passed all 22 tests.

## NetFlow v9 package validation

The packaged-artifact validation script launched the classifier JAR directly
with `java -jar`, not through IDE or Maven test classpaths. It selected a
loopback UDP port, started the NetFlow v9 listener, sent a synthetic template
and data packet, received a normalized `NETFLOW_V9_FLOW` at a mock central
HTTP endpoint, returned a batch/checksum acknowledgement, verified backlog
zero and one successful delivery, and requested graceful `stop`.

Result: **PASS**, listener UDP port 56858 for this run, one mock-central
delivery, graceful exit code 0. The ephemeral port is test evidence, not a
deployment default. The script cleans its isolated temporary directory.
The inspected manifest start class was exactly
`com.cybnexis.collector.netflowv9.NetflowV9CollectorApplication`.

The default IPFIX artifact and Syslog classifier were rebuilt and launched.
Each printed its disabled-by-default status and exited 0. This verifies
artifact entry points and default startup only; it is not an active IPFIX or
Syslog service integration test.

## Exact files changed

**Source and build**

- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/EncryptedSpool.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/SpoolDirectoryLock.java` (new)
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixMetrics.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixUdpListener.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9CollectorApplication.java`
- `ipfix-collector/pom.xml`

**Tests and package tools**

- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/EncryptedSpoolTest.java`
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/EncryptedSpoolCrossProcessTest.java` (new)
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/SpoolProcessWorker.java` (new)
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/IpfixMetricsTest.java`
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/IpfixUdpListenerTest.java`
- `ipfix-collector/README.md` (new)
- `ipfix-collector/scripts/run-netflow-v9.ps1` (new)
- `ipfix-collector/scripts/run-netflow-v9.sh` (new)
- `ipfix-collector/scripts/validate-netflow-v9-package.ps1` (new)

**Documentation**

- This report, plus updates to the [deployment readiness report](./phase4-step5-deployment-readiness-report.md),
  [prerequisites checklist](./phase4-step5-environment-prerequisites-checklist.md),
  [risk register](./phase4-step5-open-risks-and-blockers.md),
  [unified architecture](./phase4-step5-unified-telemetry-architecture.md),
  [cross-protocol report](./phase4-step5-cross-protocol-validation-report.md),
  [acceptance matrix](./phase4-step5-acceptance-matrix.md), and
  [Phase 4 roadmap](./phase4-implementation-roadmap.md).

No collector parser, database schema, migration, retained spool contents,
central security policy, OIDC configuration, mTLS policy, queue capacity, or
worker count was changed.

## Regression results and exit codes

| Validation | Result | Exit |
|---|---:|---:|
| Complete collector Maven regression (`mvn -o test`) | 89 passed, 0 failures, 0 errors, 0 skipped | 0 |
| Cross-process spool tests | 6 passed, 0 failures/errors/skips | included above |
| Existing encrypted-spool tests | 16 passed, 0 failures/errors/skips | included above |
| IPFIX outage/backlog/recovery regression | 2 repeated focused runs plus full-suite run passed; backlog retained through HTTP 503 and drained after ACK | 0 |
| IPFIX parser/listener regressions | 12 parser + 6 listener passed | included above |
| NetFlow v9 parser/listener regressions | 11 parser + 5 listener passed | included above |
| Syslog parser/listener regressions | 6 parser + 6 listener passed | included above |
| Default collector package (`mvn -o -DskipTests package`) | BUILD SUCCESS | 0 |
| NetFlow v9 package (`mvn -o -Pnetflow-v9 -DskipTests package`) | BUILD SUCCESS | 0 |
| Syslog package (`mvn -o -Psyslog -DskipTests package`) | BUILD SUCCESS | 0 |
| Packaged NetFlow v9 smoke script | listener/parser/ACK/shutdown PASS | 0 |
| Default IPFIX and Syslog packaged startup | disabled-by-default message; clean exit | 0 |
| Central-service suite (`mvn -o test`) | 109 discovered; 102 passed, 7 skipped (6 Docker/Testcontainers, 1 opt-in MariaDB), 0 failures/errors | 0 |
| Desktop regression | Not rerun; Batch 6 baseline 15 TestSuite groups passed, optional DB test skipped | n/a |

Central-service source was not modified in Batch 7. The central result is
synthetic service evidence; skipped database/container tests are not counted
as passes. Desktop source was not modified, so its prior Batch 6 result is
reported as baseline only.

### Batch 6 baseline comparison

| Component | Batch 6 baseline | Batch 7 result | Difference / note |
|---|---|---|---|
| Collector module | 82 passed | 89 passed, 0 skipped | +7 tests, including six independent-JVM spool tests and a shared-policy regression; no failures/errors. |
| Central service | 102 passed, 7 skipped | 102 passed, 7 skipped (109 discovered) | Same pass/skip totals; all six Docker/Testcontainers and the opt-in MariaDB test remain skipped. |
| Desktop | 15 TestSuite groups passed; optional DB test skipped | Not rerun | No desktop code changed; baseline is not new Batch 7 evidence. |

An earlier collector-suite attempt failed the IPFIX outage test's fixed-delay
backlog assertion. The test now keeps a loopback mock central endpoint bound,
holds it at retryable HTTP 503 until all persisted test events receive that
response, then switches to ACK and waits for replay recovery. The focused
test passed twice and the final full collector suite passed. The original
intermittent test setup did not establish a definitive production-code cause;
the test stabilization is not evidence that real central/database outage
behavior is production-qualified.

## Remaining blockers and next validation

1. Qualify the exact target OS/filesystem and locking behavior; do not use
   NFS/SMB or cross-host shared directories based on this evidence.
2. Validate host crash/power-loss and directory-entry durability, full-disk
   behavior, storage monitoring, and recovery on the approved service host.
3. Use an authorized real NetFlow v9 exporter/device and approved test
   network; synthetic packets do not establish vendor compatibility.
4. Run each collector route through live TLS/mTLS to the approved central
   database, including certificate rejection and durable recovery.
5. Configure OIDC and prove authorized/unauthorized desktop readback.
6. Validate service manager installation, permissions, upgrade/rollback,
   log rotation/retention, backup/restore, key recovery, monitoring, and
   owner-approved capacity thresholds.

Batch 7 did not claim pilot or production readiness. Keep Phase 4 Step 5
PARTIAL until the owner prerequisites, integration evidence, and acceptance
sign-offs in the linked Step 5 documents are complete.
