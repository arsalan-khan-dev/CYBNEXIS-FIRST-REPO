# CYBNEXIS Batch 31 Local Development Environment Report

**Assessment date:** 2026-12-05  
**Environment:** Windows university PC, local development only  
**Overall result:** Partial setup; end-to-end qualification is blocked by database credentials and desktop configuration.

## Status summary

| Area | Status | Evidence |
|---|---|---|
| LOCAL ENVIRONMENT SETUP | PARTIAL | Java/Maven/Ant verified; Keycloak and central service run on loopback. MySQL runs as a temporary process, not a Windows service. |
| OIDC AUTHENTICATION | PARTIAL | Keycloak discovery/JWKS and a browser Authorization Code + PKCE S256 login to `account-console` worked. The Swing desktop callback was not exercised. |
| MYSQL INTEGRATION | BLOCKED | MySQL 8.4.9 is installed and listening on loopback, but the existing `cybnexis_local` account requires a password that was not provided. No database or credentials were reset. |
| CENTRAL API AUTHORIZATION | PARTIAL | OIDC-enabled service started against development H2; health returned 200 and anonymous event read returned 401. Authenticated read/write and 403 cases were not run against this service. |
| DESKTOP AUTHENTICATED READBACK | BLOCKED | Swing builds, but the current desktop configuration has central and OIDC disabled. No Swing OIDC callback or event display was verified. |
| COLLECTOR BUILD/TESTS | PASS | Collector test suite: 99 tests, 0 failures, 0 errors, 0 skipped; packaging succeeded. |
| PRODUCTION READINESS | NOT QUALIFIED | This is a local development setup; MySQL, TLS, desktop, API authorization, and end-to-end acceptance remain incomplete. |

## 1. Pre-flight and repository state

- The repository is on `main` tracking `origin/main`.
- Git status showed numerous pre-existing modified and untracked application, test, documentation, and script files. They were not reverted or overwritten. Git reported a pre-existing change to `CYBNEXIS/src/config.properties`; its current functional values are disabled for central API and desktop OIDC.
- No Batch 29 or Batch 30 report files were found in the repository during the search.
- The desktop config currently says `backend.mode=CENTRAL`, `central.enabled=false`, has an empty `central.base-url`, and has `oidc.desktop.enabled=false` with blank issuer/endpoints/client/audience. This contradicts the CENTRAL-only and authenticated-desktop workflow. The owner directed that these current settings be preserved, so they remain unchanged.
- No firewall rules were modified.

## 2. Java and build tools

| Tool | Verified version | Executable |
|---|---|---|
| Desktop/collector JDK | Eclipse Temurin `17.0.21.1` | `C:\Tools\jdk-17.0.21\bin\java.exe` |
| Central-service JDK | Eclipse Temurin `21.0.13.1` LTS | `C:\Tools\jdk-21.0.13\bin\java.exe` |
| Maven | `3.9.16` | `C:\Tools\apache-maven-3.9.16\bin\mvn.cmd` |
| Ant | `1.10.18` | `C:\Tools\apache-ant-1.10.18\lib\ant-launcher.jar` |

The default `java` command resolved to Oracle JRE 8 (`C:\Program Files (x86)\Common Files\Oracle\Java\javapath\java.exe`). Builds and tests were run using explicit JDK paths. The verified Maven central-service and collector runs used JDK 21; desktop Ant compile/package/tests used JDK 17.

## 3. Local OIDC provider and certificate

- **Provider:** Keycloak `26.8.2`, already installed at `C:\Tools\keycloak-26.8.2`; selected instead of introducing Docker or WSL.
- **Realm:** `cybnexis`.
- **Issuer:** `https://127.0.0.1:8443/realms/cybnexis`.
- **Discovery:** HTTP 200; advertised Authorization Code and PKCE `S256`.
- **JWKS:** reachable; includes an RSA signing key with `alg=RS256` and `use=sig`.
- **Desktop client configuration in the local realm import:** public client `cybnexis-desktop`, Authorization Code enabled, direct access grants disabled, PKCE S256 required, audience mapper for `cybnexis-central-service`, and a `groups` claim mapper. Loopback redirect patterns permit the desktop's dynamic callback port/path.
- **Local roles:** the realm contains `EVENT_READ`, `EVENT_WRITE`, `DETECTION_READ`, `AUDIT_READ`, plus the application's `SECURITY_ANALYST`, `READ_ONLY_AUDITOR`, and `UNAUTHORIZED_GROUP` groups. The running service's source maps the `groups` claim to `CentralRole` enum values and expands those roles to permissions; it does not interpret arbitrary permission-name groups as roles. Test users were assigned application roles accordingly.
- **Test identities:** local writer, reader, no-read, and no-write users were provisioned with isolated test passwords outside the repository. The writer successfully signed in to Keycloak's **account-console** in a browser. This was an actual browser Authorization Code + PKCE S256 flow, but its `client_id` was `account-console`; it does not establish that the Swing desktop client or callback works.
- **Certificate:** a local development CA and SAN certificate for `localhost` and `127.0.0.1` were created outside the repository. The CA was added to the current user's trusted root store and a Java PKCS12 truststore. The browser accepted the HTTPS login and completed the account-console flow.
- **Listener binding:** Keycloak HTTP 8080, HTTPS 8443, and management HTTPS 9000 were verified as bound to `127.0.0.1`. The HTTP listener exists only on loopback; the configured OIDC discovery endpoints are HTTPS.
- Keycloak is running in its development profile, not as a persistent Windows service. The realm uses local development storage. No university credentials or private keys were written to the repository.

## 4. MySQL 8.4.9

- Installed server binary: `C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqld.exe`.
- Existing data directory: `C:\ProgramData\MySQL\MySQL Server 8.4\Data`.
- `my.ini` specifies `bind-address=127.0.0.1`. The server was started with the existing data directory and loopback binding; the observed MySQL TCP listener was `127.0.0.1:3306`.
- No MySQL Windows service was registered. The server was started as a foreground console process, so it is not a persistent service and will stop with that process.
- The existing `cybnexis_local` login without a password was rejected with MySQL error 1045. No password was supplied after it was requested. The root login without a password was also rejected.
- As a result, this run could not confirm the database/schema, matched account, grants, connection permissions, or Flyway V1-V4 history on MySQL. It did not create, drop, migrate, or modify any MySQL schema or data.
- The H2 migration results below are not evidence of MySQL integration.

**Required next action:** provide the existing application-account password through a secure local prompt or approved secret store. Do not reset the account or database merely to make this qualification pass. For a persistent Windows service, an administrator must first review the existing MySQL configuration and then perform the approved service-registration/start action; no service was installed here.

## 5. Central service

- Central service was built with JDK 21 and Maven 3.9.16.
- Started with the `dev` profile, `local-dev` deployment identity, OIDC enabled, issuer/JWK URI set to the local Keycloak HTTPS endpoints, audience `cybnexis-central-service`, and role claim `groups`.
- The current process uses the profile's default in-memory H2 database, not MySQL. Flyway validated and applied V1, V2, V3, and V4 to that H2 schema.
- The service was bound to `127.0.0.1:8081`.
- Verified responses: `/api/v1/health/live` HTTP 200; `/api/v1/health/ready` HTTP 200 with database UP; unauthenticated `GET /api/v1/events` HTTP 401 with `WWW-Authenticate: Bearer`.
- A protected request with a valid CYBNEXIS bearer token, a user lacking `EVENT_READ` (expected 403), and an authenticated event write/read were not run against the live service.
- The `dev` profile is not a production TLS configuration. Its local HTTP listener is loopback-only.

## 6. Desktop configuration and build

- Ant compiled 125 production source files with JDK 17; `ant clean jar` completed successfully.
- Desktop test sources compiled successfully: 20 test source files.
- The targeted `com.cybnexis.integration.auth.OidcStep2Test` passed all 15 cases.
- The full Ant `test` run stopped on `CentralApiClientTest.testSwingWorkerCallbackRunsOnEdt`: `SwingWorker callback did not finish`. The suite did not print an aggregate count, so a total is unavailable. No claim is made that the full desktop suite passed.
- Current `config.properties` remains CENTRAL/OIDC disabled, with no central URL or OIDC issuer/client endpoints. No desktop database connection was added.
- The Swing window was not available for a genuine sign-in/readback, and the existing desktop config conflict was not overwritten. Consequently the required desktop authenticated event display was not verified.

## 7. API, event, and security acceptance

| Requirement | Result |
|---|---|
| Discovery and JWKS | PASS; discovery HTTP 200 and RS256 signing key observed |
| Browser Authorization Code + PKCE S256 | PARTIAL; succeeded for Keycloak account-console, not the Swing client |
| Token issuer/audience/signature/expiry/groups inspection | NOT RUN for a desktop access token |
| Anonymous protected event read | PASS; HTTP 401 |
| Authenticated user without read permission | NOT RUN; expected HTTP 403 remains unverified |
| Authorized event write/read | NOT RUN |
| MySQL persistence, processing, audit rows | NOT RUN |
| Invalid, expired, wrong-audience, wrong-signature token rejection | NOT run against the live provider/service; central OIDC unit tests passed |
| User without write permission | NOT RUN against the live API |
| REAL provenance rejection | Not exercised live; no REAL telemetry was generated |
| Exact simulation test event and cleanup | NOT performed; no event was inserted, so there is no Batch 31 event to clean up |

No token or credential was printed or committed. No real telemetry was manufactured.

## 8. Regression tests and builds

| Component | Command/result | Exact outcome |
|---|---|---|
| Central service | Maven `test` with JDK 21 | **132 tests; 0 failures; 0 errors; 7 skipped.** Skips: six opt-in database integration tests and one MariaDB atomicity test. |
| Desktop | Ant `clean jar` with JDK 17 | Build passed; 125 production sources compiled. |
| Desktop tests | Ant `test-compile` with JDK 17 | Build passed; 20 test sources compiled. |
| Desktop targeted OIDC | `OidcStep2Test` | **15 cases passed.** |
| Desktop configured full suite | Ant `test` | Failed at the SwingWorker callback timeout noted above; no aggregate total was emitted. |
| Collectors | Maven `test` with JDK 21 | **99 tests; 0 failures; 0 errors; 0 skipped.** Includes IPFIX, NetFlow v9, Syslog and host-observer tests. |
| Collectors packaging | Maven `package -DskipTests` | Build passed; tests were skipped for this packaging invocation (the separate test invocation above passed). |
| Central packaging | Maven `package -DskipTests` | Build passed; tests were skipped for this packaging invocation (the separate Maven test invocation above passed). |
| MySQL integration | No authenticated database credentials | Not run. |

Initial `clean` attempts for central/collector artifacts failed because previously running CYBNEXIS Java processes held JARs open. The identified CYBNEXIS app/collector/service processes were stopped; subsequent non-clean test and packaging runs completed as reported. No unrelated process was stopped.

## 9. Remaining blockers and exact next actions

1. **Desktop configuration remains intentionally disabled.** The owner chose to preserve the current settings. To complete desktop sign-in later, explicitly authorize updating only the local development keys in `CYBNEXIS/src/config.properties` (`central.enabled`, loopback `central.base-url`, and desktop OIDC issuer/endpoints/client/audience), or provide an approved external runtime configuration.
2. **Provide the existing `cybnexis_local` account password securely.** Then verify database identity/schema/grants read-only first and apply/validate migrations only after confirming the existing state and target.
3. **Run the service against MySQL** using the verified account, loopback URL and existing schema; confirm Flyway V1-V4 and ready health.
4. **Run the actual Swing OIDC flow** with the public desktop client and dynamic `/cybnexis/callback`; inspect only the resulting token's required validation/claims without exposing it.
5. **Complete API authorization and event qualification:** 401 anonymous, 403 no-read, 403 no-write, valid authorized write, persistence query, authorized readback, processing/audit evidence, invalid-token rejection, and REAL provenance rejection. Only after preserving evidence, delete exactly the newly created SIMULATION event and its associated test records and verify the counts return to baseline.
6. **Re-run the full desktop regression suite** and report its aggregate counts once the callback test completes reliably.

No firewall change, public listener, MySQL schema reset, REAL telemetry, or production credential was used.
