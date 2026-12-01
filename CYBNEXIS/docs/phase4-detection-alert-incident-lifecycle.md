# Detection, Alert and Incident Lifecycle

## Batch 6 source audit (before implementation)

### Source-level lifecycle

```text
POST /api/v1/events or a protocol-specific collector batch route
  -> EventController / Collector*Controller
  -> EventIngestionService validation, provenance and server-side deduplication
  -> EventRepository.insert() [transaction: central_events + QUEUED processing row]
  -> EventProcessingDispatcher.offer(id) [bounded in-memory queue]
     or recoverAndDispatch() [durable QUEUED / due RETRY / expired lease scan]
  -> claim processing row [atomic status/lease update]
  -> TransactionTemplate
       -> load persisted CentralEvent
       -> DeterministicDetectionRules.evaluate(event)
       -> insert central_detection_results (unique event_id + rule_code)
       -> [Batch 6 target: create/find alert for each persisted detection]
       -> mark processing and event PROCESSED
     commit all processing writes together
  -> AlertController GET (ALERT_READ) / status changes (ALERT_WRITE)
  -> authorized investigator manually creates an incident
  -> investigator explicitly links alert to incident
       [transaction: incident-alert link + alert LINKED state + audit event]
  -> IncidentController GET (INCIDENT_READ) / changes (INCIDENT_WRITE)
  -> Swing CentralAlertService / CentralIncidentService
  -> AlertsPanel / IncidentsPanel
```

### Confirmed behavior before implementation

| Area | Source evidence | State before Batch 6 |
|---|---|---|
| Ingestion and durable event identity | `EventController`, three `Collector*Controller` routes, `EventIngestionService`, `EventRepository.insert()` | Event persistence and processing-row insert are transactional; ingestion is deduplicated and dispatch is bounded/recoverable. |
| Deterministic detection | `DeterministicDetectionRules` | Exact event types `FAILED_LOGIN`, `PORT_PROBE`/`PORT_SCAN`, and `HTTP_FLOOD`/`DDOS` produce `RuleDetection` values. Other event types produce no detection. This is not broad attack coverage. |
| Processing transaction/status | `EventProcessingDispatcher`, `EventRepository.insertDetection()`, `markProcessed()`, `markRetry()` | Detection inserts and both processed-state updates execute inside `TransactionTemplate`. Exceptions roll back detection/status writes, then retry is recorded separately. Thus `PROCESSED` should not precede the detection writes in this worker path. |
| Detection idempotency | V3 migration constraint `UNIQUE(event_id, rule_code)`; duplicate detection insert is treated as already existing. | Detection retries do not duplicate the same event/rule detection row. |
| Alert persistence and APIs | `AlertRepository.create()`, `AlertService`, `AlertController` | Alert persistence exists, but the event worker does not call it. Alerts can be manually created through older desktop/local workflows; central API supports read and status changes, but no central alert creation endpoint is exposed. |
| Alert source relationship | V2 `central_alerts.detection_id`; alert DTO/domain record | Column exists but is nullable and has no uniqueness or foreign-key constraint. `CentralAlert` exposes `detectionId`, but no originating event ID; desktop conversion does not preserve a navigable source-event reference. |
| Incident lifecycle | `IncidentService`, `IncidentRepository`, `IncidentController` | Incidents are created explicitly by an authorized investigator; alerts are linked explicitly. Linking and alert-state update plus audit append are under one transaction. Duplicate link is rejected by the composite primary key. |
| Incident association policy | No correlation/automatic incident-creation service or rule was found. UI asks for an incident ID; create and link are explicit user actions. | Automatic incident grouping is not specified. Do not automatically create incidents or correlate alerts without an owner-approved policy. |
| API permissions | `AlertController`, `IncidentController`, `PermissionAuthorization` | Alert reads require `ALERT_READ`; alert writes require `ALERT_WRITE`; incident reads/writes require `INCIDENT_READ`/`INCIDENT_WRITE`. |
| Desktop visibility | `CentralAlertService`, `CentralIncidentService`, DTOs, `AlertsPanel`, `IncidentsPanel` | Central alert/incident lists and operations exist. Alert panel shows alert values but not originating event ID; incident detail does not show linked alert IDs. Event, alert and incident screens are not fully navigable as one chain. |
| Provenance | `EventIngestionService`, `TelemetryProvenancePolicy`, `CentralEvent` | Event provenance is persisted; Batch 4 event readback preserves it. Alert schema has no provenance field. Alert context must link back to its event rather than inventing or copying a separate provenance value. |

### Gaps and implementation boundary

1. A deterministic detection is not currently an alert: the worker only writes
   `central_detection_results` and marks the event processed.
2. The worker's transaction already provides a useful atomic boundary. Alert
   creation must participate in that same transaction; an alert persistence
   failure must roll back detection and processed status so durable retry can
   re-evaluate the event.
3. V3 provides one detection per event/rule. V2 has no unique constraint on
   `central_alerts.detection_id`; idempotent alert creation must serialize on
   the persisted detection row and check for the alert before inserting. No
   schema change is justified if this locking strategy is supported by the
   configured databases and verified by concurrency/failure tests.
4. The central alert contract includes a nullable detection ID but not the
   event ID. The desktop DTO maps alerts into the legacy `Alert` model, losing
   detection provenance. The investigation chain needs stable read-only
   source references, not a new detection rule or response action.
5. Incident creation is deliberately manual in the current API and UI. No
   automatic grouping keys, time window, severity aggregation, owner policy,
   or idempotency identity for automatically created incidents exists.
   **Decision boundary:** Batch 6 will preserve investigator-created
   incidents and explicit alert association. Any automatic incident
   creation/correlation requires a separate product-owner-approved policy.
6. API permission checks are present. Tests must verify those boundaries for
   alert and incident APIs and avoid expanding permissions.
7. The earlier async timing reports included a test observing `PROCESSED`
   before a transient `RETRY_SCHEDULED` assertion. That can occur if the
   asynchronous retry completes before the test reads the intermediate
   state; it is not evidence that processing writes were committed early.
   The lifecycle test must assert stable persisted outcomes (detections,
   alerts, statuses) after retry, while separately injecting failures and
   recording timing. No timing issue is considered resolved without repeated
   evidence and a cause.

The implementation must keep non-detections free of alerts, preserve the
supported deterministic rules and provenance, and avoid automatic response or
incident correlation.

## Batch 6 implementation and validation (2026-11-27)

The worker now creates or finds a persisted alert for each deterministic
detection inside the existing `TransactionTemplate`. It locks the persisted
event/rule detection before checking for and creating an alert; V3's unique
`(event_id, rule_code)` constraint plus this serialization makes replay
idempotent without a migration. The existing alert table has no unique
constraint on `detection_id`, so cross-database lock behavior remains an open
validation item.

The claim transaction now moves both `central_event_processing` and
`central_events` to `PROCESSING`. A worker only commits both records as
`PROCESSED` after detections and associated alerts persist. Failure injection
shows detection, alert, and completion writes roll back together; retry
transitions are consistent and produce one eventual alert. The focused
failure/retry case passed three controlled repetitions. The previous timing
observation is not declared fully resolved because its historical schedule
was not reproduced; see the [Batch 6 validation report](./phase4-batch6-lifecycle-validation-report.md).

Alert reads now include the source event record ID, event ID, event provenance,
and linked incident IDs. Incident reads include linked alert IDs. The Swing
alert and incident views display those references and provide navigation to
source events and linked records while retaining legacy constructors. Tests
verify optional-field/legacy DTO handling and authorization.

Incidents are still explicitly created and associated by investigators.
Automatic correlation remains unimplemented pending an owner-approved policy.
The central full regression passed 102 tests with 7 skipped (6
Docker/Testcontainers and 1 opt-in MariaDB); default and Syslog collector
packages passed 82/82 each; all 15 desktop test groups passed, with the
optional database test skipped. None of these synthetic results qualifies
live mTLS, MariaDB alert-lock concurrency, OIDC readback, real exporters, or
production readiness.
