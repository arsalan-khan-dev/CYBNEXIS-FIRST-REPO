# CYBNEXIS Production Readiness Checklist

This is a release gate for an explicitly authorized organizational pilot. A
design proposal, successful local demo, or simulated event is not evidence that
a checklist item is complete. Record evidence, owner, test date, limitations,
and approval for each applicable item. Any unmet mandatory item blocks pilot
production use.

## Product and architecture

- [ ] Installed Java desktop application is the primary operator console; no
  browser application is required for core operations.
- [ ] Central service and collectors run on the approved Java architecture;
  Swing/JDBC production access is not a shared database boundary.
- [ ] Development/demo simulation is visibly and persistently labeled and
  cannot silently mix with real production telemetry.
- [ ] Versioned event, persistence, configuration, and integration contracts
  have compatibility and migration plans.
- [ ] Supported and explicitly unsupported operating systems, Java runtime,
  source formats, devices, and vendors are documented.

## Authorization, privacy, and security

- [ ] Written authorization, source inventory, approved ranges, schedules,
  methods, and operational contacts are recorded for every collection action.
- [ ] No full packet-content capture is enabled in the initial release.
- [ ] Identity, MFA/SSO, least privilege, resource/site scopes, session
  revocation, and break-glass controls pass server-side authorization tests.
- [ ] Collector identity is scoped, authenticated, encrypted, revocable, and
  tested against replay, spoofing, and revoked credentials.
- [ ] Secrets are managed outside source/config exports/logs; encryption in
  transit and at rest is verified for databases, backups, spool and evidence.
- [ ] Input validation, safe error handling, dependency/static analysis and
  independent security review findings are resolved or formally accepted.
- [ ] Privacy notice, data minimization, residency, legal basis, user access,
  export controls, and applicable compliance review are approved.

## Telemetry, DSA, and detection

- [ ] Each live adapter is tested against authorized, sanitized representative
  fixtures and records source, receive time, schema/version and provenance.
- [ ] Duplicates, malformed/oversized events, clock skew, out-of-order data,
  backpressure, bounded queues and overflow behavior are tested and observable.
- [ ] `CollectorBatch` inbox, `ProcessingWork`, dedup keys and any required
  outbox effects have reviewed keys/FKs/unique constraints/indexes, retention
  deadlines and transaction boundaries; batch acceptance and pending-work
  reservation are atomic before ACK.
- [ ] Crash after central commit but before ACK, duplicate same-batch retry,
  checksum conflict, database-full, central pending-capacity rejection,
  dead-letter/replay and outbox retry tests prove no duplicate logical
  detections or silent loss of acknowledged work.
- [ ] Central pending count/bytes/age, high/critical watermarks, admission
  response, worker drain rate, recovery estimate, dead-letter and DB headroom
  limits are derived from measured workload and approved; no arbitrary
  production capacity is assumed.
- [ ] Collector spool hard byte and age limits, encrypted key lifecycle,
  prolonged outage, `CAPACITY_EXHAUSTED`/`DELIVERY_STALLED`, operator
  resolution, mandatory global expiry and deletion/data-gap audit are tested.
  No unacknowledged batch is silently evicted.
- [ ] Collector delivery pool, bounded task queue, per-exporter ordering
  partition, fairness, retry isolation, timeout ambiguity and crash/restart
  reconstruction pass load and fault-injection tests.
- [ ] Every custom DSA used in live processing has documented limits, ownership,
  failure semantics, correctness tests, workload tests and a measured resource
  profile; single-thread ownership or tested synchronization is explicit and
  unqualified/shared mutable structures are not in the live path.
- [ ] Detection outputs carry rule/model version, input references, rationale
  and status as potential findings pending human review.
- [ ] False positives/negatives, alert precision, latency and source coverage
  are measured with agreed definitions and labeled fixtures.
- [ ] Asset conflicts, uncertain topology and stale observations are surfaced;
  observed communication is never presented as a verified physical link.

## Response, incidents, and evidence

- [ ] No disruptive response executes automatically in the initial release.
- [ ] Every high-impact action requires human approval for that specific
  action, target, scope, duration and reason.
- [ ] Proposer/approver separation, expiry, replay prevention, execution result,
  rejection, rollback/compensation and audit history are tested in a vendor
  sandbox.
- [ ] Incident activity, evidence, access and exports are durable and
  permission-checked; hashes and chain-of-custody behavior are independently
  verifiable.
- [ ] Response integrations fail visibly and cannot report success without
  confirmed adapter results.

## Operations, reliability, and retention

- [ ] Ingestion rate, peak burst, event size, storage growth, concurrent users,
  report/query latency, and retention capacity have been measured on the
  selected deployment profile.
- [ ] Availability, RPO/RTO, queue duration and asset/detection quality targets
  have been approved based on pilot data; provisional estimates are not treated
  as guarantees.
- [ ] Service, database, collector and site outage/restart tests prove bounded
  recovery, idempotency, visible degraded states, and no silent data loss.
- [ ] Backups are encrypted, monitored, restored in isolation, and verified
  against the approved recovery plan.
- [ ] One finite organization-selected global retention period is configured;
  expiry and deletion are verified across primary data, indexes, caches,
  evidence, replicas, collector spool and backups according to policy.
  Collector spool and central/processed data expiry clocks and their fallback
  for unsynchronized timestamps are documented and consistent. Source events,
  dedup records, processing work, batch receipts, alerts/incidents and audit
  records have explicit finite expiry; no permanent tombstone or retention
  exception is used.
- [ ] Health monitoring, audit export/integrity verification, runbooks,
  escalation contacts, software update/rollback, and operator training are
  ready.

## Pilot acceptance and release decision

- [ ] Test plan, scope, data owners, success metrics, observation window and
  exclusions are approved before testing.
- [ ] Required unit, property, integration, end-to-end, security, performance,
  recovery, retention and usability tests pass.
- [ ] Known limitations, unresolved risks, unsupported integrations and
  rollback criteria are documented and accepted by the organization.
- [ ] A named product/security/network owner signs the pilot decision and
  authorizes the exact deployment scope.

**Decision:** [ ] Blocked  [ ] Approved for limited pilot  [ ] Approved for
expansion  
**Evidence location:** ____________________  
**Approvers / date:** ____________________
