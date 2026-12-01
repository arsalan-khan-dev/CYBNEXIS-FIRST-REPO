# CYBNEXIS — Batch 18 Configuration and Deployment Audit

## Central Spring profiles

| Profile | TLS | Database | Static result |
|---|---|---|---|
| Default/prod | HTTPS + mTLS need | Required env URL/user/password | Secure-by-default source profile, startup fail-closed checks. |
| dev | TLS disabled | H2 default or env | Explicitly nonproduction. |
| test | TLS disabled, port 0 | In-memory H2 | Test only. |
| mtls-test | H2 file, HTTPS/mTLS | Test H2 file | Isolated tests; not a MariaDB deployment profile. |

Production startup validates key/trust stores and current key/certificate
material. Database and deployment environment variables are required.

Static concerns:

- A single default profile is `prod`, which is fail-fast but also makes a bare
  launch depend on complete secret/configuration variables.
- `application.yml` exposes management health endpoints and no management port
  separation in the source profile.
- Forwarded-header handling should be constrained to approved proxy topology.
- The OIDC role claim and issuer/audience are empty unless configured.

## Collector configuration

All three collectors default disabled and default source bind address to
loopback. Central delivery requires HTTPS and PKCS12 key/trust stores. NetFlow
and Syslog launchers include mTLS guards.

Static concerns:

- IPFIX/Syslog launchers depend on application configuration rather than a
  dedicated NetFlow-style package guard.
- Spool keys, store passwords and central URL are environment variables; exact
  secret injection/storage is deployment-specific and not source-verifiable.
- Source allowlists default empty; enabling a listener can fail closed.
- Collector health endpoints are optional and not centrally readiness-aware.

## Desktop configuration

`config.properties` defaults LEGACY, central disabled and OIDC disabled. Central
base URL, database URL and OIDC endpoints can be overridden through environment
variables. Legacy database transport allows localhost SSL disabled and requires
verify_identity for remote nonlocal MySQL.

Static concerns:

- Central API URL validation permits loopback HTTP.
- Central mode can be enabled without an approved OIDC setup and will fail at
  central startup verification rather than silently defaulting to legacy.
- Database password is supplied by environment only by comment convention,
  but property loading must be audited for the desktop deployment.

## Launchers and packaging

Central Maven and collector Maven build executables. Desktop Ant build can
remove `build` and `dist` through `clean`, so packaging/validation should avoid
destructive targets. Independent collector JAR classifiers exist for NetFlow
and Syslog.

Static gaps:

- No source-evidenced artifact signing or checksums.
- No service manager, OS permissions or log rotation definition.
- Launcher secret handling is environment/process-dependent.
- Required external DB/OIDC/exporter versions are not declared as supported
  release matrices.

## Logging

Central Logback formats correlation IDs and JSON-escapes message quotes.
Security audit hooks log authentication/authorization decisions. Collector logs
delivery status and exceptions but excludes secrets in reviewed code.

Static concerns:

- Syslog messages are sensitive and may be persisted; response redaction is
  heuristically implemented and no DLP/retention policy is code-enforced.
- Health and audit logs need target retention and access controls.
- Log rotation and log-secret scanning are deployment configuration gaps.
