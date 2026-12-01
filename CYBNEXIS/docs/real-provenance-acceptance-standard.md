# REAL Provenance Acceptance Standard

**Proposed future standard.** REAL remains disabled. No Batch 11 behavior is
changed by this document.

## Definition

An event may be classified `REAL` only when central service can establish
that it came from a specifically approved physical exporter operating in an
approved production deployment, and can associate the event with valid,
non-revoked exporter authentication and a current central authorization
revision.

This label concerns source class and operational authorization. It does not
mean that the event is malicious, that a detection is correct, or that an
alert is confirmed.

## Mandatory acceptance evidence

All gates below are conjunctive; there is no score or compensating shortcut.

1. **Operational deployment:** The deployment is identified centrally as
   production/operational for the relevant scope. Test, isolated lab,
   staging, replay and training deployments are not eligible.
2. **Physical exporter registration:** Device owner and security/network
   owner approve a unique inventory record. Physical identity and
   production role are verified out of band and evidenced by asset identity,
   responsible owner and change record.
3. **Authenticated exporter origin:** The collector verifies an
   exporter-specific cryptographic credential or device signature, and that
   credential is bound to the registered device. A transport certificate
   identifying a relay does not prove the device behind that relay.
4. **Authenticated collector:** Central validates a unique, current,
   non-revoked collector credential bound to the same deployment and
   permitted protocol. A request header or certificate CN by itself is not
   the complete binding.
5. **Observed scope match:** Collector-observed source address and
   protocol-specific fields match the active registration. They corroborate
   authenticated identity; they do not replace it.
6. **Current authorization:** Exactly one centrally managed policy is
   active and valid at event receipt. It is not suspended, revoked, expired,
   duplicated or ambiguous. Required approvals and audit metadata are
   present.
7. **Trusted path:** Approved network segmentation and anti-spoof/source
   controls are in place and validated. No production trust decision relies
   solely on private addressing or a VLAN.
8. **Auditable decision:** Central records the exact policy revision,
   authenticated peer identity, observed source/protocol identifiers,
   decision time and outcome alongside the new event or in a transactionally
   linked immutable decision record.
9. **Negative qualification:** Tests demonstrate rejection for unknown,
   mismatched, expired, revoked, ambiguous and cross-deployment identities,
   forged source fields, missing exporter authentication, policy changes,
   collector identity mismatch, and replay cases relevant to the chosen
   transport.

Any unavailable, conflicting, stale, untrusted or unverifiable evidence
means REAL is not established. Use SIMULATION when a test origin is known;
otherwise use UNKNOWN.

## Sources that cannot satisfy this standard by themselves

- Collector mTLS certificate (authenticates the collector).
- UDP source IP or port.
- RFC 5424 hostname, app name, structured data or message body.
- IPFIX Observation Domain ID or exporter-reported fields.
- NetFlow v9 Source ID or exporter-reported fields.
- An IP/CIDR allowlist, private VLAN, firewall rule or DNS name.
- Collector local configuration or payload provenance.
- A device inventory entry without live authenticated source binding.

## Current protocol disposition

| Ingress | Current transport/source evidence | REAL eligible now? |
|---|---|---|
| IPFIX | UDP datagram peer address plus asserted Observation Domain ID | No |
| NetFlow v9 | UDP datagram peer address plus asserted Source ID | No |
| RFC 5424 Syslog | UDP datagram peer address plus sender-asserted hostname/header | No |
| Event API | Caller-provided provenance; no exporter transport evidence | No |

For Syslog, standardized TLS/DTLS transport mappings exist, but the
CYBNEXIS listener audited for this batch is UDP-only. A secure transport is
eligible evidence only after the actual sender, receiver, certificate
validation, identity mapping and relay semantics have been implemented and
tested. For IPFIX and NetFlow v9, assess each device's actual transport
security support and the collector's ability to bind authenticated session
identity to each record. Do not infer this from protocol-format compliance.

## Virtual and generated sources

Virtual appliances, packet generators, synthetic fixtures, PCAP/log replay,
manual event injection and controlled test traffic are SIMULATION when that
origin is known. Uncertain origin remains UNKNOWN. A physical appliance
deliberately used for generated testing does not make that test traffic REAL.

## Existing records and schema

Do not update or silently reclassify historical events. Existing legacy
REAL values remain as stored and must continue to be displayed as
unverified. A future implementation should record the policy revision and
decision evidence for newly accepted REAL events. If existing schema cannot
do this safely, propose a separately reviewed additive migration; do not
backfill historical proof.
