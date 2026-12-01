# CYBNEXIS Batch 26 — OIDC Provider Integration Report

**Provider status:** NOT CONFIGURED  
**Authenticated desktop readback:** BLOCKED

## Evidence

No owner-approved identity provider, issuer, desktop client registration,
audience, role mapping, or central API URL is known. The current central
service is a loopback `dev` instance; unauthenticated `/api/v1/me` returned
401. No provider settings were inferred or added.

Batch 25 implemented a public native desktop client using Authorization Code
with PKCE S256, discovery validation, exact loopback callback handling,
in-memory tokens, expiry checks, and `/api/v1/me` identity verification.
There is no embedded client secret. The desktop currently has no approved
provider configuration and therefore cannot perform authenticated readback.

The rebuilt `CYBNEXIS.jar` was launched. A `Central Mode Unavailable` warning
appeared. The UI accessibility interface did not expose the main content or
provide a screenshot, so the exact status-label rendering could not be
visually confirmed. No claim of an authenticated session or successful
readback is made.

## Deployment prerequisites

Obtain from the identity-provider owner:

- Approved HTTPS issuer and discovery metadata.
- Registered public/native client ID; no client secret.
- Exact loopback callback registration for the desktop's
  `127.0.0.1:<ephemeral-port>/cybnexis/callback` flow.
- Approved API audience, scopes, role/group claim, and logout/revocation
  policy.
- Central service issuer, JWK set URI, and audience configuration.
- Approved desktop-to-central HTTPS route and certificate trust.

The production central listener currently requires client certificates.
Because the desktop OIDC client does not present one, the owner must approve a
secure ingress/listener architecture that preserves collector mTLS. Do not
disable certificate validation, relax collector authentication, invent
provider settings, or add a desktop secret.

## Qualification sequence

After configuration, verify discovery issuer and endpoints, PKCE S256,
signature/JWKS, issuer, audience, expiry, nonce, role enforcement,
`/api/v1/me`, authorized events/alerts/incidents/audit, cancellation, logout,
session expiry, and failure behavior. None of these provider-backed
integration checks was possible in Batch 26.
