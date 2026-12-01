# CYBNEXIS — Batch 15 Central Service Regression Report

**Evidence date:** 2026-11-28  
**Environment:** Windows 10 x64, JDK 21.0.12, Maven 3.9.9, offline mode.

## Exact command and result

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml "-Dtest=!CentralServiceDatabaseIntegrationTests" test
```

**Result:** BUILD SUCCESS. 118 tests run; 117 passed, 1 skipped; 0 failures,
0 errors. One `MariaDbEventAtomicityIntegrationTests` test was skipped because
its opt-in system property was not set. Its configured behavior was not
executed.

The six tests in `CentralServiceDatabaseIntegrationTests` were excluded. That
class starts a MySQL 8.4.4 Testcontainers container, but `mysql:8.4.4` was not
available in the local image list. To respect the no-download/no-infrastructure
restriction, no image was pulled and no container was created.

## Coverage represented by the executed suite

- Production TLS environment validation, including TLS/client-auth settings
  and invalid/missing key/trust material.
- IPFIX, NetFlow v9, and Syslog collector route authentication, collector
  identity, deployment binding, protocol permissions, and rejection paths.
- Provenance policy rejecting REAL independently of collector identity;
  UNKNOWN and SIMULATION cases remain covered.
- H2 persistence, event deduplication, event-processing transactions, retry
  and alert/detection behavior.
- Authentication, OIDC, authorization, deployment identity, Flyway safety,
  readiness, and existing service integration regressions.

Tests using H2 and test fixtures are automated local evidence. No live central
listener, external database, production certificate, or MariaDB instance was
used. The central server's production mTLS listener was not started for a live
handshake test.

## Disposition

The executed regression passed, including central TLS enforcement and
authorization tests. The excluded MySQL tests, skipped MariaDB test, and live
certificate deployment remain open evidence gaps. This report does not qualify
production mTLS or deployment readiness. Phase 4 Step 5 remains PARTIAL;
deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT.
