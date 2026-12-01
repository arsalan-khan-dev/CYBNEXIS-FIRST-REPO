# Phase 3 Step 1: Desktop API Client Foundation Validation

**Status:** Implemented and desktop-tested. Central business API integration,
OIDC and desktop authentication remain outside this step.

## Implementation summary

Added a dependency-free desktop central API foundation using JDK
`java.net.http.HttpClient`:

- Configurable central URL and opt-in mode.
- Configurable connection, request/read, and response-size limits.
- GET, POST, PUT, PATCH and DELETE support.
- Centralized status and network exception mapping.
- Correlation-ID generation.
- Dependency-free JSON object parsing for foundation/error responses.
- Sensitive-header redaction helper.
- `SwingWorker` execution with success/failure callbacks that run through
  `SwingWorker.done` on the EDT.
- Legacy JDBC and all desktop screens remain unchanged.

Central mode defaults to disabled in `src/config.properties`.

## Files created

- `src/com/cybnexis/integration/CentralApiProperties.java`
- `src/com/cybnexis/integration/CentralApiClient.java`
- `src/com/cybnexis/integration/CentralApiException.java`
- `src/com/cybnexis/integration/CentralApiResponse.java`
- `src/com/cybnexis/integration/ApiErrorDecoder.java`
- `src/com/cybnexis/integration/SensitiveDataRedactor.java`
- `src/com/cybnexis/integration/CentralSwingTask.java`
- `src/com/cybnexis/integration/json/JsonObject.java`
- `src/com/cybnexis/integration/json/JsonParser.java`
- `test/com/cybnexis/integration/CentralApiClientTest.java`

## Files modified

- `src/config.properties`
- `test/com/cybnexis/TestSuite.java`
- `docs/phase3-implementation-roadmap.md`

No central-service source, migration, desktop screen, database or legacy JDBC
code was changed.

## Configuration

The client reads:

- `CYBNEXIS_CENTRAL_ENABLED`
- `CYBNEXIS_CENTRAL_API_URL`
- `CYBNEXIS_CENTRAL_CONNECT_TIMEOUT_MS`
- `CYBNEXIS_CENTRAL_REQUEST_TIMEOUT_MS`
- `CYBNEXIS_CENTRAL_READ_TIMEOUT_MS`
- `CYBNEXIS_CENTRAL_MAX_RESPONSE_BYTES`

Class-path defaults are in `src/config.properties`. Central mode is disabled
by default and no token or database credential is embedded.

Remote base URLs require HTTPS. Loopback `http://127.0.0.1` and
`http://localhost` are accepted for local development.

## Tests executed

Desktop manual compile/test command passed:

- DSA: 90,067 assertions.
- Detection logic: 38 assertions.
- Detection engine: 20 assertions.
- Password hashes: 8 assertions.
- User service: 14 assertions.
- Incident service: 19 assertions.
- Forensics: 10 assertions.
- Central API client foundation: passed.
- Repository integration test: skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.

Central API client tests covered:

- Default-disabled configuration.
- Base URL validation.
- Successful JSON parsing and correlation header.
- 403 status decoding.
- Malformed JSON.
- Connection refusal.
- Request timeout.
- Authorization/cookie header redaction.
- EDT callback execution.

## Build validation

- Desktop source and tests compiled with JDK 21 using Java 17 source/target.
- Executable JAR packaged successfully at
  `dist/CYBNEXIS.jar`.
- JAR contents included the central integration package and
  `config.properties`.
- Apache Ant was not available on `PATH`; the manual JDK build was used.
- Central Maven tests were not rerun because no central-service files changed.

## Live central service check

The existing central service remained running on port 8080.

- `/api/v1/health/live`: HTTP 200.
- `/api/v1/health/ready`: HTTP 200 with database `UP`.

The direct desktop client test did not send business requests or activate
central mode.

## Security considerations

- TLS verification is not disabled.
- Remote HTTP is rejected.
- Authorization, proxy authorization, cookies and API-key headers are redacted
  by the redaction helper.
- The client does not log bodies, credentials or tokens.
- 401/403 responses do not trigger authentication behavior.
- No automatic retry or mutation retry is implemented.
- No bearer-token storage is implemented.
- Central database credentials remain outside the desktop.

## Remaining limitations

- No UI panel uses the client yet.
- No central incident, alert, audit or event integration.
- No OIDC, PKCE, token lifecycle or desktop login migration.
- JSON support is intentionally limited to foundation/error and object
  parsing; future business DTOs may use a maintained JSON library.
- No central API connection is enabled by default.
- No live desktop HTTP client call from a Swing panel was exercised.
