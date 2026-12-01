# CYBNEXIS — Batch 16 Infrastructure Reassessment Report

**Assessment date:** 2026-11-28  
**Mode:** Read-only diagnostics; no provisioning or configuration changes.  
**Decision:** **BLOCKED — current host is not suitable for the full integration
lab.**

## Executive result

The current Windows host remains below the previously documented resource
gate. The strongest blockers are 7.87 GiB installed RAM with less than 0.5 GiB
available in sampled readings, and a maximum of 31.21 GiB free on one volume
against the proposed 40 GiB dedicated-free-space threshold. VM guest execution
and isolation are not demonstrated. Docker's Linux engine is responsive, but
there is no local MySQL/MariaDB image and the host has insufficient headroom
for a full-stack run. No suitable owner-authorized alternative host was
identified during this assessment.

**Recommendation:** defer qualification on this host. Request an already
authorized dedicated lab machine or isolated VM host that meets the resource,
network, database, PKI, identity and owner-approval gates in the
[decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md).
Cloud is not assumed to be authorized.

## Read-only measurements

| Area | Current observation | Readiness |
|---|---|---|
| OS | Windows 10 Pro, build 19045 | Identified; no configuration changed. |
| CPU | Intel Core i5-7300U; 2 physical cores, 4 logical processors | Meets the old logical-processor count only; full workload capacity is unmeasured. |
| Memory | 8,056 MiB total. At 10:46 local, CIM reported 426 MiB available and the performance counter 383 MiB; earlier samples ranged as low as 276 MiB. | FAIL: below 16 GiB physical and 4 GiB available gates. The readings are snapshots and fluctuate. |
| Disk | C: 11.80 GiB free; D: 31.21 GiB; E: 13.81 GiB. | FAIL: maximum observed free space on one volume is below 40 GiB dedicated. Free space across volumes is not treated as one allocatable lab volume. |
| Windows virtualization signals | `HypervisorPresent=True`; CPU CIM reports VM monitor mode and SLAT false. `vmcompute` is running; `Get-VMHost` is unavailable. | UNVERIFIED. These signals do not demonstrate that an isolated guest can start. |
| VirtualBox | Version 7.2.16 executable exists at `C:\Program Files\Oracle\VirtualBox\VBoxManage.exe`, but `VBoxManage` is not on PATH. `VBoxSDS` service is stopped. | Installed files do not establish guest capability. No VM command was run and no guest was started. |
| Host-only networking | VirtualBox adapter `Ethernet 2` is Up at `192.168.56.1/24`; its observed routes have no default gateway. The host's Wi-Fi has the default route. | Host-side adapter exists; no guest is attached and guest egress isolation is untested. |
| Firewall | Domain, Private and Public profiles report enabled; default actions are `NotConfigured`. | Effective rules and a guest traffic boundary were not verified or changed. |
| Docker/Testcontainers | Docker 29.7.2 Linux server responds read-only and reports 4 CPUs and 4,035,502,080 bytes (~3.76 GiB) for its server environment. Testcontainers dependencies are cached in Maven. | Backend exists but consumes a constrained host environment. No container was created or started. |
| Local database images | Docker image query found no MySQL or MariaDB image. | MySQL Testcontainers execution would require an image not locally available; no pull was attempted. |
| MariaDB files | MariaDB 13.0.2 binaries exist under `C:\Program Files\MariaDB 13.0\bin`. No MariaDB service/process or TCP 3306 listener was found; `mariadb` is not on PATH. | Not a provisioned or approved test database. Version support and connection compatibility are unverified. |
| Database client/runtime | Central POM uses MySQL Connector/J and Flyway's MySQL module. | Does not establish compatibility with the installed MariaDB 13.0.2. Project-supported MariaDB version is not declared. |
| Existing PostgreSQL | `postgresql-x64-18` is Running/Automatic; Windows listens on `0.0.0.0:5432` and `:::5432`. Docker also reports existing container port mappings on 5432/5434. | Existing, unrelated database infrastructure. It was not connected to or inspected by container name, stopped, or repurposed. Owner review is required before any lab port decisions involving it. |
| Java/build | JDK/Javac 21.0.12 and Maven 3.9.9 are available. Desktop sources compile at Java release 17; collectors/central use Java 21. | Runtime versions are available; this does not qualify the database or host capacity. |

### Port conflict snapshot

No TCP listener was found on the proposed CYBNEXIS central ports 8080, 8443
or 18443, the proposed OIDC port 18444, or the MariaDB port 3306. No UDP
endpoint was found on collector ports 4739, 2055 or 5514. TCP 5432 is already
occupied by the PostgreSQL service and published by existing Docker workloads;
it is not the proposed MariaDB port and must not be used or disturbed.

These are point-in-time observations only. They are not authorization to bind
listeners or a guarantee that a port will remain free.

## Comparison with Batch 9 and Batch 10

| Capability | Batch 9/10 record | Batch 16 observation | Change / disposition |
|---|---|---|---|
| CPU | 2 cores / 4 logical | 2 cores / 4 logical | No material change; capacity remains marginal. |
| Physical memory | 8,055 MiB; about 0.4 GiB free in Batch 9 and about 0.54 GiB in Batch 10 | 8,056 MiB; sampled available memory 276–456 MiB | Installed capacity is effectively unchanged; current free headroom is lower. |
| Disk | D: maximum free space 31.2 GiB | D: 31.21 GiB; C: 11.80 GiB; E: 13.81 GiB | Essentially unchanged; no single volume meets the proposed 40 GiB dedicated gate. |
| Virtualization | VirtualBox host-only adapter and conflicting Windows/VirtualBox capability signals; no guest evidence | VirtualBox 7.2.16 files and host-only adapter exist; VBox service is stopped, VMMonitor/SLAT remain false, no guest test | Still UNVERIFIED; do not infer guest capability. |
| Network isolation | Host-only interface existed; no guest attached | `192.168.56.1/24` still Up, no default route on that adapter; no guest attached | Host groundwork persists; guest isolation remains unproven. |
| Docker | CLI present but engine unavailable in Batch 9/10 | Docker 29.7.2 Linux engine responds; no MySQL/MariaDB image is local | Engine availability improved, but resource, image and authorization gates remain. |
| MariaDB | MariaDB 13.0.2 files, no running DB; version unapproved | MariaDB 13.0.2 files remain; no process/service/3306 listener; no MySQL/MariaDB container image | Still no approved or tested database target. |
| Other database | No relevant service used for the lab | PostgreSQL 18 is already running on 5432; Docker reports existing container mappings on 5432/5434 | New observed occupied ports; do not connect to or alter them. |
| Java/Maven | JDK 21.0.12 / Maven 3.9.9 | JDK 21.0.12 / Maven 3.9.9 | Available; not a blocker by itself. |

Batch 10's proposed engineering gates remain the planning baseline: at least
16 GiB physical RAM, 4 logical processors, 40 GiB dedicated free disk, and
4 GiB available memory after ordinary workload. A later 60-minute low-rate
qualification must also preserve at least 1.5 GiB available memory, average
CPU below 80%, no sustained paging for 10 minutes, at least 20 GiB remaining
disk, and no crashes, event loss, duplicates, or unauthorized egress. These
are proposed lab acceptance thresholds, not vendor guarantees.

## Scope and limitations

Only read-only OS/CIM, filesystem metadata, service/port, adapter/route,
Java/Maven, Docker status/image and project-source/dependency checks were
performed. Docker status and published-port listings were read only. No
container, VM, database or application service was started. No database
connection, production infrastructure access, network/firewall change,
certificate creation, software installation or test telemetry generation
occurred. No `VBoxManage` command was invoked because the service state is
unknown and no VM execution was authorized.

**Phase 4 Step 5 remains PARTIAL. Deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** The current lab decision is BLOCKED until an authorized host and
all prerequisite owners are confirmed.
