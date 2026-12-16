# CYBNEXIS — Central Detection Engine Completion Report

**Date:** 2026-12-05  
**Scope:** Complete stateful & signature detection rules in `CYBNEXIS/central-service` (`CENTRAL` mode), concurrency/cooldown reliability, MySQL 8.4 compatibility, staged packaging, and isolated acceptance verification  
**Isolation Guarantee:** Acceptance execution ran exclusively against the staged JAR (`C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-detection-complete.jar`) on `https://127.0.0.1:18445` and isolated MySQL `8.4.9` schema `cybnexis_detection_test` (`cybnexis_det_test`). Live home database `cybnexis_local` remained isolated (`371` `UNKNOWN` non-simulation events, `0` alerts, `0` incidents). Home Central Service on `127.0.0.1:8445` remains on the backed-up pre-detection artifact awaiting explicit deployment approval.

---

## 1. Acceptance Classification Summary (`PASS` / `FAIL` / `NOT TESTED`)

| Category | Central Detection Rule & Config | Isolated Acceptance Status | Test Evidence Summary |
| --- | --- | --- | --- |
| **Brute Force** | `FAILED_LOGIN` (`cybnexis.detection.brute-force`, default `threshold=5`, `windowSeconds=60`, `cooldownSeconds=60`) | **PASS** | Under threshold (`4` events) = `0` alerts; at `5th` event = `1` `MEDIUM` alert (`rawScore=55.0`); `6..9` + duplicate ID inside cooldown = still `1` alert; post-cooldown (`+85s`, `5` events) = `2nd` alert; negative `LOGIN_SUCCESS` = `0` alerts. |
| **Port Scanning** | `PORT_PROBE` (`cybnexis.detection.port-scan`, default `threshold=15` distinct TCP ports, `windowSeconds=30`, `cooldownSeconds=60`) | **PASS** | `14` distinct TCP destination ports = `0` alerts; `15th` port = `1` `MEDIUM` alert (`rawScore=75.0`, `DISTINCT_PORTS=15`); `16th` port in cooldown suppressed (`1` alert). |
| **DDoS (Source + Global Volumetric)** | `HTTP_FLOOD` (`cybnexis.detection.ddos`, default `singleThreshold=100`, `globalThreshold=500`, `windowSeconds=10`, `cooldownSeconds=60`) | **PASS** | Single source: `99` requests = `0` alerts; `100th` = `1` `HIGH` alert (`rawScore=100.0`, `SOURCE_RATE=100/10s`); `101..105` suppressed. Concurrent distributed (`500` events across `50` IPs via `5` parallel HTTP clients): `1` `CRITICAL` alert (`rawScore=95.0`, `GLOBAL_RATE=500/10s`). |
| **SQL Injection** | `SQL_INJECTION` (`SqlInjectionSignatureAnalyzer` + `cybnexis.detection.sql-injection`, default `cooldownSeconds=60`) | **PASS** | Plain SQLi (`' OR 1=1 UNION SELECT * FROM users--`) = `1` `HIGH` alert (`rawScore=100.0`); URL-encoded/inline-comment/NUL/malformed-`%ZZ` evasion = `1` `HIGH` alert; repeat within cooldown = suppressed (`1`); benign `selection`/`unionized`/`update` HTTP request = `0` alerts; raw secret query parameter `TopSecretTrap99` completely redacted from DB & REST alert readback. |
| **Unauthorized Access (Access Policy)** | `ACCESS_POLICY` (`AccessPolicyEvaluator` + `cybnexis.detection.access-policy`, default `cooldownSeconds=60`) | **PASS** | External `203.0.113.50 -> 10.0.0.5:3306 TCP` = `1` `HIGH` alert (`RESTRICTED_PORT=3306`, `rawScore=60.0`); cooldown repeat (`5432`) suppressed; protocol violation `192.168.18.19 -> 443:HTTP` = `1` `MEDIUM` alert (`PROTOCOL_VIOLATION=443:HTTP`, `rawScore=45.0`); trusted LAN `192.168.18.19 -> 3306`, external `443:HTTPS`, and home-style `SYSLOG_RFC5424` hostflow event = `0` alerts; malformed IPs fail closed. |
| **Provenance, RBAC & Data Integrity** | `TelemetryProvenancePolicy`, Keycloak OIDC PKCE, RBAC | **PASS** | `EVENT_API` with `provenance="REAL"` rejected (`accepted=0, rejected=1`); all `645/645` stored acceptance events preserved `provenance='UNKNOWN'`, `simulation_origin=0`; `READ_ONLY_AUDITOR` write `POST /api/v1/incidents` denied (`HTTP 403`). |
| **Alert Lifecycle, Incident Linkage & MySQL 8.4 `GENERATED_KEY`** | `AlertRepository`, `IncidentRepository`, `IncidentService` | **PASS** | Alert ACK (`psAlertId=38`), Incident create (`id=5`, `HTTP 201`), multi-alert link (`39, 41`), status `OPEN -> INVESTIGATING -> RESOLVED`, and `READ_ONLY_AUDITOR` readback verified against MySQL `8.4.9`. |
| **Authenticated Swing Desktop UI Readback** | `AlertsPanel`, `IncidentsPanel` in `BACKEND: CENTRAL` | **PASS** | Verified live screenshots of 9 alerts (`id=36..44`, covering all 5 categories + `UNKNOWN` provenance) and Incident `5` (`RESOLVED`, `linked=39, 41`). |
| **Testcontainers MariaDB/MySQL Docker Integration Specs** | `MariaDbEventAtomicityIntegrationTests`, `CentralServiceDatabaseIntegrationTests` | **NOT TESTED** in Maven Surefire | `7` skipped in `mvn -B test` (Testcontainers/Docker specs); MySQL `8.4.9` live acceptance verified directly via `CentralCompletionAcceptanceSuite` against `cybnexis_detection_test`. |
| **Live Home Central (`127.0.0.1:8445`) Rollout** | Staged replacement of `8445` binary | **NOT DEPLOYED (HELD BY POLICY)** | Intentionally staged separately per Phase 4 instructions pending backup review & explicit deployment approval. |

---

## 2. Phase 1 & Phase 2 Changes Implemented

- **[CybnexisProperties.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/config/CybnexisProperties.java):** Added validated `cybnexis.detection` configuration (`BruteForce`, `PortScan`, `Ddos`, `SqlInjection`, `AccessPolicy` with configurable thresholds, windows, cooldowns, `restrictedPorts`, `highSeverityPorts`, `trustedCidrs`, and `protocolViolations`).
- **[application.yml](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/resources/application.yml) & [application-test.yml](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/resources/application-test.yml):** Configured production/dev stateful defaults (`bruteForce=5/60s`, `portScan=15/30s`, `ddos=100|500/10s`, `cooldown=60s`) in `application.yml`, while preserving legacy single-event fixture assumptions (`threshold=1`, `cooldown=0`) for existing plumbing tests in `application-test.yml`.
- **[EventInspectionPayload.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/EventInspectionPayload.java), [DetectionRule.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/DetectionRule.java) & [EventRepository.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/EventRepository.java):** Added internal `findInspectionPayload(long eventId)` and `findCorrelationKey(long eventId)` so detection can inspect raw stored message/attributes without expanding or unsanitizing `CentralEvent` API DTO serialization.
- **[DetectionCorrelationRepository.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/DetectionCorrelationRepository.java):** Added parameterized H2 + MySQL 8.4 queries for failed-login sliding windows, `COUNT(DISTINCT destination_port)` TCP scan correlation, per-source/global event rates, and per-source / global cooldown checks across `[occurredAt - cooldown, occurredAt + cooldown]`.
- **[SqlInjectionSignatureAnalyzer.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/SqlInjectionSignatureAnalyzer.java):** Added bounded inspection (`16,384` chars), two-pass tolerant URL decoding, control/NUL-byte stripping, `/**/` inline comment collapsing, strict alphanumeric word boundaries, standalone vs multi-keyword scoring, and full raw-payload redaction (`SQLI_SIGNATURES[count=...: ...]`).
- **[AccessPolicyEvaluator.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/AccessPolicyEvaluator.java):** Added `InetAddress` bitmask CIDR validation (IPv4/IPv6), fail-closed malformed IP handling, restricted port checks, `port:PROTOCOL` checks, and `UNAUTHORIZED_ACCESS` / `ACCESS_POLICY_VIOLATION` event handling.
- **[DeterministicDetectionRules.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/DeterministicDetectionRules.java):** Integrated all five detection engines with symmetric burst cooldown checks and a transaction-synchronized `GlobalDdosReservation` (`afterCompletion` commit/rollback gate) preventing concurrent duplicate global flood alerts while remaining rollback-safe.
- **[EventProcessingDispatcher.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/event/EventProcessingDispatcher.java):** Added 64-stripe per-`(deploymentId, sourceAddress)` `ReentrantLock` serialization around worker transactions (`after claim`) so multi-worker bursts evaluate consistent committed snapshots without blocking unrelated source IPs.
- **[CentralDetectionEngineTests.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/test/java/com/cybnexis/service/event/CentralDetectionEngineTests.java):** Added dedicated unit + `@SpringBootTest` coverage for all 5 rules, boundary counts, cooldown recovery, evasion & payload redaction, CIDR fail-closed logic, concurrent distributed DDoS, and `UNKNOWN` provenance.

---

## 3. Executable Test Evidence

### A. Maven Unit & Integration Suite (`CYBNEXIS/central-service`)
- Command: `mvn -B test`
- Result after final code edit: **`Tests run: 132, Failures: 0, Errors: 0, Skipped: 7` (`BUILD SUCCESS`)**
  - Skipped (`7`): Docker/Testcontainers-dependent `MariaDbEventAtomicityIntegrationTests` (`1`) and `CentralServiceDatabaseIntegrationTests` (`6`).

### B. Isolated Staged Acceptance Run (`https://127.0.0.1:18445` + MySQL `8.4.9` `cybnexis_detection_test`)
- `STAGED_CENTRAL_READY`: `HTTP 200` (`{"database":"UP","status":"READY"}`)
- `OIDC_AUTH`: `PASS` (`dev-analyst=[SECURITY_ANALYST]`, `dev-auditor=[READ_ONLY_AUDITOR]`)
- `REAL_PROVENANCE_REJECTED`: `PASS accepted=0 rejected=1`
- `CAT1_BRUTE_FORCE`: `PASS under4=0 at5=1 cooldown9=1 postCooldown=2`
- `CAT2_PORT_SCAN`: `PASS under14=0 at15=1 cooldown16=1 psAlertId=38`
- `CAT3_DDOS`: `PASS singleUnder99=0 at100=1 cooldown105=1 globalConcurrent500=1`
- `CAT4_SQL_INJECTION`: `PASS primary=1 cooldown=1 obfuscatedEvasion=1 benignNeg=0 redacted=true`
- `CAT5_ACCESS_POLICY`: `PASS ext3306=1 cooldown=1 proto443HTTP=1 lan3306Neg=0 httpsNeg=0 syslogHostflowNeg=0`
- `PROVENANCE_AND_LIFECYCLE`: `PASS events=645 unknownNonSim=645 incidentId=5 linkedAlerts=2 rbacWrite403=PASS`
- MySQL `central_detection_results` distribution:
  - `ACCESS_POLICY` (`HIGH` `60.0` x1, `MEDIUM` `45.0` x1)
  - `FAILED_LOGIN` (`MEDIUM` `55.0` x2)
  - `HTTP_FLOOD` (`CRITICAL` `95.0` x1, `HIGH` `100.0` x1)
  - `PORT_PROBE` (`MEDIUM` `75.0` x1)
  - `SQL_INJECTION` (`HIGH` `100.0` x2)

### C. Authenticated Swing Desktop UI Evidence
- [cybnexis_central_completion_alerts.png](file:///C:/Users/Saad/.gemini/antigravity/brain/a5020046-ad23-40db-8ea3-fb54faeb3530/cybnexis_central_completion_alerts.png) — Shows all 9 alerts across all 5 detection categories (`ACCESS_POLICY`, `SQL_INJECTION`, `HTTP_FLOOD`, `PORT_PROBE`, `FAILED_LOGIN`) with `UNKNOWN` provenance and linked incident `5`.
- [cybnexis_central_completion_incidents.png](file:///C:/Users/Saad/.gemini/antigravity/brain/a5020046-ad23-40db-8ea3-fb54faeb3530/cybnexis_central_completion_incidents.png) — Shows resolved Incident `5` (`Central Multi-Category Detection Incident`, `HIGH`, `Linked Alerts: 39, 41`).

---

## 4. Phase 4 — MySQL `GENERATED_KEY` Verification & Staged Deployment Package

- **MySQL 8.4 Compatibility:** [IncidentRepository.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/incident/IncidentRepository.java#L39-L49) and [AlertRepository.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/alert/AlertRepository.java#L90-L102) `GENERATED_KEY` fallbacks passed end-to-end against MySQL `8.4.9` in the staged JAR run (`incidentId=5`, `psAlertId=38`, `ddosSingleAlertId=39`, `sqliAlertId=41`, `apAlertId=43,44`).
- **Staged Deployment Artifacts (Outside Live Home Runtime):**
  - Pre-detection baseline backup: `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar` (SHA-256 `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB`)
  - Verified staged release JAR: `C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-detection-complete.jar` (`36,831,742` bytes, SHA-256 `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`)
  - Checksum manifest: `C:\Tools\cybnexis-home-deploy\staging\SHA256SUMS.txt`
- **Live Home Pipeline Status (Unmodified & Healthy):**
  - MySQL `8.4.9` (`127.0.0.1:3306`), Keycloak `26.8.2` (`https://127.0.0.1:8443`), Home Central Service (`https://127.0.0.1:8445/api/v1/health/ready` -> `HTTP 200`, `{"status":"READY","database":"UP"}`, running the backed-up pre-detection artifact with `central-cp.txt`), Syslog Collector (`127.0.0.1:5514`), and Host-Local Observer are running cleanly.
  - Home DB `cybnexis_local`: `371` `central_events` (`371` `UNKNOWN`, `simulation_origin=0`), `0` alerts, `0` incidents.
