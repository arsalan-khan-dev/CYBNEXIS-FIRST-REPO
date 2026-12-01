# Phase 3 Step 7 Validation Report

## Scope

Step 7 adds controlled backend-mode selection for the existing Java Swing
desktop application. It does not enable authenticated central mode or begin
Step 8.

## Implementation

- Added validated mode parsing and legacy-safe invalid-mode handling.
- Added router state for LEGACY, CENTRAL unavailable and CENTRAL ready.
- Central startup is gated by central API configuration, OIDC configuration,
  authenticated session state, token expiry and `/api/v1/me` verification.
- Central incident, alert, event and audit panel operations now consult the
  router before selecting central services.
- The status bar displays the active backend state.
- Legacy workflows remain the default and are not changed.

## Files Added

- `src/com/cybnexis/integration/mode/BackendMode.java`
- `src/com/cybnexis/integration/mode/BackendModeConfiguration.java`
- `src/com/cybnexis/integration/mode/BackendModeRouter.java`
- `src/com/cybnexis/integration/mode/BackendModeState.java`
- `test/com/cybnexis/integration/mode/BackendModeTest.java`
- `docs/phase3-step7-validation-report.md`

## Files Modified

- `src/com/cybnexis/ui/MainFrame.java`
- `src/com/cybnexis/ui/panels/IncidentsPanel.java`
- `src/com/cybnexis/ui/panels/AlertsPanel.java`
- `src/com/cybnexis/ui/panels/NetworkMonitorPanel.java`
- `src/com/cybnexis/ui/panels/AdminPanel.java`
- `test/com/cybnexis/TestSuite.java`
- `docs/phase3-implementation-roadmap.md`

## Tests

The full desktop suite passed:

- DSA stability
- Detection logic
- Detection-engine reliability
- Password hashing
- User service
- Incident service
- Forensics stability
- Central API client
- OIDC/PKCE foundation
- Central DTO adapters
- Central incident service
- Central alert service
- Central event/audit services
- Backend mode selection

Repository integration tests remain intentionally skipped unless
`CYBNEXIS_RUN_DB_TESTS` is enabled.

## Build

- Java 17 desktop source compilation passed.
- Java 17 test compilation passed.
- Desktop JAR packaging is performed separately through the JDK `jar` tool
  because Ant was unavailable in the environment.

## Authentication and provider limitations

No real OIDC issuer or provider registration is configured. The application
will not claim central access until configuration, a valid session and
`/api/v1/me` verification succeed. HTTP 401/403 behavior remains tested through
isolated central-service tests rather than provider-backed end-to-end login.

## Remaining risks

- Operator-configured CENTRAL mode requires future real OIDC setup and login UI
  population of `OidcSession`.
- Central startup verification is network-dependent and may leave central mode
  unavailable if the service is unreachable.
- Central and legacy identifiers are intentionally kept separate.
- Provider claims, role mapping and desktop authorization require real provider
  configuration before production use.
