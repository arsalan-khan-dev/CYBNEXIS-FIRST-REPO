# CYBNEXIS Batch 13 — Owner Decision Register

**Status:** All decisions OPEN; recommendations are not approvals. REAL remains disabled.

| ID | Owner decision | Recommendation | Required approvers | Status / blocking consequence |
|---|---|---|---|---|
| B13-D01 | Which secure exporter transport is acceptable for IPFIX? | Prefer RFC 7011 TLS/TCP or DTLS/UDP mutual authentication using current approved cryptographic versions, if exact exporter models support it | Security, network/device, PKI, collector owners | OPEN; no IPFIX REAL eligibility |
| B13-D02 | Which secure source-authentication mechanism is acceptable for NetFlow v9? | Prefer exporter-endpoint IPsec with unique device identity, or vendor-specific authenticated origin; do not claim native v9 TLS/DTLS | Security, network/device, platform owners | OPEN; absent qualifying evidence NetFlow remains UNKNOWN/SIMULATION |
| B13-D03 | Which secure Syslog transport/signature is acceptable? | RFC 5425 mutual-authenticated TLS, RFC 6012 DTLS, or RFC 5848 signed messages according to device support and central verification | Security, device, PKI and collector owners | OPEN; no Syslog REAL eligibility |
| B13-D04 | Are exporter configuration/firmware changes permitted? | Permit only through approved device change control and isolated compatibility testing | Device/network change authority and security | OPEN; blocks secure endpoint rollout |
| B13-D05 | Are IPsec or dedicated authenticated tunnels available? | Use per-device authenticated endpoints where feasible; segmentation alone is defense-in-depth | Network/security operations | OPEN; required for a NetFlow v9 tunnel option |
| B13-D06 | Who issues, protects, rotates and revokes exporter credentials? | Approved enterprise PKI or managed device identity with unique credentials, lifecycle SLAs and emergency suspension | PKI, security, device/platform owners | OPEN; blocks credentialed source authorization |
| B13-D07 | What proves credential-to-physical-device binding? | Owner-verified asset enrollment with controlled key provisioning; reject shared credentials or virtualized/relayed ambiguity | Asset owner, device owner, security | OPEN; blocks physical-source REAL claim |
| B13-D08 | Can central verify exporter evidence independently of the collector? | Prefer source-signed evidence or central transport termination; otherwise require an explicitly approved, independently protected/attested collector evidence component | Security architecture, platform, data owner | OPEN; ordinary collector assertion is insufficient for REAL |
| B13-D09 | Which protocols and device classes may ever qualify for REAL? | Decide individually after evidence and negative-test qualification; unsupported classes remain UNKNOWN | Product/data owner, security, operations, device owner | OPEN; no protocol is approved by this assessment |
| B13-D10 | What TLS/DTLS versions, suites, identity names and revocation latency are required? | Adopt current standards guidance, not legacy RFC minimums; define fail-closed behavior and revocation response time | Security and PKI owners | OPEN; blocks interoperability/security profile |
| B13-D11 | Is production collector-to-central mTLS required and configured? | Require explicit production policy and deployment evidence; current production profile defaults TLS disabled/client-auth none | Platform/security operations | OPEN; no active production mTLS claim |
| B13-D12 | Is additive evidence/policy persistence approved? | Separately review additive evidence/policy references and immutable audit; never modify historical event provenance | Data/database owner, security, platform | OPEN; blocks auditable REAL acceptance |
| B13-D13 | Who funds and approves isolated live qualification? | Require approved exporter hardware, isolated network, test schedule, rollback and independent security review | Product owner, operations, security, device/network owners | OPEN; blocks pilot/production claims |

## Decision handling

Until applicable decisions are approved and implemented, retain current UDP
for SIMULATION/UNKNOWN, reject REAL, and do not infer exporter identity from
collector credentials, source addresses, hostnames or protocol IDs. This
register does not authorize certificate generation, network changes, service
starts, production data access or deployment.
