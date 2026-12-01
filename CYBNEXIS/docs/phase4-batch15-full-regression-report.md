# CYBNEXIS — Batch 15 Full Regression Report

**Evidence date:** 2026-11-28  
**Result:** Automated local regression and package checks passed, with explicit
database/container omissions. This is not live deployment qualification.

## Scope and environment

- Windows 10 x64, Oracle JDK 21.0.12, local Apache Maven 3.9.9.
- Maven commands used `-o` (offline); no software or container images were
  downloaded or installed.
- Ant is unavailable. The desktop was compiled directly with `javac
  --release 17` into a temporary directory.
- The project folder has no Git repository metadata, so a Git diff/status
  could not be collected.
- The opt-in MariaDB integration test was not enabled. The six-test
  MySQL/Testcontainers class was excluded because `mysql:8.4.4` was not
  present locally; no image pull or container creation was attempted.
- Desktop repository integration was disabled by leaving
  `CYBNEXIS_RUN_DB_TESTS` unset. No local MariaDB service was accessed.

## Regression results

| Area | Exact command / execution | Tests | Result |
|---|---|---:|---|
| Central service | `C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml "-Dtest=!CentralServiceDatabaseIntegrationTests" test` | 118 run; 117 passed, 1 skipped; 0 failures/errors | PASS; six MySQL/Testcontainers tests not run |
| Collectors | `C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml test` | 94 passed; 0 skipped/failures/errors | PASS |
| Desktop compile | `javac --release 17 -encoding UTF-8 -cp "E:\CYBNEXIS\CYBNEXIS\lib\*" -d "<temporary-output>" <142 Java files>` | 142 source/test files compiled | PASS |
| Desktop suite | `java "-Dfile.encoding=UTF-8" -cp "<temporary-output>;E:\CYBNEXIS\CYBNEXIS\src;E:\CYBNEXIS\CYBNEXIS;E:\CYBNEXIS\CYBNEXIS\lib\*" com.cybnexis.TestSuite` | 15 custom test groups; no consolidated assertion count; DB integration skipped | PASS |
| Collector packages | `mvn -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml -DskipTests package`; repeat with `-Pnetflow-v9` and `-Psyslog` | 3 package builds | PASS |

Central coverage includes production TLS startup checks, authenticated
collector routes and protocol allowlists, deployment identity, provenance
policy, H2 persistence/deduplication, event processing, OIDC/authentication,
and authorization. Collector coverage includes shared HTTPS/mTLS validation,
all three protocol listeners/parsers, encrypted spool locking/replay, and
provenance configuration. See the [central report](./phase4-batch15-central-service-regression-report.md)
and [collector report](./phase4-batch15-collector-regression-report.md).

Desktop TestSuite groups reported: DSA stability (90,067 assertions), detection
logic (38), detection-engine reliability (20), password hashing (8), user
service (14), incident service (19), forensics (10), central API client (11
cases), OIDC/PKCE (12 cases), DTO adapter, central incident, central alert,
central event/audit, backend mode (8 cases), and event-detail panel. Groups
without a printed count are not assigned an inferred count. Expected fault
injection emitted warning/error logs while the corresponding tests passed.

## Package and launcher checks

The default IPFIX, NetFlow v9, and Syslog executable JARs were freshly built.
Each packaged main class launched with its collector disabled and exited
successfully without opening a listener. Windows PowerShell and Git Bash tests
confirmed the NetFlow v9 launchers reject absent mTLS configuration and an
HTTP central URL. The packaged NetFlow v9 validation script also rejected
loopback HTTP without fallback. These are local/simulated checks, not service
deployment evidence. Details are in the [packaging report](./phase4-batch15-packaging-and-launcher-verification-report.md).

## Security and provenance disposition

Automated negative tests for TLS configuration, certificate trust/validity,
collector identity, deployment identity, protocol authorization, and downgrade
handling passed within the reported suites. Source and tests continue to reject
REAL provenance at each UDP collector and independently at central ingestion;
UNKNOWN and SIMULATION behavior remains covered. No REAL path was enabled, no
historical record or schema was changed, and collector mTLS is not treated as
exporter authentication. See the [TLS security report](./phase4-batch15-production-tls-security-verification-report.md).

## Limitations and final status

No live TLS handshake, certificate deployment/rotation, exporter,
cross-protocol route-to-database workflow, OIDC provider, production service,
or approved infrastructure was exercised. The six MySQL/Testcontainers tests
and one opt-in MariaDB test remain unverified; the desktop DB integration also
remains unrun.

**Phase 4 Step 5 remains PARTIAL. Deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** Batch 15 establishes automated local regression and package
evidence only; it does not satisfy the live infrastructure acceptance gate.
