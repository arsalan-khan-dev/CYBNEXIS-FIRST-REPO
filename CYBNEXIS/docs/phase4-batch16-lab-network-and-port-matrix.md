# CYBNEXIS — Batch 16 Lab Network and Port Matrix

**Status:** Proposed topology only. No addresses, routes, firewall rules,
listeners or bindings were changed.

## Addressing and trust zones

| Node / interface | Address | Purpose | Status / constraint |
|---|---|---|---|
| Existing Windows host-only adapter `Ethernet 2` | `192.168.56.1/24` | Potential isolated collector-ingress address | Read-only observed Up; its interface routes have no default gateway. Reuse requires network-owner approval and subnet/VPN conflict review. |
| Disposable exporter VM | `192.168.56.10/24` | IPFIX, NetFlow v9 and Syslog source | Proposed only; no VM exists or was started. Configure one host-only NIC and no default route; never bridge or NAT. |
| Collector ingress | Host-only address on approved collector host | UDP receive ports | Bind only after approval; allow only the registered source address. Host-only adapter existence is not proof of traffic isolation. |
| Central service | Loopback/private service network only | Authenticated ingestion and analyst APIs | Proposed lab HTTPS endpoint TCP 18443. Review a lab-only configuration retaining mandatory mTLS; the existing H2 mTLS test profile is not a MariaDB deployment. |
| MariaDB | Loopback/private DB segment, TCP 3306 | Central persistence | Disposable, owner-approved supported version only; reachable by central service, never by collectors, exporters or desktop. |
| Test OIDC issuer | Loopback/private service network, proposed TCP 18444 | OIDC discovery/JWKS and PKCE flow | Not provisioned; use only an approved nonproduction issuer. |
| Swing desktop | Loopback/private client zone | Event/alert readback via central API | No DB route or database credentials. PKCE callback binds to loopback/ephemeral port. |
| Offline test CA | Offline storage; no listener | Issue test server/client certificates after approval | Keep private keys outside repository and separate from production PKI. |

Before any network use, the network owner must confirm `192.168.56.0/24`
does not conflict with VPN, corporate, home or other lab routes. A host-only
network without a guest default route is a design prerequisite, not verified
guest isolation. The host itself has a Wi-Fi default route; egress isolation
and effective firewall rules have not been tested.

## Proposed allowed flows

| Source | Destination | Protocol / port | Purpose | Required restriction |
|---|---|---|---|---|
| Disposable IPFIX source | Collector host-only IP | UDP 4739 | IPFIX v10 templates and data | Only registered source to collector ingress; `SIMULATION`; no route to other zones. |
| Disposable NetFlow v9 source | Collector host-only IP | UDP 2055 | NetFlow v9 templates and data | Same restriction; record source software and Source ID. |
| Disposable Syslog source | Collector host-only IP | UDP 5514 | RFC 5424 messages | Same restriction; hostname/source labels are not cryptographic identity. |
| Three collector processes | Central service | HTTPS TCP 18443 (proposed) | Protocol batch ingestion | Mandatory mTLS, server hostname verification, per-protocol client identity/allowlist, no plaintext fallback. |
| Central service only | MariaDB | TCP 3306 | Persistence and processing | Private/loopback only; central least-privilege DB account. |
| Desktop | Central API | HTTPS TCP 18443 (proposed) | OIDC-authorized readback | Reader permission only; no database connection. |
| Desktop / central | Test OIDC issuer | HTTPS TCP 18444 (proposed) | Discovery, JWKS and PKCE | Nonproduction issuer only; no public listener. |
| Desktop browser callback | Desktop process | Loopback ephemeral TCP | OIDC authorization callback | Loopback only; no inbound LAN access. |

The central production profile defaults to TCP 8443 unless configured
otherwise; the proposed 18443 lab port must be explicitly reviewed and must
not disable TLS or client authentication. The ports in this matrix are a
design, not current listeners or a firewall request. Do not use PostgreSQL
5432 as a substitute for MariaDB.

## Current conflict snapshot

On 2026-11-28, no host TCP listener was observed on 3306, 8080, 8443, 18443
or 18444, and no UDP endpoint was observed on 4739, 2055 or 5514. PostgreSQL
18 is running and bound on 5432; Docker reported existing container port
mappings on 5432/5434. These existing services were not connected to,
identified by container name, stopped or modified. They do not prove future
lab ports are reserved.

Windows Firewall profiles are enabled, but the effective rules were not
reviewed. No firewall allow/deny rule, route, interface or service binding was
changed. No source-to-host packet or egress test was performed.
