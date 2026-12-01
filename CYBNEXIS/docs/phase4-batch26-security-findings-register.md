# CYBNEXIS Batch 26 — Security Findings Register

| ID | Finding | Status | Required owner action |
|---|---|---|---|
| B26-01 | Batch 24 MariaDB 10.4.32 was reported with wildcard listeners, TLS disabled, and passwordless local TCP root login. It is not currently observed running; exposure and account state are not reverified. | OPEN / historical risk | Identify intended instance; approve read-only reassessment and a controlled remediation/rollback window. |
| B26-02 | PostgreSQL process/service and wildcard listener on 5432 are not identified as CYBNEXIS or approved. No probing occurred. | REQUIRES OWNER APPROVAL | Identify owner, purpose, binding, and firewall policy before any access or change. |
| B26-03 | No production database host/account/grants/TLS are qualified; readiness only reports `database: UP`. | OPEN | Provision approved database and least-privilege runtime/migration identities; test with identity-verified TLS. |
| B26-04 | Prior Batch 24 credential-verifier exposure remains subject to authorized rotation/revocation; no rotation was authorized or performed. | OPEN / OWNER ACTION | Approve rotation, revoke old credential, and verify through approved secret management without revealing values. |
| B26-05 | No approved OIDC provider or native-client registration is configured. | BLOCKED | Supply approved issuer, client ID, audience, scopes, role claims, and logout policy. |
| B26-06 | Production HTTPS requires client certificates on the central listener; desktop OIDC client has no client certificate. | OPEN DESIGN BLOCKER | Approve an architecture preserving collector mTLS and desktop HTTPS validation. |
| B26-07 | Exporter allowlisting is source-CIDR based; no cryptographic exporter identity is implemented for current UDP IPFIX. | OPEN / REAL BLOCKED | Implement and qualify protocol-specific exporter authentication and central identity/revocation policy. |
| B26-08 | No approved exporter, isolated lab, permitted traffic profile, or authorized network paths were established. | BLOCKED | Provide device inventory, network diagram, test VLAN, and explicit test authorization. |
| B26-09 | TLS stores and approved secret-management bindings are not available in the active environment. | OPEN | Provision owner-managed certificates and secret storage; test expiry and revocation. |
| B26-10 | Genuine telemetry persistence, detection, alerting, and desktop readback have not been demonstrated. | NOT ACCEPTED | Complete the authorized end-to-end acceptance sequence without synthetic-to-REAL promotion. |

No finding was closed by a configuration or infrastructure change in Batch 26.
No secrets, hashes, verifier values, or database records are reproduced.
