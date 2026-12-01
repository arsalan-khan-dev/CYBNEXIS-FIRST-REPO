# Phase 2 Step 9: Local Environment Integration and Validation

**Status:** Local validation substantially complete; live local database and
desktop E2E integration remain blocked or not implemented.

## Baseline report

The repository contains an independently buildable Spring Boot central service
and an existing Java Swing Ant desktop application. Central work through Steps
3-8 is present. The Swing application has no HTTP client reference to the
central `/api/v1` endpoints and continues to use direct JDBC. Therefore desktop
central integration is **NOT IMPLEMENTED**.

## Environment

| Component | Result |
|---|---|
| Java | PASS — Java 21.0.12 |
| Maven | PASS — Maven 3.9.9 |
| Central service build | PASS — `mvn clean package`, 71 tests, 0 failures/errors, 6 skipped |
| MySQL binaries | NOT TESTED LIVE — MySQL 8.4.9 installed; no listener on 3306 |
| MariaDB binaries | NOT TESTED LIVE — MariaDB 13.0.2 installed; no listener on 3306 |
| Docker CLI | AVAILABLE — Docker 29.7.2 |
| Docker/Testcontainers engine | BLOCKED — engine reported invalid/empty server state |
| Apache Ant | BLOCKED — not available on `PATH` |
| Desktop manual Java build | PASS |
| Desktop JAR packaging | PASS — `dist/CYBNEXIS.jar`, 297802 bytes |
| Desktop deterministic tests | PASS — DSA 90,067 assertions, detection 38, engine 20, passwords 8, users 14, incidents 19, forensics 10 |
| Desktop repository integration tests | SKIPPED — `CYBNEXIS_RUN_DB_TESTS` not enabled |
| Desktop packaged launch | BLOCKED — database listener unavailable; no UI workflow passed |

## Central validation

| Check | Status | Result |
|---|---|---|
| Maven clean package | PASS | 71 tests, 0 failures, 0 errors, 6 skipped |
| Packaged JAR startup | PASS | Started on port 18120 with `dev` H2 |
| Flyway V1-V3 | PASS in H2 | V1, V2, V3 applied successfully |
| Liveness | PASS | HTTP 200 `UP` |
| Readiness | PASS | HTTP 200 `READY`, database `UP` |
| Correlation ID | PASS | Generated/echoed on HTTP responses |
| Protected event API | PASS | HTTP 401 without authentication |
| OIDC disabled behavior | PASS | Protected routes fail closed |
| Organization context | PASS under tests | Forged organization/role headers cannot grant access |
| Incidents/alerts/audit | PASS under H2 tests | Persistence, transitions, linking, audit, and permissions tested |
| Event API/deduplication | PASS under H2 tests | Individual/batch validation and duplicate handling tested |
| Detection result persistence | PASS under H2 tests | Deterministic rules persist result records |
| MySQL/Flyway V1-V3 | PASS on live XAMPP MariaDB 10.4.32 | V1-V3 applied successfully to `cybnexis_local` |
| Local desktop + central integration | NOT IMPLEMENTED | No Swing HTTP adapter |

## Live XAMPP MariaDB 10.4.32 state

`cybnexis_local` exists and is empty apart from the central-service Flyway
schema after startup. A dedicated `cybnexis_local@127.0.0.1` account exists,
is host-scoped to loopback, and grants database-scoped data and migration
privileges only on `cybnexis_local`.

The central service is running on port 8080 with:

- liveness: HTTP 200
- readiness: HTTP 200, database `UP`
- `/api/v1/me`: HTTP 401 with OIDC disabled
- `/api/v1/events`: HTTP 401 with OIDC disabled
- `/api/v1/incidents`: HTTP 401 with OIDC disabled

## MySQL validation

Both local database binaries are installed, but no server process/listener was
available on port 3306. Direct TCP probes to both MariaDB and MySQL returned
connection refused. No existing database was created, changed, or deleted.

Testcontainers tests are therefore not a MySQL compatibility pass: six tests
remain skipped because the Docker engine did not expose a usable server.

## Desktop validation

The desktop compiled with JDK 21 and source/target 17. A clean executable JAR
was created at `dist/CYBNEXIS.jar`.

The deterministic desktop test suite passed 90,067 DSA assertions and the
detection, engine, password, user, incident, and forensics assertions shown
above.

Repository integration tests were not enabled. The packaged desktop JAR
reported database initialization failure because no local database listener
was available. No interactive Swing workflow was completed.

## Event-processing reliability

The implemented H2 tests cover:

- Single and batch event acceptance.
- Duplicate event submissions.
- Invalid addresses, timestamps, schemas, and batch limits.
- Deterministic detection persistence.
- Unauthenticated/forbidden event operations.

Not executed locally:

- Live concurrent multi-worker stress testing.
- Queue saturation beyond unit/configured fixtures.
- Worker crash/restart injection.
- Stale processing lease recovery against MySQL.
- Database outage/reconnection against MySQL.
- Service restart with pending event work.

Accepted events remain durable in the database and processing work has a
database-backed lease/retry model. Exact-once processing is not claimed.

## Issues discovered and fixes

One Step 8 queue race was corrected: event status is now set to `QUEUED` at
insert, and executor submission no longer performs a later `markQueued` that
could overwrite an asynchronous `PROCESSED` state.

MySQL Testcontainers expectations were updated for V1-V3 migration inventory.
No historical Flyway migration was modified.

## Changed and added files

- Updated `EventRepository` and `EventProcessingDispatcher` for queue status
  race safety.
- Updated MySQL Testcontainers migration expectations for V1-V3.
- Added [local-development-setup.md](./local-development-setup.md).
- Added this report.

## Remaining limitations

- Desktop has no central REST integration.
- OIDC provider and Swing PKCE client are not implemented.
- Live MySQL migration compatibility is not verified.
- Docker engine state can change externally and Testcontainers is environment-dependent.
- No real IPFIX, NetFlow v9, production Syslog, packet capture, ML detection,
  network scanning, or firewall blocking was implemented.
- Swing interactive workflows and desktop/database E2E behavior require manual
  verification with a running isolated desktop database.
