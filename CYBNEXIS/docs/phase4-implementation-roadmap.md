# CYBNEXIS Phase 4 Network Telemetry Roadmap

## Batch 22 real environment activation (2026-11-29)

Batch 22 completed a bounded local inventory and safe desktop/allowlist
hardening. No approved exporter, authenticated exporter transport, isolated
test network, desktop OIDC configuration or central production database was
available. Central REAL rejection remains unchanged.

- IPFIX source allowlist now rejects hostname entries and invalid CIDR prefix
  lengths. This remains address filtering, not exporter authentication.
- CENTRAL-mode desktop dashboard now disables the local simulation controls
  and legacy summary metrics; LEGACY explicitly labels its engine as
  simulation.
- New focused exporter and dashboard tests passed. Targeted backend-mode,
  central provenance, collector authorization/deduplication and in-memory H2
  event-processing tests passed.
- Full desktop suite compilation remains blocked by the existing
  `UserServiceTest.java:78` String/`char[]` type mismatch.
- No real-world telemetry was sent or received. MariaDB is bound to all
  interfaces and requires owner review; no infrastructure was changed.

Reports: [Batch 22 overall](./phase4-batch22-real-environment-integration-report.md),
[environment](./phase4-batch22-environment-capability-and-blocker-report.md),
[exporter trust](./phase4-batch22-trusted-exporter-authentication-report.md),
[protocol compatibility](./phase4-batch22-protocol-integration-and-compatibility-report.md),
[central database](./phase4-batch22-central-database-end-to-end-verification-report.md),
[desktop integration](./phase4-batch22-desktop-central-backend-integration-report.md),
[acceptance matrix](./phase4-batch22-real-telemetry-acceptance-test-matrix.md),
[security register](./phase4-batch22-security-findings-and-remediation-register.md),
and [readiness](./phase4-batch22-phase4-roadmap-and-deployment-readiness-report.md).

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED. Batch 22
real-world acceptance is BLOCKED.**

## Batch 21 final security verification (2026-11-28)

Batch 21 independently reviewed Batch 20 fixes from source only.

- The CSV negative-number regex is full-string matched; mixed negative
  formula/text no longer qualifies as numeric. Full-width/Unicode/control
  behavior remains runtime-dependent.
- Self-service password migration compares old hash/salt before replacement.
- Automatic low-iteration PBKDF2 rehash and administrator reset now use
  previous hash/salt compare-and-set (P21-001/P21-002).
- Database concurrency and last-login/audit transaction behavior remain runtime
  verification items.
- The static CSV fixture now covers mixed-negative text, negative exponent
  numbers, ASCII/full-width formulas, CR/LF/tab and BOM; public incident/audit
  exports and spreadsheet parsing remain unverified.
- No tests or fixtures were executed. Source fixes and fixture expansion were
  applied in this follow-up turn.

Reports: [final verification](./phase4-batch21-final-security-verification-report.md),
[CSV review](./phase4-batch21-csv-formula-handling-source-review.md),
[password concurrency review](./phase4-batch21-password-migration-concurrency-review.md),
[fixture coverage](./phase4-batch21-static-fixture-coverage-review.md),
[runtime register](./phase4-batch21-remaining-runtime-verification-register.md).

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**

## Batch 20 post-remediation security audit (2026-11-28)

Batch 20 independently reviewed Batch 19 without source modification or runtime
execution.

- Administrator credential and legacy fallback paths were searched
  repository-wide; no active hard-coded credential or alternate bypass was found.
- Password creation remains PBKDF2-HMAC-SHA-256 with a random 16-byte salt.
  Normal verification rejects legacy hashes; migration verification is isolated.
- CSV alert, incident and audit exports use a shared neutralizer. It does not
  fully close mixed negative formula/text input, so P20-001 remains open.
- Password migration state is not explicitly atomic and lacks compare-and-set
  concurrency protection, so P20-002 remains open.
- Unicode/control-character spreadsheet behavior remains runtime-dependent.
- No REAL provenance, database, account, test, infrastructure or source change
  was made.

Deliverables: [post-remediation audit](./phase4-batch20-post-remediation-security-audit.md),
[administrator verification](./phase4-batch20-administrator-authentication-verification-report.md),
[password migration review](./phase4-batch20-password-migration-source-review.md),
[CSV verification](./phase4-batch20-csv-export-security-verification-report.md), and
[repository-wide findings](./phase4-batch20-repository-wide-related-findings-report.md).

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**

## Batch 19 security findings remediation (2026-11-28)

Batch 19 changed source only for the three Batch 18 findings:

- removed the special hard-coded legacy administrator credential path;
- separated migration-only legacy SHA-256 verification from normal PBKDF2 login;
- required a forced modern password replacement for legacy-format accounts;
- applied spreadsheet formula neutralization to all text fields in CSV exports;
- used UTF-8 writing while preserving negative numeric compatibility and CSV quoting.

No database records/schema, tests/application processes, certificates, services,
infrastructure or REAL provenance settings were changed.

Deliverables: [remediation report](./phase4-batch19-security-remediation-report.md),
[authentication report](./phase4-batch19-authentication-hardening-report.md),
[password migration design](./phase4-batch19-password-hash-migration-design.md),
[CSV security report](./phase4-batch19-csv-export-security-report.md), and
[security regression checklist](./phase4-batch19-security-regression-checklist.md).

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** Runtime verification remains required.

## Batch 18 comprehensive static pre-deployment audit (2026-11-28)

Batch 18 inspected the complete repository read-only: desktop, central service,
IPFIX, NetFlow v9, Syslog, POM/build configuration, migrations and existing
documentation. No application test/build, database, service, VM, container,
network, certificate or source change was performed.

Key static findings:

- Central alert and incident repositories are not deployment-scoped.
- Legacy authentication no longer contains a hard-coded credential compatibility path.
- Legacy SHA-256 verification is migration-only and requires forced password migration.
- CSV exports do not neutralize spreadsheet formulas.
- Collector authorization is CN-based and lacks fingerprint/SAN/revocation binding.
- UDP exporter provenance remains physically unverified and REAL remains rejected.
- Desktop OIDC refresh automation is incomplete.
- Retention, backup/restore and live operational qualification remain open.

The static audit deliverables are the [comprehensive report](./phase4-batch18-comprehensive-static-audit-report.md),
[architecture audit](./phase4-batch18-architecture-and-dependency-audit.md),
[security register](./phase4-batch18-security-findings-register.md),
[feature matrix](./phase4-batch18-feature-completeness-matrix.md),
[API/data review](./phase4-batch18-api-and-data-model-audit.md),
[reliability review](./phase4-batch18-reliability-and-data-integrity-review.md),
[desktop review](./phase4-batch18-desktop-ui-workflow-review.md),
[deployment audit](./phase4-batch18-configuration-and-deployment-audit.md),
[code quality review](./phase4-batch18-code-quality-review.md), and
[remediation roadmap](./phase4-batch18-prioritized-remediation-roadmap.md).

**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** Runtime-dependent findings are NOT VERIFIED.

## Batch 16 isolated lab readiness and qualification plan (2026-11-28)

Batch 16 performed read-only infrastructure reassessment and prepared an
isolated integration design and qualification plan. No infrastructure or
source changes were made.

- Current Windows host is **BLOCKED**: 7.87 GiB RAM, less than 0.5 GiB
  available, maximum 31.21 GiB free on one volume, and guest capability
  unverified. The Docker Linux engine responds, but has no local MySQL/MariaDB
  image; MariaDB 13.0.2 files are not an approved/running database.
- PostgreSQL 18 and existing Docker container mappings occupy port 5432/5434;
  these services were not accessed or changed.
- Recommendation: defer live qualification until an authorized dedicated
  machine or adequately provisioned isolated VM host passes the Batch 10
  resource gates and owners approve source network, MariaDB, PKI, OIDC,
  provenance and test-data handling. Cloud remains unapproved by default.
- A proposed architecture separates source, collectors, central/MariaDB,
  desktop/OIDC and offline test PKI. Collectors use HTTPS/mTLS to central;
  only central may access the disposable database. Desktop receives no DB
  credentials.
- A test-only identity/provenance plan requires SIMULATION for virtual and
  generated telemetry, UNKNOWN for unverifiable sources, and continued REAL
  rejection. Twelve independently executable E2E scenarios are documented.
- No services, VMs, containers, databases, exporters, certificates or
  firewall/network settings were started, created or changed.

Deliverables: [infrastructure reassessment](./phase4-batch16-infrastructure-reassessment-report.md),
[lab architecture](./phase4-batch16-isolated-lab-architecture.md),
[decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md),
[network/port matrix](./phase4-batch16-lab-network-and-port-matrix.md),
[test identity plan](./phase4-batch16-test-certificate-and-identity-plan.md),
[12-scenario test plan](./phase4-batch16-end-to-end-qualification-test-plan.md).
The [prerequisites](./phase4-batch9-infrastructure-prerequisites-matrix.md),
[R17 plan](./phase4-batch9-r17-blocker-resolution-plan.md), and
[acceptance matrix](./phase4-step5-acceptance-matrix.md) are updated.
**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**

## Batch 15 full regression and packaging verification (2026-11-28)

Batch 15 verified the Batch 14 transport-security changes without altering
source code, schemas, retained records, certificates, secrets, or infrastructure.

- Central Maven regression passed with 118 tests reported (117 passed, one
  opt-in MariaDB test skipped); six MySQL/Testcontainers tests were excluded
  because the image was not locally present and downloads were not authorized.
- Collector Maven regression passed all 94 tests. IPFIX, NetFlow v9, and Syslog
  executable packages built successfully in Maven offline mode.
- Windows PowerShell and Git Bash NetFlow launchers rejected missing mTLS
  configuration and HTTP central URLs. The packaged NetFlow artifact rejected
  HTTP without downgrade.
- The desktop compiled 142 source/test files at Java release 17; all 15
  configured TestSuite groups passed. Its opt-in DB test remained disabled.
- Automated provenance tests still reject REAL in all three UDP collectors
  and central ingestion. UNKNOWN and SIMULATION remain covered.
- No live mTLS, exporter, MariaDB, MySQL-container, OIDC-provider, or
  protocol-to-database-to-desktop deployment validation was performed.

See the [Batch 15 full regression report](./phase4-batch15-full-regression-report.md),
[deployment readiness matrix](./phase4-batch15-deployment-readiness-matrix.md),
and [acceptance matrix](./phase4-step5-acceptance-matrix.md).
**Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**

## Batch 14 production transport security hardening update

Batch 14 hardens collector-to-central transport configuration without enabling
REAL or changing exporter-to-collector authentication.

- Central service defaults to `prod`, which requires HTTPS, client certificate
  authentication (`need`), and configured current server/trust material.
- Explicit `dev` and `test` profiles remain available for isolated local use;
  they disable TLS and must not be used in production.
- IPFIX, NetFlow v9, and Syslog share an HTTPS-only mTLS delivery client with
  hostname verification, current client-chain checks, no HTTP fallback, and
  no redirect downgrade.
- Central routes continue to bind a trusted certificate identity to
  protocol-specific collector authorization and deployment context.
- Source/test changes and operator guides were added. Complete central and
  collector source/test trees compiled; 28 focused TLS/authorization tests
  passed through the cached JUnit Platform launcher. Full regression suites,
  packaging checks, and live certificate validation were NOT RUN because Maven
  is unavailable in this workspace.
- CRL/OCSP revocation, unique SAN/fingerprint identity binding, and trusted
  proxy identity propagation remain unimplemented; rotation/restart procedures
  are documentation only.
- REAL remains rejected by all collectors and central ingestion. mTLS
  authenticates the collector-to-central hop, not the upstream exporter.

See the [Batch 14 report](./phase4-batch14-production-transport-security-report.md),
[TLS configuration guide](./production-tls-configuration-guide.md),
[certificate lifecycle guide](./certificate-lifecycle-and-rotation-guide.md),
[regression evidence](./phase4-batch14-security-regression-evidence.md), and
[configuration matrix](./phase4-batch14-deployment-configuration-matrix.md).
Phase 4 Step 5 remains **PARTIAL**. Deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 13 secure exporter transport feasibility update

Batch 13 assessed standards-based exporter-to-collector authentication. No
source, configuration, schema, retained data, certificate, network, system
or deployment changes were made.

- Current IPFIX, NetFlow v9 and Syslog collectors all receive UDP datagrams;
  source addresses and protocol identifiers are not authenticated.
- RFC 7011 supports IPFIX TLS/TCP and DTLS/UDP with mutual authentication;
  this capability is not implemented in the current collector.
- RFC 3954 NetFlow v9 specifies no native confidentiality, integrity or
  authentication. An IPsec/tunnel overlay is conditional and authenticates
  the tunnel endpoint, not necessarily a device behind a gateway.
- RFC 5425 TLS/TCP, RFC 6012 DTLS/UDP and RFC 5848 signed Syslog messages are
  technical options; the current listener/parser implements none of them.
- Collector-to-central mTLS and exporter-to-collector authentication are
  separate trust boundaries. Batch 13 found the production profile insecure;
  Batch 14 changes the profile defaults but still does not demonstrate active
  deployment mTLS.
- Future central REAL decisions require centrally verifiable exporter
  evidence bound to the event, owner-approved physical enrollment, current
  registry policy and revocation/freshness checks. Collector assertions alone
  are insufficient.
- Existing UDP functionality remains for SIMULATION/UNKNOWN; REAL remains
  rejected. Historical records are unchanged.

See the [Batch 13 feasibility report](./phase4-batch13-secure-transport-feasibility-report.md),
[trust architecture](./phase4-batch13-exporter-to-collector-trust-architecture.md),
[REAL technical requirements](./phase4-batch13-real-provenance-technical-requirements.md),
[migration plan](./phase4-batch13-secure-transport-migration-plan.md), and
[owner decisions](./phase4-batch13-owner-decision-register.md).

Phase 4 Step 5 remains **PARTIAL**. Deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 12 trusted-exporter architecture update (2026-11-28)

Batch 12 is documentation-only architecture and decision preparation. It
audited Batch 11 enforcement and proposed a centrally governed, versioned
exporter registry, protocol-specific identity mapping, REAL acceptance
standard, threat mitigations and onboarding/revocation lifecycle.

- No application, schema, retained-data, certificate, network or deployment
  changes were made.
- REAL remains rejected by all currently supported UDP collector protocols
  and central ingestion.
- Collector mTLS authenticates the collector-to-central connection; it does
  not authenticate the upstream UDP exporter.
- UDP peer addresses and IPFIX Observation Domain ID, NetFlow v9 Source ID,
  or Syslog hostname are observed/asserted metadata, not cryptographic source
  identity.
- The existing central YAML policy has no validity, revocation, approval or
  append-only audit lifecycle; the proposed registry is not implemented.
- Owner decisions and live exporter-authentication evidence remain open.

Phase 4 Step 5 remains **PARTIAL**. Deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**. See the [Batch 12 architecture report](./phase4-batch12-trusted-exporter-architecture-report.md),
[REAL acceptance standard](./real-provenance-acceptance-standard.md), and
[owner decision register](./phase4-batch12-owner-decision-register.md).

## Batch 11 provenance enforcement update (2026-11-27)

Batch 11 implemented fail-closed provenance handling across IPFIX, NetFlow
v9, Syslog, central ingestion, persistence compatibility and desktop
presentation.

- Collector defaults changed to `UNKNOWN`.
- Invalid provenance values fail parsing/configuration.
- Configured `REAL` is rejected for all three UDP collectors.
- Central policy enforces collector/deployment/protocol/provenance
  matching and rejects mismatches before deduplication.
- Central event API and UDP collector routes reject `REAL` until a future
  separately approved physical-exporter authentication mechanism exists.
- Existing V4 provenance fields remain compatible; no migration or history
  rewrite occurred.
- Desktop tests now label legacy REAL as unverified.

Validation: focused collector tests 19/19, full collector suite 91/91,
focused central tests 30/30, full central suite 116 discovered with 109
passed and 7 skipped, and desktop 15 test groups passed. MariaDB/live
exporter/OIDC/mTLS operational evidence remains NOT RUN/BLOCKED.

Phase 4 Step 5 remains **PARTIAL**. Deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

**Status date:** 2026-11-28  
**Current gate:** Phase 4 Steps 2, 3, and 4 remain PARTIAL. The implementations
do not establish real-device compatibility or production readiness.

## Current status

| Phase item | Status | Notes |
|---|---|---|
| Step 1: telemetry architecture assessment | COMPLETE | Design and risk documentation are available. |
| Step 2: IPFIX collector implementation | IMPLEMENTED | Dedicated UDP collector, template/parser foundation, exporter allowlist, normalized event contract, mTLS delivery, bounded-capacity encrypted spool implementation, and migrations V1-V4. Product-level protocol and crash-durability qualification is incomplete. |
| Step 2: final validation | PARTIAL / NOT APPROVED | Controlled UDP-to-mTLS-to-H2 and MariaDB persistence, duplicate delivery, local spool recovery, TLS certificate rejection, MariaDB V1-V4, and MariaDB failure-injection tests passed. Collector source findings and 37-test synthetic-load coverage pass. Boot epoch, exact crash timing, representative exporter/load evidence and OIDC readback remain outside the acceptance evidence. No real exporter or authorized test appliance was found. OIDC provider/client/reader settings are absent; authorized API readback is NOT RUN. Row 1 and five controlled events remain untouched. See the [final validation report and acceptance matrix](./phase4-step2-final-validation-report.md). |
| Step 3: NetFlow v9 architecture/implementation | PARTIAL | Dedicated NetFlow v9 parser, template/sequence caches, UDP listener, config, normalized event contract and central route are implemented. Synthetic tests and packages pass; real exporter and MariaDB/OIDC end-to-end evidence remain blocked. |
| Step 4: Syslog implementation | PARTIAL | Dedicated RFC 5424/UDP parser, bounded allowlisted listener, encrypted spool/retry path, configurable provenance, and dedicated x509-protected central route are implemented. Synthetic parser/listener/controller tests pass. No real device, full central TLS handshake, persisted Syslog event, or production monitoring evidence exists. See the [Syslog architecture](./phase4-step4-syslog-architecture.md) and [validation report/acceptance matrix](./phase4-step4-syslog-validation-report.md). |
| Step 5: unified telemetry hardening and readiness | PARTIAL | Batches 1–3 verified NetFlow v9 header Count reconciliation, spool-admission accounting, server-side protocol-scoped deduplication, exact `NETFLOW_V9_FLOW` validation, central checksum verification, spool cap accounting, and bounded retry/replay metrics. Batch 4 adds typed protocol-aware event readback and Swing investigation details; Batch 5 documented deployment readiness; Batch 6 connected deterministic detections to transactional idempotent alerts; Batch 7 adds cross-process spool coordination and an independent NetFlow v9 package. Batch 11 implemented fail-closed provenance; Batch 12 documents a future exporter authorization design without enabling REAL. Latest Batch 11 collector regression: 91 passed, 0 skipped; central regression: 116 discovered, 109 passed, 7 skipped (6 Docker/Testcontainers, 1 opt-in MariaDB); desktop TestSuite: 15 groups, optional DB test skipped. Cross-filesystem locking, live cross-protocol mTLS/database E2E, authorized OIDC readback, authenticated real exporters, recovery/backup drills, owner-defined fairness, monitoring, policy lifecycle and service operations remain open. No pilot/production readiness claim is made. See the [Batch 12 architecture report](./phase4-batch12-trusted-exporter-architecture-report.md), [Batch 11 report](./phase4-batch11-provenance-trust-boundary-report.md), [Batch 7 report](./phase4-batch7-collector-deployment-hardening-report.md), [Batch 6 report](./phase4-batch6-lifecycle-validation-report.md), [Step 5 validation report](./phase4-step5-cross-protocol-validation-report.md), [final validation report](./phase4-step5-final-validation-report.md), and [deployment readiness report](./phase4-step5-deployment-readiness-report.md). |
| Batch 6: detection-to-alert lifecycle | IMPLEMENTED / SYNTHETICALLY VALIDATED | Confirmed detections now persist one traceable alert before PROCESSED; alert persistence failure rolls back and retries. Incident creation remains manual because no automatic correlation policy exists. See the [Batch 6 lifecycle report](./phase4-batch6-lifecycle-validation-report.md). This does not change Step 5's PARTIAL status. |

## Step 2 validation gate

| Required gate | Result |
|---|---|
| Controlled IPFIX template/data reception | PASS |
| Exporter allowlist and unauthorized-source behavior | PASS |
| Historical telemetry normalization/provenance evidence | HISTORICAL ONLY — earlier REAL labels predate Batch 11 verification; current UDP REAL ingestion is rejected |
| Collector-to-central mTLS delivery and H2 persistence | PASS |
| Duplicate flow replay and central deduplication | PASS |
| Encrypted spool, collector restart, and recovery | PASS |
| H2 V1-V4 migrations | PASS |
| Trusted/missing/expired/untrusted client certificate checks | PASS |
| Collector server certificate validation and no TLS downgrade | PASS |
| Tomcat TLS startup log source and effective store explanation | PASS |
| Authenticated collector denied `EVENT_READ` | PASS (HTTP 403) |
| Backend OIDC JWT resource-server and role mapping | IMPLEMENTED; automated synthetic-token tests PASS; real provider NOT CONFIGURED |
| Desktop Authorization Code + PKCE login/logout | IMPLEMENTED; synthetic regression tests PASS; provider settings NOT CONFIGURED |
| Desktop central-mode routing | NOT CONFIGURED (`LEGACY`, Central API disabled, base URL blank) |
| Desktop UI authorization action | IMPLEMENTED; CENTRAL-only sign-in/cancel/sign-out action, in-memory session, `/api/v1/me` verification, Bearer requests, and fail-closed routing; no real provider login |
| Owner-approved OIDC reader identity | NOT CONFIGURED / NOT CONFIRMED |
| Authorized OIDC API readback | NOT RUN / BLOCKED |
| Live provider-token rejection matrix | NOT RUN (automated synthetic-token checks PASS; collector-only 403 PASS) |
| MariaDB 10.4.32 server version | PASS |
| `cybnexis_local` database/account and V1-V3 history | PASS (read-only checks; grants remain owner-reported) |
| Dedicated-account connection and MariaDB V4 migration/schema | PASS (MariaDB 10.4.32; exact target and V1-V4 history/schema verified) |
| Historical MariaDB IPFIX insertion and processing | PASS (pre-Batch 11 REAL label persisted and processing row reached PROCESSED; it did not prove physical exporter identity and is not current REAL acceptance evidence) |
| MariaDB duplicate delivery | PASS (same logical record replayed; one event and one processing row remained; response body not captured) |
| Read-only retained-row investigation | PASS (row 1 remains the sole orphan; atomicity-run aggregate remained at one orphan) |
| MariaDB generated-key failure artifact | FAIL (specific defect fixed; orphan row ID 1 remains QUEUED without a processing row) |
| Event/processing-row atomicity correction | PASS (H2 and MariaDB injected insert failure, retry, and deduplication) |
| Worker detection-insert failure | PASS (MariaDB transaction active; detection absent after rollback; event and processing state become RETRY_SCHEDULED before recovery) |
| Worker processed-state update failure | PASS (MariaDB detection and first status update roll back; retry updates are transactional and consistent) |
| Runtime transaction-boundary assertions | PASS (MariaDB test observed active transactions for event/processing inserts, detection, processed-state, and retry writes) |
| MariaDB atomicity test counts | PASS (before both runs `2/1/0/1`; final `7/6/5/1` events/processing/detections/orphans) |
| Desktop OIDC/PKCE integration regressions | PASS (12 OIDC cases, 11 central API client cases, 8 backend-mode cases; synthetic-only) |
| Full desktop suite and JAR packaging | PASS (JDK 21 `--release 17`; `TestSuite` and JAR exit code 0; optional repository DB test skipped) |
| Central-service suite and package | PASS (`mvn test` and normal `mvn package`; each 77 tests, 0 failures/errors, 7 skipped; exit code 0) |
| Desktop OIDC security review | PASS; one low-severity redirect-forwarding defect in the injected API HttpClient path was corrected and regression-tested; no confirmed authorization bypass |
| Focused event-processing tests after corrections | PASS (7 tests, 0 failures/errors/skips) |
| Full central suite after MariaDB test addition | PASS (77 tests, 0 failures/errors; 7 skipped: 6 Docker/Testcontainers and 1 opt-in MariaDB test) |
| Central package after MariaDB test addition | PASS (`mvn package`, tests enabled; 77 tests, 0 failures/errors; 7 skipped) |
| MariaDB atomicity integration test | PASS (opt-in test, 1 test, 0 failures/errors/skips; Flyway disabled) |
| Docker/Testcontainers integration tests | NOT RUN (6 skipped because Docker was unavailable; they use MySQL 8.4.4, not the local MariaDB) |
| IPFIX collector tests rerun for final audit | PASS (20 tests, 0 failures/errors/skips; Maven exit 0) |
| Central package rerun for final audit | PASS (77 tests, 0 failures/errors, 7 skipped; Maven exit 0; MariaDB opt-in test skipped) |
| Performance/load validation | NOT RUN |
| Malformed/incomplete Data Set discard behavior | PASS (complete-set validation and no-partial-record release; parser boundary regressions pass) |
| Options-template data-record sequence accounting | PASS (fixed-length options data records advance IPFIX sequence counts; parser regressions pass) |
| Dedup identity across exporter reset/wrap | PARTIAL (export time is added to identity and replay/reset parser tests pass; boot epoch remains unqualified) |
| Total template/sequence-state resource bounds | PASS (exporter/template and sequence limits, TTL and eviction regressions pass) |
| Operator-visible unknown-template, gap, drop, and spool health | PASS (opt-in loopback `/health/ipfix` snapshot and metrics test pass) |
| PRD crash-safe spool and batch-matched ACK contract | PARTIAL (sync/atomic rename, checksum-matched ACK and corrupt quarantine pass unit tests; exact crash timing remains unqualified) |
| Central multi-event batch atomicity | PARTIAL (collector uses one event per request; endpoint accepts up to 100 without durable batch inbox/checksum or whole-batch atomicity) |
| Normalization completeness | PARTIAL (timestamp quality, sampled-counter estimate labeling, and complete time/uptime handling are unqualified) |
| PRD desktop identity release gate | PARTIAL (no provider/MFA integration or OS credential-store evidence; only synthetic PKCE/session tests) |
| Representative real exporter validation | BLOCKED (no physical or virtual exporter available; synthetic fixtures only) |
| Exporter boot epoch and reboot behavior | PARTIAL (IE 160 preserved when exported; synthetic reset/replay tests pass; boot epoch cannot be proven by sequence alone) |
| Spool process-crash boundaries | PARTIAL (simulated `.tmp`/ACK-loss/corruption tests pass; power loss/host fsync untested) |
| Disk-full behavior | PARTIAL (logical spool limit passes; OS disk-full fault not injected) |
| Bounded sustained-load test | PARTIAL (201 datagrams/813 ms repeat; 183 queue drops, 17 deliveries; bounded burst saturation measured, no capacity claim) |
| Progressive paced-load test | PASS (0/5/10 ms pacing: 3/51 and 0/101 drops were measured; 10 ms 100-data-packet run had zero drops) |
| Queue root-cause investigation | PASS (burst filled one exporter/domain shard at high-water 16; central mock was fast; queue limits unchanged) |
| CPU/memory sustained-operation measurement | NOT RUN |
| Operational health monitoring | PARTIAL (loopback endpoint and counters implemented; no scrape/alerts configured) |
| Real OIDC EVENT_READ readback | BLOCKED |
| NetFlow v9 header/template/data parser | PARTIAL (synthetic 5-test parser suite passes; real exporter untested) |
| NetFlow v9 Source ID/template/sequence state | PARTIAL (bounded cache and sequence tracker implemented; real exporter restart/Source ID reuse untested) |
| NetFlow v9 dedicated central route and mTLS identity | PARTIAL (route, checksum/batch and collector identity implemented; route integration tests not yet added) |
| NetFlow v9 real exporter/MariaDB validation | BLOCKED (no authorized exporter or test appliance) |
| NetFlow v9 collector package | PASS (42 tests, 0 failures/errors/skips, package exit 0) |
| Central package after NetFlow route | PASS (77 tests, 0 failures/errors, 7 skipped, package exit 0) |
| Real exporter/vendor compatibility | BLOCKED (no authorized exporter, appliance or export configuration found) |
| Real exporter template/sequence/restart validation | NOT RUN |
| Real Exporter-to-MariaDB end-to-end | NOT RUN / BLOCKED |

The local end-to-end criterion has been demonstrated, but Step 2 is not fully
validated because authorized API readback remains NOT RUN and the owner has
not approved a disposition for the retained orphan. OIDC is not configured:
server and desktop provider variables are absent and no reader identity is
confirmed. Desktop PKCE login integration is complete and synthetic-test
verified, but no real provider authentication has been attempted. The
generated-key and catch-and-commit defects were fixed and later MariaDB
failure-injection testing passed. Row 1 remains the sole orphan. Five
uniquely identified events created by MariaDB atomicity tests and their
processing/detection rows remain retained; counts changed from 2/1/0/1 to
7/6/5/1.

The [final acceptance matrix](./phase4-step2-final-validation-report.md#final-step-2-acceptance-gate-audit-2026-11-23)
also identifies product-level IPFIX blockers from the PRD and architecture.
The collector is evidenced for isolated local integration testing only.
Malformed-set handling, options sequence accounting, global state bounds and
health counters were remediated and retested; exporter boot-epoch identity,
crash timing, representative-exporter fixtures, load and operational recovery
remain unqualified. Do not describe IPFIX as qualified for operational
deployment.

Controlled operational validation used synthetic loopback IPFIX fixtures
only. A 201-datagram burst completed in 813 ms and produced 183 queue drops
and 17 successful deliveries under queue 32/workers 2; this is saturation
evidence, not a throughput target or production sizing claim. IPFIX Maven
tests now run 42 tests, 0 failures/errors/skips. Central Maven package runs
77 tests, 0 failures/errors, 7 skips.

Real-exporter discovery on 2026-11-23 found no authorized exporter or
exporter environment. Real device configuration and real Exporter-to-MariaDB
validation are BLOCKED; no network device or MariaDB state was changed.
Host inventory identified Windows 10, Wi-Fi/WSL/VirtualBox networks and a
stopped Docker Desktop WSL distribution, but no exporter appliance or running
VM.

### Exact Step 2 completion criteria

Do not mark Step 2 complete or begin Step 3 until all of these are evidenced:

1. Owner must provide the HTTPS issuer, JWKS, authorization and token
   endpoints, API audience, public desktop client ID, provider-approved
   loopback redirect registration, and approved reader subject. Assign
   `READ_ONLY_AUDITOR` in the access token's configured role claim (default
   `groups`); an OAuth scope alone does not grant `EVENT_READ`. Do not provide
   a desktop client secret.
2. Keep the implemented CENTRAL-only desktop action connected to Authorization
   Code + PKCE S256, in-memory session, and fail-closed `/api/v1/me` check;
   preserve automated test evidence and do not enable CENTRAL/OIDC by default.
3. Then perform provider-backed login, verify the real event through
   authenticated `GET /api/v1/events`, and verify live 401/403 cases without
   exposing token material. Keep the collector-only 403 check.
4. Obtain an owner-approved disposition for the retained test row; do not
   modify or delete it without an explicitly safe procedure.
5. Retain the already demonstrated valid IPFIX E2E, mTLS certificate
   rejection/server validation, MariaDB V1-V4 and telemetry persistence,
   duplicate delivery, encrypted-spool recovery, desktop regression, and
   Java 17 source-compatibility evidence. Report every unexecuted check as
   NOT RUN.
6. The six Docker/Testcontainers tests remain NOT RUN because Docker was
   unavailable; they target MySQL 8.4.4 and are distinct from the completed
   MariaDB 10.4.32 transaction-failure validation. Run them if that separate
   MySQL compatibility check is required by the deployment owner.
7. For the broader product-level IPFIX qualification claim, satisfy the
   existing [PRD module acceptance criteria](./product/product-requirements.md#7-implementation-acceptance-criteria)
   and [architecture protocol/durability requirements](./product/system-architecture.md):
   test malformed/incomplete boundaries, sequence reset/options-data cases,
   resource limits, crash/restart points, and ACK-to-batch identity; expose
   operator health, document normalization limits, test representative
   exporter fixtures, and satisfy the PRD desktop identity gate. These are
   source-document gates, not newly invented criteria. The current source
   audit identifies failures for malformed-set handling, options-data sequence
   accounting, restart-safe dedup identity, global state bounds, health
   reporting, and crash-safe spool/ACK behavior.
8. Obtain an owner-authorized real exporter or isolated virtual appliance,
   complete representative real-exporter compatibility/restart validation,
   and complete filesystem crash/power-loss and sustained-operation evidence.
   sustained-operation evidence. No production readiness, boot-epoch,
   throughput, memory or availability claim is approved until those gaps are
   closed or explicitly owner-accepted.

The Tomcat log naming `C:\Users\97ars\.keystore` and a null truststore is
explained by its file-path metadata while Spring Boot supplies in-memory
stores; runtime fingerprint and profile-only handshake evidence confirmed
the effective TLS configuration. Keep TLS strict. Do not broaden collector
permissions or commit secrets.

## Step 3: NetFlow v9 (implementation foundation; acceptance PARTIAL)

The NetFlow v9 implementation foundation exists; its acceptance and any
operational qualification remain gated by unresolved Step 2 and exporter
owner requirements. Keep NetFlow v9 parsing separate from IPFIX because
its header, Source ID scope, sequence semantics, template/options semantics,
and refresh/recovery behavior differ.

### Dependencies

- Step 2 validation gate accepted.
- Approved exporter inventory, source CIDRs, and NetFlow v9 Source IDs.
- Approved event identity, retention, and sequence-gap diagnostic policy.
- Local protocol fixtures or a controlled exporter implementation.
- Documented resource limits for templates, fields, records, queues, and
  receive datagrams.

### Initial implementation scope

1. Validate the NetFlow v9 header and identify exporter plus Source ID.
2. Parse Template FlowSets, Options Template FlowSets, and Data FlowSets with
   protocol-specific semantics.
3. Bound and expire templates using exporter/Source ID-scoped caches.
4. Decode an explicitly approved standard field subset and normalize only
   supported flow fields.
5. Track missing templates, sequence gaps, duplicates, restart indicators,
   malformed packets, and queue saturation.
6. Deliver through the existing authenticated internal central ingestion
   path; never connect the collector directly to MariaDB.
7. Test template loss/refresh, restarts, invalid packets, exporter isolation,
   deduplication, and persistence before any operational claim.

Do not reinterpret NetFlow v9 templates as IPFIX templates or claim exact
lost-record counts when the protocol cannot establish them.

## Step 4: Syslog (implementation foundation; acceptance PARTIAL)

The initial UDP RFC 5424 implementation and synthetic validation are complete.
Do not treat this as protocol-owner approval or real-device qualification.
TCP framing, RFC 3164 compatibility, and Syslog transport TLS remain deferred.
Before real operation, approve source CIDRs, retention/message-size policy,
deployment identity, provenance, network exposure and monitoring.
The exact Step 4 matrix and limitations are in the
[Syslog validation report](./phase4-step4-syslog-validation-report.md).

## Cross-protocol requirements

All protocol adapters must preserve:

- explicit `REAL`, `SIMULATION`, or `UNKNOWN` provenance;
- authenticated collector identity and deployment isolation;
- exporter identity, protocol, protocol-specific domain/source identity, and
  event/ingestion timestamps;
- bounded receive buffers, queues, caches, and durable spool capacity;
- durable acknowledgments, deduplication, retry visibility, and graceful
  shutdown;
- health, packet-loss/sequence diagnostics, and auditability.

Source IP allowlisting is a network filter, not cryptographic exporter
authentication. Keep collectors passive. Do not add packet capture, active
discovery, packet injection, automatic blocking, or other disruptive
response behavior.

## Open Step 2 acceptance and owner decisions

1. MariaDB V1-V4 and V4 schema validation are complete against only the
   approved `cybnexis_local` MariaDB 10.4.32 schema. Controlled telemetry
   insertion, deduplication, transaction failures, retries, and processing
   are validated on MariaDB; authorized API retrieval remains NOT RUN.
2. Read back the persisted flow through `GET /api/v1/events` with a real
   owner-approved OIDC identity carrying `READ_ONLY_AUDITOR` in the configured
   role claim. The ingestion-only collector's 403 is not successful readback.
3. Obtain an owner-approved disposition for retained row 1. Do not modify or
   delete the row without an explicitly safe, authorized procedure.
4. Record results and obtain owner approval to proceed. Preserve the five
   controlled MariaDB test events; no cleanup was authorized.

Performance results remain unmeasured. No throughput, high-availability, or
production-scalability claim is made.

## Batch 5 deployment-readiness audit

Batch 5 is complete as an **audit/documentation deliverable only**. No source,
schema, retained record, credential, security policy, or deployment
configuration was changed. The assessment is **NOT QUALIFIED FOR PILOT
DEPLOYMENT**. It records historical controlled local IPFIX/mTLS/MariaDB
evidence separately from synthetic cross-protocol tests and identifies
owner-dependent deployment prerequisites.

Step 5 remains **PARTIAL**. The next work is owner-led environment
provisioning, route-by-route live integration, OIDC authorized readback,
restart/outage/storage recovery, monitoring and backup/restore qualification,
and documented acceptance of remaining risks. The four Batch 5 deliverables
are the [deployment readiness report](./phase4-step5-deployment-readiness-report.md),
[end-to-end validation matrix](./phase4-step5-end-to-end-validation-matrix.md),
[open risks register](./phase4-step5-open-risks-and-blockers.md), and
[environment prerequisites checklist](./phase4-step5-environment-prerequisites-checklist.md).

## Batch 7 status (2026-11-27)

Step 5 remains **PARTIAL / NOT QUALIFIED FOR PILOT DEPLOYMENT**. The shared
spool lock model and NetFlow v9 standalone package are implemented and
synthetically tested; validation is limited to Windows 10/JDK 21.0.12 on
local NTFS and a loopback mock-central package smoke test. Next work remains
owner-led qualification on the actual OS/filesystem, real exporter and
route-to-database tests, mTLS/OIDC setup, operational recovery, monitoring,
backup, and service lifecycle.

See the [Batch 7 collector deployment hardening report](./phase4-batch7-collector-deployment-hardening-report.md).

## Batch 8 status (2026-11-27)

Real-infrastructure qualification is BLOCKED. Batch 8 found no authorized
exporter/network, deployed central/MariaDB environment, test PKI/collector
identity, or OIDC reader. No live protocol, mTLS, database, OIDC, detection,
recovery, or desktop-central scenario was attempted.

Locally, desktop Java 17 source/target compilation and all 15 custom
TestSuite groups passed on JDK 21.0.12; the optional repository DB test was
skipped. This does not replace real-infrastructure evidence.

Phase 4 Step 5 remains **PARTIAL / NOT QUALIFIED FOR PILOT DEPLOYMENT**.
Batch 9 completed environment assessment and virtual lab preparation
documentation only. It found groundwork but no qualified lab: virtualization
capability signals conflict, the host is resource-constrained, MariaDB is
stopped and unapproved, Docker is unavailable, and the provenance decision is
open. No exporter was installed, VM created, service/database started,
configuration changed, or live test run.

The next gate is owner approval and provisioning against G0–G6 in the
[R17 blocker plan](./phase4-batch9-r17-blocker-resolution-plan.md). The
[Batch 9 assessment](./phase4-batch9-infrastructure-lab-assessment.md),
[prerequisites matrix](./phase4-batch9-infrastructure-prerequisites-matrix.md),
[recommended architecture](./phase4-batch9-recommended-lab-architecture.md),
[network/port matrix](./phase4-batch9-network-topology-port-matrix.md),
[exporter compatibility matrix](./phase4-batch9-exporter-compatibility-matrix.md),
[certificate/OIDC guide](./phase4-batch9-certificate-oidc-preparation-guide.md),
[virtual test plan](./phase4-batch9-virtual-lab-test-execution-plan.md), and
[capacity assessment](./phase4-batch9-resource-capacity-assessment.md) describe
the proposed gated virtual-lab path. It would validate software-generated
virtual telemetry only, not physical-device compatibility.

**Phase 4 Step 5 remains PARTIAL. Deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.** See the [Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md)
for the original live-infrastructure gate and Batch 9 for its preparation plan.

## Batch 10 feasibility and provenance decision (2026-11-27)

The current Windows development host is classified **CURRENTLY UNSAFE** for
the complete concurrent integration lab: Batch 9 measured 8,055 MiB RAM and
about 0.4 GiB free; a Batch 10 read-only snapshot measured about 0.54 GiB
free. It has 2 CPU cores/4 logical processors and at most 31.2 GiB observed
free on one volume. VirtualBox reports hardware virtualization/nested paging
support, while Windows CIM reports firmware virtualization/SLAT flags false;
Windows reports a hypervisor present, but optional-feature state requires
elevation and no guest boot was tested. Guest capability remains UNVERIFIED.

The preferred path is an already authorized, adequately resourced isolated
VM/host; otherwise a dedicated lab machine or deferral until a suitable host
is upgraded/replaced. No cloud service is approved by default. Batch 10 also
proposes `REAL` only for verified physical operational sources,
`SIMULATION` for virtual/generated/replayed/fixture/manual test events and
`UNKNOWN` for unverified sources. Central currently verifies a matching
authenticated collector identity for `REAL`, not physical origin; IPFIX and
NetFlow v9 hardcode `REAL`. A separate approved implementation change is
required before virtual flow ingestion.

See the [Batch 10 feasibility/provenance report](./phase4-batch10-infrastructure-feasibility-provenance-report.md),
[provenance policy proposal](./phase4-batch10-telemetry-provenance-policy-proposal.md),
and [decision register](./phase4-batch10-decision-register.md), plus the
updated [prerequisites matrix](./phase4-batch9-infrastructure-prerequisites-matrix.md),
[R17 plan](./phase4-batch9-r17-blocker-resolution-plan.md),
[architecture](./phase4-batch9-recommended-lab-architecture.md), and
[capacity assessment](./phase4-batch9-resource-capacity-assessment.md).

No system or application configuration, database, network, firmware,
certificate, or identity-provider setting was changed. No service/VM was
started and no test data was ingested. **Step 5 remains PARTIAL and deployment
remains NOT QUALIFIED FOR PILOT DEPLOYMENT.**
