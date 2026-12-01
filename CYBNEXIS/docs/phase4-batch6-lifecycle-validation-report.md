# CYBNEXIS Batch 6 — Detection-to-Alert-to-Incident Lifecycle

**Validation date:** 2026-11-27  
**Batch result:** Detection-to-alert lifecycle implemented and synthetically
validated. Incident creation remains investigator-driven; automatic
correlation is not implemented. Phase 4 Step 5 remains **PARTIAL** and the
platform is not qualified for pilot or production deployment.

## Initial source audit

```text
Protocol / Event API
  -> EventController / Collector*Controller
  -> EventIngestionService
  -> EventRepository: central_events + QUEUED processing row (transaction)
  -> EventProcessingDispatcher: bounded queue + durable recovery scan
  -> claim processing row
  -> TransactionTemplate
       -> load persisted event
       -> DeterministicDetectionRules
       -> central_detection_results (unique event_id + rule_code)
       -> [before Batch 6: no alert creation call]
       -> event + processing status PROCESSED
  -> AlertController (ALERT_READ / ALERT_WRITE)
  -> investigator creates incident and explicitly links alert
       -> link + alert LINKED state + audit event (transaction)
  -> IncidentController (INCIDENT_READ / INCIDENT_WRITE)
  -> desktop DTO/services -> AlertsPanel / IncidentsPanel
```

| Lifecycle area | Pre-change finding |
|---|---|
| Ingestion and persistence | Event and processing-row inserts are transactional. Dispatch is bounded and durable queued/retry work is recoverable. |
| Deterministic rules | Only `FAILED_LOGIN`, `PORT_PROBE`/`PORT_SCAN`, and `HTTP_FLOOD`/`DDOS` match. Other event types must not generate alerts. |
| Detection persistence | Detection insertion and event/processing completion are in the worker transaction. V3 enforces unique `(event_id, rule_code)`. |
| Alert lifecycle | Alert persistence and authorized APIs existed, but the worker did not create an alert for a detection. `central_alerts.detection_id` is nullable and has no unique constraint. |
| Incident lifecycle | Incidents are created by investigators and alerts are explicitly linked. No automatic grouping or incident-creation policy exists. |
| Authorization | Alert and incident reads/writes use their existing `ALERT_*` and `INCIDENT_*` permissions. Event reads retain `EVENT_READ` and deployment isolation. |
| Desktop | Central lists existed, but alert-to-event and alert-to-incident relationships were not fully represented or navigable. |
| Provenance | Event provenance is persisted. Alert provenance must be read from its source event, not independently fabricated. |

## Implemented lifecycle and transaction contract

```text
persisted event
  -> claim processing row and set event + processing status PROCESSING atomically
  -> one TransactionTemplate:
       evaluate existing deterministic rules
       persist/find each event/rule detection
       lock the persisted detection row and create/find its alert
       set event + processing status PROCESSED
  -> commit
  -> on failure: rollback detections, alerts, and PROCESSED writes
       -> record RETRY_SCHEDULED / FAILED consistently
       -> durable dispatcher retries eligible work
  -> authorized analyst reads alert and source-event/provenance references
  -> investigator manually creates incident and links alert
       -> link, alert LINKED state, and audit append in one transaction
  -> authorized desktop reads relationship IDs and navigates to related records
```

`PROCESSED` now means that applicable detection and alert persistence and both
status updates completed before the processing transaction committed. Claiming
updates the event and processing records to `PROCESSING` together. The
existing unique event/rule detection constraint plus a row lock on the
persisted detection and an existing-alert lookup makes retry/replay
idempotent without a schema migration. The alert table still has no unique
constraint on `detection_id`; MariaDB concurrency behavior for this new lock
path remains unverified.

Only confirmed deterministic detections create alerts. Automatic incident
creation/correlation remains intentionally absent: the product has no
approved grouping key, time window, severity aggregation, or retry identity.
If automatic correlation is desired, a product owner must approve that policy
in a separate decision before implementation.

## API relationship examples

Alert reads retain existing fields and add source and relationship data:

```json
{
  "id": 31,
  "detectionId": 18,
  "eventRecordId": 27,
  "eventId": "login-event-27",
  "provenance": "SIMULATION",
  "incidentIds": [6],
  "sourceIp": "203.0.113.13",
  "title": "FAILED_LOGIN detected",
  "description": "Potential failed-authentication activity requires analyst review.\nEvidence: eventType=FAILED_LOGIN\nEvent ID: login-event-27",
  "severity": "MEDIUM",
  "status": "LINKED"
}
```

Incident reads add `linkedAlertIds`, for example:

```json
{
  "id": 6,
  "title": "Investigate login activity",
  "severity": "MEDIUM",
  "status": "OPEN",
  "linkedAlertIds": [31]
}
```

All relationship fields are derived from persisted server-side event,
detection, and incident-link data. Existing constructors and responses
without the optional fields remain accepted by the desktop DTOs.

## Desktop changes

The alert table now shows source event ID, provenance, and linked incident IDs,
with actions to open the source event and a linked incident. The incident
table/detail shows linked alert IDs and can open a linked alert. Long event
details use the existing scrollable, wrapped event-detail presentation.
Existing local/legacy constructors and flows remain supported. Sorted table
selection resolves view rows to model rows before applying actions.

## Files changed

Central source:

- `central-service/src/main/java/com/cybnexis/service/event/EventProcessingDispatcher.java`
- `central-service/src/main/java/com/cybnexis/service/event/EventRepository.java`
- `central-service/src/main/java/com/cybnexis/service/alert/AlertRepository.java`
- `central-service/src/main/java/com/cybnexis/service/alert/CentralAlert.java`
- `central-service/src/main/java/com/cybnexis/service/incident/IncidentRepository.java`
- `central-service/src/main/java/com/cybnexis/service/incident/IncidentService.java`
- `central-service/src/main/java/com/cybnexis/service/incident/CentralIncident.java`

Desktop source:

- `src/com/cybnexis/integration/dto/CentralAlertDto.java`
- `src/com/cybnexis/integration/dto/CentralIncidentDto.java`
- `src/com/cybnexis/integration/alert/CentralAlertService.java`
- `src/com/cybnexis/integration/incident/CentralIncidentService.java`
- `src/com/cybnexis/ui/panels/AlertsPanel.java`
- `src/com/cybnexis/ui/panels/IncidentsPanel.java`
- `src/com/cybnexis/ui/MainFrame.java`

Tests:

- `central-service/src/test/java/com/cybnexis/service/api/v1/EventProcessingIntegrationTests.java`
- `central-service/src/test/java/com/cybnexis/service/api/v1/ExistingServiceIntegrationTests.java`
- `test/com/cybnexis/integration/CentralDtoAdapterTest.java`
- `test/com/cybnexis/integration/alert/CentralAlertServiceTest.java`
- `test/com/cybnexis/integration/incident/CentralIncidentServiceTest.java`

No migration, parser, queue-size, worker-count, OIDC, mTLS, credential,
retained-record, or collector changes were made.

## Regression results

| Validation | Result |
|---|---|
| Focused event-processing, alert, incident, and authorization classes within full central run | `EventProcessingIntegrationTests` 15/15 passed; `ExistingServiceIntegrationTests` 8/8 passed. Alert-persistence failure/retry was repeated three times with a controlled latch. |
| Central service complete regression | `mvn test` exit 0; 109 tests discovered, 102 passed, 0 failures/errors, 7 skipped. Skips: 6 Docker/Testcontainers and 1 opt-in MariaDB atomicity test. |
| Alert generation / non-detection behavior | Matching detection yielded one detection and one alert; non-matching event reached PROCESSED with no detection or alert. |
| Alert persistence failure and retry | While alert insertion was blocked, both statuses stayed PROCESSING; injected failure rolled back detection/alert writes, scheduled retry, then reached PROCESSED with exactly one alert. Three repetitions passed. |
| Incident association rollback | Injected alert-state update failure returned an error and rolled back the incident-alert link and state change; retry linked successfully. Duplicate link remains rejected. |
| API authorization | Authorized analyst reads passed; unassigned GUEST reads were forbidden. Existing read-only auditor remains authorized for its configured read permissions. No permissions were broadened. |
| Desktop compilation | Full `src` and `test` trees compiled using the existing Java 17 `-source`/`-target` configuration on JDK 21.0.12. Direct `javac` was used because Ant is not installed in this environment. |
| Desktop `TestSuite` | 15 test groups passed; optional repository database integration test skipped because `CYBNEXIS_RUN_DB_TESTS` was unset. Exit 0. |
| Default collector package | Exit 0; 82 passed, 0 failures/errors/skips. |
| Syslog-profile collector package | Exit 0; 82 passed, 0 failures/errors/skips. |

The full central run also included protocol, authorization, event ingestion,
H2 persistence, and worker regressions. The MariaDB atomicity test was skipped;
the new alert row-lock/idempotency behavior therefore has H2 failure-injection
evidence but no current MariaDB concurrency evidence. Docker-dependent tests
were not run. One desktop suite invocation made concurrently with central
tests timed out in a local HTTP-client test; the clean full desktop compile
and complete suite passed when run sequentially afterward.

## Remaining limitations and status

- The earlier transient asynchronous timing observation is not claimed
  resolved: the new controlled test identifies and verifies the intended
  processing-state contract and repeats the alert failure/retry path, but the
  historical timing variation was not reproduced under the old test schedule.
- Alert idempotency depends on locking the persisted detection row because no
  unique alert-detection constraint exists. Validate this behavior against the
  supported MariaDB deployment before relying on cross-worker concurrency.
- Incident creation remains manual; automatic incident correlation requires
  a separate owner decision.
- REAL, SIMULATION, and UNKNOWN provenance are preserved by joining alerts to
  their stored source event. Synthetic alert provenance and desktop DTO
  relationship tests passed; live OIDC readback was not run.
- No live mTLS, MariaDB end-to-end, real-exporter compatibility, production
  readiness, or pilot qualification is claimed. Phase 4 Step 5 remains
  **PARTIAL**.

See the [source audit and lifecycle notes](./phase4-detection-alert-incident-lifecycle.md),
[acceptance matrix](./phase4-step5-acceptance-matrix.md),
[risk register](./phase4-step5-open-risks-and-blockers.md), and
[deployment readiness report](./phase4-step5-deployment-readiness-report.md).
