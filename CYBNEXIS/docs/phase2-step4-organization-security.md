# Phase 2 Step 4: Organization Context and Security Foundation

**Status:** Implemented foundation; OIDC authentication and domain authorization
integration remain pending.

## Implemented

- Validated deployment identity from `cybnexis.deployment.id`.
- Production profile requires `CYBNEXIS_DEPLOYMENT_ID`; invalid or missing
  values prevent the service from starting.
- Request context derives only from the server-configured deployment identity.
  The context is held in a servlet request attribute, and the filter removes it
  in `finally`.
- `OrganizationContextProvider.requireCurrent()` rejects access without an
  active trusted context. Missing context returns a safe 503 when raised during
  API handling.
- Client-supplied `X-Organization-ID` is ignored for identity selection.
- Stateless Spring Security policy permits only the two documented GET health
  endpoints. Every other route is denied by default; authenticated access must
  be explicitly authorized per route/operation.
- HTTP Basic, form login, logout and Spring Boot's generated development user
  are disabled. No authentication provider or OIDC implementation is present.
- Central roles and permissions plus a least-privilege policy are available for
  method authorization using authenticated server-side authorities.
- Safe 401/403 API error bodies include the correlation ID. Denials are emitted
  through a security audit hook to structured logs; this is not durable audit
  persistence.
- The legacy Swing `ADMIN`/`ANALYST` roles and desktop auth flow were not
  changed or mapped to server identities.

## Request lifecycle

1. The correlation filter validates or generates `X-Correlation-ID`.
2. The organization context filter attaches the configured deployment ID and
   correlation ID to the request.
3. Spring Security permits the explicitly public health GETs and denies every
   other route unless explicit authorization is configured.
4. Controllers/application services obtain context through
   `OrganizationContextProvider.requireCurrent()`; client organization values
   are not consulted.
5. The organization filter removes the request context in `finally`; MVC and
   correlation filters complete their own request cleanup.

## Authorization model

The role vocabulary follows the approved design: `PLATFORM_ADMIN`,
`NETWORK_ADMIN`, `SECURITY_ANALYST`, `INCIDENT_RESPONDER`, and
`READ_ONLY_AUDITOR`. The permission enum covers event/detection/alert reads,
incident and evidence operations, user administration, audit reads and network
configuration writes. Unknown roles, missing authentication and unauthenticated
identities are denied. In this step the policy is scaffolding only: without an
authentication provider, there is no runtime source of server identities or
granted roles.

## Threat and isolation tests

- Missing request context is rejected.
- Invalid/missing deployment identity is rejected by value validation.
- A forged organization header cannot replace the configured deployment.
- Context is removed after the request filter exits.
- Twelve parallel authenticated test requests retain their own correlation
  context and the same trusted deployment identity.
- Protected requests without authentication return 401, even with client role
  and organization headers; authenticated but unapproved routes return 403.
- Method-level role checks return 403 for insufficient authority and permit
  an explicitly authorized test identity.
- Liveness and readiness remain public and return their prior response shapes.

## Validation

Automated verification:

- Maven clean package: passed.
- Tests: 26 run, 0 failures, 0 errors, 0 skipped.
- Existing desktop Ant build: not run; Ant is unavailable. Desktop source,
  `build.xml` and desktop database schema are outside the Step 4 change scope.
- Packaged JAR runtime check: liveness returned HTTP 200; an unimplemented
  protected API returned HTTP 401. The temporary service was stopped after the
  check.

Commands executed:

```powershell
C:\Tools\apache-maven-3.9.9\bin\mvn.cmd `
  -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml clean package
```

The same clean package command ran all Maven tests. The packaged application
was then started with `--server.port=18088` for the HTTP check.

## Changed files

- `central-service/pom.xml`
- `central-service/src/main/java/com/cybnexis/service/CybnexisCentralServiceApplication.java`
- `central-service/src/main/java/com/cybnexis/service/api/v1/error/GlobalExceptionHandler.java`
- `central-service/src/main/java/com/cybnexis/service/auth/`
- `central-service/src/main/java/com/cybnexis/service/organization/`
- `central-service/src/main/resources/application-prod.yml`
- `central-service/src/test/java/com/cybnexis/service/`
- `central-service/README.md`
- `docs/phase2-central-service-design.md`
- `docs/adr/ADR-001-central-service-modular-monolith.md`
- `docs/phase2-step4-organization-security.md`

No desktop source, Ant configuration or database schema files were changed.

## Limitations and risks

- OIDC/OAuth2 token validation, PKCE desktop integration, sessions, refresh,
  revocation and logout are not implemented.
- No production client can authenticate to protected APIs yet; protected
  operations intentionally fail closed.
- The role/permission vocabulary has no user, role or scope database backing.
- Security decision logs are not durable audit records and are not transactionally
  coupled to future business operations.
- Context is deployment-level only; site/asset scope enforcement and repository
  isolation are future work.
- No schema, Flyway migration, desktop behavior, event collector or Step 5
  functionality was added.

