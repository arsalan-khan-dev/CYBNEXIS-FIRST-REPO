# CYBNEXIS — Batch 18 API and Data Model Audit

## Central REST surface

| Route family | Methods | Authentication/authorization | Static assessment |
|---|---|---|---|
| `/api/v1/health/live`, `/ready` | GET | Public per security chain | Liveness public; readiness limited to database/config. |
| `/api/v1/me` | GET | Authenticated JWT | Good subject/role response. No X509 identity conflict handling. |
| `/api/v1/events/**` | POST/GET | Method-level EVENT_WRITE/READ; authenticated route | Batch and ID validation exist. Page limit 1-100. |
| `/api/v1/alerts/**` | GET/PATCH | ALERT_READ/WRITE | Repository lacks deployment scoping. |
| `/api/v1/incidents/**` | POST/GET/PATCH | INCIDENT_WRITE/READ | Repository lacks deployment scoping; cross-deployment alert link possible. |
| `/api/v1/audit-events` | GET | AUDIT_READ | Repository is deployment-scoped. |
| `/api/v1/collector/ipfix/batches` | POST | TLS/X509/application checks | Certificate CN/allowlist/deployment/event validation. |
| `/api/v1/collector/netflow-v9/batches` | POST | TLS/X509/application checks | Separate allowlist and event identity checks. |
| `/api/v1/collector/syslog/batches` | POST | TLS/X509/application checks | Separate allowlist and Syslog facility/severity/protocol checks. |

Other requested central routes not found: no dedicated detection or evidence
REST controller was identified. Detection results appear through events and
alerts, while evidence is mostly desktop/legacy. This is undocumented
incomplete central capability, not proof that it is unimplemented.

## Request validation

Record DTOs use Jakarta validation, batch limits and timestamp/payload checks.
Central event ingestion validates protocol, IPs/ports, provenance and payload
size. Collector routes additionally validate batch ID/checksum and event identity.

Static gaps:

- String fields can accept control characters in some text/metadata contexts;
  explicit Syslog and central payload limits reduce but do not eliminate risk.
- User/incident text validation is service/UI-level rather than a shared DTO
  schema in legacy code.
- Pagination uses cursor-style `before` IDs but no sort key other than descending ID.
- Error response consistency is centralized for some exceptions but some
  `ResponseStatusException` fields remain path-specific.
- OpenAPI documentation and formal API version compatibility policy were not
  found in source metadata.

## Data model consistency

Central migrations:

- V1 deployment identity.
- V2 alerts, incidents, links and audit.
- V3 events, processing, detections.
- V4 provenance fields and index.

The event, detection and audit models are deployment-aware. Alert and incident
models are not. This is the strongest data-model inconsistency.

Central page DTOs and desktop DTO classes are separately maintained. Field
names and enum representations were largely consistent in source, but no
shared schema generator or contract test suite replaces the duplicated types.

## Deduplication and idempotency

Event ingestion uses deployment-scoped and protocol-aware deduplication,
with a unique `(deployment_id,deduplication_key)` constraint and fallback legacy
key handling. Batch ACK includes batch ID/checksum. Detection insertion is
unique by `(event_id,rule_code)`. Alerts and processing use transaction/lock
patterns. Runtime duplicate behavior across concurrent instances is not
source-verifiable.

## Database constraints

V2-V4 add status/severity/provenance checks and foreign keys. Alert and incident
tables lack deployment_id and foreign key to service_deployment. Audit and events
include deployment identity. PostgreSQL/H2/MySQL mode differences are not a
MariaDB qualification finding on their own, but exact migration compatibility
remains unverified.
