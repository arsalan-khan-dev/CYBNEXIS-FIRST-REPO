# CYBNEXIS Batch 13 — Secure Transport Migration Plan

**Status:** Future migration proposal only  
**No current deployment change is authorized. REAL remains disabled.**

## Principles

- Preserve existing UDP support for SIMULATION and UNKNOWN.
- Do not silently change existing endpoints, ports, provenance, or defaults.
- Do not accept REAL from legacy collectors or payload-supplied identity.
- Keep historic event rows unchanged; continue displaying historic REAL as
  unverified.
- Introduce protocol-specific secure endpoints only after owner approval,
  isolated testing, and independent security review.
- Central service remains the final authorization authority.
- Unsupported, expired, revoked, ambiguous, downgraded, or unverified
  transport remains UNKNOWN (known fixtures/replay/generated traffic remains
  SIMULATION).

## Staged approach

| Stage | Work | Gate / expected result |
|---|---|---|
| 0. Owner decisions | Select accepted transports per protocol; identify approved device classes; decide key custody, physical enrollment evidence, permitted network changes, evidence verification, and REAL-eligible protocols | No code or deployment changes. Unresolved policy means UNKNOWN remains the only operational result |
| 1. Capability and inventory survey | Verify firmware support and actual identity behavior for authorized exporter models; assess certificate identifiers, IPsec endpoints, relay/NAT paths, supported modern cryptographic versions, and reboot/rekey/revocation behavior | Written vendor/device evidence, reviewed inventory and risk acceptance; no assumption based on RFC capability alone |
| 2. Isolated design and test | Build only in a separately approved isolated environment. Add secure listener(s) on explicit configuration and separately governed endpoint(s); retain UDP unchanged for SIMULATION/UNKNOWN | Negative tests prove legacy UDP cannot become REAL; invalid/revoked peer and downgrade rejected; no retained production data or unapproved DB |
| 3. Central evidence integration | Add centrally verifiable exporter evidence, registry lookup, validity/revocation, policy revision, evidence-to-event binding, audit trail and atomic failure behavior | Central rejects missing/invalid evidence and cannot be elevated through payload/local setting; additive schema change separately justified if required |
| 4. Protocol-specific qualification | Validate authenticated transport and data integrity against approved exporter hardware; test source spoofing, replay, misbinding, cross-deployment injection, collector outage/compromise assumptions, rotation and emergency revocation | Independent security review and owner acceptance; exact protocol test evidence, no claims beyond tested device/software |
| 5. Gated operational decision | Decide whether any protocol/device class satisfies the [REAL technical requirements](./phase4-batch13-real-provenance-technical-requirements.md) | Separate approval required before any REAL policy or production enablement. This batch does not complete Phase 4 Step 5 |

## Protocol migration notes

### IPFIX

Retain the current UDP listener for SIMULATION/UNKNOWN. If approved devices
support IPFIX TLS/TCP or DTLS/UDP, implement a distinct authenticated
listener and map its peer certificate to registry policy. Select only
currently acceptable protocol versions and suites. Do not infer identity
from Observation Domain ID. Dual operation must be explicit, separately
scoped, and tested against downgrade and port/path bypass.

### NetFlow v9

Retain UDP for SIMULATION/UNKNOWN. Because RFC 3954 does not define native
TLS/DTLS authentication, evaluate exporter-endpoint IPsec or a
device-specific authenticated mechanism. If the cryptographic tunnel ends
at a shared gateway, register and authenticate the gateway but do not treat
it as proof of the physical exporter behind it. Source ID and IP allowlists
remain corroborating controls.

### Syslog

Retain UDP for SIMULATION/UNKNOWN. Evaluate RFC 5425 TLS/TCP or RFC 6012
DTLS/UDP; implement appropriate framing and authenticated sender mapping.
Consider RFC 5848 signed messages where the sender and parser can support
end-to-end message signatures. RFC 5424 HOSTNAME remains a corroborating
field, not the credential. Follow RFC 9662 and current cryptographic
guidance.

## Compatibility behavior

- Existing UDP collectors and central endpoints continue their currently
  configured behavior; no implicit listener replacement.
- Older collectors remain on UNKNOWN/SIMULATION and are not upgraded by
  their collector-to-central mTLS identity.
- A legacy collector that requests REAL remains rejected.
- Desktop display and API compatibility are preserved; historic REAL is
  neither rewritten nor presented as newly verified.
- Any future event evidence reference or policy lifecycle persistence needs
  separate schema review. Additive migration only, no historical backfill.
- Secure and legacy ingress must have unambiguous transport/protocol policy
  and must not share a trust shortcut or allow downgrade from authenticated
  to UDP while retaining REAL eligibility.

## Rollback and emergency response

Secure-transport failure, unknown peer, registry outage, revoked credential,
ambiguous mapping, invalid evidence, or failed audit write must fail closed
for REAL. Operators may route to UNKNOWN or stop ingestion according to an
approved availability policy; never silently fall back to REAL over UDP.
Emergency suspension must revoke/disable the central exporter policy,
terminate sessions/associations, preserve audit evidence, alert owners, and
require a reviewed reactivation.

No migration has been performed. No software, certificate, service,
database, VM, network, firewall, or system setting was changed.
