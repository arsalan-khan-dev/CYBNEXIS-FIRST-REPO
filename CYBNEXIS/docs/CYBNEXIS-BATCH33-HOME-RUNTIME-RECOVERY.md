# CYBNEXIS Batch 33 - Home Runtime Recovery

**Assessment date:** 2026-12-06
**Scope:** Restore the previously documented home runtime baseline only
**Deployment cutover:** NOT PERFORMED
**Staged JAR deployment:** NOT PERFORMED
**Overall verdict:** **READY** for a separate deployment authorization

## Executive Result

The Batch 33 runtime recovery succeeded. The existing MySQL data directory and `cybnexis_local` database were preserved; no database reset, initialization, restoration, credential reset, or historical SQL restore was performed.

The documented services were restored as user-session processes and verified on loopback:

| Component | PID | Listener | Status |
|---|---:|---|---|
| MySQL 8.4.9 | 22920 | `127.0.0.1:3306` | READY |
| Keycloak 26.8.2 | 31880 | `127.0.0.1:8080` HTTP / `127.0.0.1:8443` HTTPS | READY |
| Central baseline | 36124 | `127.0.0.1:8445` HTTPS | READY |
| Syslog Collector | 38736 | `::ffff:127.0.0.1:5514/UDP` | READY |
| Host-Local Observer | 38304 | No listening socket; passive polling process | READY |

No required listener was found on a non-loopback address.

## Root Cause

The initial Batch 31/32 downtime was caused by process lifecycle loss, not by an identified database or application configuration corruption:

- The MySQL 8.4.9 binary and existing data directory remained present.
- The existing MySQL configuration remained present with `127.0.0.1:3306`, `bind-address=127.0.0.1`, and `datadir=C:/ProgramData/MySQL/MySQL Server 8.4/Data`.
- The existing `cybnexis_local` directory remained present under the MySQL data directory.
- No matching MySQL, Keycloak, or CYBNEXIS Windows service registrations were found.
- At the start of recovery, no relevant MySQL or Java process was running.
- The only matching prior runtime baseline was a set of user-session processes, not persistent Windows services.

The exact historical shutdown or session-loss event was not established. It is reported as unresolved process-lifecycle history, while the observed recovery blocker is explicitly established.

## Runtime Restoration

### MySQL

Started with the existing binary and existing configuration:

- Executable: `C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqld.exe`
- Version: `8.4.9`
- Existing data directory: `C:\ProgramData\MySQL\MySQL Server 8.4\Data`
- Existing `cybnexis_local` directory: preserved
- Listener: `127.0.0.1:3306`
- PID: `22920`

No initialization or database reset was performed.

### Keycloak

Restored with the existing Keycloak installation, existing realm data, existing loopback host setting, and existing PKCS12 server keystore:

- Installation: `C:\Tools\keycloak-26.8.2`
- Version: `26.8.2`
- HTTPS PID: `31880`
- HTTPS endpoint: `https://127.0.0.1:8443`
- Discovery: HTTP 200
- Issuer: `https://127.0.0.1:8443/realms/cybnexis`
- JWKS endpoint: HTTP 200
- HTTP listener: `127.0.0.1:8080`
- HTTPS listener: `127.0.0.1:8443`

The first HTTPS launch attempt rejected unsupported `--https-host`; it was retried using the repository-documented `--http-host=127.0.0.1` form and successfully started both loopback listeners.

### Central Service Baseline

Restored PID `36124` using the documented pre-detection rollback JAR and verified companion classpath:

- Runtime JAR: `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar`
- JAR size: `182,950` bytes
- JAR SHA-256: `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB`
- Companion classpath: `C:\Tools\cybnexis-home-deploy\central-cp.txt`
- Classpath size: `6,994` bytes
- Classpath SHA-256: `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7`
- Runtime mode: thin JAR classpath mode
- Configuration: `central-home.yml`
- Deployment ID: `local-dev`
- Listener: `127.0.0.1:8445`

The staged detection-complete JAR was not copied or deployed.

Central readiness verified:

- `GET https://127.0.0.1:8445/api/v1/health/ready`
- HTTP `200`
- Body: `{"status":"READY","database":"UP"}`
- Flyway: 4 migrations validated; schema current at version 4

### Syslog and Host Observer

Restored using the existing `Start-CybnexisHomeDeployment.ps1` launcher in a scoped execution-policy bypass:

- Syslog Collector PID: `38736`
- Syslog UDP listener: `127.0.0.1:5514`
- Host Observer PID: `38304`
- Host Observer polling interval: 5 seconds
- Provenance configuration: `UNKNOWN`

## Database Identity and Preservation Evidence

Read-only JDBC/SQL verification returned:

| Field | Result |
|---|---|
| Presented identity | `cybnexis_local@localhost` |
| Matched account | `cybnexis_local@127.0.0.1` |
| Selected database | `cybnexis_local` |
| Server version | `8.4.9` |
| Read-only transaction | Used for baseline counts |

Baseline at the first post-recovery snapshot:

| Measure | Count |
|---|---:|
| `central_events` | `584` |
| `UNKNOWN` provenance | `584` |
| `REAL` provenance | `0` |
| `simulation_origin=1` | `0` |
| `central_alerts` | `0` |
| `central_incidents` | `0` |

After 12 seconds of passive Host Observer operation:

| Measure | Count |
|---|---:|
| `central_events` | `600` |
| `UNKNOWN` provenance | `600` |
| `REAL` provenance | `0` |
| `simulation_origin=1` | `0` |
| `central_alerts` | `0` |
| `central_incidents` | `0` |

The increase from 584 to 600 resulted from normal passive Host Observer telemetry restoration. No historical records were deleted or rewritten. No alerts or incidents were created by recovery operations.

## Flyway Schema History

Read-only Flyway evidence:

| Rank | Version | Description | Success |
|---:|---:|---|---|
| 1 | 1 | deployment database identity | 1 |
| 2 | 2 | incident alert audit | 1 |
| 3 | 3 | event processing foundation | 1 |
| 4 | 4 | telemetry provenance collection | 1 |

## Fresh Logical Backup

The existing approved `cybnexis_local` credential was used through the existing DPAPI secret.

- Path: `C:\Tools\cybnexis-home-deploy\backups\cybnexis_local_pre_deploy_20261206_batch33.sql`
- Size: `757,282` bytes
- SHA-256: `9BB64A64CA985D1B1EE494012F6EC036C88F959BEA35F9C3F3F303F0B4E5A328`
- Inspection: MySQL dump 10.13 header for `cybnexis_local`, MySQL 8.4.9
- Completeness marker: `Dump completed on 2026-12-06 15:15:28`
- Consistency mode: `--single-transaction --no-tablespaces`

The backup was taken after MySQL and Keycloak recovery and before the Central baseline startup. The historical 2026-12-05 SQL backup was not restored or modified.

## Staged and Rollback Artifact Integrity

| Artifact | Size | SHA-256 | Result |
|---|---:|---|---|
| Detection-complete staged JAR | `36,831,742` bytes | `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352` | VERIFIED |
| Pre-detection rollback JAR | `182,950` bytes | `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB` | VERIFIED |
| Rollback companion classpath | `6,994` bytes | `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7` | VERIFIED |

## Listener and Exposure Verification

- MySQL: loopback only
- Keycloak HTTP: loopback only
- Keycloak HTTPS: loopback only
- Central HTTPS: loopback only
- Syslog Collector: loopback only
- No non-loopback listener was found on ports `3306`, `8080`, `8443`, `8445`, or `5514`

No firewall rule was changed.

## Safety Actions Not Performed

- No MySQL initialization or data-directory reset
- No database credential reset
- No historical backup restore
- No telemetry, alert, incident, or audit record deletion
- No telemetry, alert, or incident record rewrite
- No staged JAR copy or deployment cutover
- No Central JAR replacement
- No MySQL or Keycloak Windows-service registration
- No firewall modification
- No authentication, TLS, or RBAC disablement

## Unresolved Items

- The exact earlier process shutdown event could not be established from the available state and logs.
- Central is restored using the pre-detection rollback JAR, not the staged detection-complete JAR.
- The desktop was not launched in this recovery batch.
- OIDC users, RBAC, and desktop readback are not requalified here; they remain outside this recovery batch.

## Separate Deployment Authorization Verdict

**READY**

The runtime baseline is restored, the database identity and schema are verified read-only, 584 pre-passive-observer existing events were backed up with 584 UNKNOWN provenance and zero REAL/simulation records, the backup is complete and checksum-verifiable, Central ready health is HTTP 200 with MySQL UP, and the staged/rollback artifacts remain preserved.

This verdict authorizes re-qualification planning only. It does not authorize or represent a Central JAR cutover. The staged JAR deployment must remain a separate explicitly authorized operation.
