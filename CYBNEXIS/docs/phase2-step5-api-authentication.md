# Phase 2 Step 5: API Contracts and Authentication

**Status:** Resource-server foundation implemented. No real identity provider
or desktop OIDC client has been configured or verified.

## Implemented API

All paths use URI versioning under `/api/v1`. The executable API contract is
[`api/v1/openapi.yaml`](./api/v1/openapi.yaml).

| Method | Path | Authentication | Permission | Request / response |
|---|---|---|---|---|
| GET | `/api/v1/health/live` | Public | None | No body; `200` with `status` and `timestamp` |
| GET | `/api/v1/health/ready` | Public | None | No body; `200` READY or `503` NOT_READY with database status |
| GET | `/api/v1/me` | Validated bearer JWT; OIDC must be enabled | Authenticated identity only | No body; `200` with opaque `subject` and mapped CYBNEXIS `roles` |

Unauthenticated `/api/v1/me` requests return the standard `401` API error.
Routes not listed above remain denied by default. In particular, this step
does not add event, incident, user-management, ingestion, or other domain APIs.
There are no collection endpoints yet, so pagination and filtering are not
implemented or advertised. Safe request IDs are accepted in
`X-Correlation-ID`; invalid values are replaced, and responses echo the
resulting ID.

## Resource-server authentication

The central service is an OAuth2 resource server, not an authorization server.
OIDC bearer validation is explicitly disabled by default. Enable it only with a
real organization's verified provider configuration:

```text
CYBNEXIS_OIDC_ENABLED=true
CYBNEXIS_OIDC_ISSUER_URI=https://<trusted-provider>/<issuer>
CYBNEXIS_OIDC_JWK_SET_URI=https://<trusted-provider>/<jwks-path>
CYBNEXIS_OIDC_AUDIENCE=<central-service-api-audience>
CYBNEXIS_OIDC_ROLE_CLAIM=groups
```

Enabled configuration must supply HTTPS issuer and JWK Set URIs and a
nonblank audience; invalid or incomplete configuration prevents startup. The
service uses Spring Security OAuth2 Resource Server and Nimbus JWT validation,
not custom cryptography. Configured JWK signing keys validate the signature.
Default issuer/timestamp validators check issuer, expiry and not-before;
additional validators require the configured audience and nonblank `sub` and
`exp`. HTTPS configuration is enforced; default JVM TLS certificate
and hostname verification is not weakened.

Only the configured role claim is considered, after successful token
validation. Exact known role strings map to internal `ROLE_*` authorities.
Unknown strings and client-supplied role headers grant nothing. `GET /me`
returns only the caller's opaque `sub` and mapped internal roles, not the
access token or raw claims. Deployment identity remains exclusively the
Step 4 server-configured context; organization claims and headers do not
override it.

If OIDC remains disabled, `/api/v1/me` returns `401`; all other non-health API
routes remain denied. This is intentionally fail-closed. No default user,
password, client secret, signing key, or development bearer token is present.

## Authentication versus authorization versus isolation

- **Authentication:** Spring validates the bearer JWT's signature and required
  issuer, audience, timestamp, and identity claims.
- **Identity mapping:** the validated `sub` identifies the principal; a
  configured trusted-provider group/role claim maps only known CYBNEXIS roles.
- **Authorization:** `PermissionAuthorization` and method security apply
  least-privilege permissions. Unlisted routes remain denied.
- **Organization isolation:** `OrganizationContextFilter` still sources
  deployment ID from trusted server configuration. Token claims and request
  parameters cannot replace it.

The role claim must be populated only through trusted IdP administration.
There is no database-backed user mapping or per-user scope mapping in this
step.

## Desktop Authorization Code + PKCE plan

The existing Swing login remains local and unchanged. It has not been migrated
to OIDC. The planned native-client flow is:

1. Use a configured OIDC issuer and a registered **public** client; embed no
   client secret.
2. Open the system browser and use Authorization Code with PKCE S256.
3. Generate cryptographically random one-time `state`, `nonce`, and PKCE
   verifier; bind them to a short-lived pending login and validate them on
   callback.
4. Use a strictly registered loopback redirect bound to `127.0.0.1` and an
   ephemeral port (or another provider-approved native redirect); accept only
   the expected path/state once, then close the listener. Never use an
   arbitrary redirect supplied by a caller.
5. Exchange the code using the original verifier. Validate ID-token issuer,
   audience, signature, nonce, and expiry using a maintained OIDC client
   library. Send the **access token**, not the ID token, to this API over
   HTTPS.
6. Keep access tokens memory-only. Store refresh tokens only in the OS
   credential store if rotation/reuse protection is supported and tested by
   the provider. Clear local tokens on logout and request provider revocation
   where available.

The resource server does not receive authorization codes or OIDC login
callbacks, so PKCE, state, nonce, redirect validation, token exchange, refresh,
credential storage, revocation, and logout are not implemented or claimed as
tested in this step.

## Automated security coverage

Token tests use an isolated test-only RSA key pair and a test public-key
decoder, with the production issuer/audience/required-claim validators. This
simulates signed JWT input but does not contact an external identity provider
or exercise remote JWK rotation/retrieval.

The suite covers valid signed tokens, invalid signatures, expiration, issuer
mismatch, audience mismatch, missing subject/expiration, safe 401 responses,
correlation IDs, trusted role mapping, unknown roles, role-header spoofing,
permission-based 403 behavior, disabled-OIDC fail-closed behavior, public
health access, and Step 4 organization isolation. Separate config tests prove
that enabled OIDC rejects absent or non-HTTPS trust configuration.

## Limitations and remaining risks

- No real IdP was configured or tested; do not enable OIDC in production until
  issuer metadata/JWK behavior, audience and role-claim mappings have been
  verified against the target provider.
- Test decoder uses a local generated key. It does not test production remote
  JWK network failure, rotation, or provider revocation.
- Desktop PKCE, `state`, `nonce`, redirect/callback, code exchange, token
  storage, expiration handling, refresh, revocation, and logout remain
  unimplemented.
- JWT access-token revocation is not immediate; effective validity lasts until
  expiry unless the provider rotates keys or a later approved revocation
  mechanism is added.
- No local user/role database, scopes, account deactivation lookup, persistent
  security audit, or domain APIs were added.
- No database schema, Flyway migration, desktop source, or Ant configuration
  was modified.

## Step 5 validation report

Validation completed on Java 21.0.12:

- `C:\Tools\apache-maven-3.9.9\bin\mvn.cmd -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml -Dtest=OidcAuthenticationTests test`
  passed: 11 tests, 0 failures, 0 errors, 0 skipped.
- `C:\Tools\apache-maven-3.9.9\bin\mvn.cmd -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml clean package`
  passed: 41 tests, 0 failures, 0 errors, 0 skipped; the executable JAR was
  packaged successfully.
- Started the packaged JAR with OIDC disabled. `GET /api/v1/health/live`
  returned `200 UP`, `GET /api/v1/health/ready` returned `200 READY` with
  `database: NOT_CONFIGURED`, and `GET /api/v1/me` returned `401` as expected.
- No real IdP/JWK integration, remote key rotation, or desktop PKCE flow was
  tested. No database schema, Swing source, or Ant configuration was changed.
