# CYBNEXIS Existing System Audit

**Audit basis:** read-only review of the available `CYBNEXIS` source, SQL,
project configuration, and documentation. No feature is considered implemented
only because documentation says so.

## Executive summary

The imported project is an academic Java Swing desktop demonstration backed by
one MySQL database. Its live-looking network activity is generated in-process
by `EventGenerator`; there is no real packet/flow collection, device discovery,
agent, web/API server, or infrastructure-control integration. It contains
useful educational DSA implementations and working persistence/UI workflows for
some security records, but it is not a deployable network monitoring platform.

The source is present and compiled directly with Java 17 during the prior
session. The application previously initialized against a locally installed
MySQL instance and opened its UI. Apache Ant was not available on the inspected
machine, and no test source files or test suite were found.

## Feature verification

| Area | Verified current implementation | Status and limitations |
|---|---|---|
| Application architecture | One-process Java Swing UI; UI, service, repository, DSA packages | **Implemented as a demo.** Java desktop source exists; there is no server/API boundary or multi-user remote service. |
| Network monitoring | Scenario-driven `EventGenerator` creates synthetic `NetworkEvent`s | **Simulated only.** No packet capture, IPFIX/NetFlow receiver, syslog, sensor, or collector. |
| Device discovery/inventory | IP reputation records exist | **Missing for asset inventory.** No device/asset entity, MAC, hostname, owner, site, VLAN, or discovery-source inventory. |
| Topology | `CyberGraph`, `AttackGraphBuilder`, and Java2D graph screen | **Partial/demo.** Graph is built from stored event/detection lists; it is not physical topology. Builder pairs detections and events by list index, although independently queried lists are not guaranteed to correspond. Shared-port association is a heuristic, not verified connectivity. |
| Traffic/bandwidth analytics | Event/detection counts and recent lists | **Missing.** No flow volume, byte counters, interface utilization, capacity, or historical traffic analytics. |
| Detection | Brute force, port scan, DDoS-like rate, SQL signature, suspicious IP status, fixed access-policy rules | **Implemented for synthetic events; needs improvement.** No ingestion from real telemetry, configurable policy service, model, or validation suite. Some rules are simplistic; e.g., port-scan detector counts ports without restricting to TCP probes. |
| Behavioral/ML analytics | None found | **Missing.** |
| Threat intelligence | Local IP reputation record and heuristic score service | **Partial.** No external feed ingestion/provider connector. `ThreatScoringService` exists but is not called by the detection engine and scores are not written through the `threat_scores` table. |
| Alerts | Database-backed alert lifecycle, screen, and custom heaps | **Partial.** Alert status changes do not maintain/remove the in-memory heaps, so heap views can become stale. |
| Incidents | Create, update status, link alerts through repository/service/UI | **Partial.** No assignment/authorization policy layer or complete auditable workflow. Timeline evidence is not assembled with associated network events in the UI. |
| Response | Simulated IP blocklist, undo stack, history | **Simulation only.** No firewall/NAC/OS control. Undo history is in memory and does not survive restart. |
| Forensics | Text/event evidence file, SHA-256 integrity check, in-memory investigation-step stack | **Partial.** Steps are not persisted; timeline UI loads evidence but passes an empty network-event list; read-only file flag is not a tamper-proof chain of custody. |
| Identity and authorization | Login uses MySQL users; `ADMIN`/`ANALYST` role; UI hides admin tabs | **Partial / security improvement required.** Privileged service methods generally accept a performer but do not enforce role checks. `AppSession.isAnalyst()` means any logged-in user. No SSO/MFA or site scopes. |
| Passwords and secrets | Legacy SHA-256 compatibility and PBKDF2 modern password storage | **Needs migration.** Legacy passwords require a forced unique-password migration. Configuration stores database credentials outside source by environment; no embedded default credential is used. |
| Audit | Audit model/repository/logger and admin UI | **Partial.** Some events are logged, but not every security-sensitive action; repository catches write errors and continues. No append-only protection, hash chain, external export integration, or reliable failed-login audit. |
| Reporting | CSV helpers and reflective OpenPDF/text report generator | **Partial/disconnected.** The inspected UI does not expose a report workflow; no scheduler. CSV escaping does not neutralize spreadsheet formulas. PDF summary does not provide the full report catalogue. |
| Database | MySQL schema includes users, events, IP records, detections, scores, alerts, incidents, evidence, blocklist/history, audit | **Partial.** No asset/site/collector/integration/approval/retention model. Inline `REFERENCES` declarations are present, but no explicit table-level `FOREIGN KEY` constraints were found. No migration/version strategy. |
| DSA | Custom linked list, queue, stack, heaps, BST, trie, graph, BFS/DFS, merge sort, sliding window | **Implemented as source; correctness/performance not systematically tested.** Java collections are also used for non-DSA workflows. No custom HashMap or standalone general searching suite was found; graph/detector code uses `java.util.HashMap`. The unbalanced BST can degrade to O(n); recursive all-path enumeration can grow exponentially. See the source-verified structure-by-structure assessment in the DSA plan. |
| Build/dependencies | `build.xml`, NetBeans metadata, Java 17 target; MySQL and OpenPDF JARs present in the inspected workspace | **Build configuration exists.** Ant was unavailable during prior verification. NetBeans metadata references bcprov, but that JAR was not present in the inspected `lib` folder. No checked-in test tree was found. |
| Retention, backup, recovery | None found in the application | **Missing.** No retention scheduler, secure purge verification, backup/restore flow, or RPO/RTO measurement. |

## Important implementation findings

1. `DetectionEngine.stop()` shuts down a final, single-use scheduler. Calling
   `start()` after `stop()` attempts to schedule on a terminated executor and
   raises `RejectedExecutionException`. This was observed in the prior run.
2. Network-event persistence failures are logged and event processing
   continues; alert/detection operations do not form one transaction.
3. `PortScanDetector` does not enforce its documented TCP-probe condition.
   `DDoSDetector` maintains a global window but only fires for a
   single-source threshold; the configured global threshold is not used.
4. `ThreatScoringService` owns in-memory heap/BST state but has no observed
   caller in the source tree. No observed code persists threat-score rows.
5. `GraphAnalysisPanel` independently loads recent detections and events;
   `AttackGraphBuilder` associates them positionally, which can create
   incorrect event relationships.
6. `TimelineBuilder` holds investigation steps only in memory. The forensics
   screen builds timelines with no network events.
7. The local `BlocklistService` is a simulated data workflow, not an enforcement
   mechanism; its undo stack is ephemeral.
8. The `DatabaseManager` pool is a simple fixed `BlockingQueue` of JDBC
   connections with no validation/replacement policy beyond checking `isClosed`.
   It has no shutdown lifecycle. SQL-script execution logs statement errors
   and continues, which can leave a partially initialized schema.

## Documentation mismatches

- `docs/memory.md` marks all project phases complete, while the implementation
  plan contains unchecked placeholders and several documented classes (for
  example, `TopBar`, `HistoricalAnalytics`, `AlertManager`, report dialogs) are
  absent.
- Documentation says service-layer role enforcement exists; the inspected
  services do not consistently enforce it.
- Documentation describes a threat scorer/manager pipeline, but the actual
  `DetectionEngine` calls detectors and `AlertService` directly.
- The README says all tables are created automatically. The schema contains
  some relationship declarations but lacks explicit foreign-key constraints,
  and script errors are non-fatal.
- Project documents describe live monitoring broadly but explicitly state
  events are simulated; no real collection implementation exists.

## Not verified

- No original PRD/SRS or requirements beyond the supplied project documents was
  found.
- No automated unit, integration, or end-to-end tests were found or executed.
- The earlier local MySQL run verified a demo startup, not production
  resilience, detection accuracy, network compatibility, or data-security
  controls.
- No target organization equipment, vendors, jurisdiction, legal requirements,
  or load profile has been surveyed.
