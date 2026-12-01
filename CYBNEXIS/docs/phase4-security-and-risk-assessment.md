# Phase 4 Network Telemetry Security and Risk Assessment

**Status:** Security design assessment. No collectors or listeners are active.

## 1. Trust boundaries

Phase 4 introduces four trust boundaries:

1. Network device/exporter to collector listener.
2. Collector parser/template state to normalized records.
3. Collector or central ingestion process to central event API.
4. Central event processing to detection, alerts and desktop views.

The central database and administrative APIs remain server-owned. Central
database credentials are never exposed to collectors or desktop clients.
Collector-to-central communication should eventually use mutual TLS and a
collector-specific identity. Initial passive listeners must not expose
administrative commands or direct database access.

## 2. Identified risks

| Risk | Impact | Required control |
|---|---|---|
| UDP source spoofing | False flows/syslog records | Network ACL/firewall, exporter allowlist, passive quality marking |
| UDP flooding | CPU/socket/queue exhaustion | Socket/worker/datagram limits, allowlist, rate limits |
| Oversized datagrams/messages | Memory/CPU exhaustion | Total length and set/body limits before allocation |
| Template poisoning | Misdecoded or fabricated fields | Scope template cache by exporter/source; bounded cache; withdrawal |
| Stale template reuse | Incorrect flow records | Idle expiration, refresh and exporter restart state |
| Unknown IE/field handling | Silent data corruption | Reject/skip only from explicit support matrix |
| Sequence gaps | False lost-count assumptions | Gap metrics and quality flags; never reconstruct missing packets |
| Exporter restart | Cache/sequence misinterpretation | Reset sequence state and require template refresh |
| Duplicate/replay | Duplicate alerts/work | Stable protocol IDs, deduplication and idempotent central writes |
| Syslog sensitive data | Credential/privacy disclosure | Permitlist fields, payload limits, redaction and retention controls |
| TCP framing abuse | Memory/partial-record exhaustion | Maximum frame length, deadlines and connection limits |
| Local spool compromise | Forged or leaked telemetry | Encrypted storage, restricted service account and checksum validation |
| Central API abuse | Event flooding/storage exhaustion | Authentication, permissions, batch limits and per-source rate limits |
| Deployment confusion | Cross-organization records | Server-derived deployment context; never trust client organization IDs |
| Provenance confusion | Simulated data described as real | Explicit provenance field and UNKNOWN fail-safe |
| Parser exceptions | Listener crash/restart loops | Bounded parser, per-message isolation and structured error metrics |

## 3. Exporter trust

The initial allowlist should contain:

- listener/protocol;
- normalized source IP/CIDR or interface;
- exporter ID/Observation Domain/Source ID where available;
- optional collector deployment label;
- template cache limits;
- rate and burst limits;
- sampling assumptions.

Temporary IP allowlisting must be supplemented by network-layer controls.
UDP has no handshake and no application-level sender authentication. A source
IP match can only assert network reachability, not device identity.

Unknown exporters should be:

- counted;
- rejected or quarantined;
- never auto-added to allowlists;
- never granted central API credentials.

## 4. Protocol hardening

### IPFIX and NetFlow v9

- Validate version, byte lengths, set boundaries and count limits first.
- Reject a datagram before allocation if it exceeds protocol and configuration
  limits.
- Scope templates by receiving source and protocol-specific exporter identity.
- Limit total and per-exporter template count, field count and field size.
- Withdraw expired or stale templates.
- Track sequence gaps but do not process missing unknown data as if complete.
- Reject unknown templates in initial implementation.
- Enforce sampling metadata and report unsampled data as unknown quality.

### Syslog

- UDP initial support with source allowlisting.
- RFC 5424 strict PRI/version/timestamp parsing.
- RFC 3164 compatibility only with explicit timezone and uncertainty metadata.
- TCP later with per-connection frame and rate limits.
- Reject NUL/control sequences where they cannot be safely represented.
- Bound structured data and message size.
- Strip or redact credentials/secrets before persistence by approved policy.

## 5. Network binding and firewall

Bind listeners to explicitly configured addresses. Do not listen on
`0.0.0.0` by default for production.

Example firewall policy:

- allow UDP IPFIX and NetFlow only from authorized exporter CIDRs;
- allow UDP/TCP Syslog only from authorized sender CIDRs;
- deny listeners on unrelated interfaces;
- permit central API only through the existing authenticated network policy;
- rate-limit flood sources at the firewall before application parsing;
- restrict administrative listener configuration to the central administrative
  boundary.

The initial deployment should be one network segment or isolated organization
deployment. Firewall/NAT/packet forwarding changes require operator approval.

## 6. Audit and administrative safety

Record:

- exporter allowlist create/update/remove;
- collector registration/revocation;
- listener bind/port/configuration changes;
- template or protocol policy changes;
- exporter unknown/rejected-rate thresholds;
- retention, spool and credential changes;
- configuration and software versions.

Audit records must identify actor and target without storing bearer tokens,
database passwords or raw packet payloads.

## 7. Prohibited behavior

Phase 4 collection remains passive:

- no active scanning;
- no packet injection;
- no port discovery;
- no route/ACL changes;
- no automatic blocking;
- no disruptive incident response;
- no direct packet capture or payload recording as a default.

## 8. Security acceptance gates

Before a collector step is approved:

- parser fuzz and malformed datagram tests pass;
- template poisoning tests pass;
- flood/rate-limit tests demonstrate bounded resource use;
- unknown exporters are rejected;
- provenance and deduplication tests pass;
- central API authorization remains required;
- no secrets, raw auth headers or sensitive payloads appear in logs;
- deployment isolation and cross-tenant rejection pass;
- rollback disables every listener while preserving simulation and legacy mode.
