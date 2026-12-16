# CYBNEXIS — Real Home Network Deployment & Acceptance Report

**Date:** 2026-12-02  
**Workspace:** `c:\Users\Saad\.gemini\antigravity\scratch\CYBNEXIS-FIRST-REPO`  
**Host OS:** Windows 10 Pro (`10.0.19045` Build `19045`, Intel Core i5-2400S, `11.98 GB` RAM)  
**Selected Telemetry Mode:** **Option 5 — Passive Host-Local Syslog Telemetry (`provenance = UNKNOWN`)**  
**Acceptance Verdict:** **OPERATIONAL (Loopback Host-Local Deployment Verified)** — Real host TCP connection metadata observed on the home PC is ingested via RFC 5424 Syslog over `127.0.0.1:5514` UDP, spooled with AES-256 encryption, delivered over X.509 mTLS HTTPS (`127.0.0.1:8445`), persisted in MySQL `8.4.9` (`cybnexis_local`), and displayed in the OIDC PKCE-authenticated Java 17 Swing Desktop (`CYBNEXIS.jar`).

---

## 1. Home Network Discovery & Architecture Decision

Read-only inspection of the authorized home host established:

| Property | Observed Value |
|---|---|
| **Wi-Fi Adapter** | `Qualcomm Atheros AR938x Wireless Network Adapter` |
| **Host IPv4 / Subnet** | `192.168.18.19/24` |
| **Default Gateway / DNS** | `192.168.18.1` (ARP MAC `FC-18-03-58-33-9C`) |
| **Gateway Hardware** | **Huawei OptiXstar EG8147X6-10** (Nayatel FTTH ONT, confirmed via `ProductName = 'EG8147X6\x2d10'` on `GET http://192.168.18.1/`), **not** a TP-Link router |

Because the ISP-managed Huawei ONT does not provide IPFIX, NetFlow v9, user-configurable port mirroring, or unrestricted remote Syslog export, the user explicitly approved **Option 5** (passive host-local telemetry on the Windows PC labeled `UNKNOWN` provenance).

---

## 2. Implemented Host-Local Telemetry Path & Loopback Isolation

All runtime services bind strictly to loopback (`127.0.0.1` / `::ffff:127.0.0.1`) with zero external network exposure:

```
Windows Socket Table (`netstat -ano -p TCP`)
   └─► HostLocalTelemetryObserver (`-host-observer.jar`, polls every 5s, non-loopback ESTABLISHED IPv4 TCP)
         │  RFC 5424 UDP (`HOST_TCP_CONN`, SD-ID `hostflow@32473`) -> 127.0.0.1:5514
         ▼
SyslogCollectorApplication (`-syslog.jar`, allowlist `127.0.0.1/32`, `CYBNEXIS_SYSLOG_PROVENANCE=UNKNOWN`)
   ├─► AES-256 EncryptedSpool (`C:\Tools\cybnexis-home-deploy\spool\syslog\`, SHA-256 batch checksum)
   └─► CentralIngestionClient (TLS + X.509 mTLS client cert `CN=home-host-syslog-collector`)
         │  POST https://127.0.0.1:8445/api/v1/collector/syslog/batches
         ▼
CybnexisCentralService (`central-home.yml`, `--spring.profiles.active=dev`, HTTPS `client-auth=want`)
   ├─► TelemetryProvenancePolicy (`home-host-syslog-collector` / `local-dev` / `SYSLOG` / `UNKNOWN` / `127.0.0.1`)
   ├─► MySQL 8.4.9 (`127.0.0.1:3306/cybnexis_local`, user `cybnexis_local`)
   └─► OIDC Resource Server (Keycloak 26.8.2 JWT validation, `https://127.0.0.1:8443/realms/cybnexis`)
         │  GET https://127.0.0.1:8445/api/v1/events (Bearer JWT)
         ▼
CYBNEXIS Swing Desktop (`CYBNEXIS.jar`, Java 17, `CENTRAL` mode, `NetworkMonitorPanel`)
```

### Key Code & Operational Artifacts Added

- Observer implementation: [HostLocalTelemetryObserver.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/ipfix-collector/src/main/java/com/cybnexis/collector/host/HostLocalTelemetryObserver.java)
- Observer unit tests: [HostLocalTelemetryObserverTest.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/ipfix-collector/src/test/java/com/cybnexis/collector/host/HostLocalTelemetryObserverTest.java)
- Collector Maven profile (`host-observer`): [pom.xml](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/ipfix-collector/pom.xml)
- Startup & shutdown scripts (DPAPI / secure-prompt credential handling, zero hardcoded secrets):
  - [Start-CybnexisHomeDeployment.ps1](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/scripts/home/Start-CybnexisHomeDeployment.ps1)
  - [Stop-CybnexisHomeDeployment.ps1](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/scripts/home/Stop-CybnexisHomeDeployment.ps1)
- Host deployment runtime artifacts (strictly outside Git under `C:\Tools\cybnexis-home-deploy\` and `%LOCALAPPDATA%\cybnexis-*`):
  - `central-home.yml` (`cybnexis.collectors.allowed-syslog-ids: home-host-syslog-collector`, `UNKNOWN` provenance policy)
  - `certs\home-host-syslog-collector.p12` (3072-bit RSA mTLS client identity signed by `CN=CYBNEXIS Local Dev OIDC CA`)
  - DPAPI blobs: `cybnexis-home-collector-keystore.dpapi`, `cybnexis-home-spool.dpapi`, `cybnexis-local-db.dpapi`, `%LOCALAPPDATA%\cybnexis-oidc\*.dpapi`

---

## 3. Build, Test & Live End-to-End Verification Results

| Check | Outcome | Observed Evidence |
|---|---|---|
| **Collector Test Suite & Packaging (`mvn -B test`, `-Psyslog`, `-Phost-observer`)** | **PASS** | `Tests run: 99, Failures: 0, Errors: 0, Skipped: 0` (including 3 tests in `HostLocalTelemetryObserverTest`); packaged `-syslog.jar` and `-host-observer.jar` on JDK `21.0.13` |
| **Desktop Build & Regression Tests (`ant jar test`, `ant jar`)** | **PASS** | `CYBNEXIS.jar` compiled & packaged on JDK `17.0.21`; all non-DB unit/integration suites passed (`Repository integration tests skipped (CYBNEXIS_RUN_DB_TESTS is not enabled)`) |
| **TLS & mTLS Endpoint Verification** | **PASS** | Central Service on `127.0.0.1:8445` served `CN=127.0.0.1, O=CYBNEXIS-Dev, C=PK` (TLS 1.2, `client-auth=want`); `GET /api/v1/health/ready` returned `200 {"status":"READY","database":"UP"}` |
| **Controlled Outage & `EncryptedSpool` Replay** | **PASS** | Stopped Central Service, initiated IPv4 connections to home gateway (`192.168.18.1:80`) and Cloudflare DNS (`1.1.1.1:443`); observed 2 encrypted spool batches (`1428` B and `1420` B `.enc` files) in `spool\syslog\`; restarted Central Service -> backlog automatically replayed over mTLS to `0` pending `.enc` files and both events reached `PROCESSED` in MySQL |
| **MySQL `8.4.9` Persistence & Processing** | **PASS** | `23` genuine host-local events recorded in `central_events` and `central_event_processing` (`source_kind=SYSLOG`, `event_type=SYSLOG_RFC5424`, `protocol=UDP`, `provenance=UNKNOWN`, `status=PROCESSED`, `collector_id=home-host-syslog-collector`, `exporter_ip=127.0.0.1`) |
| **Swing Desktop OIDC PKCE & Live Readback** | **PASS** | `dev-auditor` (`READ_ONLY_AUDITOR`) completed real OIDC Authorization Code + PKCE `S256` authentication against Keycloak `26.8.2` (`127.0.0.1:8443`), reached `BACKEND: CENTRAL` / `Central identity: Authenticated`, and rendered live `SYSLOG_RFC5424` / `UNKNOWN` events in `NetworkMonitorPanel` |

### Captured Swing Desktop Screenshots

- **Authenticated Dashboard (`CENTRAL` mode):** `C:\Users\Saad\.gemini\antigravity\brain\a5020046-ad23-40db-8ea3-fb54faeb3530\cybnexis_home_dashboard.png`
- **Network Monitor Live Host-Local Syslog Readback:** `C:\Users\Saad\.gemini\antigravity\brain\a5020046-ad23-40db-8ea3-fb54faeb3530\cybnexis_home_network_monitor.png`

---

## 4. Honest Limitations & Provenance Posture

1. **`UNKNOWN` Provenance Retained (`REAL` Disabled):** Host-local observations are forwarded over `127.0.0.1` UDP without hardware-authenticated exporter identity or router-level export, so all events remain explicitly tagged `UNKNOWN` in accordance with CYBNEXIS provenance policy.
2. **IPv4 TCP Scope:** `HostLocalTelemetryObserver` queries `netstat -ano -p TCP`, which captures active IPv4 `ESTABLISHED` TCP sockets only (IPv6 TCP sockets require `-p TCPv6`, and UDP sockets are excluded).
3. **Host Process Lifecycle:** Due to non-elevated Windows service control restrictions, MySQL `8.4.9` (`127.0.0.1:3306`) and Keycloak `26.8.2` (`127.0.0.1:8443`) run as user-session processes rather than registered Windows Services; [Start-CybnexisHomeDeployment.ps1](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/scripts/home/Start-CybnexisHomeDeployment.ps1) verifies both prerequisites are listening before starting Central Service, Syslog Collector, Host Observer, and optional Swing Desktop.
