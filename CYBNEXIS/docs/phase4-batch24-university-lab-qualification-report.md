# CYBNEXIS Batch 24 — University Lab Qualification Report

**Result:** BLOCKED — no authorized university lab was accessible or
identified in this session  
**Assessment date:** 2026-11-30  
**Network probes or traffic generation:** none

## Local host inventory

The inspected machine is a Windows workstation, not a qualified lab host:

| Capability | Observation | Classification |
|---|---|---|
| RAM/CPU/storage | Approximately 8.06 GiB RAM, 4 logical CPUs, about 1.38 GiB available at inspection. Largest listed free volume was about 31.21 GiB. | **BLOCKED** against the prior proposed lab gate of 16 GiB RAM, 4 GiB available, and 40 GiB free disk. |
| Network adapters | Wi-Fi active; VirtualBox Host-Only adapter active; WSL virtual Ethernet active; physical Ethernet disconnected. | **AVAILABLE BUT NOT QUALIFIED**; adapters do not prove an isolated lab or approved routing. |
| Virtualization | `vmcompute` running; VBoxSDS stopped; `VBoxManage` and `virsh` not found. | **BLOCKED / UNVERIFIED**; no approved guest or lab appliance was identified. |
| Docker | Docker CLI installed, but connection to the local Docker engine pipe failed because the daemon was not running. | **AVAILABLE BUT NOT CONFIGURED**; no container was started. |
| Database | XAMPP MariaDB is active locally but has wildcard listeners, disabled TLS, and the Batch 23/24 account findings. | **NOT QUALIFIED** as an approved isolated lab database. |
| Central service | Local Java service listener observed on loopback port 8080. | **AVAILABLE FOR LOCAL DEVELOPMENT ONLY**; not proof of an approved central deployment. |
| Collector listeners | No listener was observed at the inspected IPFIX/NetFlow/Syslog default ports. | **NOT RUNNING** at inspection. |

## University lab assets and authorization

No university lab access details, owner approval, lab inventory, or separate
isolated test network were supplied. No approved router/firewall/switch,
virtual network appliance, database host, exporter, model, firmware, exporter
address, template configuration, or permitted source was identified.
Permission to generate test traffic was not established.

The local VirtualBox Host-Only and WSL adapters are not evidence of an
isolated lab: there is no verified guest attachment, approved route policy,
egress restriction, or owner authorization. The current workstation also
fails the prior proposed full-stack resource gates.

## Required prerequisites

1. Named university lab owner and written test authorization/window.
2. Approved device/exporter with model, firmware, identity, supported
   telemetry protocol/security features, template settings, and device
   administrator.
3. Separate isolated source network with documented routes, ACLs, ports,
   egress restrictions, and stop conditions.
4. Approved host for collectors/central service meeting capacity gates.
5. Approved supported database host, dedicated test schema, backup/restore
   plan, and least-privilege accounts.
6. Test PKI, unique identities, certificate expiry/revocation process, and
   OIDC test provider if desktop readback is in scope.
7. Explicit permission for harmless traffic and clear SIMULATION/UNKNOWN
   labeling for any generated data.

No unauthorized network was scanned or probed, no device was contacted, and
no traffic was generated. Qualification remains BLOCKED until the owner
provides an authorized lab and evidence for the above prerequisites.
