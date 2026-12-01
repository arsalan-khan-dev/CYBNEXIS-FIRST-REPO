# CYBNEXIS Phase 4 Step 5 — Deployment Readiness Audit

**Evidence cut-off:** 2026-11-27  
**Audit scope:** Batch 5, documentation-only. No application source, schema,
retained data, credentials, security policy, or deployment configuration was
changed.  
**Overall classification: NOT QUALIFIED FOR PILOT DEPLOYMENT.** The current
codebase is suitable for continued isolated engineering validation. A limited
organizational pilot is blocked pending owner-approved infrastructure,
protocol-specific integration evidence, identity configuration, operational
controls, and acceptance of unresolved risks. Phase 4 Step 5 remains PARTIAL.

## Assessment at a glance

| Capability | Evidence classification | Readiness |
|---|---|---|
| IPFIX collector/parser, normalized event creation, spool, central ingestion | Implemented; synthetic coverage plus historical controlled local IPFIX-to-H2/MariaDB and mTLS test evidence | PARTIAL; not real-exporter qualified |
| NetFlow v9 and Syslog collector paths | Implemented; synthetic parser/listener/controller and package tests | PARTIAL; no route-to-database E2E for these protocols |
| Encrypted spool, checksum and replay contract | Implemented; synthetic tests; Batch 7 independent-JVM contention/replay tests on local NTFS | PARTIAL; non-Windows/local filesystem qualification, host power-loss durability, and operational storage behavior are open |
| Central event persistence, detection, and alert processing | Implemented; H2 regressions and historical controlled MariaDB IPFIX persistence/failure-injection; Batch 6 adds transactional detection-to-alert processing | PARTIAL; service-restart recovery, target-database alert locking, and stable timing under deployment load are not demonstrated |
| OIDC-authorized desktop event readback | Implemented behind configuration; synthetic auth tests only | NOT RUN; no real provider/reader configured |
| Operational deployment, monitoring, backup and recovery | Guidance exists, but no validated organization deployment or operational system | OPEN / BLOCKING |

No evidence supports production readiness, real-exporter compatibility,
cross-protocol live mTLS, or authorized OIDC event readback.

### Batch 6 lifecycle evidence addendum (2026-11-27)

The central worker now persists/finds an alert for each matching deterministic
detection before marking the event PROCESSED, within the same transaction.
Claim and completion statuses are aligned across the event and processing
records; injected failures roll back and retry. Alert and incident APIs and
the Swing panels now expose source-event/provenance and linked-record
relationships. Investigators still create incidents and explicitly link
alerts. These are synthetic H2 and desktop test results, not full
collector-to-database or provider-backed E2E evidence. MariaDB alert-lock
concurrency remains unverified because its opt-in test was skipped. The
[Batch 6 report](./phase4-batch6-lifecycle-validation-report.md) records
details; the deployment classification remains **NOT QUALIFIED FOR PILOT
DEPLOYMENT**.

## End-to-end architecture trace

| Transition | Implementation, protocol, identity and transformation | Persistence, retry/failure, visibility and evidence |
|---|---|---|
| Exporter/device → collector | IPFIX over UDP (default port 4739), NetFlow v9 over UDP (2055), Syslog RFC 5424 over UDP (5514). Each collector defaults disabled and binds loopback unless explicitly configured otherwise. An exporter/source IP allowlist is checked. Source IP is not cryptographic device authentication; UDP has no transport integrity or acknowledgement. Parsing and normalization occur in separate protocol listeners. See [IPFIX config](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/IpfixCollectorConfig.java), [NetFlow v9 config](../ipfix-collector/src/main/java/com/cybnexis/collector/netflowv9/NetflowV9Config.java), and [Syslog config](../ipfix-collector/src/main/java/com/cybnexis/collector/syslog/SyslogConfig.java). | Bounded worker queues, datagram size checks and source allowlists reject/count some input failures. UDP sender delivery is not acknowledged, so receive-side overload or network loss can be permanent. Synthetic loopback parser/listener tests exist; only IPFIX has historical controlled local exporter-style E2E evidence. |
| Collector → encrypted spool | Each normalized record is encoded in a one-event batch envelope, checksummed, then encrypted with AES-256-GCM using a configured 32-byte key. The spool writes a temporary file, forces file contents, and moves it to a final record name. Batch 7 adds shared-directory OS locking and process-configuration consistency checks. | Records remain pending until matching central acknowledgement; replay runs at startup and on a scheduled interval. The cap counts `.enc`, `.tmp`, and `.corrupt` sizes across processes sharing the tested local NTFS directory; coordination metadata is excluded. Cross-OS/network-filesystem, power-loss directory-entry durability, and disk-full behavior are not qualified. See [EncryptedSpool.java](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/EncryptedSpool.java) and the [Batch 7 report](./phase4-batch7-collector-deployment-hardening-report.md). |
| Collector → central ingestion | HTTPS delivery uses the configured PKCS12 client keystore and truststore; plain HTTP is allowed only for loopback. The central URL must not embed credentials. Each protocol has a dedicated route. The routes verify the peer X.509 certificate/collector CN, request collector ID, allowlist membership, deployment ID, event identity, and centrally recomputed batch checksum. | The client has a 5-second connect timeout and 15-second request timeout. HTTP 408, 429, 5xx, and transport failures are retryable; other non-acknowledgements are permanent classifications. A collector only removes a spool record after an acknowledgement matching batch ID/checksum and accepted-or-duplicate counts. Retry scheduling is periodic; no production alert or retry-age SLA is configured. See [CentralIngestionClient.java](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/CentralIngestionClient.java), [IPFIX route](../central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorIpfixController.java), [NetFlow v9 route](../central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorNetflowV9Controller.java), and [Syslog route](../central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorSyslogController.java). |
| Central ingestion → database | `EventIngestionService` validates event identity, timestamp, addresses, payload size and provenance; creates a server-scoped deduplication key; and calls the repository. `EventRepository.insert()` transactionally inserts the event and its processing row. Collector batch validation is not whole-batch atomic: accepted/rejected events can be reported individually. | Database commit precedes accepted acknowledgement. Database failure rejects that event. A successful event may have `queueSaturated=true`; durable work is recovered by the dispatcher. Central event storage is a separate database from the legacy Swing database. See [EventIngestionService.java](../central-service/src/main/java/com/cybnexis/service/event/EventIngestionService.java) and [EventRepository.java](../central-service/src/main/java/com/cybnexis/service/event/EventRepository.java). |
| Database → processing/detection | The dispatcher uses a bounded in-memory queue and workers, while a scheduled scan recovers queued, due-retry, or expired-lease rows from durable processing state. Processing evaluates the existing deterministic rules, persists detections and associated alerts, then completes event/processing status within a transaction. Claim updates both status records to PROCESSING. | Current defaults are queue capacity 1000, four workers, five attempts and a 60-second lease; failed processing is retried and eventually marked failed. An ingestion acknowledgement is not proof that detection has completed. Batch 6 failure injection validated rollback and retry; historical timing variation is not fully explained. See [EventProcessingDispatcher.java](../central-service/src/main/java/com/cybnexis/service/event/EventProcessingDispatcher.java) and [CybnexisProperties.java](../central-service/src/main/java/com/cybnexis/service/config/CybnexisProperties.java). |
| Detection → alerts/incidents | Each supported deterministic detection now produces/finds one alert referencing its stored detection and source event. Incidents remain investigator-created and alert association remains explicit; no automatic correlation policy exists. | Alert/event/provenance and linked incident/alert relationships are returned through permission-guarded APIs and displayed in Swing. H2 failure injection validates transactions; no MariaDB concurrency validation for the detection lock has been run. See [AlertRepository.java](../central-service/src/main/java/com/cybnexis/service/alert/AlertRepository.java), [AlertController.java](../central-service/src/main/java/com/cybnexis/service/api/v1/alert/AlertController.java), and [IncidentController.java](../central-service/src/main/java/com/cybnexis/service/api/v1/incident/IncidentController.java). |
| Central read API → desktop | Central event reads require `EVENT_READ`, use deployment-scoped repository queries, and include detection summaries only for `DETECTION_READ`. Alert/incident reads retain their existing permissions. The desktop sends the access token; optional OIDC implements Authorization Code + PKCE; defaults remain LEGACY/OIDC disabled. Batch 4 adds protocol event details, and Batch 6 adds alert/event/incident relationship display and navigation. | DTO/service and synthetic API authorization tests pass; no provider-backed central desktop readback exists. See [CentralAlertService.java](../src/com/cybnexis/integration/alert/CentralAlertService.java), [CentralIncidentService.java](../src/com/cybnexis/integration/incident/CentralIncidentService.java), [AlertsPanel.java](../src/com/cybnexis/ui/panels/AlertsPanel.java), and [IncidentsPanel.java](../src/com/cybnexis/ui/panels/IncidentsPanel.java). |

## Deployment requirements audit

| Requirement | Finding | Status |
|---|---|---|
| Java runtime | Central README requires JDK 21; collector compiles with Java release 21. Desktop Ant build uses source/target 17, but latest test execution used JDK 21; JDK 17 runtime was not available. No complete supported OS/JDK matrix is approved. | OPEN |
| Central installation | Executable Spring Boot JAR and production profile exist. A system service, dedicated OS account, signed release artifact, upgrade/rollback procedure, and organization install have not been qualified. | OPEN |
| MariaDB | MariaDB 10.4.32 has historical controlled compatibility/failure-injection evidence. It is not a current supported-version declaration; Batch 6 lifecycle regressions used H2 and skipped the opt-in MariaDB test. Docker tests for MySQL 8.4.4 were skipped. The new alert lock/idempotency path has not been validated on MariaDB. | OPEN |
| Collector installation/service management | Default IPFIX, Syslog-classifier, and Batch 7 NetFlow v9 executable JARs build. The NetFlow v9 artifact has a dedicated manifest start class and PowerShell/shell launchers. No OS service unit, service manager, installer, ownership/permission model or upgrade process was validated. | OPEN |
| UDP/firewall | Defaults are IPFIX 4739, NetFlow v9 2055, Syslog 5514, but all listeners default to `127.0.0.1`; explicit bind and network policy are owner choices. No firewall rules or authorized production source ranges were supplied. | OPEN |
| TLS/certificates | Collector HTTPS requires client keystore and truststore. Central production profile defaults TLS disabled and client-auth `none`. Dedicated local IPFIX TLS/mTLS tests previously passed, including missing/expired/untrusted certificate rejection; cross-protocol live handshake was not run. If a proxy terminates TLS, the application must still receive a verified client identity; forwarding a caller-controlled header is insufficient. | BLOCKING configuration and integration proof |
| Collector identity | Routes require a certificate CN matching `X-CYBNEXIS-Collector-ID`, an allowlist and matching deployment identity. IPFIX allowlist has a base property; NetFlow v9 and Syslog allowlists must be supplied through deployment properties/environment. Enrollment, rotation, revocation and lost-host procedures are not operationally validated. | OPEN |
| OIDC | Central resource-server OIDC is disabled by default. Desktop OIDC is disabled and the backend mode is `LEGACY`. Issuer/JWKS/audience, public client, callback registration, reader role claim and approved identity are absent. | BLOCKING for authorized desktop readback |
| Desktop authorization | Server-side role/permission checks exist; synthetic authorization tests pass. No organization reader identity or user/device installation was tested. | OPEN |
| Configuration/secrets | Environment configuration is supported, but no organization secret manager, file permission policy, secret rotation process, or controlled production configuration was tested. Do not place secrets in reports, tickets or chat. | OPEN |
| Backup/recovery | Product deployment strategy describes backup, retention and restore recommendations; no scheduled backup, restore drill, spool-key recovery, RPO/RTO, or disaster-recovery workflow has been validated. | BLOCKING |
| Logs/retention | Central Logback writes INFO-level console output; no rotation/retention or centralized log integration is configured in the inspected source. No finite organization retention policy was validated. | OPEN |
| Health/monitoring | Central liveness is process-level; readiness checks database availability, but an unconfigured datasource is reported ready. Collector health endpoints are optional, bind loopback, are unauthenticated, and report central delivery readiness as `NOT_PROBED`. No scraper, alert rules or operator thresholds were deployed. | BLOCKING operational qualification |
| Queue/storage limits | Defaults exist, but no production sizing, sustained-load, outage-duration, disk-full, fairness, or source-rate policy was approved. UDP continues arriving even when downstream capacity is exhausted. | BLOCKING |

## Existing validation evidence

Evidence must be interpreted at its actual scope:

1. **Latest Batch 6 synthetic regressions (2026-11-27):** central full suite
   discovered 109 tests, with 102 passed, 0 failures/errors and 7 skipped (6
   Docker/Testcontainers and 1 opt-in MariaDB); `EventProcessingIntegrationTests`
   passed 15/15 and `ExistingServiceIntegrationTests` passed 8/8. Default and
   Syslog collector packages each passed 82/82. Full desktop source and test
   trees compiled on JDK 21 using Java 17 source/target settings; 15 test
   groups passed and the opt-in repository test was skipped. The central
   MariaDB atomicity test was skipped, so new alert-lock concurrency remains
   unverified. See the [Batch 6 report](./phase4-batch6-lifecycle-validation-report.md)
   and [final validation history](./phase4-step5-final-validation-report.md).
2. **Historical controlled local IPFIX integration (2026-11-23):** local
   synthetic UDP IPFIX, encrypted spool, central HTTPS/mTLS and H2/MariaDB
   persistence were exercised. Tests also rejected missing, expired and
   untrusted certificates. This is not a physical/virtual vendor exporter test
   and is not cross-protocol live mTLS. See the
   [Step 2 final validation report](./phase4-step2-final-validation-report.md)
   and [MariaDB compatibility report](./mariadb-10-4-compatibility.md).
3. **Cross-protocol regression:** checksum, protocol identity, deduplication,
   replay, queue and read-model tests are synthetic; no combined collector →
   each dedicated route → database run exists for NetFlow v9 or Syslog. See
   the [cross-protocol validation report](./phase4-step5-cross-protocol-validation-report.md).
4. **No production validation:** no authorized production exporter/network,
   configured OIDC reader, production monitoring, backup restore, or qualified
   deployment environment is evidenced.

## Asynchronous processing timing investigation

The latest Batch 6 central run passed all 15 `EventProcessingIntegrationTests`
invocations and the complete central suite passed 102 with 7 documented
skips. A latch-controlled alert-write failure test observed both event and
processing rows in PROCESSING while writes were held, then verified rollback,
RETRY_SCHEDULED, and one eventual alert across three repetitions. Earlier central invocations recorded
intermittent test errors, including a 10-second assertion expecting the
transient `RETRY_SCHEDULED` state while the observed state had already become
`PROCESSED`; another concurrent run reported an `UnfinishedStubbingException`.
The controlled test now validates the intended processing-state contract and
confirms a later PROCESSED state occurs only after retry succeeds. It does not
reproduce the old timing schedule, so the historical variation is not claimed
fully resolved or deployment-qualified. The old PROCESSED observation was
evidence that the test saw a later state, not evidence of lost data. See the
[Batch 6 report](./phase4-batch6-lifecycle-validation-report.md).

## Critical blockers before an organizational pilot

1. Provide written authorization, a representative exporter/device per
   protocol, and an isolated test network.
2. Agree on a supported Java/OS/database deployment matrix and qualify
   installation, service lifecycle, upgrades and rollback.
3. Configure and prove central TLS/mTLS on the actual deployment path and
   verify certificate rejection for each collector route.
4. Configure provider-backed OIDC, a public desktop client and an approved
   least-privilege reader; prove authorized and unauthorized API access.
5. Run end-to-end persistence, duplicate/replay, restart and outage-recovery
   scenarios for IPFIX, NetFlow v9 and Syslog with owner-approved test data.
6. Approve queue/spool/storage sizing and fairness policy; demonstrate
   saturation and recovery without silent loss.
7. Deploy monitoring, log rotation/retention, backup and restore, and a
   finite data-retention policy; verify actual recovery objectives.
8. Qualify or formally restrict the target OS/filesystem for shared spool
   locks, continue investigating historical asynchronous timing variation,
   and accept response-time redaction limitations.

## Recommended execution order and Step 5 completion criteria

1. Owner signs the prerequisites checklist and provides a lab/network,
   supported runtime/database target, certificates, OIDC settings and test
   identities through approved secure channels.
2. Establish monitored central and collectors; verify install/start/stop,
   TLS/mTLS trust and rejection, configuration controls and health semantics.
3. Run each protocol through authorized exporter → collector → encrypted
   spool → authenticated route → database → processing → authorized read API.
4. Exercise duplicate replay, collector/central restart, database outage,
   queue/spool capacity and recovery. Confirm bounded errors, no silent
   deletion, one logical event per identity, and documented UDP loss behavior.
5. Complete OIDC desktop readback and access-denial checks, including
   deployment isolation and protocol context.
6. Verify backup/restore, key recovery, retention, disk exhaustion, logging,
   rotation and monitoring against owner-approved RPO/RTO and alert thresholds.
7. Repeat focused/full regressions and integration/soak runs; explain or
   mitigate the asynchronous test timing variation with repeatable evidence.
8. Obtain named security, operations, data-owner and product acceptance of
   residual risks and precise pilot scope.

Step 5 can be declared complete only after every required acceptance row has
evidence at the appropriate integration level, all blocking risks are closed
or formally accepted, and the owner signs the deployment decision. Synthetic
tests alone do not satisfy these gates.

## Batch 7 collector hardening addendum (2026-11-27)

**Classification remains NOT QUALIFIED FOR PILOT DEPLOYMENT; Phase 4 Step 5
remains PARTIAL.** Batch 7 addressed cross-process local-spool coordination
and independent NetFlow v9 packaging only.

- `SpoolDirectoryLock` combines a canonical-path in-JVM fair lock with an OS
  `FileLock`. Mutation/capacity operations share `.cybnexis-spool.lock`;
  replay is serialized with `.cybnexis-spool-replay.lock`. Locks use bounded
  acquisition (10 seconds), fail closed on timeout/interruption/unsupported
  locking, and OS locks are released by process termination.
- `.cybnexis-spool.policy` records the configured cap and a one-way SHA-256
  key fingerprint, not the key. Processes using a shared directory must match
  both values. Lock files, policy file, and policy temporary metadata are
  excluded from capacity accounting. Existing encrypted records are not
  migrated.
- Six separate-JVM tests cover simultaneous capacity-boundary admissions,
  concurrent writers, replay exclusivity, ACK/replay byte-conditional
  deletion, OS lock release after process termination, and temporary-file
  quarantine/recovery. The full collector suite passed 89/89 with no skips.
  The tests ran on Windows 10/JDK 21.0.12 using local NTFS. NFS/SMB,
  cross-host locking, Linux/macOS, host power-loss/directory-entry durability,
  and disk-full behavior remain unqualified.
- The new artifact is
  `ipfix-collector/target/cybnexis-ipfix-collector-0.1.0-SNAPSHOT-netflow-v9.jar`.
  Its Spring Boot manifest selects
  `com.cybnexis.collector.netflowv9.NetflowV9CollectorApplication`; the
  artifact contains its runtime dependencies. The packaged-artifact smoke
  test verified UDP startup, synthetic template/data parsing, mock-central
  acknowledgement, backlog drain, and graceful console stop. Default IPFIX
  and Syslog artifacts also rebuilt and launched with disabled defaults.
- These are synthetic/local package tests, not real-exporter compatibility,
  live mTLS, database persistence, OIDC readback, production service
  management, or pilot/production validation. The owner prerequisites and
  other deployment blockers remain in force. See the [Batch 7 report](./phase4-batch7-collector-deployment-hardening-report.md).

## Batch 8 infrastructure gate (2026-11-27)

**No live integration was authorized or attempted.** The availability check
found no confirmed authorized real exporter, isolated test network, dedicated
collector/central deployment, supported MariaDB target, test CA/collector
identity, OIDC provider/reader, or approved outage/restart window. No external
host was scanned or contacted.

The local desktop compiled at Java 17 source/target and passed all 15 custom
TestSuite groups on JDK 21.0.12; the optional repository DB test was skipped.
This is local synthetic regression evidence only. No real protocol, live
mTLS, MariaDB persistence, OIDC readback, real detection-to-alert, or live
desktop readback scenario has Batch 8 evidence.

The exact local observations and scenario matrix are in the
[Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md).
No application or deployment configuration was changed. Overall readiness
remains **NOT QUALIFIED FOR PILOT DEPLOYMENT** and Phase 4 Step 5 remains
**PARTIAL**.

## Batch 21 final security verification addendum (2026-11-28)

Independent source review verified strict full-string CSV negative numeric
matching, full-width/control formula detection, and compare-and-set password
replacement for self-service migration, weak-PBKDF2 rehash and administrator
reset. Database concurrency and last-login/audit semantics remain
runtime-dependent.

The static CSV fixture is executable and has expanded coverage, but public
incident/audit export and spreadsheet behavior remain unverified. No runtime
PASS is claimed.

No source, test, fixture, application, database, service, VM, container,
network, certificate or REAL provenance change was made. No runtime PASS is
claimed.

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**

## Batch 20 post-remediation security audit addendum (2026-11-28)

Independent source review confirmed the original hard-coded credential path is
removed and normal password verification rejects legacy SHA-256 hashes. Legacy
verification is isolated to migration and CSV text uses a shared neutralization
boundary.

The audit found incomplete remediations:

- mixed negative formula/text may bypass the CSV negative-number exception;
- password migration hash, last-login and audit operations are not explicitly
  atomic and have no compare-and-set guard.

No source, database, test, application, service, VM, container, network,
certificate or REAL provenance change was made. Runtime behavior remains NOT
VERIFIED.

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** See [Batch 20 post-remediation audit](./phase4-batch20-post-remediation-security-audit.md).

## Batch 19 security remediation addendum (2026-11-28)

Batch 19 remediated the three source findings in the legacy desktop
authentication and CSV export paths:

- no hard-coded legacy administrator credential comparison remains;
- normal password verification rejects legacy SHA-256 hashes; legacy
  verification is migration-only and requires password replacement;
- alert, incident and audit CSV text values pass through formula-neutralizing
  UTF-8 export handling.

No database records or schema were changed. No tests or application processes
were executed. Source-level compatibility remains to be confirmed by runtime
authentication, migration, role, export and spreadsheet checks.

Other pilot blockers, including multi-deployment alert/incident scoping,
exporter trust, live mTLS/revocation, database qualification and infrastructure,
remain open.

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** See [Batch 19 remediation report](./phase4-batch19-security-remediation-report.md).

## Batch 18 static pre-deployment audit addendum (2026-11-28)

The repository received a read-only comprehensive audit. It found no
source-evidenced unauthenticated remote code execution or parameterized-SQL
injection and confirmed that direct SQL in the inspected repositories uses
bound parameters. The audit identified:

- cross-deployment alert/incident scoping gaps;
- a legacy hard-coded administrator credential compatibility path;
- legacy SHA-256 password compatibility;
- CSV formula injection;
- CN-only collector identity with incomplete revocation/fingerprint/SAN binding;
- unresolved UDP exporter provenance;
- desktop HTTP loopback and OIDC refresh lifecycle gaps;
- retention and live operational evidence gaps.

No tests, builds, services, databases, VMs, containers, network changes,
certificates or source changes were made. All runtime-dependent issues remain
NOT VERIFIED.

See [Batch 18 static audit](./phase4-batch18-comprehensive-static-audit-report.md),
[security findings](./phase4-batch18-security-findings-register.md), and
[remediation roadmap](./phase4-batch18-prioritized-remediation-roadmap.md).
**Deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT; Phase 4 Step 5 remains
PARTIAL.**

## Batch 15 full regression and packaging addendum (2026-11-28)

This addendum updates local verification evidence only; it does not change
the earlier deployment assessment or its historical evidence cut-off.

| Verification | Result | Evidence boundary |
|---|---|---|
| Central service Maven regression | PASS WITH EXCLUSIONS | 118 run: 117 passed, 1 opt-in MariaDB test skipped; six MySQL/Testcontainers tests were not run because no local image was available and no image was downloaded. |
| Collector Maven regression | PASS | 94 passed, 0 failures/errors/skips. |
| Collector executable packages | PASS (BUILD) | IPFIX, NetFlow v9 and Syslog JARs built with Maven offline. |
| Packaged/launcher checks | PASS (LOCAL) | Both NetFlow launchers reject missing mTLS settings and HTTP; packaged artifact rejects HTTP. |
| Desktop | PASS (LOCAL) | 142 Java files compiled at release 17; all 15 TestSuite groups passed. Database integration remained disabled. |

No live exporter, production mTLS, provider-backed OIDC, MariaDB or integrated
protocol-to-desktop workflow was tested. The MySQL Testcontainers class, the
opt-in MariaDB test and desktop DB test remain unverified. This new local
evidence does not close exporter identity, operational readiness, database
qualification, or live infrastructure gates.

**Current classification remains NOT QUALIFIED FOR PILOT DEPLOYMENT; Phase 4
Step 5 remains PARTIAL.** See the [Batch 15 readiness matrix](./phase4-batch15-deployment-readiness-matrix.md)
and [full regression report](./phase4-batch15-full-regression-report.md).

## Batch 22 real environment activation addendum (2026-11-29)

The host and source were reviewed without infrastructure changes. The
development central service is loopback-only, but current unauthenticated
actuator liveness/readiness probes returned HTTP 401. The desktop database is
MariaDB 10.4.32 with a local `cybnexis` schema; it is not the central telemetry
database, and its listener is bound to all interfaces. No exporter, approved
isolated test network, production PKI or desktop OIDC configuration was
identified.

Source changes harden numeric IPFIX allowlist parsing and prevent a CENTRAL
dashboard from showing local simulation/legacy metrics. REAL rejection is
unchanged. Targeted tests passed: exporter registry 4, dashboard mode 2,
backend mode 9 (including a new invalid-configuration warning case),
provenance policy 7, collector authorization/checksum/
deduplication 26, and in-memory H2 event processing 15. The full desktop suite
was not run because its existing test compilation fails at
`UserServiceTest.java:78` (String passed where `char[]` is required).

No real exporter was connected; no REAL provenance, collector-to-central
delivery, real database persistence/readback, real-source detection/alert,
desktop central readback or recovery was verified. The MariaDB integration
test and full Maven suites were not run. No retained telemetry or
infrastructure was modified.

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT. Batch 22 real-world acceptance is BLOCKED.** See the [Batch 22
readiness report](./phase4-batch22-phase4-roadmap-and-deployment-readiness-report.md)
and [acceptance matrix](./phase4-batch22-real-telemetry-acceptance-test-matrix.md).
