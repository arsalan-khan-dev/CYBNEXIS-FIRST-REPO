# CYBNEXIS Batch 22 — Central Database End-to-End Verification Report

**Result:** BLOCKED for real central persistence; isolated software-path tests
passed.

## Environment distinction

- Local MariaDB 10.4.32 contains the desktop `cybnexis` database (12 tables).
  It is not configured as the central telemetry database and was not read,
  migrated, or modified during Batch 22.
- The running central development service was previously configured with
  in-memory H2. Its current unauthenticated actuator liveness/readiness
  requests returned HTTP 401, so current runtime health cannot be asserted.
- Central `test` profile uses isolated in-memory H2. It is not the local
  MariaDB database and does not establish production MariaDB compatibility.

## Software tests executed

`EventProcessingIntegrationTests` passed 15/15 with its `test` profile and
in-memory H2. This suite exercises API fixture-event handling, persistence,
duplicate behavior, asynchronous processing, detections/alerts and
authorization-related cases. The test clears only its isolated H2 tables.
These fixtures are not real telemetry and are not evidence of REAL provenance.

Central provenance policy tests passed 7/7. Collector controller,
checksum and deduplication tests passed 26/26. No real device or collector
sent data into central.

## Not executed

- Opt-in `MariaDbEventAtomicityIntegrationTests` was not run. It targets a
  MariaDB test database and requires explicit opt-in; running it without
  owner-approved test credentials/target could touch an unintended database.
- No migration or write was made to the existing desktop MariaDB.
- No central event readback from the running deployment was performed.
- No alert generated from actual exporter telemetry was persisted.
- No real outage/retry/recovery or retained-telemetry behavior was exercised.

## End-to-end acceptance

Collector receipt, authenticated collector delivery, central database
write/readback, source-event traceability and desktop central readback remain
**BLOCKED** pending an authorized isolated environment, production-equivalent
central database, OIDC/collector credentials, approved exporter transport and
real-device traffic.
