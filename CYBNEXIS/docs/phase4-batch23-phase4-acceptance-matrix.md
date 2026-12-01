# CYBNEXIS Batch 23 — Phase 4 Acceptance Matrix

**Overall real-world acceptance:** NONE  
**Phase 4:** PARTIAL  
**Deployment:** NOT QUALIFIED  
**REAL provenance:** Disabled and rejected

## End-to-end acceptance criteria

| Acceptance criterion | Required evidence | Batch 23 classification | Evidence / blocker |
|---|---|---|---|
| Real exporter connected | Identified owner-authorized device and active exporter session | **BLOCKED** | No approved device/exporter was identified or connected. |
| Exporter authenticated | Verified protocol peer credential bound to device, deployment and collector | **BLOCKED** | No exporter identity credential or authenticated exporter-facing transport was configured. |
| REAL provenance accepted | Auditable central policy decision grounded in verified exporter identity | **BLOCKED** | Central REAL rejection remains intact; no approved trust implementation/evidence exists. |
| Collector ingestion | Genuine telemetry received from the approved device | **BLOCKED** | No device traffic was sent or received. Software listener tests are synthetic regression inputs. |
| Central ingestion | Authenticated collector delivery with source/provenance preserved | **BLOCKED** | No real collector-to-central delivery occurred; active dev TLS is disabled. |
| Database persistence | Read back the same real event from the approved central database | **BLOCKED** | Development readiness used H2; no real central database event was read back. |
| Detection | Deterministic detection linked to that real source event | **BLOCKED** | Detection regression tests used test events only. |
| Alert creation | Persisted alert traceable to that real event | **BLOCKED** | No real-source alert exists. |
| Desktop integration | Authenticated CENTRAL readback of central event, alert and incident | **BLOCKED** | Desktop tests validate software behavior; no production-equivalent live CENTRAL records were read. |
| Recovery | Verified outage retry/backlog delivery without loss or duplication | **BLOCKED** | Collector recovery tests are software tests, not a real-source outage/recovery cycle. |

## Current software regression evidence

| Suite | Current result | Limits |
|---|---|---|
| Desktop source/test compilation and configured TestSuite | **PASS** | Optional repository integration test skipped by its environment gate. |
| Collector protocol/regression suite | **PASS — 96 tests, no failures or skips** | Does not prove exporter physical identity or real device traffic. |
| Central-service suite | **PASS — 124 tests, no failures/errors; 7 skipped** | Six Docker/Testcontainers cases and one opt-in MariaDB atomicity case skipped; H2/test fixtures do not prove production persistence. |
| Password/authentication migration, CSV export security, CENTRAL/simulation isolation | **PASS** | Software regression evidence only. |
| Collector authorization/checksum, deduplication and provenance policy | **PASS in the available software suites** | No live certificate lifecycle, exporter auth, or REAL acceptance. |
| MariaDB runtime security assessment | **READ-ONLY FINDINGS** | Passwordless root TCP access and wildcard listeners require owner action; no remediation was authorized or performed. |
| Central health/readiness | **DEV RUNTIME ONLY** | `/api/v1/health/live` and `/ready` returned 200; readiness DB is the development H2 database. Actuator 401 is expected and was not bypassed. |

## Tests not completed

- Desktop repository integration against a separately provisioned isolated
  test database: **SKIPPED** because `CYBNEXIS_RUN_DB_TESTS` was not enabled.
- Central MySQL Testcontainers integration: **SKIPPED** because its
  `disabledWithoutDocker` test requirement was not available.
- Central MariaDB atomicity integration: **SKIPPED** because its explicit
  `cybnexis.mariadb.atomicity.enabled=true` opt-in was not enabled.
- Genuine exporter/device, production mTLS/OIDC, REAL provenance,
  production database readback, and real outage/recovery acceptance:
  **NOT RUN / BLOCKED**.

No generated packets, replayed fixtures or manually injected data are claimed
as REAL telemetry. Do not declare Batch 23 operationally successful merely
because the applications or software suites pass.
