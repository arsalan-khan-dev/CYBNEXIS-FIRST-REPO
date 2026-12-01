# CYBNEXIS Batch 25 — Credential Exposure Remediation Report

**Status:** Awaiting database-owner approval  
**Credential rotation:** Not performed  
**Secrets:** No verifier, password, token, or secret value is reproduced here

## Finding

Batch 24's read-only grant diagnostic unintentionally emitted a password
verifier associated with `cybnexis_app@localhost` into diagnostic output.
Treat that verifier as exposed. It is intentionally not repeated in this
report, the updated register, or deployment instructions.

No evidence establishes that this account is currently used by the central
service. The active service is running the `dev` profile; that profile defaults
to H2 but accepts a `CYBNEXIS_DATABASE_URL` override. The process environment
and selected database were not inspected for secret values.

## Potential dependent consumers

| Consumer/configuration | Assessment |
|---|---|
| Historical desktop/local database tooling | Uses `CYBNEXIS_DB_URL`, `CYBNEXIS_DB_USERNAME`, and `CYBNEXIS_DB_PASSWORD` conventions. The central-only launcher no longer initializes these components. Whether this tooling uses the affected account is not established. |
| Optional repository integration test | Uses `CYBNEXIS_DB_URL` and the repository database account supplied by the test owner. It was not enabled in the desktop suite. |
| Central production service | Uses separate `CYBNEXIS_DATABASE_URL`, `CYBNEXIS_DATABASE_USERNAME`, and `CYBNEXIS_DATABASE_PASSWORD` variables. No evidence proves it uses the affected local account. |
| Central development service | Active profile is `dev`; the configured default is H2, but an environment override is possible. Its actual datasource identity was not independently identified. |
| Packaged desktop | The rebuilt central-only package contains no local database URL or credential. It reads no MariaDB connection during central startup. |

These are configuration paths, not proof that each consumer used the exposed
account. The owner must identify and verify actual consumers using controlled
deployment records and secret-manager metadata.

## Owner-approved remediation sequence

1. Restrict access to the diagnostic transcript and any retained copies under
   the owner's incident-handling process. Do not copy the verifier into tickets,
   shell history, source, or new logs.
2. Obtain approval for a MariaDB account change and identify a separately
   controlled administrative path before changing the affected account.
3. Inventory all approved services and secret stores that may hold the
   affected account's credential. Do not infer use from variable names alone.
4. Create or rotate the application credential through approved secret
   management. Do not put the value in command arguments, environment-dump
   output, source control, or reports.
5. Update verified consumers in a coordinated change window. Prefer a staged
   account replacement where supported so rollback does not require restoring
   the exposed credential.
6. Revoke the old credential only after dependents have moved. Verify the old
   credential is rejected using an owner-approved, non-disclosing check; verify
   the new secret is retrieved through the approved secret manager and the
   authorized application can connect.
7. Review database and secret-manager audit records for unexpected use. Record
   the rotation and validation evidence without recording either credential.
8. Retain a protected rollback plan that does not re-enable the exposed
   credential. No rollback credential should be placed in this repository.

## Batch 25 execution

No credential, account, database, service, firewall, TLS setting, or retained
record was changed. The old credential was not tested, rotated, or revoked.
Invalidation and new-secret verification therefore remain **BLOCKED pending
explicit owner authorization**.
