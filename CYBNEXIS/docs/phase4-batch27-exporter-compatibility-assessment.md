# CYBNEXIS Batch 27 — Exporter Compatibility Assessment

**Approved exporter identified:** No  
**Protocol selected for deployment:** None  
**REAL provenance:** BLOCKED

## Available collector protocols

| Protocol | Current listener transport/default | Existing identity control | Qualification |
|---|---|---|---|
| IPFIX | UDP 4739 | Source-CIDR allowlist | No cryptographic exporter authentication; REAL rejected |
| NetFlow v9 | UDP 2055 | Source-CIDR allowlist | No cryptographic exporter authentication; REAL rejected |
| Syslog | UDP 5514 | Source-CIDR allowlist | No cryptographic exporter authentication; REAL rejected |

No collector ports were listening during local host assessment. No university
exporter, firmware, export configuration, template behavior, or test
authorization was supplied, so device compatibility cannot be asserted.

## Conditional first candidate

If the approved device supports it, assess IPFIX over TLS/TCP with mutual
certificate authentication. This is not implemented by the current UDP IPFIX
listener and must not be treated as a configuration-only change. If the device
does not support it, select a documented authenticated protocol only after
reviewing the actual device model/firmware and lab security policy.

## Evidence required before onboarding

1. Owner-approved asset inventory, model, firmware, physical identity, and
   telemetry protocol.
2. Isolated lab VLAN and explicit harmless-traffic authorization.
3. Unique exporter credential bound centrally to the asset and deployment.
4. Fail-closed certificate/credential, issuer, validity, reference-identity,
   expiry, revocation, and authorization checks.
5. Separate collector-to-central mTLS identity and central authorization.
6. Auditable enrollment/revocation and evidence linking the authenticated
   source to persisted provenance.

IP allowlists, hostnames, virtual appliances, replayed traffic, and
collector-to-central mTLS alone do not prove physical exporter identity.
