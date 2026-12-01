# CYBNEXIS Phase 4 Batch 12 — Trusted Exporter Authorization Architecture

**Status:** Architecture and decision preparation only  
**Code/config/database changes:** None  
**REAL ingestion:** Remains disabled and rejected  
**Phase 4 Step 5:** PARTIAL  
**Deployment:** NOT QUALIFIED FOR PILOT DEPLOYMENT

## Executive decision

Adopt a centrally governed, versioned exporter-authorization registry as the
future source of permission, combined with:

1. A unique collector identity bound to its authenticated client certificate,
   deployment and permitted protocols.
2. A centrally approved physical-exporter inventory entry.
3. An authenticated exporter-to-collector transport identity wherever the
   device and collector support one.
4. Network segmentation, source-scope checks and protocol identity checks as
   additional controls, not substitutes for authentication.
5. Central evaluation of the current authorization revision, validity,
   revocation state and observed transport evidence before setting REAL.
6. An immutable audit trail and a reference from every newly authorized REAL
   event to the policy revision and evidence used.

The current IPFIX, NetFlow v9 and Syslog collector paths receive UDP. They
observe source addresses and protocol identity fields but do not authenticate
the upstream exporter. The Batch 11 service rejects REAL independently of
collector payloads and policy entries. Do not enable REAL until an approved
exporter-authentication design is implemented, deployed and validated.

## Batch 11 source audit

| Area | Source evidence | Finding |
|---|---|---|
| IPFIX collector | [IpfixCollectorConfig](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixCollectorConfig.java), [IpfixUdpListener](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixUdpListener.java) | Missing provenance defaults to UNKNOWN; strict enum parsing rejects unsupported values. The UDP listener uses the datagram peer address for exporter/source identity and writes configured provenance to the event. Configuration rejects REAL even with an exporter CIDR allowlist. |
| NetFlow v9 collector | [NetflowV9Config](../ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9Config.java), [NetflowV9UdpListener](../ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9UdpListener.java) | Same UNKNOWN default and REAL rejection. The peer address and packet Source ID are used for parser/cache identity; the UDP listener writes configured provenance. |
| Syslog collector | [SyslogConfig](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogConfig.java), [SyslogUdpListener](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogUdpListener.java) | Same UNKNOWN default and REAL rejection. The UDP peer address is observed; RFC 5424 hostname is parsed from the message and copied as exporter identity, falling back to the peer address. |
| Collector-to-central authentication | [SecurityConfiguration](../central-service/src/main/java/com/cybnexis/service/auth/SecurityConfiguration.java), collector controllers | Central requires an X.509 client certificate for collector routes. Controllers compare certificate Common Name to the collector header and an allowlist, and match the supplied deployment header to the server's configured deployment. This authenticates/authorizes the collector connection, not the original UDP sender. |
| Central provenance enforcement | [TelemetryProvenancePolicy](../central-service/src/main/java/com/cybnexis/service/api/v1/event/TelemetryProvenancePolicy.java), [CybnexisProperties](../central-service/src/main/java/com/cybnexis/service/config/CybnexisProperties.java) | Missing value resolves to UNKNOWN. Event API REAL and collector-route REAL are rejected. Collector routes require authenticated/payload collector ID, deployment, protocol and provenance to match a configured policy. Configuration validation rejects REAL policies and duplicate collector/protocol entries. |
| Mismatch and deduplication order | [EventIngestionService](../central-service/src/main/java/com/cybnexis/service/event/EventIngestionService.java) | Provenance resolves before duplicate lookup and persistence. Policy mismatch cannot be accepted as a duplicate. |
| Persistence | [V4 provenance migration](../central-service/src/main/resources/db/migration/V4__telemetry_provenance_collection.sql), EventIngestionService | Existing `REAL`, `SIMULATION`, `UNKNOWN` storage remains. `simulation_origin` is derived from SIMULATION. Batch 11 did not modify retained records or schema. |
| Desktop | [CentralProvenance](../src/com/cybnexis/integration/dto/CentralProvenance.java), [NetworkMonitorPanel](../src/com/cybnexis/ui/panels/NetworkMonitorPanel.java), [AlertsPanel](../src/com/cybnexis/ui/panels/AlertsPanel.java), [IncidentsPanel](../src/com/cybnexis/ui/panels/IncidentsPanel.java) | SIMULATION and UNKNOWN are distinct. Historical REAL is explicitly rendered as unverified/legacy; an invalid or absent DTO value maps to UNKNOWN. |
| Tests | [collector provenance tests](../ipfix-collector/src/test/java/com/cybnexis/collector/TelemetryProvenanceConfigTests.java), central provenance policy and ingestion tests | Tests cover null provenance parsing as UNKNOWN, invalid values, all three collector REAL configuration rejections, central API/route REAL rejection, SIMULATION/UNKNOWN preservation, protocol/deployment binding, configured exporter-identity scope mismatch, payload elevation, and rejection before dedup/persistence. Tests do not establish device authenticity or live exporter behavior. |

### Remaining elevation paths found

No external request path in the audited Batch 11 controllers was found that
can promote UNKNOWN or SIMULATION to REAL. Central independently rejects a
REAL request and rejects a REAL policy at configuration validation.

The current controls are still not a future authorization system:

- The existing central policy list is static application configuration. It
  has no policy validity window, revocation status, approval workflow, or
  administrative audit history.
- The currently accepted exporter address/identity fields are collector
  observations or parsed claims, not authenticated exporter credentials.
- Collector identity is extracted from certificate CN and compared to
  configured IDs. The audited route code does not implement a
  certificate-fingerprint-to-exporter binding, certificate revocation
  workflow, or exporter identity protocol.
- Event records do not capture a provenance-policy revision or proof
  reference. New auditable REAL acceptance would need a separate persistence
  design; historical rows must remain untouched.

These are design gaps, not permission to relax the current rejection.

## Trust boundary

```text
Physical source inventory + owner approval
                |
                v
Central exporter registry ---- Central collector registry
          |                             |
          +-------- central policy -----+
                        |
UDP/TLS exporter ---> Collector --mTLS--> Central ingestion
 observed/asserted     authenticated       final decision
 protocol identity     collector ID        deployment/protocol/policy
                                            /validity/revocation/evidence
```

An mTLS handshake proves possession of a client private key accepted by the
server's trust configuration and identifies the client endpoint. Here, that
client is the collector. It does not cryptographically bind a packet
previously received by the collector over UDP to a physical device. A
collector can report a UDP source address or hostname, but those values alone
are not cryptographic proof and a compromised collector can fabricate them.

See the [exporter identity and authorization model](./exporter-identity-authorization-model.md).

## Authorization model assessment

| Model | Security property | Main limitation / spoofing risk | Operations and approvals | Decision |
|---|---|---|---|---|
| A. Centrally managed exporter registry | Explicit owner-approved inventory, deployment/protocol scope and revocation point | Registry matching only compares claims/observations unless transport identity is authenticated | Requires security, device/network and data-owner approval; lifecycle and audit operation | Required control, not sufficient alone |
| B. Collector certificate bound to deployment | Authenticates collector-to-central connection and limits accepted collector IDs | Does not authenticate any exporter-to-collector UDP packet; stolen/compromised collector credential remains potent | PKI and platform owners manage issuance, key custody, rotation, revocation | Required collector control, not exporter proof |
| C. Exporter identity plus source-address verification | Rejects unexpected IDs, IPs, protocol fields and likely misrouting | Source IP and protocol identity fields can be spoofed, reassigned or asserted; not cryptographic identity | Network/device owner maintains inventory and addresses; churn creates operational work | Defense-in-depth only |
| D. Dedicated collection network | Reduces reachability and cross-zone injection; ACLs and anti-spoof controls can reduce source spoofing | A segment is not proof of device identity; misconfiguration, compromised network equipment or an authorized host can still inject | Network/security owner approves isolation, routes, ACLs, source validation and monitoring | Required boundary control, not sufficient alone |
| E. Device-specific cryptographic source verification | Authenticated TLS/DTLS/IPsec peer or device-signed data can bind telemetry to a credential | Feature availability and semantics are vendor/device specific; relays/proxies can change the origin; credential compromise remains possible | PKI/device owners validate support, identity binding, rotation and revocation per device | Strongest evidence where end-to-end binding is actually supported |
| F. Combined defense-in-depth | Joins administrative authority, collector identity, authenticated exporter evidence, observed protocol scope and isolated network | Does not eliminate compromised endpoint, stolen key or false physical inventory; residual risk must be accepted | Cross-owner approval, auditable registry, live negative tests and emergency response | Recommended future architecture |

Protocol facts are bounded by the current implementation: IPFIX is specified
by [RFC 7011](https://www.rfc-editor.org/rfc/rfc7011), NetFlow v9 by the
informational [RFC 3954](https://www.rfc-editor.org/rfc/rfc3954), and the
current project collectors accept these as UDP. Syslog's current collector
also accepts UDP; secure Syslog transport mappings are described by
[RFC 5425](https://www.rfc-editor.org/rfc/rfc5425) (TLS) and
[RFC 6012](https://www.rfc-editor.org/rfc/rfc6012) (DTLS), with cipher-suite
updates in [RFC 9662](https://www.rfc-editor.org/rfc/rfc9662). Standards
availability does not establish support in a particular device or CYBNEXIS
collector.

## Protocol identity summary

| Protocol | Observed/claimed fields | Strong identity if separately implemented and verified | Current assurance |
|---|---|---|---|
| IPFIX | UDP peer address; Observation Domain ID from message; exporter IP derived from peer | Authenticated exporter transport session identity, bound to approved exporter registration and scoped to the collector/session; validate support for the exact exporter and collector | Peer IP observed; Observation Domain ID asserted by packet; no exporter authentication |
| NetFlow v9 | UDP peer address; Source ID from packet; exporter IP derived from peer | Authenticated exporter transport/security association, bound to registration and Source ID | Peer IP observed; Source ID asserted by packet; no exporter authentication |
| RFC 5424 Syslog | UDP peer address; hostname and other header fields parsed from message | TLS/DTLS sender certificate or equivalent authenticated device transport, with sender identity checked against approved registration; account for relays | Peer IP observed; hostname self-declared; current listener has no sender transport identity |

Details and the required verified/asserted/observed distinction are in the
[protocol identity mapping matrix](./protocol-identity-mapping-matrix.md).

## Future REAL decision

REAL must require all of the following, evaluated centrally:

1. The event belongs to a verified operational deployment, not a lab,
   replay, fixture, manual injection or generated-traffic scope.
2. An authorized owner has approved the physical exporter and recorded
   device inventory evidence.
3. The collector presents a valid, non-revoked, uniquely registered
   certificate bound to the same organization/deployment and protocol.
4. The exporter-to-collector source is authenticated by a transport/device
   credential bound to the approved physical exporter. Observed IP, hostname,
   Observation Domain ID or Source ID alone is insufficient.
5. Observed network address and protocol-specific identifiers match the
   current registered scope; ambiguities, relays or mismatches fail closed.
6. The central policy revision is active, within its validity interval and
   approved through the required two-person process.
7. An auditable decision binds the accepted event to the exact policy
   revision and authenticated evidence.

If physical-to-credential binding is unavailable or unverified, the event
must remain UNKNOWN (or SIMULATION if its test origin is known). Current UDP
protocol implementations cannot satisfy this standard.

## Compatibility, data integrity and gates

- Preserve existing event rows and provenance exactly; do not relabel or
  backfill legacy REAL values.
- Continue displaying existing REAL as legacy/unverified.
- Do not add a `VIRTUAL` provenance value. Known virtual/generated/replayed
  test data remains SIMULATION; uncertain source remains UNKNOWN.
- No schema change, code change, service start, database access, certificate
  issuance, network change or synthetic ingestion occurred in Batch 12.
- A future policy registry and event-to-policy evidence reference may need a
  separately reviewed migration. That migration must be additive and must
  not update historical event rows.
- Existing authentication and authorization remain unchanged.

The [owner decision register](./phase4-batch12-owner-decision-register.md)
identifies approvals that block implementation. The
[REAL Provenance Acceptance Standard](./real-provenance-acceptance-standard.md)
is the proposed gate, not an enabled setting.

## Remaining blockers

No approved exporter identity mechanism, physical inventory verification,
governed exporter registry, policy lifecycle/audit facility, authenticated
exporter transport, test network, or owner sign-off is currently evidenced.
There is no live integration or pilot evidence. REAL remains disabled.
