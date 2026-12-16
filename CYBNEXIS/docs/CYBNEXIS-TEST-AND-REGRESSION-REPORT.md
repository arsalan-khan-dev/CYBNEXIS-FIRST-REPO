# CYBNEXIS Test and Regression Report

**Assessment date:** 2026-12-06

## Central

| Command | Total | Passed | Failed | Errors | Skipped | Result |
|---|---:|---:|---:|---:|---:|---|
| `mvn -B test` | 138 | 131 | 0 | 0 | 7 | PASS |
| OIDC targeted | 12 | 12 | 0 | 0 | 0 | PASS |
| Candidate V1-V5 H2 migration tests | 7 | 7 | 0 | 0 | 0 | PASS |

The seven skips are Docker/Testcontainers MySQL/MariaDB integration specs.

## Collector

| Command | Total | Passed | Failed | Errors | Skipped | Result |
|---|---:|---:|---:|---:|---:|---|
| Clean `mvn -B test` | 99 | 99 | 0 | 0 | 0 | PASS |

## Desktop

| Command | Exact result |
|---|---|
| `ant test` | 127 production sources and 23 test sources compiled; BUILD SUCCESSFUL |
| `ant jar` | `dist/CYBNEXIS.jar` packaged |

Desktop suite evidence:

- DSA stability: 90,067 assertions
- Detection logic: 38 assertions
- Detection reliability: 20 assertions
- Password hash: 9 assertions
- CSV formula-security: passed
- Report generator: 8 assertions
- User service: 17 assertions
- Incident service: 32 assertions
- Forensics: 11 assertions
- Central API client: 12 cases
- OIDC/PKCE: 18 cases
- Backend mode: 10 cases
- Other Central DTO, incident, alert, event/audit, dashboard, reports, panel-registration and sidebar suites passed
- Repository integration tests skipped because `CYBNEXIS_RUN_DB_TESTS` is not enabled

## Live Runtime

- Live Central PID: `42704`
- Live JAR: Batch 34 detection-complete JAR
- Live JAR SHA-256: `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`
- Health: HTTP 200, database UP
- Live Batch 34 JAR was not replaced
- Candidate V5 Central source was tested isolated and remains undeployed

## Desktop Packaging

- JAR: `CYBNEXIS/dist/CYBNEXIS.jar`
- Size: `514,323` bytes
- SHA-256: `B6A4CC2EA2D0F58A7AE22600E1F2225A644E714190EAD58AD14008A041C9E9CA`
