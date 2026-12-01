# CYBNEXIS Batch 25 — Phase 4 Roadmap and Deployment Readiness

**Phase 4:** PARTIAL  
**Deployment/pilot:** NOT QUALIFIED  
**REAL provenance:** Remains rejected

## Batch 25 status

| Area | Classification | Evidence |
|---|---|---|
| Central-only desktop source | **IMPLEMENTED** | Launcher requires CENTRAL; main frame uses central services only; no local DB initialization or fallback. |
| Distributed desktop package | **UPDATED** | Stale LEGACY JAR rebuilt and inspected as CENTRAL, with API/OIDC disabled and no desktop DB URL. |
| Desktop public OIDC | **SOFTWARE-READY, CONFIGURATION BLOCKED** | PKCE S256, discovery endpoint/issuer matching, ID-token validation, state/nonce, in-memory tokens, `/api/v1/me` verification and role handling are implemented/tested; no approved provider exists. |
| Collector central authorization | **SOFTWARE-HARDENED** | `/api/v1/collector/**` requires `COLLECTOR`; central tests passed. Actual production mTLS is not verified. |
| Central service health | **DEV SERVICE AVAILABLE** | Loopback dev process: live 200, ready 200/database UP, unauthenticated `/api/v1/me` 401. Not production or MariaDB evidence. |
| Production DB config | **STATIC GUARDS PRESENT; NOT QUALIFIED** | External secrets, bounded Hikari pool, remote `sslMode=VERIFY_IDENTITY`; runtime account/grants and secret store not verified. |
| MariaDB remediation | **AWAITING OWNER APPROVAL** | Passwordless root, wildcard listeners, TLS disabled, and exposed application verifier remain unresolved. |
| Central authenticated readback | **BLOCKED** | No approved OIDC/API configuration or authenticated desktop session. |
| Real exporter and REAL provenance | **BLOCKED** | No approved exporter/lab, trusted exporter identity, or genuine telemetry evidence. |

## Actual regression results

- Desktop source/test compilation: 125 source files and 20 test files compiled.
- Desktop configured TestSuite: passed. Optional repository DB integration
  skipped (`CYBNEXIS_RUN_DB_TESTS` not enabled).
- Central service: 126 tests; 0 failures; 0 errors; 7 skipped. Six Docker-backed
  MySQL tests were disabled; one opt-in MariaDB atomicity test was skipped.
- Collectors: 96 tests; 0 failures; 0 errors; 0 skipped.
- No container, production DB, retained record, or infrastructure change was
  used as real-world acceptance evidence.

## End-to-end acceptance matrix

| Criterion | Required evidence | Batch 25 result |
|---|---|---|
| Authorized real exporter connected | Identified owner-approved device and active exporter session | **BLOCKED — no device identified** |
| Exporter authenticated | Device-backed identity bound to registry, deployment and collector | **BLOCKED — no approved exporter or transport** |
| REAL provenance accepted | Auditable policy decision based on verified source identity | **BLOCKED — REAL remains rejected** |
| Collector ingestion | Genuine authorized telemetry received and parsed | **BLOCKED — no real telemetry** |
| Central ingestion | Authenticated collector mTLS delivery | **BLOCKED — production endpoint not qualified** |
| Database persistence | Same genuine event read from approved MariaDB | **BLOCKED — MariaDB deployment not qualified** |
| Detection | Deterministic processing linked to that genuine event | **BLOCKED — no genuine event** |
| Alert creation | Traceable alert/incident linked to source event | **BLOCKED — no genuine event** |
| Desktop integration | OIDC-authenticated central API readback | **BLOCKED — no IdP/API configuration** |
| Recovery | Verified retry/backlog recovery with no loss/duplication | **BLOCKED — no approved lab/source** |

## Owner gates and next steps

1. **Database owner:** approve exposed-credential rotation/revocation, protected
   administrator access, least-privilege runtime/migration identities, MariaDB
   listener/TLS/firewall remediation, backup/restore rehearsal and rollback.
2. **Identity/service owners:** provide approved OIDC discovery metadata,
   native public-client registration, audience/roles/scopes, central API
   endpoint and a deployment topology compatible with desktop OIDC and
   collector mTLS.
3. **Lab/network owner:** identify the approved exporter and isolated topology,
   record model/firmware/protocol/template configuration, and authorize only
   harmless test traffic.
4. **Operations owners:** deploy the production profile with verified secret
   storage, TLS material, database grants, health/readiness monitoring and
   collector identities. Validate on a disposable/approved database before
   any retained telemetry is involved.
5. Complete authenticated desktop readback and the full genuine-telemetry
   acceptance matrix before pilot or deployment qualification.

Software improvements and regression passes do not constitute operational
readiness. Phase 4 remains PARTIAL and deployment remains NOT QUALIFIED until
authenticated genuine telemetry is processed and displayed end-to-end.
