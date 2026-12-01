# Phase 4 Step 3: NetFlow v9 Architecture

**Status:** PARTIAL — implementation foundation and synthetic tests only.

## Protocol boundary

NetFlow v9 is implemented as a separate collector package under
`com.cybnexis.collector.netflowv9`. It does not reuse IPFIX template semantics
or parse NetFlow v9 packets through the IPFIX parser.

Shared infrastructure is limited to:

- source CIDR allowlisting;
- bounded worker queues;
- encrypted spool;
- central mTLS delivery client;
- batch ID/checksum ACK matching;
- bounded metrics;
- REAL provenance payload contract.

Protocol-specific state and parsing:

- 20-byte NetFlow v9 header;
- source IP plus Source ID identity;
- Template FlowSet ID 0;
- Options Template FlowSet ID 1;
- Data FlowSets at IDs >= 256;
- template replacement and withdrawal;
- fixed 16-bit template field type/length entries;
- sequence progression with Source ID scope;
- export-time and uptime metadata.

## Header and packet validation

The parser validates:

- minimum 20-byte header;
- version 9;
- count at least 1;
- FlowSet lengths at least 4;
- FlowSet lengths within the datagram;
- template IDs at least 256;
- template field counts and field bounds;
- Data Set record lengths;
- complete packet consumption.

Unknown templates reject the datagram atomically and increment template-miss
and malformed counters. Valid template and Data Set parsing are not mixed after
one malformed record.

## Template and sequence lifecycle

Templates are scoped by exporter source IP and NetFlow Source ID. The cache has
TTL, per-exporter template limits, exporter-state limits and eviction.
Sequence state is separately scoped and bounded with TTL/capacity eviction.

NetFlow v9 sequence numbers advance independently per packet/exporter/Source
ID. Sequence reset, wrap and gap diagnostics use modular 32-bit arithmetic.
A reset or reboot is `OUT_OF_ORDER_OR_RESTART`, not an exact proof of reboot.

## Delivery

Normalized records use `eventType=NETFLOW_V9_FLOW`, export protocol metadata,
Source ID, export time, uptime and REAL provenance. The dedicated central route
is `/api/v1/collector/netflow-v9/batches`. It enforces the same certificate,
collector ID, deployment ID and batch checksum boundaries as the IPFIX route.

No Flyway migration or database schema change is required. The central event
model already carries collector/exporter, provenance, sequence and collection
metadata; protocol identity is retained in `eventType`,
`collectionMetadata.exportProtocol` and the dedicated route/deduplication key.

## Remaining limitations

- Options Template records are recognized/validated but not normalized.
- Vendor enterprise field decoding is limited to a safe standard subset.
- Variable-length NetFlow v9 fields are not exposed as template fields in the
  v9 fixed template format; padding, vendor lengths and export-specific fields
  require representative exporter fixtures.
- Real exporter behavior, boot epoch, Source ID reset and uptime wrap remain
  NOT RUN until an authorized exporter is available.
- Real MariaDB and real OIDC readback are separate validation gates.
