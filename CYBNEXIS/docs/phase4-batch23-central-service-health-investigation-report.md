# CYBNEXIS Batch 23 — Central Service Health Investigation

**Evidence date:** 2026-11-30  
**Scope:** loopback health probes, active profile/runtime, health security,
database readiness and collector-auth configuration

## Runtime observations

- Central Service process PID 4072 was running on `127.0.0.1:8080` in the
  `dev` profile.
- `GET /api/v1/health/live` returned **HTTP 200** with `status: UP`.
- `GET /api/v1/health/ready` returned **HTTP 200** with `status: READY` and
  `database: UP`.
- In the active development configuration the database defaults to in-memory
  H2. The readiness result therefore verifies the development database
  connection only; it does not verify XAMPP MariaDB or production database
  connectivity.
- `GET /actuator/health/liveness` and
  `GET /actuator/health/readiness` returned **HTTP 401** without credentials.
  No credentials were supplied and no authorization was bypassed.

## Interpretation of the 401 responses

The 401 responses do not establish that the service is unhealthy. The
application explicitly permits the separate minimal API live/ready endpoints;
other routes are denied unless authorized. Actuator health is exposed in
configuration but is not made public by the security rules. Actuator health
details and component details are configured not to be shown.

The separate readiness endpoint provides the safe result needed for this
local check. No security rule was relaxed and no sensitive health endpoint was
exposed.

## OIDC and collector authentication

- The application configuration defaults
  `CYBNEXIS_OIDC_ENABLED` to `false`. No issuer, audience, JWK endpoint, or
  live identity provider validation was performed. Effective process-specific
  overrides were not read; therefore OIDC is **not verified/configured for
  deployment**.
- [SecurityConfiguration.java](../central-service/src/main/java/com/cybnexis/service/auth/SecurityConfiguration.java)
  configures X.509 authentication and protects collector routes. Collector
  controller checks remain in source; no authentication bypass was made.
- The observed development profile sets `server.ssl.enabled: false`.
  Consequently this runtime does **not** demonstrate production
  collector-to-central mTLS or certificate validation at the transport
  boundary. The production profile requires TLS and `client-auth: need`.
- No collector request, device certificate, or real telemetry was used during
  this health check.

## Conclusion

The running development service was live and ready against its development
database at the time checked. The previous interpretation of Actuator 401 as
an unavailable health endpoint is corrected: the protected Actuator routes
are intentionally not anonymously accessible, while the purpose-built
minimal health routes are reachable. Production database, OIDC, TLS/mTLS,
collector, and real telemetry readiness remain unverified.

Relevant source: [HealthController.java](../central-service/src/main/java/com/cybnexis/service/api/v1/health/HealthController.java),
[DatabaseReadiness.java](../central-service/src/main/java/com/cybnexis/service/health/DatabaseReadiness.java),
[application-dev.yml](../central-service/src/main/resources/application-dev.yml),
[application-prod.yml](../central-service/src/main/resources/application-prod.yml).
