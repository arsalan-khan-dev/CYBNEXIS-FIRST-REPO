# ADR-001: Modular Monolithic Central Java Service

**Status:** Accepted

## Decision

Implement Phase 2 as a Spring Boot 3 modular monolith using Java 21 and a
separate Maven build. The existing Java Swing desktop remains in its existing
Ant build. The desktop may gradually migrate selected workflows to authenticated
REST APIs.

## Alternatives considered

1. **Microservices:** rejected for Phase 2 due to premature operational
   complexity, distributed transaction cost, and no measured independent scaling
   need.
2. **Desktop database sharing:** rejected because it exposes database
   credentials, cannot provide uniform server authorization, and couples clients
   to schema changes.
3. **Web primary interface:** rejected; Swing remains the primary operator UI.
4. **Javalin/Jersey-only HTTP service:** rejected for initial implementation
   because Spring provides a stronger integrated security, validation,
   migration, health and testing foundation.
5. **Shared multi-tenant service:** rejected; initial deployments are
   organization-isolated.

## Consequences

- One deployable central process owns ingestion, authorization and workflow
  operations.
- Modules communicate through interfaces and in-process calls.
- Independent microservice extraction remains possible through module boundaries.
- Database ownership, migrations and secrets become central-service concerns.
- Desktop behavior must be migrated incrementally with compatibility fallbacks.
- Future protocol collectors remain separately deployable and excluded from
  Phase 2.

## Risks

- Central-process capacity may become a bottleneck before independent modules
  are justified.
- Incorrect organization context can cross tenant boundaries.
- Shared DSA state may become unsafe under concurrent worker execution.
- Database transactions may be partial or long-running if boundaries are not
  explicit.

Mitigate with organization-scoped repositories, fail-fast context checks,
bounded workers, explicit leases, integration tests and capacity/load gates.

## Acceptance criteria

- One independently deployable central service starts on Java 21.
- It can access one organization-isolated database through external credentials.
- Protected REST operations enforce organization, role and scope.
- Flyway migrations are versioned and forward-verifiable.
- Desktop simulation remains independent and operational.
- No real collector or network-control capability is implemented.

## Step 6 persistence implementation update

The central service owns a separate Flyway schema for each isolated
organization deployment. The existing Swing schema is not a migration
baseline and is never connected through the central-service datasource.
Central V1 contains only a deployment identity marker because no central
business repositories or durable audit operations exist yet. Startup verifies
that the marker matches trusted deployment configuration. Automatic baseline
and Flyway clean are disabled; a nonempty untracked schema is refused.
