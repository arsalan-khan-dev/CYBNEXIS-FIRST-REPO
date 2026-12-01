# Phase 4 Step 2 Final Validation Report

**Validation date:** 2026-11-23  
**Overall status:** Phase 4 Step 2 PARTIAL; Phase 4 Step 3 synthetic implementation PARTIAL

The controlled IPFIX path, mTLS delivery, isolated H2 persistence, and
collector/spool recovery were demonstrated with local, controlled traffic.
The TLS startup message has been traced to Tomcat's file-path logging of
Spring Boot's in-memory TLS stores; profile-only tests rejected missing,
expired, and untrusted client certificates. The Step 2 gate remains open
because authorized API retrieval was not run. Event-ingestion and processing
worker atomicity corrections have now passed controlled failure-injection
tests against both H2 and the dedicated MariaDB 10.4.32 database. The full
central suite and normal package build also pass. The retained orphan row was
not modified or deleted.

## Validation status

| Category | Status | Evidence / limitation |
|---|---|---|
| IPFIX parser tests | PASS | Collector suite: 20 tests, 0 failures, 0 errors, 0 skipped. |
| IPFIX template/data UDP reception | PASS | Local approved exporter sent a template and one valid flow record to UDP 53486. |
| Normalization and REAL provenance | PASS | H2 row has REAL provenance and the expected flow fields and timestamps. |
| Exporter allowlist | PASS | 127.0.0.1/32 accepted; a valid datagram from 127.0.0.2 created no event. UDP source IP is not cryptographic authentication. |
| Malformed and oversized UDP | PASS | Invalid-version and 1401-byte datagrams were sent against a 1400-byte limit; neither created an event. Live metric-counter values were not independently read. |
| Template lifecycle and cache isolation | PARTIAL | Unit coverage for refresh/replacement, expiry, withdrawal, exporter/domain isolation, and missing templates; total domain bounds and malformed template boundaries are not qualified. |
| Sequence diagnostics | PARTIAL | Unit coverage for gaps, duplicates, wraparound, and out-of-order classification; options-template data count and restart identity are not qualified. |
| Central duplicate delivery | PASS | Replayed the same flow after a collector restart; one matching database row remained and the spool was empty. |
| mTLS trusted collector delivery | PASS | Collector delivered the live flow and the central API acknowledged it. Collector used the dedicated server-CA truststore and client certificate. |
| Missing client certificate | PASS | Profile-only HTTPS request failed with `SSLHandshakeException` before receiving an HTTP response. |
| Expired/untrusted client certificate | PASS | A test-CA-signed expired certificate and a same-CN certificate signed by a different CA both failed with `SSLHandshakeException`. |
| Server certificate validation | PASS | The collector delivered through its dedicated CA truststore; a separate client using only the rogue CA rejected the server with `SSLHandshakeException`. |
| No insecure TLS downgrade | PASS | HTTPS requires configured key and trust stores; no fallback is implemented. Plain HTTP is restricted to explicitly configured loopback development. |
| TLS startup log investigation | PASS | The Tomcat message is from the embedded HTTPS connector and reports file-path metadata. Spring Boot applies the configured stores as in-memory objects; runtime certificate fingerprint and handshake tests confirm the effective stores. |
| Encrypted spool at rest | PASS | Pending `.enc` file remained during central unavailability; plaintext sentinels were absent. AES-GCM and spool limits also have unit coverage. |
| Collector restart and recovery | PASS | Collector restarted with one encrypted batch pending while central was unavailable. After central restarted, replay was acknowledged and the spool entry removed. |
| H2 V1-V4 migrations | PASS | Dedicated `mtls-test` profile validated all four migrations and reported schema version 4. |
| H2 persistence | PASS | Direct inspection of the isolated H2 database found the persisted REAL flow shown below; the earlier recovery run confirmed replay did not add a duplicate. |
| Retrieval through authorized central API | NOT RUN | No `EVENT_READ` OIDC identity or provider configuration was available. |
| Collector identity without `EVENT_READ` | PASS | Authenticated collector request to `GET /api/v1/events` returned HTTP 403. |
| Backend OIDC resource-server implementation | IMPLEMENTED | Nimbus JWT decoder uses configured HTTPS JWKS, issuer/audience validators, expiry checks, and role-claim mapping; disabled by default until configured. |
| Provider configuration | NOT CONFIGURED | Desktop config explicitly disables OIDC and has blank issuer/endpoints/client ID/audience; OIDC environment settings are absent from process, user, and machine scopes. |
| Desktop central-mode configuration | NOT CONFIGURED | `src/config.properties` selects LEGACY mode, central API is disabled with an empty base URL, and corresponding environment variables are absent. |
| Desktop Authorization Code + PKCE implementation | IMPLEMENTED / NOT CONFIGURED | Swing status-bar sign-in/logout action now invokes the existing PKCE client, retains tokens only in memory, verifies `/api/v1/me`, and fails closed; owner-approved provider settings remain absent. |
| Automated token-validation tests | PASS (test-only) | The central suite's 11 OIDC authentication tests use isolated synthetic keys and `issuer.example.test`; they cover signature, issuer, audience, expiry, subject/expiry presence, role mapping, and insufficient role. Not real-provider evidence. |
| Live Authorization Code + PKCE login | NOT RUN / BLOCKED | No owner-configured provider, public client registration, or approved reader identity is available. No live authentication was attempted. |
| Authorized desktop `EVENT_READ` readback | NOT RUN / BLOCKED | Requires a real provider-issued access token with the configured API audience and `groups` access-token claim containing `READ_ONLY_AUDITOR`; desktop login integration is implemented but has no real configuration. |
| Live missing/invalid/expired/insufficient-token checks | NOT RUN | Automated synthetic-token tests are not evidence of provider-issued-token behavior. The collector-only 403 is separately PASS. |
| MariaDB target/account/server | PASS | Read-only checks confirmed `cybnexis_local`, `cybnexis_local@127.0.0.1`, MariaDB 10.4.32. |
| Migration safety preflight | PASS | V1-V3 successful; deployment `local-dev`; expected nine tables; no V4 columns/index/check constraint existed before startup. |
| Fixed datasource and empty-password handling | PASS | Exact URL and owner-confirmed empty password supplied only to the central-service child process; no password was logged or persisted. |
| Flyway V1-V4 history | PASS | Startup validated four migrations and applied V4; read-only history query confirmed versions 1-4 all `success=1`. |
| MariaDB V4 schema | PASS | Seven columns, expected index columns/order, and provenance CHECK clause verified through `information_schema`. |
| MariaDB grants | PASS (owner-reported) | Previously reported database-scoped grants; no grants were changed. |
| MariaDB live IPFIX insertion and processing | PASS | Row ID 2 persisted REAL flow data and one `PROCESSED` processing row through UDP, parser, mTLS collector delivery, and central ingestion. |
| MariaDB duplicate delivery | PASS | Same logical record replayed; event/processing row counts remained one, collector acknowledged, and spool was empty. Raw HTTP body was not captured; acknowledgment was verified through the client's strict response predicate. |
| MariaDB initial failed insertion artifact | FAIL (fixed defect; artifact retained) | Row ID 1 is REAL/QUEUED with no processing row after generated-key lookup failed. It was not edited or deleted. |
| Initial retained-row investigation | PASS | Before MariaDB atomicity tests, SELECT found the known row 1 orphan and row 2 processed: 2 events, 1 processing row, 0 detections, 1 orphan. |
| MariaDB event/processing-row insertion atomicity | PASS | MariaDB 10.4.32 injected failure on processing-row insertion returned `PERSISTENCE_ERROR`; event and processing counts stayed unchanged; retry was accepted and replay deduplicated. |
| MariaDB worker detection-insert failure | PASS | Injection occurred inside an active transaction. No detection or partial status remained; both statuses became `RETRY_SCHEDULED`, then recovery processed the event once. |
| MariaDB worker processed-status failure | PASS | Failure after detection insert and processing-row status update rolled back both writes; both statuses became `RETRY_SCHEDULED`, then recovery processed the event once. |
| MariaDB transaction runtime evidence | PASS | Test observed active Spring transactions at event/processing insert, detection insert, processed-state update, and retry-state updates. |
| MariaDB atomicity-test row counts | PASS | Initial baseline `2/1/0/1` events/processing/detections/orphans; final `7/6/5/1`. Intermediate expanded-run checkpoints were `6/5/3/1` after detection rollback and `7/6/4/1` after processed-state rollback. |
| Static review of V4 SQL | PASS | Reviewed and then executed against MariaDB 10.4.32. |
| Targeted H2 migration/persistence/provenance tests | PASS | 12 tests, 0 failures, 0 errors, 0 skipped; H2 only, not MariaDB compatibility evidence. |
| Focused event-processing tests | PASS | `EventProcessingIntegrationTests`: 7 tests, 0 failures, 0 errors, 0 skipped. The suite includes ingestion rollback/retry/deduplication and worker processing rollback/retry regressions. |
| Queue saturation / live resource limits | PARTIAL | Synthetic burst and paced-load tests measured queue saturation, backlog and heap. No owner-approved sustained throughput or real-exporter capacity target exists. |
| Performance benchmark | NOT RUN | No throughput, latency, or scalability claim is made. |
| Central Maven test suite after adding opt-in MariaDB test | PASS | `mvn test`: 77 tests, 0 failures, 0 errors; 7 skipped (6 Docker/Testcontainers tests because Docker was unavailable; MariaDB test skipped because its opt-in flag was not set). |
| Collector package | PASS | Executable collector JAR packaged successfully; 20 tests passed. |
| Central package after adding opt-in MariaDB test | PASS | Normal `mvn package` completed with tests enabled: 77 tests, 0 failures, 0 errors; 7 skipped (6 Docker/Testcontainers, 1 opt-in MariaDB test). Repackaged `central-service/target/cybnexis-central-service-0.1.0-SNAPSHOT.jar`. |
| MariaDB atomicity integration test | PASS | Opt-in `MariaDbEventAtomicityIntegrationTests`: 1 test, 0 failures/errors/skips; connected only to `cybnexis_local`, with Flyway disabled and no cleanup. |
| Desktop regression | PASS | JDK 21 compiled all desktop sources/tests with `--release 17`; full deterministic `TestSuite` and desktop JAR build exited 0. Repository database integration was skipped because `CYBNEXIS_RUN_DB_TESTS` was not enabled. OIDC/PKCE: 12 cases; central API client: 11 cases; backend mode: 8 cases. |
| Java 17 desktop source compatibility | PASS | Desktop sources and tests compiled with JDK 21 using `--release 17`; a JDK 17 runtime was not installed. |
| JDK 17 runtime execution | NOT RUN | Only JDK 21 was available; source/bytecode compatibility was checked with `--release 17`. |

Post-correction Maven verification used
`C:\tools\apache-maven-3.9.9\bin\mvn.cmd` from `central-service`; Maven was
installed but not on PATH. The focused H2 suite, full `test`, and normal
`package` each exited with code 0. Full test and package each ran 77 tests:
0 failures/errors and 7 skips (6 Docker/Testcontainers tests and the opt-in
MariaDB test when its flag was unset). The package command rebuilt the
executable central-service JAR. Separately, the opt-in MariaDB test ran with
`-Dtest=MariaDbEventAtomicityIntegrationTests` and
`-Dcybnexis.mariadb.atomicity.enabled=true`; it exited with code 0 and directly
used MariaDB 10.4.32, not Testcontainers.

## Controlled live test

The test ran on loopback only:

- Central service: HTTPS on `127.0.0.1:57229`, profile `mtls-test`.
- Collector: UDP on `127.0.0.1:53486`, maximum datagram 1400 bytes.
- Deployment: `local-ipfix-test`.
- Collector identity: `local-ipfix-test-collector`.
- Exporter allowlist: `127.0.0.1/32`.
- Observation Domain ID: 123.
- Test certificates, H2 files, and spool data were outside the repository.

A protocol-valid IPFIX template declared seven Information Elements:
source/destination IPv4 address, source/destination transport port,
protocol identifier, packet delta count, and octet delta count. One data
record was sent and persisted. The resulting row contained:

| Field | Persisted value |
|---|---|
| Provenance | `REAL` |
| Collector | `local-ipfix-test-collector` |
| Exporter IP | `127.0.0.1` |
| Observation Domain ID / sequence | `123` / `100` |
| Source / destination | `192.0.2.11:23456` / `198.51.100.21:8443` |
| Transport protocol | `TCP` |
| Packets / bytes | `14` / `8192` |
| Event time | `2026-11-22 22:53:52` UTC |
| Central received time | `2026-11-22 22:53:54.939088` UTC |
| Collector ingestion time | `2026-11-22 22:53:53.079902` UTC |

In the recovery run, replaying the same record after restarting the collector
left exactly one row for that exporter/domain/sequence/flow identity. The
pending encrypted spool count was zero after acknowledgment. The latest
direct inspection of the isolated `h2\central` snapshot found this REAL flow:

| Field | Persisted value |
|---|---|
| Collector / exporter | `local-ipfix-test-collector` / `127.0.0.1` |
| Observation Domain / sequence | `55` / `11` |
| Source / destination | `192.0.2.112:34567` / `198.51.100.112:9443` |
| Transport / packets / bytes | `TCP` / `9` / `2048` |
| Event time | `2026-11-22 23:31:53` |
| Collector ingestion time | `2026-11-22 23:31:53.458329` |
| Central received time | `2026-11-22 23:31:56.976423` |

An unapproved source (`127.0.0.2`) sent a valid packet; no corresponding row
was created. A malformed-version packet and a datagram over the configured
limit were also sent; neither produced a row. The listener binds to loopback
for this test.

## mTLS and TLS configuration

The dedicated `mtls-test` profile was started without command-line or
environment overrides for `server.ssl.*`. Process, user, and machine scopes
were checked for SSL store/auth overrides and Spring config-location
overrides; none were present. The profile sets `server.ssl.enabled=true`,
explicit PKCS12 key/trust stores, loopback binding, and `client-auth: need`.

The Tomcat message was emitted by
`org.apache.tomcat.util.net.NioEndpoint.certificate` for the embedded
`https-jsse-nio-127.0.0.1-57439` connector. Tomcat's
`AbstractEndpoint.logCertificate` reports keystore/truststore file-path
metadata. Spring Boot's `SslConnectorCustomizer` supplies the profile's
configured key and trust stores as in-memory store objects, so the file-path
fields can still display `C:\Users\97ars\.keystore` and `trust store [null]`.
This explains the message; it was not suppressed. The served server
certificate fingerprint matched the configured test certificate, whose SAN
contains `localhost` and `127.0.0.1`.

Profile-only endpoint tests produced these results:

- Trusted test client: HTTPS request reached the central service (HTTP 200);
  the controlled collector E2E also delivered and persisted its REAL flow.
- No client certificate: rejected with `SSLHandshakeException`.
- Expired certificate signed by the test CA: rejected with
  `SSLHandshakeException`.
- Rogue certificate with the allowlisted collector CN but signed by a
  different CA: rejected with `SSLHandshakeException`.
- Client configured with only the rogue CA as its server trust anchor:
  rejected the central server with `SSLHandshakeException`.

A bare `SSLSocket.startHandshake()` probe completed before application data
was exchanged, so it was not used as the rejection criterion. HTTPS endpoint
requests with absent, expired, and rogue client certificates failed before
receiving an HTTP response. No insecure fallback or certificate-verification
disablement was used.

## Recovery evidence and limitation

During the controlled run, the central process became unavailable. One
encrypted spool file (865 bytes) remained; plaintext marker checks found no
flow values in the file. The collector was restarted while central remained
unavailable, retained the encrypted batch, and retried. After the central
service restarted against the same isolated H2 database, replay was
acknowledged, the spool file was removed, and the event was present in the
database.

This demonstrated restart and recovery for one bounded test event. The
central interruption was observed rather than induced by a production-grade
fault-injection harness. Retry exhaustion, disk-full behavior, long outages,
and recovery under load remain untested.

## MariaDB and API read status

The owner reports that phpMyAdmin shows MariaDB 10.4.32 at
`127.0.0.1:3306`, the `cybnexis_local` schema, the restricted
`cybnexis_local@127.0.0.1` account with the stated database-specific grants
and global `USAGE` only, and successful V1-V3 history. The local port 3306
listener was present during this check. These database contents and grants
were not independently queried.

Persistent database environment variables remained unset. For this run, the
launcher supplied the fixed URL and username plus an empty password only to
the central-service process:

- `CYBNEXIS_DATABASE_URL`
- `CYBNEXIS_DATABASE_USERNAME`
- `CYBNEXIS_DATABASE_PASSWORD`

The `dev` profile's default is H2, but the executed launcher overrode it with
the exact MariaDB URL. Preflight confirmed the expected V1-V3 history and no
partial V4 objects. Flyway validated four migrations, applied V4, and
reported schema version 4. The application's existing startup check recorded
`last_verified_at` for deployment `local-dev`. No users, grants, passwords,
or other databases were changed.

Relevant H2 tests were rerun with no MariaDB URL or credentials inherited:
`H2DatabaseIntegrationTests`, `FlywaySafetyTests`, and
`TelemetryProvenancePolicyTests` passed (12 tests, 0 failures, 0 errors,
0 skipped). The H2 integration test applied and verified V1-V4; this remains
separate from the MariaDB execution evidence.

The V4 launcher used `-UseEmptyPassword -ApplyToCybnexisLocal`. Flyway
validation remained enabled (`validate-on-migrate=true`,
`baseline-on-migrate=false`, `clean-disabled=true`, `out-of-order=false`).
After verification, the service was stopped. The wrapper reported exit code
1 because its Java child was intentionally stopped after validation; this
was cleanup, not a Flyway or schema-verification failure.

Central event reads require `EVENT_READ`. The authenticated mTLS collector
identity has only `COLLECTOR` authority; its `GET /api/v1/events` request
returned HTTP 403, as required. This verifies rejection for an identity
without permission, not successful event retrieval.

OIDC is not configured in the current environment. The checked desktop configuration explicitly sets OIDC disabled and leaves
provider endpoints, client ID, and audience blank; the corresponding
environment variables are absent from process, user, and machine scopes.
Desktop routing is also unconfigured (`LEGACY`, Central API disabled, base
URL empty). No external provider or user directory was queried. The owner
must provide the trusted HTTPS issuer/JWKS, authorization/token endpoints,
API audience, public desktop client ID, provider-approved loopback redirect
registration, and an approved test subject. The provider must issue the
access-token role claim (default `groups`) containing exact
`READ_ONLY_AUDITOR`. The server validates the access token's signature,
issuer, audience, expiration, and nonblank `sub`; an OAuth scope alone does
not grant `EVENT_READ`.

The backend resource-server and token/role tests are implemented, but current
automated tests use synthetic test keys and do not validate a real provider.
The desktop now has a Swing sign-in/logout action for explicitly requested
CENTRAL mode. It calls the existing Authorization Code + PKCE S256 client,
checks the callback state, validates the signed ID token and token response,
stores tokens only in the in-memory session, attaches access tokens as Bearer
credentials, and verifies central identity through `/api/v1/me`. Expired or
cleared sessions block central operations; failed sign-in never changes the
requested backend to LEGACY. OIDC and CENTRAL remain disabled by default.
Automated desktop tests use synthetic, test-only credentials and do not
constitute provider-backed authentication. Live Authorization Code + PKCE,
authorized `GET /api/v1/events`, and live provider-token rejection checks
remain NOT RUN / BLOCKED. The collector's HTTP 403 verifies only its expected
insufficient permission, not successful reader access. Direct H2/MariaDB
inspection is not a substitute for API readback.

## MariaDB telemetry insertion and deduplication

The controlled live test targeted only
`127.0.0.1:3306/cybnexis_local` on MariaDB 10.4.32. The central service ran
with Flyway disabled, and the existing IPFIX collector sent a valid template
and data record from the allowlisted loopback exporter. Delivery used the
dedicated test client certificate and the normal mTLS-protected ingestion
endpoint. No credentials were printed or persisted; no schema, grant,
account, or unrelated database was changed.

Read-only SQL verified this persisted event:

| Field | Value |
|---|---|
| Row ID / event ID | `2` / `a77c491844b5e8e7739c54b81c8728708e00418a1699c4b8c0670fd4c122c287` |
| Provenance / simulation flag | `REAL` / `0` |
| Collector / exporter | `mariadb-ipfix-test-collector` / `127.0.0.1` |
| Observation Domain / sequence | `1866534984` / `830874447` |
| Flow | `192.0.2.77:40001` -> `198.51.100.44:9443`, TCP, 9 packets, 1234 bytes |
| Processing row | `PROCESSED`, one attempt |

The same logical record was replayed through the collector, changing only an
ignored ingress-interface Information Element so the exact-packet fingerprint
did not suppress it. Read-only SQL still found exactly one matching event and
one processing row; the collector reported no delivery warning and its spool
was empty. The collector accepts only an acknowledgment with
`acceptedCount + duplicateCount = 1` and `rejectedCount = 0`, and the central
service's existing deduplication branch returns a duplicate for this key.
The raw HTTP response body was not captured; therefore the duplicate count is
supported by the strict acknowledgment behavior and unchanged SQL counts,
not an independently archived response payload.

An earlier valid request, before the fix, created row ID 1 with event ID
`58a04e0fd084d710f5d99cd7b68d08c8b1aadf4b293a43e0ceeb871a17ed9b7a`,
domain `311165474`, and sequence `1758785338`. It has `REAL` provenance and
`QUEUED` status but no processing row; the endpoint did not acknowledge the
batch. The failure was consistent with JDBC generated-key metadata using a
label other than the previously supported `ID`/`id`. The repository now
checks those names and then falls back to the first numeric generated-key
value. The corrected live request created and processed row ID 2. The first
row was not changed or deleted because no safe cleanup strategy is defined;
it remains a known test artifact and queue-integrity limitation.

An intermediate PowerShell packet-builder attempt produced no valid record
and created no database row. The final successful and duplicate requests used
protocol-valid packets. Event rows were retained. Ephemeral certificates,
logs, and spool data were removed after stopping the test processes.

## Retained row investigation and persistence risk

A read-only JDBC connection to the exact local target was marked read-only;
only `SELECT` statements were issued. The joined event/processing query
confirmed:

- Row 1 is the specified `REAL`, `QUEUED` event from
  `mariadb-ipfix-test-collector`, exporter `127.0.0.1`, domain `311165474`,
  sequence `1758785338`, with no processing row.
- Row 2 is the corrected test event and has one `PROCESSED` processing row,
  one attempt, and zero retries.
- At the time of this initial investigation the aggregate was two events and
  one orphan. Subsequent controlled atomicity tests added five identified
  events; the orphan count remained one.

Before this correction, `EventRepository.insert` inserted `central_events`,
then failed to extract the generated ID before inserting
`central_event_processing`. `EventIngestionService.accept` caught the runtime
exception inside its batch-wide `@Transactional` method and converted it to a
rejection. Since the exception did not escape the transaction interceptor,
the earlier insert committed. This explains row 1 as a controlled test
artifact caused by the generated-key defect, not unrelated data or MariaDB
independently dropping its queue row.

The correction removes the batch-wide transaction from `accept` and makes
`EventRepository.insert` transactional. Each event insert and its required
processing-row insert now share one transaction. If either insert or generated
key handling fails, the exception exits the repository transaction proxy
first, which rolls back both writes; the service catches it afterward and
returns a `PERSISTENCE_ERROR` rejection (accepted count 0, rejected count 1).
Each event in a batch has its own transaction, matching the API's per-event
accept/reject response. The repository creates the event with `QUEUED` status,
so the redundant post-dispatch `markQueued` update was removed; dispatch now
starts only after the insert transaction commits. Duplicate-key exceptions
roll back the attempted insert transaction before the service checks for and
reports the winning event as a duplicate. A retry after a rolled-back failure
can therefore insert once; a retry after a successful commit is handled by
the existing deduplication key. Persistence failures now produce a warning
with the exception type only; exception contents and credentials are not
logged.

A focused integration regression test injects a one-time
failure on processing-row insertion, expects a persistence rejection and zero
event/processing rows, retries the same event successfully, then verifies a
second retry is a duplicate with one event and one processing row. The focused
suite passed all seven tests. No database row was modified or deleted, and no
cleanup procedure was created.

The worker also had a transaction-proxy bypass: `EventTask.run()` invoked
`process()` on the same dispatcher instance, so `@Transactional` did not apply.
The worker claims an event (incrementing the attempt and establishing its
lease), inserts zero or more detection rows, then updates both processing and
event status. Without a transaction, failure in a later write could leave
earlier detections or only one terminal status update committed.

`process()` now uses an explicit `TransactionTemplate` for event lookup,
detection inserts, and the paired processed-state updates. Claiming remains
outside that transaction so a failed attempt is retained. If the processing
transaction fails, its writes roll back, then `markRetry` records the retry in
its own transaction. A new integration test injects a failure on the event's
processed-status update after detection insertion; it verifies detections roll
back and both event/processing rows become `RETRY_SCHEDULED`. H2 and the
MariaDB 10.4.32 failure-injection tests passed. If retry-state persistence
itself fails, its transaction rolls back and the processing lease remains
available for the existing expiry/recovery path; that secondary database
failure scenario was not separately injected.

## MariaDB 10.4.32 transaction-failure validation

The existing H2 event-processing test was not run against MariaDB because it
hard-codes the `test` profile and deletes all event tables in `@BeforeEach`.
The existing Testcontainers suite uses MySQL 8.4.4 and was skipped when Docker
was unavailable. Instead, the opt-in
`MariaDbEventAtomicityIntegrationTests` used the fixed target
`127.0.0.1:3306/cybnexis_local`, the `dev` profile, and `spring.flyway.enabled=false`.
The test asserted `DATABASE()=cybnexis_local`,
`CURRENT_USER()=cybnexis_local@127.0.0.1`,
`VERSION()=10.4.32-MariaDB`, four successful Flyway history rows, and InnoDB
for all three telemetry tables. No migration or cleanup ran.

Every injected failure was raised by the test's `JdbcTemplate` spy at the
selected write; transaction activity was checked at runtime with
`TransactionSynchronizationManager.isActualTransactionActive()`. This tests
the production Spring transaction manager against MariaDB, rather than
assuming the H2 profile exercises the same database.

The test ran twice. The initial focused run passed and added two uniquely
identified, successfully processed test events. The expanded run then passed
and added three more. The expanded run's exact checkpoints (events,
processing rows, detections, orphan events) were:

| Point | Counts | Result |
|---|---:|---|
| Before expanded run | 4 / 3 / 2 / 1 | Existing data; no queued work |
| After detection-insert rollback, before retry | 6 / 5 / 3 / 1 | New event and processing row retained in retry state; no detection persisted |
| After paired processed-state rollback, before retry | 7 / 6 / 4 / 1 | Detection and first processed-state update rolled back; both statuses were retryable |
| After scheduled retries completed | 7 / 6 / 5 / 1 | Each new event has one processing row and one detection; all reached `PROCESSED` |

Across both runs, counts changed from 2 events / 1 processing row / 0
detections / 1 orphan to 7 / 6 / 5 / 1. The ingestion-insert failure itself
returned `PERSISTENCE_ERROR` and did not change those counts; retry was
accepted, replay was deduplicated, and exactly one event/processing pair
remained for that logical record.

The five retained test event IDs are:

- `mariadb-ingestion-3ccbf54ff7f546ca95ffa7cd8fa1e926`
- `mariadb-worker-3ccbf54ff7f546ca95ffa7cd8fa1e926`
- `mariadb-ingestion-683333e822474b729cc9065d3912b2c1`
- `mariadb-detection-failure-683333e822474b729cc9065d3912b2c1`
- `mariadb-status-failure-683333e822474b729cc9065d3912b2c1`

No safe cleanup procedure is established, so these rows and their five
processing rows/detection results were left untouched after validation. The
original orphan remains row ID 1; the orphan aggregate stayed at one before
and after both runs. The application startup check also updates its existing
`service_deployment.last_verified_at` field as normal startup behavior.
If retry-state persistence itself fails, its transaction rolls back and the
processing lease remains available for the existing expiry/recovery path; that
secondary database-failure scenario was not separately injected.

## Defects discovered and fixes applied

During IPFIX validation, the following Step 2 defects were fixed:

1. Repeated IPFIX sequence values on template/data messages were incorrectly
   treated as duplicates. Sequence accounting now uses data-record counts,
   packet fingerprints, wraparound, and unknown record-count handling.
2. Spool event IDs contained `:`, which is invalid in Windows filenames.
   Spool entries now use filesystem-safe SHA-256 names.
3. Any HTTP 2xx was treated as successful delivery. The collector now requires
   explicit accepted-or-duplicate acknowledgment and zero rejections before
   removing a spool entry.
4. Parallel workers could reorder template and data messages. Bounded serial
   shards now preserve order per exporter and Observation Domain.
5. Initial spool replay failure prevented collector startup. Pending encrypted
   batches are retained while the listener starts and retries.
6. Documented `java -jar` launch did not produce an executable collector JAR.
   Spring Boot repackage is configured.
7. Local cleartext exceptions used prefix matching. Only exact `localhost`
   and loopback IP literals are now permitted.
8. MariaDB generated-key metadata was not reliably found by the hard-coded
   `ID`/`id` map names, allowing an event insert to succeed without its
   processing row. `EventRepository` now falls back to a numeric generated
   key; focused H2 tests and the corrected MariaDB live run passed.
9. A caught insertion exception could leave an event committed without its
   processing row. `EventRepository.insert` now owns the transaction for both
   required inserts, `EventIngestionService.accept` no longer wraps the batch
   in a transaction, and the redundant `markQueued` update was removed. The
   rollback/retry/dedup regression passed.
10. The event worker's direct self-call bypassed its `@Transactional` proxy.
    `EventProcessingDispatcher` now uses `TransactionTemplate` around detection
    and paired processing-state writes, and retry status updates are
    transactional. The injected-failure rollback/retry regression passed.

The implementation changes are limited to central event persistence,
processing transactions, and their focused regression tests, alongside
earlier IPFIX validation work. No migrations, accounts, grants, or unrelated
databases were changed. Five controlled test events and their processing and
detection rows were created and retained; the pre-existing orphan row was not
modified. The normal application startup check updated
`service_deployment.last_verified_at`. NetFlow v9 is implemented as a separate
synthetic foundation, but no Syslog, source scanning,
packet injection, or active response work was started.

## Completion gate

The controlled UDP -> parser -> normalized REAL event -> encrypted spool /
mTLS client -> central API -> H2 and MariaDB persistence paths were
demonstrated, including duplicate handling. MariaDB V1-V4 was verified.
Step 2 is still **not fully validated**. The remaining exact gates are:

1. Use an owner-configured OIDC provider and authorized identity with
   `EVENT_READ` to retrieve the live event through the central API; retain the
   existing expected-denial test for an identity without that permission.
2. Obtain an owner-approved disposition for the retained test artifact; do
   not delete or repair it without a safe, authorized procedure.
3. Preserve existing required IPFIX protocol, mTLS, spool-recovery, database,
   desktop, Java 17 source-compatibility, and regression evidence. Any checks
   not actually executed remain NOT RUN.
4. The six Docker/Testcontainers tests remain NOT RUN because Docker was
   unavailable; they target MySQL 8.4.4 and are distinct from the completed
   MariaDB 10.4.32 failure-injection tests. Run them if that separate MySQL
   compatibility check is required by the deployment owner.

The TLS log/store discrepancy is explained and profile-only certificate
rejection passed. Do not mark Phase 4 Step 2 complete until its open gates are
completed or explicitly accepted by the deployment owner. Step 3 development
is recorded separately as PARTIAL and does not close these Step 2 gates.

## Desktop OIDC integration update

The Swing status bar now exposes **Sign in to Central** only when CENTRAL is
explicitly requested. It provides cancel and sign-out actions, clears the
in-memory access/refresh/ID tokens on logout and shutdown, and attempts
configured refresh-token revocation without delaying local logout. The
existing local CYBNEXIS login remains separate. Central API operations stay
blocked until the session is authenticated, unexpired, and `/api/v1/me`
succeeds; auth failure and logout preserve CENTRAL as unavailable rather than
falling back to LEGACY. The collector's permissions and backend
`EVENT_READ` authorization were not changed.

The PKCE client now refuses HTTP redirects for token/JWKS requests, validates
`token_type=Bearer` and positive `expires_in`, derives access-token session
expiry from `expires_in`, and validates ID-token audience against the desktop
public client ID. The API audience remains the requested audience for the
central access token and is verified by the backend. No desktop client secret
was added.

Current automated verification (not real-provider evidence):

| Check | Result |
|---|---|
| Desktop Java compilation | PASS; JDK 21 with `--release 17` |
| OIDC/PKCE focused harness | PASS; 12 cases, including login initiation, S256/code exchange, state rejection, provider cancellation, callback timeout, token endpoint error sanitization, expiry, invalid session, and logout |
| Central API client harness | PASS; 11 cases, including Bearer attachment and rejecting redirect-following injected clients |
| Backend-mode harness | PASS; 8 cases, including expired session, unauthorized `/me`, logout, and no CENTRAL-to-LEGACY fallback |
| Full desktop `TestSuite` | PASS; exit code 0; repository DB integration skipped because `CYBNEXIS_RUN_DB_TESTS` was unset |
| Desktop executable JAR packaging | PASS; exit code 0 |
| Central-service `mvn test` | PASS; 77 tests, 0 failures, 0 errors, 7 skipped; exit code 0 |
| Central-service normal `mvn package` | PASS with tests enabled; 77 tests, 0 failures, 0 errors, 7 skipped; exit code 0 |
| Real-provider login / authorized readback | NOT RUN; owner-provided provider, client, audience, role assignment, and reader identity are missing |

The 7 central-service skips were six Docker/Testcontainers tests and the
opt-in MariaDB atomicity test. The tests used synthetic provider keys,
`issuer.example.test`, and test-only tokens; no token material was written to
reports. Phase 4 Step 2 remains PARTIAL.

## Focused security review and correction

The source review found no confirmed central authorization bypass or
credential disclosure. It identified one concrete, low-severity transport
defect in the public `CentralApiClient` constructor that accepts an injected
`HttpClient`: unlike the default constructor, it did not require redirects to
be disabled. If a redirect-following client were injected, a Bearer token
could be forwarded on a redirected request. The constructor now rejects any
client whose `followRedirects()` setting is not `NEVER`; the default client
was already configured this way. No in-repository caller was found injecting
a redirect-following client.

| # | Severity | File | Lines | Vulnerability | Confidence |
|---|----------|------|-------|---------------|------------|
| 1 | LOW | `src/com/cybnexis/integration/CentralApiClient.java` | 31-34 | Resolved: injected redirect-following clients could forward Bearer tokens; constructor now rejects them. | 9/10 |

Other verified safeguards and compatibility:

- Remote central API URLs require HTTPS; HTTP is limited to loopback. API
  paths cannot escape the configured origin. OIDC token/JWKS HTTP clients and
  the central API client use `Redirect.NEVER`.
- The loopback callback binds to `127.0.0.1` on an ephemeral port. PKCE and
  state/nonce use cryptographically secure randomness and S256. Callback
  processing accepts the first completed result only; later callback
  requests cannot replace it. A wrong-state callback arriving first can deny
  that login attempt but cannot authenticate it.
- Token values remain in-memory; inspected OIDC paths do not log or display
  access/refresh tokens, codes, or verifiers. Token-endpoint errors discard
  response bodies. Provider revocation is attempted asynchronously after
  local logout; live provider revocation/refresh behavior was not tested.
- `/api/v1/me` requires authentication and returns the caller's identity;
  it does not require `EVENT_READ`. `/api/v1/events` list/get require
  `EVENT_READ`. The configured access-token role claim is mapped
  case-sensitively; only an explicit `READ_ONLY_AUDITOR` claim assignment
  grants that role, whose permission set includes event read and not write
  permissions. OAuth scopes are not mapped to Spring permissions.
- Collector ingestion requires its authenticated mTLS/certificate identity;
  the collector principal does not receive `EVENT_READ`. The previously
  executed controlled collector read request returned HTTP 403. No new
  live-provider or mTLS test was performed in this review.
- **Non-vulnerability UI observation:** central sidebar/admin visibility
  still follows the local legacy `AppSession` role rather than OIDC roles.
  This may show or hide UI controls inconsistently, but central API
  authorization remains enforced server-side and no privilege bypass was
  identified. No UI-role redesign was made.

Focused post-correction validation:

| Check | Result |
|---|---|
| Desktop compilation | PASS; JDK 21, `--release 17` |
| OIDC/PKCE harness | PASS; 12 cases; exit code 0 |
| Central API client harness | PASS; 11 cases; exit code 0, including the redirect-client regression |
| Backend-mode harness | PASS; 8 cases; exit code 0 |
| Full desktop `TestSuite` | PASS; exit code 0; optional repository DB test skipped because its opt-in flag was unset |
| Desktop JAR packaging | PASS; exit code 0 |
| Central-service `mvn test` | PASS; 77 tests, 0 failures, 0 errors, 7 skipped; exit code 0 |
| Central-service `mvn package` | PASS with tests enabled; 77 tests, 0 failures, 0 errors, 7 skipped; exit code 0 |

The central-service skips were six Docker/Testcontainers tests and the
opt-in MariaDB atomicity test. Synthetic provider identities/keys were used
only in automated tests. OIDC and CENTRAL defaults remain disabled; live
provider login, real `EVENT_READ` readback, and provider-token rejection
checks remain NOT RUN. Phase 4 Step 2 remains PARTIAL.

## Final Step 2 acceptance-gate audit (2026-11-23)

This audit compares the current Step 2 gates in the
[Phase 4 roadmap](./phase4-implementation-roadmap.md) with the proposed
module-release criteria in [product requirements, §7](./product/product-requirements.md)
and the [system architecture](./product/system-architecture.md). The repository
contains no separate SRS document. Matrix status is exact: PASS, PARTIAL,
BLOCKED, NOT STARTED, or FAIL. A source-audit FAIL means the inspected behavior
does not satisfy the cited criterion; it does not mean a test command failed.
There is no production deployment evidence; controlled traffic was isolated
to loopback.

| Acceptance criterion | Status | Implementation | Automated evidence | Controlled integration evidence | Live deployment evidence |
|---|---|---|---|---|---|
| IPFIX UDP listener and per-exporter/domain worker ordering (roadmap) | PASS | UDP listener, max-datagram receive buffer, bounded serial worker shards. | `IpfixUdpListenerTest`: ordered template/data delivery and central-unavailable startup. | Loopback UDP template/data successfully traversed the listener. | None; no production exporter or network deployment. |
| Header, set, and datagram size validation (PRD §7) | PARTIAL | Version, declared lengths, configured datagram size, and set boundaries are checked. | `IpfixParserTest`: short/invalid-version and unknown-template cases; no complete malformed/incomplete boundary matrix. | A 1401-byte packet against a 1400-byte cap created no event. | None. |
| Malformed/incomplete Data Set handling must discard the malformed set (architecture) | PASS | Parsing validates set and record boundaries before publishing records and rejects unknown references or later malformed sets atomically. | New parser tests cover truncated set headers, invalid lengths, malformed records after valid records, later malformed sets and unknown references. | No live malformed packet rerun. | Unit boundary evidence is current. |
| Template parsing, refresh/replacement, withdrawal, expiry, and isolation (PRD §7) | PARTIAL | Template and options-template parsing; cache keyed by source address and observation domain; TTL and capacity eviction added. | `IpfixParserTest` covers parsing, isolation, expiry, withdrawal and cache capacity. | Standard template followed by data was received in earlier local validation. | Deployment limits require tuning. |
| Total cache and sequence-state resource bounds (PRD §7 / architecture) | PASS | Per-domain template count, exporter-state count, template TTL and sequence TTL/state limits are enforced. | Capacity/eviction and expiry tests pass. | No live memory/saturation benchmark. | Deployment maxima remain to be tuned. |
| Data-record decoding for the declared subset (PRD §7) | PARTIAL | IPv4/IPv6, ports, protocol, counters, selected timestamps and sampling IEs have decode paths; enterprise values are skipped and options data is not normalized. | `IpfixParserTest` covers a basic IPv4/TCP record, repeated records and variable-length template declaration; not full malformed, IPv6, timestamp, or sampling fixtures. | One valid synthetic IPv4/TCP flow was normalized and persisted. | None. |
| Exporter allowlist behavior (roadmap) | PASS | CIDR allowlist rejects unconfigured source addresses. The source IP is not cryptographic exporter authentication. | `ExporterRegistryTest`: allowed and disabled CIDRs. | Loopback exporter accepted; unauthorized loopback source produced no event. | None; no approved remote exporter was tested. |
| Sequence tracking for gaps, duplicates, reorder, restart, and wrap (PRD §7 / architecture) | PARTIAL | Standard and fixed-length options-template Data Records advance sequence counts; wrap, gap and replay logic remain explicit and bounded. Restart remains heuristic without boot epoch. | `SequenceTrackerTest` and parser options/reset tests pass. | Exact packet replay was previously suppressed. | No boot-epoch evidence or live exporter restart. |
| Operator-visible unknown-template, gap, drop, and spool health (PRD §7 / architecture) | PASS | Opt-in loopback `/health/ipfix` JSON exposes packet, malformed, template, gap, queue, spool and delivery counters. | `IpfixMetricsTest` verifies the bounded JSON snapshot. | No external scrape or operational dashboard run. | Health port is opt-in; no monitoring platform was added. |
| Normalization of time, sampling, and quality metadata (architecture) | PARTIAL | Uses selected start-time IEs or export time and preserves sampling fields; no explicit timestamp-quality flag or sampled-counter estimate flag is emitted. System/init/uptime and end-time handling are not complete. | Limited parser fixture only; no representative timestamp/sampling boundary suite. | One flow's event and ingestion times were observed in H2/MariaDB. | None. |
| REAL/SIMULATION/UNKNOWN provenance (roadmap) | PASS | Collector sends REAL; central service checks payload collector ID against authenticated mTLS identity; V4 supports all three provenance values. | Provenance policy and migration tests recorded PASS. | Controlled REAL flow persisted as REAL; prior tests cover simulation/unknown policy. | None. |
| Encrypted spool, retry, durable write, and ACK-before-delete (PRD §7 / architecture) | PARTIAL | AES-GCM files use temporary-file sync and atomic rename; replay retains `.enc` until count/duplicate ACK and matching batch/checksum; corrupt records are quarantined. | `EncryptedSpoolTest` covers encryption, capacity, corruption quarantine and checksum-matched ACK. | Central-unavailable retention/restart behavior was previously demonstrated. | Exact crash timing and supported-host fsync durability remain unqualified. |
| Collector-to-central mTLS and certificate rejection (roadmap) | PASS | HTTPS uses configured client key and trust stores; remote cleartext is rejected; central endpoint validates certificate identity, collector allowlist, deployment, and event collector ID. | TLS/profile rejection evidence is recorded in this report. | Trusted collector delivered; missing, expired, wrong-CA client certs and rogue server CA were rejected in controlled tests. | None; no certificate enrollment/rotation/revocation deployment test. |
| Central batch endpoint and transactional ACK contract (PRD §7 / architecture) | PARTIAL | Authenticated endpoint delegates to per-event transactional insert plus processing-row creation. The collector sends one event per request; controller accepts up to 100 and carries `batchId`, but the service does not persist/use a batch inbox/checksum or guarantee all-or-nothing multi-event batch acceptance. | `EventProcessingIntegrationTests` verifies per-event rollback/retry/dedup; no multi-event atomic batch test. | Single-event collector request was acknowledged only after persistence. | None. |
| MariaDB V1–V4 schema, event persistence, and duplicate delivery (roadmap) | PASS | Central service owns migration and persistence; database uses deduplication key and linked processing row. | H2 migration/persistence tests; MariaDB-specific integration evidence is listed below. | MariaDB 10.4.32 `cybnexis_local`: V1–V4 success; controlled REAL event reached PROCESSED; replay left one event/work row. | No production database deployment. |
| Dedup identity across exporter restart/wrap (architecture) | PARTIAL | Event identity and dedup key now include export-time seconds plus exporter/domain/sequence/tuple/content, reducing reset collisions. It does not establish exporter boot epoch. | Replay and changed-export-time/reset parser identity tests pass. | No live exporter reset test. | Boot-epoch and representative-exporter policy remain unqualified. |
| Ingestion and worker transaction atomicity (roadmap) | PASS | Event plus processing insert and detection plus paired status writes use explicit transactions; retry-state updates are transactional. | Current package run includes `EventProcessingIntegrationTests` (7/7 passed); MariaDB `MariaDbEventAtomicityIntegrationTests` previously passed 1/1 with injected failures. | MariaDB insert, detection and status failures rolled back as expected; retry/replay succeeded. | None. |
| Detection rule production qualification (PRD §7) | PARTIAL | Deterministic flow detection and persisted findings exist. | Integration test confirms a detection; no labeled source-specific false-positive/false-negative evaluation. | MariaDB injected-failure rollback/retry passed. | No pilot data or measured precision/recall. |
| Desktop central API, Bearer attachment, session expiry/logout, and no fallback (roadmap) | PASS | PKCE UI integration, in-memory session, central `/api/v1/me` verification, Bearer calls, fail-closed central routing, and redirect rejection. | Previously recorded desktop harnesses: OIDC/PKCE 12, API 11, backend mode 8; all passed. Synthetic fixtures only. | No real desktop login/readback. | None. |
| Desktop identity release gate: provider/MFA and token-storage behavior (PRD §7) | PARTIAL | Authorization Code + PKCE and memory-only token handling are implemented; no OS credential-store integration or provider policy/MFA integration is evidenced. | Synthetic PKCE/session tests; no test IdP, MFA, denied-scope, break-glass, or provider refresh/revocation integration. | No provider-backed desktop session. | None. |
| Backend JWT validation, role-based EVENT_READ, and collector denial (roadmap) | PASS | JWT signature/JWKS, issuer, audience, expiry and subject validation; role claim maps exact CYBNEXIS roles; scope alone does not grant permission. | Current package run includes `OidcAuthenticationTests` (11/11 passed with synthetic test keys). | Collector-only GET `/api/v1/events` returned HTTP 403; no real OIDC token. | None. |
| Provider-backed OIDC login and authorized EVENT_READ readback (roadmap / PRD) | BLOCKED | Login/read API are implemented; OIDC remains disabled by default. | Synthetic tests are not provider evidence. | Not run. | Owner must provide approved issuer/JWKS/auth/token endpoints, API audience, public client ID, loopback registration, reader identity, and `READ_ONLY_AUDITOR` in the access-token role claim. |
| MariaDB retained-record investigation and counts | PASS | No cleanup or record modification was performed. | Read-only queries are documented in the MariaDB report. | In `cybnexis_local`, baseline `2/1/0/1` and final `7/6/5/1` events/processing/detections/orphans; one orphan remained. Five controlled test events were retained. | Not a deployment result. |
| Owner-approved disposition of orphan row 1 (current roadmap gate) | BLOCKED | Row 1 is the known pre-fix generated-key/caught-exception artifact; the correction and MariaDB failure injection passed. The record remains untouched. | Current H2 regression and prior MariaDB injected-failure test passed. | Read-only investigation found the sole orphan; no new orphan appeared. | Owner decision required; no cleanup authorized or performed. |
| Representative exporter and production deployment qualification (PRD §6–7) | NOT STARTED | No production deployment has been claimed. | Unit/fixture coverage is partial as listed above. | Only isolated local loopback validation exists. | No approved exporter deployment, performance/load result, deployment recovery test, or production health evidence. |
| Queue saturation and paced-load qualification | PARTIAL | Queue 32 is split per worker; same exporter/domain hashes to one bounded shard. Instrumentation now reports queue high-water, persisted packets and delivery latency. | Baseline and progressive loopback tests pass; no package capacity target exists. | Repeat burst 201/813 ms: 183 drops/17 deliveries; 10 ms pacing: 101/101 no drops. | No owner-approved throughput target or sustained real-exporter sizing evidence. |

### Acceptance-gate findings and decision

- **Current Step 2 closure:** **PARTIAL / NOT APPROVED.** The roadmap expressly
  requires owner-configured OIDC, a provider-backed authorized event read, live
  401/403 checks, and owner-approved disposition of the retained orphan.
  Therefore real OIDC configuration and authorized `EVENT_READ` readback are
  hard gates for this project's Step 2 closure, not just optional deployment
  enhancements.
- **Orphan row:** Read-only evidence ties row ID 1 to the pre-fix failure path:
  the event insert succeeded, generated-key extraction failed, and the caught
  exception allowed the earlier insert to commit. The fix is covered by
  MariaDB failure injection and the orphan count remained one. Available
  evidence supports an isolated retained test artifact, not a recurring
  current transaction failure; its disposition still requires owner approval
  under the roadmap. It was not changed.
- **Remaining product qualification blockers:** malformed-set partial
  acceptance and the original options-data sequence miscount were remediated
  and retested. Template/sequence bounds and health counters were remediated.
  Exporter boot-epoch/representative-exporter identity, live crash timing,
  complete normalization/sampling, multi-event batch inbox, and OIDC readback
  remain outside the demonstrated evidence. These gaps prevent claiming the
  collector meets the broader PRD/architecture release criteria or is ready
  for operational deployment.
- **Readiness:** the collector is evidenced for isolated local integration
  testing only, not for an operational controlled deployment or a claim that
  IPFIX is a qualified supported source. Source IP ACLs are not exporter
  authentication. Performance, resource saturation, real exporter behavior,
  spool crash points, and deployment recovery remain unqualified.
- The six MySQL 8.4.4 Testcontainers tests remain skipped because Docker was
  unavailable. This is distinct from the completed MariaDB 10.4.32 validation;
  the roadmap leaves the MySQL check conditional on owner requirement.

### Test/build execution for this audit

Executed on 2026-11-23; no MariaDB connection or SQL was used during this
audit.

| Command | Result |
|---|---|
| `C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml test` | PASS, exit 0; 20 tests, 0 failures/errors/skips. |
| `C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml package` | PASS, exit 0; 77 tests, 0 failures/errors, 7 skipped; package completed. The skipped tests were six Docker/Testcontainers tests and the opt-in MariaDB test. |
| Desktop harness/build | Not rerun for this audit; prior results are recorded above and in the environment-readiness report. |
| MariaDB integration | Not rerun for this audit; prior executed evidence remains as documented. |

## IPFIX reliability remediation (2026-11-23)

The six source-audit findings were remediated without a database or migration change.
No MariaDB record was read or modified during remediation validation.

| Finding | Remediation | Evidence / remaining limitation |
|---|---|---|
| Malformed-set partial acceptance | Parsing now validates the complete export message before template-cache commit or record delivery. Set headers, set lengths, template records, unknown template references, and Data Set record boundaries are rejection boundaries. Valid records accumulated in a set are not released until the set finishes valid. | `IpfixParserTest`: truncated headers, invalid set lengths, malformed record after valid record, later malformed set and unknown reference are covered. Crash/persisted partial-batch behavior remains covered by central transaction tests, not a live deployment. |
| Options-template sequence accounting | Options-template Data Sets now contribute the number of fixed-length records in each set to `dataRecordCount`, so IPFIX sequence expected-value handling advances correctly. Normal, mixed, template-only and unknown-reference behavior are explicit. | Fixed-length options records and sequence wrap/unit cases pass. Variable-length/options enterprise fixture qualification remains limited. |
| Restart-related deduplication collision | Normalized event identity and the emitted `deduplicationKey` now include export-time seconds in addition to exporter IP, observation domain, sequence, record tuple and record content. Replayed identical datagrams remain identical; an exporter reset or sequence reset with changed export time is distinct. | Parser regressions cover replay identity and reset identity. This is stronger than sequence-only deduplication, but it is still a deterministic protocol key, not a cryptographically proven exporter boot epoch. |
| Unbounded template/sequence state | `TemplateCache` now has maximum exporter states and per-exporter template limits, TTL eviction and LRU capacity eviction. `SequenceTracker` now has TTL and maximum-state eviction. | Capacity and expiry tests pass. Maximum state counts are fixed defaults and must be deployment-tuned; no saturation benchmark was run. |
| Missing health counters | Standalone loopback HTTP health endpoint `/health/ipfix` was added, enabled only by `CYBNEXIS_IPFIX_HEALTH_PORT`. The JSON reports packets received/accepted/rejected/malformed, template misses, sequence gaps, queue saturation, spool backlog/corrupt records, delivery success/failure. Existing metrics remain `AtomicLong`-backed. | Metrics snapshot test passes. No monitoring platform or external scrape was started. |
| Spool crash/ACK guarantee | Spool writes now use a fully written temporary file, forced channel sync, atomic rename, then central delivery. Replay retains encrypted `.enc` records until count/duplicate ACK and matching batch identity/checksum are received. Corrupt AEAD records are moved to `.corrupt`; corrupt records no longer block independent spool entries. | Spool tests cover encryption, capacity, quarantine and ACK matching. Lost-ACK deduplication remains central-database behavior. Exactly-once is not claimed; the current guarantee is at-least-once delivery plus central deduplication and ack-before-delete. |

**Actual remediated test results:**

| Check | Result | Evidence |
|---|---|---|
| Complete IPFIX collector suite | PASS | 30 tests, 0 failures/errors/skips; exit 0 |
| IPFIX normal Maven package | PASS | 30 tests, 0 failures/errors/skips; executable JAR rebuilt; exit 0 |
| Central normal Maven package | PASS | 77 tests, 0 failures/errors, 7 skipped; exit 0; 6 Docker/Testcontainers and 1 opt-in MariaDB test skipped |
| Central ACK contract change | PASS | Central package and tests passed; batch ID/checksum echo was added to the collector route response |
| Real MariaDB rerun | NOT RUN | No database or retained row was changed or retested during this remediation |
| Live exporter deployment | NOT RUN | Loopback-only evidence remains |
| Production readiness | NOT CLAIMED | Exporter fixture qualification, load, HA, and recovery are incomplete |

## Controlled operational validation (2026-11-23)

No physical or virtual exporter implementation was available in the workspace;
the live-exporter check remains BLOCKED. Validation used synthetic IPFIX
fixtures and loopback UDP only.

| Area | Status | Actual evidence / limitation |
|---|---|---|
| Representative exporter assessment | BLOCKED | No exporter inventory, virtual appliance or remote exporter is available. The reproducible fixture is an IPFIX v10 template/data pair. |
| Exporter reboot/process restart | PARTIAL | Synthetic sequence-reset tests demonstrate that reset packets are not treated as suppressing legitimate data. Exporter boot epoch IE 160 is preserved when present; fallback remains `unknown-epoch`. |
| Sequence reset/export-time/observation-domain reuse | PASS (synthetic) | Unit tests cover reset, replay, wrap and export-time-aware identity. No real exporter boot epoch was captured. |
| Collector restart/replayed packet | PARTIAL | Collector-restart state test and central replay/dedup evidence pass. In-memory sequence state resets across collector restart, which is why export-time/boot-epoch/central dedup must remain authoritative. |
| Process termination during spool write | PASS (simulated) | An orphan `.tmp` file was quarantined as `.corrupt`; no partial `.enc` record was replayed. This is process-boundary simulation, not power-loss evidence. |
| Restart after completed write before delivery | PASS | Existing listener test retained a pending encrypted spool file while central was unavailable and replayed after restart. |
| Termination during delivery | PASS (simulated) | Matching central acceptance plus lost/local ACK leaves `.enc` for replay; central dedup protects the database. |
| Central acceptance before local ACK | PASS (simulated) | ACK-loss test retained no duplicate-free claim beyond central deduplication. |
| Termination during ACK persistence | PARTIAL | `.enc` is retained until `Files.deleteIfExists` succeeds; repeated replay is expected and deduplicated. No OS crash injection or power loss was run. |
| Corrupt spool recovery | PASS | AES-GCM-corrupted record moved to `.corrupt` and not replayed. |
| Disk capacity/full behavior | PASS (logical limit) | Spool capacity test returns failure before enqueue. Actual OS disk-full behavior was not injected. |
| Sustained packet ingestion | PARTIAL (bounded) | Repeat result: 201 loopback datagrams in 813 ms: 183 queue drops and 17 successful deliveries. No throughput, memory or CPU capacity claim. |
| Queue saturation | PASS (controlled) | Queue capacity 32/workers 2 test observed queue drops; expected under burst overload. |
| Spool backlog/recovery | PASS (bounded) | Central-unavailable replay test and completed-write restart test retained and replayed backlog. |
| Template/sequence capacity eviction | PASS | Unit tests cover template exporter cap and sequence state TTL/capacity eviction. |
| CPU/memory behavior | NOT RUN | No CPU/memory sampler or sustained-duration benchmark was available or performed. |
| `/health/ipfix` endpoint | PARTIAL | Endpoint is loopback-bound and reports counters with no packet values or credentials. It resets with process restart and has no external alerting integration. |
| Health monitoring deployment | NOT RUN | No monitor, scrape schedule or alert rules were configured. |
| mTLS/MariaDB end-to-end with real exporter | BLOCKED | Prior controlled loopback mTLS/H2/MariaDB evidence exists, but no real exporter is configured. MariaDB was not accessed for this operational validation. |
| Real OIDC desktop event readback | BLOCKED | No owner-approved provider/client/reader identity. |

### Exact environment discovery commands

Read-only Windows discovery used:

```powershell
Get-NetAdapter
Get-NetIPConfiguration
Get-CimInstance Win32_ComputerSystem
Get-CimInstance Win32_OperatingSystem
Get-NetRoute -AddressFamily IPv4
wsl.exe --list --verbose
Get-Process
```

VirtualBox inventory was checked when the executable existed:

```powershell
C:\Program Files\Oracle\VirtualBox\VBoxManage.exe list vms
```

No VirtualBox VM was identified and no network/exporter process was found.
No device configuration command was executed.

**Actual final test/build evidence for this task:**

- IPFIX/NetFlow collector Maven package: PASS, exit 0; 42 tests, 0 failures/errors/skips.
- Central Maven package: PASS, exit 0; 77 tests, 0 failures/errors, 7 skipped.
- Central skips: six Docker/Testcontainers tests and one opt-in MariaDB atomicity test.
- No MariaDB SQL or record modification was performed.
- No real exporter, real network, power loss, actual disk-full fault or live OIDC provider was used.

## Phase 4 Step 3 NetFlow v9 implementation status

**Overall status: PARTIAL / synthetic-only.**

Added:

- dedicated 20-byte NetFlow v9 header parser;
- Template, Options Template and Data FlowSet parsing;
- Source-ID/exporter-scoped bounded template cache;
- Source-ID/exporter-scoped bounded sequence tracker;
- standard IPv4/TCP/UDP/ICMP flow normalization;
- dedicated `/api/v1/collector/netflow-v9/batches` central route;
- separate NetFlow v9 environment/configuration and UDP listener;
- batch ID/checksum, mTLS collector identity and REAL provenance payload fields;
- reuse of the existing encrypted spool and central delivery client.

No Flyway migration or schema change was made. NetFlow source identity is
preserved through `eventType=NETFLOW_V9_FLOW`, `collectionMetadata.exportProtocol`,
the Source ID stored in the existing observation-domain field, and protocol-
specific deduplication key content.

Validated synthetically:

| Check | Result |
|---|---|
| NetFlow v9 header/template/data parser | PASS, 5 parser tests |
| Unknown template and malformed record rejection | PASS |
| Template replacement/withdrawal and sequence reset | PASS |
| Existing IPFIX/shared collector suite | PASS, 37 tests |
| Combined collector package | PASS, 42 tests |
| Central package and route compile | PASS, 77 tests, 7 skips |
| Real exporter template refresh/restart | NOT RUN / BLOCKED |
| Real exporter Source ID/uptime behavior | NOT RUN / BLOCKED |
| Real exporter-to-MariaDB end-to-end | NOT RUN / BLOCKED |

This does not establish real NetFlow v9 exporter compatibility or production
readiness. Options Template metadata normalization, vendor field coverage,
exporter uptime wrap, real boot epoch and real MQTT/OIDC readback remain
acceptance limitations.

### Final Step 3 build evidence

| Command | Result |
|---|---|
| `mvn.cmd -B -f ipfix-collector/pom.xml package` | PASS, exit 0; 42 collector tests, 0 failures/errors/skips |
| `mvn.cmd -B -f central-service/pom.xml package` | PASS, exit 0; 77 central tests, 0 failures/errors, 7 skipped |

Central skips are six Docker/Testcontainers tests and one opt-in MariaDB
atomicity test. No real MariaDB, real exporter or real OIDC provider was used
after Step 3 implementation; no MariaDB records or migrations were changed.

## Phase 4 Step 3 acceptance matrix

| Criterion | Status | Evidence |
|---|---|---|
| Dedicated NetFlow v9 architecture | PASS | Separate parser, cache, listener, config and normalized contract without changing IPFIX. |
| 20-byte header/version/count validation | PARTIAL | Synthetic parser tests pass; real vendor header behavior not verified. |
| Template and Data FlowSet parsing | PARTIAL | Synthetic fixtures pass; Options Template normalization and vendor fields remain limited. |
| Unknown/malformed/oversized rejection | PASS | Synthetic parser tests reject unknown templates, malformed records and invalid lengths. |
| Source ID/template scope | PARTIAL | Bounded cache and sequence state implemented; real Source ID reuse/restart untested. |
| Sequence gaps/reset/wrap | PARTIAL | Synthetic sequence tests pass; real exporter semantics unverified. |
| Exporter allowlist, mTLS and provenance | PARTIAL | Reused allowlist/mTLS/spool infrastructure; dedicated route compiled but live route/exporter tests are not run. |
| Encrypted spool and central ACK | PARTIAL | Existing spool and checksum ACK implementation is reused; NetFlow-specific live outage test is not run. |

## Phase 4 Step 4: Syslog implementation and validation (2026-11-24)

**Status: PARTIAL — synthetic RFC 5424/UDP implementation only.** A separate
parser, allowlisted bounded UDP listener, encrypted spool/retry path, dedicated
central Syslog route, configurable provenance, and optional loopback-only
health endpoint are implemented. The existing event schema is reused; no
migration or database operation was performed. No Syslog rule or automatic
response behavior was added.

Focused synthetic results: 11 collector parser/listener tests and 3 central
route/controller tests passed, with zero failures, errors, or skips. The
loopback tests exercised source allowlisting, queue saturation, mock central
outage and restart replay, checksum-matched ACK, duplicate ACK, normalization,
and route certificate/deployment identity checks. They do not constitute a
real mTLS handshake, central persistence, or exporter test.

Final regression packages passed: the collector package (IPFIX, NetFlow v9,
and Syslog) ran 53 tests with zero failures/errors/skips; the central package
ran 81 tests with zero failures/errors and 7 skips (six Docker/Testcontainers
and one opt-in MariaDB atomicity test). The Syslog packaging profile retained
the default IPFIX executable and produced a separate Syslog executable.

The full acceptance matrix, exact commands, environment limits, open gates,
and transport limitations are in the
[Step 4 Syslog validation report](./phase4-step4-syslog-validation-report.md).
The collector behavior and configuration are in the
[Step 4 Syslog architecture document](./phase4-step4-syslog-architecture.md).
Step 4 remains PARTIAL. Real device, central TLS/MariaDB persistence,
authenticated OIDC readback, disk-full/power-loss and operational monitoring
validation remain NOT RUN or BLOCKED.
| Real exporter compatibility | BLOCKED | No authorized exporter/appliance or test network was available. |
| Real MariaDB persistence/E2E | BLOCKED | No real exporter; MariaDB records and schema remain untouched. |
| Real OIDC EVENT_READ readback | BLOCKED | Provider/client/reader configuration unavailable. |

Step 3 is **PARTIAL**. Synthetic implementation evidence does not satisfy
real-exporter compatibility or live E2E acceptance.

## Real-exporter environment discovery (2026-11-23)

**Status: BLOCKED / NOT RUN.** Read-only discovery found a Dell Latitude 7480
test host running Windows 10 Pro 22H2, with Wi-Fi `192.168.18.27/24`, WSL
`172.18.128.0/20`, and VirtualBox host-only `192.168.56.0/24`. The host has
Hyper-V virtualization support and a stopped WSL `docker-desktop`
distribution. No installed or running router, firewall, network appliance,
physical exporter, virtual exporter appliance, nProbe/softflowd/pmacct,
packet exporter, or identified flow-export configuration was found.

No authorized device inventory or test-network approval was available.
Consequently, no exporter configuration or network-device modification was
performed. The following real-exporter work remains NOT RUN:

| Gate | Status | Evidence/limitation |
|---|---|---|
| Exporter vendor/model/firmware discovery | BLOCKED | No real exporter or authorized inventory was found. |
| Exporter authorization | BLOCKED | No test-device owner or written authorization was available. |
| IPFIX template/refresh/withdrawal | NOT RUN | Synthetic templates cover basic/variable fields; real exporter behavior is unverified. |
| Observation Domain and source identity | NOT RUN | No real export source or domain IDs were available. |
| Sequence/gap/wrap/restart behavior | NOT RUN | Synthetic sequence tests exist but do not prove exporter behavior. |
| Exporter reboot/process restart | NOT RUN | No real exporter can be rebooted or restarted. |
| Export-time and boot-epoch behavior | NOT RUN | IE 160 handling is implemented only as a tested synthetic field; real exporter presence/semantics are unknown. |
| Collector/mTLS/MariaDB end-to-end | BLOCKED | Prior controlled loopback and MariaDB evidence are not real-exporter evidence. No database or retained row was changed. |
| Real OIDC `EVENT_READ` readback | BLOCKED | No provider, client, audience or approved reader identity. |

No software exporter was started or installed. The existing WSL Docker
distribution is stopped and no VirtualBox VM or running virtual appliance was
identified.

## Queue saturation investigation (2026-11-23)

### Lifecycle and accounting

1. UDP receives the datagram and applies the configured maximum-size and
   exporter allowlist checks.
2. A worker task parses and validates the complete export message atomically,
   then sequence classification and normalized record creation occur.
3. The task is admitted to an exporter/domain-sharded worker queue. The queue
   executes `AbortPolicy` when its bounded capacity is full.
4. Accepted records write an AES-GCM `.enc` spool entry, attempt central delivery
   synchronously, and retain the spool entry until an accepted-or-duplicate
   response matches batch ID/checksum.
5. The local ACK deletes the spool entry. No ACK is produced by successful UDP
   reception, queue admission, spool write, or HTTP response alone.

The baseline submitted 201 datagrams: one template packet plus 200 data
packets. The exact repeat result was:

| Metric | Result |
|---|---|
| Datagram packets received | 201 |
| Accepted packets | 18 |
| Rejected/dropped packets | 183 |
| Queue drops | 183 |
| Spool-persisted data packets | 17 |
| Successful central deliveries | 17 |
| Queue high-water mark | 16 |
| Heap used | 58 MiB |
| Total test duration | 813 ms |

Accounting: `18 accepted + 183 rejected = 201`. Of the 18 accepted packets,
17 were data records persisted/delivered and one was the template-only packet,
which produces no event. Therefore `183 + 17 = 200`, as reported, omits the
single template packet. This is not a silent adjustment.

### Root cause

The 183 drops are queue-saturation behavior. Queue capacity 32 is divided
among two workers (16 each). All synthetic packets use the same exporter IP
and Observation Domain, so `workerFor` selects the same shard consistently.
The producer submitted 200 data packets without pacing. The UDP receive
thread reached the active shard faster than the two-worker/synchronous
central-I/O consumer could accept work. The HTTP mock was fast; slow central
responses can increase queue residence, but they are not required to explain
the baseline result.

No delivery-memory growth or pool retry loop was observed in this run. The
small 32-queue configuration intentionally drops excess tasks under burst
pressure instead of expanding memory or disk usage. It is not evidence of a
defect in queue bounds.

### Progressive controlled results

| Submitted datagrams | Pace | Received | Accepted | Drops | Persisted | Successful | Queue high-water |
|---|---:|---:|---:|---:|---:|---:|---:|
| 21 (template + 20) | 0 ms | 21 | 18 | 3 | 17 | 17 | 16 |
| 51 (template + 50) | 5 ms | 51 | 45 | 6 | 44 | 44 | 16 |
| 101 (template + 100) | 10 ms | 101 | 101 | 0 | 100 | 100 | 2 |

The 10 ms paced 100-data-packet run produced no queue drops and zero spool
backlog after delivery. The 5 ms run was not drop-free. No performance target
is documented in the PRD/architecture for IPFIX input rate, so this is
comparative controlled evidence, not a capacity claim.

### Central outage

A bounded 20-data-packet outage test retained 21,207 bytes of encrypted spool
backlog before recovery and grew no further memory/disk state within the
test. After a synthetic central restarted, spool replay reduced backlog to
zero, recorded 20 successful deliveries and 20 delivery failures. The failures
were the bounded outage attempts; no unbounded retry loop or memory growth
was observed. The scheduled replay interval remains 10 seconds.

### Finding and correction decision

**Result: PARTIAL / NO SAFE QUEUE-LIMIT CORRECTION CONFIRMED.** The baseline
drops are caused by a documented bounded burst/producer-consumer mismatch,
not a parser, spool, or central persistence failure. Increasing queue limits
would shift but not remove UDP loss and would enlarge memory exposure. No
queue-limit increase was made. Instrumentation was corrected to report
persisted packets, queue high-water, delivery latency counters and backlog.

### Source references reviewed

- IPFIX receive/parse/cache/sequence/metrics: [listener](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixUdpListener.java),
  [parser](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixParser.java),
  [template cache](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/TemplateCache.java),
  [sequence tracker](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/SequenceTracker.java),
  [metrics](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixMetrics.java).
- Spool and mTLS delivery: [encrypted spool](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/EncryptedSpool.java),
  [central ingestion client](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/CentralIngestionClient.java),
  [central collector endpoint](../central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorIpfixController.java).
- Central persistence and worker transactions: [ingestion service](../central-service/src/main/java/com/cybnexis/service/event/EventIngestionService.java),
  [repository](../central-service/src/main/java/com/cybnexis/service/event/EventRepository.java),
  [processing dispatcher](../central-service/src/main/java/com/cybnexis/service/event/EventProcessingDispatcher.java).
- Desktop and server authorization: [desktop API client](../src/com/cybnexis/integration/CentralApiClient.java),
  [PKCE authorization client](../src/com/cybnexis/integration/auth/OidcAuthorizationClient.java),
  [desktop callback server](../src/com/cybnexis/integration/auth/OidcCallbackServer.java),
  [backend mode router](../src/com/cybnexis/integration/mode/BackendModeRouter.java),
  [central security configuration](../central-service/src/main/java/com/cybnexis/service/auth/SecurityConfiguration.java),
  [event controller](../central-service/src/main/java/com/cybnexis/service/api/v1/event/EventController.java).
