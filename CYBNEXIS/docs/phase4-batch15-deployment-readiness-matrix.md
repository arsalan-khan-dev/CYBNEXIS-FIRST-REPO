# CYBNEXIS — Batch 15 Deployment Readiness Matrix

**Evidence date:** 2026-11-28  
**Overall:** NOT QUALIFIED FOR PILOT DEPLOYMENT.

| Gate | Result | Evidence / remaining limitation |
|---|---|---|
| Central service automated regression | PASS WITH EXCLUSIONS | 118 tests: 117 passed, 1 opt-in MariaDB test skipped; six MySQL/Testcontainers tests not run because the required image was absent and no download was authorized. |
| Collector automated regression | PASS | 94/94 tests passed, including HTTPS/mTLS client, protocol, encrypted spool and provenance tests. |
| IPFIX / NetFlow v9 / Syslog executable packages | PASS (BUILD) | All three Maven profiles produced fresh executable JARs. Build success is not deployment qualification. |
| NetFlow launcher security guards | PASS (LOCAL SMOKE) | Windows PowerShell and Git Bash reject missing mTLS configuration and HTTP; packaged NetFlow artifact rejects HTTP downgrade. |
| Desktop compile and regression | PASS (LOCAL) | 142 files compiled at Java release 17; 15 TestSuite groups passed; optional database integration was disabled. |
| Production TLS configuration and certificate policy | PASS (AUTOMATED TESTS) | Startup/client/route security tests passed. No live production certificate handshake or rotation was tested. |
| REAL provenance rejection | PASS (AUTOMATED POLICY TESTS) | All three UDP collectors and central policy reject REAL; UNKNOWN/SIMULATION behavior remains covered. |
| MariaDB atomicity and supported DB version | NOT RUN | Opt-in test stayed skipped; local MariaDB was not accessed. |
| MySQL integration class | NOT RUN | Six Testcontainers tests excluded; no image pull/container creation. |
| Live exporter compatibility and identity | NOT RUN | No physical or authorized virtual exporter was used; UDP sender identity remains a separate unresolved boundary. |
| Live collector-to-central mTLS | NOT RUN | No approved deployment, certificates, or production listener handshake. |
| OIDC provider-backed readback | NOT RUN | Local mocks/tests only; no provider or reader credentials. |
| Protocol-to-database-to-desktop live workflow | NOT RUN | No integrated live infrastructure test. |
| Operational readiness / recovery | NOT QUALIFIED | Service management, target filesystem/database, monitoring, backup/restore, RPO/RTO, key custody and owner approvals remain open. |

The detailed evidence is in the [full regression report](./phase4-batch15-full-regression-report.md),
[central report](./phase4-batch15-central-service-regression-report.md),
[collector report](./phase4-batch15-collector-regression-report.md),
[packaging report](./phase4-batch15-packaging-and-launcher-verification-report.md),
[TLS report](./phase4-batch15-production-tls-security-verification-report.md),
and [desktop report](./phase4-batch15-desktop-regression-report.md).

**Phase 4 Step 5 remains PARTIAL.** Do not enable REAL or infer production
qualification from local automated tests or successful package builds.
