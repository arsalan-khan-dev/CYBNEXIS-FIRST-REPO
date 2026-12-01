# Phase 3 Step 2: Desktop Authentication and OIDC/PKCE Design

**Status:** Provider-independent desktop foundation implemented. Real
end-to-end OIDC authentication is not configured or claimed complete.

## Central resource-server support

The central service is an OAuth2 resource server:

- Bearer JWT validation is disabled unless `CYBNEXIS_OIDC_ENABLED=true`.
- Enabled validation requires HTTPS issuer and JWK Set URIs and an audience.
- Required claims include a nonblank `sub` and `exp`.
- Issuer, audience and timestamps are validated.
- The configured role claim maps exact central role names to Spring
  authorities.
- Unknown role values grant no privilege.
- The central security chain remains deny-by-default.
- No desktop bypass or generated development identity exists.

## Desktop implementation

Provider-independent components implement:

- PKCE S256 verifier and challenge generation.
- Cryptographically random state.
- Cryptographically random nonce.
- Loopback callback listener bound to `127.0.0.1`.
- Exact callback/state validation.
- Authorization-code exchange.
- Refresh-token exchange.
- ID-token claim validation for issuer, audience, nonce and expiry.
- RS256 JWK signature verification using provider JWKS values.
- In-memory access/ID/refresh token session.
- Logout/session clearing and optional revocation.
- Central role-to-desktop role mapping.
- Disabled-by-default desktop configuration.

The desktop no longer needs to embed a database credential or central
application secret.

## Required provider configuration

A real provider decision is required for:

- Issuer URI.
- Authorization endpoint.
- Token endpoint.
- JWK Set URI.
- Public client ID.
- API audience.
- Role claim name.
- Supported scopes.
- Optional revocation endpoint.
- MFA and account policy.
- Refresh-token rotation/reuse behavior.
- Logout endpoint behavior.
- Loopback redirect policy.

The desktop uses `http://127.0.0.1:<ephemeral-port>/cybnexis/callback`
and must use a provider-registered loopback redirect policy.

## Token lifecycle

- Access and ID tokens remain in memory.
- Refresh tokens are held only in memory in this step; OS credential-store
  persistence is not implemented.
- Expired access sessions are detected locally.
- Refresh uses the token endpoint where supported.
- Logout clears memory and role state immediately.
- Remote refresh-token revocation is attempted when configured.
- Failed remote revocation does not leave local credentials in memory.

No token is printed or logged. HTTP authorization headers are redacted by
the central API foundation.

## Role mapping

Central roles map to the existing desktop vocabulary only for UI capability:

| Central role | Desktop role |
|---|---|
| `PLATFORM_ADMIN` | `ADMIN` |
| `NETWORK_ADMIN` | `ADMIN` |
| `SECURITY_ANALYST` | `ANALYST` |
| `INCIDENT_RESPONDER` | `ANALYST` |
| `READ_ONLY_AUDITOR` | `ANALYST` |

Central authorization remains authoritative.

## Legacy compatibility

Legacy username/password login remains unchanged. OIDC and central mode remain
disabled until real provider configuration and end-to-end validation occur.

## Explicit limitation

No real provider is configured in this repository and no system-browser,
authorization-code exchange or JWK endpoint was tested against a real IdP.
