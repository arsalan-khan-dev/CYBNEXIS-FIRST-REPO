# Phase 4 Protocol Support Matrix

**Status:** Support boundaries and implementation status. No protocol is
production-qualified by this matrix.

## Initial and deferred support

| Capability | IPFIX initial | NetFlow v9 initial | Syslog initial |
|---|---|---|---|
| Transport | UDP | UDP | UDP RFC 5424 |
| Header validation | Required | Required | RFC parsing validation |
| Exporter identity | Source IP + Sender IP + Observation Domain | Source IP + Source ID | Source IP + hostname |
| Template cache | Required subset | Required subset | Not applicable |
| Options templates | Metadata-only/deferred | Metadata-only/deferred | Not applicable |
| Data sets | Standard IEs first | Standard fields first | PRI/header/structured data |
| Enterprise IEs | Deferred except approved list | Vendor fields deferred | Not applicable |
| Variable-length IEs | Required | Required where used | Message length bounded |
| Sequence tracking | Required | Required | Optional transport sequence; not protocol guaranteed |
| Template expiration | Required | Required | Not applicable |
| Exporter restart | Required | Required | Reconnect/restart handling |
| Sampling metadata | Preserve | Preserve | Not applicable |
| TCP transport | Not initial | Not initial | RFC 6587 framing in later step |
| mTLS | Collector-to-central implemented; qualification partial | Collector-to-central implemented; qualification partial | Central route implemented; live handshake NOT RUN |

## IPFIX

IPFIX uses UDP in the assessment scope and is a template-based protocol.
The initial implementation should require:

- IPFIX version 10.
- 16-byte message header: version, byte length, export time, sequence number
  and observation domain.
- Message length and set boundaries that fit configured limits.
- Template and Options Template set parsing.
- Template definition size, record count and cache limits.
- Template Record and Template Withdrawal handling.
- Data Set decoding with cached template scope and sender identity.
- Standard unsigned, signed, string, octet-array, address, MAC, timestamp and
  variable-length fields needed by approved flow detections.
- UDP checksum/network path diagnostics are not export correctness proof.

### IPFIX lifecycle

Template lifecycles are scoped to exporter identity and Observation Domain.
Withdrawal must remove matching templates immediately. Expiration should occur
on configured idle age and must not remove a template while a bounded grace
period is in use.

An exporter restart should:

- reset sequence tracking rather than silently producing negative gaps;
- mark template cache state as untrusted until refresh;
- reject or quarantine data sets that reference unknown templates;
- refresh templates before resuming normal normalized output;
- emit a restart/gap diagnostic with exporter ID and old/new sequence.

Sequence gaps are quality metadata, not authentication. Packet loss, duplicate
receipt and replay remain indistinguishable at the protocol layer where UDP
and exporter behavior provide insufficient evidence.

### IPFIX variables and unsupported fields

Variable-length IEs and enterprise IEs require strict size validation.
Unsupported IEs must be:

- skipped in an approved fixed-field subset; or
- marked unsupported and excluded from normalized data;
- never fabricated or decoded as a guessed standard field.

Malformed/truncated sets are rejected as a bounded datagram; the parser must
not retain partial records across malformed state.

## NetFlow v9

NetFlow v9 uses template FlowSets and Data FlowSets and identifies an exporter
through source IP and Source ID. Initial support should cover:

- 20-byte header validation.
- version 9.
- export time, sequence number, Source ID and flowset layout.
- Template FlowSets.
- Options Template FlowSets as metadata initially.
- Data FlowSets.
- Template withdrawals and refresh.
- missing-template handling.
- sequence reset/restart handling.

Differences from IPFIX:

| Topic | NetFlow v9 | IPFIX |
|---|---|---|
| Template scope | Source ID/exporter context | Observation Domain/exporter context |
| Header | Version/export time/sequence/Source ID | Version/length/export time/sequence/Observation Domain |
| Options | Options Template FlowSet | Options Template Set |
| Field encoding | Fixed 16-bit template fields | IANA/enterprise Information Elements |
| Timestamp/IETF evolution | Vendor/exporter dependent | Defined IPFIX units and IEs |
| Exporter identification | Source ID | Observation Domain plus exporter identity |

Shared infrastructure is appropriate only below protocol-specific boundaries:

- bounded datagram parser;
- allocator/size guards;
- exporter registry;
- template cache abstraction;
- sequence diagnostics;
- normalized flow record conversion.

Template semantics, header parsing and field conversion must remain
protocol-specific. IPFIX enterprise IEs must not be treated as NetFlow v9 vendor
fields automatically.

## Syslog

### Initial recommendation

- Transport: RFC 5424 over UDP implemented; synthetic validation only.
- Standards: RFC 5424 version 1 parser implemented.
- Compatibility: bounded RFC 3164 parsing in a later compatibility step.
- TCP/TLS: defer until mTLS or TLS configuration and framing tests are
  approved.

RFC 5424 initial fields:

- PRI;
- version;
- ISO-8601 timestamp with timezone;
- hostname;
- app-name;
- procid;
- msgid;
- structured data;
- UTF-8 message.

RFC 3164 compatibility must remain best-effort and must preserve
`timestampUncertain`, missing-year and timezone assumptions as diagnostics.
Hostname, application and source IP are separate identities.

Message size is bounded to 8192 bytes by default and cannot be configured
above 8192 in this implementation. Oversized or invalid UTF-8 messages are
rejected, not truncated.

TCP Syslog framing requires either octet-counting or newline framing selected
by configuration and source policy. TLS and certificate allowlists are
production requirements before exposing TCP/TLS publicly.

The current listener uses the shared encrypted spool and collector-to-central
mTLS client, but only a loopback mock delivery was tested. Real device
compatibility, central TLS handshake, database persistence and monitoring
deployment remain NOT RUN. See the
[Step 4 validation report](./phase4-step4-syslog-validation-report.md).

## Shared protocol capabilities

All adapters require:

- configured maximum datagram/message size;
- allowlist or reject-before-normalize policy;
- bounded state and message payloads; template caches only for flow protocols;
- allocator limits and parser deadlines;
- no unbounded string/field expansion;
- payload hashes and explicit sensitive-data retention controls;
- protocol quality metadata in audit/metrics;
- provenance explicitly set to `REAL` only for admitted allowlisted telemetry;
- unknown or unverified sources set to `UNKNOWN` or rejected.
