# Exporter Identity and Authorization Model

**Proposal only.** Batch 11 enforcement remains unchanged and continues to
reject REAL. This model is not implemented or approved for an operational
deployment.

## Identity terms

| Identity or evidence | Meaning | Authority / verification |
|---|---|---|
| Organization/deployment ID | Tenant and operational boundary in which the source is authorized | Must come from central deployment context; request headers are checked against it, not treated as authoritative by themselves |
| Collector identity | Service receiving exporter telemetry and delivering it to central | Currently derived from an mTLS certificate subject CN and matched to a configured allowlist/header; future model should bind a unique certificate fingerprint/SAN to a centrally managed collector record |
| Exporter identity | Centrally assigned inventory identity for a specific physical exporter | Administrative inventory plus physical/device-owner verification; not the hostname or packet field alone |
| Network source address | Address observed by the receiving collector | Network observation only; can change, be translated, proxied or spoofed depending on path and controls |
| Protocol identity | IPFIX Observation Domain ID, NetFlow v9 Source ID, or Syslog hostname/header identity | Protocol-specific value carried by the sender; useful for mapping, not independently authenticated |
| Transport identity | Peer authenticated by TLS/DTLS/IPsec or a device signature | Cryptographically verified only when the receiving collector validates the peer credential and binds that authenticated session to the event |
| Administrative authorization | Approval to classify one registered exporter/protocol/deployment as operational | Named owner approval, separated from technical observation and collector configuration |
| Provenance evidence | Proof that the event meets REAL acceptance requirements | Must combine approved operational scope, exporter credential binding, collector identity, observed protocol/source data and a current central policy revision |

## Central policy record (future design)

The central service should be the sole final authority. Each active
authorization should resolve unambiguously to a record containing at least:

- Immutable policy ID and monotonically increasing revision.
- Organization/deployment ID.
- Unique collector record and certificate identity (fingerprint and/or
  carefully constrained SAN identity, not only a reusable Common Name).
- Allowed protocol.
- Centrally assigned exporter inventory ID.
- Approved protocol-specific identity values and address scope.
- Authenticated exporter transport identity or device-signature identity,
  including issuing trust and key/certificate identifier.
- Permitted provenance. Until REAL is separately enabled, only SIMULATION
  or UNKNOWN may be configured.
- `valid_from`, `valid_until`, status (`PENDING`, `ACTIVE`, `SUSPENDED`,
  `REVOKED`, `EXPIRED`) and reason.
- Approver identities, approval timestamps, change ticket/reference and
  cryptographic/configuration revision digest.

Use an append-only policy change history. Revocation must create a new
audited revision or status transition; do not erase prior approval evidence.
Policy overlap for the same deployment/collector/protocol/exporter tuple
must be rejected as ambiguous.

The current `cybnexis.telemetry.provenance.policies` YAML list has no expiry,
revocation, workflow, or append-only audit. It can express static
collector/protocol provenance and optional string scopes, but must not be
mistaken for this governed registry.

## Decision flow

1. Central authenticates the collector certificate and resolves its
   registered collector ID and deployment binding.
2. The collector sends normalized event data plus the transport-verification
   result and event-to-session association. The collector's asserted
   provenance is not authoritative.
3. Central selects exactly one active policy by organization/deployment,
   collector certificate identity, protocol and authenticated exporter
   identity. Zero or multiple matches reject.
4. Central verifies policy time bounds/revocation, protocol scope, observed
   peer address and protocol identifiers against the registered source.
5. Central decides provenance. REAL is possible only if the
   [REAL acceptance standard](./real-provenance-acceptance-standard.md) is
   satisfied; otherwise a known test source remains SIMULATION and an
   unresolved source remains UNKNOWN.
6. Central persists the event and the policy revision/evidence reference
   atomically. Any persistence or authorization failure rejects; it must
   not fall back to REAL.
7. Every policy mutation is audited with actor, approval, old/new revision,
   reason, time and affected scope. Suspensions/revocations must take effect
   within an owner-defined, tested propagation bound.

## Administrative separation

- Exporter onboarding requester, approver, PKI issuer and production policy
  operator should be separate roles where staffing permits.
- A two-person approval is required for activation or a material identity,
  scope, deployment or provenance change.
- Central service accounts may evaluate policy but must not self-approve
  entries.
- Policy administration must use an authenticated, authorized control
  plane. Collector payloads, environment variables and deployment headers
  cannot mutate the registry.
- Break-glass suspension is available to designated security/operations
  owners, recorded immediately and reviewed after the incident.

## Required implementation follow-up

A controlled registry with expiry, revocation and immutable audit is not
present in the audited code. A future implementation will likely need an
additive schema migration for registry revisions and a decision reference
for newly accepted REAL events. That proposal must be separately reviewed
for retention, access control, atomicity and rollback. It must not rewrite
historical event rows, change existing user authorization, or enable REAL
before the acceptance tests pass.

Certificate fingerprint binding, authenticated exporter transport
verification, and protocol session-to-event association also require
implementation and negative tests; they are not current capabilities.
