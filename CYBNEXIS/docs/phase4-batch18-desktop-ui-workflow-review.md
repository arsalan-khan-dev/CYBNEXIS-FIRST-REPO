# CYBNEXIS — Batch 18 Desktop UI Workflow Review

## Navigation

**Static status:** IMPLEMENTED.

`MainFrame` organizes dashboard, network events, alerts, incidents, forensics,
threat intelligence, graph analysis, blocklist and admin views. Central mode is
routed through dedicated services and legacy mode through repositories/services.

## Authentication and session handling

- Legacy login uses active-user state and role checks.
- Initial-admin setup and password change workflows exist.
- Central OIDC uses Authorization Code + PKCE S256 and a loopback callback.
- OIDC state and nonce are validated, and ID-token issuer/audience/signature/
  expiry checks exist.
- Access/refresh/id tokens are held in memory and cleared on logout.
- A logout/revoke implementation exists, but refresh is not scheduled in UI code.

Static findings:

- Access-token expiry does not automatically refresh a central session.
- Central sign-in failure clears session state and presents an error dialog.
- Legacy password compatibility requires a forced unique-password migration.
- UI actions do not consistently show a session-expiry-specific state.

## Loading, empty and error states

Panels use `SwingWorker` and generally catch/differentiate errors. Empty tables
are created as zero-row models or explicit labels. Central or legacy service
errors are routed to panel dialogs or status text.

Potential usability gaps:

- Loading indicators are inconsistent across panels.
- Error dialogs may repeat generic database/service messages.
- Retry actions depend on manual refresh or navigation rather than a clear
  session-wide retry policy.
- Central and legacy data are translated; stale cross-mode state can remain
  unless panels refresh explicitly.

## Filtering and sorting

Many tables use `CyberTable`/Swing table models. Some filters are combo/list
based and some use server-side status/before parameters. Table sorter support
is panel-specific and not consistently source-verifiable.

No central or legacy table is source-evidenced to sanitize formula output, but
CSV export is the primary spreadsheet boundary.

## Event/alert/incident workflows

- Network event details expose protocol context and provenance in central mode.
- Alert status transitions support acknowledged/closed/link behavior.
- Incident create/update/link workflows exist.
- Central incident resolution requires notes in the central service.
- Legacy and central incident state enums have different data sources but
  similar UI semantics.

Static gap:

- Central alert/incident records are not deployment-scoped in repository source,
  so UI trust in record ownership is not guaranteed for multi-deployment deployments.

## Hardcoded and placeholder content

The network monitor subtitle explicitly says real telemetry collection is not
implemented. This is accurate in source, not a placeholder defect.

No broad TODO/FIXME implementation marker was found in main source. Some
commercial branding/academic placeholders may remain in UI copy and reports,
but no source-proven incomplete button was found in the main reviewed panels.

## Accessibility and usability

The UI uses icon-labeled buttons, themes and structured panels, but source
inspection cannot establish:

- keyboard-only navigation completeness;
- screen-reader component names;
- contrast compliance;
- high-DPI layout behavior;
- dialog focus management.

These require runtime UI/accessibility validation.
