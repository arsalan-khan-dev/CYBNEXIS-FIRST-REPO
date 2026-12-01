# CYBNEXIS Phase 4 Batch 13 — Secure Exporter-to-Collector Authentication Feasibility

**Result:** Standards-based feasibility and architecture assessment only  
**Source code, configuration, schema, retained data:** Unchanged  
**REAL ingestion:** Remains disabled and rejected  
**Phase 4 Step 5:** PARTIAL  
**Deployment:** NOT QUALIFIED FOR PILOT DEPLOYMENT

## Executive findings

| Protocol | Current CYBNEXIS ingress | Standards-based authenticated option | Current capability | Future REAL suitability |
|---|---|---|---|---|
| IPFIX | UDP `DatagramSocket`; peer IP and Observation Domain ID are observed/asserted | IPFIX over TLS/TCP or DTLS/UDP, with mutual authentication required by RFC 7011; actual devices and current-version support must be verified | No TCP, TLS or DTLS exporter listener | Technically feasible if exporter credentials are uniquely bound to an owner-approved physical exporter and authenticated-session evidence reaches central authorization |
| NetFlow v9 | UDP `DatagramSocket`; peer IP and Source ID are observed/asserted | No native TLS/DTLS is specified in RFC 3954. Use exporter-endpoint IPsec or an authenticated tunnel, or verified device-specific cryptographic protection | No authenticated exporter transport | Conditional. A tunnel terminating at a gateway proves the gateway/tunnel peer, not necessarily the exporter. Otherwise remain UNKNOWN |
| RFC 5424 Syslog | UDP `DatagramSocket`; peer IP is observed and HOSTNAME is message-supplied | TLS/TCP under RFC 5425; DTLS/UDP under RFC 6012; signed messages under RFC 5848 are an additional end-to-end option | No TCP/TLS/DTLS or signature verification | Technically feasible if sender credentials or signatures are validated and bound to an approved physical source; hostname alone is insufficient |

Encrypted transport by itself does not establish physical-device identity.
TLS, DTLS, IPsec, or a VPN authenticates the endpoint or key holder at the
cryptographic boundary. Physical-source confidence additionally requires
owner-verified inventory, controlled key enrollment, protocol/scope matching,
and a central authorization decision. A compromised exporter can send false
measurements while using its valid identity.

## Existing implementation audit

| Boundary | Source evidence | Verified behavior and limitation |
|---|---|---|
| IPFIX exporter to collector | [IpfixUdpListener](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixUdpListener.java), [IpfixCollectorConfig](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixCollectorConfig.java) | UDP datagrams only. A peer address is observed; Observation Domain ID is parsed from the packet. Neither authenticates the exporter. REAL is rejected by the collector configuration. |
| NetFlow v9 exporter to collector | [NetflowV9UdpListener](../ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9UdpListener.java), [NetflowV9Config](../ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9Config.java) | UDP datagrams only. Peer address and packet Source ID are not cryptographically authenticated. REAL is rejected. |
| Syslog sender to collector | [SyslogUdpListener](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogUdpListener.java), [SyslogConfig](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogConfig.java), [SyslogParser](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogParser.java) | UDP datagrams only. Peer address is observed; RFC 5424 HOSTNAME is message data. The parser does not perform TLS, DTLS or signed-message verification. REAL is rejected. |
| Collector to central | [CentralIngestionClient](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/CentralIngestionClient.java), [production TLS profile](../central-service/src/main/resources/application-prod.yml), [mTLS test profile](../central-service/src/main/resources/application-mtls-test.yml), [IPFIX central controller](../central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorIpfixController.java) | The collector client can load client key and trust stores for HTTPS; the test profile requires client authentication. The production profile defaults TLS to disabled and `client-auth` to `none`, so this source review does not establish an active production mTLS deployment. Collector-route code validates the received X.509 identity against collector/deployment policy. This is separate from upstream exporter authentication. |
| Provenance gate | [TelemetryProvenance](../ipfix-collector/src/main/java/com/cybnexis/collector/TelemetryProvenance.java), [Batch 11 trust-boundary report](./phase4-batch11-provenance-trust-boundary-report.md), [Batch 12 architecture](./phase4-batch12-trusted-exporter-architecture-report.md) | Collectors default to UNKNOWN and reject REAL for current UDP ingress. Central independently rejects REAL. No authenticated exporter transport is currently implemented. |

The collector-to-central certificate proves possession of an authorized
collector credential at that connection. It does not prove which device
previously sent UDP to the collector. No live exporter, mTLS deployment, or
physical device was tested for this assessment.

## Protocol findings

### IPFIX

RFC 7011 Sections 11.1–11.3 specify TLS for TCP and DTLS for UDP/SCTP, and
require mutual authentication when TLS or DTLS is used. Section 11.5 discusses
IP address filtering and dedicated-network protection as fallback controls
when transport authentication is unavailable; those controls do not equal
cryptographic exporter authentication. The standard's transport options
therefore provide a technically viable route without changing IPFIX message
semantics, but the current CYBNEXIS listener remains UDP-only.

Certificate identity must be checked against a centrally approved exporter
registration. RFC 7011 recommends DNS-ID certificate identities and advises
against relying on CN-ID. Device support, certificate behavior, and current
cryptographic-version compatibility remain unverified. RFC 7011's historical
version requirements must not be copied as a modern security baseline:
TLS/DTLS 1.0 and TLS 1.1 have since been deprecated by RFC 8996; use currently
approved versions and suites after device compatibility review.

### NetFlow v9

RFC 3954 Section 10 explicitly says NetFlow v9 imposes no confidentiality,
integrity, or authentication requirements and discusses forged export and
template packets. RFC 3954 describes common UDP deployment and
transport-independent operation, but does not define native TLS or DTLS
exporter authentication. Do not equate SCTP or a changed port with security.

An IPsec ESP association or authenticated network tunnel can protect the
transport path while retaining NetFlow v9 packets. For useful exporter
identity, the cryptographic endpoint should be the exporter itself or an
approved device whose identity is explicitly represented in a centrally
verified gateway attestation. A tunnel terminating at a shared router,
collector host, NAT device, or relay authenticates that termination point,
not every sender behind it. Source-ID and source address remain
corroborating attributes, not proof.

### RFC 5424 Syslog

RFC 5425 defines Syslog over TLS/TCP and certificate-based peer
authentication. A deployment seeking sender authentication must require and
validate client certificates and map the authenticated certificate identity
to the approved sender; the RFC 5424 HOSTNAME field remains message content.
RFC 5425's TCP framing uses octet counting, so the existing datagram listener
and parser are not a TLS implementation.

RFC 6012 defines Syslog over DTLS/UDP, which is a UDP-compatible secure
transport option if supported by both sender and collector. It still requires
peer identity validation, key lifecycle controls, and handling for datagram
loss and replay. RFC 9662 updates Syslog cipher-suite requirements; new
implementations must follow current protocol guidance rather than adopting
obsolete suites.

RFC 5848 defines signed Syslog messages with origin authentication,
integrity, replay resistance, sequencing, and missing-message detection.
This can add message-level evidence beyond hop-by-hop TLS/DTLS, but current
CYBNEXIS does not verify these signatures, and a signing key still must be
securely bound to an owner-verified device. Signatures do not provide
confidentiality.

## Authentication model comparison

See the [protocol authentication comparison](./phase4-batch13-protocol-authentication-comparison.md)
for the model-by-model security and operations matrix.

The recommended direction is a combined design: protocol-native mutual
authentication where available; exporter-endpoint IPsec or a verified
device-specific alternative for NetFlow v9; central exporter registry and
deployment/protocol/scope binding; isolated collection networks as
defense-in-depth; and a central-verifiable, per-message or per-batch evidence
reference. A plain collector-supplied provenance value or exporter identity
field is not evidence.

## Central trust refinement

The [trust architecture](./phase4-batch13-exporter-to-collector-trust-architecture.md)
defines the evidence path and its limits. If authenticated exporter evidence
terminates at a collector, central service otherwise sees only the
collector's assertion. For central authorization to be independently
verifiable, evidence must be cryptographically bound to the telemetry and
verified centrally (for example, source-signed message evidence, central
termination of exporter transport, or a separately approved and
hardware-protected/attested collector evidence component). A collector
certificate alone, ordinary application metadata, or an unverified
certificate fingerprint forwarded in JSON is insufficient.

If that evidence path is not available, the central policy must retain
UNKNOWN (or SIMULATION for known test origin). Central remains the final
authority and must reject unmatched, revoked, expired, ambiguous, downgraded,
or unsupported transport identities.

## Migration and compatibility

The [migration plan](./phase4-batch13-secure-transport-migration-plan.md)
preserves current UDP operation for SIMULATION and UNKNOWN. Secure listeners
must be added as explicit, separately configured endpoints; existing
deployments must not silently switch transport. Legacy collectors remain
unable to submit REAL and should continue to be rejected if they attempt to
do so. Historical REAL records remain unchanged and displayed as legacy
unverified. No schema migration is approved in this assessment.

## Owner decisions and blockers

The [Batch 13 owner decision register](./phase4-batch13-owner-decision-register.md)
records open choices. In particular, owners must decide per protocol whether
device changes, per-device certificates, IPsec/tunnel deployment, central
proof verification, and additional evidence persistence are acceptable.
They must also define approved cryptographic versions, key custody,
revocation response, and which protocols can ever qualify for REAL.

No certificate was generated, no software installed, no service or VM
started, no network/firewall/system setting changed, and no infrastructure
accessed. There was no live exporter authentication, end-to-end integration,
pilot, or production-readiness test. No source, configuration, schema, or
retained-data changes were made.

**Final status:** Secure transport is standards-feasible for IPFIX and
Syslog, and can be overlaid for NetFlow v9, but actual exporter support and
device binding are unknown. REAL remains disabled. Phase 4 Step 5 remains
PARTIAL and deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT.

## Authoritative references

- [RFC 7011 — IPFIX Protocol Specification](https://www.rfc-editor.org/rfc/rfc7011), especially Sections 11.1–11.5.
- [RFC 3954 — Cisco Systems NetFlow Services Export Version 9](https://www.rfc-editor.org/rfc/rfc3954), especially Section 10.
- [RFC 5425 — TLS Transport Mapping for Syslog](https://www.rfc-editor.org/rfc/rfc5425), especially Sections 4–5.
- [RFC 6012 — Datagram Transport Layer Security (DTLS) Transport Mapping for Syslog](https://www.rfc-editor.org/rfc/rfc6012).
- [RFC 9662 — Updates to the TLS Transport Mapping for Syslog](https://www.rfc-editor.org/rfc/rfc9662).
- [RFC 5848 — Signed Syslog Messages](https://www.rfc-editor.org/rfc/rfc5848).
- [RFC 4301 — Security Architecture for the Internet Protocol](https://www.rfc-editor.org/rfc/rfc4301) and [RFC 7296 — IKEv2](https://www.rfc-editor.org/rfc/rfc7296).
- [RFC 8996 — Deprecating TLS 1.0 and TLS 1.1](https://www.rfc-editor.org/rfc/rfc8996) and [RFC 9147 — DTLS 1.3](https://www.rfc-editor.org/rfc/rfc9147).
