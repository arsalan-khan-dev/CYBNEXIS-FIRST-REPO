# CYBNEXIS Batch 23 — MariaDB Security Assessment and Owner Action Plan

**Assessment date:** 2026-11-30  
**Assessment mode:** read-only local inspection  
**Infrastructure changes:** none

## Executive finding

The active XAMPP MariaDB instance accepts a TCP connection to its root account
without a password from the local machine. The server listens on wildcard IPv4
and IPv6 addresses, and MariaDB TLS is disabled. Remote reachability and
firewall policy were not tested. Treat this as a **high-priority owner security
issue** until the account and network exposure are reviewed and corrected
under an approved change window.

No passwords, password hashes, authentication strings, or other credential
material were queried or included in this report.

## Observed environment

| Item | Read-only observation |
|---|---|
| Active instance | `mysqld.exe`, PID 17264, launched from `C:\xampp\mysql\bin\my.ini`; no matching Windows MariaDB/MySQL service was found. |
| Version | MariaDB 10.4.32. |
| Configuration | `port=3306`; XAMPP basedir/data directory. No active `bind-address` or `skip-grant-tables` directive was found; the loopback bind examples in `my.ini` are commented out. |
| Runtime bind/network variables | `bind_address=NULL`, `skip_networking=0`; `have_ssl=DISABLED`. |
| Current listeners | `0.0.0.0:3306` and `[::]:3306`, both owned by PID 17264. No remote connection probe was performed. |
| Grant-table startup mode | No `--skip-grant-tables` process argument or active config directive was observed. MariaDB 10.4 returned no row for `SHOW VARIABLES LIKE 'skip_grant_tables'`; this absence is not used as proof of account security. |
| Root login | A local TCP connection to `127.0.0.1` with no password succeeded and returned `CURRENT_USER() = root@localhost`. Root plugin metadata was blank in `mysql.user`; the inspected `mysql.global_priv` record exposed only an `access` key. The effective root authentication plugin was not conclusively resolved without inspecting potentially sensitive account-definition data. |
| Application account | `cybnexis_app@localhost` uses `mysql_native_password`; a no-password login attempt was denied. Its observed `cybnexis` grants include SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, and REFERENCES. The configured password was not read or tested. |
| CYBNEXIS database | The `cybnexis` schema exists and has 12 tables. No retained telemetry rows were read or changed for this assessment. |

## CYBNEXIS connectivity requirements and gaps

- Desktop [config.properties](../src/config.properties) points to
  `jdbc:mysql://localhost:3306/cybnexis`, sets `sslMode=DISABLED`, and leaves
  `db.username` blank by default. [AppConfig.java](../src/com/cybnexis/config/AppConfig.java)
  permits `CYBNEXIS_DB_URL` and `CYBNEXIS_DB_USERNAME` environment overrides
  and reads the database password from `CYBNEXIS_DB_PASSWORD`.
- The environment of any separately running desktop process was not inspected;
  its effective username, password, and connection success remain unknown.
- The desktop no-password default is not evidence that the app account is
  passwordless: a no-password login to `cybnexis_app` was denied.
- The running central service was observed in the `dev` profile. That profile
  defaults to an in-memory H2 database. Production configuration requires
  explicit database settings and TLS/mTLS; the central service was not shown
  to use this XAMPP MariaDB instance.

## Prioritized owner action plan

Every action below changes infrastructure or credentials and **requires owner
approval**. None was performed.

1. **Contain network exposure.** Review intended desktop/database topology.
   If the database is local-only, bind it to loopback for both address
   families and block inbound TCP/3306 in the host firewall. If remote clients
   are explicitly required, restrict the listener and firewall to the
   approved isolated interface and client set. Validate the effective IPv4
   and IPv6 listeners after the approved change.
2. **Remove passwordless administrative access.** Review all root account
   host entries and authentication methods. Establish a controlled local
   administration path with strong unique credentials; prohibit remote root
   access. Do not copy credentials into source or reports.
3. **Enforce transport protection where the connection leaves the host.**
   Plan certificate-backed MariaDB TLS, enable it only after certificates,
   trust, client compatibility, and rollback are approved, and configure
   clients to verify the server identity. The current server reports TLS
   disabled and desktop JDBC explicitly disables SSL.
4. **Review application privileges and credential ownership.** Confirm the
   actual desktop account under owner control. Keep routine application
   access separate from schema migration/admin privileges where feasible;
   review CREATE/ALTER/INDEX/REFERENCES grants against application needs.
   Rotate credentials only through an approved process.
5. **Plan a supported-version upgrade.** Inventory compatibility, backups,
   recovery, and application-driver behavior in an isolated copy before
   scheduling an owner-approved upgrade from the observed 10.4.32 instance.
6. **Validate safely after approval.** Use a disposable/approved test schema
   or clone, verify authentication, least privilege, TLS, listener scope, and
   application connectivity, then perform any production change only under
   the owner's change and backup procedures.

## Explicitly not determined

- External reachability or firewall allow/deny rules.
- The actual password or authentication string for any account.
- The desktop process's effective credentials or successful connection.
- Whether a production central service uses MariaDB.
- Whether any database data is backed up or retained by an owner-defined
  policy.

No password, account, bind address, firewall rule, service, database, schema,
or retained record was changed.
