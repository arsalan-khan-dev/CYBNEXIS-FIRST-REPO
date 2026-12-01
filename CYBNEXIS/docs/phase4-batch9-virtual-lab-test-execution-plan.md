# CYBNEXIS Batch 9 — Virtual Lab Test Execution Plan

**Status:** Planned; no tests in this plan were run. Execute only after the
owner gates in the [R17 plan](./phase4-batch9-r17-blocker-resolution-plan.md)
are approved. This plan qualifies a virtual software-exporter lab only; it
does not qualify physical-device compatibility or production readiness.

## Common preflight and evidence

Before each test window, record test ID, operator/approver, start/end time and
time zone, host/guest OS and build, Java/Maven and CYBNEXIS artifact hashes,
exporter versions/digests, protocol settings, source/collector/deployment
identity, DB version, test-data provenance, and evidence directory. Confirm
the host-only topology and no guest default route; inspect listener addresses;
verify no production/retained database or credentials are in use. Use
disposable lab database/spools and synthetic controlled traffic only.

Per scenario retain sanitized packet/template metadata (not private keys or
unnecessary payloads), collector logs/counters, spool before/after counts and
bytes, central receipt/ACK, DB event and processing references, detection and
alert IDs when produced, authorized API status, Swing view confirmation, and
redacted logs. Synchronize clocks. Keep timestamps in UTC and identify the
clock source. Remove secrets and unrelated host/user data from evidence.

Run one protocol at a time. Make no firewall, database schema, queue limit,
spool cap, retry policy or production setting change as part of this test
plan. Stop on unauthorized traffic, external reachability, certificate
identity mismatch, resource exhaustion, unexplained event loss, or any
contact with a non-lab service.

## Scenario plan

| ID | Scenario / procedure | Pass criteria (virtual lab only) | Status |
|---|---|---|---|
| V0 | **Readiness gate.** Owner approves host/subnet/software/source traffic, provenance meaning, supported MariaDB, test PKI/OIDC, event retention, limits and stop conditions. Verify hypervisor, RAM/disk, subnet non-conflict, guest isolation, loopback-only central/DB/OIDC, host-only-only source VM and approved listener binds. | All G0–G6 prerequisites evidenced; guest cannot reach physical/public destinations; collectors have no DB route/credentials. | BLOCKED |
| V1 | **IPFIX v10.** Start one approved softflowd/YAF/nProbe exporter. Generate only controlled traffic within the guest. Capture template/data datagrams, Observation Domain ID, standard IEs and refresh. Follow normalized event → encrypted spool → mTLS collector route → MariaDB rows → processing → authorized API → Swing. | Template is accepted before data; required addresses and selected optional IEs normalize correctly; source/Observation Domain and provenance are preserved; matching ACK follows durable acceptance; one event is persisted/read and visible in desktop. Complete workflow evidence required; no physical-device claim. | BLOCKED |
| V2 | **NetFlow v9.** Use the independent packaged NetFlow v9 executable. Capture v9 header, Template/Data FlowSets, Source ID, count and sequence values, template refresh and exporter restart behavior. Follow spool, central, DB and desktop as in V1. | Correct Source ID/template/data handling and normalized fields; no false IPFIX interpretation; durable ACK and authorized readback. A packaged smoke test alone is insufficient. | BLOCKED |
| V3 | **RFC 5424 Syslog/UDP.** Configure rsyslog with explicit RFC 5424 format to UDP 5514. Send controlled logs with hostname, app, procid, facility, severity, message and structured data. Capture datagram and follow parser/spool/mTLS/DB/API/Swing. | Supported fields and source identity persist; parser behavior for structured data, UTF-8, timestamp fallback and configured provenance is evidenced. Do not claim TCP/TLS or RFC 3164. A `logger` message is a software-generated lab source, not a device. | BLOCKED |
| V4 | **mTLS identity boundary.** For each collector route, submit with its trusted mapped identity; repeat with no client certificate, untrusted CA, expired/incorrect-EKU cert, unregistered identity and deployment/collector mismatch. | Only a registered identity for its matching route/deployment can ingest; invalid cases fail before persistence; certificate hostname verification is strict; no secrets appear in evidence. | BLOCKED |
| V5 | **OIDC permissions/readback.** Use public desktop client and PKCE S256 against the test issuer. Login as minimum reader and as authenticated non-reader; verify issuer/audience/signature/expiry, `/api/v1/me`, event/alert/incident retrieval, `EVENT_READ`, `DETECTION_READ` boundaries, cross-deployment denial and Swing navigation. | Reader sees only authorized deployment data; non-reader receives expected 401/403; no client secret; tokens never enter logs/evidence. | BLOCKED |
| V6 | **Detection and alert.** First inventory existing deterministic rules and select an event shape the rule actually matches. Do not create a rule or use ordinary traffic as a purported match. Use an already approved controlled virtual event. Verify persisted input, processing transition, exact rule result, alert transaction, provenance, API authorization and Swing event/alert inspection. | One existing deterministic rule matches; event, detection and alert IDs are traceable; alert persists transactionally; desktop user is authorized. If no rule matches, report NOT RUN/BLOCKED rather than fabricate an alert. Incident association remains manual unless policy is approved. | BLOCKED |
| V7 | **Collector/central restart and replay.** During an approved outage, accumulate a bounded number of encrypted spool entries. Stop/restart collector; restore central; verify replay and checksums. Separately restart central with durable queued processing and the same isolated DB. | No false ACK; pending entries survive process restart and replay after recovery; one logical event per identity; queued work completes without duplicate detection/alert. Capture before/after inventory, transitions and counts. | BLOCKED |
| V8 | **Temporary DB unavailability.** Use an owner-approved isolated DB interruption only. Submit through collector and verify no success ACK for uncommitted data; restore DB and observe retries/replay. | Failure is explicit and bounded; no silently acknowledged unpersisted data; recovery produces one persisted event and expected processing/alert state. | BLOCKED |
| V9 | **Duplicate delivery.** Replay the exact acknowledged/unacknowledged encrypted batch according to the test case; compare same-route duplicates and protocol-isolated identities after persistence. | Duplicate replay is acknowledged according to contract without duplicate logical record; different protocol namespace does not collide. Verify DB row counts and response. | BLOCKED |
| V10 | **Process termination during spool operations.** Only in disposable storage with owner approval. Terminate at approved admission/replay boundaries; restart with same test key and inspect integrity/recovery. | No corrupted accepted record is silently discarded; recoverable entries remain encrypted/readable; unrecoverable files are explicitly quarantined/reported; no limit is modified. | BLOCKED |
| V11 | **Cross-process spool and capacity boundary.** Use exact supported local filesystem, separate JVMs and existing configured cap; race concurrent writers and replay/ACK. Do not fill the host disk. | Existing cap is not exceeded; lock admission/replay semantics hold; failures are visible. Distinguish the prior Windows local-NTFS evidence from new target-host evidence. | BLOCKED |
| V12 | **Unauthorized API readback.** Test absent, invalid, expired, reader, non-reader, collector-only and cross-deployment credentials against event/detection/alert/incident APIs. | Correct authentication/permission status and no cross-deployment data disclosure; test with provider-issued lab identities. | BLOCKED |

## Protocol-specific sequence details

### IPFIX

1. Select the actual exporter and pin its version/source digest.
2. Record exporter address, Observation Domain ID, template IDs, template
   refresh interval and packet timestamps.
3. Generate bounded guest-only traffic; verify actual UDP packets and template
   contents in a short packet capture.
4. Confirm collector parser accepts the exact standard IE IDs/lengths and
   normalizes records; record unsupported/enterprise IEs without expecting
   them to be retained.
5. Follow the event through spool, authenticated central route, MariaDB,
   event processing, detection/alert if an existing rule matches, authorized
   readback and desktop investigation.

### NetFlow v9

Use the independent packaged `netflow-v9` artifact, not only Maven/IDE
classpath. Record Source ID, header Count, sequence, Template/Options/Data
FlowSets, template refresh, and behavior after exporter restart. Verify the
data template's supported field types and compare parsed datagram and
persisted event identity. Do not claim arbitrary vendor option/template
compatibility from the software exporter.

### Syslog

Use the approved `rsyslog` package and an explicit RFC 5424 template over UDP.
Capture source address and hostname and inspect facility/severity, message,
timestamp and structured data using sanitized test strings. Verify Syslog's
configured provenance explicitly. UDP loss behavior is not equivalent to
reliable TCP/TLS delivery.

## Virtual vs physical acceptance

Virtual source acceptance may establish that selected software-generated
wire-format packets/messages pass through the CYBNEXIS lab path. It does not
establish vendor/model/firmware interoperability, production traffic behavior,
physical network conditions, or readiness for pilot. Physical acceptance
requires an authorized device/exporter, owner-approved configuration/change,
isolated test path and separately timestamped evidence.

Do not label flow events `REAL` for a virtual source until the owner resolves
the current hardcoded flow provenance semantics. If a separate approved
implementation is required to represent virtual events as `SIMULATION`,
complete and validate that change before V1/V2.

## Result record template

For each scenario record: ID; status (PASS/PARTIAL/FAIL/BLOCKED/NOT RUN);
owner/approver; environment; host/guest and exact software versions; source
identity; protocol/transport; configuration revision; start/end UTC; exporter
and collector identity; event/processing/detection/alert references; expected
and actual result; spool/DB/API/UI evidence locations; counts for accepted,
rejected, persisted, processed, duplicate and dropped records; anomaly/stop
condition; and limitations. A scenario is PASS only if every required stage
in its stated workflow has evidence.
