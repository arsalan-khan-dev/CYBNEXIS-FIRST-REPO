# CYBNEXIS Batch 25 — Central Deployment Qualification Report

**Software implementation:** UPDATED AND REGRESSION-TESTED  
**Configuration readiness:** PARTIAL  
**Authenticated central integration:** NOT QUALIFIED  
**Genuine telemetry acceptance:** NOT QUALIFIED  
**Phase 4:** PARTIAL

## Completed software work

- Preserved the central-only desktop startup and visible `CENTRAL - UNAVAILABLE`
  state when API/OIDC configuration is absent. The desktop does not initialize
  local repositories or fall back to LEGACY.
- Removed the obsolete local MariaDB URL from packaged desktop settings and
  changed the unused `AppConfig` URL default to empty.
- Rebuilt `dist/CYBNEXIS.jar`. Package inspection verifies the
  `com.cybnexis.AppLauncher` entry point, `backend.mode=CENTRAL`,
  `central.enabled=false`, OIDC disabled, and no configured desktop database
  URL. This package is intentionally unconfigured and cannot provide
  authenticated central data until owner-supplied settings exist.
- Hardened desktop OIDC startup: discovery metadata must match the configured
  issuer and HTTPS endpoints, advertise Authorization Code and PKCE S256, and
  validate before opening the browser. The callback requires the exact path and
  GET method, rejects duplicate parameters, and preserves state validation.
  Logout no longer treats a missing revocation endpoint as confirmed remote
  revocation.
- Restricted `/api/v1/collector/**` to the `COLLECTOR` authority. OIDC roles
  map only to recognized CYBNEXIS roles; a normal desktop user cannot use
  collector ingestion routes.

## Active environment observations

- Central process: Java on `127.0.0.1:8080`, Spring profile `dev`.
- `GET /api/v1/health/live`: 200.
- `GET /api/v1/health/ready`: 200; database component `UP`.
- `GET /api/v1/me` without credentials: 401. This is expected authentication
  enforcement, not a health failure.
- `dev` defaults to H2 and HTTP but accepts `CYBNEXIS_DATABASE_*` overrides.
  The readiness response does not identify the database engine, and the
  process environment was not inspected for secret values. The observed
  database status is not MariaDB or production qualification.
- The production profile externalizes database URL/user/password, requires
  HTTPS and client certificates, validates TLS stores, and requires
  `sslMode=VERIFY_IDENTITY` on remote MySQL URLs. Production was not started or
  qualified.
- Production `server.ssl.client-auth=need` requires a client certificate on
  every listener route. The desktop API client has no client-certificate
  configuration. An owner-approved listener/ingress design is required to
  support desktop OIDC access while retaining collector mTLS; TLS was not
  weakened.

## Test evidence

- Desktop: all 125 source and 20 test files compiled with Java 17 compatibility;
  configured `com.cybnexis.TestSuite` passed. The optional repository database
  integration test was skipped because `CYBNEXIS_RUN_DB_TESTS` was not enabled.
  An intermediate run hit a test-only loopback callback timeout while the
  central suite was starting concurrently; the callback test timeout was
  increased and the final full desktop run passed.
- Central service: 126 tests, 0 failures, 0 errors, 7 skipped. Six
  Docker-backed MySQL tests were disabled to avoid starting containers; one
  MariaDB atomicity test remained opt-in and was skipped. No production or
  retained database was targeted.
- Collectors: 96 tests, 0 failures, 0 errors, 0 skipped across IPFIX,
  NetFlow v9, Syslog, checksum, authorization, deduplication, provenance,
  retry/spool, and ingestion-client suites.
- These are software regression tests only. Test-generated data is not REAL
  telemetry evidence.

## Qualification decision

No approved identity provider, central API deployment, production MariaDB
account, or authenticated desktop session is configured. No authenticated
events, alerts, incidents, or audit readback was performed. No authorized real
exporter was identified or connected. REAL provenance remains rejected.

**Phase 4 remains PARTIAL. Deployment remains NOT QUALIFIED.** See the
[OIDC configuration guide](./phase4-batch25-oidc-deployment-configuration-guide.md),
[database checklist](./phase4-batch25-database-deployment-security-checklist.md),
and [authenticated readback report](./phase4-batch25-authenticated-readback-acceptance-report.md).
