# CYBNEXIS Phase 4 Step 5 — End-to-End Validation Matrix

**Evidence cut-off:** 2026-11-27  
**Status rule:** PASS requires evidence at the level the scenario requires.
Unit or synthetic tests alone cannot make an infrastructure E2E scenario PASS.
No scenario below is marked PASS as a complete organizational E2E gate.

## Scenarios

### 1. IPFIX exporter to central database

- **Preconditions:** Authorized representative exporter or approved virtual
  exporter; isolated UDP network; configured IPFIX listener/allowlist; central
  deployment and database; unique collector certificate; working spool/key.
- **Procedure:** Send a template and representative data records; verify source
  allowlist; observe normalized event, durable spool admission, HTTPS/mTLS
  route, checksum acknowledgement, database event/processing rows, completed
  processing, and authorized readback.
- **Expected:** Valid records persist once with REAL provenance, correct
  Observation Domain/context and matching ACK; malformed/unapproved traffic
  does not create events; failures remain visible and retryable.
- **Evidence required:** Sanitized exporter/model/firmware and configuration;
  timestamped packet/collector/API/DB/readback evidence; certificate and
  database target validation; no secret material.
- **Current status: PARTIAL.** Historical controlled local IPFIX to H2 and
  MariaDB 10.4.32, including mTLS, was exercised. No real exporter or current
  deployment/authorized readback was used. See [Step 2 final validation](./phase4-step2-final-validation-report.md).

### 2. NetFlow v9 exporter to central database

- **Preconditions:** Authorized NetFlow v9 exporter/fixture; UDP path and
  source allowlist; configured central NetFlow v9 certificate registry,
  deployment ID, database and spool.
- **Procedure:** Send template, options and representative data records,
  including exporter restart/sequence behavior; follow the record through
  encrypted spool, dedicated mTLS route, persistence, processing and API.
- **Expected:** Exact `NETWORK_FLOW` / `NETFLOW_V9_FLOW` identity, valid
  template-derived fields, one persisted logical event per identity, matched
  checksum ACK and visible malformed/gap/retry outcomes.
- **Evidence required:** Device/version/config; decoded fixture; certificate
  handshake and rejection; DB row and processing state; authorized readback.
- **Current status: NOT RUN** for collector-to-route-to-database E2E. Parser,
  listener and central route tests are synthetic.

### 3. Syslog device to central database

- **Preconditions:** Authorized RFC 5424/UDP source; approved source allowlist;
  configured Syslog collector and central Syslog certificate registry,
  database, spool and protected network.
- **Procedure:** Send sanitized representative RFC 5424 messages with facility,
  severity, hostname, application and structured data; verify collector
  normalization, encrypted spool, central mTLS/checksum, DB processing and
  API readback.
- **Expected:** Original and normalized fields remain distinguishable;
  provenance and timestamp fallback are preserved; valid message persists
  once; malformed messages are rejected and failures remain visible.
- **Evidence required:** Source device/version/config, raw sanitized test
  fixture, collector and central evidence, persisted row, processing state and
  authorized readback.
- **Current status: NOT RUN** for full Syslog collector → dedicated route →
  database E2E. RFC 5424/UDP synthetic tests pass; TCP/TLS ingress and RFC 3164
  are not qualified.

### 4. Collector restart and spool recovery

- **Preconditions:** Isolated collector with persistent spool path/key, test
  central endpoint that can be paused, and permission to restart the process.
- **Procedure:** Cause a batch to be durably spooled while central delivery is
  unavailable; stop and restart collector with the same identity, key and
  spool; restore central; verify replay acknowledgement, spool drainage,
  metrics and event deduplication.
- **Expected:** Pending encrypted record remains readable, is replayed with
  the original batch/checksum, and is removed only after matching durable ACK;
  no duplicate logical event is created.
- **Evidence required:** Process stop/start records, before/after spool
  inventory and sizes, central receipt, database count, ACK correlation and
  error/drop counters.
- **Current status: PARTIAL.** Historical local IPFIX restart/recovery and
  synthetic NetFlow v9/Syslog outage-replay tests exist; shared-path
  multi-process locking and host power loss are untested.

### 5. Central service restart and queued event recovery

- **Preconditions:** Isolated central database, restart authorization,
  deterministic way to stop the service after durable acceptance but before
  processing completes, and database inspection access.
- **Procedure:** Submit an event and confirm accepted/durable response; stop
  the service while work remains queued or leased; restart against the same
  database; observe lease expiry/recovery scan and processing completion.
- **Expected:** Persisted work resumes without a second event or duplicate
  detection; no event remains silently stuck; recovery delay and outcome are
  measurable.
- **Evidence required:** Pre/post event and processing rows, service lifecycle
  logs, lease/retry transitions, detection count and readback.
- **Current status: PARTIAL.** Database-backed queued/retry recovery logic and
  unit/integration behavior exist, but an end-to-end central process restart
  at the acceptance/worker boundary was not demonstrated.

### 6. Temporary database outage and recovery

- **Preconditions:** Isolated test database and central service; controlled
  database outage/fault injection; collector spool active; test data and
  explicit restore authorization.
- **Procedure:** Interrupt database connectivity; submit a collector batch;
  verify central does not issue a durable success ACK for unpersisted data;
  keep/replay the collector spool; restore DB connectivity; retry and inspect
  event/processing/dedup state.
- **Expected:** No false durable ACK, no silent loss, one final logical event,
  processing eventually completes, readiness and alerts accurately reflect
  outage/recovery.
- **Evidence required:** Database outage and recovery times, HTTP result/ACK,
  collector spool history, DB counts/status, retry metrics and readiness
  transitions.
- **Current status: PARTIAL.** Transaction failure-injection tests cover
  rollback/retry on H2 and historical MariaDB tests; a real service/database
  outage and restored connection were not validated.

### 7. Invalid or untrusted collector certificate rejection

- **Preconditions:** Isolated HTTPS central listener with required client
  authentication and approved test CA/collector identity registry; never use
  production private keys for negative testing.
- **Procedure:** Attempt protocol-route connections using (a) no client
  certificate, (b) expired certificate, (c) certificate signed by an
  untrusted CA, (d) trusted certificate with unregistered CN, and (e) valid
  certificate with mismatched collector/deployment header. Repeat for all
  three routes.
- **Expected:** TLS or route authorization rejects each invalid identity
  before persistence; only the explicitly approved identity can submit.
- **Evidence required:** Sanitized handshake/HTTP results, security logs,
  verified certificate test metadata, and proof that database row counts did
  not change for rejected requests.
- **Current status: PARTIAL.** Historical local IPFIX TLS testing rejected
  missing, expired and untrusted certificates. Cross-protocol runtime route
  rejection, real PKI and deployment configuration remain untested.

### 8. Unauthorized event-read rejection

- **Preconditions:** Configured central identity provider and test identities
  for collector-only, role without `EVENT_READ`, and a separate deployment.
- **Procedure:** Call `GET /api/v1/events` and `GET /api/v1/events/{id}` with
  missing, invalid, collector-only, insufficient-role and cross-deployment
  credentials.
- **Expected:** Missing/invalid credentials receive 401; authenticated
  identities without the permission receive 403; cross-deployment records
  are not disclosed; no detection summaries are exposed without
  `DETECTION_READ`.
- **Evidence required:** Provider-issued token metadata with claims redacted,
  HTTP status, server authorization audit, deployment-scoped query evidence
  and negative data-leak check.
- **Current status: PARTIAL.** Synthetic central authorization/readback tests
  pass, including collector-only denial. A live provider-backed identity
  matrix was not run.

### 9. Authorized OIDC event readback

- **Preconditions:** Owner-approved OIDC issuer/JWKS/audience, public desktop
  client and supported loopback redirect, `READ_ONLY_AUDITOR` or approved
  equivalent role claim, central test deployment and authorized test event.
- **Procedure:** Sign in through the desktop PKCE flow; verify `/api/v1/me`;
  list and fetch the test event; inspect common/protocol context; verify
  logout/revocation behavior and token expiry without logging token values.
- **Expected:** Authorized user reads only permitted deployment data;
  protocol context is typed and compatible; no unauthorized detection data or
  cross-deployment record is returned.
- **Evidence required:** Redacted provider configuration identifier, login
  trace, API status and event ID, role/permission decision, desktop display
  evidence and logout outcome.
- **Current status: NOT RUN.** Provider and approved reader identity are
  absent; OIDC remains disabled by default.

### 10. REAL versus SIMULATION provenance preservation

- **Preconditions:** Authorized collector identity and explicit simulation
  test path; all three protocol routes; central persistence/read API.
- **Procedure:** Submit representative REAL, SIMULATION and UNKNOWN events
  through the appropriate paths; verify central provenance policy, stored
  fields, dedup behavior and API/desktop display.
- **Expected:** REAL is tied to authenticated collector identity;
  SIMULATION and UNKNOWN remain distinct; no path fabricates REAL provenance
  or changes it during retry/replay/readback.
- **Evidence required:** Input fixtures, certificate identity, stored
  provenance columns, response DTOs and desktop screenshot/test assertions.
- **Current status: PARTIAL.** Synthetic tests cover provenance policy and
  read-model preservation; no three-protocol live central readback has been
  performed.

### 11. Duplicate event replay

- **Preconditions:** Dedicated isolated database, same protocol route and
  event identity, plus ability to replay the same encrypted batch and submit
  a crafted same key through another protocol route.
- **Procedure:** Deliver the same batch twice through its route; then use the
  same caller-supplied deduplication key across two protocol routes; verify
  exact persisted row counts, duplicate ACK and that cross-protocol events
  remain distinct. Repeat after collector restart.
- **Expected:** Same-protocol replay is idempotent and acknowledged as
  duplicate; server-side protocol namespace prevents cross-protocol
  collision; replay preserves original identity and checksum contract.
- **Evidence required:** Requests with payloads sanitized, central duplicate
  results, per-protocol/deployment DB counts, checksum and replay metrics.
- **Current status: PARTIAL.** Server-side namespacing and protocol replay are
  regression-tested; historical controlled IPFIX duplicate delivery passed.
  Cross-protocol persisted replay on a live database was not run.

### 12. Desktop event investigation and protocol context

- **Preconditions:** Central deployment, authorized OIDC reader, persisted
  protocol-specific event for each source, desktop configured for Central
  mode.
- **Procedure:** Sign in; page/filter/select IPFIX, NetFlow v9 and Syslog
  events; inspect common and protocol sections; test absent values, long
  Syslog message/structured data, sorting/navigation, and detection permission
  differences.
- **Expected:** Compact table remains usable; selected event details reflect
  stored values and provenance; unavailable fields are not fabricated; access
  controls are unchanged.
- **Evidence required:** Desktop build/runtime version, authorized API
  responses, UI test/screenshot evidence and authorization test outcomes.
- **Current status: PARTIAL.** Desktop DTO/UI tests and compilation passed
  synthetically; provider-backed central mode and live event investigation
  were not run.

## Test evidence and limitations

Batch 6 synthetic lifecycle follow-up: central full regression discovered 109
tests, with 102 passed, 0 failures/errors, and 7 skipped (6
Docker/Testcontainers and 1 opt-in MariaDB). Event-processing and alert/
incident integration classes passed 15/15 and 8/8 respectively. Alert-write
rollback/retry was repeated three times with a controlled latch. Default and
Syslog collector packages passed 82/82 each; all 15 desktop test groups passed
after full source/test compilation with Java 17 source/target on JDK 21.0.12,
with the optional DB test skipped. See the [Batch 6 report](./phase4-batch6-lifecycle-validation-report.md).
These results do not change the E2E scenario statuses above; no live exporter,
route-to-database, mTLS, MariaDB alert-lock, or provider-backed OIDC scenario
was run.

Historical Batch 4 results are documented in the [final validation report](./phase4-step5-final-validation-report.md):

- Focused `EventProcessingIntegrationTests`: 10 passed, 0 failures/errors/skips.
- Central package: 102 discovered; 95 passed, 0 failures/errors, 7 skipped
  (6 Docker/Testcontainers and 1 opt-in MariaDB).
- Default and Syslog collector package: 82 passed each, 0 failures/errors/skips.
- Desktop: 15 test groups passed using JDK 21 with Java 17 source/target;
  optional repository integration skipped. One initial transient HTTP 401
  mapping assertion did not recur in two subsequent full runs; cause unknown.
- Historical local IPFIX mTLS/MariaDB evidence is limited to the controlled
  test setup described in the [Step 2 report](./phase4-step2-final-validation-report.md).

The historical asynchronous central processing timing variation remains
incompletely explained: Batch 6 added aligned PROCESSING statuses and a
controlled, repeated alert failure/retry assertion, but did not reproduce the
old test schedule or qualify timing under deployed load. The owner-approved
infrastructure procedures above remain required.

## Batch 8 infrastructure-gate execution (2026-11-27)

No authorized real infrastructure was identified, so no remote/device
connections, mTLS handshakes, database migrations, OIDC logins, outage tests,
or real detection demonstrations were attempted. Previous synthetic and
historical evidence remains explicitly separate.

| Scenario | Infrastructure used | Time | Event/alert IDs | Batch 8 status |
|---|---|---|---|---|
| Real IPFIX v10 to central API/desktop | None | Not run | N/A | BLOCKED |
| Real NetFlow v9 via independent package | None | Not run | N/A | BLOCKED |
| Real RFC 5424 Syslog/UDP | None | Not run | N/A | BLOCKED |
| Collector restart/spool replay | None; restart not approved | Not run | N/A | NOT RUN |
| Central restart/queued-event recovery | No central deployment | Not run | N/A | BLOCKED |
| MariaDB migration/outage/persistence/recovery | No MariaDB service or target | Not run | N/A | BLOCKED |
| mTLS valid/invalid collector identity | No approved CA/certificates/endpoint | Not run | N/A | BLOCKED |
| OIDC unauthorized/authorized readback | No provider/client/reader | Not run | N/A | BLOCKED |
| Real telemetry → detection → persisted alert | No live telemetry/central DB | Not run | N/A | BLOCKED |
| Desktop compile and TestSuite | Windows 10/JDK 21, temporary output | 16:46:03.223–16:46:49.232 +05:00 | None; synthetic | PASS for local regression; live readback BLOCKED |
| Duplicate/outage/recovery scenarios | No isolated target or approval | Not run | N/A | BLOCKED |
| Cross-process/termination/capacity in Batch 8 | None; Batch 7 evidence remains historical | Not run | N/A | NOT RUN |

The [Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md)
contains the availability matrix and exact desktop evidence. No complete
real-infrastructure workflow is marked PASS. Step 5 remains PARTIAL and
deployment remains NOT QUALIFIED FOR PILOT.
