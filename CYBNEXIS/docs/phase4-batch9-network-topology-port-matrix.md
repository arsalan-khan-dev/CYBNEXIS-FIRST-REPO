# CYBNEXIS Batch 9 — Network Topology and Port Matrix

**Status:** Proposed only. No addresses, routes, firewall rules, listeners or service bindings were changed.

## Address plan

| Node/interface | Proposed address | Purpose | Status |
|---|---|---|---|
| Windows VirtualBox host-only adapter | `192.168.56.1/24` | Observed host-only interface address; collector UDP ingress only after explicit binding. | Existing; do not alter without approval. |
| Linux source VM host-only NIC | `192.168.56.10/24` | Source of IPFIX/NetFlow v9/Syslog packets. | Proposed; verify subnet/VPN/route conflicts first. |
| VM default gateway | None | Prevent source VM from routing to host physical LAN/Internet. | Required policy. |
| Central/MariaDB/OIDC | Loopback only (`127.0.0.1`) | Not reachable from guest network. | Proposed; verify effective bind/listener config during authorized setup. |

Virtual source traffic addresses may use isolated private subnets or RFC 5737
documentation ranges inside a guest network namespace. They must not be
routed onto a physical network. The exporter identity, guest Source ID/domain
and test deployment ID are recorded in evidence.

## Port matrix

| Source | Destination | Protocol/port | Purpose | Restriction |
|---|---|---|---|---|
| Linux source VM | Windows host-only IPFIX listener | UDP 4739 | IPFIX v10 template/data packets | Only `192.168.56.10` to `192.168.56.1`; collector source allowlist and host firewall policy. |
| Linux source VM | Windows host-only NetFlow v9 listener | UDP 2055 | NetFlow v9 template/data FlowSets | Same source/destination restriction; capture and record Source ID. |
| Linux source VM | Windows host-only Syslog listener | UDP 5514 | RFC 5424 Syslog messages | Same restriction; current CYBNEXIS input is UDP, not TCP/TLS or RFC 3164. |
| Collector JVMs | Central API loopback | TCP 18443 HTTPS/mTLS | Dedicated collector batch routes | Existing `application-mtls-test.yml` uses 127.0.0.1:18443 with client-auth required, but uses H2. MariaDB combination needs reviewed lab-only config. |
| Central service | MariaDB loopback | TCP 3306 | Central persistence | DB bound to loopback only; collector processes must have no DB access. |
| Swing desktop/browser | Central API loopback | TCP 18443 HTTPS | Authorized event/detection/alert/incident readback | Test reader only; verify `EVENT_READ` and `DETECTION_READ` authorization separately. |
| Desktop/browser + central validator | OIDC provider loopback | TCP 18444 HTTPS (planned) | OIDC discovery/JWKS/PKCE token flow | Candidate port, not an app default. Test CA must be trusted by both Java clients; no public listener. |
| Swing desktop | Loopback callback | TCP, ephemeral | Authorization Code with PKCE callback | Bind to loopback per existing desktop implementation; do not open a firewall port to the LAN. |
| Collector health endpoints | None by default | Optional ports disabled unless configured | Diagnostics | Keep disabled or loopback-only; do not expose to source or physical LAN. |

Current code defaults for collector listeners are disabled and loopback-bound;
the listed UDP ports are defaults, not currently open listeners. Central API
routes are:

- `POST /api/v1/collector/ipfix/batches`
- `POST /api/v1/collector/netflow-v9/batches`
- `POST /api/v1/collector/syslog/batches`

## Trust boundaries and firewall intent

1. Source VM can emit only to the host-only collector address/three UDP ports.
   No routed egress, bridge, NAT, port forwarding or inbound management from
   the physical LAN.
2. Collectors accept only their protocol's approved source allowlist and send
   only to central HTTPS. mTLS applies to collector-to-central, not the
   UDP exporter-to-collector hop.
3. Central service authenticates collector client certificates, maps each
   identity to the allowed collector/deployment, and alone accesses MariaDB.
4. MariaDB is bound to `127.0.0.1` and not published on the host-only NIC.
5. OIDC and desktop API traffic stay on loopback. A public desktop client has
   no embedded client secret.

Firewall implementation and exact process rules are **owner-approved setup
work**, not part of this assessment. Use narrowly scoped executable, local
address, remote address, protocol and destination-port rules. Verify the
guest has no default route and that a guest-to-Internet test is blocked before
sending lab telemetry. Do not change the Wi-Fi, Ethernet, routing, firewall,
or VirtualBox adapter during Batch 9.

## Host-only vs internal network

The current host-only adapter provides a route for guest-to-host collector
traffic without a physical gateway. Confirm its subnet is not used by an
active VPN or route. VirtualBox internal networking is more isolated from the
host but cannot directly reach a host collector without adding a controlled
interface or relay. Do not use bridged mode. Avoid NAT for the source VM
unless its egress is explicitly disabled and proven.

This arrangement separates logical service paths but puts central, DB and
OIDC processes on one host. It is not equivalent to separate security
domains/VMs and is not production deployment topology.
