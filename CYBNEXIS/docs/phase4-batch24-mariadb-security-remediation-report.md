# CYBNEXIS Batch 24 — MariaDB Security Remediation Report

**Assessment date:** 2026-11-30  
**Mode:** read-only infrastructure assessment; central-only desktop code change  
**Infrastructure changes:** none; explicit owner authorization was not provided  
**Phase 4:** PARTIAL  
**Deployment:** NOT QUALIFIED

## Status

No MariaDB security finding was changed or verified as fixed in Batch 24.
Changing credentials, accounts, listener configuration, TLS, firewall policy,
or services requires owner authorization. This report therefore records the
current state and the approved-work prerequisites; it does not claim
remediation.

## Current instance and exposure

- Active process: `mysqld.exe`, PID 14396, launched from
  `C:\xampp\mysql\bin\my.ini`; no Windows MariaDB/MySQL service was identified.
- Runtime: MariaDB 10.4.32, port 3306, `bind_address=NULL`,
  `skip_networking=0`, `have_ssl=DISABLED`.
- `netstat` showed `0.0.0.0:3306` and `[::]:3306` owned by PID 14396.
- Local TCP login without a password succeeded as `root@localhost`.
- Root host entries observed were `localhost`, `127.0.0.1`, and `::1`; no
  wildcard root host was observed. Root's effective authentication plugin
  remains unresolved; its plugin field was blank in the available metadata.
- Windows Firewall profiles were enabled, but their default actions were
  `NotConfigured`. Reading the effective inbound rule set failed with a
  `CimException`; actual port-3306 rule scope and remote reachability remain
  unknown. No remote probe was made.
- The database process was reachable locally; no application or telemetry
  records were modified.

## Credential-output incident

An account-grant diagnostic unintentionally returned a password-verifier
field in its tool output. Its value is **not repeated, copied into a report,
or otherwise reproduced here**. Treat the affected `cybnexis_app` verifier
as exposed: the owner should review the diagnostic environment and rotate the
application credential through an approved secret-management process. No
password or account was changed by this assessment.

## Actions requiring owner authorization

1. Establish and verify a separately controlled administrative login before
   changing any root account.
2. Rotate the affected application credential; coordinate the change with
   all consumers without placing the new value in command arguments, source,
   reports, or ordinary logs.
3. Decide whether MariaDB is local-only. If so, restrict both network
   families to loopback and prevent inbound access. If an approved central
   host must connect remotely, select its exact private interface and source
   address, configure TLS with identity verification, and restrict firewall
   rules to that host.
4. Replace passwordless root access and review host-specific administrative
   accounts. No remote wildcard root account was identified in the observed
   account list, but the owner should repeat the review before changing
   anything.
5. Separate schema-migration privileges from runtime privileges for any
   remaining database tooling. The central-only desktop launcher no longer
   initializes a local schema or uses a desktop database account.
6. Plan an upgrade from MariaDB 10.4.32 only after owner-approved
   compatibility, backup, restore, and rollback testing.

See the [Database Account and Privilege Review](./phase4-batch24-database-account-and-privilege-review.md)
and [Database TLS and Network Exposure Plan](./phase4-batch24-database-tls-and-network-exposure-plan.md)
for exact read-only checks, proposed actions, and rollback steps. No backup
was created in this batch.

## Database/client separation findings

- Central production database URL, username, and password are externalized
  through `CYBNEXIS_DATABASE_*` variables. Its production pool and TLS
  settings are configuration-driven.
- Central `dev` defaults to H2, but the same database URL environment
  variable can override that default. The profile split exists, but an
  explicit guard against an accidental external database in `dev` was not
  established.
- The desktop launcher now requires a valid CENTRAL backend selection and
  constructs a central-only `MainFrame`; it no longer initializes
  `DatabaseManager`, local user authentication, or local repositories.
- The central-only desktop exposes Dashboard, Network Monitor, Alerts, and
  Incidents. Local-only threat intelligence, graph, forensics, blocklist,
  and administration panels are not exposed. There is no LEGACY fallback.
- The checked-in `db.*` settings and `CYBNEXIS_DB_*` environment variables
  remain for repository-level/legacy tooling and optional database tests;
  they are not used by the desktop launcher.
- The configured central API and OIDC provider are still disabled/unavailable
  on this host. Therefore no authenticated central readback was exercised,
  and this software-path change is not end-to-end deployment qualification.
- No quoted literal database credential was found in the scanned production
  source/config trees or inspected packaged archives. Desktop and central
  configurations use environment references; this does not verify runtime
  secret stores or process environments.

## Software verification and operational boundary

- Java 21.0.12 compiled all 145 desktop source and test files with
  `javac --release 17`.
- The configured desktop `com.cybnexis.TestSuite` passed, including the new
  central-only backend-selection and sidebar tests. The optional repository
  database integration test was skipped because
  `CYBNEXIS_RUN_DB_TESTS` was not enabled.
- No MariaDB service, account, credential, TLS option, listener, firewall
  rule, database, or retained record was changed. No remote network was
  probed, and no genuine exporter integration was completed.
- The launcher architecture blocker is resolved in software, but live OIDC
  authentication, central API health, central database persistence, and
  end-to-end telemetry remain unverified. Phase 4 is PARTIAL and deployment
  is NOT QUALIFIED.
