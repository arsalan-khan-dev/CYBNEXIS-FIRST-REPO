# Phase 2 Step 8: Event Processing Foundation

**Status:** Implemented for normalized API events and durable in-process
processing. IPFIX, NetFlow v9, and Syslog network listeners are not
implemented.

## Assessment

The desktop `DetectionEngine` is a scheduled simulation processor. It owns
in-memory queues and detectors, accesses desktop repositories, creates alerts,
and depends on desktop configuration/session models. It is not a safe direct
dependency of Spring HTTP threads. Step 8 therefore introduces a separate
central, stateless rule boundary and does not share desktop detector state.

The desktop event generator, simulation mode, Swing UI, Ant build, and legacy
database remain untouched.

## Canonical event model

Supported source kinds are `NETWORK_FLOW` and `SYSLOG`. Required fields:

- `eventId`
- `sourceKind`
- `eventType`
- `occurredAt`

Network flows require source/destination addresses and ports. Syslog requires
a message. Optional fields cover protocol, counters, exporter identity,
interface/sampling metadata, facility/severity, structured attributes,
deduplication key, and correlation ID.

Schema version `1` is the only accepted version. Payload message and
structured attributes are bounded to 16 KiB combined. Future protocol adapters
must produce this canonical model; they do not exist in this step.

## API

| Method | Path | Permission | Behavior |
|---|---|---|---|
| POST | `/api/v1/events` | `EVENT_WRITE` | Accept a 1-100 event batch |
| POST | `/api/v1/events/single` | `EVENT_WRITE` | Accept one event |
| GET | `/api/v1/events` | `EVENT_READ` | Deployment-scoped keyset list |
| GET | `/api/v1/events/{id}` | `EVENT_READ` | Deployment-scoped event |

A batch reports accepted, duplicate, and rejected entries. Validation failures
do not create events. Persistence failures are reported per item without
returning SQL details. Duplicate events return the original logical record ID.

Queue saturation is reported in `queueSaturated`; durably accepted events
remain recoverable and are not silently removed.

## Persistence

Flyway V3 adds:

- `central_events`
- `central_event_processing`
- `central_detection_results`

V1 and V2 are preserved. V3 uses a deployment/deduplication unique key,
deployment foreign keys, event foreign keys, and processing indexes. Event
payload text is bounded and a SHA-256 payload hash is stored.

Accepted events and processing work are inserted in one Spring transaction.
The database is authoritative after commit. A repeat submission is a duplicate
if the deterministic deployment/deduplication key already exists.

## Lifecycle

States:

```text
RECEIVED -> VALIDATED -> DURABLE -> QUEUED -> PROCESSING
                                 -> PROCESSED
                                 -> RETRY_SCHEDULED -> PROCESSING
                                 -> FAILED
```

Processing work uses a bounded `ArrayBlockingQueue` and fixed worker executor.
Queue overflow or executor rejection leaves the durable work record in
`QUEUED`/`RETRY_SCHEDULED` for database recovery. Stale processing leases are
recovered by the scheduled dispatcher. Retry is limited and uses a fixed
backoff in this foundation step.

Processing is at-least-once and idempotent at the logical detection layer:
detection inserts use an event/rule unique constraint. Exactly-once processing
is not claimed.

## Detection

The central integration provides deterministic rules for:

- `FAILED_LOGIN`
- `PORT_PROBE` / `PORT_SCAN`
- `HTTP_FLOOD` / `DDOS`

These are normalized-event fixtures, not proof of real telemetry quality.
Stateful desktop detectors and custom DSA structures are not moved into HTTP
workers. Detection results are transactionally persisted with source event and
deployment identity. No ML detection or disruptive response is implemented.

## Observability

Micrometer counters and a queue gauge cover processed events, processing
failures, and queue saturation. Logs use correlation IDs and do not include
raw event payloads. Metrics use bounded rule/status labels rather than event
IDs or source addresses.

## Validation

- Focused event and V3 H2 tests: 11 tests, 0 failures, 0 errors.
- `mvn clean package`: 71 tests, 0 failures, 0 errors, 6 skipped.
- Packaged JAR started with `dev`; V1-V3 applied. Liveness and readiness
  returned HTTP 200 with database `UP`; unauthenticated event access returned
  HTTP 401.
- Docker/MySQL 8.4.4 remains unavailable and Testcontainers tests remain
  skipped.
- Flyway H2 2.3.232 migration passed; it is not MySQL verification.
