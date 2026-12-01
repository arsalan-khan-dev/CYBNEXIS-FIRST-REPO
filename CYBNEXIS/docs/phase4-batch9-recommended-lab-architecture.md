# CYBNEXIS Batch 9 — Recommended Isolated Lab Architecture

## Batch 10 feasibility decision

The original Windows-host + one Linux source VM diagram below is retained as
a **conditional topology reference**, not an instruction to use the current
host. Batch 10 measured only about 0.54 GiB free RAM in a fresh read-only
snapshot and classified the host **CURRENTLY UNSAFE** for the whole stack.
Guest execution is **UNVERIFIED**. Do not start it on this host.

Prefer an already owner-authorized isolated VM/host that has sufficient
capacity for the complete service and database stack and a separate
source/exporter zone. If none exists, use a dedicated lab machine with owner
approval or defer until an upgraded/replacement host passes measured gates.
Cloud is not approved by default. See the [Batch 10 comparison and thresholds](./phase4-batch10-infrastructure-feasibility-provenance-report.md)
and [decision register](./phase4-batch10-decision-register.md).

Virtual sources must use `SIMULATION` under the proposed
[provenance policy](./phase4-batch10-telemetry-provenance-policy-proposal.md).
The current IPFIX/NetFlow v9 collector implementation cannot enforce this
classification; do not ingest virtual flow data until an approved
implementation change is available.

## Recommendation

The **host + one Linux source VM** hybrid was the Batch 9 design
recommendation. Batch 10 supersedes it as an immediate deployment
recommendation: use it only on a host that passes the Batch 10 capacity,
guest, isolation and owner-approval gates. The current Windows host does not
pass those gates.

```text
             VirtualBox host-only network (no gateway, no bridge)
  Linux source VM 192.168.56.10/24
  - softflowd: NetFlow v9 / IPFIX from controlled guest traffic
  - rsyslog: RFC 5424 over UDP
               |
               | only UDP 4739, 2055, 5514 to 192.168.56.1
               v
  Windows host-only adapter 192.168.56.1
  - CYBNEXIS IPFIX / NetFlow v9 / Syslog collector processes
  - collector source allowlist = lab source address
  - encrypted spool in disposable lab-only directories
               |
               | HTTPS + mTLS, loopback only
               v
  Central service 127.0.0.1:18443
  - dedicated lab deployment ID and reviewed lab-only config
  - authenticated event/alert/incident APIs
       |                         |
       | TCP, loopback only      | HTTPS, loopback
       v                         v
  Isolated MariaDB          OIDC provider (candidate Keycloak)
  127.0.0.1:3306            127.0.0.1:18444
       ^                         ^
       |                         |
       +----------- Swing desktop (same Windows host) -----------+
                 HTTPS central API + browser PKCE login
```

The current host-only adapter is observed at `192.168.56.1` with no default
gateway. `192.168.56.10/24` is a proposed guest address only; confirm that
the subnet does not conflict with routes/VPNs and secure owner approval before
assigning it. Use no bridged NIC and no guest default route. Do not connect
this lab to production or the public Internet.

## Logical trust zones and limitations

| Zone | Resident services | Reachability rule |
|---|---|---|
| Virtual source | One disposable Linux VM and controlled traffic/log generation | Guest may send only to the host-only collector IP/approved UDP ports. No route to Wi-Fi/LAN/public networks. |
| Collector ingress | Three CYBNEXIS collector entry points on Windows | Bind to the host-only address, use only the guest address in the source allowlist. Collector JVMs must not have database credentials or DB route. |
| Central service | CYBNEXIS API, listener restricted to `127.0.0.1:18443` | Collectors and desktop on the same host use HTTPS with TLS verification; mTLS required for ingestion. |
| Database | Isolated MariaDB schema/data directory | Bind to loopback; central service only. Use a disposable lab database and reviewed supported server version. |
| Identity provider | Local test OIDC realm, candidate Keycloak | HTTPS loopback only; realm/client/test users are lab-only. Desktop callback is loopback-only and dynamically allocated as implemented. |
| Desktop | Swing application on the host | Connects to the loopback central API and OIDC issuer; no secret client credential. |

This is **logical segmentation on one Windows host**, not a strong boundary
between untrusted service processes. Separate-VM central/DB/identity placement
would improve separation but is not the recommended first build because the
host has only 8 GiB RAM and two CPU cores. Never use retained or production
data in this design.

## Why not start today

- No VM exists; Windows and VirtualBox virtualization diagnostics conflict.
- At inspection, only about 0.4 GiB RAM was free. The local MariaDB binary is
  not running and its version is not approved.
- Docker engine is unavailable. The mTLS test profile uses H2, not MariaDB.
- Virtual flow collectors currently label exported flow events `REAL`.
  The owner must resolve the meaning/acceptance of virtual-test provenance
  before ingesting those events. See [provenance gate](./phase4-batch9-certificate-oidc-preparation-guide.md#virtual-test-data-and-provenance).

## Fallback

If VirtualBox guest execution is unavailable, use WSL 2 for the Linux source
processes only after an authorized operator provisions a separate distro and
enforces explicit firewall restrictions. WSL's default NAT is not an
isolation control; do not allow general egress or claim it is sealed. If
those controls or resource targets cannot be met, move the same source-only
VM to a dedicated owner-provided lab host/VLAN. No fallback authorizes a
firewall or virtualization change in this batch.

## Lifecycle

1. Owner approves host, subnet, source traffic, software versions, provenance
   semantics and stop conditions.
2. Verify local route/subnet conflict, hypervisor capability, RAM/disk
   headroom, service binding and firewall plan. Do not bridge the VM.
3. Use signed official distribution packages or pinned upstream sources;
   verify published checksums/signatures and record licenses.
4. Configure test-only services with isolated paths, DB, deployment ID,
   collector IDs and certificates. Store secrets outside the repository.
5. Start only one exporter protocol at a time; send controlled traffic.
6. Follow event through packet, template, parser, encrypted spool, mTLS
   ingestion, DB row, processing state, detection/alert, authorized API and
   Swing detail view.
7. Stop the lab between scenarios; retain only approved redacted evidence.
   Never export private keys, passwords, bearer tokens or sensitive packet
   payloads into reports.

Detailed addresses and ports are in the [network matrix](./phase4-batch9-network-topology-port-matrix.md); prerequisites are in the [matrix](./phase4-batch9-infrastructure-prerequisites-matrix.md).

## Supporting documentation

- Microsoft documents WSL's default NAT and alternative networking behavior:
  [WSL networking](https://learn.microsoft.com/en-us/windows/wsl/networking).
- VirtualBox documents host-only, internal, NAT and bridged modes:
  [Virtual networking](https://www.virtualbox.org/manual/ch06.html#networkingmodes).
- Docker Desktop requires WSL2/virtualization capability and 8 GB RAM on
  Windows 10; the installed CLI currently cannot reach its engine:
  [Windows requirements](https://docs.docker.com/desktop/setup/install/windows-install/).
