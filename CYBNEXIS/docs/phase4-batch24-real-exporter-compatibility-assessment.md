# CYBNEXIS Batch 24 — Real Exporter Compatibility Assessment

**Result:** No real exporter or supported device was available to qualify  
**REAL provenance:** Disabled and rejected

## Device-specific assessment

| Required item | Result |
|---|---|
| Approved physical router, firewall, switch, or exporter | **NOT IDENTIFIED** |
| Device model and firmware | **UNAVAILABLE** |
| Exporter identity/address | **UNAVAILABLE** |
| Template/options-template settings | **UNAVAILABLE** |
| Supported authenticated protocol/transport | **UNKNOWN** |
| Owner permission for test traffic | **NOT PROVIDED** |

No protocol can be selected as the best-supported **actual device**
integration without this inventory. No test packets or replayed fixtures
were treated as real telemetry.

## Conditional protocol ranking

1. **IPFIX TLS/TCP with mutual certificate authentication** is the
   conditional first candidate if an owner-approved device itself supports
   the required TLS exporter role and holds a unique, managed credential.
   The existing CYBNEXIS IPFIX listener is UDP-only; no TLS/TCP exporter
   listener or exporter certificate registry is implemented.
2. **Syslog TLS/TCP with mutual authentication** is a viable alternative
   only if the actual device supports it and its credential maps to that
   device, rather than a shared relay.
3. **NetFlow v9** has no native TLS/DTLS authentication assumption in this
   project. Consider a device-terminated authenticated IPsec association or
   vendor-supported cryptographic mechanism only after exact firmware
   verification. A shared gateway tunnel does not prove the downstream
   physical exporter.

The conditional comparison follows the existing
[Batch 13 protocol authentication analysis](./phase4-batch13-protocol-authentication-comparison.md).
These rankings are not evidence that any local or university device supports
the transport.

## Trust boundary and current implementation

- Existing IPFIX/NetFlow v9/Syslog inputs are UDP. Peer IP, Observation Domain
  ID, NetFlow Source ID, and Syslog HOSTNAME are not cryptographic exporter
  identity.
- The IPFIX collector currently defaults to UDP port 4739 and loopback bind.
  Its allowlist is not exporter authentication; REAL configuration is
  rejected.
- Collector-to-central HTTPS/mTLS uses a separate collector identity. The
  central IPFIX route is `/api/v1/collector/ipfix/batches`; its controller
  checks the presented X.509 certificate, collector/deployment binding,
  allowlist, and batch checksum. This does not authenticate the upstream
  exporter.
- Central-to-database credentials are a separate trust boundary, externalized
  in production configuration.
- Desktop-to-central uses OIDC in design, but the launcher still initializes
  local MariaDB and local user authentication even in CENTRAL mode.

## Evidence required before protocol selection

Obtain owner-approved vendor documentation or a controlled demonstration for
the exact device's model/firmware, protocol version, template behavior,
mutual-auth support, certificate identity fields, key storage, rotation,
revocation, relay/NAT behavior, and reboot/rekey behavior. Record the
exporter address only within the approved lab inventory. Then select one
protocol and bind its cryptographic identity to the central exporter
registry and deployment policy.

Until this evidence exists, source provenance stays UNKNOWN or SIMULATION
as appropriate; no REAL acceptance is allowed.
