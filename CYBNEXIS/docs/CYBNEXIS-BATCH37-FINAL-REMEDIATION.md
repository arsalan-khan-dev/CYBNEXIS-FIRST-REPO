# CYBNEXIS Batch 37 - Final Remediation

**Assessment date:** 2026-12-06
**Live Central:** `127.0.0.1:8445`, PID `42704`
**Live JAR:** Batch 34 detection-complete JAR
**Live JAR SHA-256:** `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`

## Final Verdict

**SOFTWARE REMEDIATION: PASS / PARTIAL**

- Collector suite: PASS, 99/99.
- Desktop full suite: PASS.
- Central full suite: PASS, 138 tests, 7 skipped.
- Desktop PKCE implementation: PASS at source/test level.
- Actual interactive Swing sign-in/readback: PARTIAL / NOT FULLY DEMONSTRATED.
- Genuine external exporter/REAL provenance: BLOCKED.

No live Central source candidate was deployed. The live Batch 34 JAR remained in place.

## Implemented

- Desktop timeout blocking and SwingWorker lifecycle fixes.
- Desktop PKCE callback, state/verifier validation, token refresh, `/me`, event readback and logout.
- Server-side logout access-token cutoff and refresh-race protection.
- Central V5 OIDC session-cutoff migration.
- Legacy incident transition enforcement and audit persistence.
- Central-mode desktop panel registration.
- Alert, incident, forensic-event CSV and PDF/report integration.
- Evidence SHA-256 reporting.
- Collector cross-process spool lock retry.
- V5 migration test expectations corrected.

## Candidate Deployment Gate

- Candidate JAR: `C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-batch37-candidate.jar`
- Candidate size: `36,836,428` bytes
- Candidate SHA-256: `85192FFD44D422620FB3FCDBDBE2F5D1E8972FF299CB7C3BC316050AF322A8B3`
- Candidate package: BUILD SUCCESS
- Candidate tests: skipped for package; full isolated V5 suite passed 138 tests with 7 Docker/Testcontainers skips
- Live deployment: NOT PERFORMED
- Live JAR remains the Batch 34 checksum above

## Final Test Evidence

| Suite | Result |
|---|---|
| Desktop Ant `test` | PASS - 127 production sources, 23 test sources; suite success |
| Central Maven `test` | PASS - 138 tests, 0 failures/errors, 7 skipped |
| Collector Maven `test` | PASS - 99 tests, 0 failures/errors/skips |
| Desktop OIDC targeted cases | PASS - 18 |
| Central OIDC tests | PASS - 12 |
| Live Central health | PASS - HTTP 200, database UP |

## Remaining Blockers

- Interactive desktop login credentials/callback acceptance were not manually demonstrated in the actual Swing UI.
- A separate deployment authorization is required for the V5 Central candidate.
- Real external exporter qualification remains unavailable.

