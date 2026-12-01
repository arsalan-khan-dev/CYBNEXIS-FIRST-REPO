# Phase 3 Step 3: DTO and Legacy-to-Central Adapter Validation

**Status:** Implemented and desktop-tested. No incident, alert or event screen
integration and no central mode switch were added.

## Implemented

Typed central response DTOs:

- `CentralIncidentDto`
- `CentralAlertDto`
- `CentralEventDto`
- `CentralAuditDto`
- `CentralPageDto<T>`
- `CentralSubjectIdentity`
- `CentralProvenance`

Mapping/adaptation components:

- `CentralDomainAdapter`
- `CentralNetworkEvent`
- `DesktopApiError`
- `DesktopApiErrorMapper`

The adapter maps central JSON to existing desktop domain models for incidents,
alerts, network events and audit records while remaining independent of Swing.

## Identity and compatibility decisions

- Central investigator subjects are retained in `CentralSubjectIdentity`;
  no legacy integer ID is fabricated.
- Legacy `Incident.investigatorId` remains null for central mappings.
- Legacy `Alert.assignedTo` remains null.
- Legacy `AuditLog.userId` remains null.
- Central audit actor names are preferred; opaque subjects are retained only
  until server identity mapping is approved.

## Provenance handling

Central event provenance is explicit:

- `SIMULATION`
- `REAL`
- `UNKNOWN`

Unknown provenance is not silently treated as real or simulation. It remains
marked `UNKNOWN` and the legacy network-event view has no automatic false
real assumption.

## Timestamp and enum handling

- ISO-8601 timestamps convert to UTC `LocalDateTime`.
- Native `LocalDateTime` strings are accepted as a fallback.
- Invalid timestamps return null.
- Unknown severities use safe legacy defaults:
  incident `MEDIUM`, alert `LOW`.
- Unknown incident status falls back to `OPEN`.
- Unknown alert status falls back to `NEW`.
- Unknown protocol falls back to `OTHER`.
- Invalid IDs are rejected.
- Malformed page items are skipped.

## Error mapping

Central API exceptions map to desktop-safe `DesktopApiError` values. Network
and timeout failures are marked retryable; 401, 403, 409 and malformed JSON
errors are not retried automatically.

## Tests

Desktop full suite passed:

- DSA: 90,067 assertions.
- Detection logic: 38 assertions.
- Detection engine: 20 assertions.
- Password hashes: 8 assertions.
- User service: 14 assertions.
- Incident: 19 assertions.
- Forensics: 10 assertions.
- Central API client foundation: passed.
- OIDC/PKCE foundation: passed.
- Central DTO adapter: passed.
- Repository integration test: skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.

Adapter tests covered DTO parsing, domain mapping, unknown/null fields,
invalid IDs, UTC timestamp conversion, pagination, provenance, audit opaque
identity, error mapping and legacy model compatibility.

## Build

- Desktop source and tests compiled with Java 17 source/target compatibility.
- Executable JAR packaged successfully.
- JAR size: 355,065 bytes.
- JAR contains the DTO and adapter packages.
- Apache Ant was unavailable on `PATH`.
- No central Maven build was needed because central source/migrations changed
  in no way.

## Remaining limitations

- Central DTO classes do not yet invoke any HTTP endpoint.
- No central incident or alert screen integration exists.
- No central event/audit screen integration exists.
- Central opaque identity mapping is unresolved and intentionally not
  converted to legacy integer IDs.
- Real OIDC remains unconfigured.
- Central mode remains disabled.
