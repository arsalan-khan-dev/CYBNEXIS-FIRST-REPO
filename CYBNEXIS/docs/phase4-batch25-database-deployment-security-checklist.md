# CYBNEXIS Batch 25 — Database Deployment Security Checklist

**Production MariaDB qualification:** BLOCKED  
**Infrastructure changes:** None; owner approval not provided

| Control | Evidence/status |
|---|---|
| Desktop connects only through central APIs | **PASS in source and rebuilt package.** Central-only `AppLauncher`/`MainFrame`; no local database URL is packaged. |
| Central production credentials externalized | **CONFIGURED.** Production profile requires `CYBNEXIS_DATABASE_URL`, `CYBNEXIS_DATABASE_USERNAME`, and `CYBNEXIS_DATABASE_PASSWORD`. Runtime secret-store contents/access were not inspected. |
| Development and production profiles distinguished | **CONFIGURED, not deployment-qualified.** `dev` defaults to H2 and HTTP but accepts database environment overrides; `prod` is the default profile and requires external DB and TLS settings. |
| Remote DB TLS identity verification | **CODE GUARD PRESENT.** Production database validation requires `sslMode=VERIFY_IDENTITY` for non-loopback MySQL URLs. Loopback MySQL is allowed for controlled installations. No live production URL was tested. |
| Connection pool bounded | **CONFIGURED.** Hikari maximum/minimum sizes are externalized; connection and validation timeouts are set. |
| Runtime/migration privilege separation | **NOT QUALIFIED.** Flyway and runtime use the configured datasource identity; separate migration credentials/role were not evidenced. |
| Least-privilege application account | **NOT VERIFIED.** Batch 24 observed excess DDL grants on the local application account; no production account/grants were inspected. |
| MariaDB network/TLS posture | **OPEN, OWNER ACTION REQUIRED.** MariaDB 10.4.32 had wildcard IPv4/IPv6 listeners, TLS disabled, and a passwordless local TCP root login. No account or listener changes were authorized. |
| H2 tests as MariaDB evidence | **NOT ACCEPTED.** H2 readiness/tests prove neither MariaDB compatibility nor production TLS/account configuration. |

## Before deployment

1. Owner approves a supported MariaDB version, exact host/interface, listener
   and firewall policy, TLS certificate validation, backup, restore rehearsal,
   and rollback window.
2. Provision separate runtime and migration identities, or approve a
   controlled migration mechanism. Limit runtime grants to the operations
   required by the deployed schema.
3. Store database credentials in the approved secret manager and verify
   retrieval/access without printing values.
4. Configure a non-loopback URL only with verified identity TLS and
   owner-approved network restrictions.
5. Run migration and persistence tests against an isolated, approved MariaDB
   instance, then verify the central readiness and database metadata.
6. Preserve records; do not migrate, delete, or mutate retained telemetry
   outside an approved change plan.

## Current instance boundary

The local MariaDB assessment remains the Batch 24 read-only result: version
10.4.32, wildcard listeners, TLS disabled, and passwordless local TCP root
login. Firewall rule scope could not be enumerated. The active central service
is on loopback under `dev`; its readiness reports `database: UP`, but the
datasource identity/engine is not exposed by that endpoint and could be
overridden by process configuration. No live MariaDB integration was run.
