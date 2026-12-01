# CYBNEXIS Batch 26 — Database Security and Connectivity Report

**Approved production database:** UNAVAILABLE  
**Database changes or credential rotation:** None

## Current observations

- The active central service is local `dev` on `127.0.0.1:8080`. Its
  readiness reports `database: UP` but does not disclose engine, host, account,
  grants, TLS mode, or whether the datasource was overridden.
- No `mysqld.exe`, MariaDB/MySQL service, or listener on port 3306 was observed
  during this assessment.
- Batch 24's MariaDB 10.4.32 findings (wildcard listeners, TLS disabled, and
  passwordless local TCP root login) are historical and remain unresolved.
  They are not evidence of a currently running instance.
- A separate PostgreSQL process/service associated with the
  `postgresql-x64-18` service name and a wildcard listener on port 5432 were
  observed. Its CYBNEXIS ownership, owner approval, and actual product version
  were not established. It was not probed or accessed.
- No database records were queried, altered, migrated, or deleted.

## Security review

The production profile externalizes database URL, username, and password.
`ProductionDatabaseProperties` rejects incomplete configuration and requires
`sslMode=VERIFY_IDENTITY` for non-loopback MySQL URLs. This is source-level
configuration evidence only; no production account, grants, certificate, or
live connection was verified.

The runtime account's least privilege is NOT VERIFIED. Production Flyway uses
the configured datasource identity; separate runtime and migration
privileges are not evidenced. No approved backup/restore process or
credential-rotation confirmation is available. The previously reported
credential-verifier exposure must be handled through the owner-approved
rotation plan; no verifier or secret is reproduced here.

## Owner-approved action sequence

1. Identify the intended host, engine/version, listener interfaces, network
   policy, and data owner. Do not connect to the unidentified PostgreSQL
   listener.
2. Obtain owner approval for account changes, bind/firewall/TLS changes,
   maintenance window, backup, rollback, and verification.
3. Take and verify an approved backup before any account or configuration
   change. Preserve all retained CYBNEXIS records.
4. Provision a least-privilege runtime identity and a separately controlled
   migration identity if approved. Store secrets only in the approved secret
   manager.
5. For remote MariaDB, configure server TLS and verify CA, hostname, and
   certificate validity; enforce `sslMode=VERIFY_IDENTITY`.
6. Rotate/revoke the exposed credential only after explicit authorization;
   verify the old credential fails without displaying either credential.
7. Verify central readiness, schema compatibility, database TLS, and
   application persistence in an isolated approved environment; retain a
   tested rollback path.

No step in this sequence was executed. H2 readiness is not MariaDB
qualification.
