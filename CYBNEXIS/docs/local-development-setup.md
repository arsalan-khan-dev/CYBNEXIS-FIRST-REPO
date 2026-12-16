# CYBNEXIS Local Development Setup

This guide starts the available CYBNEXIS components on Windows. It is a local
development procedure, not a production deployment guide.

## Required software

- Java 21 JDK
- Apache Maven 3.9 or later
- Local MariaDB or MySQL for desktop/MySQL validation
- Optional Docker Desktop for Testcontainers
- No Ant installation is required for manual desktop validation, but `build.xml`
  remains the existing Ant build definition

Verified in this environment:

- Java 21.0.12
- Maven 3.9.9
- MariaDB client/server binaries: 13.0.2
- MySQL client/server binaries: 8.4.9
- Docker CLI: 29.7.2
- Apache Ant: not installed on `PATH`
- XAMPP MariaDB: 10.4.32-MariaDB

## 1. Configure Java and Maven

Open PowerShell and verify:

```powershell
java -version
C:\Tools\apache-maven-3.9.9\bin\mvn.cmd -version
```

Use Java 21 for the central service. The desktop build targets Java 17 source
and bytecode and can be validated with JDK 21.

## 2. Prepare a local central-service database

### XAMPP MariaDB 10.4.32

The verified local JDBC URL uses the MariaDB protocol through
MySQL Connector/J:

```text
jdbc:mysql://127.0.0.1:3306/<isolated-database>?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true&characterEncoding=UTF-8
```

Use only the dedicated `cybnexis_local` database and restricted account. Do
not select `mysql`, `phpmyadmin`, `test`, or any other application database.
Flyway V1-V4 and the V4 schema objects were validated against MariaDB 10.4.32
on `cybnexis_local` on 2026-11-23. The account uses an empty password for
this local development setup; the validation passed it only to the
central-service process. Do not reuse this empty-password setting elsewhere.

The central service's `dev` profile uses isolated H2 by default. H2 is suitable
for local UI/API smoke testing but is not MySQL verification.

If provisioning a new local database, create an isolated database and
application account in a separate DBA shell. Do not recreate or overwrite an
existing database/account; never use a desktop or production account:

```sql
CREATE DATABASE cybnexis_local CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER 'cybnexis_local'@'127.0.0.1'
    IDENTIFIED BY '<unique-local-password>';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON cybnexis_local.*
    TO 'cybnexis_local'@'127.0.0.1';
```

The shown database-scoped grant includes the privileges used by the
application and forward migrations. Flyway `clean` is disabled; do not grant
`DROP` just to run migrations. Only add a privilege if a reviewed migration
specifically requires it. The verified account is host-scoped to `127.0.0.1`, not `localhost` or all
hosts; its grants remain owner-reported and were not changed during
validation.
For the completed validation, the owner-confirmed empty password was passed
only to the central-service process; it was not written to source or
documentation.

The account was created for the dedicated `cybnexis_local` database. MariaDB
reported it as:

```text
cybnexis_local@127.0.0.1
```

The live service used the account against MariaDB 10.4.32; Flyway V1-V4
completed successfully on `cybnexis_local`. V4 adds telemetry provenance and
collector metadata to `central_events`, including seven columns, an index,
and a provenance check constraint.

The purpose-built launcher pins the connection to `cybnexis_local` and passes
database variables only to the central-service Java process. Its default
password prompt is secure; `-UseEmptyPassword` was used for the completed run
because the owner explicitly confirmed that local account configuration. The
launcher does not write credentials to a file, command line, or persistent
environment.

```powershell
cd E:\CYBNEXIS\CYBNEXIS\central-service
.\Run-MariaDbV4Validation.ps1 -UseEmptyPassword -ApplyToCybnexisLocal
```

This command was used for the completed local V4 validation. The explicit
switches authorize this fixed-target run and select the owner-confirmed empty
password without prompting or logging it. The launcher runs the packaged
central-service JAR with the `dev` profile and normal Flyway startup, bound to
`127.0.0.1:8080`. Do not rerun it unless another migration is intentionally
approved, and never point it at another database.

```sql
SELECT version, description, success
FROM flyway_schema_history
WHERE version IN ('1', '2', '3', '4')
ORDER BY installed_rank;

SELECT column_name, data_type
FROM information_schema.columns
WHERE table_schema = 'cybnexis_local'
  AND table_name = 'central_events'
  AND column_name IN (
      'provenance', 'collector_id', 'exporter_ip',
      'observation_domain_id', 'exporter_sequence',
      'ingestion_timestamp', 'collection_metadata'
  )
ORDER BY ordinal_position;
```

The migration history and schema checks above were run after startup and
confirmed V1-V4 success and all seven telemetry columns. A subsequent
controlled IPFIX/mTLS test inserted and processed a REAL telemetry event in
`cybnexis_local`; replaying the same logical event did not add another event
or processing row. One earlier failed test left an orphan `QUEUED` event
without a processing row; it was retained and is documented with its exact
identifier in the [MariaDB compatibility report](./mariadb-10-4-compatibility.md).
Authorized API retrieval remains NOT RUN because no owner-approved OIDC reader
identity is configured. Do not include passwords in SQL, screenshots, logs,
or reports.

Do not add the password to YAML or source. Remote MySQL URLs in `prod` require
`sslMode=VERIFY_IDENTITY`; local loopback is allowed to use
`sslMode=DISABLED`.

## 3. Flyway behavior

Flyway runs V1-V4 in dev/test/prod profiles. Migrations are not baseline,
clean, or out-of-order operations:

- V1: deployment identity.
- V2: incidents, alerts, alert links, and audit events.
- V3: normalized events, processing work, and detection results.
- V4: telemetry provenance and collector/exporter metadata for central events.

Do not point the central service at the existing Swing database. The central
database must be isolated and initially empty or contain only approved
Flyway central tables.

## 4. Start the central service

H2 smoke mode:

```powershell
cd E:\CYBNEXIS\CYBNEXIS\central-service
C:\Tools\apache-maven-3.9.9\bin\mvn.cmd clean package
java -jar target\cybnexis-central-service-0.1.0-SNAPSHOT.jar `
  --spring.profiles.active=dev `
  --server.port=8080
```

To use local MySQL instead of H2, configure the variables above before startup:

```powershell
java -jar target\cybnexis-central-service-0.1.0-SNAPSHOT.jar `
  --spring.profiles.active=dev `
  --server.port=8080
```

For routine non-migration H2 development, the `dev` profile uses H2 unless
`CYBNEXIS_DATABASE_URL` overrides the datasource. Do not use the example
environment-variable method for the owner-approved MariaDB validation; use
the secure launcher above.

## 5. Verify the central service

```powershell
curl.exe -i http://127.0.0.1:8080/api/v1/health/live
curl.exe -i http://127.0.0.1:8080/api/v1/health/ready
curl.exe -i http://127.0.0.1:8080/api/v1/me
curl.exe -i http://127.0.0.1:8080/api/v1/events
```

Expected:

- Liveness: `200`, status `UP`
- Readiness: `200` in H2 mode or with a valid MySQL datasource
- `/me`, `/events`, incidents, alerts, and other protected routes: `401`
  while OIDC is disabled
- Health endpoints are public

OIDC disabled is fail-closed, not anonymous local access. Do not add a
hardcoded password or authentication bypass.

## 6. Local authentication configuration

The desktop Central sign-in action uses a public OIDC client with Authorization
Code + PKCE S256 and a dynamic loopback callback. The checked-in desktop
configuration leaves both Central API access and desktop OIDC disabled; the
sign-in action remains unavailable until approved runtime settings are
provided. Do not put client secrets, passwords, or tokens in this file or in
the repository. Configure the desktop using these environment-variable names:

```powershell
$env:CYBNEXIS_CENTRAL_ENABLED="true"
$env:CYBNEXIS_CENTRAL_API_URL="https://<approved-central-api>"
$env:CYBNEXIS_OIDC_DESKTOP_ENABLED="true"
$env:CYBNEXIS_OIDC_ISSUER="https://<approved-issuer>"
$env:CYBNEXIS_OIDC_AUTHORIZATION_ENDPOINT="https://<approved-issuer>/<authorization-endpoint>"
$env:CYBNEXIS_OIDC_TOKEN_ENDPOINT="https://<approved-issuer>/<token-endpoint>"
$env:CYBNEXIS_OIDC_JWK_SET_URI="https://<approved-issuer>/<jwks-endpoint>"
$env:CYBNEXIS_OIDC_CLIENT_ID="<public-desktop-client-id>"
$env:CYBNEXIS_OIDC_AUDIENCE="<central-api-audience>"
```

Optional desktop settings are `CYBNEXIS_OIDC_REVOCATION_ENDPOINT`,
`CYBNEXIS_OIDC_SCOPES`, `CYBNEXIS_OIDC_ROLE_CLAIM`, and
`CYBNEXIS_OIDC_CALLBACK_TIMEOUT_MS`. The authorization, token, JWK, revocation,
and issuer URLs must use HTTPS. Discovery metadata must exactly match the
configured issuer and endpoints. The desktop validates state, nonce, PKCE,
issuer, audience, expiry, and the ID-token signature before it verifies
`/api/v1/me`; central records are only loaded after that check. No real
identity provider or desktop provider-backed readback is configured or
qualified in this workspace.

## 7. Start the existing Swing desktop application

Build manually with JDK 21:

```powershell
cd E:\CYBNEXIS\CYBNEXIS
New-Item -ItemType Directory build\classes,build\test-classes,dist,evidence,reports -Force
$sources = Get-ChildItem src -Recurse -Filter *.java | ForEach-Object FullName
$classpath = (Get-ChildItem lib -Filter *.jar | ForEach-Object FullName) -join ';'
& 'C:\Program Files\Java\jdk-21.0.12\bin\javac.exe' `
  -encoding UTF-8 -source 17 -target 17 -cp $classpath `
  -d build\classes $sources
Copy-Item src\config.properties build\classes\config.properties
New-Item -ItemType Directory build\classes\sql -Force
Copy-Item sql\schema.sql build\classes\sql\schema.sql
& 'C:\Program Files\Java\jdk-21.0.12\bin\jar.exe' cfe `
  dist\CYBNEXIS.jar com.cybnexis.AppLauncher -C build\classes .
java -jar dist\CYBNEXIS.jar
```

Existing Ant commands remain:

```powershell
ant run
ant test
ant jar
```

In CENTRAL mode the Swing desktop uses the central REST API; it does not
connect directly to the Central database. Its legacy JDBC components are not
used by the central-only launcher. Never copy Central database credentials
into desktop configuration.

## 8. IPFIX collector local configuration

The IPFIX collector is disabled by default. A loopback smoke deployment may
use an isolated UDP exporter fixture and the local central service.

Example PowerShell variables:

```powershell
$env:CYBNEXIS_IPFIX_ENABLED="false"
$env:CYBNEXIS_IPFIX_BIND_ADDRESS="127.0.0.1"
$env:CYBNEXIS_IPFIX_PORT="4739"
$env:CYBNEXIS_IPFIX_EXPORTER_ALLOWLIST="127.0.0.1/32"
$env:CYBNEXIS_IPFIX_MAX_DATAGRAM_SIZE="65535"
$env:CYBNEXIS_IPFIX_QUEUE_CAPACITY="10000"
$env:CYBNEXIS_IPFIX_WORKERS="4"
$env:CYBNEXIS_COLLECTOR_ID="local-ipfix-collector"
$env:CYBNEXIS_DEPLOYMENT_ID="local-dev"
$env:CYBNEXIS_CENTRAL_BASE_URL="http://127.0.0.1:8080"
```

Loopback HTTP delivery is permitted only for local development. Production
HTTPS delivery requires a PKCS12 collector key store and central trust store:

```text
CYBNEXIS_COLLECTOR_TLS_KEYSTORE
CYBNEXIS_COLLECTOR_TLS_KEYSTORE_PASSWORD
CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE
CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE_PASSWORD
```

Build and run:

```powershell
cd E:\CYBNEXIS\CYBNEXIS\ipfix-collector
C:\Tools\apache-maven-3.9.9\bin\mvn.cmd clean package
java -jar target\cybnexis-ipfix-collector-0.1.0-SNAPSHOT.jar
```

Do not enable the collector with a real exporter until the central TLS,
collector certificate, deployment identity and allowlist are explicitly
configured.

### Isolated central mTLS test profile

The central service's TLS settings in `application-prod.yml` apply only when
the `prod` profile is active. Profile-specific configuration is loaded after
`application.yml`; environment variables and command-line properties override
both. `spring.config.location` replaces the default config locations, while
`spring.config.additional-location` adds locations. Supplying TLS environment
variables alone does not activate TLS if the active profile does not define
`server.ssl`.

Use the isolated `mtls-test` profile for local validation. It binds only to
loopback, uses an H2 database, requires mutual TLS (`client-auth: need`), and
has no default keystore paths or passwords. It fails startup if any
certificate, deployment identity or collector identity setting is absent:

```powershell
$env:SPRING_PROFILES_ACTIVE="mtls-test"
$env:CYBNEXIS_TEST_H2_FILE="<path-to-temporary-h2-database>"
$env:CYBNEXIS_TEST_TLS_KEYSTORE="<path-to-dedicated-central-test.p12>"
$env:CYBNEXIS_TEST_TLS_TRUSTSTORE="<path-to-dedicated-client-ca-trust.p12>"
$env:CYBNEXIS_TEST_DEPLOYMENT_ID="local-ipfix-test"
$env:CYBNEXIS_TEST_COLLECTOR_ID="local-ipfix-test-collector"

function Set-ProcessSecretFromPrompt($Name, $Prompt) {
    $secureValue = Read-Host $Prompt -AsSecureString
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureValue)
    try {
        [Environment]::SetEnvironmentVariable(
            $Name,
            [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer),
            "Process")
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
}
Set-ProcessSecretFromPrompt "CYBNEXIS_TEST_TLS_KEYSTORE_PASSWORD" "Test server keystore password"
Set-ProcessSecretFromPrompt "CYBNEXIS_TEST_TLS_TRUSTSTORE_PASSWORD" "Test client-CA truststore password"
```

The profile keeps test persistence isolated from MariaDB.

Use only dedicated, short-lived test certificates in a directory outside the
repository. Do not reuse production certificates or commit private keys. The
test profile does not configure or migrate MariaDB.

The collector must independently trust the test central CA and present its
test client certificate. Use `https://localhost:18443` only when the server
certificate has a matching DNS SAN; normal certificate and hostname
verification remain enabled.

## 8. Stop both applications

- Press `Ctrl+C` in the central-service PowerShell session.
- Close the Swing window or press `Ctrl+C` if launched from a console.

## 9. Reset development test data safely

For H2, restart the process or use a separate H2 database name. H2 in-memory
data disappears when the JVM stops.

For MySQL, create and use only the isolated `cybnexis_local` database. Never
reset the legacy Swing database or an existing user database.

Before reset, stop the service and run approved DBA-reviewed SQL only. Do not
run Flyway `clean`, `repair`, or automatic baseline.

## 10. Troubleshooting

| Symptom | Likely cause | Action |
|---|---|---|
| MySQL connection refused | Server stopped or no listener on 3306 | Start an isolated local MySQL instance |
| Flyway unknown schema refused | Existing populated schema lacks central history | Verify database ownership; do not baseline or clean |
| Deployment mismatch | Configured deployment ID differs from V1 row | Correct configuration or provision a separate database |
| OIDC `/me` returns 401 | OIDC disabled or token invalid | Enable verified provider settings or provide a valid test JWT |
| Desktop database initialization fails | Legacy database unavailable or credentials wrong | Configure the isolated desktop test database |
| Docker/MySQL tests skipped | Docker engine unavailable to Testcontainers | Start Docker engine or run against a live MySQL instance |
| Port already used | Another service occupies the port | Set `CYBNEXIS_SERVICE_PORT` or `--server.port` |

## Current limitations

- No real desktop-to-central HTTP adapter is implemented.
- OIDC remains optional; no real provider or desktop PKCE client is integrated.
- IPFIX has a controlled UDP collector; NetFlow v9/Syslog listeners, packet
  capture, and firewall actions are not implemented.
- MariaDB V1-V4 migration/schema, controlled IPFIX insertion, and duplicate
  handling passed on the local `cybnexis_local` database. The first failed
  insertion left a documented orphan row (`QUEUED`, without a processing
  row); no cleanup was performed. Authorized API readback remains unvalidated.
- Docker/Testcontainers MySQL 8.4.4 is separate from live MariaDB verification and remains unavailable in this environment.
- H2 verification is not proof of MySQL compatibility.
