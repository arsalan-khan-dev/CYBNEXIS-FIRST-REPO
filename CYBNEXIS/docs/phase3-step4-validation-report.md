# Phase 3 Step 4: Central Incident Integration Validation

**Status:** Implemented as an opt-in adapter foundation. Central mode is not
automatically enabled and no real authenticated incident access is claimed.

## Implemented

Added `CentralIncidentService` with:

- Keyset incident pagination.
- Incident status filtering.
- Incident detail retrieval.
- Incident creation.
- Incident status updates.
- Incident-alert linking request support.
- Bearer access-token supplier support.
- Central DTO-to-legacy presentation mapping.
- Central-safe error propagation.

Updated `IncidentsPanel` with a central-service optional constructor and
central branches for list/detail/create/status operations. The default
constructor and runtime default remain legacy JDBC.

Updated `MainFrame` to construct a central incident service only when both
central API mode and OIDC desktop mode are configured. `OidcSession` is
memory-only and currently receives no real provider login.

No incident or OIDC UI is enabled automatically.

## Authentication boundary

With no real provider and no access token:

- `/api/v1/incidents` returns HTTP 401.
- `/api/v1/incidents/{id}` returns HTTP 401.
- Incident mutations are denied unless a validated central bearer identity
  has the required permissions.
- The service does not bypass, fake or hardcode authentication.

The isolated HTTP tests used a test-only bearer string and a loopback mock
server. This proves request construction and error handling, not real OIDC or
authenticated central incident access.

## Tests

Desktop compile/test suite passed:

- DSA: 90,067 assertions.
- Detection logic: 38 assertions.
- Detection engine: 20 assertions.
- Password hashes: 8 assertions.
- User service: 14 assertions.
- Incident service: 19 assertions.
- Forensics: 10 assertions.
- Central API client foundation: passed.
- OIDC/PKCE foundation: passed.
- Central DTO adapter: passed.
- Central incident service: passed.
- Repository integration test: skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.

Central incident tests covered:

- List/query/pagination.
- Incident detail.
- Create request JSON.
- Status-update request JSON.
- HTTP 401.
- HTTP 403.
- HTTP 404.
- Malformed JSON.
- Connection failure.
- Opaque investigator subject and no fabricated legacy integer ID.

## Build

- Desktop source and tests compiled with Java 17 source/target compatibility.
- Desktop JAR packaged successfully.
- JAR size: 362,538 bytes.
- JAR contains central incident service, incident panel integration and
  central mode selection hooks.
- Apache Ant was unavailable on `PATH`.
- No central Maven build was rerun because no central-service source changed.

## Files created

- `src/com/cybnexis/integration/incident/CentralIncidentPage.java`
- `src/com/cybnexis/integration/incident/CentralIncidentService.java`
- `test/com/cybnexis/integration/incident/CentralIncidentServiceTest.java`

## Files modified

- `src/com/cybnexis/integration/CentralApiClient.java`
- `src/com/cybnexis/ui/panels/IncidentsPanel.java`
- `src/com/cybnexis/ui/MainFrame.java`
- `test/com/cybnexis/TestSuite.java`
- `docs/phase3-implementation-roadmap.md`

No central database, migration, legacy incident service/repository, alert
screen or unrelated desktop architecture was changed.

## Remaining limitations

- Real OIDC is not configured.
- No Swing OIDC login button or provider callback UI flow is connected.
- Authenticated incident access was not tested against a real identity
  provider.
- Central incident create/list/status operations can be selected only after
  both central and OIDC configuration are enabled and an access-token session
  is available.
- The screen does not implement a dedicated loading/empty indicator for every
  central state; network operations execute outside EDT and errors are shown
  through mapped dialogs.
- Alert integration was not started.
