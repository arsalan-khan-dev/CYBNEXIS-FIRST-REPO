# CYBNEXIS Batch 22 — Trusted Exporter Authentication Implementation Report

**Status:** BLOCKED — no exporter authentication was enabled  
**REAL provenance:** Rejection preserved

## Existing trust boundaries

- IPFIX, NetFlow v9 and Syslog collector entry points use UDP listeners.
  Their configured source allowlists identify permitted network addresses,
  not cryptographic device identity.
- The existing collector-to-central client configuration supports HTTPS
  client-certificate delivery. Central validation of collector identity and
  deployment authenticates that collector connection only; it does not prove
  which upstream device originated a UDP datagram.
- Protocol identifiers, observation/source IDs, hostnames and source
  addresses remain payload or network metadata, not proof of physical
  exporter identity.
- Central `TelemetryProvenancePolicy` rejects REAL for event API submissions
  and for UDP collector submissions, including when a configured scope matches.
  This behavior and the empty default provenance policy were not weakened.

## Safe implementation completed

The IPFIX source allowlist now accepts numeric IPv4/IPv6 addresses only,
rejects hostname entries, validates prefix ranges (0–32 for IPv4 and 0–128
for IPv6), and rejects malformed observed source strings. Valid IPv6 scope
identifiers are removed only for address comparison.

This prevents DNS-based allowlist resolution and invalid-prefix ambiguity.
It is **not** exporter authentication, a centrally governed registry, a
certificate binding, a revocation service or authorization for REAL.

## Missing trust capabilities

| Requirement | Status |
|---|---|
| Central versioned exporter registry | BLOCKED; not implemented or owner-approved |
| Unique exporter identity and physical asset binding | BLOCKED; no device inventory or exporter present |
| Protocol-specific authorization | BLOCKED; no approved per-device protocol policy |
| Exporter-to-collector authenticated transport | BLOCKED; collectors currently receive UDP |
| Deployment and collector binding | Partially present for collector-to-central; does not authenticate exporter |
| Certificate validation / expiry / revocation | BLOCKED for exporter identity; no exporter certificate lifecycle configured |
| Auditable exporter authorization decision | BLOCKED; no registry decision/audit record |
| Fail-closed REAL policy | AVAILABLE; central code rejects REAL |

Batch 12 decisions D01–D10 and Batch 13 decisions D01–D13 remain open,
including registry authority, onboarding approval, device binding, protocol
transport, revocation, evidence persistence and isolated live qualification.
Their recommendations are not approvals.

## Tests and conclusion

The exporter-registry tests passed (4 total, including 2 new validation
cases). Existing central provenance-policy tests passed (7). These are
software tests, not exporter authentication evidence. Central collector
controller tests cover expired/misbound collector certificate cases, but do
not verify exporter certificates or revocation.

Do not set REAL, create credentials, configure a registry or claim exporter
authentication until owners provide the approved device, credential
provisioning and lifecycle, protocol-compatible authenticated transport,
central trust policy and auditable approval process.
