# CYBNEXIS Batch 27 — Database and OIDC Prerequisite Checklist

## Database

| Requirement | Status | Evidence / completion condition |
|---|---|---|
| Approved database endpoint and supported version | BLOCKED | No university database identified. Do not use the local PostgreSQL service. |
| MariaDB runtime account and grants | BLOCKED | No production account/grants inspected; Batch 24 findings are historical. Owner must authorize reassessment and changes. |
| Externalized credentials | CONFIGURED in production profile | `CYBNEXIS_DATABASE_URL`, `CYBNEXIS_DATABASE_USERNAME`, and `CYBNEXIS_DATABASE_PASSWORD` are required; approved secret-store injection is not configured. |
| Remote DB TLS identity verification | CONFIGURED in code | Remote MySQL URL requires `sslMode=VERIFY_IDENTITY`; no live connection tested. |
| Least privilege and migration separation | REQUIRES APPROVAL | Runtime and migration grants must be reviewed and approved; Flyway currently uses the configured datasource identity. |
| Backup, restore, rollback | REQUIRES APPROVAL | Owner-approved backup and restore rehearsal required before schema/account changes. |
| Local database port 5432 | REQUIRES APPROVAL | PostgreSQL 18 service is running locally; it is unidentified as CYBNEXIS and must not be accessed. |

## OIDC

| Requirement | Status | Evidence / completion condition |
|---|---|---|
| Approved issuer and discovery endpoint | BLOCKED | No provider supplied; do not invent values. |
| Public native client ID | BLOCKED | Owner must register desktop as a public client; no client secret. |
| PKCE S256 and exact callback | CONFIGURED in desktop implementation | Provider must support the loopback callback and register the exact supported pattern. |
| Issuer, signature/JWKS, audience, expiry, nonce validation | CONFIGURED in software | Provider-backed qualification remains unperformed. |
| Central role/scope authorization | CONFIGURED in software | Owner must supply approved roles, scopes, audience, and claim mapping. |
| `/api/v1/me`, authorized API readback, logout/expiry | BLOCKED | Requires approved provider and central deployment. |
| Desktop HTTPS compatibility with production mTLS | REQUIRES APPROVAL | Production central listener requires client certificates; desktop does not. Approve an architecture preserving collector mTLS without weakening TLS. |

No database credential, firewall, OIDC, or certificate changes were made.
