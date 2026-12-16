# CYBNEXIS Batch 34 - Home Deployment Acceptance

**Assessment date:** 2026-12-06
**Scope:** Controlled deployment of the detection-complete Central Service JAR
**Target:** `127.0.0.1:8445`
**Database:** `127.0.0.1:3306/cybnexis_local`
**OIDC:** `127.0.0.1:8443`
**Overall result:** **PASS**

## Executive Result

The detection-complete staged JAR was deployed and the live process is verified running the staged artifact on `127.0.0.1:8445`.

Live artifact verification:

- New Central PID: `42704`
- Live target JAR: `CYBNEXIS\central-service\target\cybnexis-central-service-0.1.0-SNAPSHOT.jar`
- Live JAR size: `36,831,742` bytes
- Live JAR SHA-256: `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`
- Runtime checksum: **MATCH**

No MySQL, Keycloak, Syslog Collector, or Host Observer restart occurred during cutover.

## Pre-Cutover Gate

| Check | Result |
|---|---|
| Batch 33 backup exists | PASS |
| Batch 33 backup size | PASS - `757,282` bytes |
| Batch 33 backup readability | PASS - MySQL dump header and dump-complete marker present |
| Batch 33 backup SHA-256 | PASS - `9BB64A64CA985D1B1EE494012F6EC036C88F959BEA35F9C3F3F303F0B4E5A328` |
| MySQL 8.4.9 on 3306 | PASS - PID `22920`, loopback only |
| Keycloak 26.8.2 on 8443 | PASS - PID `31880`, loopback only |
| Existing Central on 8445 | PASS - PID `36124`, loopback only |
| Syslog Collector on 5514 | PASS - PID `38736`, loopback only |
| Host Observer | PASS - PID `38304` |
| Staged JAR SHA-256 | PASS - exact approved hash |
| Rollback JAR SHA-256 | PASS - `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB` |
| Rollback classpath SHA-256 | PASS - `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7` |

The database identity before cutover was:

- Presented: `cybnexis_local@localhost`
- Matched: `cybnexis_local@127.0.0.1`
- Database: `cybnexis_local`
- Server: MySQL `8.4.9`

Fresh pre-cutover counts:

| Measure | Count |
|---|---:|
| `central_events` | `673` |
| UNKNOWN provenance | `673` |
| REAL provenance | `0` |
| simulation origin | `0` |
| `central_alerts` | `0` |
| `central_incidents` | `0` |

## Cutover Procedure

1. Archived the live target JAR before replacement:
   - Path: `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.cutover-baseline-20261206.jar`
   - Size: `36,831,300` bytes
   - SHA-256: `5F25CCE2ECDE79CA69EAE1DE990D67D3725EFC3754CCE1DDF4A195C9D8CE8769`
2. Stopped only Central PID `36124` on `127.0.0.1:8445`.
3. Copied the checksum-verified staged JAR to the live target path.
4. Started the new fat JAR with JDK 21, `dev` profile, `central-home.yml`, deployment ID `local-dev`, HTTPS PKCS12 keystore, and loopback binding.
5. Did not restart MySQL, Keycloak, Syslog Collector, or Host Observer.

## Live Runtime Verification

### HTTPS and MySQL

| Check | Exact Result |
|---|---|
| `GET https://127.0.0.1:8445/api/v1/health/ready` | PASS - HTTP 200 |
| Ready body | PASS - `{"status":"READY","database":"UP"}` |
| Listener | PASS - `127.0.0.1:8445` |
| Process PID | PASS - `42704` |
| Database | PASS - MySQL pool connected to `127.0.0.1:3306/cybnexis_local` |

### Flyway

Live startup verified:

- Flyway successfully validated `4` migrations.
- Current schema version: `4`.
- Result: `No migration necessary`.
- No migration was added or altered.

### Keycloak and OIDC

| Check | Exact Result |
|---|---|
| Discovery HTTPS endpoint | PASS - issuer returned `https://127.0.0.1:8443/realms/cybnexis` |
| JWKS endpoint | PASS - HTTP 200 |
| Authorization Code + PKCE S256 | PASS - real codes exchanged for three test identities |
| Anonymous event read | PASS - HTTP 401 |

The Authorization-Code callback used `127.0.0.1:8765/cybnexis/callback`; curl's follow attempt could not connect because no callback listener was intentionally started. The authorization code was still issued and exchanged successfully for each test identity.

### API RBAC

| Identity | Read Events | Valid Event Write |
|---|---|---|
| `dev-auditor` / `READ_ONLY_AUDITOR` | PASS - HTTP 200 | PASS - HTTP 403 |
| `dev-analyst` / `SECURITY_ANALYST` | PASS - HTTP 200 | PASS - HTTP 200 |
| `dev-unprivileged` | PASS - HTTP 403 | PASS - HTTP 403 |

The analyst valid write produced one accepted record:

- Event ID: `batch34-valid-rbac-smoke-20261206`
- Event record ID: `825`
- Outcome: `ACCEPTED`
- Accepted count: `1`
- Rejected count: `0`
- Provenance: `UNKNOWN`

## Telemetry Preservation

Final post-deployment database counts:

| Measure | Count |
|---|---:|
| `central_events` | `796` |
| UNKNOWN provenance | `796` |
| REAL provenance | `0` |
| `simulation_origin=1` | `0` |
| `central_alerts` | `0` |
| `central_incidents` | `0` |

The increase from 673 to 796 occurred as passive Host Observer telemetry continued normally during acceptance. The existing and newly observed records remained `UNKNOWN`; no REAL provenance was fabricated.

The analyst RBAC smoke event was retained with `UNKNOWN` provenance because it is a controlled acceptance fixture and was not an existing historical record.

## Detection Acceptance

Command:

`mvn -B -Dtest=CentralDetectionEngineTests test`

Result:

- Tests run: `6`
- Failures: `0`
- Errors: `0`
- Skipped: `0`
- Build: `SUCCESS`

This controlled suite covered the five detection categories plus provenance/reliability behavior:

| Category | Result |
|---|---|
| FAILED_LOGIN | PASS |
| PORT_PROBE | PASS |
| HTTP_FLOOD | PASS |
| SQL_INJECTION | PASS |
| ACCESS_POLICY | PASS |
| UNKNOWN provenance / detection safety | PASS |

Live external attack traffic was not sent. All evidence-producing checks were isolated or were valid loopback smoke fixtures.

## Listener and Exposure Verification

| Listener | Exact Result |
|---|---|
| MySQL `127.0.0.1:3306` | PASS - loopback only |
| Keycloak HTTP `127.0.0.1:8080` | PASS - loopback only |
| Keycloak HTTPS `127.0.0.1:8443` | PASS - loopback only |
| Central HTTPS `127.0.0.1:8445` | PASS - loopback only |
| Syslog UDP `::ffff:127.0.0.1:5514` | PASS - loopback only |

No non-loopback listener was found on the CYBNEXIS ports.

No firewall rule was modified.

## Desktop and UI Acceptance

**NOT TESTED**

Authenticated Swing desktop readback was not launched or tested because the Batch 34 authorization covered Central deployment and did not separately authorize desktop configuration changes. The desktop remained outside this cutover.

## Rollback Readiness

Rollback remains available and was not executed:

- Thin rollback JAR: `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar`
- Verified rollback JAR SHA-256: `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB`
- Companion classpath: `C:\Tools\cybnexis-home-deploy\central-cp.txt`
- Verified classpath SHA-256: `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7`
- Live baseline target JAR archive: `cybnexis-central-service-0.1.0-SNAPSHOT.cutover-baseline-20261206.jar`

No rollback was required.

## Safety Actions

- Existing telemetry records were not deleted or rewritten.
- No historical SQL backup was restored.
- No MySQL initialization or credential reset occurred.
- No database migration was necessary.
- No REAL provenance was fabricated.
- No external system was attacked.
- TLS, OIDC, RBAC, and loopback binding remained enabled.

## Final Verdict

**PASS**

The detection-complete JAR is live on `127.0.0.1:8445` as PID `42704`, and the live JAR checksum exactly matches the approved staged artifact. HTTPS readiness and MySQL readiness passed, V1–V4 Flyway state was validated without migration, OIDC PKCE authentication worked, live read/RBAC/403 checks passed, telemetry remained UNKNOWN and intact, and all five detection categories passed the controlled central detection suite.
