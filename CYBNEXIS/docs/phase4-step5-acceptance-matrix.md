# Phase 4 Step 5 Cross-Protocol Acceptance Matrix

## Batch 21 final security verification (2026-11-28)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Batch 20 CSV fix | SOURCE VERIFIED | Full-string negative numeric pattern closes mixed-negative formula/text; all reviewed CSV export entry points use `csv()`. Full-width/Unicode/control behavior remains runtime-dependent. |
| Batch 20 compare-and-set migration | SOURCE REMEDIATED / RUNTIME OPEN | Self-service replacement, automatic PBKDF2 rehash and administrator reset now compare previous hash/salt. Database race, transaction and reset semantics remain untested. |
| Static fixture review | EXPANDED / NOT EXECUTED | Mixed negative, negative exponent, ASCII and full-width prefixes, whitespace and CR/LF/tab/BOM cases are represented. Public incident/audit paths and spreadsheet parsing remain incomplete. |
| Repository-wide alternate paths | SOURCE REVIEWED | No alternate legacy CSV/credential fallback was found. No ID-only credential replacement call remains in the inspected production call sites. |
| Runtime validation | NOT VERIFIED | No tests, fixture, application, database, spreadsheet or infrastructure behavior was executed. |
| REAL provenance | UNCHANGED | REAL remains disabled/rejected. |

The strict negative matcher and self-service compare-and-set are source-level
hardening, not runtime PASS evidence. P21-001 and P21-002 require database
concurrency verification. P21-003/P21-004 require spreadsheet, Unicode and
fixture execution.

See [Batch 21 final verification](./phase4-batch21-final-security-verification-report.md),
[CSV source review](./phase4-batch21-csv-formula-handling-source-review.md),
[password concurrency review](./phase4-batch21-password-migration-concurrency-review.md),
[fixture coverage](./phase4-batch21-static-fixture-coverage-review.md), and
[runtime register](./phase4-batch21-remaining-runtime-verification-register.md).
Phase 4 Step 5 remains **PARTIAL**; deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 20 post-remediation security audit (2026-11-28)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Administrator authentication | REMEDIATED / SOURCE VERIFIED | No hard-coded credential or alternate legacy login path found. Initial provisioning requires a unique PBKDF2 password. Runtime login/role tests remain NOT RUN. |
| Password migration | REMEDIATED IN SOURCE / REMAINING RUNTIME GAPS | Normal verification rejects legacy hashes; legacy verification is migration-only. Password replacement now uses previous hash/salt compare-and-set. Last-login/audit transaction semantics remain NOT VERIFIED. |
| CSV formula neutralization | REMEDIATED IN SOURCE / REMAINING RUNTIME GAPS | Shared export boundary uses strict full-cell negative numeric matching. Spreadsheet runtime remains NOT VERIFIED. |
| Repository-wide related findings | SOURCE REVIEWED | No hard-coded credential, password logger, alternate CSV app export or authentication bypass found. |
| Runtime validation | NOT VERIFIED | No tests/application/database/spreadsheet behavior or infrastructure were exercised. |
| REAL provenance | UNCHANGED | REAL remains disabled/rejected. |

See [Batch 20 post-remediation audit](./phase4-batch20-post-remediation-security-audit.md),
[authentication verification](./phase4-batch20-administrator-authentication-verification-report.md),
[password migration review](./phase4-batch20-password-migration-source-review.md),
[CSV verification](./phase4-batch20-csv-export-security-verification-report.md), and
[repository-wide findings](./phase4-batch20-repository-wide-related-findings-report.md).
Phase 4 Step 5 remains **PARTIAL**; deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 19 security findings remediation (2026-11-28)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Legacy hard-coded credential removal | REMEDIATED IN SOURCE | `DEFAULT_ADMIN_PASSWORD` and its credential comparison were removed. Legacy hashes now require forced unique-password migration. Runtime login tests NOT RUN. |
| Password verification hardening | REMEDIATED IN SOURCE | Normal verification is PBKDF2-only. Legacy SHA-256 is migration-only and not a normal fallback. Runtime migration tests NOT RUN. |
| CSV formula injection | REMEDIATED IN SOURCE | Alert, incident and audit text exports use UTF-8 and formula neutralization. Runtime spreadsheet verification NOT RUN. |
| Existing workflow preservation | STATICALLY REVIEWED | Initial admin provisioning and modern PBKDF2 login call paths remain source-visible. Runtime compatibility NOT VERIFIED. |
| Tests/application execution | NOT EXECUTED | No unit, integration, system or database test; no application process or service was started. |
| REAL provenance | UNCHANGED | REAL remains disabled/rejected. |

See [Batch 19 remediation report](./phase4-batch19-security-remediation-report.md),
[authentication report](./phase4-batch19-authentication-hardening-report.md),
[password migration design](./phase4-batch19-password-hash-migration-design.md),
[CSV security report](./phase4-batch19-csv-export-security-report.md), and
[security regression checklist](./phase4-batch19-security-regression-checklist.md).
Phase 4 Step 5 remains **PARTIAL**; deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 18 comprehensive static audit (2026-11-28)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Repository architecture | INSPECTED | Desktop, central, IPFIX, NetFlow v9, Syslog and shared dependency boundaries reviewed statically. |
| Feature completeness | CLASSIFIED | Source matrix covers implemented, partial, placeholder, not implemented and non-verifiable features. |
| Security source audit | FINDINGS REGISTERED | Legacy admin credential, password hashing, CSV formula injection, deployment scoping, certificate identity and exporter trust gaps identified. |
| API/data model | INSPECTED | Central routes, validation, migrations and duplicate/tenant scoping were reviewed. Alerts/incidents lack deployment_id. |
| Reliability/data integrity | INSPECTED | Queue/spool/transaction/recovery patterns reviewed; runtime behavior remains NOT VERIFIED. |
| Desktop UI workflow | INSPECTED | Navigation, CENTRAL/LEGACY routing, OIDC, loading/error and permission workflows reviewed; runtime UI not executed. |
| Configuration/deployment | INSPECTED | Production/test profiles, launcher/package/config settings reviewed; live deployment not executed. |
| Code quality | INSPECTED | Responsibility, duplication, TODO and resource patterns reviewed. |
| Remediation roadmap | DOCUMENTED | P0-P4 priorities cover security, identity, reliability, maintainability and evidence gates. |

**Overall:** Phase 4 Step 5 remains **PARTIAL**. Deployment remains
**NOT QUALIFIED FOR PILOT DEPLOYMENT**. Batch 18 made no source or
infrastructure changes and marks runtime findings NOT VERIFIED.

See [Batch 18 static audit](./phase4-batch18-comprehensive-static-audit-report.md),
[security register](./phase4-batch18-security-findings-register.md), and
[remediation roadmap](./phase4-batch18-prioritized-remediation-roadmap.md).

## Batch 16 infrastructure readiness gate (2026-11-28)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Current host resource readiness | BLOCKED | 7.87 GiB RAM, under 0.5 GiB available, 2 physical/4 logical cores, maximum 31.21 GiB free on one volume; proposed gates are 16 GiB RAM, 4 GiB available, 4 logical CPUs and 40 GiB dedicated free. |
| VM/host isolation | UNVERIFIED | VirtualBox installed and host-only adapter exists; service stopped, Windows virtualization flags conflict, no guest attached or run. |
| Docker/Testcontainers | AVAILABLE WITH LIMITATIONS | Docker Linux engine responds; Testcontainers dependency cached, but no local MySQL/MariaDB image. No image pulled or container created. |
| Approved MariaDB | BLOCKED | MariaDB 13.0.2 binaries only, no service or 3306 listener; project compatibility/support unverified. |
| Existing service conflicts | REVIEW REQUIRED | PostgreSQL 18 and Docker publications occupy 5432/5434; not used or modified. Proposed lab ports otherwise had no listeners at check time. |
| Test PKI, OIDC, exporter, approvals | OPEN | No lab identities, nonproduction issuer, approved generator, owner approvals or test window. |
| Qualification plan | PREPARED / NOT EXECUTED | Isolated architecture and all 12 scenarios documented; environment remains BLOCKED. |

**Decision: BLOCKED.** Defer until an authorized host, network, MariaDB,
test-only PKI/OIDC, source tools and named owner approvals satisfy the
[Batch 16 decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md).
See the [reassessment report](./phase4-batch16-infrastructure-reassessment-report.md)
and [test plan](./phase4-batch16-end-to-end-qualification-test-plan.md).
Phase 4 Step 5 remains **PARTIAL**; deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 15 full regression and packaging verification (2026-11-28)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Central service regression | PASS WITH EXCLUSIONS | 118 tests: 117 passed, 1 opt-in MariaDB test skipped; six MySQL/Testcontainers tests were excluded to avoid pulling an unavailable image. |
| Collector regression | PASS | 94 tests passed; 0 failures, errors, or skips. |
| IPFIX, NetFlow v9, and Syslog packages | PASS (BUILD) | All three executable JAR variants built offline. |
| Packaged and launcher HTTPS enforcement | PASS (LOCAL SMOKE) | Windows and Git Bash launcher guards reject missing mTLS settings and HTTP; packaged NetFlow rejects HTTP downgrade. |
| Desktop compile and TestSuite | PASS (LOCAL) | 142 Java files compiled with `--release 17`; all 15 configured groups passed. Optional database test disabled. |
| TLS and collector authorization regressions | PASS (AUTOMATED) | Central production startup, trust/identity/allowlist, and collector HTTPS/mTLS tests passed. No live certificate handshake. |
| REAL provenance controls | PASS (AUTOMATED) | Each UDP collector and central ingestion continue to reject REAL; UNKNOWN and SIMULATION remain supported. |
| Live database, exporter, mTLS, OIDC and integrated deployment | NOT RUN | No approved live infrastructure or credentials; MySQL Testcontainers and opt-in MariaDB tests remain unverified. |

Batch 15 is automated local regression/package evidence only. See the
[Batch 15 readiness matrix](./phase4-batch15-deployment-readiness-matrix.md)
and [full regression report](./phase4-batch15-full-regression-report.md).
Phase 4 Step 5 remains **PARTIAL**; deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 14 production transport security hardening

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Production central service defaults to secure profile | IMPLEMENTED / FOCUSED TEST PASS | `application.yml` defaults to `prod`; explicit `dev`/`test` profiles remain non-TLS. |
| Central HTTPS and mandatory mTLS | IMPLEMENTED / FOCUSED TEST PASS / NOT LIVE-VALIDATED | `application-prod.yml` enables HTTPS and `client-auth: need`; startup validation rejects disabled TLS, optional authentication, and missing/invalid key or trust material. No live server handshake was run. |
| Collector-to-central HTTPS and client identity | IMPLEMENTED / FOCUSED TEST PASS | IPFIX, NetFlow v9, and Syslog share the HTTPS-only mTLS delivery client. It validates certificate chain dates and server hostname; HTTP and HTTP downgrade redirects are rejected. |
| Central collector authorization | FOCUSED TEST PASS | Each route checks the client certificate CN against the protocol allowlist and collector header, validates deployment context, and rejects mismatched event protocol identity. |
| Certificate lifecycle/revocation | PARTIAL | Rotation/restart procedures are documented. Runtime CRL/OCSP, certificate fingerprint/SAN identity binding, and instant revocation are not implemented. |
| REAL provenance | BLOCKED / REMAINS DISABLED | Collector-to-central mTLS does not authenticate UDP exporters. Existing collector and central REAL rejection is unchanged. |
| Automated focused security regression | PASS | Complete central and collector source/test trees compiled; 28 focused security tests passed through the cached JUnit Platform launcher. |
| Full regression and packaging | NOT RUN | Maven and Maven Wrapper are unavailable. Package smoke scripts were not executed. |
| Live production mTLS qualification | NOT RUN | No production certificates or live infrastructure were used. |

Batch 14 does not qualify deployment. Phase 4 Step 5 remains **PARTIAL** and
deployment remains **NOT QUALIFIED FOR PILOT DEPLOYMENT**. See the [Batch 14
transport report](./phase4-batch14-production-transport-security-report.md),
[regression evidence](./phase4-batch14-security-regression-evidence.md), and
[deployment configuration matrix](./phase4-batch14-deployment-configuration-matrix.md).

## Batch 13 secure exporter transport feasibility

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Current IPFIX/NetFlow v9/Syslog exporter-facing transports audited | PASS (source review) | All three CYBNEXIS listeners use UDP datagrams. Peer address and protocol identifiers are not cryptographic exporter authentication. No transport implementation changed. |
| Collector-to-central identity distinguished from exporter identity | PASS (source/config review) | Collector client code supports client key/trust stores; mTLS test profile sets `client-auth: need`. Production profile defaults TLS disabled and client-auth none; active production mTLS is not evidenced. Collector identity does not establish upstream sender identity. |
| IPFIX secure transport feasibility | FEASIBLE BY STANDARD / NOT IMPLEMENTED | RFC 7011 defines TLS/TCP and DTLS/UDP with mutual authentication. Current listener is UDP only; exporter/device compatibility, current-version support and central evidence binding are unverified. |
| NetFlow v9 secure transport feasibility | CONDITIONAL / NOT IMPLEMENTED | RFC 3954 defines no native confidentiality, integrity or authentication. IPsec or an authenticated tunnel can secure the path, but a shared gateway does not prove the physical exporter. No tunnel is configured or tested. |
| Syslog secure transport feasibility | FEASIBLE BY STANDARD / NOT IMPLEMENTED | RFC 5425 TLS/TCP, RFC 6012 DTLS/UDP and RFC 5848 signed messages provide candidate mechanisms. Current parser/listener does not implement them; no sender support was tested. |
| Central-verifiable authenticated exporter evidence | NOT IMPLEMENTED | Proposed architecture requires proof bound to event/session and a central policy check. A collector JSON assertion or collector mTLS identity alone is insufficient. |
| Migration compatibility | DESIGNED ONLY | Existing UDP remains for SIMULATION/UNKNOWN; no silent switching; historic REAL unchanged; no migration or code changes were made. |
| REAL provenance authorization | BLOCKED | No approved secure exporter transport, device-to-physical inventory binding, central evidence verification, owner decisions or live negative tests. REAL remains rejected. |

Batch 13 is a standards and architecture assessment only. It does not qualify
any exporter, enable REAL, or change Phase 4 Step 5. See the [Batch 13
feasibility report](./phase4-batch13-secure-transport-feasibility-report.md),
[protocol comparison](./phase4-batch13-protocol-authentication-comparison.md),
[migration plan](./phase4-batch13-secure-transport-migration-plan.md), and
[owner decision register](./phase4-batch13-owner-decision-register.md).

## Batch 11 provenance gate (2026-11-27)

| Provenance requirement | Result | Evidence / limitation |
|---|---|---|
| Consistent IPFIX/NetFlow v9/Syslog values | PASS (source configuration) | All three use `REAL`, `SIMULATION`, `UNKNOWN`; defaults are `UNKNOWN`; invalid values fail. |
| UDP collector cannot configure REAL | PASS | Each collector rejects `REAL`; 91 collector tests pass. |
| Central cannot elevate collector provenance | PASS | Central policy requires identity/deployment/protocol match and rejects payload elevation before dedup/persistence. |
| Central rejects REAL from UDP collectors | PASS | Central policy and route tests reject REAL even with matching source fields. |
| Historical retained provenance unchanged | PASS | No schema migration or retained-row update was performed. |
| Desktop distinguishes provenance | PASS (synthetic) | REAL is shown as legacy/unverified; SIMULATION and UNKNOWN are distinct. |
| Live exporter/physical provenance | BLOCKED | No authenticated exporter-origin mechanism or approved real source exists. |

The Batch 11 implementation passes source/config and synthetic central
tests. It does not change Step 5 status or the pilot qualification decision.

## Batch 12 authorization architecture (2026-11-28)

| Future authorization requirement | Result | Evidence / limitation |
|---|---|---|
| Current Batch 11 central/collector REAL rejection remains active | PASS (source audit) | Collector configs reject REAL; central event and collector ingestion reject it; policy validation forbids REAL policies. Batch 12 made no code/config changes. |
| Central exporter registry with expiry, revocation and approval history | NOT IMPLEMENTED | Current YAML policies have no lifecycle or administrative audit workflow; proposed registry is documented only. |
| Authenticated exporter-to-collector identity | NOT AVAILABLE | Current IPFIX, NetFlow v9 and Syslog collector paths use UDP; source address and protocol identity fields are observed/asserted, not authenticated. |
| Protocol identity mapping and REAL acceptance criteria | DESIGNED / NOT APPROVED | Batch 12 report, identity matrix and acceptance standard define a future gate. Owner decisions remain open. |
| Threat mitigations and exporter lifecycle | DESIGNED / NOT IMPLEMENTED | Threat model and onboarding/revocation procedure are proposals; no registry, certificates or source was provisioned. |
| Historical provenance and desktop legacy presentation | PRESERVED | No historical rows changed; existing REAL remains explicitly unverified in desktop display. |
| REAL operational telemetry acceptance | BLOCKED | No approved source authentication, owner approval, registry enforcement or live positive/negative evidence. |

Batch 12 is an architecture and decision-preparation milestone only. Phase 4
Step 5 remains PARTIAL and deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.

**Overall: PARTIAL.** Batch 5 completed a documentation-only deployment
readiness audit. Synthetic and historical controlled local evidence does not
satisfy real-exporter, cross-protocol live mTLS/database, OIDC readback,
production monitoring, recovery, or owner-approved source fairness gates.
See the [deployment readiness report](./phase4-step5-deployment-readiness-report.md),
[end-to-end validation matrix](./phase4-step5-end-to-end-validation-matrix.md),
[open risks register](./phase4-step5-open-risks-and-blockers.md), and
[environment prerequisites checklist](./phase4-step5-environment-prerequisites-checklist.md).
Batch 9 is assessment and preparation only; it does not change any live
integration status below.

| Requirement | Result | Evidence / limitation |
|---|---|---|
| IPFIX, NetFlow v9, and Syslog parsers remain separate | PASS | Separate protocol packages, listeners, template/sequence state, and dedicated routes remain in place. |
| Protocol identity survives normalization and route validation | PASS | `IPFIX_FLOW`, exact `NETFLOW_V9_FLOW`, and `SYSLOG_RFC5424` are preserved; protocol-specific routes reject mismatched identities. |
| Exporter/source and domain identity are persisted | PASS | Flow source IP plus domain/source ID and Syslog source/hostname metadata are sent and persisted. |
| Protocol-specific fields survive central read-model mapping | PASS | Batch 4 adds typed optional IPFIX, NetFlow v9, and Syslog contexts built from stored event columns and allowlisted stored metadata. Exact source kind/event type matching prevents mismatched context; absent/unavailable fields remain null. No migration was needed. |
| Protocol context metadata avoids arbitrary client-supplied values | PASS | Context is constructed server-side from persisted columns; protocol metadata is allowlisted, with best-effort redaction of sensitive keys/values in returned metadata and Syslog free text. Input/output interfaces or raw datagrams/templates are not fabricated. |
| Detection and rule metadata preserves authorization | PASS | Batch 4 returns stored detection summaries only when the caller also has `DETECTION_READ`; repository queries are deployment-scoped. Event-read authorization and isolation remain unchanged. |
| Desktop event investigation details | PASS | Compact table remains; row selection opens common fields and protocol-specific groups in a scrollable, wrapped details pane. Long Syslog text/structured data and provenance are covered by desktop tests. |
| Legacy event responses and optional fields | PASS | Desktop DTO accepts responses without `protocolContext` or detection details; mismatch/unknown context is ignored and provenance remains REAL/SIMULATION/UNKNOWN. |
| REAL/SIMULATION/UNKNOWN provenance policy | PARTIAL / REAL DISABLED | Batch 11 defaults collectors to UNKNOWN, supports SIMULATION, and rejects REAL at collectors and central ingestion. Batch 12 documents future exporter authorization only. No live exporter-origin authentication exists. |
| Current generated adapter deduplication keys are cross-protocol distinct | PASS | IPFIX, NetFlow v9 and Syslog generated formats differ. No collision was observed in tests. |
| Server enforces cross-protocol deduplication namespace | PASS | Batch 2 includes trusted ingress protocol, deployment, source kind, event type, and identity in the server-generated key; same caller key in different route/API namespaces cannot collide. Legacy replay is constrained by existing source kind/event type and collector-ID presence; legacy rows cannot prove historical route identity without schema change. |
| Sequence tracking is protocol-specific | PASS | IPFIX and NetFlow v9 have separate keying/trackers; Syslog does not invent sequence semantics. |
| Template state is protocol/exporter scoped and bounded | PASS | Separate bounded caches; NetFlow v9 key is source IP + Source ID; IPFIX key is source IP + Observation Domain. |
| NetFlow v9 template additions/replacements are atomic per datagram | PASS | Staged definitions commit only after full validation; malformed-late-FlowSet regression passes. |
| NetFlow v9 template withdrawal behavior | PARTIAL | RFC 3954 does not define an explicit withdrawal record; zero-field definitions are rejected rather than inferred. Expiration and replacement are supported; device-specific withdrawal conventions need owner-approved fixtures. |
| Shared encrypted spool and centrally verified batch checksum | PARTIAL | All three central routes recompute SHA-256 over the canonical `events` array; Batch 7 passes independent-JVM shared-spool tests on local NTFS. Cross-OS/network-filesystem and live cross-process mTLS interoperability remain NOT RUN. |
| NetFlow v9 startup spool replay and retry | PASS | Corrected missing retry path; loopback server returns 503, then 200; pending encrypted record is acknowledged and backlog reaches zero. |
| Malformed datagrams do not emit partial normalized records | PASS | IPFIX and NetFlow v9 stage records/templates until whole datagram validation; Syslog parser produces a complete message or rejects. Central event + processing-row insert is transactional per event. Whole multi-event batch atomicity is not promised. |
| NetFlow v9 header Count agrees with parsed records | PASS | Parser reconciles RFC 3954 Template Records, Options Template Records and Data Records before committing staged templates. It separately exposes Data Record count; Count is not treated as FlowSet count. Tests cover correct/low/high counts, template-only, options, data, multiple FlowSets and malformed input. Options Data Records remain unsupported and are rejected when their template is unavailable. |
| Oversized UDP datagram detection across protocols | PARTIAL | IPFIX and Syslog already receive one extra byte; NetFlow v9 now does too and has a loopback rejection test. Full cross-protocol randomized boundary campaign NOT RUN. |
| Queue saturation is observable and bounded | PARTIAL | IPFIX and Syslog synthetic saturation evidence; NetFlow v9 has bounded sharded queues and high-water metric, but a dedicated NetFlow saturation test was NOT RUN. |
| Per-source fairness and rate limiting | BLOCKED | No limiter/scheduler exists. Owner must approve rate, burst, per-source quota, state bounds, expiry, and overflow policy. |
| Spool admission failures are explicitly counted as lost/rejected telemetry | PASS | Fixed-cardinality counters distinguish capacity, encryption, temporary-write, disk-I/O, and other-persistence failures. `persistedPackets` increments only after admission; failed admission prevents the affected input being counted accepted and increments rejected accounting. Flow accepted/rejected counters are datagram-level; spool category counters are per failed record. No per-source metric state was added. |
| Encrypted spool disk capacity includes all retained storage | PASS (local NTFS, synthetic multi-JVM) | Batch 7 serializes admissions/accounting across JVMs; `.enc`, `.tmp`, `.corrupt`, AES-GCM overhead and in-progress records are counted. Coordination/policy metadata is excluded. Other OS/filesystem and power-loss behavior remain unqualified. |
| Retry and replay metrics distinguish attempt and failure outcomes | PASS | Bounded counters/gauges include direct delivery/retry attempts, retryable/permanent failures, replay success/failure, pending records and spool storage bytes across the shared metric implementation used by all three listeners. |
| Retry attempts/failures are consistently observable | PASS | Batch 3 adds bounded shared counters for delivery/retry attempts, retryable/permanent failures, replay success/failure and pending retry records. The existing broad delivery-failure counter remains compatible. |
| Configured spool byte cap accounts for retained encrypted storage | PASS (local NTFS, separate JVMs) | Batch 7 capacity-boundary test races two child JVMs and verifies the cap is not exceeded; other filesystem/platform semantics remain open. |
| NetFlow v9 route accepts only exact supported event type | PASS | Batch 2 accepts exact `NETWORK_FLOW` / `NETFLOW_V9_FLOW` identity and rejects other prefixed types, IPFIX/Syslog types, and missing/malformed types before ingestion. |
| Aggregate counters distinguish throttle from queue drops | PARTIAL | Shared `rateLimitedPackets` and `queueSaturation` fields are separate, but the limiter is absent and throttled count is never incremented. |
| Collector health endpoints are loopback-only and counter-only | PARTIAL | Optional endpoints bind to 127.0.0.1 and expose counters without authentication; central delivery readiness is `NOT_PROBED`. Central readiness only checks database availability and reports ready when no datasource is configured. |
| Liveness vs central delivery readiness | PARTIAL | Health payload separates `processRunning`; central readiness is explicitly `NOT_PROBED`. An owner-defined active readiness probe/threshold is absent. |
| No collector direct database access | PASS | Collectors call only dedicated central HTTP routes; no DB client is present in collector code. |
| Central event/processing row consistency | PASS | `EventRepository.insert()` is transactional for event + processing row; bounded dispatcher recovers durable queued/retry work. Existing tests verify general H2 behavior, not all three live routes. |
| Central event persistence and processing for each collector route | NOT RUN | Existing central H2 event-processing tests are not a full three-protocol collector-to-route persistence run. |
| Cross-protocol duplicate delivery and no duplicate persisted records | NOT RUN | Protocol listener mock ACK/replay tests exist; cross-route persisted dedup comparison was not executed. |
| Live mTLS, MariaDB persistence, and processing state for all three routes | BLOCKED | No live cross-protocol TLS/MariaDB run in this task. Do not modify retained rows or database accounts. |
| OIDC-authorized event readback | BLOCKED | Provider, client, and approved reader configuration remain unavailable; no readback attempted. |
| Real exporter/device compatibility | BLOCKED | No authorized real exporter or test appliance available; synthetic traffic is not real-exporter evidence. |
| CPU/memory, sustained operation, production monitoring | NOT RUN | No cross-protocol resource benchmark or monitoring deployment was run. |
| Schema migration/accounts/grants/password changes | PASS | None performed. |

## Batch 5 deployment-readiness acceptance (2026-11-27)

Batch 5 changed documentation only. No application source, schema, retained
data, credential, security policy or deployment configuration was changed.
The deployment-readiness classification is **NOT QUALIFIED FOR PILOT
DEPLOYMENT**; current evidence supports isolated engineering validation only.

| Deployment gate | Status | Evidence / next required proof |
|---|---|---|
| IPFIX exporter to central database | PARTIAL | Historical controlled local IPFIX/mTLS/H2/MariaDB evidence exists; representative real exporter and authorized readback remain unqualified. |
| NetFlow v9 exporter to central database | NOT RUN | Synthetic tests only; complete dedicated route-to-database E2E required. |
| Syslog source to central database | NOT RUN | Synthetic RFC 5424/UDP tests only; complete dedicated route-to-database E2E required. |
| Collector restart and encrypted spool recovery | PARTIAL | Local synthetic restart/replay evidence exists; shared process/storage and host power-loss cases remain open. |
| Central restart and durable queued-work recovery | PARTIAL | Durable DB recovery logic is tested, but central process restart at the queue/lease boundary is not demonstrated. |
| Database outage and recovery | PARTIAL | Transaction rollback/failure injection exists; service/database outage-and-restore E2E is not demonstrated. |
| Invalid/untrusted collector certificate rejection | PARTIAL | Historical local IPFIX TLS negative checks passed; all protocol routes in the target deployment remain untested. |
| Unauthorized event-read rejection | PARTIAL | Synthetic authorization and collector-only denial tests pass; live provider-issued roles and cross-deployment test remain open. |
| Authorized OIDC event readback | NOT RUN | No provider/client/approved reader identity configured. |
| REAL/SIMULATION/UNKNOWN provenance E2E | PARTIAL | Synthetic tests cover policy/readback; no live three-protocol evidence. |
| Duplicate event replay and cross-protocol isolation | PARTIAL | Regression tests and historical IPFIX duplicate delivery exist; cross-route persisted DB replay is not run. |
| Desktop event investigation with protocol context | PARTIAL | DTO/UI tests pass; provider-backed central event investigation is not run. |
| Production installation, monitoring, backup/restore and retention | NOT RUN | No organization environment or operational controls were qualified. |

**Required before completion:** satisfy every procedure in the
[end-to-end matrix](./phase4-step5-end-to-end-validation-matrix.md), close or
formally accept blocking items in the
[risk register](./phase4-step5-open-risks-and-blockers.md), and obtain named
owner sign-off against the
[prerequisites checklist](./phase4-step5-environment-prerequisites-checklist.md).
Step 5 remains PARTIAL; synthetic tests do not establish production readiness,
real-exporter compatibility, live cross-protocol mTLS, or OIDC readback.

## Batch 6 lifecycle follow-up (2026-11-27)

The detection-to-alert transition is now implemented and synthetically
verified. This does not upgrade any real exporter, live transport, provider,
or deployment acceptance gate above.

| Lifecycle requirement | Result | Evidence / limitation |
|---|---|---|
| Existing deterministic rules are preserved | PASS (synthetic) | Only `FAILED_LOGIN`, `PORT_PROBE`/`PORT_SCAN`, and `HTTP_FLOOD`/`DDOS` match; no new rules were added. |
| Non-detections do not create alerts | PASS (synthetic) | A nonmatching event reached PROCESSED with no detection or alert. |
| Detection creates one traceable alert | PASS (synthetic) | Alert retains detection ID and derives source event ID, event record ID, and provenance from persisted relationships. |
| Replay/retry does not duplicate alert | PASS (H2) | Unique event/rule detection plus locked-detection lookup; three controlled alert-write failure/retry repetitions produced one eventual alert. `detection_id` has no DB unique constraint; MariaDB concurrency not validated. |
| PROCESSED means all required processing writes committed | PASS (H2) | Event and processing state become PROCESSING together; detections, alert, and both PROCESSED writes share the processing transaction. Failure injection verified rollback and consistent retry. Historical timing variance is not declared fully resolved. |
| Incident creation/correlation policy | PARTIAL / owner decision | Existing investigator-created incidents and explicit alert linking are preserved. No automatic incident creation or correlation policy exists; do not infer one. |
| Incident-alert association and audit consistency | PASS (H2) | Injected alert update failure rolled back the association and state; retry succeeded; duplicate link remains rejected. |
| Alert/incident read authorization | PASS (synthetic) | Analyst reads pass; unassigned GUEST reads are forbidden. Configured READ_ONLY_AUDITOR access remains unchanged. |
| Desktop alert and incident relationship readback | PASS (synthetic) | DTO/service tests preserve event/provenance/incident IDs and linked alert IDs; complete desktop TestSuite passed 15 groups. No provider-backed desktop readback. |
| REAL/SIMULATION/UNKNOWN provenance | PARTIAL | Alert provenance is derived from the event and SIMULATION is tested. Existing policy/tests preserve REAL and UNKNOWN; no live collector/OIDC readback occurred in this batch. |

Central full regression: 102 passed, 7 skipped (6 Docker/Testcontainers and 1
opt-in MariaDB). Default and Syslog collector packages passed 82/82 each.
Desktop source/test compilation used JDK 21.0.12 with the existing Java 17
source/target settings; 15 test groups passed and the optional DB test was
skipped. See the [Batch 6 lifecycle validation report](./phase4-batch6-lifecycle-validation-report.md).

## Batch 4 evidence (2026-11-27)

The focused central event API integration class passed 10/10 with no skips.
The complete central package passed 95 tests and skipped 7 (6 Docker/
Testcontainers and 1 opt-in MariaDB). Both default and Syslog collector
packages passed 82/82. The desktop was compiled with JDK 21 using its existing
Java 17 source/target configuration and its full TestSuite passed; its
opt-in repository database integration test was skipped. One initial desktop
test run had a transient HTTP 401 mapping assertion; two later full runs
passed, so test stability remains noted. These results are synthetic and do
not qualify live mTLS, MariaDB, OIDC, or exporter compatibility.

## Batch 2 verification notes (2026-11-25)

The checksum covers the canonical JSON `events` array, not the enclosing
batch ID or envelope: recursively sorted object keys, omitted null-valued
object fields, preserved array order, compact JSON, UTF-8 bytes, then SHA-256.
Missing, malformed, or mismatched checksums reject before ingestion. A
checksum-valid batch does not imply whole-batch persistence atomicity; event
and processing-row insertion remains transactional per event.

Focused regression runs passed central 22/22 and collector 26/26. The complete
collector suite and default/Syslog-profile packages each passed 76/76. Complete
central `test` and `package` runs each passed 93 tests with 7 skipped (6
Docker-dependent, 1 opt-in MariaDB). No failures or errors occurred. The
previously observed asynchronous processing timeout did not recur in those
two full central runs, but it is not considered resolved because earlier
invocations failed intermittently and repeatable stability has not been
established. See the [Batch 2 final validation report](./phase4-step5-final-validation-report.md)
for exact commands and codes.

## Status policy

Step 5 remains PARTIAL until the blocked owner decisions and live integration
gates above have verified evidence. No production capacity or production
readiness claim is made.

## Batch 7 collector deployment-hardening acceptance (2026-11-27)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Cross-process local spool locking | PASS (tested local NTFS only) | Six independent-JVM tests cover capacity boundary, concurrent writers, replay serialization, concurrent ACK/replay, process kill while locked, and temp-file recovery. No NFS/SMB, cross-host, Linux/macOS, power-loss or disk-full qualification. |
| Shared cap and configuration consistency | PASS (synthetic) | Child JVMs cannot exceed the configured cap; key/cap mismatch is rejected. Lock and policy metadata are excluded from cap accounting. |
| AES-GCM, checksums and ACK semantics preserved | PASS (synthetic) | Existing encrypted-spool suite and full 89-test collector regression pass; replay deletes only unchanged record bytes after validated acknowledgement. No format migration. |
| Independent NetFlow v9 executable artifact | PASS (packaged synthetic) | Profile emits `cybnexis-ipfix-collector-0.1.0-SNAPSHOT-netflow-v9.jar`, with NetFlow v9 manifest entry point and nested runtime dependencies. Packaged loopback synthetic flow reached mock central, was acknowledged, and exited cleanly on `stop`. |
| IPFIX/Syslog packages unaffected | PASS (build/startup smoke) | Default and Syslog classifiers rebuilt with exit 0; launched packaged JARs and observed disabled-by-default messages. No active service deployment was tested. |
| Live NetFlow v9 exporter and central DB | NOT RUN | Only generated loopback template/data packets and a mock HTTP receiver were used. |

The complete collector suite passed 89 tests with 0 failures, errors or skips.
The deployment classification stays NOT QUALIFIED FOR PILOT DEPLOYMENT and
Step 5 stays PARTIAL. See the [Batch 7 report](./phase4-batch7-collector-deployment-hardening-report.md).

## Batch 8 infrastructure-gate follow-up (2026-11-27)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Authorized real exporter/device and isolated network | BLOCKED | No exporter, device owner, approved traffic scope, or test network was identified. |
| Independent NetFlow v9 live export | BLOCKED | Batch 7 loopback package smoke evidence remains synthetic. |
| Real IPFIX/Syslog live integration | BLOCKED | No authorized exporter/source or central route-to-MariaDB target was available. |
| Live mTLS and collector identity | BLOCKED | No approved CA, certificates, endpoint, or identity registry was available. |
| MariaDB E2E migrations/persistence/recovery | BLOCKED | No DB service/target/version or opt-in test configuration was available. |
| OIDC authorized event/alert/incident readback | BLOCKED | No issuer, public desktop client, reader identity, or approved provider configuration was available. |
| Real detection-to-alert demonstration | BLOCKED | No live telemetry and central database evidence was available. |
| Desktop full compile/TestSuite | PASS (local only) | Java 17 source/target compiled and all 15 groups passed on JDK 21.0.12; optional repository DB test skipped. |
| Reliability/recovery/cross-process live evidence | BLOCKED / NOT RUN | No owner-approved service/DB/outage environment. Batch 7 local-NTFS evidence remains separate. |

The complete real-infrastructure workflow is not qualified. Deployment remains
NOT QUALIFIED FOR PILOT DEPLOYMENT and Step 5 remains PARTIAL. See the
[Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md).

## Batch 9 isolated lab preparation (2026-11-27)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Host/environment discovery | COMPLETE (read-only) | Windows 10 Pro 22H2, JDK 21/Maven 3.9.9, 8 GiB RAM, 2 CPU cores, disk snapshots and installed tools documented in the [assessment](./phase4-batch9-infrastructure-lab-assessment.md). No service/configuration was changed. |
| Virtualization/isolation readiness | BLOCKED | VirtualBox host-only adapter exists, but VM capability signals conflict and no VM exists. Docker engine is unavailable. Proposed host-only source VM has not been created or tested. |
| MariaDB target | BLOCKED | MariaDB 13.0.2 binaries exist but no service/listener; version is not owner-approved. No migration or database connection was attempted. |
| R17 prerequisite ownership and resolution plan | DOCUMENTED / OPEN | G0–G9 gates and exit evidence are in the [R17 plan](./phase4-batch9-r17-blocker-resolution-plan.md); owners, approvals, supported DB and test window remain outstanding. |
| Primary/fallback architecture | DOCUMENTED / NOT PROVISIONED | Gated Windows host + one Linux source VM is primary; restricted WSL2 or owner-provided lab host is fallback. See [architecture](./phase4-batch9-recommended-lab-architecture.md). |
| Exporter selection | RESEARCHED / NOT INSTALLED | softflowd and YAF are candidate flow exporters, nProbe is a commercial Windows-capable alternative, rsyslog is a Syslog source. Exact versions, integrity, licenses and field compatibility require owner review; no physical-device claim. See [matrix](./phase4-batch9-exporter-compatibility-matrix.md). |
| Network and security design | DOCUMENTED / NOT CONFIGURED | Proposed host-only addresses/UDP ports, loopback central/DB/OIDC, test PKI, public OIDC client and PKCE described in [network matrix](./phase4-batch9-network-topology-port-matrix.md) and [security guide](./phase4-batch9-certificate-oidc-preparation-guide.md). No certificates, firewall rules or provider settings created. |
| Virtual protocol-to-desktop workflows | NOT RUN | Separate IPFIX, NetFlow v9, Syslog, mTLS, OIDC, detection/alert, UI and recovery procedures are in the [virtual test plan](./phase4-batch9-virtual-lab-test-execution-plan.md). All remain blocked on owner gates. |
| Capacity suitability | NOT READY | Measured snapshot is 8 GiB RAM, 2 cores and 31.2 GiB maximum free disk on one volume. Planning estimate recommends at least 16 GiB/4 logical processors/40 GiB free; the existing host does not meet the measured readiness threshold at inspection. See [capacity assessment](./phase4-batch9-resource-capacity-assessment.md). |
| Provenance semantics for virtual flow telemetry | OPEN / BLOCKING | IPFIX and NetFlow v9 currently label events REAL. Owner must decide whether that is acceptable for virtual source traffic or separately approve a simulation-provenance implementation before ingestion. |
| Physical-device acceptance | NOT AVAILABLE | Virtual software exporters cannot satisfy physical vendor/model/firmware qualification. Requires separate authorized device and network owner approval. |

Batch 9 closes the design/documentation gap only. No package was installed, VM
created, network/firewall setting changed, database opened, live test run, or
application source/configuration modified. Every Batch 8 real integration
scenario remains BLOCKED or NOT RUN. **Phase 4 Step 5 remains PARTIAL and
deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT.**

## Batch 10 infrastructure feasibility and provenance decision (2026-11-27)

| Requirement | Result | Evidence / limitation |
|---|---|---|
| Current host full-stack capacity | CURRENTLY UNSAFE | Batch 9 measured 8,055 MiB installed and about 0.4 GiB free; Batch 10 measured ~0.54 GiB free by CIM and 580 MiB available by VirtualBox. 2 CPU cores/4 logical; max observed free volume 31.2 GiB. See [feasibility report](./phase4-batch10-infrastructure-feasibility-provenance-report.md) and [resource assessment](./phase4-batch9-resource-capacity-assessment.md). |
| Future feasibility acceptance thresholds | PROPOSED / NOT MET | >=16 GiB RAM, >=4 logical processors, >=40 GiB dedicated free disk, >=4 GiB available memory before startup; measured 60-minute low-rate run must meet runtime headroom/CPU/disk/isolation and event-integrity limits. These are engineering gates, not measured product specifications. |
| Virtualization hardware/firmware status | PARTIALLY OBSERVED / GUEST UNVERIFIED | VirtualBox hostinfo reports hardware virtualization and nested paging support; Windows CIM firmware/SLAT/VM-monitor flags are false; Windows reports `HypervisorPresent=True`; optional-feature queries require elevation. No VM has started; do not infer guest capability. |
| Host-only networking | PRESENT / NOT TESTED WITH GUEST | Adapter at 192.168.56.1 is Up with no observed default gateway; no guest path or egress isolation was tested. |
| Alternative architecture decision | OPEN | Prefer existing authorized isolated VM/host meeting measured gates; otherwise approved dedicated lab machine or defer/upgrade. Cloud is not assumed approved. See [decision register](./phase4-batch10-decision-register.md). |
| Telemetry provenance definition | PROPOSED / OWNER APPROVAL REQUIRED | `REAL` = verified physical operational source; `SIMULATION` = virtual/test/generated/replayed/fixture/manual; `UNKNOWN` = unverified. No fourth `VIRTUAL` level proposed. See [policy proposal](./phase4-batch10-telemetry-provenance-policy-proposal.md). |
| Provenance enforcement | NOT SUFFICIENT FOR VIRTUAL FLOW INGESTION | Existing schema supports three values without migration, but flow collectors hardcode REAL and central only checks collector-ID match for REAL; it does not verify physical source class. A separate approved collector/central enforcement change and tests are needed. |
| MariaDB target approval | BLOCKED | Local 13.0.2 binaries are not a qualified target; no service/database was accessed. Historical MariaDB 10.4.32 testing contains retained test data and is not a blank lab target. DBA/platform/security/data approval and a fresh isolated database with backup/restore are required. |
| OIDC/mTLS prerequisites | IMPLEMENTED PIECES / NOT CONFIGURED | Desktop PKCE S256 and central OIDC validation capabilities exist; OIDC remains disabled. No nonproduction issuer/reader, test CA, certificates or combined mTLS+approved-MariaDB profile is available. |
| Owner decisions | OPEN / BLOCKING | Host, virtualization, provenance, network, DB, OIDC, PKI, test-data retention and capacity threshold decisions are tracked in the [decision register](./phase4-batch10-decision-register.md). |
| Live protocol, persistence, detection/alert and desktop E2E | NOT RUN | Batch 10 was assessment-only; no VM/service/database was started and no test or synthetic data was ingested. |

Batch 10 resolves no provisioning gate. The host remains CURRENTLY UNSAFE,
guest execution UNVERIFIED, and provenance policy proposed only. **Phase 4
Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**
