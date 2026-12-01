# CYBNEXIS Batch 27 — University Host Assessment

**University host qualification:** BLOCKED  
**Host actually inspected:** Current session workstation only; university
ownership and authorization were not established  
**Changes made:** None

## Measured host facts

| Item | Observation |
|---|---|
| OS | Windows 10 Pro, 64-bit, version 10.0.19045, build 19045 |
| CPU | Intel Core i5-7300U, 2 cores / 4 logical processors |
| RAM | 7.9 GiB total; approximately 0.45 GiB free at inspection |
| Disk | C: 9.8 GiB free; D: 31.2 GiB free; project volume E: 12.9 GiB free |
| Java | OpenJDK `java` and `javac` 21.0.12 available |
| Project Java targets | Desktop Ant build uses source/target 17; central service and collectors require Java 21 |
| Build tools | Ant, Maven, and Gradle unavailable on PATH; no root Maven/Gradle wrapper found. Root `build.xml` and Maven POMs exist. |
| Container runtime | Docker CLI and local engine 29.7.2 available; not confirmed as university-approved |
| Virtualization | Windows hypervisor present; firmware virtualization flag reported false. VirtualBox host-only and WSL virtual adapters exist. This does not qualify the machine as an approved VM host. |
| Network | Wi-Fi up, VirtualBox host-only up, WSL virtual adapter up, Ethernet disconnected. Routes exist, but no approved VLAN or permitted paths are documented. |
| Database tools | `psql` client 18.6 available; no MySQL/MariaDB client found |
| Database service | Windows service `postgresql-x64-18` is running. Server was not queried; a server version was not independently verified. |
| Available memory for tests | Low at inspection; no heavy build/test suite was started |

## Local listener observations

Read-only local listener inventory found:

- TCP 8080: Java central service.
- TCP 5432: listeners associated with `postgres` and `com.docker.backend`.
- No listeners on TCP 8443, 3306, 4739, 2055, 514, 5514, or 6514; no UDP
  listeners on the checked collector ports.

The local central service is the previously assessed loopback `dev` instance,
not a university deployment. Its readiness response reports `database: UP`
without identifying the engine. The PostgreSQL service/listener is not
approved or identified as CYBNEXIS and was not accessed.

## Qualification

The current host is not accepted as a university lab or production host:
university ownership, OS support policy, network authorization, resource
headroom, build-tool installation, database ownership, and virtualization
approval remain unverified. No external network scans, service installation,
or configuration changes were performed.
