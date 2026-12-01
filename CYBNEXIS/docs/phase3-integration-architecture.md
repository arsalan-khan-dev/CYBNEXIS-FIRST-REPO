# Phase 3 Desktop-to-Central-Service Integration Architecture

**Status:** Proposed design. Implementation requires approval.

## 1. Target architecture

```text
Swing UI
  -> Desktop application services
  -> Repository/Workflow abstraction
       |-> LegacyJdbcAdapter
       |-> CentralRestAdapter
  -> CentralApiClient
  -> BearerTokenProvider
  -> Central Spring service
```

Legacy direct JDBC remains available during migration. Central use is
explicitly configured and fail-visible; it is not silently replaced.

## 2. Desktop API client

Use JDK 17 `java.net.http.HttpClient` to avoid introducing a UI framework
dependency. JSON parsing should use a maintained Jackson/Jakarta JSON
dependency added only to the desktop build; a bespoke parser is not
recommended.

Recommended packages:

```text
src/com/cybnexis/integration/
  CentralApiProperties.java
  CentralApiClient.java
  CentralApiException.java
  ApiErrorDecoder.java
  CentralResponseCache.java
  alert/
  incident/
  event/
  audit/
  auth/
```

Client responsibilities:

- Base URL validation requiring HTTPS outside loopback development.
- Configurable connect/request/read timeouts.
- Correlation-ID generation and response echo.
- Bearer access-token injection.
- Safe JSON DTO mapping.
- Standard error decoding.
- Retry classification.
- No database credentials or refresh-token values in DTOs/logs.
- Connection reuse through one shared `HttpClient`.

Every request is executed by `SwingWorker` or a bounded desktop executor.
Swing UI code must never block on network I/O. EDT callbacks update models only.

## 3. Retry policy

Mutations require idempotency keys or a stable business key before automatic
retry.

Initial policy:

| HTTP/outcome | Policy |
|---|---|
| 408, 429, 502, 503, 504 | Bounded exponential retry, maximum 2 |
| Transport timeout/reset | Retry read-only requests only once |
| 401 | Refresh once if configured, otherwise expire session |
| 403 | No retry; show permission state |
| 400/409/422 | No retry; show validation/state conflict |
| Mutation timeout unknown commit | No automatic retry unless idempotency token exists |

The central event and incident APIs need explicit client idempotency handling
before desktop retries can safely apply.

## 4. Central API DTO boundary

The desktop should not reuse central persistence entities or expose server
JSON records directly to UI tables.

Create desktop DTO/records for:

- `CentralAlert`
- `CentralIncident`
- `CentralEvent`
- `CentralAuditEvent`
- `CurrentIdentity`
- `PageResponse`
- `ApiError`

Adapt each DTO into existing desktop display models or a narrow new UI model.
Do not map `investigatorId` as if it were guaranteed to represent a legacy
user ID. Central subject-based identities require server identity mapping.

## 5. Authentication architecture

The desktop is a native public OAuth client. It must not embed a client secret.

Required flow:

1. Load a deployment-specific IdP issuer/client/audience configuration.
2. Generate cryptographically random PKCE verifier/challenge.
3. Generate state and nonce.
4. Open the system browser.
5. Bind a loopback callback listener to `127.0.0.1` on an ephemeral port.
6. Validate exact redirect/state/nonce.
7. Exchange authorization code with PKCE S256.
8. Validate ID-token issuer/audience/signature/nonce/expiry.
9. Send only the access token to the central resource server.
10. Resolve desktop role/permission presentation from `/api/v1/me`.

Access tokens remain in memory. Refresh tokens require OS credential-store
support and rotation/reuse detection. Logout clears memory and refresh storage
and requests provider/logout revocation where supported.

This flow is not implemented and must not be represented as complete.

## 6. Provider decisions required

Approval is required for:

- Identity-provider issuer and authorization/token endpoints.
- Public OAuth client registration.
- API audience.
- Role claim name and exact role values.
- Loopback callback policy.
- MFA/assurance requirements.
- Refresh-token and session policy.
- Logout/revocation endpoint behavior.
- Desktop client ID distribution method.

## 7. Centralized data integration

### Alerts

- Central reads replace legacy reads only behind a selected adapter.
- Central status writes use `PATCH /api/v1/alerts/{id}/status`.
- Legacy heap views remain desktop presentation/DSA features initially.
- Central status changes must invalidate heap state or rebuild heap views.
- Central incidents cannot yet be selected through central alert-link UI until
  the list API and role identity mapping are tested.

### Incidents

- Central create/list/get/status/link operations map to the existing panel.
- Investigator identity must use an approved central subject mapping; do not
  send legacy integer IDs to a central subject field.
- Invalid lifecycle transitions display the central `409` conflict safely.
- Resolution notes are mandatory for RESOLVED/CLOSED as defined by the central
  service.

### Events

- Preserve desktop simulation mode without sending it as real telemetry.
- Central event submission requires an explicit provenance field and adapter
  mapping.
- `POST /api/v1/events/single` or a batch contract may be used only after
  simulation provenance and deduplication behavior are documented.
- Network monitor can display central event rows but must label them
  `SIMULATION` or `REAL`.

### Audit

- Central audit is read-only and deployment-scoped.
- Replace legacy audit reads only if central permissions return
  `AUDIT_READ`.
- Desktop audit UI must not expose raw central details beyond approved DTO
  fields.

### Users and evidence

- Remain legacy until central user/evidence APIs are approved and implemented.
- Desktop database credentials remain local legacy credentials only.

## 8. Migration adapter

Configuration selects legacy or central implementations:

```text
CYBNEXIS_DESKTOP_MODE=legacy|central|fallback
CYBNEXIS_CENTRAL_API_URL=https://127.0.0.1:<port>
CYBNEXIS_CENTRAL_CONNECT_TIMEOUT_MS=5000
CYBNEXIS_CENTRAL_REQUEST_TIMEOUT_MS=15000
```

Recommended stages:

1. Legacy/default.
2. Central read-only for authenticated alert/audit/event views.
3. Central incident/alert mutations.
4. Central simulation ingestion.
5. Remove fallback only after explicit release approval.

Fallback is read-only/cache-preserving: a central outage must not silently
write legacy records and central records in a dual-write transaction.

## 9. UI reliability

- Show service unavailable, unauthorized and forbidden states distinctly.
- Preserve the last successful read snapshot for a clear `STALE` label.
- Disable mutation controls during in-flight operations.
- Deduplicate repeated button actions.
- Restore focus/control state after `SwingWorker.done`.
- Remove access-token values and database credentials from logs.
