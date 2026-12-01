# CYBNEXIS Batch 25 — Authenticated Readback Acceptance Report

**Authenticated desktop readback:** NOT COMPLETED  
**Reason:** No approved OIDC provider or central deployment configuration

## Read-only observations

- Central service listener: `127.0.0.1:8080`, process profile `dev`.
- `GET /api/v1/health/live`: HTTP 200.
- `GET /api/v1/health/ready`: HTTP 200; database component reported `UP`.
- `GET /api/v1/me` without credentials: HTTP 401, as expected for a protected
  identity endpoint.
- Root HTTP 401 from earlier probes is not evidence that the service is
  unhealthy. The separate public readiness endpoint is available.
- The active profile is not production. Readiness does not identify whether
  the process datasource is H2 or an environment override, and does not qualify
  MariaDB.

## Acceptance evidence

| Required step | Result |
|---|---|
| Launch current central-only package | **Package verified central-only; authenticated GUI launch not performed.** |
| OIDC Authorization Code + PKCE against approved provider | **BLOCKED — provider/client registration absent.** |
| Verify `/api/v1/me` subject and assigned roles | **NOT RUN — no valid token.** Unauthenticated request returned 401. |
| Read authorized events | **NOT RUN.** |
| Read alerts and incidents | **NOT RUN.** |
| Verify audit access with assigned permissions | **NOT RUN.** |
| Verify expiry and logout against provider | **NOT RUN against a provider.** Software unit tests cover expiry, in-memory session clearing, callback cancellation, and missing revocation endpoint behavior. |
| Confirm no local simulation/LEGACY data appears | **CENTRAL-only source/package; no live authenticated screen readback.** |
| Verify connection failure remains visible | **Software configuration/status tests pass; no approved deployment endpoint available.** |

No successful authenticated readback is claimed. Phase 4 remains PARTIAL and
deployment remains NOT QUALIFIED.
