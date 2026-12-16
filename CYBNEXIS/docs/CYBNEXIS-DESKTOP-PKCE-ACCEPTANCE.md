# CYBNEXIS Desktop PKCE Acceptance

**Status:** PARTIAL

## Implemented and Verified

- Authorization Code flow with PKCE S256.
- Random PKCE verifier and challenge.
- State validation.
- Loopback ephemeral callback on `127.0.0.1`.
- Authorization code exchange.
- JWK issuer/audience/signature/expiry validation.
- `/api/v1/me` integration.
- Central event readback methods.
- Refresh before expiry.
- Refresh/logout race protection.
- Immediate desktop token clearing.
- Central refresh-token logout and per-subject access-token cutoff.
- No silent LEGACY or simulation fallback.
- Runtime-only desktop launch in Central mode.

## Exact Evidence

- Desktop OIDC/PKCE tests: 18 passed.
- Central OIDC tests: 12 passed.
- Desktop JDK 17 package: `514,323` bytes.
- Desktop JAR SHA-256: `B6A4CC2EA2D0F58A7AE22600E1F2225A644E714190EAD58AD14008A041C9E9CA`.
- Desktop process launched: PID `94512`.

## Actual Interactive Acceptance

**PARTIAL / NOT FULLY DEMONSTRATED**

The Swing JAR launched in runtime Central/OIDC mode, but an authorized interactive login credential handoff was not available to complete the desktop UI callback/readback workflow. The browser page opened by the environment was the Keycloak `account-console`, not a verified Swing callback session.

No TLS validation was disabled and no credentials/tokens were added to repository files.

