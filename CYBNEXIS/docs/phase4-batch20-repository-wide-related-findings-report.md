# CYBNEXIS — Batch 20 Repository-Wide Related Findings Report

## Search scope

The repository-wide static search covered desktop source/tests, central source,
collector source, SQL, configuration and project documentation. It did not
execute external tools or inspect remote infrastructure.

## Hard-coded credentials

No active source occurrence of the original legacy shared credential was found.
The term may remain in historical audit/register text, but no source login
implementation still compares it.

No new hard-coded password, private key or bearer token was found in the
modified remediation files.

## Weak password verification

Normal password verification is PBKDF2-only. Legacy SHA-256 verification is
isolated and named migration-only. SHA-256 remains appropriate in source for
evidence and batch checksum operations, not password authentication.

No different password-verification implementation was found in the legacy
desktop call path. Central OIDC does not use local password verification.

## CSV export

No alternate application CSV writer was found for alert, incident or audit
exports. Other report fallback output uses plain text/PDF-style `PrintWriter`,
not a CSV spreadsheet export. The positive but incomplete finding is P20-001:
the negative numeric exception must be narrowed.

## Authentication bypass

No alternate legacy credential fallback was found. Initial admin provisioning
requires a unique supplied password and the repository's initial-user check.
Administrator service methods re-read and enforce the active administrator role.

Central OIDC is separate; it validates issuer, audience, subject, expiry and
mapped provider roles in source.

## Secrets and logs

No password/salt/full-hash logging was found in the modified source. General
exceptions do not print password values. Database credentials remain
configuration/environment concerns and must be audited in deployment, but no
production secret was found in source/report text.

## Insecure fallback configuration

Explicit `dev`/`test` TLS profiles remain. Production defaults require HTTPS
and mTLS. Legacy desktop HTTP loopback permission and LEGACY backend defaults
remain separate findings outside this remediation batch. No Batch 19 change
introduced a new fallback.

## REAL provenance

No source change enabling REAL was found. REAL remains rejected in the collector
and central provenance policy paths reviewed in prior batches.
