# CYBNEXIS — Detection Engine Acceptance Report

**Date:** 2026-12-05  
**Scope:** Isolated security detection engine, alerting, incident/evidence linkage, and Swing UI acceptance audit  
**Environment:** Windows host, Java 21 (`central-service`), Java 17 (`CYBNEXIS` Swing desktop), MySQL 8.4.9, Keycloak 26.8.2 (`OIDC` PKCE)  
**Isolation Guarantee:** Executed exclusively against isolated database schema `cybnexis_detection_test` (least-privilege user `cybnexis_det_test`) and isolated Central Service instance on `https://127.0.0.1:18445` using RFC 5737 / RFC 1918 synthetic test fixtures (`198.51.100.*`, `203.0.113.*`, `10.0.0.5`, `192.168.18.19`). Live home telemetry database `cybnexis_local` was never modified or polluted (`314` events, `314` `UNKNOWN` non-simulation, `0` test alerts, `0` test incidents).

---

## 1. Architecture Finding: Split Detection Capabilities (`CENTRAL` vs. Legacy Desktop)

Code inspection established two completely separate detection implementations with different rule coverage:

1. **Central Service (`CYBNEXIS/central-service`) — Active in `CENTRAL` Deployment Mode**
   - `DeterministicDetectionRules` (`com.cybnexis.service.event.DeterministicDetectionRules`), invoked asynchronously inside `EventProcessingDispatcher` (`@Scheduled(fixedDelay = 250)`), is the **only** `@Component` implementing `DetectionRule`.
   - It evaluates only `event.eventType().toUpperCase(Locale.ROOT)` per individual event (stateless, no sliding time window, no payload inspection, no destination port policy):
     - `FAILED_LOGIN` -> rule `FAILED_LOGIN`, severity `MEDIUM`, `rawScore = 55.0`
     - `PORT_PROBE` or `PORT_SCAN` -> rule `PORT_PROBE`, severity `MEDIUM`, `rawScore = 60.0`
     - `HTTP_FLOOD` or `DDOS` -> rule `HTTP_FLOOD`, severity `HIGH`, `rawScore = 75.0`
     - All other event types (including `CONNECTION`, `HTTP_REQUEST`, `SYSLOG_RFC5424`, `SQL_INJECTION`, `UNAUTHORIZED_ACCESS`) -> empty detection list (`0` detections, `0` alerts).

2. **Desktop Legacy Detectors (`CYBNEXIS/src/com/cybnexis/detection/`) — Offline from `CENTRAL` Mode**
   - `BruteForceDetector`, `PortScanDetector`, `DDoSDetector`, `SQLInjectionDetector`, `AccessPolicyDetector`, and `SuspiciousIPDetector` provide sliding-window thresholds, Trie-based HTTP SQLi signature matching, and restricted-port / protocol access-policy checks, with step-escalation suppression (`lastFiredCount`).
   - In `CENTRAL` mode (`AlertsPanel` displays `"Central alert stream: source-separated | Legacy heap state not used"`), central ingestion does **not** invoke these desktop detectors.

---

## 2. Classification Matrix (`PASS` / `FAIL` / `NOT TESTED`)

| Category | Central Service (`CENTRAL` Ingestion) | Desktop Legacy Detector (`com.cybnexis.detection`) | Overall Notes |
| --- | --- | --- | --- |
| **Brute Force** | **PARTIAL / FAIL (Stateless only)** — **PASS** on single explicit `FAILED_LOGIN` (`MEDIUM`, `55.0`); **FAIL** on threshold/burst suppression (`5` `FAILED_LOGIN` events created `5` separate alerts; no window threshold or cooldown suppression) | **PASS** — `BruteForceDetector(5, 60, 100)`: events `1..4` suppressed, 5th triggers `MEDIUM/50`, 6th suppressed, 10th triggers `HIGH/100`; negative `LOGIN_SUCCESS` suppressed | Central relies on upstream tagging an event as `FAILED_LOGIN` and alerts 1:1 per event |
| **Port Scanning** | **PARTIAL / FAIL (`eventType`-only)** — **PASS** on explicit `PORT_SCAN` (`PORT_PROBE`, `MEDIUM`, `60.0`); **FAIL** on behavioral multi-port TCP flow sequence (`16` distinct `CONNECTION` ports from `198.51.100.25` -> `0` alerts) | **PASS** — `PortScanDetector(15, 30, 100)`: TCP ports `1..14` suppressed, 15th triggers `MEDIUM/75`, duplicate port `1015` suppressed, single-port `ROUTINE_TRAFFIC` negative passed | Central does not correlate distinct destination ports across TCP flow events |
| **DDoS** | **PARTIAL / FAIL (`eventType`-only)** — **PASS** on explicit `HTTP_FLOOD` (`HTTP_FLOOD`, `HIGH`, `75.0`); **FAIL** on volumetric request-rate correlation (`DeterministicDetectionRules` has no rate window) | **PASS** — `DDoSDetector(100, 500, 10, 100)`: events `1..99` suppressed, 100th triggers `SOURCE_RATE=100/window`, 101st suppressed | Note: Central volumetric flood threshold without pre-tagged `HTTP_FLOOD`/`DDOS` is not implemented |
| **SQL Injection** | **FAIL** — Both HTTP SQLi payload (`HTTP_REQUEST`) and explicit `SQL_INJECTION` event type yielded `0` detections and `0` alerts | **PASS** — `SQLInjectionDetector` + `CyberTrie`: `UNION SELECT` (2 matches) -> `MEDIUM/40`; `UNION SELECT ...--` (3 matches) -> `HIGH/60` with raw payload redacted; benign `selection`/`unionized` -> negative (`null`) | Central lacks SQLi rule/signature evaluation |
| **Unauthorized Access** | **FAIL** — External `203.0.113.50 -> 10.0.0.5:3306` (`CONNECTION`) and explicit `UNAUTHORIZED_ACCESS` event type both yielded `0` detections and `0` alerts | **PASS** — `AccessPolicyDetector`: external->`3306` -> `HIGH/60`, `443:HTTP` -> `PROTOCOL_VIOLATION=443:HTTP` (`MEDIUM/45`); RFC 1918->`3306` and external->`443:HTTPS` -> negative (`null`) | Central lacks restricted-port / protocol access policy rules |
| **Legitimate Negative Traffic** | **PASS** — `LOGIN_SUCCESS`, benign HTTPS `selection` request, and `SYSLOG_RFC5424` host-flow event -> `0` alerts | **PASS** — Negative checks across all 5 desktop detectors returned `null` | Verified in both layers |
| **Ingestion Idempotency / Deduplication** | **PASS** — Exact duplicate event submission returned `acceptedCount=1` (1st) and `duplicateCount=1` (2nd) | N/A | Enforced at `POST /api/v1/events` |
| **Alert Generation, Lifecycle & Incident/Evidence Linkage** | **FAIL -> PASS after targeted fix** — Initially threw `HTTP 500` on MySQL `8.4` `GENERATED_KEY`; after fixing `IncidentRepository` & `AlertRepository`, `PATCH` alert `ACKNOWLEDGED`, `POST /api/v1/incidents`, `POST .../alerts`, `OPEN -> INVESTIGATING -> RESOLVED`, and `READ_ONLY_AUDITOR` evidence lookup (`eventRecordId=117`) all **PASS** | N/A | Requires rebuilding/restarting the live home `8445` JAR when updating production/home deployment |
| **Provenance Policy (`UNKNOWN` preserved, `REAL` blocked)** | **PASS** — `EVENT_API` request with `provenance="REAL"` rejected (`accepted=0, rejected=1`); all `31` isolated events stored with `provenance='UNKNOWN'`, `simulation_origin=0` | N/A | Real provenance strictly disabled |
| **Swing UI (`AlertsPanel` & `IncidentsPanel`)** | **PASS** — Authenticated `CENTRAL` mode displayed 8 generated alerts (`UNKNOWN` provenance, statuses `NEW`/`ACKNOWLEDGED`/`LINKED`) and Incident `#4` (`RESOLVED`, linked alert `32`) | Offline in `CENTRAL` mode (`Legacy heap state not used`) | Visually confirmed via screenshots |
| **Desktop Distributed/Global DDoS `globalThreshold` trigger (500 events)** | Not Applicable | **NOT TESTED** in `DetectionAcceptanceSuite` (tested `singleThreshold=100` path only; covered in `DetectionLogicTest`) | Covered by unit suite (`TestSuite`) |

---

## 3. Defects Identified & Targeted Fix

### Defect 1 (Critical — Fixed & Verified on MySQL 8.4.9): `IncidentRepository` & `AlertRepository` `GENERATED_KEY` Lookup Failure
- **Symptom:** `POST /api/v1/incidents` against MySQL `8.4.9` failed with `HTTP 500 INTERNAL_ERROR` (`java.lang.IllegalStateException: Incident insert did not return an ID.`).
- **Root Cause:** `IncidentRepository.create(...)` and `AlertRepository.generatedKey(...)` only inspected `KeyHolder.getKeyList().get(0)` for keys named `"ID"` or `"id"`. MySQL Connector/J returns auto-generated `BIGINT` keys under `"GENERATED_KEY"` (whereas `EventRepository.java` already had a `Number` fallback).
- **Targeted Fix:**
  - [IncidentRepository.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/incident/IncidentRepository.java#L39-L49): Added `keys.values().stream().filter(Number.class::isInstance).findFirst().orElse(null)` fallback when `"ID"` / `"id"` is absent.
  - [AlertRepository.java](file:///c:/Users/Saad/.gemini/antigravity/scratch/CYBNEXIS-FIRST-REPO/CYBNEXIS/central-service/src/main/java/com/cybnexis/service/alert/AlertRepository.java#L90-L102): Applied the identical `Number` value fallback inside `generatedKey(KeyHolder)`.
- **Verification:** Re-ran `mvn -B test` in `CYBNEXIS/central-service` (`Tests run: 126, Failures: 0, Errors: 0, Skipped: 7` — skipped were Testcontainers/Docker specs `MariaDbEventAtomicityIntegrationTests` [1] and `CentralServiceDatabaseIntegrationTests` [6]) AND re-ran `DetectionAcceptanceSuite` against the patched runtime on `127.0.0.1:18445` (`cybnexis_detection_test`): `POST /api/v1/incidents`, alert linking, transitions, and UI rendering all succeeded.
- **Deployment Note:** To leave the live home monitoring pipeline undisturbed during acceptance testing, `CYBNEXIS/central-service/target/cybnexis-central-service-0.1.0-SNAPSHOT.jar` (used by the running `8445` home instance) was not overwritten in-place; the `8445` home process must be restarted after `mvn package` when deploying the repository fix to `8445`.

### Defect 2 (Architecture / Coverage Gap — Open, Documented Without Scope Creep): Missing Central Service Stateful, SQLi, and Access-Policy Rules
- `DeterministicDetectionRules` in `central-service` only inspects `eventType` (`FAILED_LOGIN`, `PORT_PROBE`/`PORT_SCAN`, `HTTP_FLOOD`/`DDOS`). It lacks:
  1. SQL Injection signature rules (against `HTTP_REQUEST` payload/summary or `SQL_INJECTION` eventType),
  2. Access Policy rules (external IP -> restricted ports such as `3306`/`5432`/`27017`/`6379`/`8080`, or protocol/port mismatch such as `443:HTTP`),
  3. Sliding-window threshold correlation & alert burst cooldown suppression (currently 5 `FAILED_LOGIN` events generate 5 alerts instead of escalating per threshold window, and 16 distinct TCP port flows generate 0 alerts unless tagged `PORT_SCAN`/`PORT_PROBE`).

---

## 4. Executable Test Evidence

### A. `DetectionAcceptanceSuite` Full Isolated Acceptance Run (`https://127.0.0.1:18445` + `cybnexis_detection_test`)
- `OIDC_AUTH`: `PASS` (`dev-analyst` -> `[SECURITY_ANALYST]`, `dev-auditor` -> `[READ_ONLY_AUDITOR]`)
- `SECTION A (Desktop Legacy Detectors)`: `DESKTOP_BRUTE_FORCE: PASS`, `DESKTOP_PORT_SCAN: PASS`, `DESKTOP_DDOS: PASS`, `DESKTOP_SQL_INJECTION: PASS`, `DESKTOP_ACCESS_POLICY: PASS`
- `SECTION B (Central Service + MySQL 8.4 cybnexis_detection_test)`:
  - `CENTRAL_REAL_PROVENANCE_REJECTED`: `accepted=0 rejected=1`
  - `CENTRAL_BRUTE_FORCE_SINGLE`: `detections=1 alerts=1`
  - `CENTRAL_BRUTE_FORCE_BURST_5_EVENTS`: `alerts_created=5`
  - `CENTRAL_PORT_SCAN_EVENTTYPE`: `detections=1 alerts=1`
  - `CENTRAL_PORT_SCAN_16_DISTINCT_TCP_FLOWS`: `alerts_created=0`
  - `CENTRAL_DDOS_EVENTTYPE`: `detections=1 alerts=1`
  - `CENTRAL_SQL_INJECTION`: `payload_det=0 type_det=0 alerts=0`
  - `CENTRAL_UNAUTHORIZED_ACCESS`: `port_det=0 type_det=0 alerts=0`
  - `CENTRAL_LEGITIMATE_NEGATIVE`: `alerts=0`
  - `ALERT_INCIDENT_EVIDENCE_FLOW`: `PASS` (`psAlertId=31(ACKNOWLEDGED)`, `ddosAlertId=32(LINKED)`, `incidentId=4(RESOLVED)`, `eventRecordId=117`, `provenance=UNKNOWN`)
  - `UNKNOWN_PROVENANCE_CHECK`: `total_events=31 unknown_non_sim=31`
  - `CENTRAL_DETECTION_SUMMARY`: `FAILED_LOGIN MEDIUM 55.0 count=6`, `HTTP_FLOOD HIGH 75.0 count=1`, `PORT_PROBE MEDIUM 60.0 count=1`
  - `LEAST_PRIVILEGE_DB_ISOLATION`: `PASS (SQLSyntaxErrorException)`
- `SECTION C (Swing UI Verification)`:
  - Alerts screenshot: [cybnexis_detection_alerts_panel.png](file:///C:/Users/Saad/.gemini/antigravity/brain/a5020046-ad23-40db-8ea3-fb54faeb3530/cybnexis_detection_alerts_panel.png) (shows alerts `32..25`, `UNKNOWN` provenance, `HTTP_FLOOD detected` linked to Incident `4`)
  - Incidents screenshot: [cybnexis_detection_incidents_panel.png](file:///C:/Users/Saad/.gemini/antigravity/brain/a5020046-ad23-40db-8ea3-fb54faeb3530/cybnexis_detection_incidents_panel.png) (shows Incident `4` `"Isolated DDoS Flood Test Incident"`, `HIGH`, `RESOLVED`, `Linked Alerts: 32`)

### B. Automated Unit / Integration Suites
- **Central Service (`mvn -B test` after `IncidentRepository`/`AlertRepository` edits):** `Tests run: 126, Failures: 0, Errors: 0, Skipped: 7` (skipped: Docker/Testcontainers-dependent `MariaDbEventAtomicityIntegrationTests` [1] and `CentralServiceDatabaseIntegrationTests` [6]).
- **Desktop Regression Suite (`com.cybnexis.TestSuite`, staged compile while `dist/CYBNEXIS.jar` remained locked by live GUI):** Passed with exit code `0` (`DSA stability tests: 90067 assertions`, `Detection logic tests: 38 assertions`, `Detection engine reliability tests: 20 assertions`, `Password hash tests: 9 assertions`, `CSV export security`, `User service: 17 assertions`, `Incident service: 19 assertions`, `Forensics stability: 10 assertions`, `Desktop central API client: 11 cases`, `Desktop OIDC/PKCE: 15 cases`, `Desktop central DTO adapter`, `Central incident/alert/event&audit service tests`, `Backend mode: 10 cases`, `Dashboard panel: 2 cases`, `Desktop event detail panel`, `Sidebar: 1 case`; `RepositoryIntegrationTest` skipped because `CYBNEXIS_RUN_DB_TESTS` was not enabled).

### C. Live Home Deployment Preservation Verified
- After shutting down the temporary `18445` acceptance server, verified:
  - Running home services: MySQL `8.4.9` (`127.0.0.1:3306`), Keycloak `26.8.2` (`https://127.0.0.1:8443`), Home Central Service (`https://127.0.0.1:8445`, `/api/v1/health/ready` HTTP `200`, `{"database":"UP","status":"READY"}`), Syslog Collector (`127.0.0.1:5514`), Host-Local Telemetry Observer.
  - `cybnexis_local` row counts: `central_events = 314` (`314` `UNKNOWN` non-simulation), `central_alerts = 0`, `central_incidents = 0`.
