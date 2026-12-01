# Phase 2 Step 6: Database and Flyway Foundation

**Status:** Implemented for the central service. MySQL runtime verification
remains blocked by the unavailable Docker engine.

## Assessment and ownership

The existing Swing application has a separate MySQL 8.x schema in
`sql/schema.sql` with 12 tables: users, network events, IP records, detections,
threat scores, alerts, incidents, incident-alert links, evidence, blocklist,
blocklist history, and audit logs. The desktop `DatabaseManager` uses its own
connection queue, checks for all required tables, executes the desktop SQL
script on first run, and may add the `simulated` event column. Desktop
repositories call that singleton directly.

That schema contains local password hashes and simulation/workflow data. It is
not imported, shared, baselined, or migrated by the central service. A
nonempty schema without Flyway history is rejected before Flyway creates any
history or application table.

## Central schema and relationships

The initial central schema contains only:

| Table | Purpose | Key/integrity |
|---|---|---|
| `service_deployment` | Bind the physical central-service database to its trusted deployment ID and record the last successful startup verification | `singleton_id` primary key; `deployment_id` unique |
| `flyway_schema_history` | Flyway-managed version, checksum, and migration state | Owned exclusively by Flyway |

`V1__deployment_database_identity.sql` creates the marker and inserts the
trusted `cybnexis.deployment.id` through a constrained Flyway placeholder.
Startup verifies exactly one matching row and updates `last_verified_at`
transactionally. A config/database mismatch prevents startup.

The initial system has no related domain rows, so there is no justified
foreign key, user/role mapping, event, incident, evidence, or durable audit
table. The database boundary remains one deployment per organization. Future
tables must use that server-established deployment context and receive
constraints only when actual relationships exist.

## Migration safety

- Location: `classpath:db/migration`.
- Naming: `V<number>__description.sql`.
- Migration validation enabled; `baseline-on-migrate=false`,
  `out-of-order=false`, and `clean-disabled=true`.
- Development, test, and production profiles run Flyway. The unprofiled
  foundation keeps migrations disabled and retains its prior no-database
  behavior.
- Before migration, a custom strategy checks the current schema. If it has
  application tables but no Flyway history, startup fails without creating
  `flyway_schema_history`. Even when history exists, only Flyway's history
  table and the current `service_deployment` table are allowed; unrelated
  existing tables cause startup to fail. The allow-list must be updated with
  each approved central-service schema migration.
- No migration targets `sql/schema.sql` or the Swing database.

Do not run `baseline`, `clean`, or `repair` as a workaround for an unknown
schema. For an unexpected migration failure, stop deployment, preserve the
database and migration logs, compare the state with a verified backup, and
prefer a reviewed forward-fix. MySQL DDL may commit independently; do not
assume rollback undoes a partially applied migration.

## Configuration

Development and test profiles use isolated H2 in MySQL mode unless overridden.
The development default is an in-memory database; it is not production
storage. The production profile requires external database URL, username, and
password. Remote production URLs require
`sslMode=VERIFY_IDENTITY`; local loopback installations are allowed. The
service never creates an arbitrary MySQL schema (`createDatabaseIfNotExist` is
not enabled).

Pool defaults are maximum 10, minimum idle 2, 5-second acquisition timeout,
2-second validation timeout, and 30-minute maximum connection lifetime. The
pool-size environment variables are `CYBNEXIS_DATABASE_POOL_MAX` and
`CYBNEXIS_DATABASE_POOL_MIN`.

The production database variables are:

```text
CYBNEXIS_DATABASE_URL
CYBNEXIS_DATABASE_USERNAME
CYBNEXIS_DATABASE_PASSWORD
CYBNEXIS_DEPLOYMENT_ID
CYBNEXIS_DATABASE_POOL_MAX       (optional; default 10)
CYBNEXIS_DATABASE_POOL_MIN       (optional; default 2)
```

No credentials are stored in source or YAML. The runtime fails on missing
production settings or an unsafe remote URL. Store these values in the
deployment's approved secret mechanism; do not put passwords on command lines.

## Transactions and persistence

Spring JDBC `JdbcTemplate` is the persistence boundary; controllers do not
access the database. `DeploymentIdentityRepository` uses parameterized SQL.
`DeploymentDatabaseIdentityService` owns the Spring-managed transaction that
checks the configured identity and records successful verification. Failed
verification or transaction failure prevents the timestamp write from
committing. No multi-entity business transaction is introduced in this step.

HikariCP is provided through Spring Boot JDBC auto-configuration. Database
exceptions remain server-side; API errors do not return SQL, connection URLs,
or credentials. Production migrations run before application startup and the
service refuses to start when Flyway validation/migration or deployment
identity verification fails.

## Build and verification commands

From `E:\CYBNEXIS\CYBNEXIS\central-service`:

```powershell
mvn clean test
mvn clean package
```

To run with the local development database:

```powershell
java -jar target/cybnexis-central-service-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
```

After an approved central MySQL deployment, verify migration history and the
database binding using a separately authenticated DBA session:

```sql
SELECT installed_rank, version, description, success
FROM flyway_schema_history
ORDER BY installed_rank;

SELECT singleton_id, deployment_id, created_at, last_verified_at
FROM service_deployment;
```

Back up the central database before upgrades; verify the backup by restoring
to an isolated database before relying on it. No backup/restore execution is
claimed in this step. The Swing database needs its own backup and upgrade
process and is outside this service's Flyway configuration.

## Validation results

- H2 2.3.232 (MySQL compatibility mode): migration, history, repeated
  migration, checksum validation, uniqueness/primary-key constraints,
  parameterized repository calls, startup identity checks, and transaction
  commit/rollback tests passed. Flyway 10.20.1 emits a warning that H2 2.3.232
  is newer than its stated supported H2 version (2.2.224); this is not evidence
  of MySQL compatibility.
- Flyway safety tests on H2: a populated legacy-style schema was rejected
  without adding Flyway history or changing its table; an intentionally failed
  migration prevented application-context startup.
- Testcontainers MySQL tests are pinned to MySQL 8.4.4. Testcontainers could
  not initialize a valid Docker engine in this environment, so all six MySQL
  tests were skipped. **No MySQL server version was tested, and MySQL
  compatibility remains unverified.**
- `mvn clean package`: **59 tests, 0 failures, 0 errors, 6 skipped**; build
  succeeded. The skipped tests are the MySQL Testcontainers cases.
- Started the packaged JAR on port 18088 with `--spring.profiles.active=dev`.
  Flyway applied V1; liveness returned HTTP 200 `UP`, readiness returned HTTP
  200 `READY` with database `UP`, and `/api/v1/me` returned HTTP 401 with OIDC
  disabled. The service process was stopped after verification.
- Started the packaged JAR without an active profile on port 18089. Liveness
  and readiness returned HTTP 200; readiness reported `READY` with database
  `NOT_CONFIGURED`, preserving the no-database default behavior. The process
  was stopped after verification.
- Apache Ant was unavailable and the desktop build was not run. No Swing
  source, Ant file, desktop schema, or existing desktop database was modified
  or selected by the central service.

## Scope and known limitations

- No desktop source, Ant file, desktop schema, or existing desktop database
  was modified or connected.
- No domain repositories or user/role/audit tables were added.
- No foreign key is present because this migration contains no related
  entities; no artificial relationship was introduced solely for a test.
- MySQL migration/constraint behavior, production TLS connectivity, backup
  recovery, and a live production database remain unverified.
