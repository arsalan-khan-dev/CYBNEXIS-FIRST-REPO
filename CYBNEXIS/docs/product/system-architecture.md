# Proposed Java Desktop System and Component Architecture

**Status:** proposed architecture; no live protocol adapter, durable spool,
central service, or desktop SSO flow is implemented or validated by this
document.

## 1. Direction

Keep CYBNEXIS a Java desktop product. The installed Java desktop client is the
primary operator console; Swing is the current implementation and remains the
default toolkit unless a documented Java-desktop evaluation justifies a
different Java toolkit. For multi-site production, pair it with an
organization-isolated Java central service and explicitly authorized
collectors. This preserves the product identity while moving shared ingestion,
policy, and data ownership out of the desktop process. The current local
application remains useful as a clearly labeled simulation/demo and source of
selected Java domain logic and custom DSA; it is not itself a real collector or
multi-user system.

### Short-term local mode versus production direction

- **Now:** run the existing prototype locally for development/demo. Synthetic
  traffic remains clearly labeled simulated.
- **Future pilot:** install the central service and database on organization
  infrastructure; connect the desktop client and authorized collectors.
- Co-locating client, service, and database on one developer machine may be a
  development topology only. It must not be described as a production
  monitoring deployment.

## 2. Logical system context

```text
Authorized routers/switches/firewalls/DNS/DHCP/servers/identity systems
   | IPFIX/NetFlow, syslog, approved read-only API/export
   v
One or more site collectors
   - source adapters
   - normalization and validation
   - bounded encrypted local spool
   - health reporting and secure forwarding
   |
   | mutually authenticated encrypted connection
   v
Organization central service
   - authentication and authorization
   - asset/site/topology services
   - ingestion and event processing
   - initial deterministic rule detection and alerting
   - threat intelligence
   - incidents, evidence, approvals, audit, reports
   |
   +--> relational management store and event/analytics storage
   +--> evidence/object storage with integrity metadata
   +--> configured SMTP/SMS/chat/SIEM integrations
   ^
   | authenticated API
Installed desktop client (operator workflows)
```

The installed Java desktop client remains the only primary management UI.
Collectors and the central service are supporting Java runtime components, not
a replacement web application. Keep the custom DSA engine in Java and use
individual structures in real workloads only after their correctness,
boundedness, and ownership model pass the criteria in the DSA plan.

All collection sources and actions require explicit organizational
authorization. Collectors do not capture packet contents by default and do not
perform unrestricted scanning.

## 3. Java application and service boundaries

Start with a **modular Java central service (modular monolith)**, not a fleet of
independently deployed microservices. One service process owns the control and
data APIs, authentication/authorization, ingestion, DSA processing workers,
workflow modules and database transactions. Modules communicate through
versioned Java interfaces and in-process calls; asynchronous work crosses
module boundaries through persisted inbox/outbox records. Split a module into
a separately operated service only when measured availability, throughput,
security isolation or independent scaling requires it.

The desktop application is a Java Swing client and presentation layer. It
communicates with the central service over authenticated HTTPS APIs, holds no
database credentials, and does not make authorization decisions authoritative.
Its UI work is isolated from network I/O; it renders source freshness and
simulation/real status. The central service alone owns production database
connections, schema migrations and repository transactions.

Collectors are separately deployable Java processes only where exporter
network reachability, site isolation, local buffering or failure isolation
requires them. A collector contains protocol listeners/adapters, parsing and
validation, bounded memory staging, an encrypted durable spool, health
reporting, and authenticated forwarding. It has no operator UI, broad network
control, or direct central database access. A small installation may colocate
the collector and central service when the authorized network layout permits,
without changing their logical security boundaries.

| Runtime | Owns | Communication |
|---|---|---|
| Java desktop (Swing) | Presentation, local UI preferences, public-client auth flow | Versioned HTTPS/JSON API to central service |
| Java central service | Identity, authorization, configuration, ingestion acceptance, durable records, DSA/detection workers, incidents, audit, retention | Direct Java module interfaces; transactional repositories; persisted inbox/outbox; HTTPS APIs |
| Java site collector | Source listeners, validation, bounded worker queues, durable encrypted spool, bounded delivery pool and delivery status | Device/source protocols; mTLS batch API to central service |
| Relational database / optional telemetry store | Authoritative accepted events, workflow/config/audit state and deduplication records | Accessed only by central service; separate telemetry store only if measured load requires it |

Use explicit versioned contracts for normalized events, collector batches,
configuration, and the external API. Desktop and collector release
compatibility must be checked before upgrades. Concrete HTTP framework,
database engine, schema/migration tool, packaging system and module names are
implementation decisions; select these before coding and record the choice.

## 4. Component responsibilities

| Component | Responsibility | Main boundary |
|---|---|---|
| Desktop client | Dashboard, asset/topology views, alert/incident investigation, approvals, reports, admin workflows | Presentation only; all authorization and validation repeated by server |
| Identity/access service | SSO/MFA integration, local break-glass path, roles, site/resource scopes, sessions | Deny-by-default access; no client-supplied role trusted |
| Organization/config service | Deployment policy, sites, segments, discovery scopes, rules, retention, integration config | Version and audit changes |
| Collector registry | Enrollment, identity, software/config version, health, revoke | Per-collector credentials/certificates and scope |
| Ingestion adapters | Decode flow/log/API/file input; validate source and schema | Preserve source metadata; reject or quarantine malformed data |
| Normalization service | Map sources into versioned common event contracts | Preserve original event reference and transformation version |
| Java DSA processing engine | Apply bounded per-worker event queues, time windows, indexing, priority views and graph traversal where individually qualified | Java implementation; ownership, limits, lifecycle, durable source-of-truth and provenance are explicit |
| Asset/inventory service | Asset identity, ownership, criticality, observed identifiers, conflicts | Do not merge ambiguous devices automatically |
| Topology service | Logical observations and verified physical inventory separately | Mark provenance/confidence; never imply observed flow is physical cabling |
| Detection service | Initial deterministic rules and indicator matching; future model execution behind a separate interface | Initial release does not claim ML detection; every output is a potential finding requiring review |
| Alert/incident service | Lifecycle, ownership, correlation, case records | Enforce scope and state transitions; transactional updates |
| Response proposal/approval service | Create proposals, determine approvers, execute approved adapter call, record result | No execution without required human approval; idempotency and rollback where supported |
| Threat-intelligence service | Feed imports, indicator lifecycle, optional external lookups | External sharing is off until explicitly enabled |
| Evidence/audit service | Evidence hashes, chain-of-custody events, tamper-evident audit | Retention applies; access/export audited |
| Reporting/notification service | Permission-filtered PDF/CSV, schedules, SMTP/SMS/webhooks | Secret-safe templates, retries and delivery status |
| Retention/operations service | Global expiry, purge, backups/health checks | No hold exception; deletion is verifiable and audited |

## 5. Durable event lifecycle and recovery

### Source to collector

1. A flow exporter sends UDP datagrams (initial candidate for IPFIX and
   NetFlow v9); a syslog source uses an explicitly configured candidate
   transport that has passed the protocol qualification gate. UDP does not
   provide application-level acknowledgement or
   backpressure. Collector socket-buffer overflow and sequence gaps are
   measured, but records already lost before receipt cannot be reconstructed.
2. The adapter identifies the configured exporter using the receiving
   listener, source address/transport and protocol-specific observation
   domain. Unknown exporters are rejected or isolated; a source IP alone is
   not treated as strong identity.
3. Parse and validate each complete datagram/message within configured size,
   template, record and rate limits. Malformed or incomplete data is not
   passed as a valid event. Preserve bounded diagnostic metadata and counters;
   never log arbitrary payloads or secrets.
4. Persist validated normalized batches (and only the protocol metadata needed
   for audit/replay) to a local encrypted append-only spool with checksums and
   crash-safe segment/manifest handling. A batch is locally accepted only
   after the configured durable-write boundary succeeds. The exact fsync and
   storage guarantees must be qualified on supported filesystems.

### Collector to central service

5. A bounded delivery pool reads spool batch references (not unbounded payload
   copies) and sends authenticated, idempotent batches over mTLS. Worker count,
   per-worker task-queue capacity, request timeout, per-source in-flight limit
   and retry budget are configured from measured throughput/resource limits.
   The durable spool is the source of truth; task-queue saturation delays
   scheduling, never deletes spool data. Each batch carries collector identity,
   source identity, schema/config version, stable batch ID, record IDs,
   checksums and sequence/quality metadata.
6. The central service validates identity/scope and writes the batch and
   per-record deduplication keys to authoritative durable storage
   transactionally. It returns an application acknowledgement only after the
   durable commit succeeds. A received HTTP request, memory queue enqueue, or
   uncommitted transaction is not an acknowledgement.
7. The collector marks/deletes a spool batch only after a valid acknowledgement
   matching its batch ID/checksum. Timeouts and lost acknowledgements cause
   retry with the same IDs; central deduplication returns the prior committed
   result rather than creating duplicate events. Retention and deletion rules
   also apply to spool copies.
8. A central durable inbox/outbox or equivalent committed work record drives
   downstream processing. Detections, alerts and workflow transitions use
   deterministic idempotency keys and transactional state changes. A bounded
   in-memory custom DSA queue is only a disposable worker buffer: after restart
   it is rebuilt/replayed from durable pending work. Queue saturation stops
   dispatch/claims and raises backpressure; it never silently discards an
   already acknowledged event.

The acknowledgement transaction must have one authoritative durable commit
boundary for the batch, deduplication keys and pending-work record (for example
a database transaction or a separately qualified durable log). If telemetry
is also copied to a high-volume event store, that copy is an idempotent
downstream projection; do not ACK after a non-atomic dual write or before the
authoritative inbox commit.

### Central durable backlog and admission control

- Configure hard pending-event-count, pending-byte, oldest-pending-age,
  per-collector quota, batch-size, and dead-letter limits. Values are selected
  from measured input rates/record sizes, database/index overhead, finite
  retention, outage objective, processor throughput, recovery objective, and
  reserved free disk. No fixed event, byte, or age maximum is asserted here.
- Maintain transactionally safe backlog accounting (or queryable indexed
  states with concurrency-safe capacity reservations) for `ACCEPTED`/
  `READY`/`RETRY_WAIT`/`LEASED`/`DEAD_LETTER` work. Distinguish pending bytes
  from total retained bytes; a committed event is retained data even after its
  processing completes.
- Derive warning, high-water and critical-water thresholds from the approved
  capacity budget. Measure arrival and processing rates, pending rows/bytes by
  source and work type, oldest pending age, estimated time-to-capacity,
  worker saturation, lease expiry, retry rate, dead-letter count/age, outbox
  delay, DB free space/commit latency, collector spool use, ACK latency,
  sequence gaps and source drop counters.
- At warning, page/notify the operations dashboard and estimate remaining
  capacity. At high-water, reduce batch admission, fairly limit high-volume
  collectors and return retryable `429`/`503` with `Retry-After` before
  transaction commit if reservation would exceed configured limits. No ACK is
  sent for a deferred or rejected batch.
- At critical/hard limit, readiness changes to degraded and new submissions
  are rejected before commit. Existing accepted work remains durable. If the
  database is full or a transaction fails, send no success ACK; collectors
  retain/retry their batches. Alert on database-full state, spool exhaustion,
  queue pressure and risk of source UDP loss.
- If detection workers are slower than arrivals, stop claiming new work when
  bounded in-memory dispatch queues fill; durable `ProcessingWork` remains
  pending and backlog alerts fire. Scale only within tested DB/CPU capacity.
  At configured maximum pending age, move repeatedly failing work to
  `DEAD_LETTER`, preserve its event and reason until mandatory expiry, and
  require an authorized operator to inspect/replay or record unprocessable
  disposition. Never free space by deleting acknowledged work.
- A reconnecting collector is admitted under the same per-source quotas,
  fair scheduling, batch-size and backlog-water rules as live traffic. Return
  `Retry-After` so it can pace delivery; its spool remains the authority until
  ACK. Since IPFIX/NetFlow UDP sources cannot be backpressured, any resulting
  loss is a visible coverage incident, not a silently degraded success.
- If storage reaches capacity after previously acknowledged writes, protect
  existing durable state, stop new ACKs, alert operators, recover/expand
  storage or restore according to runbook, then reconcile collector manifests
  and replay missing batches idempotently. Never acknowledge volatile-only
  data or automatically purge retained events to regain capacity.
- Sizing formulas, backlog sizing example, and the global retention lifecycle
  are in [the data model](data-and-api-design.md) and
  [deployment strategy](deployment-strategy.md); all maxima remain
  deployment-specific.

### Backpressure, overflow, and recovery

- Configure queue, spool byte/record, per-event size, age and disk high-water
  limits; expose current and peak use. In-memory queue overflow pauses
  downstream dispatch and alerts, while durable pending work remains available
  for later replay.
- The collector pauses reads/forwarding where the source transport supports
  it. UDP exporters cannot be paused by CYBNEXIS; when local spool capacity is
  exhausted, count and alert each observed drop, retain sequence-gap and
  socket-drop evidence where available, and never claim complete collection.
  Capacity exhaustion policy and operator action are set before production.
- Persist gap ranges/counters and exporter restart/template-reset indicators.
  Report collector disconnect, oldest pending age, retries, dedupe counts,
  spool exhaustion, sequence gaps, malformed input, and central commit errors.
- On collector restart, verify spool segments/checksums and resume unacknowledged
  batches. On service restart, recover committed pending work from the durable
  inbox/outbox. On database failure, do not acknowledge new batches; retain
  collector copies and retry with bounded exponential backoff and jitter.
- If an acknowledged central record is lost during database recovery, this is
  an incident: reconcile from collector batch manifests/checkpoints and replay
  within retention where possible. Measure and alert on unrecoverable gaps.
- Authoritative durable stores are the collector spool until central commit,
  then central event/inbox storage and workflow database. DSA queues, heaps,
  windows, graphs and caches are in-memory derived state and are never the sole
  copy of an accepted event, alert, approval, audit record or investigation.

### Collector delivery concurrency and ordering

- Use a small bounded worker pool, not one global serial sender and not an
  unbounded executor. Worker count and task-queue size are deployment settings
  derived from CPU, TLS/network capacity, DB admission limits and measured
  source load. Pool tasks carry durable batch references; workers load a
  bounded batch from spool immediately before send.
- Partition delivery by stable `source_integration_id` (or
  exporter/observation-domain identity when one integration covers multiple
  exporters). At most one batch per ordering partition is in flight, scheduled
  in increasing local spool sequence. Independent partitions can deliver in
  parallel. This preserves order where it is useful without claiming global
  source order. A stuck partition retries independently and does not block
  others.
- A fair round-robin/deficit scheduler across active partitions prevents a
  high-volume exporter from monopolizing all workers. Apply configurable
  per-source concurrency/rate and central admission limits. A reconnecting
  collector's backlog is drained under the same fairness and high-water rules
  as live input; no priority may bypass capacity reservation.
- Retry transient errors with bounded exponential backoff and jitter, honoring
  `Retry-After`, with a configured maximum delay and visible oldest-age/error
  alert. A request timeout is ambiguous: do not discard or alter IDs; query
  batch status or resend the same batch/checksum. Permanent schema/scope/
  checksum errors go to a visible operator-resolution state, not infinite
  rapid retry. A bounded retry policy never deletes unacknowledged spool data.
- On graceful shutdown, stop assigning tasks, allow in-flight requests up to
  their bounded timeout, persist no volatile delivery state, then exit; any
  unacknowledged batch remains in spool. After crash/restart, reconstruct
  partitions from spool manifests and safely retry.
- Ordering is required for protocol template/sequence interpretation before
  event normalization, and for records within one TCP Syslog connection
  according to the chosen framing. UDP arrival order is not guaranteed.
  Detection may require event-time ordering within a defined window; preserve
  timestamps and use bounded lateness/reordering policy. Most independent
  normalized events and outbox effects can be processed concurrently.
- Custom DSA objects are never shared concurrently unless that specific
  implementation is changed and separately proven thread-safe. Prefer
  single-thread ownership per partition for `CyberQueue`, `SlidingWindow`,
  detector maps, heaps and graph snapshots. Partition copies/state are
  rebuildable from durable events. Immutable event values may be passed
  between workers. No concurrent worker mutates a shared `CyberGraph`,
  `CyberBST`, `CyberTrie`, custom list/stack/heap/queue or sliding window.
  General thread-safety requirements are in the DSA plan.
- In-memory DSA mutation and a relational DB commit are not one atomic
  transaction. Stateful rule workers therefore apply each `ProcessingWork`
  only once per live partition attempt; if the worker fails before its
  detection/work transaction commits, invalidate and rebuild that partition's
  volatile windows/counters from durable events before retry. Alternatively,
  a specifically tested idempotent checkpoint must atomically record the
  processed event watermark. Never retry a failed DB commit against already
  mutated window state without reset/replay. Persisted detections/alerts still
  use unique logical keys, so re-execution cannot duplicate database effects.

### Event processing lifecycle

1. A configured source sends data to an enrolled collector or central adapter.
2. Adapter authenticates/identifies source, checks configured scope, validates
   format and size, timestamps receipt, and retains origin metadata.
3. Normalize into a versioned event envelope; persist raw source reference
   according to global retention and privacy policy.
4. Route normalized real events through a bounded Java processing path. Apply
   explicit admission/cardinality limits around custom DSA structures because
   they are not intrinsically bounded; qualify their exact usage and ownership
   before live use. Preserve event identity and source provenance. Simulation
   uses a separate profile/label and cannot silently enter the production
   stream.
5. Update asset observations and identity-conflict candidates where relevant.
6. Run configured deterministic rules and indicator matching; retain rule
   version, input references, rationale and output time. A future behavioral
   model is not enabled until its separate readiness and rollback gate passes.
7. Correlate findings into potential-threat alerts; no finding is called a
   confirmed attack without analyst investigation.
8. Authorized staff triage and create/assign incidents; evidence collection
   records source, hash, actor, and timestamps.
9. A response proposal follows configured approvals. Only then may a supported
   adapter execute the specific approved action and report confirmed status.
10. Audit each sensitive transition. Retention warnings and eventual expiry
   apply consistently to all stored platform data.

Processing must be idempotent across retries. A collector, service, or
database restart must not silently duplicate alerts or lose queued events.

## 6. Protocol adapter design (proposed; not yet supported)

Detailed field mappings, supported transport modes, message-size limits,
template timeout defaults and exporter compatibility must be selected and
tested against pilot equipment. The design below is not a claim that either
adapter is implemented.

### IPFIX (RFC 7011 family)

- Scope template state by authenticated/configured exporter identity,
  transport session where applicable, and observation domain ID; distinguish
  template IDs within that scope. Reject data sets that reference unknown,
  expired or withdrawn templates; count and expose them for diagnosis rather
  than guessing field layouts.
- Support template refresh/redefinition and explicit withdrawals. Apply
  configurable inactivity expiry (proposed operational default: 30 minutes,
  subject to exporter behavior); refresh the timer when valid template
  messages are observed. On expiry/restart, request/await refresh where the
  transport supports it; UDP exporters may only refresh on their own schedule.
- For UDP, check message and set lengths, record lengths, variable-length
  fields, enterprise fields, template/options-template scope and datagram
  boundaries. Discard a malformed set and do not read beyond its declared
  boundary. A partial datagram is never completed from a later datagram.
  Independently valid sets may be retained only if their ordering and batch
  accounting remain explicit.
- UDP exporter source addresses are not cryptographic authentication. Apply
  source ACLs and isolated listener scope; use an authenticated transport or
  network protection where supported and required by the deployment. Never
  treat an allowed source IP alone as proof against spoofing.
- Track the 32-bit sequence number per exporter/observation domain, using
  modular arithmetic and expected data-record counts. Reordering, restart,
  wraparound and template-only messages must be distinguished as far as
  protocol metadata allows. A gap signals possible loss, not an exact list of
  lost records; expose estimated gap and confidence.
- Record exporter time, export time, system/init time and uptime fields when
  present. Normalize to UTC while retaining raw time, receive time and a
  timestamp-quality flag. Do not silently convert ambiguous or implausible
  timestamps to trusted event time.
- Preserve sampling interval/algorithm and options data when exported. Mark
  sampled counters as estimates; never represent them as exact totals.
- UDP record identity for deduplication uses configured exporter identity,
  observation domain, exporter boot epoch, record sequence and record ordinal
  when these are reliable. Where reliability is insufficient, use a
  documented bounded-window content fingerprint and expose collision/
  deduplication uncertainty; never deduplicate only on five-tuple and time.

### NetFlow v9

- Scope and age templates by configured exporter identity, source ID and
  template ID. Process template/data flowsets only with a valid active
  template; invalidate state on exporter restart/source-ID reset and expose
  unknown-template drops. Do not reuse a template across exporters.
- Refresh template inactivity timers on valid template records. Use a
  configurable expiry (proposed operational default: 30 minutes) and discard
  data records after expiry until a valid template is received; test this
  timeout against the selected exporters and their refresh schedules.
- Track the 32-bit packet sequence per exporter/source ID. Interpret it with
  v9 packet semantics, detect gaps/reordering/reset/wrap, and report possible
  loss rather than inventing missing records.
- Validate version, header length/count, flowset lengths, template field
  count/length and record boundaries. Reject malformed or incomplete flowsets,
  constrain template/field counts and variable memory, and keep bounded
  diagnostic counters.
- UDP exporter source addresses are not cryptographic authentication. Restrict
  listeners to approved exporter networks and use network/transport protections
  where available; source IP allowlisting is not strong exporter identity.
- Normalize `sys_uptime`, UNIX seconds/nanoseconds, first/last switched and
  exporter boot-time context where present. Detect uptime wrap/reboot and
  retain raw values plus quality flags.
- Preserve sampling configuration/options when exported and identify sampled
  counters. Deduplication uses exporter/source ID, boot epoch, packet sequence
  and record ordinal where possible, with the same explicit uncertainty rules
  as IPFIX over UDP.

### Initial Syslog adapter

- Proposed first message profiles are RFC 5424 structured syslog and a
  constrained RFC 3164 compatibility parser. Support UDP and TCP listeners
  only when explicitly configured; prefer TLS-protected syslog (RFC 5425) for
  network sources. TCP framing must be explicit and tested (including
  octet-counting/non-transparent framing where selected). Do not silently
  infer framing, encoding, timezone, or vendor-specific fields.
- Parse PRI/facility/severity, timestamp, hostname, app-name/procid/msgid,
  structured data and message body where available. Preserve original
  timestamp text, receive time, source/listener identity, parser profile and
  parse warnings. RFC 3164 timestamps lack year/timezone; apply configured
  source timezone and mark inferred time quality.
- Bound line/datagram/message size, connections, rates and parser work.
  Truncated, malformed, invalid-encoding and oversized messages are counted
  and quarantined/rejected under a documented policy; body text is sensitive
  input and is escaped/redacted in diagnostics.
- UDP syslog has no application acknowledgement; TCP/TLS receipt confirms
  transport delivery only, not durable CYBNEXIS commit. A source may not retry
  after disconnect. Persist accepted messages into collector spool before
  forwarding, and expose possible transport loss and source health.

### Protocol qualification gate

An adapter is **unsupported** until its implementation passes unit, fixture,
fuzz/boundary, replay, restart, loss/reorder, template-expiry, timestamp,
sampling, malformed-input and performance tests using representative,
authorized exporter/syslog fixtures. Publish exact versions, transports,
fields, limits and known gaps for each qualified adapter.

## 7. Integration and trust boundaries

- Collector-to-central traffic: mutually authenticated TLS or equivalent,
  rotating/revocable identity, narrow enrollment scope.
- Central-to-network-device integration: read-only credentials by default;
  separate narrowly scoped credentials for approved response adapters.
- Desktop client-to-central traffic: OIDC authorization-code flow with PKCE
  using the system browser and authenticated encrypted API; never connect
  directly to the production database or embed a client secret.
- External threat feeds and notifications: explicit endpoint/provider config,
  credential vault, egress policy, request audit, minimal disclosed data.
- Administrative actions: reauthorization on server, explicit confirmation,
  actor/action/target/reason audit.

## 8. Technology evolution options

| Option | Scale/maintainability | Security/performance | Deployment complexity | Reuse |
|---|---|---|---|---|
| Extend one Swing + JDBC process | Lowest deployment effort, but weak for multiple sites/operators; UI, ingestion, and services remain coupled | Desktop cannot safely own shared production credentials, resilient ingestion, or the organization-wide policy boundary | Low initially; poor distributed operation and recovery | Highest immediate reuse, but retains structural limits |
| Java desktop client + central Java service + authorized Java collectors | Best fit for the desktop/Java requirement and multiple sites/operators; clear component boundaries | Server-side authorization, collector isolation, bounded ingestion, and Java DSA integration; requires real integration/load tests | Medium/high: service, database, collector installation and secure operations | Reuse selected Java models, detectors, services, and DSA behind tested interfaces |

**Recommended baseline:** evolve the existing Java code toward a central Java
service plus installed Java desktop client and separately deployable authorized
collectors. Desktop and Java are product constraints. Retain Swing by default;
evaluate another Java desktop toolkit only for evidenced requirements. Select
service framework, collector packaging, and database technologies after
workload and deployment review. Do not preserve direct Swing/JDBC production
coupling simply to avoid refactoring.

## 9. Design constraints and decisions still needing deployment evidence

- Use an API boundary and server-side authorization before remote users or
  collectors are added.
- Keep high-volume flow/event storage separate from transactional management
  data if pilot throughput warrants it; choose concrete storage after workload
  measurement.
- Choose initial source/device adapters only after equipment and identity
  provider survey.
- Choose event/work hard limits, per-collector quotas, high/critical watermarks,
  spool age/size, worker count/queue size, fairness weights, timeout and retry
  policy from the surveyed load and tested recovery objective; none is a
  production default in this specification.
- Choose initial protocol transport, Syslog framing/timezone profiles,
  template/loss limits and spool durability guarantees from representative
  exporter testing.
- Decide supported desktop OS, central/collector Linux distribution, Java
  runtime release, installer format, signing/update channel, and certificate
  enrollment/rotation procedure before pilot packaging.
- Choose OIDC provider and confirm whether SAML is brokered through the
  central identity layer; select OS credential-store support and break-glass
  recovery policy.
- Model migrations and contracts must be versioned. No source schema currently
  provides those capabilities.
- Do not claim performance, availability, or detection accuracy until tested
  against defined workloads.
