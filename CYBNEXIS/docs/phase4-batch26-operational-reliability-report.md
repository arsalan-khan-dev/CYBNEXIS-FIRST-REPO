# CYBNEXIS Batch 26 — Operational Reliability Report

**Live operational qualification:** NOT RUN  
**Batch 26 code changes:** None  
**Batch 26 tests executed:** None

The workstation had approximately 0.5 GiB of free RAM at discovery time. No
high-load test suite was rerun, no service was restarted, and no database or
certificate operations were attempted. The reports below distinguish prior
software-test evidence from live deployment evidence.

## Existing software-test evidence (Batch 25)

| Area | Prior result | Boundary |
|---|---|---|
| Desktop | Source/test compilation completed; TestSuite passed; optional repository-database test skipped | No approved OIDC provider or authenticated deployment |
| Central service | 126 tests, 0 failures/errors, 7 skipped | Six Docker-backed MySQL tests and one opt-in MariaDB test were skipped |
| Collectors | 96 tests passed, none skipped | Test-generated traffic; not real exporter acceptance |
| Reliability paths | Prior tests covered bounded queues/loss accounting, encrypted spool recovery across processes, duplicate/deduplication behavior, retries, and outage recovery | These are software tests, not actual service restart or production recovery evidence |

These are Batch 25 results, not tests newly executed in Batch 26.

## Operational checks not performed

- Collector process restart using a live approved exporter.
- Central production-service restart and outage recovery.
- Queue saturation against an authorized real traffic source.
- Production encrypted-spool recovery with genuine telemetry.
- Database backup and restore rehearsal.
- Certificate expiry and revocation against deployed services.
- Production duplicate-delivery and retry behavior across a real outage.

No live backup was created, no production data was touched, and no certificate
was revoked. Certificate validity is checked by production startup code, but
deployed revocation behavior has not been qualified. Owner approval, an
isolated deployment, and realistic failure-injection criteria are required
before these operational tests.
