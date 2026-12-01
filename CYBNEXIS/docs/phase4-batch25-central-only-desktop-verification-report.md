# CYBNEXIS Batch 25 — Central-only Desktop Verification Report

**Source architecture:** CENTRAL-only  
**Packaged artifact:** Rebuilt and verified  
**Authenticated backend:** NOT CONFIGURED

## Verification

- `AppLauncher` rejects non-CENTRAL configuration and has no LEGACY startup or
  local database fallback.
- `MainFrame` creates only central services and supported central panels;
  local repositories and local authentication are not initialized.
- Sidebar exposes Dashboard, Network Monitor, Alerts, and Incidents.
- Missing central API/OIDC configuration produces `CENTRAL - UNAVAILABLE`.
  `config.properties` has CENTRAL mode but disables central API and OIDC until
  approved settings are supplied.
- The previous `dist/CYBNEXIS.jar` was stale and contained LEGACY mode. It was
  rebuilt from current source. Its manifest, packaged mode and settings were
  inspected: CENTRAL, API disabled, OIDC disabled, no desktop database URL.
- Dormant legacy classes remain in the source tree for repository/legacy
  tooling; they are not called by the central-only launcher or main frame.

## Regression results

- Compiled all 125 desktop Java source files and all 20 test files using
  `javac --release 17`.
- Ran the configured `com.cybnexis.TestSuite`: passed. This included backend
  mode and simulation isolation, central API client, OIDC/PKCE, role mapping,
  password hashing, user service, CSV export security, events/alerts/incidents,
  Dashboard and navigation tests.
- Desktop OIDC/PKCE tests passed all 14 cases, including discovery issuer
  mismatch rejection, exact callback path/method, cancellation, expiry,
  in-memory session handling, and missing revocation endpoint behavior.
- The optional repository database integration test was skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.
- An intermediate run hit a test-only loopback callback timeout while the
  central suite was starting concurrently. The test request timeout was
  increased; the final full desktop suite passed.

## Boundary

The GUI was not used for an authenticated live readback: no approved central
API URL or identity provider is configured. The package can start only in
central mode, but its current configuration correctly remains unavailable.
No local simulation or LEGACY data is accepted as central telemetry evidence.
