# CYBNEXIS — Batch 18 Reliability and Data Integrity Review

## Queue and overload behavior

Central event processing uses a bounded `ArrayBlockingQueue` and a fixed worker
pool. Saturation is reported and a scheduled dispatcher recovers claimable
database rows. Collector listeners use bounded per-source worker queues and
drop/reject counters. Queue drop and spool admission are distinguished.

Source-level risks:

- Central fixed retry backoff is 5 seconds regardless of attempt count.
- Collector health endpoints are optional and can be loopback-only or disabled.
- UDP loss remains permanent at network receive time if a datagram is dropped
  before durable spool admission.
- No source-specific rate limiter or fair scheduler is implemented in source.
- The central dispatcher can enqueue a newly inserted event or schedule the
  database recovery path; runtime ordering and duplicate task behavior need
  measured validation.

## Spool lifecycle

`EncryptedSpool` uses:

- AES-GCM 128-bit tag.
- 12-byte random nonce.
- 32-byte key.
- Temporary writes with `channel.force(true)`.
- Atomic move where supported.
- Directory locks and replay lock.
- Capacity across `.enc`, `.tmp` and `.corrupt` in tested design.
- Quarantine for malformed, temporary or GCM-corrupt records.
- Replay after startup and every 10 seconds.

Static gaps:

- Directory creation does not explicitly set private POSIX/Windows ACLs.
- NFS/SMB/cross-host power-loss guarantees are platform-dependent.
- `.corrupt` quarantine contents remain encrypted but no documented retention
  purge was found.
- Replay permanently removes a record only after a matching central ACK.
- No retention scheduler or spool-key escrow/recovery workflow exists in source.

## Atomic writes and acknowledgments

The spool writes and forces temporary content before atomic move. Central event
insertion includes event and processing row in a repository transaction.
Processing detection/alert/status updates use transaction templates. ACK
requires matching batch ID and checksum. These are sound static patterns, but
not runtime proof across crashes or database restart.

## Deduplication and transactions

- Event uniqueness is deployment/deduplication-key constrained.
- Detection uniqueness is `(event_id,rule_code)`.
- Incident-alert links are composite-keyed.
- Processing claim is a conditional state update with lease.
- Mark-processed updates processing and event rows and can detect inconsistency.
- Mark-retry reads attempt count and transitions by threshold.

Static risk:

- Alert repository has no DB unique `(detection_id)` constraint; source logic
  checks by detection ID and locks the detection row, so deployment database
  concurrency semantics require live validation.
- Alert/incident tables lack deployment scoping.
- No database uniqueness constraint enforces deployment isolation for alert,
  incident or link writes.

## Recovery and shutdown

Collector workers and scheduled spool replay are initialized per protocol.
`close` methods stop sockets/executors and health endpoints in protocol
listeners. Central dispatcher shuts down workers gracefully for up to 20 seconds.

Runtime gaps:

- No source-evidenced process-wide recovery journal for mid-batch central
  insertion plus ACK timing.
- Central partial batch acceptance is per event; duplicate and accepted counts
  are independently reported.
- Database outage and service restart behavior requires runtime evidence.
- Host power loss and directory-entry durability are not source-verifiable.

## Sequence and template reliability

IPFIX and NetFlow v9 have template caches and sequence trackers with bounds.
Stale templates expire and sequence gaps/duplicates are counters. Syslog has
UDP datagram size and queue bounds.

No source change should claim live parser correctness beyond static fixtures.
