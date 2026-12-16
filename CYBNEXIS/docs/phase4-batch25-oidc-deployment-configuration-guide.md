# CYBNEXIS Batch 25 — OIDC Deployment Configuration Guide

**Client type:** Public native desktop client  
**Provider status:** NOT CONFIGURED; no approved identity provider was supplied  
**Client secret:** Not used or accepted by the desktop client

## Required provider registration

Register CYBNEXIS as a native/public client at the owner-approved identity
provider. The provider must support:

- OpenID Connect discovery over HTTPS.
- Authorization Code flow with PKCE S256.
- A loopback redirect for a native application with an ephemeral port.
- The approved central API audience and required role/group claim.
- The organization's required scopes and logout/revocation policy.

The desktop binds its callback to `127.0.0.1` on an ephemeral port and the
exact path `/cybnexis/callback`. The same full redirect URI is sent during
authorization and code exchange. Register only the provider-supported native
loopback redirect pattern; do not broaden callback paths or substitute a
non-loopback host.

## Desktop settings

Set these variables only from approved deployment records and the provider's
discovery document:

- `CYBNEXIS_CENTRAL_ENABLED=true`
- `CYBNEXIS_CENTRAL_API_URL`
- `CYBNEXIS_OIDC_DESKTOP_ENABLED=true`
- `CYBNEXIS_OIDC_ISSUER`
- `CYBNEXIS_OIDC_AUTHORIZATION_ENDPOINT`
- `CYBNEXIS_OIDC_TOKEN_ENDPOINT`
- `CYBNEXIS_OIDC_JWK_SET_URI`
- `CYBNEXIS_OIDC_CLIENT_ID`
- `CYBNEXIS_OIDC_AUDIENCE`
- Optional: `CYBNEXIS_OIDC_REVOCATION_ENDPOINT`,
  `CYBNEXIS_OIDC_SCOPES`, `CYBNEXIS_OIDC_ROLE_CLAIM`, and
  `CYBNEXIS_OIDC_CALLBACK_TIMEOUT_MS`

The discovery URL is derived from the issuer as
`<issuer>/.well-known/openid-configuration`. Before opening the browser, the
desktop now verifies that:

- Discovery returns the exact configured issuer.
- Authorization Code and PKCE S256 are advertised.
- Authorization, token, and JWK Set endpoints are HTTPS and exactly match
  discovery metadata.
- A configured revocation endpoint also matches discovery metadata.

Missing, malformed, oversized, mismatched, or non-HTTPS metadata fails closed.
Endpoint variables are not arbitrary alternatives to discovery values.

## Authentication and session behavior

- Authorization Code + PKCE S256; no embedded client secret.
- Random `state` and `nonce`; exact loopback callback path and GET method.
- Duplicate callback parameters rejected; state, ID-token signature, issuer,
  audience, nonce, subject, and expiry validated.
- Access, refresh, and ID tokens are held in memory only. Access tokens are
  refreshed before expiry when the provider issues a refresh token; failed
  refresh clears the local session.
- Central identity is verified through `/api/v1/me`; central APIs enforce
  permissions independently of desktop UI role visibility.
- Logout clears the desktop token session before network operations. It then
  submits the captured bearer to the authenticated central logout endpoint,
  which persists a per-subject token-issued-at cutoff, and revokes the refresh
  token when the provider advertises/configures a revocation endpoint.
  Central JWT validation continues to enforce signature, issuer, audience, and
  expiry, and additionally rejects tokens at or before that cutoff. Remote
  revocation failure is reported as unconfirmed; local logout still completes.
- Token lifetime remains controlled by the approved OIDC provider. No insecure
  TLS override or client-side claim of immediate provider revocation is used.
- Failed or expired sessions remain unavailable until refreshed or reauthorized;
  no silent local or LEGACY fallback occurs.
- Cancellation and callback timeout do not create an authenticated session.

## Central service settings

The central resource server uses these separately provisioned settings:

- `CYBNEXIS_OIDC_ENABLED`
- `CYBNEXIS_OIDC_ISSUER_URI`
- `CYBNEXIS_OIDC_JWK_SET_URI`
- `CYBNEXIS_OIDC_AUDIENCE`
- Optional role-claim override: `CYBNEXIS_OIDC_ROLE_CLAIM`

The server validates HTTPS issuer/JWK URIs and audience when OIDC is enabled.
Only recognized CYBNEXIS roles are mapped; unknown groups grant no role.

## Deployment blockers

No approved identity provider, issuer, client registration, audience, role
mapping, or central API URL is configured on this host. Do not populate these
settings with guessed values. The production central profile requires client
certificates on its HTTPS listener, while the desktop OIDC HTTP client has no
client-certificate configuration. An owner-approved ingress/listener or
client-certificate design is required before direct desktop readback can be
qualified; do not weaken TLS to work around this.
