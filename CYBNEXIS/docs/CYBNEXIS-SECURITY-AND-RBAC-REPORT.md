# CYBNEXIS Security and RBAC Report

**Assessment date:** 2026-12-06

## Security Review Summary

| # | Severity | File | Lines | Vulnerability | Confidence |
|---|----------|------|-------|---------------|------------|
|  |  |  |  | No vulnerabilities found in the reviewed changes |  |

## Verified Controls

- TLS remains enabled on Central 8445.
- OIDC remains enabled with issuer/audience/role claim validation.
- API endpoints retain authentication and permission enforcement.
- Anonymous event read returns HTTP 401.
- `READ_ONLY_AUDITOR` read passes and write returns 403.
- `SECURITY_ANALYST` valid write passes.
- `dev-unprivileged` read/write return 403.
- Central listener, Keycloak, MySQL, and collector listener remain loopback-only.
- Staged JAR checksum matches the live deployed JAR.
- No password or access token was written to repository source.

## Remaining Security Work

1. Desktop visual PKCE callback and secure token storage/logout/refresh remain unverified.
2. Expired/wrong-audience/wrong-signature live token cases require explicit desktop/API rerun.
3. Authenticated desktop readback remains NOT TESTED.
4. UDP sender allowlisting is source-address filtering, not exporter authentication.

No security control was disabled to pass testing.

## Batch 37 Re-review

No security vulnerabilities found after the logout-cutoff implementation.

| Severity | Findings |
|---|---:|
| Critical | 0 |
| High | 0 |
| Medium | 0 |
| Low | 0 |

The access-token cutoff rejects tokens whose `iat` is missing or before the subject cutoff. The desktop clears access/refresh tokens immediately and revokes refresh/session state through the approved provider path. Issuer, audience, signature, expiry, PKCE state/verifier and loopback listener checks remain enforced.
