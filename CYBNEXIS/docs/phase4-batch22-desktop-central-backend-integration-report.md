# CYBNEXIS Batch 22 — Desktop Central-Backend Integration Report

**Result:** Safe CENTRAL-mode behavior improved; live central readback remains
BLOCKED.

## Existing behavior and configuration

The desktop configuration defaults to `backend.mode=LEGACY`; the central API
base URL is empty and desktop OIDC is disabled with issuer, endpoints, client
ID and audience unset. Central event, alert and incident services already
route through central APIs when CENTRAL is requested and authenticated. Their
router guards fail closed rather than switching to LEGACY.

Before this change, the dashboard always queried local alert/incident services
and exposed the local simulated detection engine, regardless of the selected
backend. That could present local summaries as if they were central
monitoring.

## Changes

- `MainFrame` now passes the active backend router to `DashboardPanel`.
- In CENTRAL mode, the dashboard shows `N/A` for local-only aggregates,
  disables the local scenario selector and simulation button, and directs the
  user to the central Events, Alerts and Incidents views.
- In LEGACY mode, the dashboard labels its controls/status as simulation and
  states that it is not a verified live telemetry feed.
- The central event details view already presents stored provenance and
  protocol metadata; it remains available only through the authenticated
  central event service.

The fix does not fabricate central data, add a fallback, enable REAL, or claim
that central connectivity is healthy. The current central health endpoints
returned HTTP 401 to unauthenticated probes; no OIDC provider or central
records are configured for desktop readback.

## Verification

- New headless dashboard tests: 2/2 passed (CENTRAL simulation disabled and
  local summaries unavailable; LEGACY explicitly identifies simulation).
- Backend router tests: 9/9 passed, including central authentication
  failure/no-fallback cases and a new visible warning for invalid
  configuration downgrades.
- All desktop production sources compiled at Java release 17.
- Full desktop `TestSuite` compilation was not possible: pre-existing
  `UserServiceTest.java:78` passes a `String` to a `char[]` API. This unrelated
  test issue was not changed; the full desktop suite was not run.

## Remaining blockers

Central URL, OIDC provider, desktop authorization and real central records are
not configured. Collector health is not shown as an operational live source,
and central service readiness could not be established through unauthenticated
health probes. No central-backend event/alert/incident readback was performed.
