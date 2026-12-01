# Phase 3 Desktop-to-Central-Service Integration Assessment

**Status:** Design assessment only. No implementation changes made.

## Executive assessment

The desktop remains a direct-JDBC Java Swing application. The central service
is a separate Spring Boot application exposing `/api/v1` resources. There is
no desktop HTTP client, central-service URL configuration, bearer-token store,
OIDC callback, or desktop API adapter. Phase 3 must add an adapter, not replace
the desktop architecture or its legacy repositories.

## Existing desktop architecture

- `AppLauncher` initializes the legacy `DatabaseManager`, local login, session,
  detection engine, alert service and Swing window.
- `AppSession` is a desktop singleton holding the legacy `User`.
- `LoginDialog` performs username/password authentication against the legacy
  MySQL `users` table.
- `MainFrame` creates all repositories, services and panels directly.
- Alerts and incidents use `AlertRepository` and `IncidentRepository` through
  `DatabaseManager`.
- `NetworkMonitorPanel` reads legacy `network_events` and receives only
  simulation events from `DetectionEngine`.
- `AdminPanel` reads legacy users and audit logs.
- `DetectionEngine` owns a synthetic event queue and stateful detectors.
- Swing refresh and mutations already use `SwingWorker`, which is a usable
  background-thread boundary for API calls.
- Custom DSA implementations remain in desktop packages and are not suitable
  for direct reuse across HTTP threads without redesign.

The desktop build is Ant-based in `build.xml`, source/target 17, and uses JARs
from `lib/`. The central Maven build is separate.

## Central service architecture

The central service has:

- Spring Web, Security, OAuth2 resource-server, JDBC, Flyway and Validation.
- Public health endpoints.
- JWT bearer protection for domain routes.
- Trusted server-configured deployment context.
- Central incidents, alerts, incident-alert links and audit events.
- Normalized events, processing work and deterministic detection results.
- Keyset pagination for implemented collections.
- Standardized API errors and correlation IDs.

Implemented API groups:

| Central group | Desktop relevance |
|---|---|
| `/api/v1/health/*` | Process readiness and service availability |
| `/api/v1/me` | Validated bearer identity and mapped roles |
| `/api/v1/alerts` | Central list/get/status mutation |
| `/api/v1/incidents` | Central list/get/create/status/link |
| `/api/v1/events` | Normalized event submission and retrieval |
| `/api/v1/audit-events` | Read-only deployment audit history |

No central user-provisioning API is implemented.

## Data-model gaps

The legacy and central schemas are not currently interchangeable:

- Legacy incidents use integer investigator IDs; central incidents use opaque
  investigator subjects.
- Legacy alerts include an optional `assigned_to`; central alerts do not.
- Legacy audit records use integer user IDs and usernames; central audit
  records use deployment ID, actor subject/name and correlation ID.
- Central events do not expose an actual simulation-origin field through the
  `/api/v1/events` DTO; the repository currently records `simulation_origin`
  as false.
- Central event ingestion only creates the event and processing work; it does
  not currently create desktop alerts from detection results.
- Central incident creation and status APIs exist, but legacy UI fields such
  as investigator ID require an identity-mapping decision.
- Central user/role database mapping is not implemented; role data comes only
  from validated provider claims.

These gaps require explicit DTO/adaptation work and must not be hidden by
type casting or silently losing fields.

## Authentication gap

The central service can validate configured JWT issuer, audience and role
claims. OIDC is disabled by default and no real IdP is configured.

The desktop currently performs a legacy password login. It has no:

- Authorization Code flow.
- PKCE challenge/verifier.
- loopback callback listener.
- system-browser launch.
- `state`/`nonce` validation.
- refresh-token lifecycle.
- OS credential-store integration.
- bearer access-token lifecycle.
- logout/revocation.

A staged Phase 3 migration must keep legacy login for simulation mode until
central authentication is separately approved and end-to-end tested.

## Desktop API integration risk

Calling central APIs directly from Swing UI code would couple UI, HTTP,
authentication and migration fallback logic. The reusable design boundary is:

```text
Swing panels
  -> existing or new application service interfaces
  -> Legacy/JDBC or Central/REST implementation
  -> CentralApiClient / TokenProvider
  -> HTTP
```

Panels should remain responsible for display and `SwingWorker`; repository and
service implementations should remain outside UI code.

## Recommended integration scope

First implement read/write adapters for central incidents and alerts only after
OIDC is available and provider configuration is approved. In parallel, add a
read-only central event/audit client. Add simulation event submission only
after explicit simulation provenance is supported by central contracts.

User and evidence integration should remain deferred until central APIs exist.
