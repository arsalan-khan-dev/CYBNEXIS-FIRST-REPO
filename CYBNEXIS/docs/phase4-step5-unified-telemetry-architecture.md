# Phase 4 Step 5: Unified Telemetry Architecture and Hardening

**Status: PARTIAL.** This is an implementation audit and synthetic hardening
record, not a production qualification or real-device compatibility claim.

## Batch 7 collector deployment hardening (2026-11-27)

Shared local spool directories now coordinate admission, capacity accounting,
temporary/final transitions, quarantine, ACK deletion, and replay snapshots
with an in-JVM lock plus OS-backed Java NIO file locks. Separate processes
must use the same canonical directory, AES key, and configured byte limit.
Lock files and the policy marker are excluded from spool capacity. Directory
locks fail closed after a bounded 10-second acquisition window; process
termination releases OS locks. Replay has a distinct lock and deletes records
only when their bytes still match the replay snapshot.

Six independent-JVM tests cover a capacity-boundary race, concurrent writers,
parallel replay, ACK/replay overlap, killed lock holders, and temporary-file
recovery. They passed on Windows 10/JDK 21.0.12 with local NTFS. Linux/macOS,
NFS/SMB, power-loss directory durability, and cross-host/shared-network
filesystem semantics remain unqualified; do not infer support for those
environments.

The Maven `netflow-v9` profile now produces an executable
`-netflow-v9.jar` whose start class is
`NetflowV9CollectorApplication`, with Windows and POSIX launchers. A smoke
test launched that artifact directly, sent a synthetic template/data pair
over loopback UDP, observed `NETFLOW_V9_FLOW` at a mock central endpoint, and
verified acknowledgement and graceful stop. Default IPFIX and Syslog
artifacts were rebuilt and launched with their disabled-by-default
configuration. This is package-level synthetic evidence only.

See the [Batch 7 hardening report](./phase4-batch7-collector-deployment-hardening-report.md)
for exact test results, artifacts, and remaining qualification limits.

## Batch 6 detection-to-alert lifecycle update (2026-11-27)

The central event worker now evaluates the existing deterministic rules,
persists/finds each event/rule detection, creates/finds its corresponding
alert, and marks both event and processing records PROCESSED in one
transaction. Claim moves both statuses to PROCESSING atomically. Alert-write
failure rolls back detections and completion writes; durable retry recovers
and creates one eventual alert. The existing detection uniqueness constraint
and a row lock serialize the alert lookup without a migration. The alert
table has no unique constraint on detection ID, so MariaDB concurrency remains
unverified.

The alert read model now includes source event record/event IDs, provenance,
and linked incident IDs; incident reads include linked alert IDs. Swing
alert/incident views display these references and navigate to related records.
Investigators still create incidents and explicitly link alerts; automatic
incident correlation has no approved policy and was not implemented.

Batch 6 validation: central complete regression 102 passed, 7 skipped (6
Docker/Testcontainers and 1 opt-in MariaDB); default and Syslog collector
packages each 82/82; full desktop compile using Java 17 source/target and
15 TestSuite groups passed, with the optional repository DB test skipped.
See the [lifecycle validation report](./phase4-batch6-lifecycle-validation-report.md).
This synthetic evidence does not change the overall PARTIAL status or qualify
live mTLS, MariaDB alert-lock concurrency, OIDC readback, real exporters, or
production operation.

## Batch 4 implementation and validation (2026-11-27)

The read-model and desktop investigation-context remediation is implemented.
It uses the existing event schema and adds no migration.

| Field group | Batch 4 read behavior |
|---|---|
| Common event fields and provenance | Existing event response fields remain unchanged; provenance continues as REAL, SIMULATION, or UNKNOWN. |
| IPFIX | Typed context only for `NETWORK_FLOW` + `IPFIX_FLOW`; includes persisted exporter identity/address, observation domain, sequence, interface/sampling metadata, and allowlisted export/quality metadata. |
| NetFlow v9 | Typed context only for `NETWORK_FLOW` + exact `NETFLOW_V9_FLOW`; includes persisted exporter identity/address, Source ID (existing observation-domain column), sequence, interface/sampling metadata, and allowlisted export time/uptime metadata. Templates and raw datagrams remain unavailable. |
| Syslog | Typed context only for `SYSLOG` + `SYSLOG_RFC5424`; includes stored message, facility, original protocol severity, structured attributes, and available hostname/app/process/message/original timestamp/fallback metadata. Message and structured data are redacted for secret-like values in the read response; stored values are unchanged. |
| Detection/rule assessment | Detection summaries are queried only when the caller has `DETECTION_READ`; queries are deployment-scoped. Detection severity remains distinct from Syslog protocol severity. |
| Missing or mismatched context | `protocolContext` is null/absent for unknown or mismatched identities; missing source fields stay unavailable. No interfaces, templates, raw datagrams, or normalized severity are fabricated. |

The desktop DTO tolerates legacy responses without context and retains typed
context when present. `NetworkMonitorPanel` keeps its compact table and adds
selection-driven, scrollable investigation details with common fields first.
The metadata allowlist excludes arbitrary client-supplied keys from typed
protocol context. Known sensitive keys and secret-like text patterns receive
best-effort response-time redaction; this is not a comprehensive secret
scanner.

Example response fragment:

```json
{
  "eventType": "SYSLOG_RFC5424",
  "provenance": "REAL",
  "protocolContext": {
    "protocol": "SYSLOG_RFC5424",
    "facility": "AUTH",
    "protocolSeverity": "NOTICE",
    "originalMessage": "login accepted; password=[REDACTED]",
    "hostname": "edge-3",
    "structuredData": "{\"user\":\"analyst\",\"apiToken\":\"[REDACTED]\"}"
  },
  "detections": [
    {"ruleCode": "RULE-1", "severity": "HIGH", "score": 0.9}
  ]
}
```

Batch 4 validation: central focused event/read authorization class 10/10;
central full package 95 passed, 7 skipped; default and Syslog collector
packages 82/82 each; desktop Java 17 source/target compilation on JDK 21 and
full TestSuite passed, with its opt-in repository test skipped. One initial
desktop full-suite run had a transient HTTP 401 mapping assertion; two later
full-suite runs passed. Earlier asynchronous central timing failures remain
unresolved despite passing current runs. See the [final validation report](./phase4-step5-final-validation-report.md)
for command details and limitations.

## Batch 4 pre-implementation field audit (2026-11-27)

The schema audit of V3/V4, ingestion request mapping, protocol normalizers,
`CentralEvent`, API response, and Swing adapter found:

| Field group | Persisted today | Read API today | Available without migration |
|---|---|---|---|
| Event ID, source kind/type, original/received/normalized timestamps, endpoints, ports, protocol, packet/byte counts | Yes | Yes, in `CentralEvent` | Yes |
| Provenance, collector ID, exporter IP, event processing status, correlation ID | Yes | Yes | Yes |
| Exporter identity, interface metadata, sampling metadata | Columns exist; collector payloads populate exporter identity and IPFIX sampling, but do not currently populate interface metadata | No before Batch 4; typed context now returns persisted values | Yes for persisted values; absent values remain unavailable |
| IPFIX observation domain and sequence | Yes; `observation_domain_id`, `exporter_sequence` | Yes | Yes |
| IPFIX export time, boot epoch, and quality metadata | Yes inside collector-generated JSON `collection_metadata` | Raw metadata was exposed; now allowlisted typed context is available | Yes when present in stored metadata |
| NetFlow v9 Source ID, sequence, Unix export time, uptime, quality metadata | Yes; Source ID uses `observation_domain_id`, the rest is in `collection_metadata` | Source ID/sequence exposed; metadata now typed and allowlisted | Yes when present in stored metadata; templates/raw datagrams are not persisted |
| Syslog original message, facility, original protocol severity, structured data | Yes; `message`, `syslog_facility`, `syslog_severity`, `structured_attributes` | No before Batch 4; now typed context returns these with response-time secret redaction | Yes |
| Syslog hostname, application, process ID, message ID, original timestamp, timestamp fallback flag | Yes in `collection_metadata` | Raw metadata was exposed; now selected fields are typed | Yes when present |
| Detection severity, rule code, score, matched signature, description, detection time | Yes in `central_detection_results` | Not joined before Batch 4; now returned only with `DETECTION_READ` | Yes, using existing table |
| Normalized event severity independent of Syslog severity | No dedicated event column; detection severity is the available normalized assessment | Not exposed in event API | Only detection severity is available; no value is fabricated |
| Flow input/output interface IDs, retained IPFIX/NetFlow templates, raw protocol datagrams | Not populated/persisted by the current collectors | No | No; not reconstructed |

This confirms the missing read-model fields are already stored except for
items explicitly marked unavailable. Batch 4 therefore requires no schema
migration. See the [Batch 4 validation report](./phase4-step5-final-validation-report.md)
for response-model details and compatibility validation.

## Remediation Batch 3 update (2026-11-26)

The encrypted spool now synchronizes admission and calculates prospective
storage from actual directory file sizes. Relevant storage includes `.enc`,
`.tmp`, and `.corrupt` files. For each candidate, existing target bytes are
subtracted before the actual encrypted record length is added. The encrypted
record length includes AES-GCM nonce and authentication-tag overhead. Restart
and replay recompute usage from disk. Failed writes clean up or quarantine
temporary files; retained quarantined and pending records remain within the
configured limit and are not silently deleted.

The shared metric implementation used by IPFIX, NetFlow v9, and Syslog now
contains fixed-cardinality cumulative counters and gauges:
`deliveryAttempts`, `retryAttempts`, `retryableDeliveryFailures`,
`permanentDeliveryFailures`, `successfulReplayDeliveries`,
`failedReplayDeliveries`, `pendingRetryRecords`, and `spoolStorageBytes`.
Existing `deliveryFailures`, `successfulDeliveries`, backlog bytes, backlog
record count, spool-failure category counters, queue high-water and corrupt-
record counters remain bounded. Direct response classification is: transport
errors and HTTP 408/429/5xx retryable; other non-ACK HTTP responses permanent.
Replay retains its existing scheduled retry behavior.

Validation: complete collector module 82/82 and packages passed; central
suite/package 93 passed with 7 skipped; three repeated async processing
test-class runs passed 8/8. The asynchronous condition is not considered
production-resolved due to earlier intermittent failures and limited evidence.

## Remediation Batch 2 update (2026-11-25)

This section is the current state and supersedes pre-Batch-2 audit statements
below that describe protocol deduplication, NetFlow event-type validation, or
checksum verification as missing.

- Central ingestion derives the deduplication namespace from the trusted route
  (`IPFIX`, `NETFLOW_V9`, `SYSLOG`) or generic Event API, and hashes it with
  deployment, source kind, event type, and event identity. Caller-supplied keys
  alone cannot collapse records across these namespaces. Replay of legacy
  keys remains supported using existing source-kind, event-type, and
  collector-ID-presence constraints. Legacy rows do not record trusted route
  identity, so the historical ingress protocol cannot be proven without a
  migration.
- The NetFlow v9 route accepts only `NETWORK_FLOW` events with the exact
  supported type `NETFLOW_V9_FLOW`; arbitrary `NETFLOW_V9_` prefixes and
  cross-protocol identities are rejected before ingestion.
- All three central collector routes recompute SHA-256 over the submitted
  `events` array before ingestion. The canonical JSON contract is: recursive
  lexicographic object-key ordering, null-valued object fields omitted, array
  order preserved, compact JSON, UTF-8 bytes, SHA-256, 64 hexadecimal
  characters. The batch ID/envelope is not part of the digest. Missing,
  malformed, or mismatched checksums reject the request before persistence.
  Central and collector implementations are tested independently; live
  cross-process HTTPS/mTLS checksum interoperability remains NOT RUN.
- Checksum validity makes no whole-batch transaction guarantee. Each accepted
  event and its processing row remain transactional per event; other semantic
  rejections in a checksum-valid batch may coexist with accepted events.
- Updated collector spool replay upgrades an old checksum only for a
  verifiable legacy one-event envelope whose supplied digest matches the exact
  stored event JSON. It does not repair unverifiable content. Older binaries
  that send the former checksum directly to updated central routes must be
  upgraded before rollout.
- No schema migration, retained database change, account/grant/password
  change, or TLS/authentication policy change was made.

Current validation: 22/22 focused central tests, 26/26 focused collector
tests, 76/76 complete collector tests, and 93/93 executed central tests passed;
7 central integration tests were skipped (6 Docker-dependent and 1 opt-in
MariaDB test). Collector default and Syslog-profile packages and central
package all passed. The previously observed asynchronous central processing
timeout did not recur in the two latest full central invocations, but is not
considered resolved without repeatable stability evidence. Exact commands and
limits are in the [Batch 2 final validation report](./phase4-step5-final-validation-report.md).

### Remaining ordered remediation plan

1. Correct spool byte accounting to use actual encrypted on-disk size and
   define handling for temporary, corrupt, and quarantined records.
2. Add aggregate retry-attempt/retry-failure metrics with consistent
   semantics; never use unbounded source labels.
3. Extend the central read model/API to expose already-persisted
   protocol-specific fields if the owner confirms this is required. Avoid a
   migration unless the existing schema proves insufficient.
4. After owner limits are supplied, implement bounded per-source admission
   and fair scheduling with aggregate throttled counters and bounded overflow
   behavior. Do not select production rates locally.
5. Define readiness and monitoring semantics; keep loopback health non-secret
   and distinguish liveness from central delivery readiness.
6. Re-run focused regressions and complete collector/central suites, then
   perform separately authorized cross-protocol H2/mTLS/MariaDB and real
   exporter testing. Keep Step 5 PARTIAL until blocked acceptance evidence is
   obtained.

## Architecture and trust boundaries

IPFIX, NetFlow v9, and RFC 5424/UDP Syslog remain separate collectors with
protocol-specific parsers and state. They share only bounded UDP admission,
source CIDR allowlisting, the central HTTP client, AES-GCM spool, batch/checksum
acknowledgement, and the common operational counter snapshot. No collector
connects directly to MariaDB.

| Protocol | Exporter/source scope | Central identity |
|---|---|---|
| IPFIX | Source IP + Observation Domain ID | `NETWORK_FLOW` / `IPFIX_FLOW`; IPFIX route |
| NetFlow v9 | Source IP + Source ID | `NETWORK_FLOW` / `NETFLOW_V9_FLOW`; NetFlow v9 route |
| Syslog | Source IP; hostname remains a separate device field | `SYSLOG` / `SYSLOG_RFC5424`; Syslog route |

Flow sequence/template state is independent by protocol and exporter scope.
Syslog has no protocol sequence number. Central ingestion stores all three
protocols in the existing event model; the `eventType`, protocol fields,
exporter/domain metadata and dedicated route retain their identities. No
database migration is required.

The central ingestion service validates records, resolves provenance against
the authenticated collector identity for `REAL`, deduplicates, inserts the
event and processing row transactionally, and offers processing to its bounded
worker queue. Deterministic detection remains limited to explicit event types;
Syslog messages do not automatically become alerts.

Source IP/CIDR allowlisting is a network filter, not cryptographic exporter
authentication. Collector-to-central HTTPS uses configured mTLS material and
the central routes require a registered certificate identity and deployment
identity. The controller tests exercise identity checks, but this Step 5
validation did not perform a live TLS handshake.

## Queue, spool, retry, and acknowledgement

Each listener hashes its exporter/source identity to a fixed number of
single-threaded worker shards. Queues are bounded and divided across shards:

| Protocol | Default total queue | Default workers | Approximate per-shard capacity |
|---|---:|---:|---:|
| IPFIX | 10,000 | 4 | 2,500 |
| NetFlow v9 | 10,000 | 4 | 2,500 |
| Syslog | 2,048 | 4 | 512 |

These are configured implementation defaults, not capacity targets. One
source remains pinned to one shard; a hot source or hash collision can saturate
that shard while other shards have space. Queue limits were not increased.

Each accepted normalized record is encrypted into its bounded local spool
before delivery (Syslog and NetFlow v9 always use it when enabled; IPFIX uses
it when configured). The AES-GCM record remains until the central response
acknowledges the same batch ID and SHA-256 checksum. IPFIX, NetFlow v9, and
Syslog now attempt startup replay and fixed 10-second retry. The NetFlow v9
retry gap was corrected in this step and covered by a loopback 503-to-200
recovery test. This does not establish power-loss durability or actual
central-service availability.

For processes sharing one local spool directory, `.cybnexis-spool.lock`
serializes mutations/accounting and `.cybnexis-spool-replay.lock` serializes
replay. A one-way key fingerprint plus configured cap is stored in
`.cybnexis-spool.policy` to reject inconsistent process configuration; neither
coordination files nor policy metadata count toward the spool cap. The
supported evidence is limited to tested local NTFS file locks; distributed
filesystems and other OS/filesystem combinations require separate
qualification.

IPFIX and NetFlow v9 deduplication keys have distinct current structures:
IPFIX begins with exporter IP and a numeric Observation Domain; NetFlow v9
includes the literal `netflow-v9` scope; Syslog keys use a `syslog-` digest
prefix. No cross-protocol collision was demonstrated. Central ingestion hashes
caller-supplied deduplication keys without independently adding a protocol
namespace, so future adapters must preserve this separation and test it.

## Fairness and per-source rate limiting

No per-source rate limiter or fair scheduler is implemented. A shared
`rateLimitedPackets` counter is exposed and remains zero unless a future limiter
increments it. Rate limiting is therefore distinct from queue saturation in
metrics, but has no active enforcement today.

Do not invent a production rate. Owner decisions are required for per-source
rate, burst, maximum pending records per source, maximum tracked-source state,
idle expiry, and how CIDR-allowlisted but previously unseen source addresses
share a bounded overflow policy.

Owner-ready bounded design:

1. Use a configured token bucket keyed by the approved exporter identity
   (protocol plus source address and, for flows, domain/source ID).
2. Bound bucket state by configured capacity and idle expiry; place unknown or
   overflow identities into a shared bounded bucket so state eviction cannot
   create unlimited new buckets.
3. Use bounded per-source pending queues with a round-robin scheduler and a
   fixed global capacity; reject before enqueue when either approved quota is
   exhausted.
4. Count accepted, throttled, rejected, queue-dropped, and spool-persisted
   records separately. Keep metrics aggregate or bounded-bucket only; do not
   add raw source IP as an unbounded metric label.
5. Require owner-approved rate/burst/queue values and test fairness, memory
   bounds, eviction, and outage recovery before enabling enforcement.

Until those values and the policy are approved, the safe result is the current
bounded queues with visible queue saturation, not an arbitrary limiter.

## Operational observability

Optional health endpoints bind only to `127.0.0.1`:

- IPFIX: `/health/ipfix`
- NetFlow v9: `/health/netflow-v9`
- Syslog: `/health/syslog`

The shared snapshot includes process-running state, current queued records,
queue high-water, received/accepted/rejected, malformed, oversized,
unauthorized, template/sequence diagnostics, queue saturation, rate-limited
count, spool backlog/corruption, delivery successes/failures, and delivery
latency counters. It exposes no credentials or message contents. Health ports
are optional and are not a monitoring deployment.

`centralDeliveryReadiness` is deliberately `NOT_PROBED`: process liveness and
local spool state are observable, but no current central readiness probe or
owner-approved staleness threshold exists. Operators must alert on queue
saturation, spool bytes/age, retry failures, and delivery recency using
deployment-specific thresholds. Do not treat HTTP 200 from these optional
endpoints as proof that central delivery is ready.

Per-source rejection/rate-limit metrics are not exposed. The bounded aggregate
counters avoid metric-cardinality growth; source-level diagnosis currently
requires controlled collector logs or separate bounded audit instrumentation.

## Validation boundary

Synthetic loopback collector tests and mock-central tests validate parser
isolation, bounded admission, outage replay and payload identity. Central H2
tests validate event persistence and processing behavior generally. They do
not prove all three collector routes over live mTLS through MariaDB, real
exporter behavior, OIDC-authorized readback, or deployed monitoring. The
exact evidence and blockers are in the
[Step 5 validation report](./phase4-step5-cross-protocol-validation-report.md)
and [acceptance matrix](./phase4-step5-acceptance-matrix.md).

## Source-level lifecycle trace

The following traces were verified directly in source. The receive queue is
the bounded worker executor queue; after that, collector processing runs
synchronously in one worker thread per shard.

### IPFIX

1. `IpfixUdpListener.receive()` receives into a `maxDatagramSize + 1` buffer,
   increments `datagramsReceived`, rejects oversized or non-allowlisted
   sources, and selects a worker with `workerFor(sourceAddress, datagram)`.
   The worker key is source IP plus the header Observation Domain ID; each
   shard has a bounded `ArrayBlockingQueue` and `AbortPolicy`.
2. `IpfixUdpListener.process()` calls `IpfixParser.parse()`. The parser
   validates headers/Sets, stages templates and records, and commits template
   changes only after the whole message parses. `SequenceTracker.classify()`
   uses source IP plus Observation Domain, detects duplicates/gaps, and the
   listener sends normalized records from `IpfixParser.normalize()` onward.
3. `IpfixUdpListener.deliver()` serializes `IPFIX_FLOW` with
   `NETWORK_FLOW`, exporter IP, Observation Domain, sequence, timestamps,
   collection metadata, and `REAL` provenance. It enqueues the event in
   `EncryptedSpool` before delivery.
4. `CentralIngestionClient.deliver()` posts to
   `/api/v1/collector/ipfix/batches`; it requires a 2xx response with one
   accepted-or-duplicate event, no rejected event, and matching batch ID and
   checksum before the spool entry is acknowledged.

### NetFlow v9

1. `NetflowV9UdpListener.receive()` uses a `maxDatagramSize + 1` buffer,
   source allowlisting, and `worker(source, datagram)`. The shard key is
   source IP plus header Source ID; per-shard queues are bounded.
2. `NetflowV9UdpListener.process()` calls `NetflowV9Parser.parse()`. That
   parser validates the v9 header and FlowSets, stages template updates,
   resolves templates from `NetflowV9TemplateCache`, then commits new
   templates only after full-datagram validation. `NetflowV9SequenceTracker`
   is keyed by source IP plus Source ID; the current sequence diagnostic
   treats next sequence as previous + 1, consistent with packet-sequence
   semantics documented in [RFC 3954](https://www.rfc-editor.org/rfc/rfc3954.html).
   Header `Count` is reconciled with Template Records, Options Template
   Records, and parsed Data Records; it is not compared with the number of
   FlowSets.
3. The listener serializes `NETFLOW_V9_FLOW` with `NETWORK_FLOW`, Source ID,
   exporter identity, sequence/time metadata, and `REAL` provenance; it
   persists to the encrypted spool before delivery.
4. `CentralIngestionClient` posts to
   `/api/v1/collector/netflow-v9/batches`, matching ACK semantics to IPFIX.
   `replaySpool()` runs on startup and every 10 seconds.

### RFC 5424/UDP Syslog

1. `SyslogUdpListener.receive()` reads one extra byte to detect oversize
   datagrams, applies source CIDR allowlisting, and pins source IP to a
   bounded worker shard.
2. `SyslogUdpListener.process()` calls `SyslogParser.parse()`, which validates
   UTF-8, PRI, version, header fields, timestamp, structured data and message
   boundaries before producing a complete `ParsedMessage`. It builds
   `SYSLOG_RFC5424` with `SYSLOG`, UDP, source IP, hostname/device identity,
   facility/severity, message, structured attributes, timestamps and the
   configured `REAL`/`SIMULATION`/`UNKNOWN` provenance.
3. The listener writes the normalized event to `EncryptedSpool` and posts to
   `/api/v1/collector/syslog/batches` using the shared central client. Startup
   and 10-second replay use the same spool/ACK contract.

### Central persistence and processing

All three `Collector*Controller.batch()` methods require a collector
certificate identity, allowlisted collector ID, matching deployment header,
and matching event collector ID; `SecurityConfiguration` restricts
`/api/v1/collector/**` to authenticated callers. The controllers route into
`EventIngestionService.accept(requests, authenticatedCollectorId)`.

The service validates each event, resolves provenance, calculates the
deployment-scoped deduplication key, and calls transactional
`EventRepository.insert()`. That transaction inserts `central_events` and its
`central_event_processing` row together. After persistence, the bounded
`EventProcessingDispatcher.offer()` queues processing; if full,
`recoverAndDispatch()` polls durable QUEUED/expired/retry work every 250 ms.
`process()` claims a lease, executes deterministic rules inside a transaction,
then marks processing/event state PROCESSED. Failures are scheduled as
RETRY_SCHEDULED/FAILED. Detection rules are explicit event-type matches; a
Syslog record is not automatically an alert.

Collectors do not access a database. The source path ends at central HTTP;
database persistence and processing are solely central-service
responsibilities.

## Remediation batch 1 (2026-11-24)

The first two confirmed audit findings are implemented without changing the
database schema, migrations, TLS/authentication, provenance, spool limits, or
retry/acknowledgement contract.

### NetFlow v9 header Count

RFC 3954 Section 5.1 defines `Count` as the total number of records in the
Export Packet: the sum of Options FlowSet records, Template FlowSet records,
and Data FlowSet records. `NetflowV9Parser.parse()` now totals parsed Template
Records, Options Template Records, and Data Records and rejects a mismatch
before applying staged templates or publishing decoded-record metrics.
`NetflowV9Message.dataRecordCount` remains the data-record total; it is not the
header Count or number of FlowSets.

The parser currently validates and counts Options Template Records but does
not retain their definitions or decode Options Data Records. Such data sets
are rejected when their template is unavailable. This is a protocol support
limitation, not a count-validation bypass.

### Spool-admission accounting

`EncryptedSpool.enqueue()` classifies capacity rejection, encryption failure,
temporary-file write failure, disk I/O failure, and other persistence failure.
The three collector listeners increment fixed-cardinality counters for those
categories and retain the broad `deliveryFailures` counter. No per-source
metric state was added. `persistedPackets` increments only after successful spool
admission, and `successfulDeliveries` still increments only after the
existing matching central acknowledgement. Flow `acceptedPackets` now counts
a parsed datagram as accepted only when all its normalized records have been
admitted; one failed admission rejects the datagram and is also counted in the
appropriate per-record spool category. Syslog acceptance similarly follows
successful spool admission. Template-only and duplicate flow datagrams retain
their existing accepted semantics.

Loopback listener tests verify successful accounting and forced capacity
rejection in IPFIX, NetFlow v9, and Syslog. Shared spool tests exercise
capacity, injected encryption failure, temporary write failure, final move
failure, and successful admission.

## Source audit: confirmed results, defects, and limitations

### Confirmed PASS

- Protocol-specific parser and template/sequence state remain isolated.
- Protocol event types, source kind, exporter IP/domain/Source ID, timestamps,
  collector identity, and provenance are serialized and persisted into the
  existing central event columns. No migration is required.
- REAL provenance from a collector is accepted only when payload collector ID
  equals the authenticated collector identity. Syslog retains configured
  provenance; missing central provenance resolves to UNKNOWN.
- Parsers stage complete input before publishing normalized records; the
  central event + processing-row insert is transactional per event.
- Queue admission and central processing queues are bounded. Queue saturation
  at central does not undo durable event insertion; scheduled recovery scans
  durable work.
- Source allowlisting and collector-to-central TLS are separate controls.
  Allowlisting is not device cryptographic authentication.
- No collector database driver/path exists; central service owns persistence.
- Health endpoints bind to loopback and expose counters, not message content
  or credentials.

### Initial audit findings and remediation status

1. **Cross-protocol deduplication** — corrected in Batch 2 with a trusted
   server-side ingestion namespace; a caller-supplied key cannot create
   cross-protocol collisions.
2. **Protocol-aware event read model** — corrected in Batch 4. Typed contexts
   use existing persisted columns and allowlisted metadata; source-kind/event-
   type mismatch yields no context. Detection summaries are gated by
   `DETECTION_READ`. No migration was required.
3. **Retry/replay metrics** — corrected in Batch 3 with bounded, shared
   attempt, retryable/permanent failure, replay success/failure, pending
   backlog, and spool-storage metrics.
4. **Encrypted spool disk-cap accounting** — corrected in Batch 3 using actual
   encrypted/temp/quarantine file sizes and synchronized admission accounting.
   Batch 7 adds cross-process locking and confirms the cap with separate JVMs
   on local NTFS; other filesystems/OSes remain unqualified.
5. **NetFlow v9 event identity** — corrected in Batch 2; only exact
   `NETWORK_FLOW` / `NETFLOW_V9_FLOW` identity is accepted by the route.
6. **Central batch checksum verification** — corrected in Batch 2; central
   recomputes the canonical events-array SHA-256 before ingestion.

These are synthetic/source-level remediation results, not live protocol,
database, or device qualification.

### Design limitations / risks (not observed production failures)

- Shard capacities are partitioned, not shared. A source/domain maps to one
  single-thread worker; synchronous spool I/O and HTTP delivery (15-second
  request timeout) block that worker. One noisy source can saturate its shard
  and hash-colliding sources, even while other shards have capacity. No
  per-source limiter, quota, or fair scheduler exists.
- The `rateLimitedPackets` counter is declared and emitted but never
  incremented. There are no per-source counters, deliberately avoiding
  unbounded metric label cardinality.
- `queueDepth` excludes currently active work; queue high-water is sampled
  after enqueue. There is no active-worker gauge or per-source queue-depth
  metric.
- `/health/{ipfix,netflow-v9,syslog}` is unauthenticated HTTP on loopback.
  It exposes operational counters/backlog sizes but no secrets or payloads.
  Local processes/users can access it; this is not network authentication.
  Endpoints return HTTP 200 without a delivery readiness check; the payload
  labels central readiness `NOT_PROBED`.
- All protocol retries are fixed 10-second replay cycles without backoff,
  retry-age/attempt limits, or permanent-rejection quarantine policy. The
  spool is byte-bounded in intent, but replaying a large backlog serially can
  delay retry completion and contend with worker enqueue operations.
- Collectors send one-event envelopes, but central routes permit up to 100
  events and process each independently. Whole-batch atomicity is not
  guaranteed for future multi-event batches.
- Real mTLS, MariaDB persistence across all routes, and OIDC readback remain
  unverified. Automated test success is not those integration claims.

## Owner decisions

Before implementing fairness, the owner must specify per-source rate and
burst, per-source pending quota, maximum tracked identities, idle eviction,
overflow/unknown-source behavior, and whether throttle is reject, delay or
drop. Before changing retry behavior, specify retry-age/attempt policy and
permanent central validation failure handling. Also approve monitoring
thresholds and central-readiness semantics. Protocol-aware event readback and
server checksum verification have been implemented in earlier remediation
batches; live interoperability remains a separate validation gate.

## Pre-Batch-2 remediation plan (historical)

1. Enforce server-side protocol-scoped deduplication, exact NetFlow v9
   event-type validation, and the approved checksum contract; preserve existing
   identities through an explicit compatibility plan for stored dedup keys.
2. Correct spool byte accounting to use actual encrypted on-disk size and
   define handling for temp/corrupt/quarantined records.
3. Add aggregate retry-attempt/retry-failure metrics with consistent
   semantics; never use unbounded source labels.
4. Extend the central read model/API to expose already-persisted
   protocol-specific fields if approved. **Completed in Batch 4** without a
   migration; the API preserves the existing response fields.
5. After owner limits are supplied, implement a bounded per-source token
   policy and fair scheduling with aggregate throttled counters and bounded
   overflow behavior. Do not select production rates locally.
6. Define readiness and monitoring semantics; keep loopback health non-secret
   and distinguish liveness from central delivery readiness.
7. Re-run focused regressions and complete collector/central suites, then
   perform separately authorized cross-protocol H2/mTLS/MariaDB and real
   exporter testing. Keep Step 5 PARTIAL until blocked acceptance evidence is
   obtained.

## Batch 8 infrastructure boundary (2026-11-27)

The live architecture flow remains implemented only as source and synthetic
evidence. Batch 8 found no approved real exporter, isolated network,
collector/central/MariaDB environment, test PKI, OIDC reader, or restart/test
window. It therefore made no claims for live transport, persistence, detection,
alert readback, or desktop central mode.

The desktop Java 17 source/target compilation and all 15 custom TestSuite
groups passed locally on JDK 21.0.12; the optional DB test was skipped.
Owner provisioning is required before the Batch 8 real-infrastructure
workflow can proceed. See the [Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md).
