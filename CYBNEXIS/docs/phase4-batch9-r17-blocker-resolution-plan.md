# CYBNEXIS Batch 9 — R17 Blocker Resolution Plan

## Batch 16 current status (2026-11-28)

R17 remains **OPEN / BLOCKED**. The Windows host is below the documented
resource gates: 7.87 GiB RAM, under 0.5 GiB available, and at most 31.21 GiB
free on one volume. Guest capability and isolation remain unverified. Docker
is available, but no MySQL/MariaDB image is local and the host lacks safe
resource headroom. PostgreSQL 18 already occupies port 5432 and was not
accessed. Prefer an already-authorized dedicated lab machine or adequately
resourced isolated VM host; otherwise defer qualification.

| Gate | Batch 16 disposition |
|---|---|
| G0 provenance | Collector and central code/tests reject REAL; virtual test records must be SIMULATION and unverifiable origins UNKNOWN. Product/data owner approval of lab provenance/retention remains open. |
| G1 host feasibility | BLOCKED on current host; meet >=16 GiB RAM, >=4 logical processors, >=40 GiB dedicated free disk, >=4 GiB available memory, then verify guest/isolation and 60-minute run. |
| G2 network | Host-only adapter exists at 192.168.56.1/24 but no guest or egress isolation test; network/security approval and subnet/rule plan remain open. |
| G3 software | No test exporter package installed or authorized; supply-chain/version/license approval required. |
| G4 database | MariaDB 13.0.2 files are not a supported/approved database. Central uses MySQL Connector/J/Flyway MySQL; MariaDB compatibility must be established with an owner-approved version and isolated disposable DB. |
| G5/G6 PKI and OIDC | No lab certificates, CA, issuer, reader or no-read identity provisioned; approvals and test-only provisioning remain open. |
| G7/G8 E2E and recovery | BLOCKED until G0–G6 close; see the [12-scenario test plan](./phase4-batch16-end-to-end-qualification-test-plan.md). |
| G9 physical exporter | OUT OF SCOPE / NOT AVAILABLE. A virtual lab cannot qualify physical devices. |
| G10–G12 DB approval, identity/PKI and decisions | OPEN / BLOCKING; no owner approvals or test window supplied. |

No service, VM, container, database or exporter was started. No software,
certificate, network, firewall, database or retained data was changed or
accessed.

R17 (Batch 8) required an authorized exporter, isolated network, central/MariaDB target, test PKI, OIDC reader and approved test window. Batch 9 documented a candidate design. Batch 10 reassessed its feasibility and provenance assumptions; the prior Windows-host assessment was **CURRENTLY UNSAFE**, and guest execution remained **UNVERIFIED**. Batch 16 confirms the resource blocker and records that collector and central REAL rejection is now automated; owner approval of test provenance remains required.

## Ordered resolution gates

| Gate | Owner | Current status | Required action | Exit evidence |
|---|---|---|---|---|
| G0 — Provenance decision | Product/data owner + security | TECHNICALLY ENFORCED / OWNER APPROVAL OPEN | Approve the [Batch 10 policy](./phase4-batch10-telemetry-provenance-policy-proposal.md): `REAL` means verified physical operational source; virtual appliances, generated/replayed/fixture/manual test events use `SIMULATION`; unverified source uses `UNKNOWN`. Batch 15 tests confirm all UDP collectors and central ingestion reject REAL; mTLS does not prove upstream exporter identity. | Written policy, test/production source registry, approved retention and scenario scope; no virtual record can be represented as physical operational telemetry. |
| G1 — Host feasibility | Platform owner | OPEN / BLOCKING | Batch 16 measures 7.87 GiB RAM, less than 0.5 GiB available, 4 logical processors, and at most 31.21 GiB free on one volume. Select an authorized adequately resourced host or defer; do not start a guest on the current host. | Named host; >=16 GiB RAM, >=4 logical processors, >=40 GiB dedicated free disk and >=4 GiB available RAM after ordinary workload; confirmed isolated guest capability and measured workload evidence. |
| G2 — Lab network authorization | Network/security owner | OPEN | Approve host-only network reuse or a dedicated internal network; confirm no subnet conflict, no bridged NIC/default route, firewall rules and stop conditions. | Approved diagram, source/destination/UDP allowlist and evidence that guest cannot reach non-lab destinations. |
| G3 — Software selection/supply chain | Platform/security owner | OPEN | Approve Linux distribution and versions of softflowd/YAF/rsyslog; acquire only from official signed package repositories or pinned upstream source. Verify signature/checksum and license obligations. | Version, source URL, digest/signature evidence, license record and SBOM entry. |
| G4 — Central + MariaDB test target | Service/database owners | OPEN | Approve a maintained supported MariaDB version and isolated database. Combine mTLS test settings and MariaDB using a lab-only reviewed config; existing mTLS test profile is H2-backed. | Migration output, DB version, isolated DB identifier, least-privilege central DB connectivity and verified backup/restore point. |
| G5 — Test PKI and identities | Security owner | OPEN | Create offline test root and server certificate plus distinct IPFIX, NetFlow v9 and Syslog client certs. Map each identity to the approved collector/deployment. Plan invalid/missing/untrusted certificate tests. | Redacted certificate metadata/serials, SAN/EKU/trust validation, identity registry and rotation/expiry plan. Never include private keys/passwords. |
| G6 — OIDC and reader role | Identity owner | OPEN | Configure HTTPS issuer/JWKS and a public Swing desktop client with PKCE S256; map an authorized reader group to `READ_ONLY_AUDITOR`, and create a separate no-read identity. | Issuer/audience/client registration IDs (not credentials), authorization redirect, token validation and positive/negative read status evidence. |
| G7 — Virtual protocol acceptance | Lab operator | BLOCKED on G0–G6 | Run the three virtual protocol plans in isolated disposable storage. Keep each event traceable to generated traffic and source software. | Template/data evidence, collector/spool/central/API/UI references, event/alert IDs, timestamps and explicit virtual-only result. |
| G8 — Reliability/recovery | Operations + lab operator | BLOCKED on G0–G7 | Approve central 503/outage, DB outage, restarts, spool recovery, duplicate replay and bounded capacity tests. Never use production data. | Before/after spool and DB counts, retry/ACK/log evidence, no silent loss or duplicate logical records. |
| G9 — Physical device qualification | Network/device owner | NOT AVAILABLE | Supply authorized device/exporter or vendor-approved virtual appliance, firmware/version, template config, isolated path and approved test window. | Physical protocol-to-database-to-authorized desktop workflow; separate evidence from virtual lab. |
| G10 — MariaDB approval/restore | Database/platform + security/data owners | OPEN / BLOCKING | Approve a maintained supported MariaDB version, provision a fresh isolated database and least-privilege central account, define backup/restore and retention. Do not start the installed 13.0.2 binaries or reuse historical 10.4.32 test data. | Approved target/version, isolated DB identity, verified backup/restore path, rollback plan and reviewed central-only connectivity. |
| G11 — OIDC and test PKI approvals | Identity + PKI/security owners | OPEN / BLOCKING | Provide approved nonproduction HTTPS issuer/client/reader role and test CA/server/per-collector certificates; use public desktop client and PKCE, no secret. | Redacted issuer/client identity, role tests, certificate SAN/EKU/trust/identity mapping and negative mTLS/OIDC results. |
| G12 — Decision register approval | Named product/platform/network/DB/security/identity/data owners | OPEN / BLOCKING | Resolve the applicable decisions in the [Batch 10 register](./phase4-batch10-decision-register.md), especially D01-D08. | Named owner decision and approval record for each prerequisite; recommendations are not approvals. |

## Batch 10 architecture disposition

The Batch 9 Windows-host + Linux source VM is retained as a **conditional
reference topology**, not the selected immediate deployment target. Batch 10
classifies the current host CURRENTLY UNSAFE and VM execution UNVERIFIED.
Preferred next option is an already authorized isolated test VM/host that
meets measured thresholds; otherwise use an approved dedicated lab machine or
defer until a suitable host is upgraded/replaced. Cloud remains unapproved.
The [Batch 10 feasibility report](./phase4-batch10-infrastructure-feasibility-provenance-report.md)
contains the option comparison and measurable gates.

## Proposed minimal lab stack

1. A future host that passes the gates runs CYBNEXIS's three collector JAR entry points, central service, isolated MariaDB instance, Keycloak (if resources permit), and Swing client. The currently assessed Windows host is not approved for this workload.
2. One Linux source VM attaches only to the VirtualBox host-only network. Use softflowd for NetFlow v9/IPFIX and rsyslog for RFC 5424/UDP, one protocol at a time.
3. UDP arrives only at the host's host-only address. Collectors deliver to central at HTTPS loopback. Central alone connects to MariaDB loopback. Desktop and OIDC communicate through loopback.
4. No bridged/NAT guest network, public listener, cloud service, direct collector-to-DB route, or production/retained database.

Detailed files: [architecture](./phase4-batch9-recommended-lab-architecture.md), [network/ports](./phase4-batch9-network-topology-port-matrix.md), [exporter selection](./phase4-batch9-exporter-compatibility-matrix.md), [security preparation](./phase4-batch9-certificate-oidc-preparation-guide.md), and [execution plan](./phase4-batch9-virtual-lab-test-execution-plan.md).

## Completion boundary

Batch 9 closed the initial design gap only. Batch 10 adds feasibility and
provenance decisions but no provisioning or implementation. R17 remains
OPEN/BLOCKED until required gates are satisfied; physical source acceptance
remains blocked until G9. Do not close Phase 4 Step 5, claim real-exporter
compatibility, or qualify pilot/production from this plan.
