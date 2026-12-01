# CYBNEXIS Batch 23 — Deployment Readiness Report

**Phase 4:** PARTIAL  
**Pilot/deployment qualification:** NOT QUALIFIED  
**REAL provenance:** Disabled and rejected

## Implementation progress

- Corrected the `UserServiceTest` fixture's `String`/`char[]` type mismatch
  without changing production authentication or password-migration behavior.
- Compiled the full desktop production and test source trees and ran the
  configured desktop TestSuite successfully; its separately gated database
  integration test remained skipped.
- Replaced a flaky test-only central transaction failure injection with a
  deterministic H2 constraint test. The isolated test and full central suite
  passed.
- Ran the full collector suite successfully.
- Confirmed the loopback central development service was live and ready
  against its development database. The protected Actuator 401 is not treated
  as proof of failure.

See the [Batch 23 security blocker report](./phase4-batch23-security-blocker-remediation-report.md)
for exact regression totals.

## Operational readiness gates

| Gate | State | Evidence still required |
|---|---|---|
| Owner-approved real exporter/device and test window | **BLOCKED** | Identify device/model/firmware, owner, exporter identity, and authorized isolated test period. |
| Authenticated exporter-to-collector identity | **BLOCKED** | Protocol/device-compatible cryptographic peer identity, registry binding, expiry/revocation and negative tests. |
| REAL provenance authorization | **BLOCKED** | Keep fail-closed rejection until the approved exporter trust requirements are implemented and independently verified. |
| Collector-to-central transport | **BLOCKED for deployment** | Production TLS/mTLS configuration and certificate lifecycle verification. The observed development profile has TLS disabled. |
| Central database | **BLOCKED for deployment** | Approved production database configuration, migration/backup review and authenticated readback. The observed development service used H2. |
| MariaDB local exposure | **REQUIRES OWNER APPROVAL** | Resolve the no-password root login, wildcard binding, disabled TLS and version lifecycle under a controlled change plan. No changes were made. |
| OIDC and desktop central identity | **BLOCKED** | Configure and validate an approved issuer, audience, keys, role mapping, desktop credentials and authorization. OIDC defaults to disabled and was not live-validated. |
| Central event, alert and incident readback in desktop | **BLOCKED** | Demonstrate an authenticated CENTRAL session reading actual central records; software adapter tests are not live evidence. |
| Detection, alert traceability and recovery on real telemetry | **BLOCKED** | Capture a baseline and verify real source-event linkage, duplicate/retry behavior, outage backlog delivery and recovery. |

## Owner-approved next steps

1. Assign database, device, PKI, central-service and security owners.
2. Approve an isolated network and identify a real, compatible exporter.
3. Resolve the MariaDB findings using the separate
   [owner action plan](./phase4-batch23-mariadb-security-assessment-and-owner-action-plan.md).
4. Approve and implement protocol-specific exporter authentication without
   treating source IP or collector mTLS as exporter identity.
5. Configure a production-equivalent central service with TLS/mTLS, valid
   OIDC, approved database, deployment identity and auditable authorization.
6. Execute the ten criteria in the
   [Phase 4 acceptance matrix](./phase4-batch23-phase4-acceptance-matrix.md)
   using genuine telemetry from that approved source.

Software regression success is not operational acceptance. Phase 4 remains
PARTIAL and deployment remains NOT QUALIFIED until authenticated genuine
telemetry has been demonstrated end-to-end.
