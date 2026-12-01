# CYBNEXIS Batch 9 — Infrastructure Prerequisites Matrix

## Batch 16 current readiness refresh (2026-11-28)

The rows below update the current assessment. The original matrix that follows
is retained as a historical Batch 9 baseline; where it differs from current
implementation or measurements, use this Batch 16 status.

| Requirement | Current Batch 16 status | Required before qualification |
|---|---|---|
| Host resources | BLOCKED: 7.87 GiB RAM, under 0.5 GiB available; 4 logical CPUs; maximum 31.21 GiB free on one volume. | Authorized host with at least 16 GiB RAM, 4 logical processors, 40 GiB dedicated free disk and 4 GiB available memory after normal workload; meet the 60-minute criteria in the [decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md). |
| VM capability | UNVERIFIED: VirtualBox 7.2.16 installed, host-only adapter Up, VBox service stopped; Windows reports `HypervisorPresent=True` but VMMonitor/SLAT false. No guest test run. | Platform owner confirms a supported host/guest and authorizes an isolated guest smoke test only after resource gates pass. |
| Network | Host-only adapter `192.168.56.1/24` exists with no default route on that interface; no guest attached; effective firewall/eavesdrop boundaries not tested. | Network owner approves source network, no bridge/default route, egress and port policy, subnet conflict review and stop conditions. |
| Docker/Testcontainers | Docker 29.7.2 Linux engine available; Testcontainers dependencies cached; no local MySQL/MariaDB image. Existing Docker PostgreSQL publications on 5432/5434. | Do not pull images or create containers without authorization. If needed, approve image provenance and resource limits; current host still fails capacity gate. |
| MariaDB and JDBC | MariaDB 13.0.2 binaries installed but no service/process/3306 listener. Central uses MySQL Connector/J and Flyway MySQL module; MariaDB compatibility/version support is not declared. | DBA/service owners select and approve a supported maintained version, isolated DB, connection/migration plan, central-only credentials and backup/restore. |
| Existing database service | PostgreSQL 18 is running on port 5432; no connection was made. | Owner identifies/approves existing service. Do not repurpose, stop or alter it. Planned MariaDB uses 3306 in a separate disposable DB. |
| Java/build | JDK 21.0.12 and Maven 3.9.9 available; desktop source level 17. | Select supported JDK/runtime per approved host; compatibility does not qualify database or infrastructure. |
| Test exporters/software | No approved/installed virtual source tool identified. | Platform/security owner approves Linux image, exporter/generator versions, source, digest/signature and licensing before installation. |
| PKI and OIDC | No lab CA/certificates or nonproduction OIDC setup provisioned. | PKI/security owner approves isolated test CA and unique server/client identities; identity owner approves HTTPS issuer, PKCE public client and read/no-read roles. |
| Provenance | Batch 15 tests verify all UDP collectors and central reject REAL; virtual/generated data can use SIMULATION, unverifiable origin UNKNOWN. | Product/data owners record policy and retention; no virtual source may be represented as physical REAL. |
| Test scope/owners | No named approvals or test window supplied. | Network, platform, DB, PKI/security, identity, product/data, operations and lab operator approve scope, acceptance, evidence and cleanup. |

**Current outcome: BLOCKED.** See the [Batch 16 reassessment](./phase4-batch16-infrastructure-reassessment-report.md),
[resource decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md),
[lab architecture](./phase4-batch16-isolated-lab-architecture.md) and
[R17 plan](./phase4-batch9-r17-blocker-resolution-plan.md). No system,
database, VM, container, software, certificate or network change is authorized.

**Status rule:** `Observed` describes read-only evidence. `Unknown` is not treated as available. Proposed values are planning targets, not configured production defaults.

| Requirement | Current status | Minimum requirement for virtual lab | Proposed solution / owner action |
|---|---|---|---|
| IPFIX exporter | No exporter installed/identified. | Actual IPFIX v10 exporter producing standard templates/data over UDP; controlled source traffic. | Linux source VM with `softflowd -v 10` or YAF. Pin/version-check and verify standard IEs against the collector; no physical compatibility claim. |
| NetFlow v9 exporter | No exporter installed/identified. | Actual NetFlow v9 template and data export; Source ID observed and stable. | Same Linux source VM with `softflowd -v 9`; verify Source ID in a packet capture and inspect the template before data. If configuration cannot set the desired Source ID, use a documented single-source ID and get owner approval. |
| Syslog source | No RFC 5424 source/daemon identified. | RFC 5424 message serialized as UDP datagram to the collector. | `rsyslog` on Linux source VM using explicit `RSYSLOG_SyslogRFC5424Format`, UDP `omfwd`; also test controlled `logger` events. This is a software source, not a device. |
| Isolated network | VirtualBox host-only adapter exists at 192.168.56.1, no gateway; no VM attached. | Source VM cannot bridge to physical LAN or reach public Internet; only approved UDP to collector. | Reuse the host-only network only after route/conflict/firewall review. Guest proposal 192.168.56.10/24; host 192.168.56.1/24; no guest default route. |
| Central service | Source and package exist; no deployed service/listener. | Runnable service configured to bind loopback, with mTLS at the ingestion endpoint. | Use the existing mTLS test profile as a starting point, but it uses H2. Create and review a lab-only profile/override that combines client-auth TLS with the approved MariaDB URL; do not alter production config. |
| MariaDB | MariaDB 13.0.2 binaries and data directory exist; no service/process/listener or checked standard config file. | Owner-approved supported version, isolated empty database, migration and backup/restore plan. | Ask DB owner to approve/provision. Do not start or reuse the installed data directory without review. Historical MariaDB 10.4.32 testing is not a support declaration. |
| mTLS certificates | No approved lab CA/certificates or central/collector trust configuration. | Test CA; server-auth certificate; three unique client-auth collector identities; negative cert cases. | Owner-approved offline test CA (Java `keytool` or approved OpenSSL procedure), secure local ACLs, truststores, documented expiry and rotation; never commit key material. |
| OIDC provider | No issuer/client/reader config. | HTTPS issuer and JWKS, public desktop client, Authorization Code + PKCE S256, mapped reader role. | Keycloak community distribution is a candidate if local resources permit; otherwise owner-provided nonproduction OIDC. HTTPS is required by CYBNEXIS configuration. |
| Desktop client | Existing Java Swing application/JAR and tests; no central-connected install proven. | Java runtime compatible with desktop Java 17 source/target; OIDC config and trusted test CA. | Use local desktop build with isolated test properties and public client; no client secret. |
| Virtualization | VirtualBox hostinfo reports hardware virtualization/nested paging support; Windows CIM reports firmware virtualization, SLAT and VM monitor mode false; Windows reports `HypervisorPresent=True`; Windows feature-state query requires elevation; no guest exists or has been started. | A tested hypervisor/WSL backend, actual guest boot and verified isolation; hardware/firmware capability confirmed. | Keep actual guest execution UNVERIFIED. Platform admin resolves feature-state evidence read-only, then requests an approved isolated guest smoke test only if resources and authorization pass. See [Batch 10 report](./phase4-batch10-infrastructure-feasibility-provenance-report.md). |
| Docker | CLI present; daemon/API unavailable. | Operational Docker Desktop engine, internal network and signed/pinned images. | Not a prerequisite for the recommended architecture. Reconsider only after engine and licensing/organization policy are confirmed. |
| Host resources | Batch 9: 8,055 MiB RAM, approx 0.4 GiB free; 2 cores/4 logical; D: 31.2 GiB free. Batch 10 fresh read-only snapshot: 8,248,832 KiB total, 562,588 KiB free (~0.54 GiB); VBoxManage reported 580 MiB available. | Proposed gate: >=16 GiB RAM, >=4 logical processors, >=40 GiB dedicated free disk, >=4 GiB available memory after normal workload; additional runtime headroom criteria in [Batch 10 report](./phase4-batch10-infrastructure-feasibility-provenance-report.md). | CURRENTLY UNSAFE for full stack. Prefer an authorized adequately resourced external VM/host; otherwise defer until a host upgrade/replacement is verified. |
| Authorization and test data | No owner approval, test window, source inventory, or stop conditions supplied. | Written scope for loopback/host-only traffic, restarts, outages, certificate negatives, and test data. | Network, security, database, identity, operations, data and product owners approve an isolated test ticket and acceptance limits. |
| Provenance semantics | IPFIX and NetFlow v9 collectors hardcode `REAL`; Syslog allows `REAL`, `SIMULATION`, or `UNKNOWN`; central requires authenticated collector match for REAL but does not establish physical source class. | `REAL` only for verified physical operational source; `SIMULATION` for all virtual, generated, replayed, fixture and manually injected test origins; `UNKNOWN` if origin is unverified. | Proposed in [Batch 10 provenance policy](./phase4-batch10-telemetry-provenance-policy-proposal.md). Requires product/data + security approval and a separate flow collector/central enforcement change before virtual flow ingestion; existing three-valued schema is sufficient. |
| Collector-to-database boundary | Collectors use central HTTP(S); no DB client in collector package. | Database reachable only by central service on loopback. | Preserve this boundary; verify collector host cannot connect to MariaDB as an acceptance check. |
| Physical device acceptance | No authorized device. | Representative real device/exporter, vendor/model/firmware, change authorization and isolated network. | Separate future phase; virtual lab cannot close this prerequisite. |

No values above constitute authorization to install packages, create a VM, start MariaDB, or alter firewall/network settings.

## Batch 10 feasibility and approval status

The current host is classified **CURRENTLY UNSAFE** for the complete
concurrent lab workload. A fresh memory snapshot remained below 0.6 GiB free.
The host-only adapter is not proof of guest capability or guest isolation.
MariaDB 13.0.2 binaries do not constitute an approved running database;
historical MariaDB 10.4.32 evidence includes retained test rows and is not a
blank lab target. No database was accessed in Batch 10.

The proposed provenance definition is not yet approved or enforced for flow
collectors. See the [decision register](./phase4-batch10-decision-register.md)
for owner, options, consequences and blocking status. No prerequisite should
be marked available based solely on these proposals.
