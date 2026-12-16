# CYBNEXIS — Home Deployment Preflight Report (Phase 4)

**Date:** 2026-12-05  
**Target Service:** Home Central Service (`127.0.0.1:8445`)  
**Target Database:** MySQL `8.4.9` (`127.0.0.1:3306`, schema `cybnexis_local`)  
**Action Taken:** Read-only preflight verification only. No running service was stopped or replaced, `cybnexis_local` was not altered, and no changes were deployed.

---

## Preflight Verdict: **READY**

All preflight checks (staged checksum, Flyway schema/migration compatibility, home YAML/TLS/OIDC configuration compatibility, rollback artifact integrity, disk/RAM headroom, and live runtime health) passed with two operational requirements documented for cutover execution:
1. Take a read-only `mysqldump` snapshot of `cybnexis_local` immediately before stopping `8445`.
2. Note that the backed-up rollback artifact (`pre-detection.jar`) is a **thin non-executable JAR** requiring `-cp "<backupJar>;<central-cp.txt>" com.cybnexis.service.CybnexisCentralServiceApplication` rather than `java -jar` (whereas the staged release JAR is a self-contained Spring Boot fat JAR invoked with `-jar`).

---

## 1. Live Home Runtime Baseline (Read-Only Check)

| Component | Endpoint / Binding | PID | Status |
| --- | --- | --- | --- |
| **Home Central Service** | `127.0.0.1:8445` (HTTPS, mTLS `want`) | `11552` | **READY** (`HTTP 200`, `{"status":"READY","database":"UP"}`) |
| **Keycloak OIDC (`26.8.2`)** | `127.0.0.1:8443` (HTTPS) | `15944` | **UP** (loopback only) |
| **MySQL (`8.4.9`)** | `127.0.0.1:3306` | `14920` | **UP** (loopback only) |
| **Syslog Collector** | `127.0.0.1:5514` (UDP) | `15320` | **UP** (loopback only) |
| **Host-Local Telemetry Observer** | Local socket metadata -> `127.0.0.1:5514` | Active | **UP** (polling every 5s) |

- **Host Resources:** `351.68 GB` free on `C:` (`113.34 GB` used); `1,877.2 MB` free physical RAM / `12,263.7 MB` total.
- **Security Controls:** All service ports remain bound strictly to `127.0.0.1`; TLS keystores/truststores (`cybnexis-oidc-server.p12`, `cybnexis-dev-truststore.p12`, `cybnexis-dev-truststore.jks`) and DPAPI secrets (`cybnexis-local-db.dpapi`, `server-keystore.dpapi`, `dev-truststore.dpapi`) verified present (`True`).

---

## 2. Staged Release JAR Checksum & Package Inspection

- **Path:** `C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-detection-complete.jar`
- **File Size:** `36,831,742` bytes
- **Expected SHA-256:** `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`
- **Computed SHA-256:** `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352` (**MATCH**)
- **Manifest Verification:**
  - `Main-Class`: `org.springframework.boot.loader.launch.JarLauncher`
  - `Start-Class`: `com.cybnexis.service.CybnexisCentralServiceApplication`
  - `Spring-Boot-Version`: `3.4.1` (`Build-Jdk-Spec: 21`)
  - Bundled `BOOT-INF/lib/` dependencies and `BOOT-INF/classes/application*.yml` verified present.

---

## 3. Database Schema & Flyway Migration Compatibility (`cybnexis_local`)

- **Flyway History (`cybnexis_local.flyway_schema_history`):**
  - Rank `1` (`V1__deployment_database_identity.sql`, checksum `1077306807`, `success=1`)
  - Rank `2` (`V2__incident_alert_audit.sql`, checksum `1727240054`, `success=1`)
  - Rank `3` (`V3__event_processing_foundation.sql`, checksum `400731465`, `success=1`)
  - Rank `4` (`V4__telemetry_provenance_collection.sql`, checksum `-21113207`, `success=1`)
- **Staged JAR Bundled Migrations (`BOOT-INF/classes/db/migration/`):**
  - Exact same 4 migration scripts (`V1` `466B`, `V2` `3390B`, `V3` `4055B`, `V4` `900B` — identical byte sizes to backup JAR; zero new `V5` DDL scripts).
  - `spring.flyway.validate-on-migrate=true` will validate cleanly with zero destructive DDL changes to existing tables.
- **Deployment Identity (`cybnexis_local.service_deployment`):**
  - `singleton_id = 1`, `deployment_id = 'local-dev'`, matching `central-home.yml` (`local-dev`).
- **Live Telemetry Snapshot During Preflight:**
  - `events_total`: `373` (`373` `UNKNOWN`, `simulation_origin = 0`)
  - `source_kind = 'SYSLOG'`, `event_type = 'SYSLOG_RFC5424'`, `non_null_dports = 0`
  - `alerts_total`: `0`, `incidents_total`: `0`, `detections_total`: `0`, `pending_processing`: `0`.

---

## 4. Home Configuration Compatibility

- **[central-home.yml](file:///C:/Tools/cybnexis-home-deploy/central-home.yml):** Sets `cybnexis.deployment.id: local-dev`, `allowed-syslog-ids: home-host-syslog-collector`, and `SYSLOG`/`UNKNOWN` policy for `127.0.0.1`. Compatible with all staged `CybnexisProperties` fields (`cybnexis.detection.*` binds clean defaults from internal `application.yml`).
- **Home Host-Local Noise Impact Assessment:**
  - `FAILED_LOGIN`: Triggers on explicit auth-failure event types or syslog auth-failure keywords (`failed password` / `authentication failure` / `failed login` / `invalid user`); passive `"Host-local passive TCP connection observed..."` messages do not match.
  - `PORT_PROBE`: Requires `UPPER(protocol)='TCP'` and `destination_port BETWEEN 0 AND 65535`; live `SYSLOG_RFC5424` rows have `UDP` and `destination_port = NULL` (`non_null_dports = 0`), so no false positives occur.
  - `HTTP_FLOOD`: Requires `>= 100` events/10s per source or `>= 500` events/10s global; Host Observer polls every 5s cleanly below thresholds.
  - `SQL_INJECTION`: Inspects only `HTTP`/`HTTPS`/`HTTP_REQUEST`/`WAF_ALERT`/`SQL_INJECTION`/HTTP-port/HTTP-verb payloads; routine `SYSLOG_RFC5424` hostflow messages are excluded.
  - `ACCESS_POLICY`: Evaluates valid `destination_port` or explicit `UNAUTHORIZED_ACCESS`; `destination_port = NULL` returns empty.

---

## 5. Rollback Artifact Integrity Check

- **Rollback JAR:** `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar`
  - Size: `182,950` bytes
  - SHA-256: `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB`
  - Packaging type: **Thin non-executable JAR** (contains compiled pre-detection classes and `V1..V4` migrations, lacks `Main-Class` manifest and `BOOT-INF/lib/`).
- **Companion Classpath File:** `C:\Tools\cybnexis-home-deploy\central-cp.txt`
  - Size: `6,994` bytes
  - SHA-256: `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7`
- **Verification Proof:** The currently running `127.0.0.1:8445` home process (PID `11552`) is executing from this exact `pre-detection.jar` + `central-cp.txt` pair and passes `/api/v1/health/ready` (`HTTP 200`), proving the rollback runtime command works end-to-end.

---

## 6. Approved Deployment & Rollback Procedure (Execute Only After Explicit Approval)

### A. Pre-Cutover Verification & Logical DB Backup
1. Verify staged checksum matches `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`:
   ```powershell
   (Get-FileHash 'C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-detection-complete.jar' -Algorithm SHA256).Hash
   ```
2. Capture a pre-cutover logical backup of `cybnexis_local` (do **not** modify database state):
   ```powershell
   & 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqldump.exe' -h 127.0.0.1 -P 3306 -u cybnexis_local "--password=<DPAPI>" --single-transaction cybnexis_local > "C:\Tools\cybnexis-home-deploy\backups\cybnexis_local_pre_deploy.sql"
   ```

### B. Deployment Cutover (`8445` Only — Keep MySQL, Keycloak, Syslog Collector, Observer Up)
1. Gracefully stop only the `127.0.0.1:8445` Central Service process (PID `11552` or active task; note Syslog Collector spools any transient collector batches encrypted to `C:\Tools\cybnexis-home-deploy\spool\syslog`).
2. Archive `target\cybnexis-central-service-0.1.0-SNAPSHOT.jar` if present, then copy the verified staged fat JAR into the live target path (verifying SHA-256 post-copy):
   ```powershell
   Copy-Item 'C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-detection-complete.jar' `
             'c:\Users\Saad\.gemini\antigravity\scratch\CYBNEXIS-FIRST-REPO\CYBNEXIS\central-service\target\cybnexis-central-service-0.1.0-SNAPSHOT.jar' -Force
   ```
3. Launch Home Central Service on `127.0.0.1:8445` with `java -jar`, `--spring.profiles.active=dev`, `--spring.config.additional-location=file:///C:/Tools/cybnexis-home-deploy/central-home.yml`, `--cybnexis.deployment.id=local-dev`, TLS keystores/truststores (`client-auth=want`), and existing DPAPI credentials.
4. Post-cutover checks:
   - Confirm `GET https://127.0.0.1:8445/api/v1/health/ready` returns `HTTP 200` (`status=READY`, `database=UP`).
   - Confirm `cybnexis_local.central_events` retains all pre-existing events (`>= 373`, `provenance='UNKNOWN'`), `pending_processing` drains to `0`, and Syslog Collector replays any spooled events cleanly.
   - Open Swing Desktop in authenticated `CENTRAL` mode and verify Dashboard, Network Monitor, Alerts, and Incidents load cleanly.

### C. Immediate Rollback Procedure (If Any Post-Cutover Anomaly Occurs)
1. Stop the `127.0.0.1:8445` staged Central Service process.
2. Restore the baseline JAR from `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar` (verify SHA-256 `5F5E23CC...`).
3. **Critical:** Because the backup JAR is a thin JAR without bundled dependencies, start `8445` via classpath mode (identical to pre-cutover PID `11552`):
   ```powershell
   $fullCp = "C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar;$(Get-Content 'C:\Tools\cybnexis-home-deploy\central-cp.txt' -Raw).Trim()"
   & 'C:\Tools\jdk-21.0.13\bin\java.exe' -Xms256m -Xmx512m `
     '-Djavax.net.ssl.trustStore=C:\Tools\cybnexis-dev-oidc\certs\cybnexis-dev-truststore.jks' `
     '-Djavax.net.ssl.trustStoreType=JKS' `
     -cp $fullCp com.cybnexis.service.CybnexisCentralServiceApplication ...
   ```
4. Verify `/api/v1/health/ready` returns `HTTP 200` and existing `cybnexis_local` rows are intact (`0` data loss).

---

## 7. Outstanding Risks & Mitigations

| Risk | Severity | Mitigation |
| --- | --- | --- |
| **Thin Backup JAR Mistakenly Invoked with `-jar`** | **Medium** | Explicitly documented `-cp` + `central-cp.txt` rollback command (or optionally generate a bootable pre-detection fat JAR before cutover if `-jar` parity is preferred). |
| **Brief Collector Buffering During `8445` Restart** | **Low** | Keep Syslog Collector (`5514`) running; encrypted spool automatically queues and replays events upon `8445` readiness. |
| **Lack of Pre-Cutover DB Snapshot** | **Low** | Included mandatory `mysqldump --single-transaction` step immediately prior to stopping `8445` so pre-cutover state is restorable without touching existing telemetry. |
| **No `cybnexis.detection.*` Overrides in `central-home.yml`** | **Low** | Internal `application.yml` supplies safe defaults (`5/60s`, `15/30s`, `100|500/10s`, `60s` cooldown); home hostflow (`SYSLOG_RFC5424`) pattern produces zero false alerts. |
