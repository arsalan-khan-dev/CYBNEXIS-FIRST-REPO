# CYBNEXIS Testing and Validation Strategy

No automated test source tree or test runner was found in the audited project.
The prior direct Java 17 compilation and demo startup do not establish feature
correctness, security, production readiness, or capacity.

## 1. Test layers

### Unit and property tests

- DSA invariants and edge cases, including empty inputs, duplicates, boundaries,
  ordering, time-window expiry, iterator behavior, and null contracts.
- Model validation, normalization, permission decisions, retention deadlines,
  response approval policy, and deterministic rule evaluation.
- Password/SSO claim validation, audit hash chain, CSV neutralization, and
  evidence integrity utilities.
- IPFIX/NetFlow v9 parsers: header/set/flowset length boundaries, template
  lifecycle/withdrawal/expiry, exporter and observation-domain isolation,
  sequence wrap/gap/reorder/reset, uptime wrap/reboot, sampling options,
  timestamp quality, duplicate identity and malformed/incomplete datagrams.
- Syslog parsers: RFC 5424 structured data, constrained RFC 3164 timestamp
  inference, PRI, UTF-8/invalid encoding, UDP limits, TCP framing variants,
  truncation, oversized messages and control-character-safe diagnostics.

### Component/integration tests

- Repository mappings, transactions, migrations, constraints, pagination, and
  failure recovery against a disposable database.
- Each flow/log adapter using captured sanitized fixtures and its documented
  version/permission scope.
- Collector enrollment, invalid/revoked identity, buffering, retries,
  duplicate delivery, disk limits, and backpressure.
- Fault injection at each durability boundary: before/after spool write,
  central transaction commit, acknowledgement send/receive, spool deletion,
  database restart and service restart. Assert that an ACK never precedes
  durable commit and replay produces one authoritative event/detection.
- Exercise the exact ambiguous case: central commit succeeds, service crashes
  before ACK, collector retries same batch/checksum, service returns original
  durable receipt, and unique batch/event/work/detection constraints leave one
  logical effect. Repeat with same batch ID/different checksum and with
  duplicate event identity in a different batch.
- Fill central pending event/byte/age limits under concurrent admissions;
  verify atomic capacity reservation, `429`/`503` and `Retry-After` before
  commit, no success ACK, fair per-collector admission, preserved spool, and
  recovery only when measured processing rate exceeds arrival rate.
- Fill central database storage and dead-letter budgets; verify no ACK on
  failed commit, accepted work is not purged for space, operators receive
  actionable alerts, leases recover after crash, replay does not duplicate
  effects, and global expiry eventually purges with audit/data-gap evidence.
- Exercise collector spool age/byte limits through prolonged outage, key loss,
  clock skew, restart, stale unacknowledged batches and mandatory expiry.
  Assert stalled batches stay visible and are not silently deleted; after
  global expiry verify payload deletion and bounded audit record retention.
- Load delivery pool above worker and task-queue capacity; verify bounded
  memory, per-exporter ordering, independent retry progress, fair service
  across sources, `Retry-After` handling, shutdown of in-flight sends and
  reconstruction from spool after crash.
- Run concurrent events for same and distinct partitions; assert each custom
  queue/window/map/heap/graph/BST/trie/list/stack has one writer or an
  explicitly tested synchronization policy, and state rebuild matches durable
  event replay.
- UDP socket-buffer exhaustion, exporter sequence gaps, template refresh
  loss, collector spool full, central unavailable, malformed batches, and
  spool corruption; assert measured/visible loss and no silent success.
- OIDC native public-client Authorization Code + PKCE with a test identity
  provider: state/nonce/issuer/audience validation, loopback callback binding,
  no client secret, MFA policy, OS-token-store behavior, expiry, refresh
  rotation, logout/revocation and offline-server handling. Verify SAML is
  brokered, not implemented as a desktop password flow.
- SMTP/webhook/SMS test adapters with timeouts, retries, delivery status, and
  secret redaction.
- Firewall/NAC adapters only in vendor-provided sandbox/lab environments with
  test devices; verify that no action runs before approval.

### End-to-end workflow tests

1. Enroll a collector, ingest authorized sample data, observe source health and
   asset inventory.
2. Create and review an identity conflict without automatic destructive merge.
3. Generate a known test detection, verify provenance and alert creation.
4. Assign and investigate an incident; collect evidence; verify timeline and
   evidence hash.
5. Propose a reversible lab response, prove unauthorized users cannot approve,
   approve as an authorized reviewer, execute in sandbox, verify confirmed
   result and audit sequence.
6. Export a role-filtered report and verify export audit.
7. Exercise retention warnings and mandatory purge against all controlled data
   stores, indexes, queues and replicas.
8. Disconnect collector/server, fill bounded queue, restore connectivity, and
   verify idempotent recovery and health alerting.

### Security and misuse tests

- Role × site/resource permission matrix including direct API access, guessed
  IDs, export, report, and background-job paths.
- Cross-site data leakage and privilege escalation tests.
- Invalid/malformed/oversized telemetry, replay, duplicate batches, source
  spoofing, and revoked collectors.
- Discovery scope bypass and rate-limit tests in an explicitly authorized
  isolated lab.
- Response approval bypass, proposer-self-approval, expired proposal, replay,
  and critical-asset exclusion tests.
- Audit modification/deletion and chain-verification tests.
- Secret leakage into logs, UI errors, exported reports, and notifications.
- OAuth redirect interception, PKCE/state/nonce failures, token theft/replay,
  refresh-token rotation, compromised desktop session, break-glass alerting,
  certificate expiry/rotation/revocation and collector impersonation.
- Dependency and static analysis, threat modeling, and independent security
  assessment before production use.

## 2. Detection quality

- Initial release uses deterministic flow rules and curated indicator
  matching only. Keep labeled synthetic fixtures separate from authorized
  sanitized pilot data and clearly label their provenance.
- Test repeated authentication failures only with authentication logs;
  suspicious DNS only with DNS/domain evidence; unknown-device rules only with
  an approved inventory/DHCP/DNS source; cross-segment rules only with trusted
  segment mapping. Do not treat generic flow fields as substitutes for these
  sources.
- Track true positives, false positives, false negatives, alert precision, and
  detection delay by rule/model and source.
- Use representative labelled evaluation sets and documented rule thresholds;
  investigate false positive and false negative cases before pilot tuning.
- Behavioral/ML detection is future scope. Before any model pilot, approve the
  use case, dataset provenance/consent, label quality, train/validation/holdout
  split, baseline and acceptance metrics. Version model, features, training
  data lineage and configuration; retain an immutable previous version and
  tested rollback. Monitor drift and separate model confidence from severity.
- Do not promote/retrain from unreviewed feedback. Model output remains a
  potential finding with human review; it cannot alone trigger response.
- The suggested 80% precision target is provisional. Agree on sample size,
  baseline period, label procedure, and category-specific tolerances first.

## 3. Performance/reliability testing

- Benchmark flow and log throughput, event size distributions, burst rate,
  concurrent users, query latency, report generation, database growth, and
  retention deletion.
- Use the provisional pilot envelope of 10,000 assets and 1–20 sites for
  planning only; event rate/retention bytes must come from survey.
- Test collector outage buffering up to the provisional 24-hour baseline,
  storage caps, recovery throughput, duplicate handling, and overflow behavior.
- Determine actual collector maximum age/bytes, central pending events/bytes/
  age and worker count/queue from the capacity method; the 24-hour outage is
  only an illustrative proposal and not a test default.
- Derive spool/storage test volumes from measured peak records/sec, byte size,
  retention, indexing/replication overhead and outage duration. Test at and
  beyond each configured hard limit; record UDP loss/sequence-gap
  observability separately from end-to-end acknowledged batch guarantees.
- Exercise service/DB/collector restart, degraded integrations, clock skew,
  certificate expiry, backup/restore, and whole-site connectivity interruption.
- Measure 99.5% availability only with an agreed window, exclusions, and
  monitoring source; it is not a current guarantee.

## 4. Release gates

Do not call a capability production-ready until:

- requirements and source authorization are documented;
- test fixtures and expected results exist;
- access-control, failure, and audit behavior pass;
- performance envelope is measured;
- recovery/retention behavior is demonstrated;
- user workflows are reviewed by the intended role;
- integration errors are visible and do not appear as success;
- each protocol/version/transport has passed its representative fixture and
  parser-boundary suite and is explicitly listed as qualified;
- durable batch acknowledgement occurs only after central commit, and restart
  replay is idempotent under injected crashes;
- pending-work hard limits, high/critical thresholds, rate admission,
  dead-letter/operator replay and capacity recovery are measured and approved;
- finite spool capacity/age and global retention expiration have distinct,
  tested non-silent failure and purge behavior;
- bounded delivery concurrency preserves required per-exporter order without
  concurrent mutation of unqualified DSA structures;
- native desktop authentication has passed public-client, token-storage,
  expiry, revocation and server-side authorization tests;
- known limitations and unsupported vendors/formats are published.

## 5. Existing regression tests to prioritize

- Restart `DetectionEngine` after stop (currently fails due to terminated
  scheduler).
- Ensure port scan only processes eligible probe events and DDoS global
  threshold behaves as configured.
- Keep alert heaps consistent with database status changes.
- Verify graph nodes/edges use explicit event references, not positional list
  pairing.
- Verify timeline includes associated network events and persisted investigation
  actions.
- Verify audit failures are surfaced and reported.
