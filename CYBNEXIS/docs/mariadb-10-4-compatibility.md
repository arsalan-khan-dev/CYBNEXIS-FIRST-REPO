# MariaDB 10.4.32 Compatibility Verification

**Historical compatibility:** PASS for Flyway V1-V3 and persistence checks
on the one-off `cybnexis_mariadb_verify_20261122` database.

**Current `cybnexis_local` validation (2026-11-23): PASS for Flyway V1-V4,
V4 schema verification, controlled IPFIX persistence, and transaction
failure-injection tests on MariaDB 10.4.32.** Authorized API retrieval remains
NOT RUN because no owner-approved OIDC reader identity is configured. The
database, account, version, and target were checked before testing. No
password was logged or persisted. See the [Phase 4 Step 2 readiness
assessment](./phase4-step2-environment-readiness-report.md).

**Acceptance-audit scope:** these results establish local MariaDB compatibility
and tested per-event persistence/transaction behavior. They do not establish
authorized API readback, production deployment readiness, or the broader
collector crash-recovery and multi-event batch guarantees in the product
architecture. The retained orphan and five atomicity-test events remain
untouched. See the [final Step 2 acceptance matrix](./phase4-step2-final-validation-report.md#final-step-2-acceptance-gate-audit-2026-11-23).

| Check | Result |
|---|---|
| Target database/account/server through read-only client and JDBC | PASS (`cybnexis_local`, `cybnexis_local@127.0.0.1`, MariaDB 10.4.32) |
| Pre-migration Flyway history and deployment identity | PASS (V1-V3 successful; deployment `local-dev`) |
| Pre-migration expected table inventory and absence of V4 objects | PASS (expected 9 tables; zero V4 columns, index, or check constraint) |
| Fixed datasource and process-scoped empty password | PASS (`127.0.0.1:3306/cybnexis_local`; no password persisted or logged) |
| Flyway migration validation and V4 application | PASS (4 migrations validated; V4 applied; schema now at v4) |
| Post-migration V1-V4 history | PASS (all four rows report success=1) |
| V4 telemetry columns, index, and constraint | PASS (all seven columns; expected two-column index; check constraint clause verified) |
| Database-scoped grants | PASS (owner-reported; not changed) |
| Static review of V4 migration SQL | PASS |
| Targeted H2 migration/persistence/provenance tests | PASS (12 tests; no failures/errors/skips; H2 only) |
| MariaDB telemetry insertion and processing | PASS (controlled IPFIX/mTLS request; one event and one processed work row) |
| MariaDB duplicate delivery | PASS (same logical identity acknowledged; SQL count remained one; raw response body not captured) |
| Read-only retained-row investigation | PASS (row 1 remains the sole orphan; atomicity-run aggregate remained at one orphan) |
| MariaDB event/processing-row insertion failure injection | PASS (no new row on failure; `PERSISTENCE_ERROR`; retry accepted; replay deduplicated) |
| MariaDB worker detection-insert failure | PASS (active transaction observed; detection rolled back; both statuses retryable; retry completed) |
| MariaDB worker processed-state update failure | PASS (detection and partial status update rolled back; both statuses retryable; retry completed) |
| MariaDB transaction-state assertions | PASS (active transactions observed at insert, detection, processed update, and retry updates) |
| MariaDB atomicity test counts | PASS (before both runs `2/1/0/1`; final `7/6/5/1` events/processing/detections/orphans) |
| Opt-in MariaDB atomicity integration test | PASS (1 test, 0 failures/errors/skips; direct MariaDB 10.4.32 connection) |
| Central suite/package | PASS (77 tests, 0 failures/errors, 7 skips: 6 Docker-dependent tests and the opt-in MariaDB test when disabled; details in the final validation report) |
| Authorized event retrieval | NOT RUN (requires an owner-approved OIDC reader identity) |

No password, account, grant, or authentication configuration was changed.
Only `cybnexis_local` was targeted.

The owner may run
[`Run-MariaDbV4Validation.ps1`](../central-service/Run-MariaDbV4Validation.ps1)
with `-UseEmptyPassword -ApplyToCybnexisLocal` to repeat the migration startup.
The deployment owner should not rerun it unless a migration is intentionally
required.

## Current `cybnexis_local` V4 execution

The read-only preflight confirmed the exact database and matched account,
MariaDB version, `local-dev` deployment identity, V1-V3 successful history,
and the expected nine pre-migration tables. It found none of the seven V4
columns, the V4 index, or the V4 check constraint before startup.

The launcher used the `dev` profile with the exact loopback JDBC URL, the
confirmed empty local password, and the same `local-dev` deployment identity.
Flyway retained validation, `baseline-on-migrate=false`, `clean-disabled=true`,
and `out-of-order=false`. Startup logs showed four migrations validated,
current version 3, V4 applied successfully, and schema version 4. The service
startup check also set `service_deployment.last_verified_at`; this is existing
application startup behavior.

Read-only post-migration queries confirmed:

- Flyway versions 1, 2, 3, and 4 each have `success=1`.
- The schema has the expected nine tables; V4 adds no table.
- `central_events` has all seven V4 columns with the expected MariaDB types.
- `idx_central_events_collector_received` covers `collector_id` then
  `received_at` and is non-unique.
- `ck_central_events_provenance` is a CHECK constraint enforcing
  `REAL`, `SIMULATION`, or `UNKNOWN`.
- `DATABASE()`, `CURRENT_USER()`, and `VERSION()` still identify
  `cybnexis_local`, `cybnexis_local@127.0.0.1`, and MariaDB 10.4.32.

## Live IPFIX persistence and deduplication

The central service was run against only
`127.0.0.1:3306/cybnexis_local`, with Flyway disabled for this ingestion run.
The existing collector sent a protocol-valid IPFIX template and data record
from the allowlisted loopback exporter over UDP, then delivered it to the
central ingestion API using a dedicated test client certificate. No schema,
account, grant, password, or unrelated database was changed.

The successful test event is:

| Field | Persisted value |
|---|---|
| Database row ID / event ID | `2` / `a77c491844b5e8e7739c54b81c8728708e00418a1699c4b8c0670fd4c122c287` |
| Provenance / simulation flag | `REAL` / `0` |
| Collector / exporter | `mariadb-ipfix-test-collector` / `127.0.0.1` |
| Observation Domain / sequence | `1866534984` / `830874447` |
| Source / destination | `192.0.2.77:40001` / `198.51.100.44:9443` |
| Protocol / packets / bytes | `TCP` / `9` / `1234` |
| Processing status / attempts | `PROCESSED` / `1` |

| Executed check | Expected result | Actual result |
|---|---|---|
| Database target and version | Only `cybnexis_local` on MariaDB 10.4.32 | PASS; target/account/version verified before the test |
| Valid IPFIX receive and parse | Template/data message becomes one normalized flow | PASS; row ID 2 contains the expected flow fields |
| Source allowlist and mTLS identity | Allowlisted source and trusted authenticated collector accepted | PASS; the loopback exporter was allowlisted and the dedicated client certificate authenticated |
| Collector identity and provenance | Authenticated collector identity preserved, `REAL`, simulation flag false | PASS; collector/exporter metadata and `REAL`/`0` persisted |
| Processing persistence | One linked work row reaches `PROCESSED` | PASS; one attempt |
| Duplicate logical record | Replay is acknowledged without an additional event or work row | PASS; SQL counts stayed at one, acknowledgment accepted, spool empty; response body not archived |
| Schema and migration history during ingestion | No migration or schema change | PASS; Flyway disabled for ingestion; read-only history remained V1-V4 successful |
| Credential handling | Do not expose or persist the local password | PASS; no password appeared in output, logs, source, or configuration |
| First valid insertion before fix | No partial event without its processing row | FAIL; row ID 1 was `QUEUED` with no work row; defect fixed for subsequent run, artifact retained |
| Intermediate PowerShell packet builder | Valid IPFIX packet reaches the collector | NOT RUN; generated packet was invalid and created no row; final valid packet test succeeded |
| Test-data cleanup | Remove only data when an established safe cleanup path exists | NOT RUN; no safe cleanup strategy was available, so all identified test rows were retained |
| Authorized event API readback | Approved `EVENT_READ` identity retrieves event | NOT RUN; no configured owner-approved OIDC reader identity |

Read-only SQL found exactly one matching central event and one associated
processing row. The same logical record was then submitted again through the
collector, changing only an ignored ingress-interface Information Element so
the collector's exact-packet fingerprint would not suppress the replay. The
event count remained one, the processing row count remained one, the collector
reported no delivery warning, and its spool was empty. The collector accepts
an acknowledgment only when accepted plus duplicate equals one and rejected
equals zero; the central service's existing deduplication branch reports a
duplicate for this key. The raw HTTP response body was not captured, so the
duplicate count is evidenced indirectly by this strict acknowledgment rule
and the unchanged SQL counts.

An earlier valid request, before the generated-key fix, left a separate
test event (row ID `1`, event ID
`58a04e0fd084d710f5d99cd7b68d08c8b1aadf4b293a43e0ceeb871a17ed9b7a`,
domain `311165474`, sequence `1758785338`) with `REAL` provenance and
`QUEUED` status but no processing row. The central endpoint did not
acknowledge that batch. The failure was consistent with MariaDB returning a
generated-key label outside the repository's previously recognized `ID` and
`id` names. `EventRepository` now falls back to the first numeric generated
key, and the corrected live run created and processed row ID 2 successfully.
The orphan row was not deleted or edited because no safe test cleanup
procedure is defined; it remains a known test artifact and queue-integrity
limitation.

## Read-only investigation of retained row 1

A JDBC connection to `127.0.0.1:3306/cybnexis_local` was marked read-only.
Only `SELECT` statements were issued. The joined event/processing query
returned. An initial JShell wrapper printed the same rows but exited 1; the
queries were repeated with a compiled Java JDBC probe, which exited 0. The
compiled probe is the passing evidence below:

```sql
SELECT e.id, e.event_id, e.status, e.provenance, e.collector_id, e.exporter_ip,
       e.observation_domain_id, e.exporter_sequence,
       p.event_id AS processing_event_id, p.status AS processing_status,
       p.attempt_count, p.retry_count
FROM central_events e
LEFT JOIN central_event_processing p ON p.event_id = e.id
WHERE e.id IN (1, 2)
ORDER BY e.id;

SELECT COUNT(*) AS total_events,
       SUM(CASE WHEN p.event_id IS NULL THEN 1 ELSE 0 END) AS orphan_events
FROM central_events e
LEFT JOIN central_event_processing p ON p.event_id = e.id;
```

- Row 1, event ID
  `58a04e0fd084d710f5d99cd7b68d08c8b1aadf4b293a43e0ceeb871a17ed9b7a`,
  collector `mariadb-ipfix-test-collector`, exporter `127.0.0.1`, domain
  `311165474`, sequence `1758785338`, status `QUEUED`, provenance `REAL`;
  there is no matching `central_event_processing` row.
- Row 2 is the successful controlled event, with one matching processing row
  at `PROCESSED`, one attempt, and zero retries.
- A database-wide aggregate at the time of this initial query found two
  events and one orphan. Later atomicity tests added five identified test
  events; the orphan aggregate remained one.

The cause is traceable to the first-attempt code path. `EventRepository.insert`
successfully inserted the event row, then failed to extract its generated ID
using the then-current `ID`/`id` lookup (the exact key-map labels were not
captured). It threw before inserting the processing row. At that time,
`EventIngestionService.accept` was `@Transactional` and caught the
`RuntimeException` inside the transaction, converting it to a per-event
rejection. Since it did not escape the transaction boundary, the successful
event insert committed. The numeric-key fallback fixed that particular
generated-ID failure.

The current source correction removes the batch transaction and marks
`EventRepository.insert` transactional, enclosing the event and processing
row inserts together. The service catches insertion failures after the
repository transaction has rolled back, logs the exception type only, and
returns `PERSISTENCE_ERROR`.
because `central_events` is already inserted with `QUEUED` status,
`markQueued` was also removed as a redundant post-dispatch write. The H2
regression covers processing-row insert rollback. The opt-in
`MariaDbEventAtomicityIntegrationTests` was required because the regular
`EventProcessingIntegrationTests` hard-codes H2 and deletes all event tables
in `@BeforeEach`; the Testcontainers suite uses MySQL 8.4.4 and could not run
without Docker. The MariaDB-specific test fixed its target to
`127.0.0.1:3306/cybnexis_local`, disabled Flyway, used unique event IDs,
recorded counts, and performed no cleanup.

Against MariaDB 10.4.32, it confirmed `cybnexis_local`,
`cybnexis_local@127.0.0.1`, four successful migration-history rows, and InnoDB
for `central_events`, `central_event_processing`, and
`central_detection_results`. A one-time processing-row insert failure
returned `PERSISTENCE_ERROR` and left counts unchanged. Retrying the same
event was accepted; replay was counted as a duplicate with one event and one
processing row. Worker failures were injected during detection insertion and
after the processing row had been marked processed but before the event
status update. Runtime checks observed active transactions for insertion,
detection, paired status, and retry writes. Both failures produced consistent
`RETRY_SCHEDULED` states without a partial detection or processed state;
scheduled retries then completed with one detection each.

Across both test executions, counts changed from 2 events, 1 processing row,
0 detections, and 1 orphan to 7, 6, 5, and 1. Row 1 was not updated or
deleted. Five new test events and their processing/detection rows were
retained because no safe cleanup procedure is established. Normal application
startup also updated its existing `service_deployment.last_verified_at`
field. No schema, account, grant, password, or unrelated database was
changed. Authorized API retrieval remains NOT RUN.

The controlled event and duplicate checks used no simulation path. A separate
PowerShell packet-builder attempt did not produce a valid record and created
no database row; the final successful run used a protocol-valid packet
generator. The event rows were retained as evidence.

## Environment

- XAMPP MariaDB: 10.4.32-MariaDB
- Java: 21.0.12
- Maven: 3.9.9
- Spring Boot: 3.4.1
- Flyway core/MySQL: 10.20.1
- MySQL Connector/J: 9.1.0
- HikariCP: Spring Boot 3.4.1 managed version
- Historical scratch-database JDBC URL used for the earlier V1-V3 test:
  `jdbc:mysql://127.0.0.1:3306/cybnexis_mariadb_verify_20261122?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true&characterEncoding=UTF-8`
- Current V4 and telemetry target:
  `jdbc:mysql://127.0.0.1:3306/cybnexis_local?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true&characterEncoding=UTF-8`

The Flyway/JDBC startup log can identify the protocol server as MySQL 5.5,
even when the actual MariaDB server reports `10.4.32-MariaDB`; this is not a
release downgrade. Direct server metadata confirmed MariaDB 10.4.32.

## Final Step 2 acceptance-audit note

The previously executed, read-only MariaDB evidence remains:

- Target: `cybnexis_local`, `127.0.0.1:3306`, MariaDB 10.4.32.
- V1-V4 history/schema checks passed; no migration or schema change was made
  during transaction-failure validation.
- The atomicity test recorded counts changing from
  `2/1/0/1` to `7/6/5/1` (events/processing/detections/orphans).
- The five added controlled events and all associated rows remain. Row ID 1
  remains the sole orphan and was not modified or deleted.
- The failure-injection test verified rollback on insert, detection and paired
  processed-state failures; retry and replay behaved as recorded above.
- The orphan is attributable to the earlier generated-key/caught-exception
  defect, which is fixed and covered by later MariaDB failure injection. This
  supports an isolated retained test artifact, not proof of a recurring
  current transaction defect. Its owner-approved disposition is still an
  explicit roadmap gate.

No database connection or SQL was used during the final acceptance audit.
Database conclusions above cite the previously executed MariaDB test evidence;
they were not rerun or altered for this documentation update.

The later IPFIX collector reliability remediation changed only collector,
central batch-response metadata and documentation. It did not change the
database, schema, migration, account, grant or retained row state.

The queue-saturation investigation likewise made no database or schema
change. It added loopback synthetic-load tests and collector metrics only.

The real-exporter discovery made no database or network-device change. No
real Exporter → MariaDB end-to-end run was available or authorized.

## Migration compatibility

V1 and V2 applied successfully. V3 initially failed for two compatibility
issues:

1. `VARCHAR(16384)` under utf8mb4 exceeded MariaDB's 16,383-character
   column limit. `message` and `structured_attributes` now use `TEXT`.
2. `TIMESTAMP(6) NOT NULL` fields, including `normalized_timestamp`, produced
   an invalid implicit/default timestamp problem under the XAMPP strict SQL
   mode. V3 now uses `DATETIME(6)` for event timestamps and processing
   timestamps.

After the correction:

- V1: success
- V2: success
- V3: success
- Flyway history: 3 successful applied migrations
- Restart: schema at version 3; no migration rerun

MariaDB reported named-primary-key warnings (`SQL 1280`) such as
`Name 'pk_central_events' ignored for PRIMARY key`. The primary keys were
created and constraints were present; the warnings concern naming support,
not missing primary-key enforcement.

Flyway and runtime credentials shared the dedicated local account during
verification. The XAMPP account was created only for the test database and
was removed afterward.

## Live persistence tests

All tests used a newly created empty database:
`cybnexis_mariadb_verify_20261122`.

The database was absent before creation and contained 0 tables. No existing
XAMPP database was selected or modified.

Passed:

- JDBC/Hikari connectivity
- Flyway V1-V3 migration
- Deployment identity row and startup verification
- Health liveness/readiness
- Protected `/api/v1/me` rejection with OIDC disabled
- Incident insert
- Alert insert
- Incident-alert link
- Audit event insert
- Event insert
- Processing work insert
- Duplicate deduplication-key rejection
- Transaction rollback
- Constraint/foreign-key inventory
- Restart with version 3 already applied

The duplicate event test returned `1062` for
`uq_central_events_dedup`, confirming deduplication uniqueness.

The rollback test inserted a rollback-only incident and confirmed 0 matching
records remained afterward.

The dedicated test database and account were removed after verification.

## Remaining limits

- HTTP event/incident mutations were not completed while OIDC is disabled
  because protected routes correctly return 401.
- Worker concurrency, database disconnection/reconnection, stale lease
  recovery, and restart-with-pending-work behavior were not fault-injected
  live against MariaDB.
- A real OIDC provider and desktop PKCE client were not tested.
- MariaDB compatibility should still be included in CI for future migrations.

## Separate scratch-schema example (not the central-service target)

The following optional example uses `cybnexis_mariadb_local`; it is not the
central service's documented `cybnexis_local` schema and is not evidence that
either database/account currently exists.

Create a new isolated database:

```sql
CREATE DATABASE cybnexis_mariadb_local
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

Use a dedicated account and external password environment variable:

```sql
CREATE USER 'cybnexis_mariadb'@'127.0.0.1'
  IDENTIFIED BY '<unique-local-password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON cybnexis_mariadb_local.*
  TO 'cybnexis_mariadb'@'127.0.0.1';
```

PowerShell:

```powershell
$env:CYBNEXIS_DEPLOYMENT_ID="mariadb-local"
$env:CYBNEXIS_DATABASE_URL="jdbc:mysql://127.0.0.1:3306/cybnexis_mariadb_local?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true&characterEncoding=UTF-8"
$env:CYBNEXIS_DATABASE_USERNAME="cybnexis_mariadb"
$env:CYBNEXIS_SERVICE_PORT="8080"
$securePassword = Read-Host "Local database password" -AsSecureString
$passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $env:CYBNEXIS_DATABASE_PASSWORD =
        [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
}

cd E:\CYBNEXIS\CYBNEXIS\central-service
java -jar target\cybnexis-central-service-0.1.0-SNAPSHOT.jar `
  --spring.profiles.active=dev
```

Verify:

```powershell
curl.exe -i http://127.0.0.1:8080/api/v1/health/live
curl.exe -i http://127.0.0.1:8080/api/v1/health/ready
```
