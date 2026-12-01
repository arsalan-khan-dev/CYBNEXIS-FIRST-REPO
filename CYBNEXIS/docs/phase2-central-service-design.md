# CYBNEXIS Phase 2 Central Service Detailed Design

**Status: Approved design; central-service Steps 3-7 implemented**

## 1. Target architecture

CYBNEXIS Phase 2 remains a modular monolith:

```text
Java Swing desktop -> HTTPS REST API -> Spring Boot modular monolith
                                          |
                                          +-> security/identity
                                          +-> organization context
                                          +-> users and authorization
                                          +-> events and normalization
                                          +-> detection and alerts
                                          +-> incidents and evidence
                                          +-> audit and reporting
                                          +-> bounded worker executors
                                          |
                                          +-> Flyway-controlled MySQL-compatible database
                                          +-> evidence/object storage
                                          +-> health and metrics
```

The desktop remains the primary UI. Simulated events stay inside the desktop
or in an explicitly separate simulation package and must never be presented as
real telemetry. Future collectors communicate with the service through an
authenticated ingestion API, but Phase 2 implements no protocol adapters.

The central service owns database credentials and all server-side authorization.
The desktop never receives central database credentials.

## 2. Maven module structure

Recommended repository structure:

```text
cybnexis/
  desktop/                         Existing Ant project, kept unchanged
  central-service/
    pom.xml
    src/main/java/com/cybnexis/service/
      CybnexisServiceApplication.java
      api/
        v1/
      auth/
      organization/
      user/
      event/
      detection/
      alert/
      incident/
      evidence/
      audit/
      config/
      health/
    src/main/resources/
      application.yml
      db/migration/
    src/test/java/
  shared/
    pom.xml
    src/main/java/com/cybnexis/
      model/
      dsa/
      detection/rules/
      util/
  pom.xml                          Maven reactor parent
```

The shared module contains only stable domain types and verified reusable logic.
It must not depend on Swing or Spring. Custom DSA implementations remain in
Java and move behind explicit ownership/thread-safety interfaces. Repositories
and JDBC configuration remain outside the shared module.

The Maven parent manages Java 21, dependency versions, test plugins, checkstyle,
coverage, packaging and Docker-image configuration. The desktop Ant build remains
independent and continues to compile its existing source tree.

## 3. Spring Boot structure

Package responsibilities:

- `api.v1`: versioned REST controllers and DTO-only request/response types.
- `auth`: OIDC verification, token/session mapping and break-glass integration.
- `organization`: deployment identity and server-derived organization context.
- `user`: users, roles and access scopes.
- `event`: normalized ingestion contracts and duplicate handling.
- `detection`: rule orchestration and detection worker boundaries.
- `alert`, `incident`, `evidence`: workflow services.
- `audit`: append/verification/audit query operations.
- `config`: external configuration and secrets.
- `health`: liveness/readiness and dependency health.

Recommended Spring dependencies:

- Spring Web
- Spring Security with OAuth2 Resource Server
- Spring JDBC
- Flyway
- MySQL Connector/J
- Validation
- Actuator
- Micrometer
- Testcontainers for integration tests

## 4. API architecture

Use URI versioning with `/api/v1`. JSON contracts use DTO classes, never entity
objects or repository implementations. All service endpoints require a bearer
access token except explicitly configured health endpoints.

Suggested initial endpoints:

```text
GET  /api/v1/health/live
GET  /api/v1/health/ready
GET  /api/v1/me

POST /api/v1/events
GET  /api/v1/events
GET  /api/v1/events/{eventId}

GET  /api/v1/detections
GET  /api/v1/alerts
PATCH /api/v1/alerts/{alertId}/status
POST /api/v1/alerts/{alertId}/incidents

POST /api/v1/incidents
GET  /api/v1/incidents
PATCH /api/v1/incidents/{incidentId}

POST /api/v1/incidents/{incidentId}/evidence
GET  /api/v1/incidents/{incidentId}/evidence
POST /api/v1/evidence/{evidenceId}/verification

GET  /api/v1/users
POST /api/v1/users
PATCH /api/v1/users/{userId}/status

GET  /api/v1/audit-events
```

Collector-facing ingestion is a separate `/api/v1/collector/batches` contract
and is not implemented in Phase 2. Phase 2 may define the contract and DTOs
without protocol listeners or collectors.

API requirements:

- Server-generated pagination: `limit` and cursor or keyset pagination.
- Request sizes, query limits and rate limits are configured.
- Each request has a generated or validated `X-Correlation-Id`.
- UTC timestamps use ISO-8601 with offset.
- Sensitive fields are excluded from logs and error responses.
- Invalid enum, identifier, timestamp and body data is rejected before mutation.
- Every mutation records an audit event.
- Every organization-scoped query derives organization context server-side.

Error response:

```json
{
  "error": {
    "code": "RESOURCE_CONFLICT",
    "message": "The request could not be completed.",
    "correlationId": "uuid",
    "timestamp": "2026-01-01T00:00:00Z",
    "details": []
  }
}
```

## 5. Authentication and authorization

### Step 4 implementation status

The central-service security chain is stateless and fail-closed. It permits
only `GET /api/v1/health/live` and `GET /api/v1/health/ready`; all other routes
are denied until explicitly authorized per operation. Anonymous requests
receive 401 and authenticated requests to unapproved routes receive 403. HTTP
Basic, form login, logout, and Spring Boot's generated default user are
disabled. No real authentication provider is configured in this step. Test-only
mock identities exercise method authorization through an isolated test chain;
they are not runtime credentials.

The service defines the approved central role and permission vocabulary and a
least-privilege role-to-permission policy. Authorization consumes only an
already-authenticated server-side `Authentication`; it does not parse role or
permission headers, query parameters, or request bodies. Method security is
enabled for protected operation methods. Security denials produce safe
correlation-aware API errors and structured decision logs via an audit hook;
durable security/audit persistence is not implemented yet.

### Step 5 implementation status

The central service now has optional OAuth2 Resource Server authentication
using Spring Security's Nimbus JWT decoder. It verifies signatures against the
configured HTTPS JWK Set endpoint, the configured HTTPS issuer, API audience,
token timestamps, and required `sub` and `exp` claims. Roles are mapped
from one configured claim (default `groups`) only after token validation.
Exact known CYBNEXIS role names map to authorities; unknown values grant no
role. Deployment context remains sourced exclusively from Step 4 server
configuration.

`GET /api/v1/me` is the only currently authenticated API operation and returns
the opaque subject plus mapped internal roles. OIDC is disabled by default;
when disabled, `/me` remains unavailable and other non-health endpoints remain
denied by default. When enabled, issuer and JWK Set endpoints must use HTTPS
and an audience is required. No real identity provider is configured in this
repository. Automated JWT tests use a test-only generated RSA key and decoder;
remote JWK retrieval and provider integration are not verified.

The service is only a resource server; it does not initiate authorization code
flows. PKCE S256, state and nonce validation, desktop callback validation,
authorization-code exchange, OS credential-store token storage, refresh,
revocation and logout remain desktop-client work. No Swing code has been
modified.

The remainder of this section describes the approved target design; it is not
a claim that the desktop OIDC client or its complete flow is implemented.

The desktop uses OIDC Authorization Code with PKCE S256. The desktop registers
as a public OAuth client and has no production client secret. It generates
`state`, `nonce`, and PKCE verifier; validates issuer, audience, signature,
nonce, state and redirect; and sends the access token as bearer authentication.

The OS credential store is used for refresh tokens where available. Access
tokens remain memory-only and are short-lived. On logout, the desktop removes
memory and stored refresh credentials and attempts server and provider
revocation. Remote revocation is retried on reconnect.

The central service validates tokens on every request, resolves local user and
organization mappings, and loads roles/scopes from its database. Desktop
claims never decide organization or authorization.

Initial server roles are:

- `PLATFORM_ADMIN`
- `NETWORK_ADMIN`
- `SECURITY_ANALYST`
- `INCIDENT_RESPONDER`
- `READ_ONLY_AUDITOR`

Authorization uses role plus organization/site/asset scope. It is evaluated in
Spring method security and repeated in service methods; UI hiding is never
authoritative.

Break-glass uses a separately disabled local identity and recovery workflow.
It is not a desktop-only bypass, requires an organization-controlled credential,
causes immediate audit and alert, and remains revocable.

## 6. Organization/deployment context

Each organization receives a separate deployment. The service loads its
organization/deployment ID from signed identity configuration or a protected
database registration record, never from a client request.

For the Step 4 initial deployment, the trusted ID is sourced from validated
`cybnexis.deployment.id` configuration; the production profile requires
`CYBNEXIS_DEPLOYMENT_ID`. The accepted ID format is 1-64 ASCII letters, digits,
periods, underscores, or hyphens. Missing or invalid production configuration
prevents startup. Development and test use the explicit `local-dev` default.

An ordered request filter creates an immutable request context from this
configured deployment ID and the request correlation ID. It stores the context
as a servlet-request attribute and removes it in `finally`. The organization
context provider requires an active request and trusted attribute; missing
context fails closed. `X-Organization-ID` and other client input are ignored
for identity selection. Context is not exposed by health responses. The next
identity integration step must bind a validated user to this deployment
context before any domain operation is enabled.

Add organization context to server authentication, repository queries and audit
records. Recommended server mechanism:

```text
validated token -> local identity -> deployment binding ->
OrganizationContext containing organizationId and allowed scopes
```

Store organization ID on tenant-owned records and use composite indexes. Reject
missing or mismatched context before persistence. Cross-organization lookup is
never implemented as a valid API operation.

## 7. Database and Flyway migration

Flyway is authoritative for the central-service schema. The desktop database
is a separate system with its own 12-table MySQL schema and legacy
`DatabaseManager` initialization; it is not a migration baseline or a central
service datasource.

### Step 6 implementation status

The central service now has HikariCP-backed Spring JDBC, profile-specific
datasources, Flyway validation/migration, and a preflight that refuses any
nonempty schema without Flyway history before Flyway can create its history
table. `clean` and automatic baseline are disabled. The only application
table in V1 is `service_deployment`, which stores the configured deployment
identity and last successful startup verification. The service verifies this
identity before completing startup. Each organization must use a separate
central-service database; the database boundary itself provides deployment
isolation, so tenant IDs are not duplicated on this one-row table.

No user, role, event, incident, evidence, or audit tables are added: current
authentication maps roles from validated token claims and no domain persistence
or durable audit operation exists yet. The initial table has a primary key and
unique deployment ID, but no foreign key is appropriate until a real related
entity is introduced. Step 6 transaction behavior is confined to the
deployment identity verification update.

The initial versioned migration is:

```text
V1__deployment_database_identity.sql
```

It is safe only for a newly provisioned empty central-service schema. An
untracked existing schema is rejected without baseline or modification.
Further domain migrations belong to the relevant later implementation steps;
the prior proposal to make V1 preserve the Swing schema is withdrawn.

Migration principles:

- Add nullable columns before backfills.
- Add indexes before constraints where rollout requires.
- Add foreign keys only after orphan cleanup.
- Keep each organization in a separate database/deployment.
- Do not use `DROP COLUMN`, table replacement or destructive cleanup.
- Do not baseline an unknown schema.
- Require a backup and verified recovery plan before production upgrades.
- Prefer forward-fix migrations; MySQL DDL failure may not be transactionally
  reversible.

Required migration verification:

- Flyway checksum/version validation.
- Exactly one deployment marker exists and matches trusted service config.
- A nonempty schema without Flyway history remains unchanged and is rejected.
- Repeat startup does not rerun an already successful migration.
- Integration tests run against an isolated migrated database.

Future event/domain migrations must additionally verify their own row counts,
foreign keys, organization ownership, duplicate handling, and simulation
provenance; those data transformations are not part of Step 6.

## 8. Existing repository and service integration

The desktop repositories may remain initially behind Swing. Server modules
should reuse:

- `UserService`
- `IncidentService`
- `EvidenceService`
- `AlertService`
- Detection rule classes
- Domain models
- Custom DSA implementations

Before reuse, create a separate shared module boundary and remove dependencies
on Swing, singleton session state and direct database singletons. Repositories
become constructor-injected JDBC components and require a transaction/organization
context.

Detection engine ownership:

- The DSA detector state is owned by one processing worker.
- The engine is not accessed concurrently from HTTP threads.
- Heaps are synchronized or replaced by an owner-owned bounded priority view.
- Queue capacity and rejection policy are explicit.
- Detector state is rebuildable; database work records are durable authority.

## 9. Transaction boundaries

One database transaction owns each atomic business operation. Examples:

- batch acceptance: capacity check, batch, normalized events, deduplication,
  processing work and capacity accounting;
- alert acknowledgement: state update plus audit event;
- incident-alert link: relationship and alert status;
- incident resolution: incident state and audit event;
- evidence registration: evidence metadata and audit event;
- role change: user role/scopes and audit event.

Audit writes must commit in the same transaction as the protected business
operation. If that would violate acceptable database volume, use a transactional
outbox and explicitly mark audit delivery, not silently swallow failures.

No acknowledged event or completed API mutation is dependent on a volatile
queue or outbox memory state.

## 10. Event ingestion foundation

Phase 2 defines normalized contracts and durable database work, but no protocol
adapters. A normalized event includes:

- stable source event key;
- normalized source/destination;
- protocol and event type;
- occurred and received timestamps;
- source integration and collector reference;
- simulation/real provenance;
- schema and normalization version;
- data-quality metadata;
- organization and site scope.

Admission:

1. Validate token, organization and batch shape.
2. Check batch size, count and byte limits.
3. Start one transaction.
4. Find or insert the collector batch.
5. Insert deduplication keys and new normalized events.
6. Create processing work once.
7. Commit.
8. Return the committed or duplicate result.

This provides at-least-once network delivery and idempotent logical ingestion.
It does not claim exactly-once network delivery.

In-memory processing queues are bounded. Saturation applies backpressure and
returns `429` or `503` without ACK. Durable processing work remains recoverable.
Workers use transactional leases, bounded attempts and dead-letter state.

## 11. Health and operations

Expose:

- `/api/v1/health/live`: process liveness.
- `/api/v1/health/ready`: database, migration and degraded ingestion status.

Readiness must fail for database outage or active schema incompatibility.
Metrics include:

- API latency and status codes.
- database pool and transaction latency.
- pending event/work counts and bytes.
- oldest pending age.
- retry and dead-letter count.
- queue depth and worker utilization.
- duplicate batch and event count.
- audit write failures.
- certificate and token configuration errors.

Logs are structured JSON, redacted, correlation-ID-aware and operationally
access-controlled. Secrets are not logged.

## 12. Configuration and TLS

Configuration separates environment, deployment and secret values:

```text
CYBNEXIS_DATABASE_URL
CYBNEXIS_DATABASE_USERNAME
CYBNEXIS_DATABASE_PASSWORD
CYBNEXIS_OIDC_ISSUER
CYBNEXIS_OIDC_AUDIENCE
CYBNEXIS_DEPLOYMENT_ID
CYBNEXIS_TLS_KEYSTORE
CYBNEXIS_TLS_KEYSTORE_PASSWORD
```

Secrets come from environment variables or an approved secret store, never source,
properties files or the desktop JAR. Local development may use TLS-disabled loopback,
but remote deployments require TLS.

The service package runs on Java 21 with a dedicated account, bounded heap,
bounded database pool and systemd supervision.

## 13. Testing architecture

Test levels:

- Unit: DTO validation, authorization policies, detector logic and DSA rules.
- Spring slice: controllers, security filters and JDBC repositories.
- Integration: Flyway migrations and real isolated MariaDB/MySQL.
- Contract: desktop/API DTO and error compatibility.
- Concurrency: duplicate ingestion and initial-admin/role races.
- Failure: database loss, transaction rollback, worker restart and outbox retry.
- Packaging: clean Maven build, JAR contents and service startup.
- Desktop compatibility: existing Ant build and simulation suite.

Mandatory pre-implementation baseline:

- Complete existing regression suite.
- Real isolated database integration.
- Clean desktop Ant build if Ant is available.
- JAR and central Maven artifact integrity checks.

## 14. Build and deployment

Maven is authoritative for central-service builds. The existing Ant desktop build
remains authoritative for the desktop build.

A clean deployment includes:

1. Database backup and Flyway checksum verification.
2. Flyway migration in maintenance mode.
3. Migration verification report.
4. Service artifact deployment.
5. Health/readiness verification.
6. Desktop compatibility verification.
7. Controlled rollback or forward recovery.

The organization deployment package contains:

- versioned service JAR;
- external application configuration template;
- database migration scripts;
- secret setup instructions;
- health/backup/restore procedure;
- upgrade and rollback instructions.

## 15. Risk and acceptance

Key risks:

- Cross-organization data exposure.
- Schema migration incompatibility.
- Duplicate processing after crash/retry.
- Direct database access remaining in desktop production mode.
- DSA thread-safety and bounded-state failures.
- Audit/transaction inconsistency.
- OAuth provider incompatibility.
- Database capacity and worker saturation.

Release acceptance criteria:

- No client-supplied organization ID is authoritative.
- Protected endpoints enforce server-side organization, role and scope.
- Passwords and secrets are externalized.
- Flyway migration preserves existing records.
- Duplicate batch delivery creates no duplicate logical event/work.
- Database failure prevents success acknowledgement.
- Audit records are transactionally consistent or explicitly durable outbox data.
- Detection state remains bounded and owned by one worker.
- Desktop local JDBC/simulation mode continues to work.
- No protocol collector or firewall-control capability is introduced.
- Desktop and central-service builds pass independently.

## 16. Implementation sequence

1. Maven parent/shared-module skeleton.
2. Spring Boot application and external configuration.
3. Health, logging and correlation-ID foundation.
4. Flyway baseline and organization context.
5. OIDC resource-server authentication and break-glass design.
6. User/role organization-scoped APIs.
7. Normalized event DTO, repository and idempotent acceptance foundation.
8. Processing work and outbox tables/leases.
9. Detection and alert integration.
10. Incident/evidence and audit integration.
11. Desktop API client spike for read-only workflows.
12. Integration, concurrency and failure tests.
13. Packaging and deployment validation.
