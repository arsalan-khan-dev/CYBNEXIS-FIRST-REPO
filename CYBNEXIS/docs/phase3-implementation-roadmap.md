# Phase 3 Implementation Roadmap

**Status:** Proposed sequence. Start no step until approved.

## Step 1: Desktop integration foundation

### Step 1 implementation result

Implemented as a disabled-by-default foundation:

- JDK `java.net.http.HttpClient` desktop API client.
- Central URL, timeout and response-size configuration.
- Dependency-free bounded JSON object parser and API error decoder.
- `SwingWorker` success/failure callbacks.
- Loopback HTTP-only support; remote HTTP is rejected.
- No OIDC, incident, alert or event business integration.
- No legacy UI, database or central mode behavior changes.

Objective: Add an isolated central API client without UI behavior changes.

Expected files:

- `src/com/cybnexis/integration/CentralApiProperties.java`
- `src/com/cybnexis/integration/CentralApiClient.java`
- `src/com/cybnexis/integration/CentralApiException.java`
- `src/com/cybnexis/integration/ApiErrorDecoder.java`
- `src/com/cybnexis/integration/dto/*`
- `build.xml` only if a JSON dependency requires classpath packaging
- `lib/*.jar` only after dependency approval

Dependencies: JDK 17, chosen JSON library, central OpenAPI contract.

Security:

- HTTPS requirement outside loopback.
- No secret storage.
- Safe response/body size limits.
- Correlation IDs.

Tests:

- URL validation.
- Timeout.
- JSON/error mapping.
- 401/403/409 handling.
- Header and correlation-ID behavior.
- Malformed response handling.

Acceptance:

- Health check works against the running local central service.
- No legacy UI/database behavior changes.

Rollback: Remove the integration package and configuration; no build behavior
changes outside the desktop package.

## Step 2: Central authentication contract

### Step 2 implementation result

Provider-independent components were implemented and tested:

- PKCE S256 challenge generation.
- State and nonce values.
- Loopback callback server.
- Authorization-code and refresh grant forms.
- Memory-only OIDC session.
- Logout and optional revocation support.
- RS256 JWK signature validation framework.
- Central-role-to-desktop-role mapping.
- Disabled-by-default OIDC configuration.

No real provider was configured. No Swing login UI or legacy login behavior
was changed, and no browser OIDC flow was claimed as end-to-end validated.

Objective: Define desktop authentication boundary and provider configuration.

Dependencies:

- Approved OIDC issuer/provider.
- Public client registration.
- Audience and role claim mapping.
- PKCE library/design decision.

Expected files:

- `src/com/cybnexis/integration/auth/*`
- `src/com/cybnexis/config/AppConfig` additions
- Login dialog/session adapter

Security:

- PKCE S256, state, nonce.
- Loopback callback validation.
- memory-only access token.
- OS credential-store refresh handling.
- logout/revocation.

Tests:

- Provider mock PKCE flow.
- invalid state/nonce/issuer/audience.
- expiry/refresh/logout.
- role mapping.
- token redaction.

Acceptance:

- Real provider end-to-end desktop login returns validated `/api/v1/me`.
- No hardcoded production secret or password.

Rollback:

- Disable central auth and retain legacy login/simulation mode.

## Step 3: API model adapters

### Step 3 implementation result

Implemented typed central DTOs and independent domain mapping for:

- incidents
- alerts
- normalized events
- audit events
- paginated collections
- opaque central subjects
- simulation/real/unknown provenance
- desktop-safe API errors

Malformed and unknown fields use explicit safe fallbacks or are omitted.
Central opaque investigator subjects are never converted to legacy integer
IDs. No screen, HTTP workflow or central-mode switch was changed.

Objective: Adapt central JSON DTOs to existing desktop models.

Expected files:

- Desktop central alert/incident/event/audit DTO packages.
- Central/legacy repository implementations or workflow adapters.
- Null, enum and timestamp mapping helpers.

Dependencies:

- Step 1.
- Central API DTO contract.
- Identity-mapping decision.

Tests:

- DTO round-trip.
- unknown enum handling.
- pagination cursor.
- legacy-to-central field adaptation.
- missing/null central fields.

Acceptance:

- Central records can be loaded by the desktop without persistence entity
  leakage or field loss.

Rollback:

- Legacy implementation remains the default.

## Step 4: Central incident migration

### Step 4 implementation result

Implemented a dedicated central incident service and opt-in
`IncidentsPanel` central branches.

- Lists and details use central REST responses.
- Keyset pagination is supported.
- Create/status/link request DTO JSON is generated safely.
- Central opaque subjects remain separate from legacy integer IDs.
- HTTP 401/403/404 and network/malformed responses use desktop-safe errors.
- Network calls execute in `SwingWorker.doInBackground`.
- Legacy incident workflows remain default.
- Central mode remains disabled until central and OIDC settings are enabled.

No real authenticated incident access was claimed because no provider or
desktop login flow exists.

Objective: Wire incident list/get/create/status/link into the Swing incident
panel through `SwingWorker`.

Expected files:

- Incidents panel adapter calls.
- Central incident client/service implementations.
- Feature configuration.

Security:

- Server `INCIDENT_*` permissions.
- Server-derived deployment identity.
- Resolution notes validation.
- Invalid transition 409 handling.

Tests:

- Role 401/403.
- create/get/status/link.
- invalid lifecycle transitions.
- request cancellation.
- EDT isolation.

Acceptance:

- Central mode can perform all implemented central incident operations.
- Legacy mode remains unchanged.

Rollback:

- Switch feature flag back to legacy repository.

## Step 5: Central alert migration

### Step 5 implementation result

Implemented a dedicated central alert service and opt-in `AlertsPanel`
branches:

- keyset alert listing and filtering
- alert detail retrieval
- permitted status updates
- alert-to-incident linking through `/api/v1/incidents/{id}/alerts`
- bearer access-token supplier support
- central DTO-to-legacy `Alert` mapping
- 401/403/404/network/malformed-response handling

Legacy alert service and heap workflows remain default and unchanged.
Central mode remains disabled until central API and OIDC settings are enabled.
No authenticated alert access was claimed or tested against a real provider.

Objective: Wire central alert list/get/status into the alert panel.

Expected files:

- Alert panel adapter calls.
- Central alert client/service implementation.
- Heap refresh logic.

Security:

- `ALERT_READ` and `ALERT_WRITE`.
- No alert status write by insufficient permission.

Tests:

- list/filter/pagination.
- acknowledge/close transitions.
- stale heap refresh.
- central outage behavior.

Acceptance:

- Central alert reads and approved status writes function in the UI.

Rollback:

- Return to legacy `AlertService` and in-memory heaps.

## Step 6: Central audit and event views

### Step 6 implementation result

Implemented read-only opt-in central event and audit services:

- event list/detail and keyset pagination
- audit list and keyset pagination
- explicit simulation/real/unknown event provenance
- opaque central audit actor identities
- legacy/central UI separation
- 401/403/404/malformed/network error handling
- no audit mutation operations
- no event filters beyond backend-supported pagination

Central mode remains disabled and no authenticated provider-backed event or
audit retrieval was claimed.

Objective: Add deployment-scoped read-only central audit/event views while
preserving simulation labels.

Dependencies:

- OIDC permissions.
- Central simulation provenance field decision.

Expected files:

- Network monitor adapter.
- Admin audit tab adapter.
- event/audit client packages.

Security:

- `AUDIT_READ`, `EVENT_READ`.
- Bound pagination and payload display.
- No raw secret/token/payload leakage.

Tests:

- keyset pagination.
- central/legacy event provenance labels.
- audit permission denial.
- stale snapshot behavior.

Acceptance:

- Real central event rows are distinguishable from desktop simulation.
- Audit records cannot be mutated by the desktop.

Rollback:

- Hide/disable central view and retain legacy audit/event screens.

## Step 7: Controlled desktop central mode

Objective: Add a deployment configuration and staged central/legacy selection.

### Step 7 implementation result

Implemented and compiled a controlled backend-mode state and router:

- `LEGACY` remains the default and operational fallback.
- `CENTRAL` requires explicit configuration and is not inferred from API
  availability.
- Invalid `CYBNEXIS_BACKEND_MODE` values safely return to `LEGACY` with a
  visible validation warning.
- Central startup requires a valid central API client, enabled OIDC
  configuration, an authenticated unexpired session and `/api/v1/me`
  verification.
- Central incident, alert, event and audit UI branches are guarded by the
  router and cannot call central services while central mode is unavailable.
- Central and legacy service choices are never mixed silently; unsupported or
  unavailable central operations return explicit desktop errors.
- The Swing status bar identifies the active backend state.

No real OIDC provider or desktop login session was configured. Central mode
is therefore not operationally authenticated in the delivered environment.

Tests include default LEGACY routing, explicit CENTRAL prerequisites,
missing OIDC configuration, unavailable central operation guards, expired
sessions and no-silent-fallback behavior.

Dependencies:

- Approved provider and desktop auth.
- Steps 4-6 validated.

Security:

- Central mode requires bearer authentication.
- Legacy mode remains local and never receives central credentials.
- Never fail closed by hiding central authorization errors.

Tests:

- legacy-only startup.
- central-only startup.
- service unavailable.
- token expiry.
- permission downgrade.
- logout.

Acceptance:

- Operators understand which data source is active.
- A service outage produces a safe, visible state.

Rollback:

- Legacy/default feature flag.

## Step 8: Regression and desktop E2E

Objective: Validate desktop, central and legacy behavior together.

### Step 8 implementation and validation result

Final desktop/central/legacy validation completed. The full deterministic
desktop suite passed and the final JAR was packaged. Live central,
repository and provider-backed checks remain environment- or
provider-dependent and are documented in
`docs/phase3-step8-validation-report.md`.

### Step 8 implementation and validation result

Step 8 is a validation and stabilization step. The following confirmed
stabilization corrections were made:

- Central configuration load failures preserve an explicit CENTRAL request
  instead of catching and silently constructing LEGACY mode.
- Invalid backend-mode values remain LEGACY and display a visible startup
  warning.
- Central alert DSA labels do not present legacy heap state while central
  alerts are displayed.
- Central event refresh replaces the view instead of appending duplicate
  rows.

Desktop source and tests compile under Java 17. The complete deterministic
desktop suite passed. The repository integration test was skipped because
`CYBNEXIS_RUN_DB_TESTS` was not enabled. The live central service, Maven
tests and live 401 checks were unavailable in this validation session
because the service was stopped and Maven was not on PATH.

Tests:

- Swing UI automation where tooling permits.
- Manual desktop workflow evidence for login, alert, incident and audit.
- Central H2/MariaDB integration.
- Local MariaDB 10.4.32 migration/startup.
- Legacy desktop deterministic and repository tests.
- Central Maven suite.
- Existing Ant build or manual Java build.

Acceptance:

- No central credentials enter legacy desktop code.
- No simulation/real provenance confusion.
- No unimplemented OIDC claim is presented to users.
