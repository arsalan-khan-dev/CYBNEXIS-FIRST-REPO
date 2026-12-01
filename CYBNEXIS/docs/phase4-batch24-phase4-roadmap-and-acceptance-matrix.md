# CYBNEXIS Batch 24 — Phase 4 Roadmap and Acceptance Matrix

**Phase 4:** PARTIAL  
**Pilot/deployment:** NOT QUALIFIED  
**REAL provenance:** Disabled and rejected  
**Batch 24 software implementation:** Central-only desktop startup implemented  
**Batch 24 verification:** Desktop compile and configured TestSuite passed  
**Infrastructure changes:** None; no owner authorization

## Batch 24 completion status

| Area | Classification | Evidence |
|---|---|---|
| MariaDB security issues fixed and verified | **NONE** | No owner authorization to change accounts, credentials, binds, TLS, firewall, or services. |
| MariaDB issues awaiting owner authorization | **OPEN** | Passwordless root TCP login; wildcard listeners; TLS disabled; application account has DDL privileges; firewall rule scope not inspectable. |
| Database credential packaging | **STATIC REVIEW PASS** | No quoted literal DB credential found in scanned source/config or inspected packaged archives; runtime secret stores remain unverified. |
| Desktop direct MariaDB connection | **RESOLVED IN LAUNCHER** | AppLauncher now requires CENTRAL mode; MainFrame uses only central services and does not initialize JDBC repositories or local authentication. Local-only panels are hidden and LEGACY cannot be selected. |
| Central OIDC/API readback | **BLOCKED** | Central API/OIDC are not configured on this host; no authenticated desktop readback was performed. |
| University lab available and qualified | **BLOCKED** | No approved device, isolated network, lab owner, or test permission supplied. Local host fails proposed resource gates; Docker engine unavailable. |
| Real exporter protocol selected | **NOT SELECTED** | No actual exporter model, firmware, address, template behavior, or authenticated transport support known. |
| Genuine exporter integration completed | **NO** | No authenticated exporter-to-collector event, central persistence, detection/alert, or desktop readback. |
| Tests run in Batch 24 | **PASS (SOFTWARE)** | 145 desktop Java source/test files compiled with `--release 17`; configured `TestSuite` passed. Optional repository database integration was skipped because its opt-in variable was unset. |

## End-to-end acceptance matrix

| Criterion | Required evidence | Batch 24 result |
|---|---|---|
| Authorized real exporter connected | Identified owner-approved device and active exporter session | **BLOCKED — no device identified** |
| Exporter authenticated | Device-held cryptographic identity bound to registry, deployment and collector | **BLOCKED — no authenticated exporter transport** |
| REAL provenance authorized | Auditable central policy decision grounded in verified identity/evidence | **BLOCKED — REAL remains rejected** |
| Collector ingestion | Genuine authorized telemetry received and parsed | **BLOCKED — collector listeners not running; no traffic authorized** |
| Central ingestion | Separate collector mTLS delivery with checksum/identity validation | **BLOCKED — no real delivery or production mTLS evidence** |
| Database persistence | Same real event read back from approved central database | **BLOCKED — production database/account not qualified** |
| Detection | Deterministic result linked to the real event | **BLOCKED — no real event** |
| Alert/incident traceability | Persisted alert and incident linked to the real source event | **BLOCKED — no real event** |
| Desktop central readback | OIDC-authenticated CENTRAL readback without direct MariaDB connection | **PARTIAL — no direct MariaDB path in launcher; live OIDC/API readback remains blocked by missing configuration** |
| Recovery | Authorized real-source outage/retry/backlog recovery with no loss/duplication | **BLOCKED — no real source or approved lab** |

## Roadmap and owner gates

1. **Database owner:** approve a change window, backup/restore rehearsal,
   protected admin path, credential rotation, account separation, TLS and
   listener/firewall policy. See the [MariaDB remediation report](./phase4-batch24-mariadb-security-remediation-report.md)
   and [network plan](./phase4-batch24-database-tls-and-network-exposure-plan.md).
2. **Desktop deployment owner:** configure the approved central API and OIDC
   provider, then validate authenticated event/alert/incident readback. The
   central-only product choice is implemented; unsupported local-only panels
   are disabled.
3. **University lab owner:** provide an authorized physical/virtual exporter,
   isolated source network, suitable host/database, supported protocol
   details, and harmless traffic permission.
4. **PKI/network owners:** approve independent exporter-to-collector and
   collector-to-central identities, lifecycle/revocation, topology and
   egress/ingress restrictions.
5. **Service/database owners:** configure production OIDC and database
   secrets, TLS verification, deployment identity, least-privilege roles,
   migrations, backups, and monitoring.
6. Implement and test only the selected protocol against the actual device,
   then complete all acceptance criteria with traceable evidence.

No production exposure or REAL provenance enablement is authorized by this
roadmap. Phase 4 remains PARTIAL and deployment NOT QUALIFIED until genuine,
authenticated telemetry is processed and displayed end-to-end.
