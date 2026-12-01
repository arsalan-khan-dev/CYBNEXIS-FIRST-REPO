# CYBNEXIS Batch 24 — Database Account and Privilege Review

**Assessment date:** 2026-11-30  
**Mode:** read-only; no account or credential changes

## MariaDB accounts observed

The active server is the XAMPP MariaDB 10.4.32 instance using
`C:\xampp\mysql\bin\my.ini`.

| Account | Observation | Review |
|---|---|---|
| `root` | Host entries observed: `localhost`, `127.0.0.1`, `::1`. A passwordless TCP login to `127.0.0.1` resolved to `root@localhost`. The plugin field was blank in the metadata inspected. | **High risk.** Passwordless local administrative access is confirmed. No wildcard root host was observed, but the effective plugin and complete administrative policy remain unresolved. Do not lock or alter root until an approved alternate admin path is verified. |
| `cybnexis_app@localhost` | Uses `mysql_native_password`; the previous no-password attempt was denied. Observed schema privileges: SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES. | **Over-privileged for a runtime-only identity.** CREATE/ALTER/INDEX/REFERENCES should be separated into a controlled migration role where the application architecture permits. |
| Central service database identity | No production central MariaDB connection was observed; the running central service had used its development profile/H2 in the prior health check. | **Unknown / not assessed.** Production configuration expects externalized credentials. No live central database account or its grants were verified. |

No authentication string or password hash is included here. A diagnostic
response did unintentionally return a password-verifier field; that value is
omitted. The owner should rotate the affected `cybnexis_app` credential under
change control.

## Desktop database path and account need

The central-only launcher path now:

- Requires a valid CENTRAL backend configuration and refuses LEGACY startup.
- Does not initialize `DatabaseManager`, create JDBC connections, count local
  users, or use local database authentication.
- Exposes only Dashboard, Network Monitor, Alerts, and Incidents, which use
  central services; local-only panels are disabled.
- Keeps `db.*` and `CYBNEXIS_DB_*` settings for legacy/repository tooling and
  optional database tests, but these settings are not consumed by the
  desktop launcher.

The direct desktop-to-MariaDB launch-path finding is **resolved in software**.
No authenticated central endpoint or OIDC provider was configured for this
verification, so the central readback path is not yet operationally qualified.
The existing `DatabaseManager` and JDBC repositories remain in the source tree
for non-launcher tooling; this does not change the central desktop's path.

## Credential placement and packaging

- Desktop source/config references the password through
  `CYBNEXIS_DB_PASSWORD`; no quoted literal password/secret assignment was
  found in the scanned production source/config trees.
- Central production configuration uses `CYBNEXIS_DATABASE_URL`,
  `CYBNEXIS_DATABASE_USERNAME`, and `CYBNEXIS_DATABASE_PASSWORD`.
- Inspected packaged desktop/central archives contained no nonempty literal
  DB password property; central profile password values were environment
  placeholders.
- Runtime environment, OS secret store contents, and any deployment-specific
  override were not read. Packaging review does not prove runtime secrets are
  safe.

## Connection pools, transactions, and profile separation

- The legacy `DatabaseManager` class uses a custom `ArrayBlockingQueue` pool
  (`db.pool.size`, default 5), eagerly creates JDBC connections through
  `DriverManager`, waits up to 10 seconds for a borrowed connection, and
  checks validity before returning it. Remote database URLs must use
  `sslMode=VERIFY_IDENTITY`; local TLS-disabled URLs are allowed with a
  warning. This pool is not initialized by the central-only launcher.
- Desktop transaction boundaries are manual in selected repositories
  (including user and incident operations); there is no shared application
  transaction manager around all local repository workflows.
- Central service uses Spring Boot's Hikari pool: default maximum 10,
  minimum idle 2, connection timeout 5 seconds, validation timeout
  2 seconds, and max lifetime 30 minutes. Spring `@Transactional` is used
  for selected event, alert, incident, and deployment-identity operations.
- Central production configuration externalizes URL, username, and password
  and enables Flyway. The runtime datasource and Flyway currently share those
  credentials; a separate migration identity is not configured in the
  inspected profile.
- `application-dev.yml` defaults to in-memory H2, while
  `application-prod.yml` requires an externally supplied MySQL-compatible
  JDBC URL and credentials. Both profiles accept the
  `CYBNEXIS_DATABASE_URL` override, so profile separation is present but an
  environment mistake could direct a development process at an external
  database. Add a profile-specific guard before using dev/test against any
  retained database.

## Least-privilege target

Pending table-level operation analysis and owner approval:

1. A distinct migration identity performs Flyway/schema changes during a
   controlled deployment.
2. A central runtime identity receives only the data privileges required by
   central event, detection, alert, incident, and audit operations.
3. Desktop mode authenticates to Central using OIDC and does not hold or use
   database credentials. The no-direct-database launcher path is implemented;
   provider-backed verification remains pending.
4. Do not re-enable a desktop LEGACY launch path without a separate approved,
   isolated product decision.

Do not revoke the current grants without owner approval and an independent
account-usage review; no database accounts, credentials, or data were changed.
