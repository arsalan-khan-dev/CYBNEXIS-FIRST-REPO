# CYBNEXIS Batch 25 — Updated Security Findings Register

**Status date:** 2026-11-30  
**Phase 4:** PARTIAL  
**Deployment:** NOT QUALIFIED  
**Credential values:** Intentionally omitted

| ID | Finding | Status | Required action |
|---|---|---|---|
| P24-001 | Passwordless local TCP login to MariaDB root succeeded; root plugin unresolved. | **HIGH — open; owner approval required** | Approve a protected admin path and credential/account remediation. |
| P24-002 | MariaDB 10.4.32 listens on wildcard IPv4/IPv6; TLS disabled; firewall scope unknown. | **HIGH — open; owner approval required** | Restrict binds/firewall, enable verified TLS for approved remote use, and plan supported-version upgrade. |
| P24-003 | Local `cybnexis_app@localhost` had runtime DML plus DDL privileges. | **HIGH — not remediated** | Review actual consumers; separate runtime/migration privileges under change control. |
| P24-004 | Desktop directly initialized local database/authentication in its prior startup path. | **RESOLVED IN SOFTWARE** | Central-only launcher/frame and rebuilt package contain no direct desktop DB startup or LEGACY fallback. Live central authentication remains blocked. |
| P24-005 | Grant diagnostic output exposed a password-verifier field for the local app account. | **HIGH — rotation/revocation pending** | Owner-approved rotation, consumer inventory, old-credential invalidation, and audit review. The value is not reproduced. |
| P24-006 | No approved isolated university lab/device was qualified. | **OPERATIONAL BLOCKER** | Lab owner supplies approved topology, device, host/database, protocol and harmless-traffic permission. |
| P24-007 | Development profile permits a database URL override. | **OPEN** | Keep test/dev credentials isolated and verify the actual process datasource without printing secrets. |
| P24-008 | Authenticated exporter-to-collector identity and lifecycle are not qualified; REAL provenance remains rejected. | **HIGH — OPEN** | Establish device-backed identity, registry authorization, deployment/collector binding, expiry/revocation and genuine evidence. |
| P24-009 | Central production database secrets are externalized, but runtime secret-store state is unverified. | **OPEN** | Owner verifies secret manager, access scope, rotation and audit evidence. |
| P24-010 | Production runtime and migration database identities are not shown to be separate. | **HIGH — OPEN** | Approve least-privilege runtime grants and a controlled migration identity/process. |
| P25-001 | Existing distributed desktop JAR was stale and configured LEGACY. | **RESOLVED — package rebuilt and inspected** | Keep release artifacts synchronized with source and repeat package verification for each release. |
| P25-002 | Collector HTTP routes previously required only generic authentication. | **RESOLVED IN SOFTWARE** | Routes now require `COLLECTOR`; central regression proves ordinary desktop authority is denied. Production mTLS is still deployment-dependent. |
| P25-003 | Desktop OIDC endpoint configuration lacked issuer-discovery matching. | **RESOLVED IN SOFTWARE** | Discovery issuer, endpoints, HTTPS, Authorization Code and PKCE S256 are checked before browser launch; provider remains unconfigured. |
| P25-004 | Production global `client-auth=need` requires a client certificate on desktop API routes, but desktop has no client-certificate settings. | **DEPLOYMENT BLOCKER** | Approve a separate listener/ingress or client identity design without weakening TLS or collector mTLS. |
| P25-005 | No approved OIDC provider/client or central API deployment is configured. | **AUTHENTICATED READBACK BLOCKED** | Obtain owner-approved issuer, registration, audience, role mapping and HTTPS API endpoint. |
| P25-006 | `database: UP` from active dev readiness does not identify engine or qualify MariaDB. | **EVIDENCE LIMITATION** | Verify deployment profile, database identity, TLS and grants against an approved MariaDB deployment. |

No database, account, credential, service, firewall rule, TLS setting, retained
record, or REAL-provenance policy was modified. No authenticated readback or
genuine real-exporter telemetry was claimed.
