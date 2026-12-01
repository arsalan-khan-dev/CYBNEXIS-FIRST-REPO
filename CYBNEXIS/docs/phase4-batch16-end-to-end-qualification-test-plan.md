# CYBNEXIS — Batch 16 End-to-End Qualification Test Plan

**Status:** NOT EXECUTED — blocked by infrastructure, identity and owner
approval prerequisites. This plan defines acceptance criteria only.

## Entry gates and common controls

Run only in an owner-authorized isolated lab after the gates in the
[resource decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md)
and [identity plan](./phase4-batch16-test-certificate-and-identity-plan.md)
are closed. Use a fresh disposable database/schema and separate encrypted
spool directories. Never use production or retained databases, credentials,
certificates, exporter sources or records. Keep REAL disabled. Collect
sanitized logs, event/batch IDs, certificate metadata, timestamps, counters,
database counts and spool state; exclude secrets/private keys and unrelated
host data.

Each scenario is independently executable and starts from a documented
snapshot/configuration. Execute one protocol at a time unless a separately
approved load scenario says otherwise. Stop on unexpected egress/listeners,
unauthorized source, memory/disk threshold breach, test/production identity
mix-up, secret exposure or any REAL record. Cleanup only the disposable lab
database, lab spool and lab credentials within approved retention; do not
stop or remove pre-existing host services.

## Scenario acceptance matrix

| # | Scenario | Prerequisites | Expected outcome / pass criteria | Evidence to retain | Cleanup boundary |
|---:|---|---|---|---|---|
| 1 | IPFIX simulated exporter → collector → central → MariaDB | Approved host/network/DB; IPFIX source version and Observation Domain registered; `lab-ipfix-01` cert/route; SIMULATION policy; source allowlist; test event fixture. | Templates/data parse; collector persists encrypted batch then delivers over HTTPS/mTLS; central authorizes IPFIX and writes one SIMULATION event to the disposable DB. | Generator/source/version and OD; redacted packet/template summary; batch/checksum/ack; event ID/provenance; DB row/count; TLS result. | Remove only run-scoped IPFIX rows and its lab spool after evidence retention. |
| 2 | NetFlow v9 simulated exporter → collector → central → MariaDB | Same gates; NetFlow v9 source version and Source ID registered; `lab-netflow-v9-01` certificate/route. | Template/data sequence parses; authorized batch is acknowledged; one SIMULATION event persists; no IPFIX/Syslog permission is used. | Source/Source ID, template/data summary, batch/checksum/ack, event ID, protocol/provenance, DB count. | Remove only run-scoped NetFlow rows and spool. |
| 3 | Syslog simulated source → collector → central → MariaDB | Same gates; RFC 5424 source/hostname registered; `lab-syslog-01` certificate/route; approved test message. | Valid RFC 5424 datagram parses and persists as SIMULATION; redaction/field limits behave as configured. | Sanitized raw fixture, sender label/address, parsed fields, batch/ack, event ID and DB count. | Remove only run-scoped Syslog rows and spool. |
| 4 | Collector mTLS success and negative certificates | Approved test CA, server/client certs, truststores, hostname/SAN and isolated endpoint. | Valid trusted client with correct hostname succeeds. Missing, untrusted or expired client certificate and wrong server hostname fail closed; no HTTP fallback or protected-route acceptance occurs. | Redacted certificate metadata, handshake/HTTP result, central audit/log outcome, proof of no accepted DB row for negative cases. | Revoke/remove only test certificates/trust entries under PKI procedure; preserve no private key in evidence. |
| 5 | Collector identity and protocol authorization failures | Empty-by-default lab allowlists plus individually registered test identities; authenticated central endpoint. | Wrong certificate-to-collector ID, wrong deployment, unauthorized protocol and unregistered identity are rejected; no event is persisted. Cross-protocol identity does not authorize another route. | Test identity labels, route, HTTP status, sanitized central authorization logs and before/after DB counts. | Delete only test allowlist/registration entries after evidence capture. |
| 6 | Detection execution and alert creation | Disposable DB and deterministic rule fixture that is documented to match; authorized event ingestion and processing worker. | One eligible synthetic event reaches processing; expected detection and one linked alert commit; failed transaction/retry does not leave a success-shaped partial result. | Event/detection/alert IDs, rule/result, processing status transitions, DB transaction/count evidence and logs. | Delete only run-scoped event/detection/alert relationships using approved cleanup. |
| 7 | Desktop OIDC authentication and event/alert readback | Approved HTTPS nonproduction issuer, public PKCE client, test CA trust, one reader and one no-read account, fixture events/alerts. | Reader authenticates and reads only authorized lab events/alerts. No-read account is denied. Desktop has no DB credentials/direct DB route; logout/token expiry is handled without insecure fallback. | Sanitized issuer/client IDs, redacted auth result, role, API status and displayed record IDs; no tokens. | Revoke test sessions and remove only test users/records under identity/data-owner process. |
| 8 | Duplicate telemetry and idempotent processing | One valid synthetic event and collector batch identity; disposable DB; processing/alert rules available. | Replay the same batch/event produces duplicate acknowledgement or deduplication behavior without duplicate logical event, detection or alert. | Original/replay batch IDs, checksum, ACK, event/detection/alert counts and status history. | Remove only replay-run data/spool after preserving evidence. |
| 9 | Temporary central-service outage and spool replay | Encrypted spool configured; approved means to stop/restart only the lab central process; no firewall changes; bounded test batch. | During outage, records remain encrypted and pending; collector reports retryable failure and does not switch to HTTP. After central recovery, replay is acknowledged and spool drains without loss or duplicate logical records. | Spool counts/bytes before/during/after, service timestamps, retry logs, ACKs and DB counts. | Restore only lab central process; remove run-scoped spool and DB rows after evidence retention. |
| 10 | Restart and recovery behavior | Disposable DB snapshot; independent collector spool; documented process ownership and restart/stop order. | Restart one lab collector and central under controlled procedure; pending spool records recover and retry; processing leases/retries converge without loss, duplicate event or unauthorized exposure. | Before/after spool and DB counts, process/service logs, processing states, recovery durations and integrity results. | Stop only lab-owned processes and restore only the disposable DB/spool snapshot. |
| 11 | Unauthorized source and invalid telemetry rejection | Source allowlist configured; malformed/boundary fixtures reviewed; isolated source network; source generator approved. | Unregistered source and malformed/oversize/invalid protocol telemetry are rejected or counted as specified; no unauthorized event reaches DB; listener remains bounded and available. | Sanitized test fixture, source labels, counters/logs, response/batch disposition, DB before/after counts and resource observations. | Remove only test counters/rows/spool; do not alter host firewall or other sources. |
| 12 | Provenance enforcement and historical-record preservation | Lab SIMULATION policy, central/collector REAL rejection tests, disposable DB created from approved clean baseline; retention approval. | Virtual/generated events persist only as SIMULATION; unverifiable origin remains UNKNOWN; collector and central reject REAL independently. Before/after comparison confirms no production/historical database was opened or changed. | Provenance fields, positive/negative outcomes, DB identity and baseline/final counts for disposable DB, audit evidence. | Destroy only approved disposable lab data after retention. No production/historical cleanup is permitted. |

## Completion criteria

Record PASS/FAIL/NOT RUN for every scenario; an unexecuted prerequisite is
BLOCKED, never PASS. Qualification requires all required protocol, identity,
database, recovery and desktop scenarios to pass in the approved environment,
plus independent review of sanitized evidence and cleanup. Even a successful
virtual lab validates software-generated sources only; it does not qualify
physical exporter identity or production deployment.
