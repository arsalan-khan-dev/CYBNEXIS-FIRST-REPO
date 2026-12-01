# Phase 4 Step 4: Syslog Collector Architecture

**Status: PARTIAL — RFC 5424/UDP implementation and synthetic validation only.**

## Protocol boundary

Syslog is implemented under
`com.cybnexis.collector.syslog`; it has a dedicated parser, configuration,
UDP listener, normalized event contract, and application entry point. It does
not parse packets through the IPFIX or NetFlow v9 implementations.

The collector accepts RFC 5424 version 1 over UDP only. It validates PRI
(0–191), timestamp syntax and calendar values, required field separators,
field lengths, UTF-8, structured-data element/parameter syntax, escapes, and
datagram size before producing an event. Invalid input is rejected as a whole;
the parser does not emit partial events. NILVALUE timestamp uses collector
receive time for the required central event timestamp while recording the
fallback and original NILVALUE in collection metadata. Empty MSG is retained
as an empty string.

The accepted UDP message limit is configurable from 1 through 8192 bytes
(default 8192); the listener reads one extra byte to detect oversize datagrams.
The receive queue and per-worker queues are bounded. Queue rejection and
unauthorized or malformed input increment observable counters. The configured
queue capacity is divided among worker shards (default 2048/4); a hot source
shard can saturate before the aggregate capacity is used. There is no
per-source token-bucket rate limiter yet, so burst protection is bounded queue
admission and measurable dropping, not guaranteed lossless ingestion.

## Trust and delivery

- Source IP/CIDR allowlisting uses the existing `ExporterRegistry`. An empty
  list prevents startup when enabled. This is a network filter, **not
  cryptographic exporter authentication**.
- The default bind address is `127.0.0.1`; an operator must explicitly select
  an approved isolated interface for remote senders.
- The listener writes each normalized event to the existing AES-GCM encrypted
  spool before delivery, honors the configured maximum spool bytes, and
  removes the local record only after the central ACK matches batch ID and
  checksum. It retries pending spool records at startup and on a fixed
  10-second schedule.
- Central delivery uses `CentralIngestionClient` and the dedicated
  `/api/v1/collector/syslog/batches` route. HTTPS requires the existing
  configured client key store and trust store. Plain HTTP is permitted by the
  shared client only for loopback tests.
- `/health/syslog` is optional and binds only to `127.0.0.1`; configure
  `CYBNEXIS_SYSLOG_HEALTH_PORT` to enable it. No public health listener is
  created.
- Provenance defaults to `UNKNOWN`. `SIMULATION` is available for synthetic
  traffic and `REAL` must be explicitly configured for approved real input.
  An IP allowlist alone does not justify `REAL`.

The central event uses `sourceKind=SYSLOG`, `eventType=SYSLOG_RFC5424`,
`protocol=UDP`, numeric facility/severity, message, structured-data JSON,
sender IP, hostname (or sender IP when HOSTNAME is NILVALUE), app/process/
message identifiers, RFC timestamp, ingestion timestamp, and provenance.
There is no database migration. Existing event fields and ingestion/detection
pipeline are reused; this collector does not create an alert for every log.
Messages are retained as received within configured bounds; automatic
redaction or secret filtering is not implemented and must be addressed by the
deployment's retention/data-handling approval.

Exact byte-identical datagrams from the same source IP share a deterministic
event/deduplication ID. RFC 5424/UDP provides no universal per-message unique
identifier, so a legitimate repeated identical message can be indistinguishable
from a replay and may deduplicate. This is an explicit limitation, not an
exact-once guarantee.

## Configuration and build

The collector is disabled by default. Configuration:

| Environment variable | Default | Purpose |
|---|---:|---|
| `CYBNEXIS_SYSLOG_ENABLED` | `false` | Enable the listener |
| `CYBNEXIS_SYSLOG_BIND_ADDRESS` | `127.0.0.1` | UDP bind address |
| `CYBNEXIS_SYSLOG_PORT` | `5514` | UDP port |
| `CYBNEXIS_SYSLOG_MAX_DATAGRAM_SIZE` | `8192` | Maximum RFC 5424 bytes |
| `CYBNEXIS_SYSLOG_QUEUE_CAPACITY` | `2048` | Total bounded queue capacity |
| `CYBNEXIS_SYSLOG_WORKERS` | `4` | Single-thread worker shards |
| `CYBNEXIS_SYSLOG_SOURCE_ALLOWLIST` | empty | Comma-separated IPs/CIDRs |
| `CYBNEXIS_SYSLOG_SPOOL_DIRECTORY` | `spool/syslog` | Encrypted spool directory |
| `CYBNEXIS_SYSLOG_MAX_SPOOL_BYTES` | `268435456` | Spool cap |
| `CYBNEXIS_SYSLOG_SPOOL_KEY_HEX` | empty | 32-byte AES key as 64 hex chars |
| `CYBNEXIS_SYSLOG_PROVENANCE` | `UNKNOWN` | `REAL`, `SIMULATION`, or `UNKNOWN` |
| `CYBNEXIS_SYSLOG_HEALTH_PORT` | disabled | Optional loopback health port |

The common delivery settings are `CYBNEXIS_COLLECTOR_ID`,
`CYBNEXIS_DEPLOYMENT_ID`, `CYBNEXIS_CENTRAL_BASE_URL`,
`CYBNEXIS_COLLECTOR_TLS_KEYSTORE`, `CYBNEXIS_COLLECTOR_TLS_KEYSTORE_PASSWORD`,
`CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE`, and
`CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE_PASSWORD`. Do not put secret values in
source control or logs.

Build the separate executable without changing the default IPFIX entry point:

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f .\ipfix-collector\pom.xml -Psyslog package
java -jar .\ipfix-collector\target\cybnexis-ipfix-collector-0.1.0-SNAPSHOT-syslog.jar
```

Default `mvn package` continues to package IPFIX. The profile attaches a
separate `-syslog.jar` artifact.

## Deferred and unverified

- TCP framing, Syslog over TLS, RFC 3164, vendor extensions and automatic
  remediation are not implemented.
- Real vendor/device compatibility, network deployment, central live mTLS,
  MariaDB persistence, and authenticated event readback are not validated.
- Source allowlisting, UDP and short synthetic tests do not establish device
  authentication, production throughput, crash/power-loss durability, or
  production readiness.
