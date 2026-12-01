# Proposed Data Model, API, and Integration Design

This is a logical design baseline, not a production migration script. Entity
fields, indexes, partitioning, retention implementation, and storage engines
must be refined using the pilot source inventory and measured event volume.

## 1. Data design principles

### Phase 4 collector event extension

Central normalized event ingestion accepts explicit provenance:
`REAL`, `SIMULATION`, or `UNKNOWN`. `REAL` requires a mutually authenticated
collector identity and matching event collector ID. `UNKNOWN` is the safe
default for unclassified input. Simulation workflows remain separate and must
never be promoted to real telemetry.

The backward-compatible V4 migration adds collector identity, exporter IP,
observation domain, exporter sequence, ingestion timestamp and bounded
collection metadata to central events. Legacy rows are read normally;
legacy false provenance is not assumed to be real.

- Keep one organization per initial deployment. Include organization/site scope
  where it prevents redesign, but do not implement shared-tenant operation yet.
- Store normalized observations separately from their source and from verified
  inventory facts.
- Every derived value needs provenance: source, observed/created time, and
  transformation or detector version.
- Use explicit relationships and constraints; the current schema's inline
  `REFERENCES` declarations are not a substitute for verified foreign-key
  constraints.
- Apply the user's finite global retention deadline across stored platform
  data, exports under platform control, indexes, spool, and replicas as
  technically controllable. No case hold extends expiry.
- Keep event/flow storage capacity design open until expected bytes and rates
  are measured. A relational database is appropriate for management records;
  high-volume telemetry may require a separate indexed/time-series store.

## 2. Logical ERD

```text
Organization 1---N Site 1---N Building 1---N NetworkSegment
                         \                 \
                          \                  N NetworkDevice/Interface
                           N Asset
                             | N
                             | 1
                         AssetIdentifierHistory

Collector 1---N SourceIntegration
    |
    1
    N CollectorBatch (durable inbox; unique collector + batch ID)
          | 1
          N NormalizedEvent (unique source event identity)
            | 1                       | 1
            N EventDeduplication      N ProcessingWork
                                        | 1             | 1
                                        N Detection     N Outbox (external effects)
                                          |
                                          N Alert N---M Incident (IncidentAlert)
                                                       |
                                                       N Evidence
                                                       N InvestigationActivity

NormalizedEvent 1---1 EventDeduplication (canonical unique source key)
ProcessingWork 1---N Outbox (stable idempotency key per external effect)

No separate DurableInbox or ProcessingAttempt table in the initial model:
CollectorBatch is the inbox; ProcessingWork stores retry count/last error.

ThreatFeed 1---N ThreatIndicator N---M Alert/Asset (IndicatorMatch)
User N---M Role N---M Permission
User N---M AccessScope (site/building/segment/asset)
ResponseProposal 1---N Approval
ResponseProposal 1---N ExecutionAttempt
All security-sensitive entities/actions 1---N AuditEvent (tamper-evident chain)
```

## 3. Core entities and fields

| Entity | Core fields |
|---|---|
| Organization | id, name, deployment_id, configuration, created_at |
| Site / Building / NetworkSegment | id, parent_id, name, location, timezone, CIDR/VLAN where authorized, status |
| Asset | id, asset_tag, hostname, display_name, type, manufacturer/model/serial, owner, department, criticality, classification, site/location, OS/version, approval/status, notes, last_reviewed_at |
| AssetIdentifierHistory | asset_id, type (IP/MAC/hostname/other), value, observed_from/to, source_id, confidence, status |
| NetworkDevice / Interface | asset_id, vendor/model, management reference, interface name/id, segment, capacity, observed state |
| Collector | id, enrollment identity/certificate reference, site scope, version, status, last_seen, health |
| SourceIntegration | id, collector_id, type/protocol, endpoint metadata, credential reference, scope, config version, health; unique `(collector_id,id)` for ownership FK |
| CollectorBatch (durable inbox) | id, collector_id, source_integration_id, client_batch_id, checksum, schema/config version, record_count, inserted_count, duplicate_count, received_at, committed_at, status, acknowledgement version, created_at, expires_at |
| NormalizedEvent | event_id, collector_batch_id, record_ordinal, source_event_key, occurred_at, collector_received_at, central_received_at, timestamp quality, event_type, source/destination identifiers, ports/protocol, byte/packet counters and sampling metadata where present, site/segment, raw-reference, source_integration_id, protocol/exporter identity, observation domain/source ID, exporter boot epoch, sequence/gap quality, template/schema version, simulation flag, created_at, expires_at |
| EventDeduplication | source_integration_id, source_event_key, normalized_event_id, first_batch_id, first_seen_at, expires_at; one canonical key per logical source record |
| ProcessingWork | id, normalized_event_id, work_type/version, partition_key, status, attempt_count, last_attempt_at, next_attempt_at, lease_owner, lease_until, last_error_code, last_error_at, created_at, completed_at, expires_at |
| Outbox | id, processing_work_id, destination/effect_type, idempotency_key, payload/reference, status, attempt_count, next_attempt_at, lease_owner/lease_until, last_error, created_at, completed_at, expires_at |
| ProcessingAttempt | Not a separate initial table. `ProcessingWork.attempt_count`, last attempt/error and state history/audit capture recovery status. Add an attempt ledger only if audit/diagnostic requirements cannot be met without it. |
| Detection | id, event references, detector/rule/model id and version, rationale, matched indicator, confidence, severity, score, created_at |
| Alert | id, detection/correlation refs, title, source/asset/site, severity, status, assigned_to, created/updated, review disposition |
| Incident / IncidentAlert | case fields, owner, status, severity, timestamps; many-to-many link and audit |
| Evidence | case_id, source reference, file/object reference, hash algorithm/value, collected_by/at, access history |
| ThreatFeed / ThreatIndicator | provider, format, credentials reference, value/type, confidence/reliability, expiry, status, correction history |
| ResponseProposal / Approval / ExecutionAttempt | target, action, scope, duration, proposer, reason, approval policy, approvers, decision/time, idempotency key, result, rollback reference |
| User / Role / Permission / AccessScope / Session | identity-provider issuer+subject, roles, site/resource scopes, status, session and refresh-token hashes/revocation state, authentication/MFA assurance references |
| AuditEvent | sequence, actor, action, target, time, outcome, details reference, previous_hash, event_hash, key/version reference |
| RetentionConfig / PurgeRun | one finite deployment-wide duration, absolute expiry rules, warning history, purge run, record counts/results/check evidence |
| Notification / ReportJob | recipient/channel/template/status/retries/delivery; report type/filter/requester/output reference/expiry |

The application must not persist packet payloads by default. Do not collect
credentials. Any future payload-oriented feature requires separate review and
explicit authorization.

## 4. Durable inbox, work, deduplication, and outbox specification

The following is a logical relational design; physical types, partitioning and
index syntax depend on the selected database. These records are part of the
central authoritative store. `CollectorBatch` deliberately serves as the
durable inbox instead of introducing a duplicate `DurableInbox` entity.

| Entity | Purpose, key and constraints | Important indexes | Lifecycle, transaction and recovery |
|---|---|---|---|
| `CollectorBatch` (durable inbox) | PK `id`; FK `collector_id` -> `Collector`; composite FK `(collector_id, source_integration_id)` -> `SourceIntegration(collector_id,id)`. Unique `(collector_id, client_batch_id)`. Persist immutable checksum, schema/config version, `record_count`, `inserted_count`, `duplicate_count`, receive/commit times, status, and expiry. For a committed batch, `record_count = inserted_count + duplicate_count`; a retry of the same batch returns the original counts. Reuse of same ID with different checksum is a conflict, never an update. | Unique collector/batch; `(status, received_at)` for backlog; `(expires_at)` for purge; `(source_integration_id, received_at)` for source health. | Durable states: `ACCEPTED`, `PROCESSING`, `COMPLETED`, `DEAD_LETTER`, `EXPIRED`. Validation/capacity rejection does not persist a success-shaped batch or partial ACK; return a stable error and preserve it in collector spool for operator resolution. Insert batch + new records + dedup keys + `ProcessingWork` + capacity reservation atomically. On retry return existing committed result; crash before commit rolls back. Retain receipt/status/dedup identity only to global expiry; no permanent tombstones. |
| `NormalizedEvent` | PK `event_id`; FK `collector_batch_id` -> `CollectorBatch`, composite `(collector_batch_id, record_ordinal)` unique; FK source references -> `SourceIntegration`/optional `Asset`. Contains normalized record and provenance, stable source event key, captured/received time and immutable `expires_at`. | `(source_integration_id, occurred_at)`; `(site_id, occurred_at)`; unique `(collector_batch_id, record_ordinal)`; expiry/partition key. | Insert only inside the batch acceptance transaction. Immutable source record; downstream processing references event ID. Event, work and dedup expiry share the event's absolute deadline. If a separate telemetry store is introduced, central inbox/work commit remains authoritative; projection is idempotent and recoverable. |
| `EventDeduplication` | PK may be composite `(source_integration_id, source_event_key)`; FK to `NormalizedEvent` and first `CollectorBatch`. Unique `(source_integration_id, source_event_key)`; source key must be stable from adapter/exporter/epoch/sequence/ordinal or a qualified fingerprint. Reject records for which a safe source key cannot be constructed, or mark explicitly non-deduplicable under a separately approved policy. | Unique canonical key; `(expires_at)` for cleanup; optional `(first_batch_id)`. | Insert in same transaction as event and work. A unique-key conflict resolves to the already committed event and does not create new work. Keep at least through the event expiry/replay acceptance horizon. After expiry, reject stale batch retries rather than reprocess them. |
| `ProcessingWork` | PK `id`; FK `normalized_event_id` -> `NormalizedEvent`; unique `(normalized_event_id, work_type, work_version)` to prevent duplicate logical work. Store partition key, status, attempt count, last attempt, next retry, lease, last error, timestamps and expiry. | `(status, next_attempt_at, partition_key)`; `(lease_until)`; `(expires_at)`; unique event/type/version. | Created atomically with inbox/event/dedup. States: `READY`, `LEASED`, `RETRY_WAIT`, `COMPLETED`, `DEAD_LETTER`, `EXPIRED`. Workers claim using an atomic lease/claim transaction, execute bounded work, and commit detections/alerts plus completion atomically where they share the DB. Detection uniqueness on `(event_id or correlation_key, rule_id, rule_version)` prevents repeated logical findings. Expired leases are reclaimable; failed attempts update retry metadata. At maximum pending age, move to visible `DEAD_LETTER`, not deletion; global expiry eventually purges. |
| `Outbox` | PK `id`; FK `processing_work_id` -> `ProcessingWork`; unique idempotency key scoped to destination/effect. Stores a minimal payload or durable payload reference, destination/effect, status, attempts, next retry, lease, last error and expiry. | `(status, next_attempt_at)`; `(lease_until)`; unique `(destination, idempotency_key)`; `(expires_at)`. | Insert in the same transaction as the domain state that requires the external effect; represent domain-triggered effects as durable work so the FK remains explicit. States: `READY`, `LEASED`, `RETRY_WAIT`, `DELIVERED`, `DEAD_LETTER`, `EXPIRED`. Delivery is at-least-once; use provider idempotency when available. External side effects cannot be made exactly-once by a local DB transaction alone. Retain status/proof only to the global expiry. |
| `ProcessingAttempt` | No separate table initially. `ProcessingWork.attempt_count`, last attempt/error and state history/audit provide operational visibility without unbounded per-retry row growth. | N/A | If a deployment requires immutable per-attempt forensic detail, add a bounded/retained attempt ledger after measuring volume and approving its retention; it is not required for correctness or replay. |

### Atomic batch acceptance and duplicate delivery

For a batch with a valid collector identity and within configured limits, one
central DB transaction:

1. Checks/locks durable capacity reservation and looks up `(collector_id,
   client_batch_id)`.
2. If the batch exists with the same checksum and committed result, returns
   that prior result; if the checksum differs, returns a permanent conflict
   and raises a security/operations signal.
3. If new, validates the entire bounded batch before write and canonicalizes
   repeated source keys within that batch. It then inserts `CollectorBatch`,
   only new normalized records, canonical `EventDeduplication` keys,
   per-new-event `ProcessingWork`, and backlog capacity reservations/counters
   (or equivalent transactional accounting). A unique-key race with another
   batch resolves to the already committed canonical event; it must not create
   second work. Batch acceptance is atomic; a permanent validation error
   rejects the whole batch rather than partially acknowledging it. Already
   seen source records within or across valid batches increment
   `duplicate_count` and are associated with their canonical event; newly
   inserted records increment `inserted_count`.
4. Commits once. Only after successful commit does the API send a TLS-protected
   response containing batch ID, checksum, `record_count`, `inserted_count`,
   `duplicate_count`, durable commit time and a stable acknowledgement ID.
   No success ACK has a rejected-record count because partial batch acceptance
   is not allowed. Permanent validation errors identify offending record
   ordinals in the non-success response; the collector preserves the complete
   batch until its operator-resolution policy is applied.

If the DB transaction fails or the service crashes before commit, the collector
gets no ACK and retries the same batch. If commit succeeds but the service
crashes before sending ACK, retry finds the same batch/checksum and returns
the committed result without creating records or work again. Record-level
unique dedup keys also handle logically repeated events that arrive in
different batches. Checksum mismatch, invalid scope/schema, or capacity
rejection receives a non-success response and is never mistaken for a commit.

This is **at-least-once delivery** (the network may transmit a batch multiple
times), **idempotent ingestion** (repeating the same identified input has the
same durable result), and **exactly-once logical database effects only within
the transactional, deduplicated central database boundary**. Processing
computation itself may execute again after a crash; uniqueness constraints and
transactional state transitions ensure it does not create a second logical
detection/alert. This is not network-level exactly-once delivery. External
notifications or other effects through `Outbox` are at-least-once unless the
destination supports the same idempotency key.

### Backlog capacity and overload contract

Capacity values are deployment configuration derived from measurements, not
fixed product constants. Independently cap pending event count, encoded
storage bytes (including measured index/record overhead), oldest pending age,
per-collector allocation, batch size and dead-letter bytes. Reserve operational
free disk for database recovery, logs and maintenance; the ingestion budget
must not consume that reserve.

Define `warning`, `high-water`, and `critical-water` thresholds from the
approved capacity plan (for example as fractions of configured hard limits);
do not ship unvalidated numerical thresholds. Monitor and alert on:

- pending records and bytes, by work type and collector/source;
- oldest pending age, ready/leased/retry/dead-letter counts;
- arrival rate, processing/commit rate and estimated drain time;
- worker saturation and lease-expiry/retry rate;
- outbox age/failure, database free space, transaction latency and commit
  failures;
- collector spool bytes/age, retries, drops, protocol sequence gaps and ACK
  latency.

At warning, notify operators and sample/project time-to-capacity. At high-water,
reduce batch admission rate and issue a retry-after/deferred response before
committing new batches that would exceed reserved limits. At critical or hard
capacity, reject/defer new batches with an explicit retryable response and
alarm; do not ACK them. The collector retains its spool and retries with
bounded backoff. UDP source exporters cannot be throttled by a central HTTP
response; if collector spool is full, the collector enters a visible
`CAPACITY_EXHAUSTED` state, records socket/drop/sequence-gap evidence where
possible, and signals data-coverage loss.

Do not delete or silently dead-letter acknowledged work to make room. Work
that repeatedly fails moves to `DEAD_LETTER` with reason, event reference,
attempt count and operator alert. Authorized operators inspect the cause and
may correct configuration and request replay, or explicitly mark it
unprocessable with a reason; the record remains subject to global expiry.
Replay uses the same work/event IDs and idempotency constraints. At expiry,
retention purge removes it regardless of incident state or operator preference.

For recovery, measure sustainable processor rate `R` against live arrival rate
`λ`. A backlog of `B` records drains only when `R > λ`, with idealized drain
time `B / (R - λ)`; include reprocessing/DB I/O overhead and safety margin in
load tests. A collector reconnecting with a large backlog receives fair,
bounded admission and retains not-yet-ACKed batches. It must not bypass
capacity controls or monopolize all work slots.

Capacity sizing uses separate outage, processing-deficit and retention
scenarios:

- Collector spool outage records: `B_spool = peak_events_per_second ×
  central_outage_seconds` (or integrate the measured arrival curve where peak
  is transient).
- Central pending records: `B_pending = max over scenarios of cumulative
  arrivals - completed processing`, never below zero; include reconnection
  bursts and processor restart/rebuild time.
- Pending bytes: `B_pending × measured normalized_bytes_per_event × measured
  row/index/queue overhead factor`, then add free-space and recovery reserves.
- Central retained capacity: `average_events_per_second × 86,400 ×
  retention_days × measured stored_bytes_per_event`, plus indexes, replication,
  backups, evidence, growth and free-space reserve. Keep the collector outage
  spool budget separate from central retained storage.

High/critical watermarks and maximum pending age are set from those scenarios,
the approved recovery objective and operator response time. They are not
deduced from the illustrative example and have no universal default.

**Illustrative sizing only (not a CYBNEXIS target):** assume 250 events/s
average, 4x peak (1,000 events/s), an 8-hour central outage, and 1.2 kB
normalized stored bytes/event before index/replica/backup overhead. The
collector-side raw backlog is `1,000 × 28,800 = 28.8 million events`, or
`28.8M × 1.2 kB ≈ 34.6 GB` before spool overhead. If measured central
processing sustains 1,500 events/s after recovery while live input is 250/s,
the ideal backlog drain is `28.8M / (1,500 - 250) = 23,040 seconds`, about
6.4 hours. Actual spool and central storage must additionally include
serialization, indexes, manifests, replication, retention, free-space reserve
and tested throughput; these illustrative values are not configured limits.

## 5. Relationship integrity and event association

- Use stable IDs and source-provided IDs where available; do not associate
  detections to events by sorting position.
- Link each detection to its actual input event(s) or query window.
- Model logical communication edges with time range, source, direction, and
  evidence references. Model physical connections as a separate entity with
  verification source and validity interval.
- Preserve identifier changes as history; collisions create reviewable
  conflicts, not destructive automatic merges.
- Enforce tenant/deployment/site scope in repository/service queries, not only
  in the desktop client.

## 6. API surface (versioned, authenticated)

The future central service should expose a versioned API over TLS. Exact wire
format and framework are technical decisions for architecture approval.

| Resource group | Representative operations |
|---|---|
| Session/identity | OIDC provider discovery/authorization (IdP endpoints), central bearer-token validation and session revoke, current user and scopes; no client secret or desktop-minted credential |
| Sites/segments | List and manage scoped hierarchy; permission-checked |
| Assets | Search/list, detail/history, create/update, CSV preview/import, conflict review/merge |
| Topology | Query logical observations, physical links and provenance, refresh status |
| Collectors | Enroll/revoke, scoped config/version, health/queue/last-seen |
| Ingestion | Authenticated flow/log batch submission; durable commit acknowledgement only after transactional persistence; idempotent batch-status lookup/retry; capacity rejection/defer with retry guidance |
| Events/detections | Permission-scoped search by time/asset/site/type; provenance |
| Alerts | List/detail, assign, disposition, status transitions, link to incident |
| Incidents/evidence | Create/update/assign/link; collect evidence metadata; integrity verification |
| Rules/models | List/configure/test/version/approve; model provenance and feedback |
| Threat intelligence | Feed status/import, indicator query/correction, opt-in lookup history |
| Response | Create proposal, list approvals, approve/reject, execute approved proposal, read confirmed result |
| Audit/reports | Scoped audit search/export; schedule and retrieve permission-filtered reports |
| Retention/health | Global retention setup, expiry warning, purge status; platform/collector health |

### API controls

- Use server-side RBAC and site/resource filtering for every route.
- Validate request size, schema version, timestamps, identifiers, and source
  enrollment. Apply quotas/rate limits to collectors and interactive clients.
- Use collector ID + stable batch ID + checksum and per-record deduplication
  keys for ingestion; return an acknowledgement only after durable commit.
  Retries return the same committed outcome and do not duplicate events or
  detections. Response execution has a separate idempotency key and lifecycle.
- Distinguish retryable transport/service/database failure from permanent
  validation/revocation rejection. A batch is all-or-nothing; a permanent
  rejection returns offending record ordinals/reasons and must not be deleted
  from the collector spool until the operator policy explicitly resolves it.
- Return `2xx` only for a durable committed result (including an already
  committed identical retry); return retryable `429`/`503` with `Retry-After`
  for admission/backlog/database pressure and no ACK; return stable `4xx`
  conflict/validation/revocation results for permanent errors. The collector
  must preserve and surface unresolved permanent-error batches. Status lookup
  can recover an ACK lost after commit.
- Never return secrets. Store credentials in a protected secret store and pass
  references in configuration.
- Audit data exports, sensitive record access, approval decisions, and
  configuration changes.
- Define error codes, retryable/non-retryable outcomes, compatibility policy,
  and API contract tests before implementing connectors.

## 7. Integration adapter contracts

Each adapter must document: product/protocol versions; authorized scope;
read/write permissions; credential lifecycle; data fields and mapping;
poll/receive cadence; rate limits; retries/timeouts; health checks; failure
semantics; privacy disclosures; and test/sandbox availability.

### Initial candidates (subject to survey)

- Flow: IPFIX and NetFlow v9 are design targets, not currently supported
  adapters. Template, exporter identity, sequence/loss, sampling, timestamp,
  dedupe, malformed-data and UDP loss handling requirements are specified in
  [the Java system architecture](system-architecture.md). sFlow is later.
- Logs: RFC 5424 syslog first, with constrained RFC 3164 compatibility and
  explicitly configured UDP/TCP/TLS framing; secure APIs, JSON/CSV and
  authorized Windows/Linux collection are later candidates. No Syslog format
  or transport is supported until the fixtures and qualification gate pass.
- Read-only inventory/topology: DHCP/DNS/directory and SNMP/LLDP/CDP/controller
  APIs where permitted.
- Threat feeds: approved STIX/TAXII or MISP-compatible feeds and CSV.
- Notifications: generic SMTP, approved webhooks/chat, pluggable SMS gateway.
- Firewall/NAC: vendor-neutral adapter; select first product after pilot
  survey. Start with proposals and human approval; execution only via tested,
  narrowly scoped, explicitly authorized adapter.

No particular vendor or law/regulation is assumed until a real pilot is
identified.