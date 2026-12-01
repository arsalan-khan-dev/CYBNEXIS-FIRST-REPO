# CYBNEXIS Risk Assessment and Phased Roadmap

## 1. Principal risks

| Risk | Why it matters | Mitigation / exit evidence |
|---|---|---|
| Prototype mistaken for live monitoring | Synthetic events can look real and create false confidence | Persistent simulated/real labels; source provenance; no production claims without live authorized ingestion |
| UDP telemetry loss and incomplete exports | UDP flow/syslog exporters cannot be backpressured or recover data lost before collector receipt; templates/sequence gaps affect interpretation | Per-exporter sequence/template health, bounded encrypted spool, loss metrics and explicit coverage gaps; qualify each exporter/transport and publish loss limitations |
| Acknowledgement/data durability ambiguity | ACK before commit or deleting spool too early can permanently lose events; retries can duplicate alerts | Commit-before-ACK, stable batch/record IDs, transactional inbox/dedupe, collector spool, crash/fault-injection replay tests |
| Unbounded or volatile DSA processing | Memory exhaustion or restart loses queued work; derived heaps/windows can be stale | Bounded worker queues and state cardinality, durable pending-work source, pause/replay on saturation, observable eviction/drop policy and DSA workload qualification |
| Durable backlog saturation | A durable inbox prevents volatile loss but can still exhaust database storage if processing lags arrivals | Measured pending count/byte/age limits, fair admission reservations, high/critical thresholds, `429`/`503` without ACK, dead-letter inspection and backlog drain tests |
| Collector spool retention/capacity | Long outages or clock/key failure can strand or silently delete unacknowledged data | Finite encrypted spool with hard age/byte limits, explicit stalled/capacity state, operator-visible loss evidence and mandatory global expiry with deletion audit |
| Concurrent delivery/DSA races | Parallel batches can reorder exporter state or corrupt non-thread-safe custom structures | Per-exporter delivery partitions, bounded pool/queue, single-writer DSA ownership, immutable handoffs and concurrency/replay tests |
| Swing/JDBC single-process boundary | Does not support central multi-user collection, independent collectors, or server-side scopes | Introduce modular Java central service/API and keep desktop client free of direct production DB access |
| Unauthorized discovery/control | Scanning or firewall changes can disrupt networks | Written authorization, strict range/schedule allowlists, read-only integrations, human approval per action, audit and lab tests |
| Unsupported/incorrect protocol parser | Template misuse, timestamp or framing errors can create incorrect events while appearing healthy | Representative sanitized fixtures, malformed/boundary tests, explicit adapter qualification, unsupported state until validated, parser version/provenance |
| False-positive detections / premature ML | Operational overload and unsafe response; labels may be unavailable or poor | Initial deterministic rules only; source-specific evidence, precision/recall evaluation, human review; ML is future gated on labeled data, versioning and rollback |
| Data volume/retention | Flow/log data can rapidly exceed database/disk assumptions | Pilot rate survey, bounded queues, storage benchmarks, global expiry and verified deletion |
| Identity/topology ambiguity | Incorrect asset merges or falsely claimed physical links | Provenance, history, conflict review, explicit Unknown/Unverified state |
| Vendor diversity | Broad connector list is not feasible without real equipment target | Vendor-neutral adapters; pilot survey; connector compatibility/permission tests |
| Weak prototype authentication / stolen desktop token | Slow-hash, default password, UI-only visibility, or insecure refresh-token storage can permit account misuse | Native OIDC public-client + PKCE, system browser, OS token store, short sessions, revocation, server authorization, audited break-glass and token-theft tests |
| Audit alteration/failure | Evidence and accountability may be lost | Fail-visible audit pipeline, hash chain/checkpoints, external export, integrity verification |
| Retention versus investigations | No-hold policy can delete active case material | Clearly warn/export before expiry; confirm organization accepts no exception; test complete purge |
| Distributed collector compromise | Collectors handle sensitive data and credentials | Per-collector mTLS identity/scope, CA enrollment and rotation/revocation, OS hardening, bounded encrypted spool, signed upgrades |
| Unproven OS/runtime/upgrade support | Untested Java/OS packaging, certificate rotation or schema upgrades can strand deployments | Approve a narrow pilot platform matrix; test signed packages, upgrade/rollback, migrations, runtime security updates, restore and certificate rotation |
| Legacy code defects | Existing engine restart, graph matching, heaps, and detectors have known gaps | Regression and property tests; selectively reuse after audit |
| Over-large first release | Simultaneous all-domain integrations and ML can delay a reliable pilot | Deliver architecture-ready interfaces but phase live sources and make acceptance gates explicit |

## 2. Phased roadmap

### Phase 0 — Requirements and architecture approval

- Approve this requirements package and confirm the no-hold retention policy is
  acceptable to the target organization.
- Survey pilot network authorization, vendors, identity provider, log sources,
  jurisdiction, data residency, expected event rate, retention, and operators.
- Select central service/client/collector deployment boundary, storage strategy,
  integration protocols, and pilot measures.
- Output: approved architecture record, source authorization, data inventory,
  and measurable test plan.

### Phase 1 — Stabilize the local prototype

- Clearly distinguish simulation from real sources.
- Fix engine restart/lifecycle, detector threshold and eligibility bugs,
  graph/event correlation, stale alert heap state, timeline source association,
  and surfaced audit failures.
- Add unit tests around reusable DSA/detectors and dependency/build validation.
- Do not add unauthorized real network collection in this phase.
- Exit: repeatable build, regression suite, accurate demo labels and known
  limitations.

### Phase 2 — Secure central foundation

- Build one modular Java central service/API, schema migration strategy,
  desktop OIDC public-client + PKCE authentication, MFA/SSO mapping,
  least-privilege roles/scopes, audit integrity, secret handling, retention
  configuration, health endpoints, and deployment packaging.
- Keep current local mode available as a development/demo profile.
- Exit: authorization matrix and session revocation tests, audit-chain
  verification, migration/backup restore, retention purge, secure configuration,
  and modular API/persistence contract tests pass.

### Phase 3 — Inventory and protocol-qualified collectors

- Add manual/CSV asset management and conflict review.
- Enroll collectors; implement protocol adapters only against selected pilot
  exporter versions and sanitized fixtures. Implement template/sequence/loss/
  timestamp/sampling handling for IPFIX/NetFlow v9 and explicitly selected
  RFC 5424/RFC 3164 syslog profiles and transports.
- Implement bounded encrypted spool, batch commit-before-ack, idempotency,
  health and source provenance; add manual/CSV assets and selected read-only
  DHCP/DNS/topology sources.
- Configure and validate per-exporter delivery partitions and bounded worker
  pool from measured rate; qualify fairness, retry isolation and shutdown.
- Exit: each enabled adapter is explicitly qualified; restart/replay,
  malformed data, gaps, outage, backpressure, central backlog hard limits and
  spool age/size/expiry behavior pass; acknowledged work is recoverable and
  coverage gaps and asset conflicts are visible.

### Phase 4 — Initial rules and human-reviewed detection

- Implement deterministic flow rules only where exported fields support them;
  implement auth/DNS/device rules only after required log/inventory sources are
  qualified. Add indicator feed imports and traffic analytics.
- Integrate alert/incident workflows and rule evaluation.
- ML/behavior models remain future scope until labeled data and separate
  model-evaluation, versioning, drift and rollback approval exist.
- Exit: controlled source-specific scenarios and agreed precision/false-negative
  evaluation pass; findings identify source and rule version.

### Phase 5 — Forensics, reports, notifications, approvals

- Persist investigation activity/timeline, evidence integrity/access audit,
  role-filtered reports, scheduling, SMTP/SMS/webhooks, and response approval
  workflows.
- Add a firewall/NAC adapter only after pilot vendor selection and sandbox
  qualification.
- Exit: approved-action lifecycle, expiration/rollback behavior, delivery
  status, and audit evidence tested.

### Phase 6 — Pilot hardening and expansion

- Load/soak, security, failover, backup/restore, privacy, retention-purge,
  usability, and operator training.
- Validate the explicitly approved OS/runtime and signed package/update/
  rollback process; test certificate provisioning, rotation and revocation.
- Measure provisional asset, precision, availability and recovery targets.
- Add vendors/sites only after review of measured results and connector
  capability.
- Exit: written pilot acceptance, operational runbooks, known limitations, and
  approval to expand.

## 3. Decision gates and deferred decisions

- No network vendor is selected until candidate infrastructure is surveyed.
- No jurisdiction/compliance regime is assumed until the deployment context is
  known.
- 10,000 assets, 24-hour buffering, RPO 1h, RTO 4h, 99.5% availability, 95%
  inventory visibility, and 80% alert precision remain provisional targets.
- The 90-day retention value in the pasted proposal is not selected; each
  organization chooses one finite duration before production, with no exception
  at expiry.
- The product is Java-based and the installed Java desktop client is primary.
  Retain Swing by default; another Java desktop toolkit requires a documented
  evaluation. The central Java service framework remains a technical choice.
- Open formats, read-only integrations, and human-approved actions are
  preferred boundaries; any expansion of collection or control requires
  explicit authorization and review.
- Desktop OIDC access-token lifetime (proposed maximum 10 minutes), absolute
  session lifetime (proposed 8 hours), refresh-token policy and break-glass
  custody/MFA fallback require security-owner approval.
- Proposed pilot OS/runtime profile is Windows 11 x64 desktop plus Ubuntu
  Server 24.04 LTS central/collectors on Java 21 LTS; dependency compatibility,
  support lifecycle and packaging must be validated and approved before
  implementation.
- Confirm initial flow-export transports/exporter variants, Syslog RFC 5424/
  RFC 3164 profiles, TCP framing/timezone policy, template expiry defaults,
  spool fsync guarantees and overflow response with the actual pilot source
  owners.
- Confirm retention expiry clock (proposed: validated collector durable-capture
  time with central-receive fallback for invalid clock provenance), allowed
  clock skew, pilot storage technology, database/event-store topology,
  certificate CA and certificate enrollment/rotation process.
- Select pending event/byte/age and dead-letter limits, watermarks, per-source
  quotas, spool maximum age/bytes, worker/queue sizing, recovery throughput and
  operator response policies from measured source and pilot workloads.

## 4. Detailed phase entry, test, and exit gates

| Phase | Objective and affected modules | Dependencies / implementation boundary | Tests and completion evidence |
|---|---|---|---|
| 0 — Audit and architecture approval | Confirm source facts, Java desktop constraint, simulated-vs-real boundary, Java DSA qualification criteria, pilot data sources and authorization | No code changes. Current reference areas: `src/com/cybnexis`, `sql`, `build.xml`, and `docs/product`; deployment-specific facts require organization survey | Source-to-document traceability reviewed; written scope and network authorization; event-rate, retention, identity, vendor, jurisdiction and acceptance-measure survey plan approved |
| 1 — Stabilize local Java desktop prototype | Keep Swing demo usable; label simulation; correct restart, detector, heap, graph correlation, timeline, audit-error and bounded-state defects; add tests | Existing `com.cybnexis.detection`, `dsa`, `intelligence`, `forensics`, `service`, `db`, and `ui` areas. Requires repeatable Java 17-compatible build and test setup | Unit/regression tests for all listed defects and DSA contracts; simulation provenance verified; restart/stop and DB failure cases visible; repeatable build and demo regression pass |
| 2 — Secure Java service foundation | Define authenticated service boundary, persistence migrations, server-side authorization, audit, retention and operational health; preserve Java desktop as the only primary UI | New service/API modules are not present today; choose framework and names only after architecture approval. Desktop client must not access shared production DB directly | Authentication and role/scope matrix tests; migration upgrade/rollback; audit integrity; secret handling; retention purge and backup/restore demonstrated |
| 3 — Real passive telemetry and asset context | Add selected authorized flow/log adapters, normalized envelope, collector identity/health, manual/CSV inventory and source provenance | Requires survey, allow-listed devices/ranges, format/version fixtures, network owner approval, bounded storage budget. No full packet capture in initial release | Sanitized fixture replay; source/receive timestamps, deduplication, malformed-input quarantine, scope denial, queue capacity/backpressure, outage recovery and asset conflict tests pass |
| 4 — Java DSA-backed detection and topology | Connect qualified Java DSA components and rules to real normalized events; build provenance-backed logical topology and separately verified physical inventory | Depends on Phase 1 correctness and Phase 3 data quality. Reuse existing `dsa`, `detection`, `intelligence`, and graph UI only where explicit event IDs and bounded input are supported | Property/randomized DSA tests, event replay, duplicate/out-of-order inputs, detector boundary tests, graph provenance checks, known-positive/negative fixtures and measured workload results |
| 5 — Incident, evidence and approved response workflows | Persist case activity/evidence, deliver reports/notifications, and implement proposal/approval/execution lifecycle | Depends on durable identity, audit, incident state and a vendor-selected sandbox. No automatic disruptive blocking in initial release | End-to-end role, chain-of-custody, retention-expiry, proposer/approver separation, reject/expire/replay, sandbox execution result and rollback tests pass |
| 6 — Authorized pilot and production-readiness review | Package Java desktop, central Java service and authorized collectors; train operators; measure resilience, usability, load and security | Requires all prior exits, written network authorization, chosen deployment infrastructure, operational owner, support and recovery runbooks | Every item in [the production-readiness checklist](production-readiness-checklist.md) is evidenced or explicitly blocked; pilot acceptance signed; limitations, rollback and expansion decision recorded |

Phase completion is based on the stated evidence, not elapsed time or the
presence of a screen, class, design document, or simulated event.
