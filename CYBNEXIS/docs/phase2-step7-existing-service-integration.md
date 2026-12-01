# Phase 2 Step 7: Existing Service Integration

**Status:** Implemented and tested for incidents, alert workflow operations,
and deployment-scoped audit events. Other desktop services remain separately
owned or deferred.

## Integration assessment

| Existing area | Assessment | Step 7 decision |
|---|---|---|
| Incident lifecycle and linking | Reuse domain rules, but remove desktop `User`/JDBC coupling | Adapted |
| Alert lifecycle | Reuse status/severity concepts; remove Swing-owned heaps | Adapted |
| Audit records | Existing repository is direct JDBC and swallows some errors | Replaced by transactional central audit repository |
| User identity | Desktop passwords and `ADMIN`/`ANALYST` are local credentials | Deferred; OIDC subject/role mapping remains authoritative |
| Evidence metadata/files | Desktop evidence writes to local filesystem and is not centrally owned | Deferred; metadata and storage design remain future work |
| Detection engine | Simulated, stateful and not owner-safe for HTTP threads | Deferred to event-processing/detection integration |
| Simulation engine | Explicitly desktop-local and synthetic | Remains in Swing |
| DSA implementations | Useful, but state ownership/concurrency must be redesigned | Preserved; not moved into HTTP services |
| Blocklist | Simulated desktop response workflow | Remains desktop-specific |

## Implemented persistence

Flyway `V2__incident_alert_audit.sql` adds:

- `central_alerts`
- `central_incidents`
- `central_incident_alert_links`
- `central_audit_events`

The tables use explicit primary keys, foreign keys for incident-alert links,
unique composite link identity, status/severity constraints, and indexes for
keyset pagination. Audit events reference the deployment identity marker and
are always read within the trusted deployment context.

No legacy table or data is imported. Central table names are distinct from the
desktop schema and the legacy Swing database is not accessed.

## API inventory

| Method | Path | Permission |
|---|---|---|
| GET | `/api/v1/incidents` | `INCIDENT_READ` |
| POST | `/api/v1/incidents` | `INCIDENT_WRITE` |
| GET | `/api/v1/incidents/{id}` | `INCIDENT_READ` |
| PATCH | `/api/v1/incidents/{id}/status` | `INCIDENT_WRITE` |
| POST | `/api/v1/incidents/{incidentId}/alerts` | `INCIDENT_WRITE` |
| GET | `/api/v1/alerts` | `ALERT_READ` |
| GET | `/api/v1/alerts/{id}` | `ALERT_READ` |
| PATCH | `/api/v1/alerts/{id}/status` | `ALERT_WRITE` |
| GET | `/api/v1/audit-events` | `AUDIT_READ` |

Lists use bounded keyset pagination with `limit` (1-100) and `before`.
All mutation endpoints require a validated JWT when OIDC is enabled and use
method-level permission checks. OIDC disabled remains fail-closed.

## State rules

Incidents:

- `OPEN` -> `INVESTIGATING` or `CLOSED`
- `INVESTIGATING` -> `RESOLVED` or `CLOSED`
- `RESOLVED` -> `CLOSED`
- `CLOSED` is terminal
- resolved/closed operations require resolution notes

Alerts:

- `NEW` -> `ACKNOWLEDGED` or `CLOSED`
- `ACKNOWLEDGED` -> `CLOSED`
- `LINKED` -> `CLOSED`
- `CLOSED` is terminal
- linking an alert atomically creates the incident link and changes the alert
  to `LINKED`

## Audit and transaction behavior

Incident creation, incident status changes, incident-alert linking, and alert
status changes append an audit event in the same Spring transaction as the
business mutation. Link duplicates fail transactionally. Audit queries are
filtered by the trusted deployment context and no audit mutation API exists.

Audit records contain opaque OIDC subjects where available, an actor name,
action, target, detail, correlation ID, deployment ID, and timestamp. Secrets
and raw tokens are not stored.

## Desktop boundary

The Swing application, `build.xml`, and legacy database schema remain
unchanged. The desktop continues to own local simulation and local workflows.
Future desktop REST migration can call these endpoints using bearer access
tokens and must not receive central database credentials.

## Deferred functionality

- User provisioning and local central-user storage
- Desktop OIDC Authorization Code + PKCE client migration
- Central evidence file storage and integrity verification
- Detection and event-processing pipelines
- Real collectors
- Network scanning and firewall/blocklist automation
- Tamper-evident audit chaining

## Validation

- Baseline suite before implementation: 59 tests, 0 failures/errors,
  6 MySQL Testcontainers tests skipped.
- After implementation:
  `mvn test` passed **66 tests, 0 failures, 0 errors, 6 skipped**.
- `mvn clean package` passed **66 tests, 0 failures, 0 errors, 6 skipped**
  and produced `target/cybnexis-central-service-0.1.0-SNAPSHOT.jar`.
- Packaged JAR smoke test with the `dev` profile on port 18100:
  liveness and readiness returned HTTP 200 with database `UP`; V1 and V2
  both applied successfully; unauthenticated `GET /api/v1/incidents`
  returned HTTP 401 with the standard API error body.
- The six skipped tests are MySQL 8.4.4 Testcontainers tests; Docker is
  unavailable, so MySQL runtime compatibility remains unverified.
- H2 2.3.232 verified V1/V2 migrations and domain integration.
- Apache Ant remains unavailable; no desktop build or source change was
  executed or made.
