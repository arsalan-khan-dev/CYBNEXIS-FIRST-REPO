# CYBNEXIS Batch 23 — Security Blocker Remediation Report

**Evidence captured:** 2026-11-29 to 2026-11-30  
**Implementation status:** software verification blockers resolved  
**Phase 4:** PARTIAL  
**Deployment readiness:** NOT QUALIFIED

## Summary

Batch 23 fixed the desktop test compilation mismatch and stabilized a flaky
central-service integration test. The complete desktop, collector, and central
regression suites were run. No production authentication code, infrastructure,
database accounts, firewall rules, services, or retained telemetry were
changed.

The read-only MariaDB assessment confirmed a no-password TCP login for the
local root account and listeners on all IPv4/IPv6 interfaces. These are owner
action items, not remediations performed in this batch. Real authenticated
exporter telemetry was not available; REAL provenance remains disabled and
deployment remains NOT QUALIFIED.

## Blocker outcomes

| Blocker | Result | Evidence |
|---|---|---|
| Desktop compilation at `UserServiceTest.java:78` | **RESOLVED** | The fixture now passes a `char[]` to the existing `HashUtil.hashPassword(char[])` overload. Production password/authentication behavior was unchanged. Full desktop source and test trees compiled at Java release 17; the configured `com.cybnexis.TestSuite` exited successfully. |
| Central event-processing rollback/retry test | **RESOLVED** | Replaced the concurrent Mockito `JdbcTemplate` spy fault injection with a temporary H2 check constraint, removed in `finally`. The targeted test and full central suite passed. No production central-service code changed. |
| MariaDB network/root exposure | **OPEN — OWNER APPROVAL REQUIRED** | Read-only checks confirmed `0.0.0.0:3306`, `[::]:3306`, MariaDB 10.4.32, TLS disabled, and a successful passwordless local TCP login as `root@localhost`. No account, password, bind, firewall, service, or data changes were made. See the [MariaDB assessment](./phase4-batch23-mariadb-security-assessment-and-owner-action-plan.md). |
| Batch 22 HTTP 401 health probes | **CLARIFIED** | The protected Actuator liveness/readiness routes return 401 without authentication. Separate minimal `/api/v1/health/live` and `/api/v1/health/ready` routes returned 200; readiness reported the active development database UP. See the [health investigation](./phase4-batch23-central-service-health-investigation-report.md). |
| Genuine telemetry acceptance | **BLOCKED** | No owner-approved real exporter, authenticated exporter transport, production central database, or real end-to-end event was available. No generated or replayed traffic is presented as REAL evidence. |

## Regression results

| Suite | Current result |
|---|---|
| Desktop complete source/test compilation and configured TestSuite | **PASS**; optional repository integration skipped because `CYBNEXIS_RUN_DB_TESTS` was not enabled. |
| Collector module (IPFIX, NetFlow v9, Syslog, provenance, spool, authorization/checksum paths) | **PASS — 96 tests, 0 failures, 0 skipped.** |
| Central service | **PASS — 124 tests, 0 failures, 0 errors, 7 skipped.** Six Docker/Testcontainers integration cases and the opt-in MariaDB atomicity test were skipped; no production/retained database was used. |
| Password/hash and migration behavior | **PASS** in the desktop suite, including password-hash and user-service tests. |
| CSV export security | **PASS** in the desktop suite. |
| CENTRAL backend/simulation isolation | **PASS** in the desktop suite. |
| Provenance enforcement | **PASS** in collector and central software tests; REAL remains rejected. |
| Real exporter, real database persistence/readback, genuine alert and desktop readback | **NOT RUN / BLOCKED** by missing approved real-world configuration and source. |

For exact commands and per-suite details, see the [desktop regression report](./phase4-batch23-desktop-compilation-and-regression-report.md).

## Security and operational disposition

- Central REAL provenance policy was not weakened or changed.
- The running central service was observed in the development profile using
  its development database configuration; the successful readiness response
  is not evidence of production MariaDB health.
- Collector X.509 authorization remains present in source. The active
  development profile has TLS disabled, so it does not demonstrate production
  collector mTLS.
- The checked-in desktop JDBC configuration disables MySQL TLS. Runtime
  desktop credentials were not read or inferred.
- All infrastructure corrections require explicit owner approval and a
  change-controlled plan.

The current finding statuses and owner actions are in the [Batch 23 security
findings register](./phase4-batch23-security-findings-register.md), [deployment
readiness report](./phase4-batch23-deployment-readiness-report.md), and
[acceptance matrix](./phase4-batch23-phase4-acceptance-matrix.md).
