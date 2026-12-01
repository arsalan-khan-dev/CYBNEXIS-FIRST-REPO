# CYBNEXIS Batch 27 — Phase 4 Acceptance Matrix

**Phase 4:** PARTIAL  
**Deployment:** NOT QUALIFIED

| Dependency / acceptance area | Status | Evidence |
|---|---|---|
| Authorized university host | BLOCKED | No separate university machine was supplied or identified. |
| Current workstation OS/resources | AVAILABLE (measured only) | Windows 10 Pro build 19045, 4 logical processors, 7.9 GiB RAM; only 0.45 GiB free at inspection. Not university-qualified. |
| Java 21 runtime/compiler | AVAILABLE (current workstation) | Version 21.0.12; sufficient language level for service/collectors. |
| Approved build tools | BLOCKED | Ant/Maven/Gradle unavailable on PATH; no root wrapper found. |
| Docker runtime | AVAILABLE (current workstation only) | Docker engine 29.7.2 responds; university approval unknown. |
| Approved virtualization host | REQUIRES APPROVAL | Hypervisor present, but firmware virtualization flag false; no lab authorization. |
| Isolated university VLAN / allowed routes | BLOCKED | No owner topology or network policy supplied. |
| Central production profile | CONFIGURED | Separate production settings exist; not deployed. |
| Production HTTPS and collector mTLS | CONFIGURED | Source requires TLS and client certificates; no certificates/listener provisioned. |
| Approved database and least privilege | BLOCKED | No approved database/account; local PostgreSQL 18 is unapproved. |
| OIDC provider and public client | BLOCKED | No issuer/client registration or provider-backed test. |
| Exporter identity/authentication | BLOCKED | No device; current UDP collectors use CIDR allowlists and reject REAL. |
| Collector host/onboarding | BLOCKED | No approved host or enabled collector service. |
| Genuine telemetry persistence/detection/alert | BLOCKED | No authorized exporter or approved database. |
| Desktop authenticated readback | BLOCKED | No OIDC provider or qualified central endpoint. |

## Advancement gates

1. Obtain and inspect the authorized university host and owner-approved
   infrastructure inventory.
2. Approve network paths, PKI, secret management, database, identity provider,
   exporter, and harmless traffic policy.
3. Resolve production mTLS compatibility for desktop access without
   weakening collector authentication.
4. Implement and qualify cryptographic exporter authentication before
   enabling REAL provenance.
5. Demonstrate one genuine event through exporter authentication, collector
   mTLS, approved database persistence, detection, alerting, and authenticated
   desktop readback.
6. Complete operational restart, outage, backup/restore, expiry, and
   revocation evidence.

Until every end-to-end gate passes in the approved environment, Phase 4 stays
PARTIAL and deployment stays NOT QUALIFIED. Simulated, replayed, fixture, and
virtual-appliance data cannot satisfy genuine telemetry acceptance.
