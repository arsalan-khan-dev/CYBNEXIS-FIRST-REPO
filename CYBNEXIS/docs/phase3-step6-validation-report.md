# Phase 3 Step 6: Central Audit and Event Views

**Status:** Implemented as opt-in read-only desktop adapters. Central mode is
disabled and no real authenticated provider data was retrieved.

## Backend endpoints confirmed

Events:

- `GET /api/v1/events`
- `GET /api/v1/events/{id}`

Event list/detail operations require `EVENT_READ`. Event filtering is not
provided by the central controller; only keyset `before` and `limit`
parameters are available.

Audit:

- `GET /api/v1/audit-events`

Audit listing requires `AUDIT_READ` and supports keyset `before` and `limit`
parameters. No audit mutation or deletion endpoint exists.

## Implemented desktop services

- `CentralEventService`
- `CentralEventPage`
- `CentralAuditService`
- `CentralAuditPage`

The event service provides list/detail operations and keyset pagination.
The audit service provides read-only keyset pagination. Neither service adds
out-of-contract filters or mutation operations.

## UI integration

`NetworkMonitorPanel` accepts an optional `CentralEventService`. Central mode
uses bounded keyset pages and labels:

- `CENTRAL SIMULATION`
- `CENTRAL REAL`
- `CENTRAL UNKNOWN`

Unknown provenance is never displayed as real or simulation.

`AdminPanel` accepts an optional `CentralAuditService` for the audit tab.
Central audit records preserve actor subject/name, action, target, timestamp,
detail and opaque identity. The audit table remains read-only.

Legacy `NetworkMonitorPanel`, detection engine and `AdminPanel` audit behavior
remain default and unchanged.

## Authentication boundary

No real provider or bearer token is configured.

Live unauthenticated checks returned HTTP 401:

- `/api/v1/events`
- `/api/v1/events/1`
- `/api/v1/audit-events`

Mock loopback tests used a test bearer string for request construction and
response/error mapping only. They do not validate real OIDC or authenticated
access.

## Tests

Desktop full suite passed:

- DSA: 90,067 assertions.
- Detection logic: 38.
- Detection engine: 20.
- Password hashes: 8.
- User service: 14.
- Incident: 19.
- Forensics: 10.
- Central API client foundation: passed.
- OIDC/PKCE foundation: passed.
- Central DTO adapters: passed.
- Central incident service: passed.
- Central alert service: passed.
- Central event/audit service: passed.
- Repository integration test: skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.

Event/audit tests covered:

- Event/audit keyset pagination.
- Event detail retrieval.
- Simulation/real/unknown provenance.
- Opaque audit actor mapping.
- Missing/unknown fields.
- 401, 403 and 404.
- Malformed JSON.
- Network/connection failure.
- EDT-safe existing `SwingWorker` patterns.

## Build

- Desktop source/tests compiled with Java 17 source/target compatibility.
- Desktop JAR packaged successfully.
- JAR size: 375,293 bytes.
- JAR includes event/audit integration and UI classes.
- Apache Ant unavailable on `PATH`; manual JDK build used.
- No central Maven build rerun because central source/migrations changed in no
  way.

## Files created

- `src/com/cybnexis/integration/event/CentralEventPage.java`
- `src/com/cybnexis/integration/event/CentralEventService.java`
- `src/com/cybnexis/integration/audit/CentralAuditPage.java`
- `src/com/cybnexis/integration/audit/CentralAuditService.java`
- `test/com/cybnexis/integration/eventaudit/CentralEventAuditServiceTest.java`

## Files modified

- `src/com/cybnexis/ui/panels/NetworkMonitorPanel.java`
- `src/com/cybnexis/ui/panels/AdminPanel.java`
- `src/com/cybnexis/ui/MainFrame.java`
- `test/com/cybnexis/TestSuite.java`
- `docs/phase3-implementation-roadmap.md`

No database, central migration, legacy repository, protocol collector,
detection rule, ML, audit mutation or unrelated screen was changed.

## Remaining limitations

- Real OIDC provider and desktop login are not configured.
- Authenticated event/audit access remains provider-dependent.
- Central event filter support is limited to backend pagination only.
- Central/legacy event and audit data are not synchronized or automatically
  merged.
- Central event/audit mode remains disabled.
- No real IPFIX, NetFlow, Syslog or packet collection was implemented.
