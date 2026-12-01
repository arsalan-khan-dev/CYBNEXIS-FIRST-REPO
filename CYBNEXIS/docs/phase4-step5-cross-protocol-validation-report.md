# Phase 4 Step 5: Cross-Protocol Validation Report

## Batch 11 provenance enforcement follow-up (2026-11-27)

**Result: IMPLEMENTED AND FAIL-CLOSED; Step 5 remains PARTIAL.**

- IPFIX, NetFlow v9 and Syslog defaults are now `UNKNOWN`.
- Configured `REAL` is rejected by each UDP collector.
- Central API and collector routes reject `REAL` for the currently supported
  UDP protocols; no collector authentication or source allowlist is treated
  as physical-exporter verification.
- Central policy requires authenticated/payload collector identity,
  deployment, protocol and matching provenance. Empty policy lists reject
  collector ingestion.
- Historical persisted provenance is unchanged; no schema migration was used.
- Swing event/alert presentation distinguishes `SIMULATION`, `UNKNOWN`, and
  persisted `REAL` labels it as unverified.
- Focused collector tests passed 19/19; full collector suite passed 91/91.
- Focused central provenance tests passed 30/30; full central suite passed
  116, with 7 skips (6 Docker/Testcontainers, 1 opt-in MariaDB).
- Desktop compile/TestSuite passed 15 test groups; repository DB integration
  remained opt-in/skipped.

This evidence does not establish live exporter provenance, physical device
identity, mTLS, MariaDB, OIDC or operational acceptance.

**Validation date:** 2026-11-25  
**Updated:** 2026-11-27 for Remediation Batch 7.
**Overall result: PARTIAL.** Synthetic tests and source-level corrections
validate selected shared-pipeline behaviors. This is not a real-exporter,
live-mTLS, MariaDB, or production-readiness claim.

## Batch 6 lifecycle follow-up (2026-11-27)

The central event worker now persists an alert for each matching deterministic
detection before committing PROCESSED, and the alert/incident read models and
Swing panels expose stored relationships. Controlled H2 failure injection,
rollback/retry, authorization, DTO compatibility, and desktop tests passed.
Central regression: 102 passed, 7 skipped; default and Syslog collector
packages: 82/82 each; desktop: 15 test groups passed, optional DB test skipped.
This does not upgrade the cross-protocol collector-to-database E2E rows below:
NetFlow v9/Syslog route-to-database, live mTLS, MariaDB alert-lock concurrency,
real exporter, and provider-backed OIDC remain NOT RUN/BLOCKED. Incident
creation is manual until a product owner approves a correlation policy. See
the [Batch 6 lifecycle report](./phase4-batch6-lifecycle-validation-report.md).

## Summary findings

| Finding | Result | Evidence |
|---|---|---|
| Protocol boundaries and central identity | PASS | Separate IPFIX, NetFlow v9, and Syslog parsers/routes remain; IPFIX central route now rejects non-IPFIX source/event identities. |
| Normalization and provenance | PARTIAL / REAL DISABLED | Batch 11 supersedes the earlier collector-ID-only REAL check: current UDP collectors and central ingestion reject REAL. Protocol-specific event types and metadata remain distinct; live exporter authentication is not implemented. |
| Cross-protocol deduplication | PASS | Batch 2 adds trusted server-side ingress namespaces to deduplication; legacy replay remains constrained by stored source kind, event type, and collector-ID presence. Legacy rows cannot prove historical route identity without schema change. |
| NetFlow v9 event identity | PASS | Batch 2 requires exact `NETWORK_FLOW` / `NETFLOW_V9_FLOW` identity; arbitrary `NETFLOW_V9_` values and cross-protocol identities are rejected before ingestion. |
| Shared encrypted spool and verified checksum acknowledgement | PASS (local NTFS multi-JVM synthetic) | Batch 2 defines one canonical `events`-array checksum and recomputes it centrally on all three routes. Batch 7 adds OS file locking, shared policy checks and separate-JVM admission/replay/ACK tests on local NTFS. Live cross-process mTLS, network-filesystem and cross-OS qualification remain NOT RUN. |
| Spool disk-cap accounting | PASS (local NTFS multi-JVM synthetic) | Batch 3 accounts actual `.enc`/`.tmp`/`.corrupt` storage and encrypted record length. Batch 7 serializes separate-process admissions and verifies the configured cap boundary; lock and policy metadata do not count toward the cap. Power-loss and unsupported filesystem behavior remain unqualified. |
| Retry and replay metrics | PASS | Batch 3 exposes bounded direct/replay attempt, retryable/permanent failure, replay success/failure, pending-record and spool-storage metrics consistently across all protocol listeners. Synthetic tests pass; live central observation is NOT RUN. |
| Protocol-aware central event read model | PASS (synthetic) | Batch 4 exposes typed optional IPFIX, NetFlow v9, and Syslog contexts from existing persisted fields, only for matching source-kind/event identities. Readback tests cover all three protocols. |
| Detection/rule metadata authorization | PASS (synthetic) | Detection summaries are loaded only for callers with `DETECTION_READ`, and deployment-scoped repository queries preserve isolation. An event reader without detection permission cannot receive detections. |
| Desktop investigation context | PASS (synthetic) | Swing selection drives a separate details pane; DTO compatibility, provenance, protocol navigation, and long Syslog rendering are tested. JDK 21 compiled using the existing Java 17 source/target configuration. |
| Secret handling in read context | PASS (synthetic) | Typed metadata uses protocol-specific key allowlists. Sensitive collection-metadata keys and secret-like Syslog message/structured-data values are redacted in read responses; persisted source data is not modified. |
| NetFlow v9 template mutation | PASS | Staged definitions commit only after full datagram validation. Malformed-late-FlowSet regression verifies a bad replacement does not alter the cached template. Decoded-record metrics are committed only after whole-message validation. |
| NetFlow v9 oversized datagrams | PASS | Receive buffer now includes one detection byte; a 21-byte loopback datagram against a 20-byte configured limit is rejected and counted. |
| IPFIX latency accounting | PASS | Delivery latency is recorded on both successful and failed per-record attempts, including serialization failure paths. |
| Queue/source fairness | BLOCKED | Fixed worker sharding permits shard contention; no per-source limiter or fair scheduler exists. Rate/burst/quota/state limits are owner decisions and are not invented. |
| Operational readiness | PARTIAL | All three optional loopback health endpoints expose queue depth and process liveness. `centralDeliveryReadiness` is `NOT_PROBED`; monitoring and thresholds are not deployed. |
| Central persistence for each protocol route | NOT RUN | Mock-central tests and general central H2 event-processing tests are not a combined collector-to-route-to-database run for all three protocols. |
| Real exporter, live TLS/MariaDB, and OIDC readback | BLOCKED | No authorized exporter or configured OIDC reader was available; no live cross-protocol mTLS/MariaDB run was executed. |

## Remediation Batch 4 — Read model and desktop investigation context (2026-11-27)

**Result: PASS for synthetic acceptance; Step 5 remains PARTIAL.**

Central event reads now build an optional typed context from stored values for
exact IPFIX, NetFlow v9, and Syslog identities. The API preserves existing
response fields and adds no schema migration. Context metadata is allowlisted;
secret-like values in returned metadata and Syslog text are redacted. Detection
summaries remain separate from protocol severity and are returned only when
`DETECTION_READ` is granted. Existing event-read authorization and deployment
isolation are unchanged. Secret removal is best-effort pattern redaction, not
a comprehensive secret scanner; persisted values are not rewritten.

The Swing event table remains compact. Selecting a row displays common event
fields first, followed by protocol-specific fields in a wrapped scrollable
pane. The desktop DTO accepts legacy responses without context; tests cover
protocol mismatch, provenance, Syslog long text, and selection navigation.

| Validation | Result |
|---|---|
| Focused central readback/API authorization (`EventProcessingIntegrationTests`) | 10/10 passed; 0 failures/errors/skips |
| Central `mvn package` | Exit 0; 95 passed, 7 skipped (6 Docker/Testcontainers, 1 opt-in MariaDB), 0 failures/errors |
| Default collector `mvn package` | Exit 0; 82 passed, 0 skipped/failures/errors |
| Syslog `mvn -Psyslog package` | Exit 0; 82 passed, 0 skipped/failures/errors |
| Desktop Java 17 source/target compilation on JDK 21 and full `TestSuite` | Exit 0; 15 test groups passed; optional repository integration test skipped |

One initial desktop suite invocation reported a transient HTTP 401 mapping
assertion; two subsequent suite invocations passed. The historical central
asynchronous timeout did not recur in the final runs but remains unresolved
because earlier intermittent failures have no established root cause. No live
mTLS, MariaDB, real-exporter, or OIDC readback was performed.

## Remediation Batch 3 — Spool and retry metrics (2026-11-26)

The spool capacity calculation previously used plaintext UTF-8 size plus
existing `.enc` file bytes. Batch 3 now checks actual prospective storage:
existing `.enc`, `.tmp`, and `.corrupt` file sizes are included; existing
bytes for the target being replaced are subtracted; and the encrypted record
length, including 12 nonce bytes and 16 authentication-tag bytes, is added.
Admission is synchronized. Temporary files are quarantine-cleaned on failure,
quarantined files remain within disk accounting, and restart/recovery
recomputes usage from directory contents.

No quota is increased. A failed temporary or move write does not create an
admitted `.enc` record. Temporary/quarantine cleanup follows the existing
retention behavior and never silently deletes retained telemetry.

The shared listener metrics now expose:

- cumulative `deliveryAttempts` and `retryAttempts`;
- cumulative `retryableDeliveryFailures` and
  `permanentDeliveryFailures`;
- cumulative `successfulReplayDeliveries` and
  `failedReplayDeliveries`;
- current gauges `pendingRetryRecords` and `spoolStorageBytes`;
- existing `deliveryFailures`, `successfulDeliveries`, backlog bytes,
  queue high-water, and spool capacity/persistence counters.

Direct delivery responses classify 408/429/5xx and transport failures as
retryable; other HTTP non-ACK failures are permanent. Replay retains existing
scheduled behavior and only changes observability/classification. Retry
attempts are never counted as successful deliveries, and failed admissions
never increment persisted packets.

Validation: focused spool/status/metrics tests 21/21; protocol
spool/retry/listener focus 33/33; IPFIX 46/46; NetFlow v9 16/16; Syslog
12/12; complete collector 82/82; complete central 93 passed, 7 skipped;
default collector 82/82, Syslog profile 82/82, central package 93 passed,
7 skipped. All Maven exit codes were 0.

Three repeated `EventProcessingIntegrationTests` runs passed 8/8, exit 0.
Earlier intermittent central async timing failures are not established as
resolved because repeatability evidence is limited and prior failures
occurred. Step 5 remains PARTIAL.

## Remediation Batch 2 — Current implementation and validation (2026-11-25)

The earlier audit sections below record findings as they stood before Batch 2;
the summary table above and this section are the current status.

The central deduplication key now includes trusted ingress protocol identity
independently of caller-supplied key material. Route namespace, source kind,
event type, deployment, and event identity are length-prefixed into the
server-generated digest. Central still checks the prior legacy key for replay
compatibility under source-kind/event-type and collector-ID-presence filters.
Because old rows have no trusted ingress-route column, that compatibility
filter is not proof of their historical route.

NetFlow v9 accepts only exact `NETFLOW_V9_FLOW` identity on the route. Central
recomputes the SHA-256 digest of the canonical `events` array before
ingestion. Canonicalization recursively sorts object properties, omits null
object values, preserves array order, emits compact JSON, then hashes UTF-8
bytes. The batch envelope and batch ID are excluded. Missing, malformed, or
mismatched checksums reject the request before any event is persisted. A valid
multi-event request is not a single database transaction: each event and
processing row remain transactional individually.

Updated collectors calculate the same contract. The encrypted spool only
upgrades a one-event legacy checksum if the exact stored event bytes verify
against the old digest; unverifiable spool data is left unchanged. Older
collector binaries must be upgraded before sending batches to the changed
central checksum contract. The duplicated central/client canonicalizers
passed synthetic tests, but a live collector-to-central HTTPS/mTLS
interoperability test was not performed.

Latest validation: focused tests passed (central 22/22, collector 26/26);
complete collector module and both collector packages passed 76/76; central
`test` and `package` each passed 93 tests with 7 skips (100 reported, zero
failures/errors). Six skips require Docker and one requires opt-in MariaDB
configuration. The earlier asynchronous central processing timeout did not
recur in the two latest complete central runs, but its cause and stability are
not established. The exact commands, exit codes, test counts, and skip
details are in the [Batch 2 final validation report](./phase4-step5-final-validation-report.md).

Step 5 remains PARTIAL. Per-source fairness, strict encrypted spool disk-cap
accounting, consistent retry metrics, full protocol-specific read-model
exposure, cross-protocol live database persistence, live mTLS, real exporters,
OIDC readback, and deployed monitoring remain open or unverified.

## Corrections and regression coverage

1. **NetFlow v9 spool recovery:** the listener previously delivered synchronously but did not replay pending encrypted batches on startup or schedule retries. It now replays at startup and every 10 seconds, records backlog/failure/latency, exposes optional loopback health, and drains worker queues gracefully at shutdown. A loopback mock central returns HTTP 503 then HTTP 200; the startup-spooled record remains encrypted during outage, is replayed after recovery, and backlog reaches zero with a checksum-matched acknowledgement.
2. **NetFlow v9 template atomicity:** template updates are staged and applied only after the whole packet validates. Tests cover a malformed later FlowSet after a new template and a malformed later FlowSet after a replacement; the cache and decoded-record counters remain consistent. Zero-field template definitions are rejected rather than assigned withdrawal semantics not defined by [RFC 3954](https://www.rfc-editor.org/rfc/rfc3954.html). Template expiry and replacement remain supported.
3. **Oversized NetFlow UDP input:** the listener now receives one byte beyond its configured limit to distinguish a truncated oversized datagram from an in-limit one. A loopback test verifies rejection.
4. **Metrics:** IPFIX delivery latency is now recorded for every delivery attempt. Health snapshots include current queue depth, process-running state, and a distinct zero-valued rate-limit counter; central readiness is explicitly reported as `NOT_PROBED`.
5. **Central route identity:** IPFIX route now requires `NETWORK_FLOW` and exact `IPFIX_FLOW` identity in addition to the registered collector and deployment identity. Regression tests reject a Syslog event sent to the IPFIX route. NetFlow v9 route validation is null-safe for source kind.

No IPFIX parser semantics, Syslog parser semantics, database schema, database
accounts/grants/passwords, retained MariaDB records, or known orphan record
were changed.

## Exact validation performed

Environment: Windows, JDK 21.0.12, Maven 3.9.9, repository at
`E:\CYBNEXIS\CYBNEXIS`. All UDP and mock HTTP traffic in new tests is loopback
only; no exporter device or production network was contacted.

### Collector regression suite

Command:

```powershell
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f .\CYBNEXIS\ipfix-collector\pom.xml test
```

Result: **59 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS.**
Coverage includes IPFIX parser/listener/spool/load tests, NetFlow v9 parser and
loopback spool-recovery/oversized-datagram tests, and Syslog parser/listener
tests. The IPFIX synthetic 201-datagram burst still reports 183 queue drops,
18 accepted packets, 17 persisted records, and 17 successful mock deliveries;
this is bounded queue saturation evidence, not a capacity target.

### Central collector-route regressions

Command:

```powershell
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f .\CYBNEXIS\central-service\pom.xml '-Dtest=CollectorIpfixControllerTest,CollectorSyslogControllerTest' test
```

Result: **4 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS.** The new
IPFIX case confirms a valid collector identity cannot submit a Syslog event
through the IPFIX route. These tests use mocked ingestion/certificates and are
not a live mTLS test.

### Complete telemetry regression (2026-11-24)

The Maven reactor contains two relevant modules. `ipfix-collector` holds the
IPFIX, NetFlow v9, Syslog, and shared spool/delivery code; there is no separate
Maven module for NetFlow v9, Syslog, or shared telemetry. `central-service`
contains the ingestion routes, persistence and processing pipeline.

| Module / scope | Command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| Complete collector module (IPFIX + NetFlow v9 + Syslog + shared) | `mvn -B -f ipfix-collector/pom.xml test` | 59 | 59 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Complete central-service module | `mvn -B -f central-service/pom.xml test` | 82 | 75 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |
| Collector default package (tests enabled) | `mvn -B -f ipfix-collector/pom.xml package` | 59 | 59 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Syslog executable profile package (tests enabled) | `mvn -B -f ipfix-collector/pom.xml -Psyslog package` | 59 | 59 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service package (tests enabled) | `mvn -B -f central-service/pom.xml package` | 82 | 75 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |

The 59 collector tests break down by protocol/shared component as follows;
these counts are included in, not additional to, the module totals above:

| Coverage | Test classes | Tests passed |
|---|---|---:|
| IPFIX parser, listener, sequence tracker | `IpfixParserTest`, `IpfixUdpListenerTest`, `SequenceTrackerTest` | 24 |
| NetFlow v9 parser and UDP listener | `NetflowV9ParserTest`, `NetflowV9UdpListenerTest` | 11 |
| Syslog parser and UDP listener | `SyslogParserTest`, `SyslogUdpListenerTest` | 11 |
| Shared client, encrypted spool, exporter registry, metrics | `CentralIngestionClientTest`, `EncryptedSpoolTest`, `ExporterRegistryTest`, `IpfixMetricsTest` | 13 |

Commands were run from `E:\CYBNEXIS\CYBNEXIS` using Maven 3.9.9:

```powershell
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f ipfix-collector/pom.xml test
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f central-service/pom.xml test
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f ipfix-collector/pom.xml package
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f ipfix-collector/pom.xml -Psyslog package
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f central-service/pom.xml package
```

The 7 central-service skips were verified from Surefire XML reports:
six `CentralServiceDatabaseIntegrationTests` cases were skipped because
Docker was unavailable; `MariaDbEventAtomicityIntegrationTests` was skipped
because `cybnexis.mariadb.atomicity.enabled` was not set. These are the only
reported skipped tests. The NetFlow-specific targeted command run previously
(`-Dtest=NetflowV9*`) is narrower and separate: 11 tests passed, with no skips;
it is not substituted for the complete 59-test collector module run above.

The collector build produced both
`cybnexis-ipfix-collector-0.1.0-SNAPSHOT.jar` and the separate
`cybnexis-ipfix-collector-0.1.0-SNAPSHOT-syslog.jar`. The central build
produced `cybnexis-central-service-0.1.0-SNAPSHOT.jar`.

All automated tests passed, but IPFIX progressive paced synthetic results
varied between invocations: the 5 ms phase had 0, 7, or 20 drops out of 51,
and one 10 ms phase had 63 drops out of 101 while other invocations had zero.
This did not fail the suite. It indicates timing-sensitive bounded-shard
saturation under these local runs, not a reliable rate threshold or
production-capacity measurement. The final fixed burst consistently reported
201 received, 183 queue drops, 18 accepted, and 17 persisted/successfully
delivered; do not reconcile the separate accepted and delivered counters as
if they represented the same accounting stage.

No source or test files were changed for this regression run. No database
records, migrations, accounts, or grants were changed.

### Still required for final acceptance

- Run controlled cross-protocol collector-to-central-H2 persistence and
  duplicate/retry tests for each dedicated route.
- Obtain owner-approved exporter hardware/software and isolated network access;
  synthetic datagrams do not satisfy real-exporter validation.
- Perform live collector-to-central mTLS and MariaDB persistence/processing
  tests without touching retained/orphan records.
- Configure an owner-approved OIDC reader and perform authenticated event
  readback.
- Obtain source fairness thresholds and monitoring/readiness policy from the
  owner before implementing or claiming them.

Exact classifications are maintained in the
[acceptance matrix](./phase4-step5-acceptance-matrix.md). Environment
prerequisites and the owner-ready test plan are in the
[environment readiness report](./phase4-step5-environment-readiness-report.md).

## Source-level unified pipeline audit (2026-11-24)

**Audit result: PARTIAL; no source or test files were changed.** The detailed
protocol-by-protocol trace and ordered remediation plan are in the
[unified telemetry architecture report](./phase4-step5-unified-telemetry-architecture.md).
The following are source findings, not failures from the completed Maven
regression run.

### Confirmed PASS findings

- Each parser remains protocol-specific; IPFIX Observation Domain state,
  NetFlow v9 Source ID state, and Syslog source handling are separate.
- UDP allowlisting, bounded worker queues, encrypted local spool, central
  HTTP delivery, and checksum/batch acknowledgement are implemented. NetFlow
  v9 now replays its startup spool and retries periodically.
- Central collectors require an authenticated registered collector identity
  and deployment match. **Historical pre-Batch 11 behavior:** REAL was tied
  only to the authenticated collector ID, which did not prove exporter
  origin. Batch 11 removed that authorization path and now rejects REAL for
  current UDP routes; Syslog's configured provenance remains explicit.
- Parser output is staged until the datagram/message validates. Central event
  and processing-row persistence is transactional per event; durable work is
  recovered by the bounded processing dispatcher.
- Collectors use only central HTTP routes and have no direct database path.

### Confirmed defects / enforcement gaps

1. Central deduplication uses deployment ID plus caller-provided
   `deduplicationKey`; route/protocol namespace is not independently enforced.
   Current generated key strings are distinct, and no collision was observed,
   but an identical supplied key across routes can cause a false duplicate.
2. The central database insert retains protocol-specific columns, but
   `CentralEvent` and `EventRepository.map()` omit exporter identity,
   interface/sampling metadata, Syslog facility/severity, message and
   structured attributes. These fields are unavailable through the current
   central event read model and event processing input.
3. **FIXED in remediation batch 1:** NetFlow v9 header `Count` is now
   reconciled to Template Records, Options Template Records, and Data Records
   before staged templates are committed. The parser reports Data Record count
   separately from header Count and FlowSet count.
4. **FIXED in remediation batch 1:** spool admission failures now have
   capacity, encryption, temporary-write, disk-I/O, and other-persistence
   counters.
   `persistedPackets` increments only after successful admission, and failed
   event admission prevents the affected input from being counted accepted.
   Flow accepted counters remain datagram-level; spool category counters are
   per failed event and make that stage explicit.
5. Replay failure/retry metrics are inconsistent: no retry-attempt counter
   exists; IPFIX and Syslog don't increment replay failures for each false
   delivery response; NetFlow v9 increments at most once per cycle when
   backlog remains.
6. The configured spool size check is not an exact on-disk bound: it checks
   plaintext size against existing encrypted-file size and omits AES-GCM
   nonce/tag overhead and temporary/quarantined files.
7. NetFlow v9 route accepts any event type beginning `NETFLOW_V9_`, not only
   the currently emitted `NETFLOW_V9_FLOW`.
8. Central routes validate the checksum's hex format and echo it, but do not
   recompute it from the received event payload. The collector's matching ACK
   therefore confirms echoed batch/checksum values, not server-side payload
   digest verification. mTLS protects the transport but is a distinct control.

### Design limitations

- Source/domain hashing pins each source to one single-threaded worker shard.
  Synchronous spool I/O and central HTTP delivery (15-second request timeout)
  block that shard; one noisy source or hash collision can saturate its shard
  while other shards are idle. This is bounded but not fair scheduling.
- `rateLimitedPackets` is exposed but no limiter increments it. Per-source
  metrics are absent and no per-source rate limit exists.
- Health endpoints are unauthenticated HTTP bound to loopback. They disclose
  counters/backlog sizes but not credentials or payloads; local processes can
  access them. They return process status and `centralDeliveryReadiness:
  NOT_PROBED`, not an actual delivery-ready signal.
- Fixed 10-second spool replay has no per-record backoff, retry-age/attempt
  limit, or permanent-rejection quarantine policy. The bounded spool limits
  disk intent, not replay work duration.
- Collector tests cover mock central delivery; central H2 tests cover general
  processing. Live mTLS, three-route persistence, cross-protocol duplicate
  behavior, MariaDB and OIDC readback remain NOT RUN/BLOCKED.

### Owner decisions and remediation order

Before fairness implementation, obtain owner-approved rate/burst, per-source
queue quota, tracked-source cardinality, idle expiry, overflow policy, and
throttle semantics. Also decide whether the event read API must expose the
stored protocol-specific fields; define permanent central rejection and retry
retention behavior; and approve monitoring/readiness thresholds.

Recommended order: (1) test/fix NetFlow header Count consistency and explicit
spool-admission loss accounting; (2) enforce protocol-scoped deduplication and
exact NetFlow event type while preserving compatibility with stored keys;
(3) make spool capacity reflect encrypted disk usage; (4) unify retry and
failure counters; (5) restore protocol-specific fields in the central model/API
if approved; (6) implement bounded fairness only after owner limits; and
(7) define readiness/monitoring then run focused and full regressions. Do not
raise queue capacities as a substitute for fairness.

Step 5 remains PARTIAL. Remediation batch 1 addresses only NetFlow v9 header
Count validation and spool-admission accounting. The latest full collector
result is 70/70; central package validation is 75/82 with seven skipped;
the remaining source findings and real-exporter, live-mTLS, MariaDB and OIDC
gates are not cleared.

## Remediation batch 1 final validation (2026-11-24)

**Result: PASS for this remediation batch; overall Step 5 remains PARTIAL.**
The RFC 3954 Count semantics and the five typed spool-admission failure
categories are covered by deterministic parser/spool tests and loopback
collector accounting tests. No central-service source was changed.

### Focused regressions

Command:

```powershell
& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' '-Dtest=NetflowV9ParserTest,EncryptedSpoolTest,IpfixMetricsTest,IpfixUdpListenerTest,NetflowV9UdpListenerTest,SyslogUdpListenerTest' test
```

Final result: **39 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS,
Maven exit 0.** Coverage includes low/high Count mismatches, valid template-only,
Options Template, data and multiple-FlowSet packets; malformed/truncated
packets; capacity, encryption, temporary-write, disk-I/O, final-move and successful
spool admission; and capacity rejection/success accounting in all three
collector paths.

An earlier focused run had two timing-only test assertion failures: one read
the delivery counter before the mock ACK completed, and another observed the
capacity counter before the packet rejection counter incremented. The tests
now wait for both state transitions; the final focused run above passes.

### Complete regressions and package builds

Commands were run from PowerShell using Maven 3.9.9:

| Scope | Exact command | Tests | Passed | Failures | Errors | Skipped | Maven result |
|---|---|---:|---:|---:|---:|---:|---|
| Complete collector module | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' test` | 70 | 70 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service suite (latest test-only invocation) | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' test` | 82 | 74 | 0 | 1 | 7 | BUILD FAILURE; exit 1 |
| Default collector package (tests enabled) | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' package` | 70 | 70 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Syslog-profile collector package (tests enabled) | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml' -Psyslog package` | 70 | 70 | 0 | 0 | 0 | BUILD SUCCESS; exit 0 |
| Central-service package (tests enabled) | `& 'C:\tools\apache-maven-3.9.9\bin\mvn.cmd' -B -f 'E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml' package` | 82 | 75 | 0 | 0 | 7 | BUILD SUCCESS; exit 0 |

The 70 collector tests break down to IPFIX 25, NetFlow v9 16, Syslog 12,
and shared telemetry 17. The seven central skips are six Docker-dependent
database tests (Docker unavailable) and one opt-in MariaDB atomicity test
(enablement property unset).

Central-service test-only reruns were not consistently green. The initial
run, started in parallel with the collector suite, reported one
`UnfinishedStubbingException` in
`EventProcessingIntegrationTests.processingRowInsertFailureRollsBackEventAndRetryIsIdempotent`
(test line 85): 82 tests, 74 passed, 0 failures, 1 error, 7 skipped; exit 1.
An isolated full-suite rerun then passed 75 tests with 7 skips. A later
isolated `mvn test` invocation reported a timeout in
`processingWriteFailureRollsBackDetectionsAndSchedulesConsistentRetry`:
expected `RETRY_SCHEDULED`, observed `PROCESSED` within 10 seconds (82 tests,
74 passed, 1 error, 7 skipped; exit 1). The specific test passed when run
alone (1/1, exit 0), and the latest complete `central-service package` test
run passed 75/82 with 7 skipped (exit 0). No central-service source or tests
were modified. These inconsistent outcomes indicate existing asynchronous
test timing sensitivity; causation is not established. Treat the two failed
test-only invocations as validation limitations, not as changes from this
collector-only remediation. The smallest next step is to investigate/stabilize
the failing asynchronous assertions in a separate approved task.

An initial focused Maven command used a relative POM path from the workspace
parent and exited 1 because the POM was not found. It was rerun with the
absolute POM path shown above. No database rows, migrations, accounts, grants,
or passwords were modified. Real exporter compatibility, live mTLS, MariaDB
end-to-end, OIDC readback, and production readiness remain unverified.

## Remediation Batch 7 — Shared spool and NetFlow v9 packaging (2026-11-27)

The shared spool now uses same-JVM coordination plus OS-backed file locks.
Separate-JVM tests passed for concurrent admissions at the capacity boundary,
parallel writers, replay exclusivity, ACK/replay overlap, process termination
while holding a lock, and restart recovery of an interrupted temporary record.
The cap counts `.enc`, `.tmp`, and `.corrupt` data; lock/policy metadata is
excluded. Processes must agree on canonical directory, key, and capacity.
The tested platform is Windows 10/JDK 21.0.12 on local NTFS; NFS/SMB,
cross-host, Linux/macOS, host power-loss, and disk-full behavior are not
qualified.

The `netflow-v9` Maven profile now emits a dependency-complete
`-netflow-v9.jar` whose manifest selects the NetFlow v9 application. A direct
packaged-JAR loopback smoke test reached the NetFlow v9 parser, delivered one
normalized event to a mock central endpoint, verified its acknowledgement,
and exited cleanly on `stop`. The default IPFIX and Syslog artifacts rebuilt
and launched in disabled-by-default mode. No real exporter, live mTLS, or
database was used.

Final collector regression: **89 passed, 0 failed, 0 errors, 0 skipped**.
All three package builds and the packaged NetFlow v9 smoke test exited 0.
Central regression: 109 tests discovered, 102 passed and 7 skipped (6
Docker/Testcontainers and 1 opt-in MariaDB); desktop was not rerun, with the
Batch 6 baseline remaining 15 TestSuite groups passed and the optional DB
test skipped. Full commands, artifact evidence, source audit and residual
limitations are in the [Batch 7 report](./phase4-batch7-collector-deployment-hardening-report.md).

Overall readiness remains **NOT QUALIFIED FOR PILOT DEPLOYMENT** and Step 5
remains **PARTIAL**. Real exporter compatibility, cross-platform locking,
power-loss/storage qualification, live mTLS/database, OIDC, service
management, monitoring, backup/restore, and owner acceptance remain open.

## Batch 8 real-infrastructure gate (2026-11-27)

The real-infrastructure gate is BLOCKED. No authorized exporter, isolated
network, collector/central host, MariaDB target, approved CA/certificate,
collector identity, or OIDC reader was available. No live protocol,
mTLS, database, OIDC, recovery, or central-desktop workflow was attempted.

Desktop compilation and the custom TestSuite were rerun locally; all 15
TestSuite groups passed on JDK 21.0.12 with Java 17 source/target. The
optional repository DB test was skipped. This result is not central
readback or real-infrastructure evidence.

See the [Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md)
and [environment readiness report](./phase4-step5-environment-readiness-report.md).
No pilot qualification is claimed.
