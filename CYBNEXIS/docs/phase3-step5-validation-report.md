# Phase 3 Step 5: Central Alert Integration Validation

**Status:** Implemented as an opt-in adapter foundation. Central mode is not
automatically enabled and no real authenticated alert access is claimed.

## Backend operations confirmed

The central alert controller supports:

- `GET /api/v1/alerts`
- `GET /api/v1/alerts/{id}`
- `PATCH /api/v1/alerts/{id}/status`
- Keyset pagination with `status`, `before`, and `limit`.

Alert-to-incident linking is supported by the central incident controller:

- `POST /api/v1/incidents/{incidentId}/alerts`

The central alert service permits:

- `NEW -> ACKNOWLEDGED`
- `NEW -> CLOSED`
- `ACKNOWLEDGED -> CLOSED`
- `LINKED -> CLOSED`
- No transition from `CLOSED`

## Implemented desktop layer

Added:

- `CentralAlertPage`
- `CentralAlertService`
- Alert list, detail, status update and incident-link request support.
- Bearer access-token supplier integration.
- Central DTO-to-existing-`Alert` mapping.
- Central-keyset paging.
- Safe 401/403/404/malformed/network error mapping.

Updated:

- `AlertsPanel` with central branches behind an optional central service.
- `MainFrame` constructs central alert and incident services only when both
  central API and OIDC desktop configuration are enabled.
- Legacy alert service and heap behavior remain the runtime default.

No central identity is converted into the legacy `assignedTo` integer field;
the mapped legacy alert leaves it unset.

## Authentication boundary

No real OIDC provider or desktop login is configured. The live central service
returned 401 for:

- `GET /api/v1/alerts`
- `GET /api/v1/alerts/1`

The unit tests used a test-only bearer string with a loopback mock server.
This validates request construction and error handling, not real authenticated
central alert access.

## Tests

Desktop full suite passed:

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
- Central alert service: passed.
- Repository integration test: skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.

Alert tests covered:

- List and keyset pagination.
- Detail retrieval.
- Acknowledge status request/response.
- Alert-to-incident linking request.
- HTTP 401.
- HTTP 403.
- HTTP 404.
- Malformed JSON.
- Network/connection failure.
- Legacy assigned-ID separation.

## Build

- Desktop source and tests compiled with Java 17 source/target compatibility.
- Desktop JAR packaged successfully.
- JAR size: 367,355 bytes.
- JAR contains the central alert package and panel integration.
- Apache Ant was unavailable on `PATH`.
- No central Maven build was rerun because no central-source file changed.

## Files created

- `src/com/cybnexis/integration/alert/CentralAlertPage.java`
- `src/com/cybnexis/integration/alert/CentralAlertService.java`
- `test/com/cybnexis/integration/alert/CentralAlertServiceTest.java`

## Files modified

- `src/com/cybnexis/ui/panels/AlertsPanel.java`
- `src/com/cybnexis/ui/MainFrame.java`
- `test/com/cybnexis/TestSuite.java`
- `docs/phase3-implementation-roadmap.md`

No central migration, legacy alert repository/service, database data,
simulation engine or unrelated UI screen was changed.

## Unsupported/remaining

The central backend does not expose alert creation or direct delete operations.
It supports status mutation and incident linking only through the incident
controller.

Remaining risks:

- Real OIDC provider and desktop login are not configured.
- Authenticated alert access and permission matrices are not end-to-end
  validated.
- Central mode remains opt-in and disabled.
- Central and legacy alert records are not synchronized; dual-write is not
  implemented.
- No real authenticated desktop UI alert workflow was exercised.
