# CYBNEXIS Deployment and Scalability Strategy

## Proposed pilot platform profile (requires approval)

The project has only been verified as Java 17-compatible source and a Swing
prototype; no operating-system support matrix, installer, signed update
channel, or production service package has been validated.

Recommended pilot baseline for review:

| Runtime | Proposed baseline | Packaging / lifecycle |
|---|---|---|
| Desktop client | Windows 11 x64; Java 21 LTS-compatible application | Signed per-user or per-machine installer bundling a tested Java runtime via a Java desktop packaging tool such as `jpackage`; no separately installed JVM prerequisite |
| Central service | Ubuntu Server 24.04 LTS x64; Java 21 LTS | Signed/versioned system package and `systemd` service; run as dedicated non-login account with explicit resource limits |
| Site collector | Ubuntu Server 24.04 LTS x64; same qualified Java runtime as central | Signed/versioned package and `systemd` service; site-local config, protected spool directory and bounded disk quota |

This is a proposed pilot target, **not an existing supported platform
statement**. Confirm that existing dependencies and Swing behavior pass Java 21
and selected OS tests before adopting it. If that migration is not acceptable,
select a supported Java 17 distribution and document its vendor/security
support lifecycle. Linux distribution, CPU architectures, Windows packaging
and any additional OS support remain approval decisions; do not claim support
for untested combinations.

## 1. Deployment phases

### Current local development/demo

- Run the existing Swing app locally with its configured local database.
- Keep generated events explicitly labeled **simulated**.
- This mode validates the prototype UI and some persistence workflows only.
- Do not connect this mode to real networks or present it as a collector.

### Organization pilot

- Install a central service and storage on organization-controlled
  on-premises infrastructure.
- Install the desktop client on authorized operator workstations.
- Deploy one or more scoped collectors near authorized sites/network sources.
- Enable only integrations and discovery ranges approved for that pilot.
- External cloud services are optional; local monitoring should continue during
  temporary internet loss if the on-prem service remains available.

### Later deployment options

Private-cloud or hybrid hosting may be evaluated after the on-premises pilot.
Public cloud and shared multi-tenant hosting are not in the initial deployment
scope and require separate privacy, residency, threat-model and architecture
approval.

## 2. Collector operations

- Each collector is independently installable, authenticated, scoped to a site
  and configured data sources, and centrally revocable.
- Provision an individual collector identity from an organization-controlled
  CA or central enrollment workflow. Enrollment credentials are single-use,
  short-lived, scope-bound and delivered out-of-band; they are not stored in
  images or shared across collectors.
- Use mutual TLS with unique collector certificates. Store private keys in an
  OS-protected keystore with least-privilege file/service access. Define
  overlapping certificate rotation, expiry alerts, revocation and lost-host
  recovery before rollout; never make revocation depend only on certificate
  expiry.
- Protect configuration and credentials; communicate over encrypted,
  authenticated channels.
- Normalize/validate data at the edge where appropriate; retain origin/version
  metadata.
- Use a persistent encrypted spool with a configured hard byte limit and
  maximum spool age. Both values are selected from measured traffic, required
  outage duration, available disk, the organization's retention period and
  recovery objective; the 24-hour buffer remains only a provisional planning
  example, not a default or guarantee.
- Each spool record has immutable collector capture time, source/event IDs,
  batch ID, checksum, schema/config version, expiry, delivery status and
  acknowledgement proof. Encrypt spool files with per-collector data keys
  protected by an OS keystore/organization key service; rotate keys by
  envelope-encrypting data keys so rotation does not require rewriting
  unacknowledged records. Define lost-key recovery before pilot; do not silently
  delete data on key failure.
- During central outage, keep appending only within age/byte limits; retry with
  bounded backoff and jitter while preserving batch IDs. Alert on outage,
  oldest age, bytes, remaining capacity and projected exhaustion.
- At spool high-water, warn and apply a configured safe policy. At hard limit
  or maximum age, set `CAPACITY_EXHAUSTED` or `DELIVERY_STALLED`; stop admitting
  records to the spool if necessary, retain unexpired unacknowledged batches,
  report source drops/sequence gaps and raise a critical operator alert. UDP
  input cannot be paused, so packet/socket loss may be unavoidable and must be
  visible. No unacknowledged batch is silently evicted to free space.
- An unacknowledged batch reaching its operational age limit remains visible
  in an expired/stalled state and requires operator resolution (restore
  connectivity, export/replay if still within global expiry, or record
  explicit loss). At the mandatory global data expiry, purge it regardless of
  ACK status; emit a deletion/data-gap audit record with batch IDs/counts and
  reason, without retaining payload or identifiers beyond the audit retention
  deadline. No operator can extend global retention.
- Configure bounded worker task queues, retry/backoff, backpressure,
  deduplication, checksums and explicit failure states. Spool is the durable
  authority; in-memory work scheduling can always be rebuilt from it.
- Report connected/disconnected, last-seen, queue size, ingestion delay,
  processing errors, protocol sequence gaps/drops, version, spool health and
  credential/certificate health.
- Do not install endpoint agents unless an organization authorizes a defined
  endpoint telemetry need.

## 3. Central service and storage

- Central service is the source of truth for organization configuration,
  identity, inventory, alerts/incidents, approvals, audit, and retention.
- Desktop client accesses server APIs and not the production database.
- Use a transactional relational store for control-plane/workflow entities.
- Select high-volume event storage only after flow/log rate and retention
  survey. Evaluate partitioning, compression, time-series/columnar indexing,
  and query patterns before committing to a technology.
- Keep evidence/object files separate from database metadata where appropriate;
  maintain hash and access records.
- Monitor storage growth, index growth, ingestion lag, and purge progress.
- Run one modular Java service deployment initially. Modules share a process
  and communicate through Java interfaces; repositories and migrations belong
  to the central service. Add separate services only where measured isolation
  or scaling needs justify operating them independently.
- Do not let the desktop or collectors access central production databases
  directly. Keep separate database accounts and least-privilege filesystem
  paths for service, backup, and operations.

## 4. Packaging, configuration, updates, and certificates

- Package desktop, central service and collector as distinct signed artifacts
  with version, checksum, release notes, supported upgrade path and rollback
  procedure. Test reproducible build inputs and dependency inventories.
- Desktop upgrades are explicitly verified and user/admin controlled; no
  unsigned or silent self-updater. Central/collector upgrades are staged,
  health-checked and coordinated for API/schema compatibility. Back up
  configuration/data before migrations; support rollback or a documented
  forward-recovery path.
- Separate dev/demo, test and production configuration. Production configuration
  must not enable simulation, demo credentials, permissive TLS or default
  passwords. Validate and audit config changes; keep secrets in OS/service
  credential stores, not source or ordinary properties files.
- Central service certificates are issued by the organization-approved CA;
  monitor expiry, rotate with an overlap period and protect private keys.
  Collector certificates are per-device, scoped, revocable and rotated without
  losing the local spool. Desktop trusts only approved service identities and
  validates certificates normally; no trust-all mode.
- Provide service health, startup/shutdown, log rotation, disk limits, clock
  synchronization requirements, and operator-visible version/config status.
- Emit structured, access-controlled logs with secrets and sensitive message
  bodies redacted by default. Export metrics for accepted/rejected records,
  per-exporter sequence gaps, malformed messages, spool bytes/oldest age,
  durable ACK latency, retry/deduplication counts, database/storage pressure,
  certificate expiry and retention purge. Health endpoints distinguish
  process liveness from readiness to accept/acknowledge durable batches; do
  not expose diagnostic endpoints publicly.

## 5. Storage sizing, acknowledgement, and durable recovery

- Survey average/peak flow records per second, burst profile, average encoded
  bytes per record, exporter sampling, syslog volume, metadata/index overhead,
  compression ratio, database replication/backups, selected retention, query
  concurrency, and longest expected service outage.
- Calculate a baseline:
  `daily_ingest_bytes = records_per_second × average_stored_bytes × 86,400`.
  Estimate retained primary capacity as daily bytes × finite retention days,
  then add measured indexes, replicas, database overhead, free-space headroom,
  backup copies and growth contingency. Validate using actual replay/load tests,
  not this estimate alone.
- Size each collector spool from measured peak bytes/sec × required outage
  duration, plus filesystem/manifest overhead and reserve. The 24-hour target
  is provisional. Set hard maximum disk quotas and alert thresholds.
- Follow the durable acknowledgement contract in
  [the system architecture](system-architecture.md): collector deletes a batch
  only after a matching central durable-commit acknowledgement. Retry uses the
  same batch/record IDs; central deduplication makes replay safe. UDP loss
  before collector persistence remains possible and must be reported.
- Alert on database storage exhaustion, spool high-water/overflow, oldest
  unacknowledged age, retry exhaustion, sequence gaps, and unreconciled batch
  manifests. No component may acknowledge data merely because it entered a
  volatile queue.

## 6. Provisional capacity and reliability baselines

The approved planning document suggests:

- Up to 10,000 assets per pilot deployment, multiple sites and collectors.
- Up to 24 hours of normal collector buffering.
- Daily full backup with more frequent incremental/log backups where supported.
- Provisional RPO 1 hour and RTO 4 hours.
- Provisional pilot availability goal 99.5% excluding agreed maintenance and
  external dependencies.

These are **not guaranteed values**. Before sizing, collect estimated and peak
records/second, flow sampling/export behavior, event size, bytes/day,
retention duration, concurrent operators, query/report load, and outage
duration. Validate through load, soak, and recovery tests on the chosen
hardware/storage.

## 7. Backup, recovery, and continuity

- Encrypt backups, control keys separately, monitor completion, and verify
  checksums.
- Restore to an isolated environment periodically; a successful backup job is
  not proof of recoverability.
- Document service/database/collector restore order and credential/certificate
  recovery.
- Back up central database, event storage, configuration, signing/audit keys
  under separate custody, and evidence/object storage consistently. Exclude
  transient in-memory DSA state; rebuild it from durable pending work and
  retained source records.
- Restore central persistence first, validate migrations/checksums/audit
  integrity, then start ingestion workers; reconnect collectors and replay
  unacknowledged batches using idempotent IDs. Verify duplicate counts and
  sequence gaps after recovery.
- Define RPO/RTO per pilot after cost and workload review.
- During central disconnection, collector queues remain bounded and encrypted;
  recovery must be idempotent. Internet-dependent lookups/notifications may be
  unavailable and must show degraded status.

## 8. Retention and deletion

- Organization administrator must set one finite global retention duration
  before production; no unlimited option.
- No legal/investigation hold extends platform retention. The selected policy
  applies consistently to telemetry, workflow data, evidence, indexes, logs,
  and platform-controlled copies.
- Give configurable pre-expiry warnings (suggested 30 days, 7 days, 24 hours)
  and permission-controlled export. Export does not extend source expiry.
- Expiry jobs must delete/irreversibly purge data and controlled indexes/
  replicas, record outcomes, and alert on incomplete purge.
- Distinguish the storage layers while applying the same mandatory finite
  policy:
  - **Collector spool:** expiry is anchored to the collector's first durable
    capture time (clock-synchronized and accompanied by clock-quality
    metadata); a separate maximum spool age may expire sooner. No unacknowledged
    record is silently deleted at the operational age limit. At absolute
    global expiry, deletion is mandatory and a bounded audit/data-gap record is
    emitted.
  - **Central durable ingestion:** `expires_at` is set once from a validated
    capture-time anchor plus the configured global duration, and copied from
    the spool. If capture time is missing or outside allowed clock skew, use
    the central durable receive time, flag degraded timestamp quality, and
    alert; do not trust a collector-supplied future timestamp.
  - **Processed events and deduplication/work records:** inherit the source
    event's immutable expiry so replay state does not outlive the event. Derived
    records are purged no later than their source; if they have an independent
    creation timestamp, they still obey the same global duration.
  - **Security alerts/incidents/evidence:** use the same configured finite
    global duration, with no case/legal-hold extension. Case relationships do
    not block event expiry; purge dangling references safely and record the
    outcome.
  - **Audit records:** apply the same finite retention duration and ensure
    tamper-evidence/checkpoints do not become an undeclared permanent copy.
- Preserve `expires_at` and capture/receive clock provenance through retries,
  processing, exports under platform control and projections; replay cannot
  reset or extend an event's retention clock.
- Define how backups age out under the same retention requirement; never imply
  deletion is complete while recoverable controlled copies remain beyond
  policy.

## 9. Rollout checklist

1. Survey devices, vendors, supported exports/APIs, sites, address ranges, and
   data owners.
2. Establish written authorization, approved scopes, privacy review, and
   applicable law/data-residency requirements.
3. Estimate load/retention/storage and decide pilot hardware.
4. Configure SSO/MFA, break-glass controls, roles/scopes, certificates, secrets,
   backup, and audit export.
5. Deploy collectors in observe-only mode, validate data quality and health.
6. Tune qualified deterministic rules on authorized data; require human review.
   Consider behavioral/ML models only after the separate labeled-data,
   evaluation, versioning and rollback gate is approved.
7. Enable response proposals; exercise approval and sandbox integrations.
8. Permit production actions only after specific integration and rollback
   gates are approved and tested.
9. Review pilot acceptance measures and known limitations before expansion.
