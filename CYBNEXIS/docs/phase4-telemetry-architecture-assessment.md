# Phase 4: Network Telemetry Architecture Assessment

**Status:** Assessment and design only. No telemetry collector or application
source change is implemented.

## 1. Existing system summary

CYBNEXIS is a Java Swing desktop application backed by an independent Spring
Boot central service and a separate relational database. Phase 2 provides a
deployment identity, organization context, protected APIs, Flyway migrations,
normalized event persistence and a bounded central processing queue.

### Existing capabilities

- Desktop Java 17 target with `java.net.http.HttpClient`, SwingWorker and
  legacy JDBC workflows.
- Central Java 21 modular monolith with Spring Security and JDK/JWT support.
- Deployment-scoped incident, alert, event and audit persistence.
- `NETWORK_FLOW` and `SYSLOG` normalized event source kinds.
- Event API batch/list/detail operations.
- SHA-256 deduplication keys, event payload hash and unique
  `(deployment_id, deduplication_key)` persistence.
- A database-backed processing state machine with bounded workers, leases,
  retries and stale-work recovery.
- Micrometer counters for processed events, failures and queue saturation.
- A desktop simulation engine; real IPFIX, NetFlow v9 and Syslog listeners do
  not exist.
- Explicit desktop REAL, SIMULATION and UNKNOWN event provenance mapping.

### Existing event ingestion

The central API accepts authenticated `EventRequest` batches and writes
`central_events` plus `central_event_processing`. The event ingestion service
normalizes timestamps, validates flow addresses/ports and enforces a combined
payload limit of 16 KiB.

Important implementation gaps are:

1. `EventRequest` has no explicit telemetry provenance field.
2. `EventIngestionService` always inserts `simulationOrigin=false`, even though
   the API could accept synthetic or future external data.
3. No collector identity, collector certificate, protocol, exporter sequence,
   template cache or packet-loss metadata is represented in the current request.
4. The deduplication key can be supplied by a caller; server canonicalization
   currently creates a hash of it and does not bind it to protocol/exporter
   semantics.
5. `CentralEvent` exposes no exporter interface/template/sequence diagnostics.
6. The in-memory queue is process-local. Database recovery supplies durable
   retries, but scale across collector processes or central instances is not
   yet defined.
7. Event processing has fixed retry backoff and a fixed lease, without
   exponential protocol-delivery retry or dead-letter administration.

## 2. Target architecture

```text
Approved exporters/devices
  +-- IPFIX UDP  ----------------+
  +-- NetFlow v9 UDP ------------+--> Protocol listener/adapters
  +-- Syslog UDP/TCP RFC5424 ----+       |
                                        v
                                  Frame/datagram limits
                                  allowlist and source validation
                                  parser/template state
                                  normalization + quality metadata
                                        |
                                  bounded in-memory queue
                                        |
                                  durable local spool
                                        |
                         authenticated, idempotent batch delivery
                                        |
                         Central ingestion contract (Phase 4)
                                        |
                         central_events + processing work
                                        |
                         bounded detection workers
                                        |
                         alerts / audit / desktop views
```

Collection should be a separate passive-receiver boundary from the central
administrative API. A future collector may be colocated with the central
service initially, but protocol listeners must not expose Spring MVC mutation
routes or direct database access.

## 3. Shared ingestion contract

Protocol adapters should map into a versioned normalized record:

| Field | Purpose |
|---|---|
| Stable record ID | Central/collector idempotency |
| Provenance | `REAL`, `SIMULATION`, or `UNKNOWN` |
| Source kind | `NETWORK_FLOW` or `SYSLOG` |
| Collector/deployment identity | Trust and isolation |
| Exporter identity | Exporter IP plus observation domain/exporter ID |
| Occurred/received/normalized UTC | Clock and ingestion audit |
| Source/destination IP and port | Flow endpoints |
| Protocol and packet/byte counters | Normalized flow metadata |
| Sampling/interface metadata | Quality and interpretation |
| Sequence/template quality | Loss and parser diagnostics |
| Syslog facility/severity/app/host/SD | Syslog metadata |
| Payload hash and bounded raw reference | Integrity, without sensitive payload retention |
| Correlation and batch ID | Delivery tracing |

The normalized API must gain explicit provenance and collection metadata rather
than inferring that a record is real. An unknown provenance field must become
`UNKNOWN`, never `REAL`.

### Isolation and identity

- The central deployment ID remains the organization tenant boundary.
- Client organization headers remain untrusted.
- The collector identity is separate from exporter identity.
- Exporter trust starts as an administrative allowlist by protocol, source IP,
  exporter ID and observation/source ID.
- A source IP is not cryptographic identity. UDP acceptance requires allowlists
  and network controls, while stronger identity is added only by a future
  authenticated collector-to-central channel.
- Collector configuration changes require durable audit records and
  permission checks; no client can alter listeners through untrusted data.

### Queue, persistence and recovery

- Listener threads perform only bounded receive, parsing and queueing.
- Parsing and normalization use bounded executor pools.
- Use separate queues for receive, normalization and delivery.
- Queue saturation must drop only explicitly policy-defined diagnostics or
  reject new batches visibly; validated network records must not disappear
  without a recorded outcome.
- The initial central database remains authoritative for accepted events.
- The collector should use a bounded encrypted local spool as the source of
  truth before central delivery.
- Central deduplication is based on deployment plus collector/exporter/sequence
  or protocol-record IDs. A generic payload hash is a fallback, not proof of
  protocol duplicate identity.
- Central processing remains at-least-once and detection inserts remain
  idempotent.
- Graceful shutdown stops receivers, drains the bounded queue within a
  configured limit, flushes the spool and shuts workers down safely.

## 4. UTC and provenance rules

All normalized timestamps must be `Instant` or ISO-8601 UTC. Adapter-specific
timestamps are converted with a documented clock assumption:

- IPFIX/NetFlow export start/end timestamps use exporter units and system UTC
  offset only after validation.
- RFC 5424 timestamps are parsed with the supplied offset and converted to UTC.
- RFC 3164 timestamps lack a year and timezone; the adapter must use the
  receiver timezone policy and document clock-skew/rollover handling.
- `receivedAt` is the receiver clock and remains independent of the
  exporter/device timestamp.
- `originalTimestamp` and `normalizedTimestamp` remain distinguishable.

Simulation records remain in separate desktop/simulation flows or carry
`SIMULATION` provenance. Phase 4 must not change the desktop's synthetic event
generator or relabel it as real.

## 5. Observability and health

At minimum expose counters/gauges for:

- datagrams/messages received, rejected and malformed;
- parser errors by protocol and bounded error class;
- unknown/missing templates and template refreshes;
- sequence gaps and restarts;
- exporter allowlist rejection;
- queue depth and saturation;
- spool size, oldest spool age and delivery failure;
- accepted, duplicate and rejected central batches;
- processing processed/retry/failed counts;
- collector last-seen per exporter.

Health should distinguish liveness, receiver readiness, central delivery
readiness and database readiness. An individual exporter timeout should not
automatically mark the entire service down if other ingest paths remain healthy.

## 6. Initial implementation strategy

### Implement initially

- A separate UDP IPFIX listener and an initial narrow template subset.
- A separate UDP NetFlow v9 listener only after template-sharing infrastructure
  is proven.
- RFC 5424 Syslog over UDP first and TCP/TLS later.
- Exporter allowlists, template caches, sequence-gap telemetry and normalized
  flow/syslog records.
- Durable central event persistence and bounded delivery.
- Explicit provenance and unknown-field handling.

### Defer

- Packet capture, PCAP, DPI or payload collection.
- Active scanning or host response.
- IPFIX Options Template data conversion beyond an operator-safe subset.
- Enterprise Information Elements not required by approved detection rules.
- TLS Syslog as a first-step implementation until certificate enrollment and
  central/mTLS delivery boundaries are approved.
- Multi-tenant/external collector marketplaces.
- Horizontal collector scheduling and full HA.
- Big-data telemetry stores or streaming brokers until measured load requires
  them.

## 7. Approval decisions

Approval is required for:

- Whether the initial listener is colocated or separately deployed.
- Initial IPFIX enterprise Information Elements and exporter vendors.
- NetFlow v9 field subset and vendor-specific semantics.
- Syslog RFC 5424 TCP/TLS requirements and allowed RFC 3164 compatibility.
- Collector identity and mTLS deployment model.
- Exporter allowlist ownership and configuration audit model.
- Retention, spool encryption and raw-message retention policy.
- Throughput targets and hardware assumptions.

## 8. Performance and scalability assumptions

No Phase 4 throughput has been benchmarked. The initial targets below are
conservative pilot assumptions, not claims of demonstrated capacity.

| Metric | Initial target for qualification | Assumption |
|---|---|---|
| Sustained normalized event intake | 2,000 events/sec per collector | 4-core host, bounded parser, local SSD |
| Burst intake | 5,000 events/sec for 60 seconds | UDP receive/socket and queue telemetry must remain bounded |
| Parsing queue depth | <= 80% of configured capacity | 20% reserve for graceful drain |
| Central delivery batch | 100 events or <= 16 KiB payload | Existing `batch-limit` and payload conventions |
| Central database write acceptance | >= 1,500 events/sec sustained | Isolated MariaDB/MySQL benchmark still required |
| End-to-end accepted-to-processed p95 | < 5 seconds | Warm database, normal worker load |
| Queue saturation | 0 sustained; alert before 80% | Saturation must trigger backpressure and metrics |
| Packet-loss visibility | 100% gap/restartevent diagnostics | Where the protocol exposes sequence metadata |
| Syslog burst | 5,000 messages/sec for 60 seconds | UDP only; no benchmark exists |
| Template cache | <= 10,000 templates/exporter set | Per-deployment exporter and Observation Domain limits |
| Template parse deadline | < 10 ms per datagram | Measured on representative host |

Targets must be revised after a benchmark with representative exporters,
datagrams, database hardware and packet loss. The current central service
has queue capacity 1,000, four workers and 16 KiB payload limits in default
configuration. These values are not evidence of 2,000 events/sec throughput.

### Scaling and saturation behavior

- Increase receiver and worker counts only after CPU, socket and database
  profiling identifies the actual bottleneck.
- Multiple exporters share the receiver but must have per-exporter counters,
  cache limits and burst limits.
- Slow database writes must propagate backpressure to bounded normalization
  queues and delivery workers; they must not grow unbounded memory or delete
  accepted data.
- Template cache growth must be capped and evicted by configured age/count
  policy.
- Syslog floods must be limited by source CIDR and protocol rate before parser
  work.
- Restart recovery must replay only durable accepted work and spool batches.
  Process queues are reconstructable, not authoritative.
