# Phase 4 Step 5 Remediation Batch 4 — Final Validation

## Batch 6 lifecycle validation update (2026-11-27)

The later [Batch 6 lifecycle validation](./phase4-batch6-lifecycle-validation-report.md)
adds detection-to-alert processing, transactional retry/rollback evidence, and
desktop alert/event/incident relationship readback. The central complete
regression is now 109 discovered: 102 passed, 0 failures/errors, and 7 skipped
(6 Docker/Testcontainers and 1 opt-in MariaDB atomicity test). Default and
Syslog collector packages passed 82/82 each. The full desktop source and test
trees compiled with the existing Java 17 source/target configuration on JDK
21.0.12; 15 TestSuite groups passed and the optional DB test was skipped.
Step 5 remains PARTIAL. The MariaDB alert-lock path, provider-backed OIDC,
real exporters, live cross-protocol mTLS/database, and production readiness
remain unvalidated; automatic incident correlation remains an owner decision.

**Validation date:** 2026-11-27  
**Batch result: PASS for synthetic/read-model criteria. Overall Phase 4 Step 5: PARTIAL.**

Batch 4 adds a backward-compatible typed `protocolContext` to central event
reads and a selection-driven investigation pane in the Swing desktop. It
changes no schema or migration and does not change ingestion or processing.
Context is built from stored event columns and an allowlist of protocol
metadata, and only exact source-kind/event-type pairs receive a context.
Sensitive metadata keys and secret-like Syslog message/structured-data values
are redacted in the read response; stored values remain unchanged. Detection
summaries are included only when the caller has `DETECTION_READ`, and queries
remain deployment-scoped.

## Initial field availability and API design

| Protocol | Already stored before Batch 4 | New read context |
|---|---|---|
| IPFIX | Exporter identity/IP, observation domain, sequence, and export/quality metadata. Interface/sampling columns exist; absent values remain unavailable. | `protocolContext.protocol=IPFIX`; exporter identity/address, observation domain, sequence, interface/sampling metadata, and allowlisted `ipfixExportTime`, `observationDomainId`, `sequenceNumber`, `bootEpochMillis`. |
| NetFlow v9 | Exporter/IP, Source ID in `observation_domain_id`, sequence and `exportProtocol`, `sourceId`, `sequenceNumber`, `unixSeconds`, `sysUptimeMillis`. | `protocolContext.protocol=NETFLOW_V9`; exporter identity/address, Source ID, sequence, interface/sampling metadata and allowlisted export/uptime metadata. Templates and raw datagrams are unavailable. |
| Syslog | Original message, facility, protocol severity, structured data, hostname, application/process/message IDs, original timestamp and fallback flag. | `protocolContext.protocol=SYSLOG_RFC5424`; all available fields, with secret-like values redacted. Protocol severity remains distinct from detection severity. |
| Common / detection | Event identity, timestamps, endpoints, protocol, counts, provenance, collector/status and detection results are persisted. | Existing common API fields are preserved. Detection summaries are returned only with `DETECTION_READ`; no new generic event severity is fabricated. |

Example (detection fields are omitted for callers without `DETECTION_READ`):

```json
{
  "eventType": "NETFLOW_V9_FLOW",
  "provenance": "REAL",
  "protocolContext": {
    "protocol": "NETFLOW_V9",
    "exporterIdentity": "edge-1",
    "sourceId": 44,
    "exporterSequence": 18,
    "exportMetadata": {"unixSeconds": "1795255200", "sysUptimeMillis": "1200"}
  },
  "detections": [
    {"ruleCode": "RULE-1", "severity": "HIGH", "score": 0.9}
  ]
}
```

## Batch 4 files changed

Central source:

- `central-service/src/main/java/com/cybnexis/service/event/CentralEvent.java`
- `central-service/src/main/java/com/cybnexis/service/event/CentralDetectionSummary.java`
- `central-service/src/main/java/com/cybnexis/service/event/ProtocolEventContext.java`
- `central-service/src/main/java/com/cybnexis/service/event/IpfixEventContext.java`
- `central-service/src/main/java/com/cybnexis/service/event/NetflowV9EventContext.java`
- `central-service/src/main/java/com/cybnexis/service/event/SyslogEventContext.java`
- `central-service/src/main/java/com/cybnexis/service/event/EventProtocolContextFactory.java`
- `central-service/src/main/java/com/cybnexis/service/event/EventRepository.java`
- `central-service/src/main/java/com/cybnexis/service/event/EventIngestionService.java`
- `central-service/src/main/java/com/cybnexis/service/api/v1/event/EventController.java`
- `src/com/cybnexis/integration/dto/CentralEventDto.java`
- `src/com/cybnexis/integration/dto/CentralDetectionDto.java`
- `src/com/cybnexis/integration/dto/CentralProtocolContextDto.java`
- `src/com/cybnexis/ui/panels/NetworkMonitorPanel.java`

Tests:

- `central-service/src/test/java/com/cybnexis/service/api/v1/EventProcessingIntegrationTests.java`
- `central-service/src/test/java/com/cybnexis/service/event/EventIngestionDeduplicationTest.java` (constructor updated for the expanded read record)
- `test/com/cybnexis/integration/CentralDtoAdapterTest.java`
- `test/com/cybnexis/ui/panels/NetworkMonitorPanelTest.java`
- `test/com/cybnexis/TestSuite.java`

## Validation evidence and commands

| Command | Exit | Results |
|---|---:|---|
| `Set-Location 'E:\CYBNEXIS\CYBNEXIS\central-service'; & 'C:\Tools\apache-maven-3.9.9\bin\mvn.cmd' -Dtest=EventProcessingIntegrationTests test; exit $LASTEXITCODE` | 0 | 10 tests, 10 passed, 0 failures/errors/skips. Includes all three readbacks, metadata filtering/redaction, detection metadata, and unauthorized access. Final focused run passed; an earlier fixture attempt omitted required flow ports and failed 2 tests, then was corrected. |
| `Set-Location 'E:\CYBNEXIS\CYBNEXIS\central-service'; & 'C:\Tools\apache-maven-3.9.9\bin\mvn.cmd' package; exit $LASTEXITCODE` | 0 | 102 tests discovered; 95 passed, 0 failures/errors, 7 skipped. Six Docker/Testcontainers tests and one opt-in MariaDB atomicity test were skipped. Central package built successfully. |
| `Set-Location 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector'; & 'C:\Tools\apache-maven-3.9.9\bin\mvn.cmd' package; exit $LASTEXITCODE` | 0 | 82 tests passed, 0 failures/errors/skips; default package built. |
| `Set-Location 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector'; & 'C:\Tools\apache-maven-3.9.9\bin\mvn.cmd' -Psyslog package; exit $LASTEXITCODE` | 0 | 82 tests passed, 0 failures/errors/skips; Syslog-classifier package built. |
| Desktop source/test `javac -source 17 -target 17` + `java -Dfile.encoding=UTF-8 -cp build\batch4-test-classes;build\batch4-classes;lib\* com.cybnexis.TestSuite` | 0 | Source and tests compiled; 15 desktop test groups passed. The opt-in database repository integration test was skipped because `CYBNEXIS_RUN_DB_TESTS` was unset. Runtime JDK was 21.0.12; JDK 17 itself was not installed. |

The desktop full suite initially had one HTTP 401 mapping assertion failure;
two subsequent full-suite runs passed. Its cause is not established, so this
is retained as a test-stability limitation. The historical asynchronous
central processing timing issue did not appear in the final focused/full runs,
but is not declared resolved because earlier intermittent failures remain
unexplained. The latest full package includes the focused event-processing
class; no live mTLS, MariaDB, or OIDC readback was performed.

## Limitations

- Existing interface/sampling metadata is shown only when stored; the current
  collectors do not populate every such field. No values are inferred.
- NetFlow templates, raw datagrams, and raw Syslog packets are not persisted.
- Secret redaction is response-time filtering; it does not rewrite retained
  database content. Its pattern-based handling is not a comprehensive secret
  scanner and is not a substitute for limiting EVENT_READ access.
- API authorization, deployment isolation, and provenance behavior remain
  unchanged. No JDK 17 runtime, live OIDC reader, mTLS endpoint, or MariaDB
  end-to-end qualification was available.
- Step 5 remains PARTIAL. Do not infer real-exporter compatibility or
  production readiness from synthetic tests.

---

# Phase 4 Step 5 Remediation Batch 3 — Final Validation

**Validation date:** 2026-11-26  
**Batch result: PASS. Overall Phase 4 Step 5: PARTIAL.**

Batch 3 implements only:

1. Actual encrypted-spool storage accounting, including encrypted record
   bytes, AES-GCM nonce/tag overhead, temporary files, quarantined records,
   restart/recovery state, and synchronized concurrent admissions.
2. Explicit bounded delivery, retry, replay, and permanent/retryable failure
   counters and gauges shared consistently across IPFIX, NetFlow v9, and
   Syslog.

No schema, migration, database record, account/grant/password, OIDC,
authorization/mTLS policy, parser/normalization, deduplication/checksum,
queue capacity, worker, sharding, or central read-model behavior was changed.

## Existing behavior before Batch 3

`EncryptedSpool.sizeBytes()` counted only existing `.enc` files. Admission
compared plaintext UTF-8 length plus those `.enc` bytes. It did not count
AES-GCM nonce/tag overhead, temporary `.tmp` files, quarantined `.corrupt`
files, or concurrent admission reservations. A duplicate target or temporary
file could not be accounted separately. Failed temporary writes and moves
were categorized, but cleanup could leave a partially written `.tmp` or
quarantined file outside the prior capacity calculation.

`IpfixMetrics.deliveryFailures` was the only broad failure signal for replay
and direct delivery. Replay success and failure were not separated; retry
attempts, retryable versus permanent delivery failures, replay success,
replay failure, pending retry records, and actual spool storage bytes were not
available as explicit bounded metrics.

## Accounting after Batch 3

Admission is synchronized per spool instance. Before encryption, the
implementation encrypts the record and then computes:

`configured disk-capacity prospective size =`
`all relevant .enc + .tmp + .corrupt on-disk bytes`
minus any existing bytes for the same target,
plus the actual ciphertext record length.

The real record length includes the 12-byte AES-GCM nonce and 16-byte
authentication tag. `.tmp` and `.corrupt` files participate in
`sizeBytes()`/disk accounting. `backlogBytes()` and
`backlogRecordCount()` remain pending `.enc` delivery metrics only.
Temporary and corrupt/quarantine content is retained and counts against the
disk cap; it is never silently deleted to recover capacity. Cleanup of failed
writes quarantines or removes an injected partial temporary file and leaves
the relevant count consistent.

On restart, accounting is recomputed from actual directory file sizes.
Temporary files found on replay are quarantined. `.enc` files remain pending;
`.corrupt` files remain retained and counted, and are not replayed.

Known limitation: this is a process-instance synchronized filesystem check,
not a cross-process lock or a reserved in-memory allocation. External process
or non-collector writes to the spool directory can invalidate the observed
capacity; intended usage remains one collector process per spool directory.

## Retry and failure metric contract

All fields are fixed-cardinality and use no source/record labels.

| Metric | Type | Meaning |
|---|---|---|
| `deliveryAttempts` | cumulative counter | Direct central delivery attempts. |
| `retryAttempts` | cumulative counter | Spool replay attempts. |
| `retryableDeliveryFailures` | cumulative counter | Direct or replay failures with HTTP 408/429/5xx/transport-error classification. |
| `permanentDeliveryFailures` | cumulative counter | Direct or replay failures with a non-retryable HTTP response. |
| `successfulReplayDeliveries` | cumulative counter | Replay records acknowledged and removed successfully. |
| `failedReplayDeliveries` | cumulative counter | Replay attempts that remained pending or were rejected. |
| `pendingRetryRecords` | current gauge | Pending `.enc` records currently observed. |
| `spoolStorageBytes` | current gauge | Actual `.enc`/`.tmp`/`.corrupt` bytes occupying spool storage. |
| `deliveryFailures` | cumulative counter | Existing broad failure counter; replay results increment once at replay accounting, direct failures increment once at direct delivery accounting. |
| `successfulDeliveries` | cumulative counter | Direct or replay ACKed deliveries. |
| `spoolBacklogBytes` | current gauge | Existing pending `.enc` bytes; excludes temp/corrupt files. |

Permanent replay responses remain pending under the existing replay loop;
classification does not silently delete or permanently reject them.

## Files changed

- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/EncryptedSpool.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/CentralIngestionClient.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixMetrics.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixUdpListener.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9UdpListener.java`
- `ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogUdpListener.java`
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/EncryptedSpoolTest.java`
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/CentralIngestionClientTest.java`
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/IpfixMetricsTest.java`
- Documentation: the five Step 5 reports and Phase 4 roadmap.

## Focused test results

| Scope | Exact command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| Spool, HTTP delivery status and metrics | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' '-Dtest=EncryptedSpoolTest,IpfixMetricsTest,CentralIngestionClientTest' test` | 21 | 21 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Protocol spool/retry/replay focus | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' '-Dtest=IpfixUdpListenerTest,NetflowV9UdpListenerTest,SyslogUdpListenerTest,IpfixMetricsTest,EncryptedSpoolTest' test` | 33 | 33 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |

The focused spool suite covers AES-GCM-equivalent overhead, near-limit
admission, temporary-write and move failures, quarantine accounting,
restart/recovery, concurrent boundary admission, and HTTP 503/400
classification.

## Complete validation

| Scope | Exact command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| IPFIX scoped suite | `mvn -Dtest=IpfixParserTest,IpfixUdpListenerTest,SequenceTrackerTest,IpfixMetricsTest,EncryptedSpoolTest,CentralIngestionClientTest test` | 46 | 46 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| NetFlow v9 scoped suite | `mvn -Dtest=NetflowV9ParserTest,NetflowV9UdpListenerTest test` | 16 | 16 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Syslog scoped suite | `mvn -Dtest=SyslogParserTest,SyslogUdpListenerTest test` | 12 | 12 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Complete collector module | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' test` | 82 | 82 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Complete central-service suite | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' test` | 100 | 93 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |
| Default collector package | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' package` | 82 | 82 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Syslog-profile package | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' -Psyslog package` | 82 | 82 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service package | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' package` | 100 | 93 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |

Central skips: six Docker/Testcontainers database tests and one opt-in MariaDB
atomicity test. No central source or database state was changed.

## Asynchronous timeout investigation

The complete central suite passed once. The three repeated
`EventProcessingIntegrationTests` runs passed 8/8 with exit 0:

| Repeat | Tests | Failures | Errors | Skipped | Exit |
|---:|---:|---:|---:|---:|---:|
| 1 | 8 | 0 | 0 | 0 | 0 |
| 2 | 8 | 0 | 0 | 0 | 0 |
| 3 | 8 | 0 | 0 | 0 | 0 |

Earlier Batch 1/Batch 2 work recorded intermittent central async test-only
failures. Batch 3 has no evidence to establish a root cause or stable
resolution: repeated runs are now green, but one earlier run was abnormal and
the first repeated run also had a long/irregular elapsed report. It is
documented as unresolved timing sensitivity, not production resolution.

## Status

Step 5 remains **PARTIAL**. Batch 3 fixes and tests the approved spool and
retry/failure scope. No real-exporter, live mTLS, MariaDB E2E, OIDC readback,
production monitoring, or production-readiness claim is made.

**Validation date:** 2026-11-25  
**Batch result: PASS. Overall Phase 4 Step 5: PARTIAL.**

Batch 2 implements only:

1. Server-enforced protocol-scoped event deduplication.
2. Exact `NETFLOW_V9_FLOW` identity enforcement on the NetFlow v9 route.
3. Central-side verification of SHA-256 checksums against submitted event
   payloads.

No schema or migration, retained database record, database account, grant,
password, TLS policy, or authentication policy was changed.

## Implementation details and security contract

Deduplication now incorporates a trusted server-side ingress namespace
(`IPFIX`, `NETFLOW_V9`, `SYSLOG`, or the separately scoped generic Event API)
alongside deployment, source kind, event type, and supplied/fallback
deduplication identity. It does not trust a caller-generated key to provide
protocol separation. Legacy dedup keys are still checked for replay
compatibility using the existing source kind, event type, and collector-ID
presence as a discriminator. Historical rows do not contain trusted route
identity, so their original ingress route cannot be proven without a schema
change.

The NetFlow v9 route accepts only the exact event type `NETFLOW_V9_FLOW`.
The IPFIX and Syslog routes retain their own protocol validation.

The checksum is SHA-256 over the canonical JSON representation of the
`events` array only (not the batch envelope or batch ID), encoded as UTF-8.
Object keys are recursively sorted; null-valued object fields are omitted;
arrays preserve order; JSON is compact. The central side recomputes this
digest and rejects missing, malformed, or mismatched values before ingestion.
Both upper- and lowercase 64-character hexadecimal digests are accepted.
Checksum failure rejects the request before any event in it reaches ingestion.
For a checksum-valid batch, event persistence remains transactional per event,
not atomic across the whole batch; individual semantic rejections may coexist
with accepted events.

Updated collectors use this checksum contract. The encrypted spool converts
an older one-event checksum only when it verifies against the exact stored
event JSON bytes; it does not repair unverifiable content. Older collector
binaries sending the former raw-event checksum directly to the updated central
routes will be rejected until upgraded. Coordinate deployment versions.

## Files changed for Batch 2

- Central implementation:
  `central-service/src/main/java/com/cybnexis/service/event/EventIngestionProtocol.java`,
  `central-service/src/main/java/com/cybnexis/service/event/EventIngestionService.java`,
  `central-service/src/main/java/com/cybnexis/service/event/EventRepository.java`,
  `central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorBatchChecksum.java`,
  `central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorIpfixController.java`,
  `central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorNetflowV9Controller.java`,
  and `central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorSyslogController.java`.
- Collector implementation:
  `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/CollectorBatchChecksum.java`,
  `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/EncryptedSpool.java`,
  `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixUdpListener.java`,
  `ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9UdpListener.java`,
  `ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogUdpListener.java`,
  and `ipfix-collector/pom.xml` (Jackson Databind dependency for canonical
  payload processing).
- Regression tests:
  `central-service/src/test/java/com/cybnexis/service/api/v1/collector/CollectorBatchChecksumTest.java`,
  `central-service/src/test/java/com/cybnexis/service/api/v1/collector/CollectorIpfixControllerTest.java`,
  `central-service/src/test/java/com/cybnexis/service/api/v1/collector/CollectorNetflowV9ControllerTest.java`,
  `central-service/src/test/java/com/cybnexis/service/api/v1/collector/CollectorSyslogControllerTest.java`,
  `central-service/src/test/java/com/cybnexis/service/event/EventIngestionDeduplicationTest.java`,
  and `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/CollectorBatchChecksumTest.java`.
- Documentation updated:
  `docs/phase4-step5-final-validation-report.md`,
  `docs/phase4-step5-cross-protocol-validation-report.md`,
  `docs/phase4-step5-unified-telemetry-architecture.md`,
  `docs/phase4-step5-acceptance-matrix.md`,
  `docs/phase4-step5-environment-readiness-report.md`, and
  `docs/phase4-implementation-roadmap.md`.

The central tests cover protocol-separated identical keys, same-protocol
replay, different keys, legacy replay, malformed/missing identity, concurrent
duplicate handling, exact and invalid NetFlow event types, and valid/missing/
malformed/incorrect/tampered checksums. Batch checksum rejection is checked
before ingestion. Collector tests cover canonicalization, property order,
whitespace, null fields, mutation, array ordering, malformed JSON, and guarded
legacy spool conversion.

## Focused regression tests

| Scope | Exact command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| Central dedup, route identity and checksum | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' '-Dtest=CollectorBatchChecksumTest,CollectorNetflowV9ControllerTest,CollectorSyslogControllerTest,CollectorIpfixControllerTest,EventIngestionDeduplicationTest' test` | 22 | 22 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Collector checksum, spool, delivery and Syslog | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' '-Dtest=CollectorBatchChecksumTest,EncryptedSpoolTest,CentralIngestionClientTest,SyslogUdpListenerTest' test` | 26 | 26 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |

These are focused selectors, not substitutes for the complete module runs
below.

## Complete regression and package validation

Commands were run sequentially with Maven 3.9.9:

| Scope | Exact command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| Complete collector module | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' test` | 76 | 76 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Complete central-service suite | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' test` | 100 | 93 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |
| Default collector package, tests enabled | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' package` | 76 | 76 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Syslog-profile collector package, tests enabled | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' -Psyslog package` | 76 | 76 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service package, tests enabled | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' package` | 100 | 93 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |

The 7 central skips are six Docker-dependent database tests (no usable Docker
environment) and one opt-in MariaDB atomicity test (enablement property unset).
The collector total comprises 25 IPFIX/sequence, 16 NetFlow v9, 12 Syslog,
and 23 shared client/checksum/spool/metrics tests.

## Asynchronous test timing and remaining limitations

The intermittent central asynchronous processing timeout recorded during
Batch 1 did not recur in either complete Batch 2 central invocation (`test`
or `package`); each reports 8/8
`EventProcessingIntegrationTests` passing. Earlier full-suite test-only
invocations had asynchronous assertion errors, and this batch does not modify
those tests or processing code. Two passing full runs are not sufficient to
establish that the timing issue is resolved or identify its cause. No
collector-side Syslog timeout recurred in the sequential full-module or
package runs. An earlier combined collector invocation had a Syslog listener
timeout while the central suite was running concurrently; the isolated
Syslog-containing focus passed afterward, as did these sequential full-module
and package runs. This does not establish a root cause for that separate
timing event.

These validations do not demonstrate collector-to-central checksum
interoperability over live mTLS, database persistence for all three protocols,
real exporter compatibility, OIDC-authorized readback, production monitoring,
or production readiness. No real network target was contacted.

| Acceptance item | Result |
|---|---|
| Server-side protocol-scoped deduplication and replay compatibility | PASS (unit/regression evidence; historical route identity remains inferential for legacy rows) |
| Exact NetFlow v9 event type validation | PASS |
| Shared canonical checksum contract and central verification | PASS (synthetic tests; live end-to-end interoperability NOT RUN) |
| Focused and complete collector regressions/packages | PASS |
| Complete central-service regression/package | PASS; 7 environment/opt-in skips |
| Previously observed asynchronous processing timing issue | PARTIAL / NOT RESOLVED; not reproduced in two current full runs, cause/stability unverified |
| Per-source fairness, retry metrics, strict encrypted spool cap, complete read-model fields | NOT IMPLEMENTED in Batch 2 |
| Live mTLS/MariaDB, real exporters, OIDC readback, production monitoring | BLOCKED / NOT RUN |

Step 5 remains **PARTIAL**. The Batch 1 validation record follows and is
retained as historical evidence.

---

# Phase 4 Step 5 Remediation Batch 1 — Final Validation

**Validation date:** 2026-11-24  
**Batch result: PASS. Overall Phase 4 Step 5: PARTIAL.**

Batch 1 implements only:

1. NetFlow v9 RFC 3954 header `Count` reconciliation.
2. Explicit bounded spool-admission failure accounting.

No central-service source, schema, migration, retained database row, account,
grant, or password was changed. TLS, authentication, authorization, provenance,
queue capacity, spool capacity, and retry/acknowledgement semantics were not
weakened or expanded.

## Implementation and protocol limits

RFC 3954 Section 5.1 defines header `Count` as the sum of Options FlowSet,
Template FlowSet, and Data FlowSet **records**. It is not the number of
FlowSets. The parser now counts Template Records, Options Template Records,
and Data Records, rejects a mismatch before committing staged templates, and
continues to expose the Data Record count separately.

The NetFlow v9 parser validates and counts Options Template Records but does
not retain their definitions or decode Options Data Records. An Options Data
FlowSet whose template is unavailable is rejected; real device behavior has
not been validated.

The shared encrypted spool now classifies capacity rejection, encryption
failure, temporary-file write failure, disk I/O failure, and other persistence
failure.
Counters are aggregate and fixed-cardinality, with no per-source metric state.
`persistedPackets` increments only after successful admission;
`successfulDeliveries` still requires the existing matching central ACK.
Collectors report rejected input and the specific spool failure category when
admission fails.

## Focused regression tests

Exact command:

```powershell
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' '-Dtest=NetflowV9ParserTest,EncryptedSpoolTest,IpfixMetricsTest,IpfixUdpListenerTest,NetflowV9UdpListenerTest,SyslogUdpListenerTest' test
```

**39 tests; 39 passed; 0 failures; 0 errors; 0 skipped; BUILD SUCCESS; exit 0.**
Coverage includes correct, low, and high Count; template-only, Options
Template, Data, and multiple-FlowSet packets; malformed/truncated input;
successful spool admission; capacity, injected encryption, temporary-write,
disk-I/O and final-move failures; and successful/capacity-rejected admission accounting
for IPFIX, NetFlow v9, and Syslog.

An earlier focused run had two timing assertion failures (ACK completion and
capacity/rejection counter ordering). The tests were corrected to wait for
the corresponding state transitions; this final focused invocation passes.

## Complete regression and package validation

| Scope | Exact command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| Complete collector module | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' test` | 70 | 70 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service suite (latest test-only invocation) | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' test` | 82 | 74 | 0 | 1 | 7 | BUILD FAILURE; exit 1 |
| Default collector package, tests enabled | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' package` | 70 | 70 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Syslog-profile collector package, tests enabled | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' -Psyslog package` | 70 | 70 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service package, tests enabled | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' package` | 82 | 75 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |

Collector breakdown: IPFIX 25, NetFlow v9 16, Syslog 12, and shared
telemetry 17; these subtotals sum to the 70-test module total. Central skips:
six Docker-dependent database tests because Docker was unavailable, and one
opt-in MariaDB atomicity test because its enablement property was unset.

Central test-only reruns were inconsistent. The initial full run, started
concurrently with the collector suite, exited 1 with one
`UnfinishedStubbingException` in
`EventProcessingIntegrationTests.processingRowInsertFailureRollsBackEventAndRetryIsIdempotent`
(test line 85): 82 tests, 74 passed, 0 failures, 1 error, 7 skipped. An
isolated full-suite rerun passed 75 tests with 7 skips. A later isolated
`mvn test` invocation exited 1 with a timeout in
`processingWriteFailureRollsBackDetectionsAndSchedulesConsistentRetry`:
expected `RETRY_SCHEDULED`, observed `PROCESSED` within 10 seconds (82 total,
74 passed, 1 error, 7 skipped). The specific test passed when run alone
(1/1, exit 0), and the latest full `central-service package` passed 75/82
with 7 skipped. No central source or tests were modified; the cause of the
timing variation is not established. The two test-only errors are retained as
validation limitations, not attributed to this collector-only remediation.

A prior complete collector run also had a timing assertion failure in the
new NetFlow listener accounting test: it observed the successful-delivery
counter before the accepted-packet counter advanced. The assertion now waits
for both counters; the final focused suite, full collector suite, and both
collector packages pass.

An initial focused Maven invocation used a relative POM path from the parent
workspace and exited 1 because the POM was not found. The absolute-path
invocation above is the successful validation command.

## Regression comparison and acceptance

| Suite | Previous baseline | Batch 1 final | Change |
|---|---:|---:|---|
| Complete collector module | 59 passed | 70 passed | +11 focused regressions |
| Central service | 75 passed, 7 skipped | 75 passed, 7 skipped in package; test-only reruns included 2 timing errors | No central source changes |

| Acceptance item | Result |
|---|---|
| NetFlow v9 header Count reconciliation | PASS |
| Spool admission outcomes explicitly categorized across all collectors | PASS |
| Shared spool success and injected failure categories | PASS |
| Complete collector regression and packages | PASS |
| Central-service full suite/package | PARTIAL | Latest package passed 75/82 with 7 skips; standalone test-only reruns had two intermittent errors in async processing assertions. |
| Exact encrypted on-disk spool-cap enforcement | NOT FIXED in this batch |
| Retry-attempt consistency and other prior audit findings | NOT FIXED in this batch |
| Real exporter/device compatibility | BLOCKED / NOT RUN |
| Live collector-to-central mTLS and MariaDB E2E | NOT RUN |
| OIDC-authorized event readback | BLOCKED / NOT RUN |
| Production monitoring/readiness and production qualification | NOT RUN |

All protocol traffic in the new listener tests was synthetic and loopback-only.
These results do not establish real exporter compatibility, live mTLS, MariaDB
end-to-end behavior, or production readiness. Step 5 remains **PARTIAL**.

See the [cross-protocol validation report](./phase4-step5-cross-protocol-validation-report.md),
[unified architecture report](./phase4-step5-unified-telemetry-architecture.md),
[environment readiness report](./phase4-step5-environment-readiness-report.md),
and [acceptance matrix](./phase4-step5-acceptance-matrix.md).
