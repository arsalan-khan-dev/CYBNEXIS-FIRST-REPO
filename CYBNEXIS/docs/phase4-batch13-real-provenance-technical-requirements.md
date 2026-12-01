# CYBNEXIS Batch 13 — REAL Provenance Technical Requirements

**Purpose:** Proposed future acceptance gate. This document does not enable REAL.

## Meaning and limits

REAL may mean only that telemetry was received under an approved,
authenticated operational-source authorization policy and that required
origin evidence was validated. It must not imply that an attack is
confirmed, that a sensor is uncompromised, that measurements are accurate,
or that physical identity was proven by a network address.

Known virtual appliances, generated traffic, packet replay, fixtures and
manual test injection remain SIMULATION. If origin or operational enrollment
cannot be verified, use UNKNOWN. Do not add a VIRTUAL provenance value.

## Conjunctive acceptance criteria

Central may set a new event to REAL only after all of the following are true:

1. **Operational deployment:** The organization and deployment are verified,
   active, and explicitly approved for operational collection; the source is
   not a lab, replay, fixture, generated or manually injected test origin.
2. **Physical exporter enrollment:** An authorized owner verifies the
   physical asset and binds its inventory record to a unique cryptographic
   credential. A self-declared name, IP, MAC, Observation Domain ID, Source
   ID, hostname, or collector certificate is not sufficient.
3. **Exporter-to-collector authentication:** The protocol peer or device
   association is cryptographically authenticated and validated against an
   approved identity. A gateway identity does not stand in for a device
   behind it unless an independently validated device attestation binds the
   source.
4. **Collector authentication:** The collector presents a currently valid,
   non-revoked, unique credential bound centrally to the same organization,
   deployment, permitted protocol and collection role.
5. **Evidence binding:** The authenticated exporter identity is bound
   cryptographically to the exact event or canonical batch (including
   protocol context and freshness). Plain JSON metadata from a collector is
   not proof. Central can verify the evidence or has an explicitly approved,
   independently protected and attested evidence component in its trust
   model.
6. **Protocol identity and scope:** IPFIX Observation Domain ID, NetFlow v9
   Source ID, Syslog sender identity, observed address and approved scope
   are consistent and uniquely resolve to the registered exporter. These
   fields corroborate authenticated evidence but do not replace it.
7. **Current authorization:** A unique central policy revision is approved,
   active, within validity, not revoked or suspended, and permits this
   collector/exporter/protocol/deployment/scope tuple and REAL.
8. **Freshness and integrity:** Transport/message replay controls, event
   digest, sequence/freshness limits and integrity checks pass. Duplicate
   suppression alone is not cryptographic anti-replay.
9. **Auditable decision:** Central durably records the policy revision,
   evidence reference, decision time, identity mapping, and result before
   acknowledging acceptance. Audit failure cannot be a success-shaped REAL
   acceptance.
10. **Failure behavior:** Missing, invalid, expired, revoked, stale,
    mismatched, ambiguous, unsupported, downgraded, or unavailable evidence
    yields UNKNOWN or rejection. Known test sources remain SIMULATION.

## Protocol feasibility conditions

| Protocol | Minimum candidate evidence | Still insufficient by itself |
|---|---|---|
| IPFIX | RFC 7011 TLS/DTLS mutual-authenticated exporter peer, validated credential and identity, plus centrally verifiable event/session binding and approved physical enrollment | UDP source IP, Observation Domain ID, collector mTLS, or a certificate fingerprint forwarded by the collector |
| NetFlow v9 | Per-exporter IPsec/tunnel peer credential terminating at the exporter, or vendor-supported device-level cryptographic origin evidence, centrally bound to event and Source ID | Native v9 Source ID, UDP address, shared gateway tunnel, source allowlist, or claim that NetFlow v9 has native TLS/DTLS |
| RFC 5424 Syslog | RFC 5425 TLS client or RFC 6012 DTLS peer identity with sender certificate validation, or verified RFC 5848 signed-message identity; bind the event to approved sender inventory | HOSTNAME, UDP source address, collector mTLS, or TLS terminated at an untrusted relay |

Protocol support in a standard does not establish support by the actual
exporter model or the current CYBNEXIS collector. Every approved combination
requires exact device/firmware qualification and negative tests.

## Explicit non-claims

- Certificate possession does not prove physicality unless enrollment and
  key custody bind the key to a verified physical asset.
- Authenticated source does not prove the event is true or the device
  uncompromised.
- IPsec/VPN protects a path and authenticates a tunnel peer; a shared
  gateway is not automatically an individual exporter.
- Collector-to-central mTLS authenticates the collector, not the earlier
  exporter-to-collector hop.
- REAL does not mean a specific attack is confirmed.

Current CYBNEXIS does not meet these requirements for any of the three
current UDP paths. REAL remains disabled and centrally rejected.
