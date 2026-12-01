# CYBNEXIS Batch 26 — Central Production Configuration Report

**Status:** Production profile exists; deployment is NOT QUALIFIED  
**Runtime changes:** None

## Active runtime

- Central service: `127.0.0.1:8080`, Spring profile `dev`.
- Readiness returned `READY` with `database: UP`; this does not identify the
  database engine.
- No production listener on port 8443 was observed.
- The `dev` profile defaults to in-memory H2 and HTTP but accepts environment
  overrides. The active process's complete environment was not inspected, so
  the readiness response is not evidence that the actual engine is H2 or
  MariaDB.
- Production is not running and no production certificates or secrets were
  provisioned.

## Production profile review

`application-prod.yml` is separate from development and requires:

- `CYBNEXIS_DATABASE_URL`, `CYBNEXIS_DATABASE_USERNAME`, and
  `CYBNEXIS_DATABASE_PASSWORD`.
- `CYBNEXIS_DEPLOYMENT_ID`.
- HTTPS keystore and truststore paths/passwords through the
  `CYBNEXIS_TLS_*` settings.
- `server.ssl.client-auth: need`, making client certificates mandatory on
  the configured HTTPS listener.
- HTTPS on the configured service port (default 8443).

Production startup validates required TLS material and current X.509 server
and trust certificates. Remote MySQL URLs must use `sslMode=VERIFY_IDENTITY`.
The central ingestion client separately requires HTTPS, a collector client
identity, a central truststore, and HTTPS endpoint identification. The central
collector routes require the `COLLECTOR` authority.

## Deployment gaps

1. No TLS stores, owner-approved certificate chain, deployment hostname, or
   secret-store integration is available for this host.
2. The required client certificate applies at the production listener.
   The desktop OIDC client has no client-certificate configuration. An
   owner-approved ingress/listener design is required; do not weaken TLS or
   make collector mTLS optional to accommodate the desktop.
3. Production database account grants and a separate migration identity have
   not been verified. The configured datasource is used by Flyway; privilege
   separation requires an approved design.
4. No production HTTPS health/readiness check, database TLS handshake,
   certificate rotation/revocation test, or deployment restart was executed.
5. Logs and health configuration are present in source, but production log
   contents and secret redaction have not been verified at runtime.

## Required owner-provisioned settings

Provision only after the owner supplies the approved values and secret store:

- `SPRING_PROFILES_ACTIVE=prod`
- Deployment identity and service port
- TLS server keystore and client truststore
- External database URL, account, and secret; use identity-verified TLS for a
  remote database
- Central OIDC issuer, JWK set URI, and audience when an approved provider is
  available
- Approved collector and desktop network paths

No example issuer, host, credential, certificate, or database endpoint is
invented here. Do not copy secret values into command history, reports, source,
or the desktop JAR.
