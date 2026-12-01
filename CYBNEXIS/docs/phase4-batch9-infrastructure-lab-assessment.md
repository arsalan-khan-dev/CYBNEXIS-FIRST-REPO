# CYBNEXIS Phase 4 Batch 9 — Isolated Infrastructure Lab Assessment

**Assessment date:** 2026-11-27  
**Scope:** Read-only Windows/repository discovery, official project-documentation review, and a proposed lab design. No software was installed, service started, VM created, network/firewall setting changed, database opened, or deployment configuration edited.

## Executive assessment

The host has the beginnings of a no-cost lab, but it is **not ready to run the full lab today**:

- Windows 10 Pro 22H2, build 19045, x64; Intel Core i5-7300U, 2 cores/4 logical processors; 8,055 MiB RAM. Free RAM was about 0.4 GiB at the observation time.
- VirtualBox 7.2.16, its host-only adapter, and its service are present. No VMs are registered. `VBoxManage` reports hardware virtualization and nested paging support, while Windows CIM reports virtualization-firmware and SLAT flags false; Windows reports a hypervisor present. The inconsistency was not resolved, and no VM was started.
- WSL 2 is present; its only listed distribution is `docker-desktop`. Docker Desktop CLI is installed, but `docker info` cannot reach the Linux engine API.
- MariaDB Server 13.0.2 binaries and an installation data directory are present, but no MariaDB/MySQL service or process and no TCP 3306 listener were found. No application DB connection was attempted. This is not a qualified CYBNEXIS test database or an owner-approved supported version.
- JDK 21.0.12 and Maven 3.9.9 are available. No central or collector listener was found on the inspected ports.

**Primary recommendation:** a hybrid, low-cost lab with CYBNEXIS collector, central service, isolated MariaDB, OIDC provider and Swing client on the Windows host, plus one disposable Linux source VM attached only to a VirtualBox host-only network. Use open-source `softflowd` for actual NetFlow v9/IPFIX flow exports and `rsyslog` for RFC 5424/UDP forwarding. This is a software-generated, virtual-network test—not a physical-device compatibility test.

**Fallback:** WSL 2 as the disposable Linux source environment, only after an authorized operator provisions a separate Linux distribution and enforces host/guest firewall egress restrictions. WSL's default NAT is not an isolated lab boundary. If the hypervisor, memory, or isolation gates cannot be met, use an owner-provided isolated lab host rather than exposing services on the physical LAN.

The host is **not yet qualified** for either design: there is only 8 GiB installed RAM and little free at the check; currently available disk headroom is modest; virtualization capability signals conflict; Docker is not operational; MariaDB is installed but stopped/unconfigured from the perspective of this inspection. The lab requires owner/admin approval and, preferably, a machine with more RAM and disk headroom.

**Deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT. Phase 4 Step 5 remains PARTIAL.**

## Environment discovery

| Area | Observed result | Interpretation |
|---|---|---|
| Windows | Microsoft Windows 10 Pro, version 10.0.19045 / build 19045, 64-bit | Windows 10 22H2. Docker's published Windows 10 edition/build requirement matches, but that alone does not establish a viable backend. |
| CPU | Intel Core i5-7300U @ 2.60 GHz; 2 cores, 4 logical processors | Measured. Small concurrent lab services may contend. |
| RAM | 8,055 MiB installed; approximately 0.4 GiB free at inspection | Measured snapshot, not a sustained availability guarantee. Insufficient headroom to assume the full stack can be launched. |
| Disk | C: 164.4 GiB total / 24.7 GiB free; D: 52.1 / 31.2 GiB free; E: 21.3 / 13.8 GiB free | Measured snapshot. D: has the most available local space; do not allocate it without owner approval. |
| Java/Maven | Java 21.0.12; Maven 3.9.9 at `C:\Tools\apache-maven-3.9.9\bin\mvn.cmd` | Confirmed. The Maven version probe succeeded with a bounded JVM heap. |
| MariaDB | `mariadbd` binary 13.0.2-MariaDB; client reports 13.0.2; installation data directory exists | Installed files only. No service, process, active listener, verified configuration, or CYBNEXIS connection was found. The version is not owner-approved as supported. |
| Central/collector ports | No TCP listener on 3306, 8080, 8181, 8443, 18443, 18444; no UDP listener on 4739, 2055, 5514 | Snapshot only; no service was started. |
| Docker/WSL | Docker CLI present; `docker info` failed because `dockerDesktopLinuxEngine` pipe was absent. WSL lists `docker-desktop` Running, version 2; no general-purpose Linux distro was listed. | Docker engine not operational. WSL distro availability for exporter work remains unverified. |
| VirtualBox/Hyper-V | VirtualBox 7.2.16 installed; VBox service Running; host-only Ethernet adapter Up at host address `192.168.56.1` with no default gateway; no registered/running VMs. `HypervisorPresent=True`; WMI processor virtualization/SLAT flags false; VBox reports hardware virtualization and nested paging available. Windows feature-state query required elevation and was unavailable. | Host-only interface is useful groundwork, but successful VM launch/isolation is not established. Treat platform readiness as OPEN. |
| Network adapters | Wi-Fi Up; VirtualBox host-only adapter Up; wired Ethernet and Bluetooth PAN Disconnected | Adapter names/status only; physical address and Wi-Fi network identity intentionally omitted. |
| Repository/package structure | `central-service` Maven Spring Boot JAR; `ipfix-collector` Maven JARs for default IPFIX, NetFlow v9 classifier and Syslog classifier; desktop is Ant/NetBeans Java 17 source/target with `dist/CYBNEXIS.jar` and `lib/` dependencies | Observed package files: central 36,785,579 bytes; collector default 2,744,695; NetFlow v9 2,959,217; Syslog 2,959,211; desktop JAR 385,245. Size does not represent runtime resource needs. |

Configuration-variable checks recorded presence only; no values were printed. Common MariaDB configuration paths were checked for existence, not opened. No Windows feature, service, network, firewall, VM, database, or project runtime configuration was modified.

### Repository integration constraints discovered

- Collector defaults are disabled and loopback-bound. IPFIX, NetFlow v9 and Syslog each support explicit bind address, UDP port and source allowlist. Code defaults are UDP 4739, 2055 and 5514 respectively. Relevant source: [IpfixCollectorConfig.java](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixCollectorConfig.java), [NetflowV9Config.java](../ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9Config.java), [SyslogConfig.java](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogConfig.java).
- Dedicated central routes are `/api/v1/collector/ipfix/batches`, `/api/v1/collector/netflow-v9/batches`, and `/api/v1/collector/syslog/batches`. Collectors deliver HTTP(S) to central and have no database client.
- The existing mTLS test profile binds central to `127.0.0.1:18443`, requires client authentication, and uses file-backed H2. It does **not** by itself prove the required combined MariaDB + mTLS setup. A lab-only, owner-approved configuration overlay and isolated database are needed; do not change production defaults.
- IPFIX and NetFlow v9 listeners currently serialize provenance as `REAL`; Syslog provenance is configurable (`REAL`, `SIMULATION`, or `UNKNOWN`). A virtual traffic generator is not a physical exporter. Before virtual flow data is ingested, the owner must decide whether `REAL` means authenticated collector-originated data regardless of source, or whether the virtual-source flow requires an approved simulation-provenance implementation. No production or shared database may be used for virtual events.
- Existing central detection rules and the authorized Swing read APIs remain available, but this batch did not execute them or change source.

## Architecture option summary

| Option | Cost | Hardware/resource fit here | Isolation | Exporter coverage | Reproducibility / troubleshooting | Long-running suitability |
|---|---|---|---|---|---|---|
| A. Windows host processes only | No new software cost; commercial nProbe would add license cost | Lowest extra overhead; current free memory is still constrained | Mostly process/loopback isolation; not a separate guest boundary | CYBNEXIS runs natively. nProbe documents Windows probe mode for IPFIX/v9 but requires capture-driver setup and a per-server binary license. Open-source Linux flow tools are not native Windows tools. | Easy to inspect; reproducible configs are possible, but source OS differs from common open-source exporters. | Good only after memory, local DB, TLS and log/backup operations are qualified. |
| B. WSL 2 + isolated virtual networking | No-cost base feature; Linux distro installation/administration required | Lower overhead than a full desktop VM, but 8 GiB and low free memory are still limiting | WSL defaults to NAT; not isolated by itself. Firewall policy is required; mirrored networking changes host/guest reachability. | Strong Linux exporter availability once a distro is installed. | Medium setup; WSL networking and Windows firewall boundaries require careful troubleshooting. | Feasible for a short lab if resources and firewall controls pass; laptop sleep/update are risks. |
| C. VirtualBox VM(s) | Base package available; guest OS and approved packages required | Higher overhead. Current host has 8 GiB/2 cores and only 0.4 GiB free at check. VM viability is unproven. | Stronger: host-only/internal network can avoid bridging/NAT egress. Existing host-only adapter is a useful starting point. | Excellent Linux exporter/rsyslog compatibility. | High reproducibility via VM snapshots/export; more guest networking/debug effort. | Better separation; host resources and laptop sleep limit long soak tests. |
| D. Docker services | Docker Desktop may be free for some uses, but paid subscription rules apply to qualifying larger organizations | Docker's Windows requirements specify 8 GiB RAM plus SLAT/UEFI virtualization; current memory/diagnostic state is marginal/conflicting. | Docker `internal` networks can isolate container egress, but the daemon is not operational. | Strong image ecosystem; Linux packages available. | Reproducible, but image provenance and container-network debugging are needed. | Suitable only when daemon, policy and resource requirements are satisfied. |
| E. Hybrid Windows host + one Linux source VM | Lowest recurring cost using existing host and open-source source tools; no paid infrastructure assumed | Host stack plus one guest is the smallest arrangement that can exercise actual protocol exporters. Current RAM/CPU/headroom still require a preflight or a better host. | Host-only source subnet; collector binds only its lab adapter; central/OIDC/DB bind loopback; no bridge/NAT. | YAF/softflowd/rsyslog can generate actual IPFIX/v9/RFC5424 UDP traffic from virtual lab traffic. | Moderate; central services stay native, one source VM is portable and snapshotable. | Suitable for bounded test windows, not a production-scale soak on this laptop. |

## Recommendation and gate

Select **Option E** as the primary design because it minimizes new infrastructure and uses the existing host-only adapter while keeping the database and central API off the source network. Use a single Linux source VM and one protocol exporter at a time; keep central, collectors and Swing client as host processes. This design is a virtual lab, not a physical exporter test.

Do not build it on this machine until:

1. Owner/admin resolves the firmware/SLAT/Hyper-V/VirtualBox diagnostic conflict and approves a VM smoke test.
2. Available RAM and free disk are sufficient for the selected services; current snapshots do not demonstrate that.
3. The MariaDB version is approved and an isolated DB is provisioned. The existing 13.0.2 installation is not assumed supported.
4. The central mTLS test profile is combined with MariaDB using an explicitly isolated, reviewed lab-only configuration.
5. The owner resolves the virtual-flow provenance meaning/gap described above.
6. Test CA, individual collector identities, OIDC public client, reader roles, test-data retention, network allowlists and stop conditions are approved.

**Fallback:** WSL 2 source distro with host-only-equivalent traffic restrictions enforced by approved Windows/Hyper-V firewall policy. WSL is not a substitute for an isolation policy; do not use its default NAT and claim a sealed lab. If local host memory or isolation checks fail, use a separate owner-provided lab host on an isolated VLAN rather than weakening network controls.

## Evidence and source references

Environment values above are from local read-only Windows CIM/PowerShell, Java/Maven version probes, `VBoxManage list hostinfo/list vms`, WSL/Docker status commands, and artifact inventories on 2026-11-27. No external scan was run.

Official references consulted (accessed 2026-11-27):

- [Microsoft WSL installation requirements](https://learn.microsoft.com/en-us/windows/wsl/install) and [WSL networking modes](https://learn.microsoft.com/en-us/windows/wsl/networking)
- [Docker Desktop Windows installation/system requirements](https://docs.docker.com/desktop/setup/install/windows-install/)
- [Oracle VirtualBox networking modes](https://www.virtualbox.org/manual/ch06.html#networkingmodes)
- [softflowd upstream README](https://github.com/irino/softflowd), [manual](https://github.com/irino/softflowd/blob/master/softflowd.8), and [license](https://github.com/irino/softflowd/blob/master/LICENSE)
- [YAF official overview](https://tools.netsa.cert.org/yaf/), [manual](https://tools.netsa.cert.org/yaf/yaf.html), [installation/dependencies](https://tools.netsa.cert.org/yaf/install.html), [license](https://tools.netsa.cert.org/yaf/license.html), and [official downloads/checksums](https://tools.netsa.cert.org/yaf/download.html)
- [nProbe official modes](https://www.ntop.org/guides/nprobe/configurations.html), [Windows/licensing](https://www.ntop.org/guides/nprobe/introduction.html), and [export version/template options](https://www.ntop.org/guides/nprobe/cli_options.html)
- [rsyslog forwarding](https://docs.rsyslog.com/doc/configuration/modules/omfwd.html), [RFC 5424 templates](https://docs.rsyslog.com/doc/reference/templates/templates-reserved-names.html), [installation](https://docs.rsyslog.com/doc/getting_started/installation.html), and [upstream source/license](https://github.com/rsyslog/rsyslog)
- [Keycloak administration guide](https://www.keycloak.org/docs/latest/server_admin/) and [Apache-2.0 upstream](https://github.com/keycloak/keycloak)

## Batch 9 deliverables

- [R17 blocker resolution plan](./phase4-batch9-r17-blocker-resolution-plan.md)
- [Infrastructure prerequisites matrix](./phase4-batch9-infrastructure-prerequisites-matrix.md)
- [Recommended isolated lab architecture](./phase4-batch9-recommended-lab-architecture.md)
- [Network topology and port matrix](./phase4-batch9-network-topology-port-matrix.md)
- [Exporter compatibility matrix](./phase4-batch9-exporter-compatibility-matrix.md)
- [Certificate and OIDC preparation guide](./phase4-batch9-certificate-oidc-preparation-guide.md)
- [Virtual lab test execution plan](./phase4-batch9-virtual-lab-test-execution-plan.md)
- [Resource and capacity assessment](./phase4-batch9-resource-capacity-assessment.md)

**Conclusion:** Batch 9 closes the design/documentation portion of R17, not the infrastructure blocker itself. No software or lab was installed or started. Pilot readiness remains blocked; Phase 4 Step 5 remains PARTIAL.
