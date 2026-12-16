# CYBNEXIS Home Deployment Acceptance

**Assessment date:** 2026-12-06
**Assessment time:** 2026-12-06T15:01:46.810+05:00
**Target Service:** `127.0.0.1:8445`
**Target Database:** `127.0.0.1:3306/cybnexis_local`
**Overall result:** **BLOCKED — deployment not performed**
**Cutover verdict:** **FAIL-CLOSED**

## Executive Result

The deployment was not performed. The live environment did not match the approved preflight baseline:

- MySQL `127.0.0.1:3306`: **NOT LISTENING**
- Keycloak `127.0.0.1:8443`: **NOT LISTENING**
- Central Service `127.0.0.1:8445`: **NOT LISTENING**
- Syslog Collector `127.0.0.1:5514/UDP`: **NOT LISTENING**
- Host-Local Observer: **NOT VERIFIED RUNNING**
- Relevant Java processes: **NONE OBSERVED**

Because the required database and service prerequisites were unavailable, no database backup, process stop, JAR copy, process start, smoke test, detection fixture, or telemetry modification was performed. The strict instruction not to restart MySQL, Keycloak, Syslog Collector, or Host Observer was preserved.

## Exact Baseline Verification

| Check | Exact Result |
|---|---|
| Staged JAR exists | PASS — `C:\Tools\cybnexis-home-deploy\staging\cybnexis-central-service-0.1.0-SNAPSHOT-detection-complete.jar` |
| Staged JAR size | PASS — `36,831,742` bytes |
| Staged JAR SHA-256 | PASS — `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352` |
| Rollback JAR exists | PASS |
| Rollback JAR size | PASS — `182,950` bytes |
| Rollback JAR SHA-256 | PASS — `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB` |
| Rollback classpath exists | PASS |
| Rollback classpath size | PASS — `6,994` bytes |
| Rollback classpath SHA-256 | PASS — `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7` |
| Live Central process on 8445 | FAIL — no process/listener observed |
| Live MySQL on 3306 | FAIL — TCP connection check returned false |
| Live Keycloak on 8443 | FAIL — TCP connection check returned false |
| Live Syslog UDP listener on 5514 | FAIL — UDP endpoint not observed |
| Live target JAR | NOT PRESENT — no `CYBNEXIS\central-service\target\*.jar` file found |

## Backup Requirement

**Status:** **NOT CREATED**

A pre-cutover `mysqldump` of `cybnexis_local` could not be created because `127.0.0.1:3306` was unavailable. No attempt was made to restart MySQL or alter credentials.

An existing dated backup was found but not used as evidence of a fresh pre-cutover backup:

- Path: `C:\Tools\cybnexis-home-deploy\backups\cybnexis_local_pre_deploy_20261205.sql`
- Size: `492,406` bytes
- SHA-256: `961074AC6C48B1EDF5D4A5E931C8A5904AAD9C501BAF07C205B83FB313FAB608`
- Last modified UTC: `2026-12-05T16:17:39.8217733Z`
- Inspection: MySQL dump header for `cybnexis_local`, MySQL 8.4.9, was readable

This file is historical evidence only and does not satisfy the required 2026-12-06 pre-cutover backup.

## Deployment and Rollback State

- Existing running JAR: **not present in the live environment**
- Existing running PID `11552` documented in the preflight report: **not running**
- Staged JAR: **not copied to the live target path**
- Central process: **not stopped or started**
- Existing rollback JAR and classpath: **not altered and checksums verified**
- Rollback procedure: **artifact availability preserved; live rollback execution not applicable because no staged process was started**

## Acceptance Checks

| Requirement | Exact Result |
|---|---|
| HTTPS readiness on 8445 | NOT TESTED — listener unavailable |
| MySQL connectivity | NOT TESTED — listener unavailable |
| OIDC authentication | NOT TESTED — Keycloak unavailable |
| RBAC | NOT TESTED — Central Service unavailable |
| Authenticated event readback | NOT TESTED — Central Service unavailable |
| Existing telemetry record count | NOT VERIFIED live — MySQL unavailable |
| Existing `373+` baseline retention | NOT VERIFIED live; no telemetry was modified |
| UNKNOWN provenance preservation | NOT MODIFIED; live verification unavailable |
| Detection smoke tests | NOT EXECUTED |
| Five detection categories | NOT EXECUTED on the home live service |
| External systems | NOT ACCESSED |
| Alert/incident/telemetry cleanup | NO DATA CHANGED |

## Data Integrity and Scope

- No MySQL restart, schema migration, dump restore, event insert, event update, or event delete was performed.
- No Keycloak restart or configuration change was performed.
- No Syslog Collector or Host Observer restart was performed.
- No firewall or listener configuration was changed.
- No authentication, TLS, or RBAC control was modified or disabled.
- No repository application source or runtime configuration was changed during cutover.
- The repository already contained pre-existing modified/untracked files; they were left unchanged.

## Required Next Action

Restore the documented prerequisites without changing them as part of this deployment:

1. Start MySQL and restore availability on loopback `127.0.0.1:3306`.
2. Start Keycloak and restore availability on loopback `127.0.0.1:8443`.
3. Start or restore the existing Central, Syslog, and Observer runtime baseline if required by the operator.
4. Re-run the pre-cutover baseline, create and verify a new logical backup, preserve the current JAR/classpath, and only then execute the cutover.

**This report records a blocked deployment, not a successful deployment.**
