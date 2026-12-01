# CYBNEXIS Phase 4 Batch 8 — Real Infrastructure Integration Report

**Validation date:** 2026-11-27  
**Scope:** Infrastructure availability gate and locally supported desktop
regression. No live network device, external endpoint, database, certificate,
identity provider, or production resource was contacted or changed.

## Assessment

The real-infrastructure readiness gate is **BLOCKED**. No authorized exporter,
isolated test network, dedicated collector/central host, MariaDB target,
approved test certificates/identities, OIDC provider, or test window was
provided or identified in the available workspace. This is an absence of
verified access, not a claim that the organization has no such resources.
No network discovery or external probing was performed.

The Java Swing desktop sources and tests were compiled with the declared
Java 17 source/target settings on JDK 21.0.12. All 15 custom TestSuite groups
passed. The optional repository database test was skipped because
`CYBNEXIS_RUN_DB_TESTS` was unset. This is local synthetic regression
evidence; it does not demonstrate central readback or a live investigation.

**Deployment classification remains NOT QUALIFIED FOR PILOT DEPLOYMENT.
Phase 4 Step 5 remains PARTIAL.** No source code, database schema, retained
data, credential, security policy, or deployment configuration was changed.

## Infrastructure availability matrix

| Requirement | Finding in this execution environment | Status |
|---|---|---|
| Authorized router, firewall, switch, server, or virtual exporter | No named, authorized device or owner approval was supplied or found in the workspace. No discovery scan was performed. | BLOCKED |
| Real IPFIX v10 exporter | No exporter identity/configuration or approved test traffic was supplied. | NOT AVAILABLE / BLOCKED |
| Real NetFlow v9 exporter | No exporter identity, Source ID, template configuration, or approved packet source was supplied. | NOT AVAILABLE / BLOCKED |
| Real RFC 5424 Syslog source | No authorized device/server, source address, or forwarding configuration was supplied. | NOT AVAILABLE / BLOCKED |
| Isolated test network and firewall approval | No VLAN/range, approved rules, change ticket, test window, or stop conditions were supplied. | BLOCKED |
| Dedicated collector host/VM | Not identified. The available workstation is Windows 10 Pro 22H2, build 19045, x64; it is not evidence of an approved collector deployment host. | NOT VERIFIED |
| Central service deployment | Source exists locally, but no approved deployed endpoint or central service identity was configured. `CYBNEXIS_CENTRAL_BASE_URL` was unset. Local checks found no listener on ports 8080, 8181, or 8443. | BLOCKED |
| MariaDB target | No MariaDB/MySQL service was registered locally; no local listener was found on TCP 3306; DB URL/user/password environment settings were unset. No database connection or migration was attempted. | NOT AVAILABLE / BLOCKED |
| Supported MariaDB version | No owner-approved supported-version declaration or isolated DB instance was provided. Historical MariaDB 10.4.32 evidence is not a current support declaration. | BLOCKED |
| TLS certificate and trusted CA | No certificate/CA provisioning, keystore/truststore path, or approved test identity was provided. No TLS handshake was attempted. | BLOCKED |
| Collector deployment identity | No collector/deployment ID configuration was set for this execution. | BLOCKED |
| OIDC provider and authorized reader | No issuer/client configuration or approved reader account was provided; OIDC remains unavailable for live readback. | BLOCKED |
| Desktop installation environment | Local JDK and project dependencies were available. Compilation and local tests passed; a separately installed/authorized desktop connected to central was not available. | PARTIAL |
| Container-backed integration environment | Docker CLI is present, but daemon/context availability was not established. No container was started and no Testcontainers/MariaDB test was run. | NOT VERIFIED |
| Approved test window and restart authorization | Not provided. No restart, outage, disk-pressure, or certificate-negative operation was attempted. | BLOCKED |

Only variable presence was checked for configuration-sensitive environment
variables; values were not printed. No passwords, keys, tokens, or certificate
material were requested or exposed.

## Validation performed

### Desktop compilation and TestSuite

- **Host:** Windows 10 Pro 22H2 (build 19045), x64; JDK 21.0.12.
- **Configured language level:** Java source/target 17, matching
  `nbproject/project.properties` and `build.xml`.
- **Start:** `2026-11-27T16:46:03.223+05:00`.
- **End:** `2026-11-27T16:46:49.232+05:00`.
- **Method:** Compiled all 125 production Java sources and 17 test sources
  using `javac -encoding UTF-8 -source 17 -target 17`. Outputs were written
  to a unique temporary directory and removed after execution; existing
  `build/` and `dist/` contents were preserved. Ran
  `com.cybnexis.TestSuite` with UTF-8.
- **Result:** PASS. All 15 TestSuite groups passed, including central API
  client, OIDC/PKCE, DTO adapter, alert, incident, event/audit, backend mode,
  and event-detail panel tests. `RepositoryIntegrationTest` reported skipped
  because `CYBNEXIS_RUN_DB_TESTS` was not enabled.
- **Evidence location:** This report, plus the test-run console result from
  the stated time window. The console stream was not separately persisted.

This run does not include provider-backed login, central API connectivity,
database persistence, or a displayed live event. UI test coverage must not be
misreported as central event/alert/incident readback.

### Infrastructure checks not executed

No IPFIX, NetFlow v9, or Syslog packet was sent to an organizational device.
No TLS certificate acceptance/rejection, MariaDB migration/persistence,
service restart, outage/replay, OIDC authorization, real detection-to-alert,
or desktop live-readback test was executed. The Batch 7 loopback packaged
NetFlow v9 smoke test and local-NTFS multi-JVM spool tests remain historical
synthetic evidence; they were not repeated or promoted to Batch 8 live
integration evidence.

The Maven executable exists at
`C:\tools\apache-maven-3.9.9\bin\mvn.cmd`, but a version probe in this session
could not start its JVM because Windows reported insufficient paging-file
memory. No central/Maven regression was attempted. This does not change the
infrastructure blocker: no approved central/MariaDB environment was
configured.

## Batch 8 execution matrix

| Scenario | Infrastructure/device used | Time | Event/alert IDs | Expected vs actual | Evidence | Status |
|---|---|---|---|---|---|---|
| Real IPFIX v10 export to desktop | None; no exporter or isolated network supplied | Not run | N/A | Expected full packet-to-readback workflow; no live test performed. | This report; [E2E matrix](./phase4-step5-end-to-end-validation-matrix.md) | BLOCKED |
| Real NetFlow v9 export via packaged executable | None; no exporter, deployment host, or allowlist supplied | Not run | N/A | Expected packaged listener through persistent authorized readback; no live test performed. | This report; Batch 7 package evidence remains synthetic | BLOCKED |
| Real RFC 5424 Syslog forwarding | None; no device/server or approved source supplied | Not run | N/A | Expected UDP parse, persistence, authorized readback and protocol context; no live test performed. | This report; [E2E matrix](./phase4-step5-end-to-end-validation-matrix.md) | BLOCKED |
| Collector restart and spool replay | No authorized target; no restart permission | Not run | N/A | Expected retained/replayed event with one final persisted identity; not tested in Batch 8. | This report; historical Batch 7 synthetic spool evidence | NOT RUN |
| Central restart and queued-event recovery | No central endpoint or restart authorization | Not run | N/A | Expected durable work to resume once without false completion; not tested. | This report; [E2E matrix](./phase4-step5-end-to-end-validation-matrix.md) | BLOCKED |
| MariaDB migration, persistence, rollback/retry and restart | No DB service/endpoint/owner-approved version or credentials | Not run | N/A | Expected end-to-end persistence and recovery; no DB connection or migration attempted. | This report; local DB test skipped | BLOCKED |
| Trusted/missing/untrusted mTLS and identity enforcement | No approved CA, client certificate, central TLS endpoint, or identity registry | Not run | N/A | Expected valid identity acceptance and invalid identity rejection before persistence; no handshake attempted. | This report; [risk register](./phase4-step5-open-risks-and-blockers.md) | BLOCKED |
| OIDC authorized/unauthorized event, alert and incident readback | No issuer/JWKS/client/reader configuration | Not run | N/A | Expected authorized read and 401/403 negative checks; no authentication attempted. | This report; local OIDC unit tests are synthetic only | BLOCKED |
| Real telemetry through deterministic detection to persisted alert | No live telemetry/central DB/authorized reader | Not run | N/A | Expected matching existing rule and one transactional alert; no real detection demonstration. | This report; historical Batch 6 synthetic evidence | BLOCKED |
| Desktop compilation and full TestSuite | Local Windows 10/JDK 21 workstation; temporary output directories | 16:46:03.223–16:46:49.232 +05:00 | None; synthetic tests only | Java 17 source/target compile passed; 15 groups passed; optional DB test skipped. Live API navigation not exercised. | This report; console results at timestamp | PASS (local regression only); live investigation BLOCKED |
| Duplicate delivery, central/database outage and recovery | No isolated central/DB target or approval for outage tests | Not run | N/A | Expected one event after replay and observable recovery; not tested. | This report; historical unit/synthetic evidence remains separate | BLOCKED |
| Process kill, cross-process spool, capacity-boundary recovery | No Batch 8 spool target was supplied; Batch 7 isolated temp-dir tests are historical | Not run in Batch 8 | N/A | Batch 7 local NTFS child-JVM tests passed; no new Batch 8 result. | [Batch 7 report](./phase4-batch7-collector-deployment-hardening-report.md) | NOT RUN (Batch 8) |

## Exact files and configuration changes

No application, test, database, certificate, deployment, or runtime
configuration files were changed. The only new file is this report; the
existing deployment-readiness, matrix, prerequisite, risk, architecture,
acceptance, and roadmap documents receive Batch 8 status addenda. The desktop
compiler/test output was temporary and cleaned up.

## Blockers and required owner action

Before any live test, obtain named owner approval for the target device,
protocol/export settings, isolated network, destination/ports, test traffic,
test window, stop conditions, and restart/outage operations. Provision a
dedicated collector and central environment, an owner-approved supported
MariaDB instance, unique test certificates and collector identities, OIDC
issuer/client/reader-role configuration, and an installed desktop test
workstation through approved secure channels. Confirm monitoring, data
retention, backup, and acceptance thresholds. Do not send secrets through
reports or chat.

After those prerequisites are provided, execute one protocol path at a time,
preserve the existing authorization boundary, record exact event/alert
references and timestamps, and update the status only from evidence. Incident
creation remains investigator-driven and manually linked; no correlation
policy was invented.

**Final status: real-infrastructure qualification BLOCKED; deployment remains
NOT QUALIFIED FOR PILOT; Phase 4 Step 5 remains PARTIAL.**
