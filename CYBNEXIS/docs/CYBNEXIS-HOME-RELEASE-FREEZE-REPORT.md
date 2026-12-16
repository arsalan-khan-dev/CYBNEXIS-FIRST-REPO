# CYBNEXIS — Final Home Deployment UI Correction & Release Freeze Report

**Date:** 2026-12-02  
**Milestone Status:** **FROZEN (`HOME HOST-LOCAL TELEMETRY VALIDATED`)**  
**Workspace:** `c:\Users\Saad\.gemini\antigravity\scratch\CYBNEXIS-FIRST-REPO`

---

## 1. Summary of Correction

Updated the Desktop summary adapter and `NetworkMonitorPanel` table mapping so RFC 5424 `HOST_TCP_CONN` events carrying `hostflow@32473` structured attributes display actual observed host-flow fields (`localIp`, `localPort`, `remoteIp`, `remotePort`, `proto`, `SYSLOG_RFC5424`, `UNKNOWN`) in the summary table without modifying, overwriting, or discarding the original Syslog transport envelope (`127.0.0.1`, `UDP`, `Exporter address: 127.0.0.1`) preserved in `CentralEventDto` and rendered in the detail pane.

### Changed Files
- [CentralDomainAdapter.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/src/com/cybnexis/integration/CentralDomainAdapter.java) — Added `HostFlowSummary` and null-/error-safe `extractHostFlowSummary(CentralEventDto)` (`HOST_TCP_CONN` + `hostflow@32473` only, strict port bounds `1..65535`, zero field fabrication, ordinary Syslog preserved).
- [NetworkMonitorPanel.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/src/com/cybnexis/ui/panels/NetworkMonitorPanel.java) — Updated `addRow(...)` to render extracted host-flow summary columns when present while keeping `null` (not `0`) for missing/malformed host-flow ports, preserving ordinary Syslog rows, and keeping `CentralEventDto` intact in `formatDetails(...)`.
- [CentralDtoAdapterTest.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/test/com/cybnexis/integration/CentralDtoAdapterTest.java) — Added `testHostTcpConnSummaryExtractionAndFallbacks()` covering valid `HOST_TCP_CONN`, ordinary Syslog, malformed JSON, unsupported SD-IDs, and partial/invalid fields.
- [NetworkMonitorPanelTest.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/test/com/cybnexis/ui/panels/NetworkMonitorPanelTest.java) — Added `testHostTcpConnTableSummaryAndOrdinarySyslogPreservation()` verifying table cells, transport envelope preservation in `detailsArea()`, and non-fabrication on invalid/partial payloads.

---

## 2. Before / After UI Table Mapping (`NetworkMonitorPanel`)

| Column | Before (Transport Envelope Only) | After (`HOST_TCP_CONN` w/ `hostflow@32473`) | Ordinary Syslog (Preserved) |
|---|---|---|---|
| **Source IP** | `127.0.0.1` | `192.168.18.19` (`localIp`) | `dto.sourceAddress()` (e.g. `10.1.2.3`) |
| **Source Port** | `0` | `52160` (`localPort`, or `null` if invalid/missing) | `0` (`dto.sourcePort()`) |
| **Dest IP** | `null` | `135.149.147.5` (`remoteIp`) | `dto.destinationAddress()` (`null`) |
| **Dest Port** | `0` | `443` (`remotePort`, or `null` if invalid/missing) | `0` (`dto.destinationPort()`) |
| **Protocol** | `UDP` | `TCP` (`proto`) | `UDP` (`dto.protocol()`) |
| **Event Type** | `SYSLOG_RFC5424` | `SYSLOG_RFC5424` | `SYSLOG_RFC5424` |
| **Source** | `UNKNOWN` | `UNKNOWN` | `UNKNOWN` |
| **Detail** | `<correlationId>` | `HOST_TCP_CONN: Host-local passive TCP...` | `<correlationId>` |
| **Detail Pane Envelope** | `Source: 127.0.0.1`, `Transport: UDP` | **Unchanged — preserved intact** | **Unchanged** |

---

## 3. Validation Tests & Results

| Suite / Command | Scope | Outcome |
|---|---|---|
| Desktop (`ant test jar` on JDK `17.0.21`) | Full Desktop compile, all 20 test classes (`TestSuite`), and `CYBNEXIS.jar` packaging | **PASS** (`BUILD SUCCESSFUL`; `Repository integration tests skipped (CYBNEXIS_RUN_DB_TESTS is not enabled)`) |
| Collector (`mvn -B -Dtest=HostLocalTelemetryObserverTest,SyslogParserTest,SyslogUdpListenerTest test` on JDK `21.0.13`) | Filtered host-observer & Syslog collector suites | **PASS** (`Tests run: 15, Failures: 0, Errors: 0, Skipped: 0`) |
| Central Service (`mvn -B -Dtest=*Syslog*,*EventIngestion*,*TelemetryProvenance* test` on JDK `21.0.13`) | Filtered Syslog ingestion, deduplication, and provenance policy suites | **PASS** (`Tests run: 21, Failures: 0, Errors: 0, Skipped: 0`) |
| Live Swing Desktop OIDC Capture | `CYBNEXIS.jar` (`dev-auditor` PKCE `S256`, `https://127.0.0.1:8445`) | **PASS** (`rows=137`, `BACKEND: CENTRAL operational=true`) |
| MySQL `cybnexis_local` Integrity Check | Read-only SQL verification (`central_events` + `central_event_processing`) | **PASS** (`137` `PROCESSED` `UNKNOWN` `SYSLOG_RFC5424` events; `0` duplicates, `0` orphans, `0` events without processing) |

**Updated Screenshots:**
- [cybnexis_home_network_monitor.png](file:///C:/Users/Saad/.gemini/antigravity/brain/a5020046-ad23-40db-8ea3-fb54faeb3530/cybnexis_home_network_monitor.png)
- [cybnexis_release_freeze_network_monitor.png](file:///C:/Users/Saad/.gemini/antigravity/brain/a5020046-ad23-40db-8ea3-fb54faeb3530/cybnexis_release_freeze_network_monitor.png)

---

## 4. Existing Home Deployment Status & Remaining Limitations

- **Live Services Running (Loopback-Only):** MySQL `8.4.9` (`127.0.0.1:3306`), Keycloak `26.8.2` (`127.0.0.1:8443` / `8080`), Central Service (`127.0.0.1:8445`, HTTPS `client-auth=want`), Syslog Collector (`::ffff:127.0.0.1:5514` UDP, mTLS + AES-256 `EncryptedSpool`), and `HostLocalTelemetryObserver` polling `netstat -ano -p TCP`.
- **Security Posture Maintained:** `UNKNOWN` provenance enforced (`REAL` disabled), X.509 mTLS and OIDC PKCE `S256` active, database history unaltered, and zero secrets tracked in Git.
- **Remaining Limitations:** Scope remains passive IPv4 `ESTABLISHED` TCP metadata on this Windows host (no IPv6/UDP capture and no router-level telemetry from the Nayatel Huawei `EG8147X6-10` ONT); services run as user-session processes using local Dev PKI/Keycloak `start-dev` (not institutional production or Windows-service deployment), and PowerShell `.ps1` execution policy on this PC defaults to `Restricted`.

**Milestone Frozen:** Development for this home-telemetry milestone is frozen; no further feature batches will be added unless a critical defect is discovered.
