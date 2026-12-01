# CYBNEXIS PRD and Software Requirements Specification

## 1. Product statement

CYBNEXIS is to become an organization-operated Network Security Monitoring and
Management Platform for observing authorized network metadata and approved
security/infrastructure logs, maintaining asset and topology context, helping
teams investigate potential threats, and coordinating explicitly approved
response actions.

The platform must never imply that simulated events are real network
observations, that an inferred relationship is a confirmed physical link, or
that a proposed firewall/NAC action succeeded before the integration confirms
it. It is not an unrestricted packet-interception or credential-collection
tool.

## 2. Audience and operating model

Industry-neutral, initially prioritized for universities and medium-sized
organizations with centralized IT/network administration. Primary daily users
are network administrators and security analysts. Other personas are platform
administrators, incident responders, IT helpdesk, managers, and read-only
auditors.

The product remains a Java desktop application. The installed Java desktop
client is the primary management console; retain and evolve the existing Swing
application unless a documented evaluation selects another Java desktop
toolkit. For production it connects to an organization-isolated Java central
service with authorized collectors. The current development/demo phase may run
locally; this does not make the prototype a production collector or central
service. A browser-based primary UI is out of scope.

## 3. Product priorities

1. **Centralized network visibility:** device inventory, ownership and
   criticality, authorized discovery, logical and physical topology, health.
2. **Security monitoring:** flow metadata and phased log integrations,
   explainable rule and behavior detections, human-reviewed alerts.
3. **Investigation and controlled response:** incident workflow, evidence
   integrity, timelines, response proposals, human-approved firewall/NAC
   actions.

Reliability and accuracy take priority over a wide but incomplete integration
catalogue.

## 4. Current versus proposed

| Capability | Current verified state | Proposed target |
|---|---|---|
| UI | Java Swing desktop prototype | Java desktop client (Swing retained by default) as the primary operator console |
| Runtime | Single local process + JDBC/MySQL | Java central on-premises service and database; authorized collectors |
| Network data | Generated event scenarios | Proposed IPFIX/NetFlow v9 adapters after exporter fixture qualification; no packet-content capture in the initial release |
| Logs | None ingested | Proposed RFC 5424 syslog first, constrained RFC 3164 compatibility; formats/transports remain unimplemented until qualified |
| Assets | IP reputation table | Full asset inventory, ownership, business criticality, identity history |
| Discovery | None | Passive sources and read-only integrations; bounded, approved active discovery |
| Topology | Heuristic graph from demo event/detection data | Logical observed communication and verified physical topology kept distinct |
| Detection | Six rule detectors over generated events | Initial deterministic flow rules and later source-dependent log rules; behavioral/ML is future-only and requires labeled-data validation |
| Threat intelligence | Local reputation table | Curated feed ingestion using open formats/CSV; outbound lookups opt-in |
| Alerts/incidents | Partial database workflows | Multi-role, scoped, auditable operational workflows |
| Response | Simulated blocklist only | Proposal and per-action human approval; vendor adapters selected after survey |
| Forensics | SHA-256 file integrity and partial timeline | Persisted case evidence and timeline with audit/retention behavior |
| Identity | Local Admin/Analyst; salted SHA-256 | SSO+MFA and break-glass local admin; backend-enforced least privilege and site scope |
| Reports | Helpers disconnected from UI | Role-filtered scheduled/on-demand PDF/CSV reports |
| Retention/recovery | Not found | Finite global organization-set retention; automatic expiry; backup/restore requirements |

## 5. Software Requirements Specification (SRS)

The following requirements define the proposed product behavior. They are
requirements, not claims about the existing application. External integrations
and provisional thresholds are explicitly identified so they can be verified
against an approved pilot.

### 5.1 Functional requirements

### FR-01 Organization and sites

- The first deployment serves one organization; organization data is isolated.
- Model multiple sites/campuses, buildings/floors, network segments/VLANs, and
  WAN/VPN relationships.
- Support hierarchical access scopes: organization, site, building, segment,
  assigned assets, and incidents. Enforce scope on the service/API layer.
- Plan for 1–20 sites per pilot deployment as a **provisional** baseline,
  extensible beyond that after load testing.

### FR-02 Inventory and discovery

- Maintain asset ID, hostname, IP/MAC when known, device type/manufacturer/
  model/serial, owner, department, business criticality/classification, site/
  location, tag, OS/version when authorized, VLAN, switch/AP association when
  verified, discovery source, first/last seen, status, approval, notes, assignee,
  and last-reviewed time.
- Support manual registration and validated CSV import first; support passive
  flow observation and phased DHCP/DNS/directory/read-only infrastructure
  sources.
- Do not merge assets solely because IP or MAC matches. Detect conflicting
  identity changes and propose reviewed merges while retaining history.
- Active discovery must be disabled until an authorized administrator
  approves ranges, method, schedule, and limits. Show status/results and audit
  approval and execution. Never scan unrestricted ranges.

### FR-03 Topology and health

- Provide a logical graph of observed device/service communication and clearly
  distinguish observations from confirmed infrastructure links.
- Provide physical hierarchy:
  organization → site → building → floor → network device → interface/port →
  connected device.
- Obtain physical links from authorized read-only SNMP/LLDP/CDP/controller
  integrations or manually annotated/imported data. Unverified links remain
  labeled **Unknown/Unverified**.
- Suggested refresh baselines: flow relationships on arrival; health every
  1–5 minutes; physical topology every 5–15 minutes. Treat these as configurable
  starting values subject to device-safety tests.
- Display collector and integration health, data delay, and last successful
  observation.

### FR-04 Flow and log ingestion

- Design a central ingestion service with optional independently deployed
  collectors and import from existing collectors.
- Design IPFIX and NetFlow v9 adapters as the initial flow protocol targets;
  neither is currently implemented or supported. Support is claimed only after
  representative exporter fixtures and the protocol qualification gate pass.
  sFlow is a later candidate.
- Support a vendor-neutral normalized event schema while preserving source and
  ingestion metadata.
- Design RFC 5424 syslog first, with constrained RFC 3164 compatibility;
  explicitly configured UDP/TCP/TLS transport and framing must be qualified
  per source. These are proposed, not implemented. Secure APIs, JSON/CSV
  imports, and authorized Windows/Linux collection are later candidates.
  Initial source priority: network equipment,
  firewalls, DNS/DHCP, Linux/Windows, authentication, and VPN. EDR/SIEM/WAF/
  cloud/NAC are later or pilot-dependent.
- All collectors authenticate to the central service and communicate over
  encrypted channels. Bound local buffering and report health.
- Retain the current event generator as a separate development/demo/test mode.
  Every generated record must remain visibly and persistently marked as
  simulated. Production configuration must not ingest simulated records into
  real-source views or silently combine the two modes; deliberate mixed test
  datasets must be explicitly labeled and isolated from production.
- Flow metadata is the default; private communication content and credentials
  are out of scope.

### FR-05 Analytics and detection

- Analytics should include top talkers/communicators, service/application only
  where reliably identified, bandwidth and trends, spikes, segment/site
  comparisons, inbound/outbound trends, and interface utilization where
  infrastructure counters exist.
- Provide filters for site, time, device, IP, protocol, application, and
  segment. Treat internal identifiers as sensitive.
- Initial flow-only rules may cover unusually high flow/byte/packet rates,
  top-talkers and threshold-based spikes, distinct destination-port scanning
  candidates, known-indicator matches, and deviations from explicit
  administrator-defined source/destination/segment policies. Flow records
  describe exporter-reported aggregates; they do not prove packet-level
  activity or intent. Record the input fields, window, rule version and
  limitations for every finding.
- Repeated authentication failures require supported authentication/security
  logs. Suspicious domain/DNS behavior requires DNS logs or a source that
  exports domain data. Unknown-device claims require an asset source of truth
  such as approved DHCP/DNS/inventory feeds. Cross-segment rules require
  trusted segment mapping. Exposed-service findings require authorized
  inventory/configuration or approved discovery. Do not infer these facts from
  generic flow records alone.
- Authorized administrators/security managers can manage rule scope,
  thresholds, severity, enablement, test/simulation, versions, and audit
  history. High-impact rule changes require approval.
- Initial release uses deterministic, explainable rules and curated indicator
  matches only. Behavioral/ML detection is a future capability, not an
  existing or initial-release claim. It requires an approved use case,
  representative labeled training/holdout data, bias/false-positive review,
  model versioning, reproducible evaluation, monitored drift, rollback and
  human review before promotion. Confidence remains separate from severity
  and is not proof of an attack.
- Capture analyst dispositions (true/false positive, benign, needs
  investigation, duplicate) and rationale. Do not retrain production models
  automatically from unreviewed feedback.
- Only validated initial rules can produce pilot alerts. Any later model must
  separately pass model-readiness, validation, false-positive and safe-default
  release gates before it can enter the alert workflow.

### FR-06 Threat intelligence

- Manage indicator value/type, feed/source, reliability, confidence,
  classification, first/last seen, expiry, status, related cases, analyst
  notes, and false-positive correction history.
- Support approved open feeds such as STIX/TAXII or MISP-compatible sources
  and CSV import, with provider choices based on deployment surveys.
- Expired indicators stop matching unless revalidated.
- External lookups are off by default and require per-provider enablement/
  approval, disclosure, request logging/history, and data-sharing policy.

### FR-07 Alerts, incidents, evidence

- Alerts support severity, state, assignment, scope, provenance, review,
  correlation, and permitted exports.
- Incidents support creation, assignment, investigation, linked alerts,
  resolution, closure, notes, and auditable state changes.
- Preserve evidence metadata, original file/source, integrity hash, collector,
  timestamp, incident, access history, and timeline relationships.
- Verify evidence integrity and clearly state that a hash alone does not prove
  authenticity or legal admissibility.
- Timelines should include associated events and evidence, not merely UI-local
  session steps.

### FR-08 Controlled response and access control

- Allow proposals for temporary IP blocks, firewall rule changes, quarantine/
  NAC isolation, investigation, and manual remediation.
- Require human approval for each individual network-control action. Apply
  role- and impact-based approvals; two-person approval is the recommended
  baseline for high-impact actions. The proposer cannot bypass policy.
- Temporary actions expire by default. Permanent blocks require privileged
  approval and justification. Critical asset exclusions are visible and
  audited; exclusions never silently stop monitoring.
- Use an existing NAC/EDR integration where available. Do not claim quarantine
  or a firewall change succeeded until confirmed by the target integration.

### FR-09 Users, audit, notifications, reports

- Initial built-in roles: platform/organization administrator, network
  administrator, security analyst, incident responder, IT helpdesk, manager,
  read-only auditor. Custom roles are deferred.
- Use organization SSO with MFA through a native OIDC public-client
  Authorization Code + PKCE flow in the system browser; do not embed a client
  secret. SAML, if required, is brokered by the central identity layer. Protect
  refresh tokens using the OS credential store, enforce server-side scopes,
  and provide a restricted audited break-glass account.
- Audit sign-ins/failures, user and role changes, configuration, discovery,
  integration, sensitive access, exports, alert/incident/evidence operations,
  action proposals/approvals/results, retention, and deletion.
- Audit data is append-only/tamper-evident and exportable to an external
  logging/SIEM platform. Use a verifiable cryptographic chain or equivalent.
- Support email, SMS, and approved chat/webhooks using provider-neutral
  adapters. Support severity/category/site/team/status routing, on-call,
  escalation, retries, quiet hours, history, and delivery status. Do not send
  packet payloads or unnecessary sensitive details.
- Reports: daily operations, network health, inventory, alerts, incidents,
  threat intelligence, management, audit/compliance, integration health.
  Provide role-filtered PDF/CSV on demand and scheduled.

### FR-10 Retention and operations

- Require a finite global retention duration chosen by each organization before
  production; no unlimited option.
- Apply it to all stored platform data. Expiry has no user, case, investigation,
  or legal-hold exception.
- Warn before expiry, allow authorized exports, but do not let exports extend
  the platform's expiry.
- Purge applicable data and controlled copies/indexes automatically; record
  auditable, verifiable deletion.
- Provide self-health alerts for collector disconnect/queue/delay, integration
  authentication/API failure, database/storage pressure, backup/restore
  failures, expired feeds, unavailable services, and certificate expiry.

### 5.2 Non-functional requirements

- **Authorization:** deny by default; enforce user role and resource/site scope
  on the backend, not only in UI navigation.
- **Privacy/security:** encryption in transit and at rest; managed secrets;
  minimum necessary metadata; configurable identifier masking; data residency
  awareness; audited exports and external sharing.
- **Reliability:** bounded collector queue, backpressure, retries, idempotent
  ingestion, durable collector spool, commit-before-ack, integrity validation,
  explicit loss/sequence-gap health status, tested restart/restore. UDP sources
  cannot provide end-to-end backpressure or recover records lost before
  collector receipt.
- **Backlog control:** pending-record, pending-byte, age, spool, per-collector,
  and worker limits are finite, observable, and derived from measured workload.
  At capacity, reject/defer before acknowledgement; never discard an
  acknowledged event to make room.
- **Maintainability:** modular source adapters, normalized event contract,
  versioned APIs/schema, documented integration permissions and compatibility.
- **Observability:** metrics/logs/health for ingestion lag, rates, failures,
  queue/storage, integrations, and security-sensitive actions.
- **Usability/accessibility:** desktop/laptop-oriented professional UI,
  readable tables/charts, consistent severity indicators and clear
  investigation workflow. English initially; design for localization.
- **Scalability:** provisional pilot planning baseline of up to 10,000 assets,
  multiple sites and collectors. This is not a capacity claim.
- **Retention:** finite global policy and mandatory purge as specified above.

## 6. Provisional pilot acceptance criteria

Targets below are proposed measurable goals, not current product results or
guaranteed capacity:

- At least 95% of assets in an agreed authorized pilot scope represented,
  measured against an agreed source of truth; conflicts are surfaced.
- Configured data sources ingest consistently; delay and missing sources are
  visible.
- Each protocol/source is listed as supported only after its representative
  fixtures, malformed/boundary input, loss/reorder, restart, timestamp,
  sampling/framing, dedupe and performance tests pass. Until then it remains
  unqualified and cannot be enabled in production.
- For acknowledged collector batches, central durable commit is verified
  before acknowledgement; replay after collector/service/database restart
  yields no duplicate normalized events or detections. Queue/spool overflow,
  UDP sequence gaps, malformed input, and unrecoverable loss produce visible
  alerts and reconciliable records.
- At least 80% alert precision after an agreed tuning period, measured on a
  labeled test/pilot set; false negatives and false positives are documented.
- Initial rule findings expose the required source fields and limitations;
  no ML detection is a release dependency or claim. Any future model requires
  separately approved labeled-data criteria, versioning and rollback tests.
- Desktop OIDC/PKCE sign-in, MFA, token storage, expiry, logout/revocation,
  server-side authorization and break-glass recovery pass negative and
  integration tests.
- Incident investigation, evidence verification, and approval workflows pass
  end-to-end tests.
- Unauthorized scopes/actions are denied; sensitive operations are auditable.
- Tamper-evidence can be independently verified.
- 99.5% pilot availability excluding agreed maintenance/dependencies is a
  provisional target requiring an agreed measurement window.
- Backup restore, collector outage/recovery, and retention purge are tested.

The pilot plan must define denominators, observation windows, data sources,
maintenance exclusions, and test fixtures before scoring these criteria.

## 7. Implementation acceptance criteria by module

These are proposed release gates. A module remains unqualified until its
evidence is recorded; architecture text or the existence of a UI/class does not
count as completion.

| Module | Required acceptance evidence |
|---|---|
| IPFIX / NetFlow v9 | For every declared exporter/version/transport, fixture and boundary suites cover template isolation/refresh/expiry/withdrawal, malformed and incomplete records, sequence gaps/reorder/reset/wrap, timestamps/uptime, sampling, duplicate replay and resource limits. Health reports unknown templates and possible UDP loss. The adapter is not advertised as supported before these tests pass. |
| Syslog | Each declared RFC 5424 or constrained RFC 3164 profile and UDP/TCP/TLS framing has sanitized fixtures for timestamps/timezones, structured data, malformed/oversized/truncated input, encoding, transport restart and redacted diagnostics. Receipt is not represented as durable commit unless the central acknowledgement contract has completed. |
| Collector durability | Crash injection before/after spool write, central transaction commit, ACK transfer and spool deletion proves that batches are never removed before matching durable ACK. Restart replay is idempotent; disk/queue limits and drops/gaps are visible; spool integrity and expiry are checked. |
| Central Java service | One deployable modular service owns database access and migrations. Internal module/API contract tests prove authorization, transactional commit-before-ACK, inbox/outbox replay, duplicate suppression, restart recovery, observability and migration/restore behavior. No production DB credentials exist in the desktop or collector. |
| Desktop identity | Test IdP proves system-browser OIDC Authorization Code + PKCE, MFA policy, state/nonce/issuer/audience validation, no embedded secret, OS token-store behavior, access/refresh expiration, logout/revocation, denied scopes and break-glass alert/review. |
| Initial detection | Deterministic flow rules pass labeled, source-specific positive/negative fixtures with measured false positives/negatives and provenance. Auth, DNS, inventory and segment detections remain disabled unless their required source is qualified. No ML capability is claimed in this release. |
| Deployment and recovery | Approved OS/JRE matrix is tested with signed installers/packages, install/upgrade/rollback, certificate enrollment/rotation/revocation, service restart, backup restore, storage headroom, retention purge, and operator health alerts. |

Any later behavioral/ML release requires a separate acceptance decision covering
authorized labeled-data provenance, label quality, independent holdout
evaluation, model version and feature lineage, drift monitoring, human review,
rollback, and category-specific error tolerances.
