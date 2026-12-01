# Phase 4 Step 2: IPFIX Collector Implementation

**Status:** Implemented foundation, not live end-to-end telemetry validation.

## Components

A dedicated `ipfix-collector` Maven process contains:

- configurable UDP listener;
- IPFIX v10 header validation;
- standard and enterprise field specifier parsing;
- template, options-template and data-set parsing;
- per-source/Observation-Domain template isolation;
- bounded template cache and expirations;
- exporter CIDR allowlisting;
- sequence, duplicate, restart and gap diagnostics;
- bounded worker queue;
- AES-GCM encrypted spool;
- mTLS central delivery client;
- explicit REAL provenance.

The collector is passive and never opens a database connection.

## IPFIX support

Supported:

- version 10;
- message length/header validation;
- Template Sets and Options Template Sets;
- Template withdrawal and replacement;
- Data Sets with fixed and variable-length fields;
- enterprise field specifiers;
- source/destination IPv4 and IPv6;
- source/destination port;
- transport protocol;
- packet/byte counters;
- flow timestamps from IEs 150/152;
- sampling IEs 34/35;
- sequence and template diagnostics.

Not implemented:

- NetFlow v9;
- Syslog;
- full Options Template record normalization;
- vendor-specific enterprise IE decoding beyond safe sizing;
- packet capture;
- active scanning or blocking;
- guaranteed exactly-once delivery.

## Configuration

```text
CYBNEXIS_IPFIX_ENABLED=true
CYBNEXIS_IPFIX_BIND_ADDRESS=127.0.0.1
CYBNEXIS_IPFIX_PORT=4739
CYBNEXIS_IPFIX_MAX_DATAGRAM_SIZE=65535
CYBNEXIS_IPFIX_QUEUE_CAPACITY=10000
CYBNEXIS_IPFIX_WORKERS=4
CYBNEXIS_IPFIX_EXPORTER_ALLOWLIST=192.0.2.0/24,2001:db8::/32
CYBNEXIS_IPFIX_TEMPLATE_TTL_MINUTES=60
CYBNEXIS_IPFIX_HEALTH_PORT=<optional-loopback-port, 0 disables>
CYBNEXIS_COLLECTOR_ID=<deployment-registered-collector-id>
CYBNEXIS_DEPLOYMENT_ID=<configured-deployment-id>
CYBNEXIS_CENTRAL_BASE_URL=https://central.example.test:8443
CYBNEXIS_COLLECTOR_TLS_KEYSTORE=/secure/collector.p12
CYBNEXIS_COLLECTOR_TLS_KEYSTORE_PASSWORD=<external-secret>
CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE=/secure/central-trust.p12
CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE_PASSWORD=<external-secret>
CYBNEXIS_IPFIX_SPOOL_DIRECTORY=/var/lib/cybnexis/ipfix-spool
CYBNEXIS_IPFIX_MAX_SPOOL_BYTES=268435456
CYBNEXIS_IPFIX_SPOOL_KEY_HEX=<64-hex-character-AES-256-key>
```

Do not place passwords or private key passwords in source or documentation.
IPFIX UDP source IP allowlisting is not cryptographic exporter authentication.
mTLS authenticates the collector certificate to the central service.

## Reliability and lifecycle guarantees

- A malformed export message is rejected as a whole. Set headers, set lengths,
  template records, unknown template references, and Data Set record
  boundaries are validated before records are published to the delivery spool.
- Fixed-length IPFIX Options Template Data Records advance the IPFIX sequence
  record count. Options Template definitions and regular Data Sets remain
  isolated by exporter source and Observation Domain.
- Template state is bounded per exporter and globally; stale template and
  sequence state expires and is evicted at configured limits.
- Normalized event identity and central deduplication key include export-time
  seconds. Repeated identical datagrams remain replay-safe. Exporter boot epoch
  and representative exporter reset behavior are still deployment-specific
  qualifications and are not claimed here.
- The optional loopback health endpoint `http://127.0.0.1:<health-port>/health/ipfix`
  reports packet, malformed, template, gap, queue, spool, and delivery counters.
  It does not expose credentials or packet contents.
- The spool writes a complete temporary encrypted file, forces the file
  channel, and atomically renames it. An `.enc` record remains until the central
  response is a valid accepted-or-duplicate acknowledgment that matches its
  batch ID and SHA-256 checksum. A corrupt encrypted record is quarantined with
  `.corrupt`; it is not silently deleted or retried.
- The implementation provides at-least-once delivery with central
  deduplication, not exactly-once delivery. Crash timing, filesystem fsync
  behavior on every supported host, live outage recovery, and representative
  exporter restart are remaining validation items.

## Boot epoch and restart interpretation

- The collector records IPFIX Information Element 160
  (`systemInitTimeMilliseconds`) as `bootEpochMillis` when the template exports
  it. It is included in normalized event identity and the central
  deduplication key alongside export time, exporter IP, Observation Domain,
  sequence and record tuple.
- If IE 160 is absent, identity uses `unknown-epoch`. Sequence reset and
  export-time change are additional restart signals, not proof of a boot
  epoch. The protocol cannot establish an exact boot epoch from sequence data
  alone.
- Collector restart resets in-memory sequence state. Central deduplication
  remains authoritative for replayed records. Legitimate post-restart records
  are accepted unless their composed identity collides with an existing
  record; exporter boot/sequence policy must be qualified per exporter.

## Health endpoint

Set `CYBNEXIS_IPFIX_HEALTH_PORT` to a positive loopback port. The endpoint is
bound to `127.0.0.1` and serves:

```text
http://127.0.0.1:<health-port>/health/ipfix
```

It exposes counters only, including packet receive/accept/reject/malformed,
template misses, sequence gaps, queue saturation, spool backlog/corruption,
and delivery success/failure. It does not expose tokens, secrets or packet
content. Counters reset with process restart; no monitoring platform or alert
rules are configured by this project.

## Operational validation status

The 201-datagram controlled burst was limited to queue 32/workers 2 and
loopback. It observed 183 queue drops and 17 successful deliveries in 813 ms.
This demonstrates bounded queue behavior, not throughput capacity or
production sizing. CPU/memory, sustained duration, real exporter behavior,
power loss and external monitoring remain NOT RUN or BLOCKED.

## Queue admission and burst behavior

The configured queue is split among worker threads and is enforced per shard.
Messages for one exporter and Observation Domain are sent to the same shard
to preserve processing order. A burst from that exporter/domain can fill that
shard even if another worker shard is idle.

Under queue saturation, `ThreadPoolExecutor.AbortPolicy` rejects the task.
This is explicit packet loss; the collector does not expand the queue or
silently accept the record. Exporters and operators must use UDP pacing and
visible sequence-gap/queue-drop metrics. The spool is for central delivery
retry, not for replaying datagrams rejected before worker admission.

Controlled loopback measurements, queue 32/workers 2:

| Submitted | Pace | Drops | Queue high-water |
|---|---:|---:|---:|
| 21 (1 template + 20 data) | 0 ms | 3 | 16 |
| 51 (1 template + 50 data) | 5 ms | 6 | 16 |
| 101 (1 template + 100 data) | 10 ms | 0 | 2 |

The original 201-packet synthetic burst repeated at 813 ms with 201 received,
18 accepted, 183 rejected/dropped, 17 persisted and 17 successfully delivered.
It submitted one template packet and 200 data packets. Accounting is
`18 accepted + 183 rejected = 201`; the template explains the one packet not
included in `183 + 17`.

This is burst/producer-consumer saturation evidence, not slow-central evidence
or production throughput sizing. Queue limits are not increased blindly.

## Owner-ready real-exporter test setup

No real exporter is currently available in the discovered environment. The
deployment owner must provide and authorize at least one isolated test
exporter. The setup should record:

- Vendor, model, firmware/software version and exporter IP.
- IPFIX v10 support; UDP or another explicitly approved transport.
- Destination collector IP/port, active/template refresh interval, Observation
  Domain ID, template IDs and sampling configuration.
- Boot epoch, system-init-time export and export-time field support.
- Sequence reset, wrap, reboot/process-restart and delayed-replay behavior.
- A firewall-controlled test network or virtualized isolated appliance.
- Written authorization for exporter configuration and representative traffic.
- Approved collector, central-service and MariaDB target identities.

A safe owner run should:

1. Configure a dedicated allowed source CIDR and collector UDP listener.
2. Start the collector with the loopback health endpoint disabled or restricted
   to a management-only loopback address.
3. Capture only sanitized template/header metadata and counters.
4. Generate representative traffic through the exporter.
5. Verify template/data decoding, sequence gaps, REAL provenance, mTLS delivery,
   central persistence, processing state and duplicate replay.
6. Reboot/restart only with owner approval; compare template ID reuse,
   Observation Domain reuse, export time, sequence and boot epoch.
7. Run outage recovery and bounded resource checks without changing MariaDB
   rows or using production exports.

No live exporter, vendor settings or test-device identity should be invented.
The real-exporter stage remains BLOCKED until owner-approved prerequisites exist.

## Central V4 contract

V4 adds:

- provenance;
- collector_id;
- exporter_ip;
- observation_domain_id;
- exporter_sequence;
- ingestion_timestamp;
- collection_metadata.

Existing simulation-origin rows remain readable. V4 backfills legacy rows as
`UNKNOWN` unless `simulation_origin=true`, in which case it backfills
`SIMULATION`. Legacy `false` rows are not silently promoted to REAL.

The central API rejects REAL provenance unless the payload collector ID
matches the mutually authenticated collector identity.

## Central collector route

`POST /api/v1/collector/ipfix/batches`

The route requires an X509 certificate and matching:

- `X-CYBNEXIS-Collector-ID`;
- `X-CYBNEXIS-Deployment-ID`;
- event `collectorId`.

Certificate common name must match the collector ID header.
