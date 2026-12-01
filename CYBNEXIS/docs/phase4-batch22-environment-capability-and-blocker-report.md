# CYBNEXIS Batch 22 — Environment Capability and Blocker Report

**Assessment date:** 2026-11-29  
No infrastructure was started, installed, reconfigured or exposed during this
inventory. Observed resource values are time-sensitive.

## Host inventory

| Capability | Classification | Observation |
|---|---|---|
| Operating system | AVAILABLE | Windows 10 Pro 64-bit, build 19045. |
| CPU | AVAILABLE | Intel Core i5-7300U, 2 cores / 4 logical processors. |
| RAM | AVAILABLE BUT CONSTRAINED | 7.87 GB total; approximately 0.5–0.7 GB free during checks. |
| Disk | AVAILABLE | E: 21.29 GB total, approximately 13.29 GB free. |
| Java | AVAILABLE | JDK/Javac 21.0.12. Desktop sources compile at release 17. |
| Maven | AVAILABLE | Maven 3.9.9 at `C:\Tools\apache-maven-3.9.9\bin\mvn.cmd`. |
| Ant | BLOCKED | No Ant command found in PATH; project includes `build.xml`. |
| Desktop MariaDB | AVAILABLE BUT NOT CONFIGURED FOR CENTRAL | XAMPP MariaDB 10.4.32; local `cybnexis` database exists with 12 tables. It is the desktop database, not the central telemetry store. |
| Central service | AVAILABLE BUT NOT QUALIFIED | Java process observed on `127.0.0.1:8080`, using the development profile/H2 based on prior runtime inspection. Current unauthenticated liveness and readiness probes both returned HTTP 401. |
| Collector processes | BLOCKED | No IPFIX 4739, NetFlow v9 2055, Syslog 5514 or Syslog TLS 6514 listener observed. |
| Exporter/device | BLOCKED | No approved router, firewall, switch, appliance or external exporter was identified or configured. |
| Isolated test network | REQUIRES OWNER APPROVAL | Existing Wi-Fi, host-only/Ethernet and WSL interfaces do not establish an approved isolated environment. No network scan was performed. |
| PKI / exporter credentials | BLOCKED | No approved exporter certificate, trust anchor, revocation source or device-to-credential binding is configured in the inspected runtime. |
| Desktop central authentication | BLOCKED | `backend.mode=LEGACY`; central URL is blank; desktop OIDC is disabled and endpoints/client/audience are empty. |

## Network and database safety observations

- MariaDB was observed listening on `0.0.0.0:3306` and `[::]:3306`. This
  means the server is bound beyond loopback; actual remote reachability was not
  tested. Do not treat this as an approved deployment. Restricting the bind,
  firewall or account policy requires owner authorization and was not done.
- A prior local inspection for the desktop setup found that MariaDB root
  accepted a local connection without a password. This was not re-tested in
  Batch 22. Review root authentication and host ACLs with the database owner.
- The desktop JDBC configuration points to local MariaDB and has SSL disabled.
  It must not be repurposed as a remote or central-service connection.
- The central development profile uses in-memory H2, not the desktop
  `cybnexis` database. The isolated test profile also uses H2.
- Current probes to `/actuator/health/liveness` and
  `/actuator/health/readiness` returned HTTP 401 without credentials; no
  current health state is asserted from those responses.

## Approval gates

**REQUIRES OWNER APPROVAL:** authorize a specific device/exporter and change
window; establish a segmented isolated network; approve certificate issuance,
revocation and asset binding; approve any MariaDB bind/firewall/account changes;
and authorize central deployment/identity-provider configuration.

Until those gates are met, only offline source and isolated in-memory tests
are appropriate. No external device was contacted.
