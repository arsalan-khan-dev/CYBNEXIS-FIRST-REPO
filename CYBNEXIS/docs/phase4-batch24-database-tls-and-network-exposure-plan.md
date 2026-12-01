# CYBNEXIS Batch 24 — Database TLS and Network Exposure Plan

**Status:** Plan only; no owner authorization to change MariaDB or Windows
Firewall was provided.

## Read-only baseline

- XAMPP MariaDB 10.4.32, PID 14396, `C:\xampp\mysql\bin\my.ini`.
- Port 3306, runtime `bind_address=NULL`, `skip_networking=0`,
  `have_ssl=DISABLED`; current listeners were `0.0.0.0:3306` and
  `[::]:3306`.
- `my.ini` has no active `bind-address` entry; loopback examples are
  commented.
- Windows Firewall Domain, Private, and Public profiles were enabled with
  default actions reported as `NotConfigured`. Effective inbound port-rule
  enumeration failed with a `CimException`; rule scope and reachability are
  **unverified**.
- Passwordless local root TCP access was confirmed. No external connection
  attempt was made.

## Owner-approved change sequence

Do not execute the following until the database owner approves the target
topology, maintenance window, backup, and rollback. Replace placeholders
locally; never place a credential in a command argument or this report.

### 1. Inventory, backup, and restore rehearsal

Use only a protected owner-controlled console. These read-only queries avoid
password/hash fields:

```sql
SELECT VERSION(), @@port, @@bind_address, @@skip_networking, @@have_ssl;
SELECT User, Host, plugin FROM mysql.user WHERE User IN ('root', 'cybnexis_app');
SELECT User, Host, Db, Select_priv, Insert_priv, Update_priv, Delete_priv,
       Create_priv, Alter_priv, Index_priv, References_priv
FROM mysql.db WHERE Db='cybnexis';
```

Before any edit, copy the exact active file to a unique protected backup:

```powershell
Copy-Item -LiteralPath 'C:\xampp\mysql\bin\my.ini' `
  -Destination 'C:\xampp\mysql\bin\my.ini.batch24-20261130.bak'
```

After confirming table engines and backup impact, an owner may create a
logical backup using an approved backup account; `--password` prompts
interactively and does not put the password in the command line:

```powershell
& 'C:\xampp\mysql\bin\mysqldump.exe' --no-defaults `
  --host=127.0.0.1 --user=<APPROVED_BACKUP_ACCOUNT> --password `
  --single-transaction --routines --events --triggers --databases cybnexis `
  --result-file='D:\<OWNER_APPROVED_BACKUP_DIRECTORY>\cybnexis-before-hardening.sql'
```

`--single-transaction` is a consistent snapshot only for transactional
tables. If any table is nontransactional, use an owner-approved quiesce or
backup method. Verify checksums and rehearse a restore into an isolated copy;
never test a restore over the retained database.

### 2. Restrict bind and firewall scope

For a confirmed **local-only** topology, an owner can set this under the
`[mysqld]` section of the backed-up `my.ini`:

```ini
bind-address=127.0.0.1
```

Then configure desktop clients to use `127.0.0.1` during any approved
transition. Do not use wildcard binding. If an approved remote central
service is required instead, bind only to its designated private interface
and apply a reviewed firewall allow rule limited to that central host; do
not copy the local-only setting blindly.

Firewall review commands (read-only):

```powershell
Get-NetFirewallProfile
Get-NetFirewallRule -PolicyStore ActiveStore -Direction Inbound -Enabled True
```

After an owner identifies existing broad allow rules and approves a rule
change, a narrowly scoped example is:

```powershell
New-NetFirewallRule `
  -DisplayName 'CYBNEXIS MariaDB from approved central host' `
  -Direction Inbound -Action Allow -Protocol TCP -LocalPort 3306 `
  -RemoteAddress '<APPROVED_CENTRAL_HOST_IP>' -Profile Domain,Private
```

This example **does not remove existing broad rules**. The firewall owner
must review and disable only specifically identified rules that conflict
with the approved policy. Do not create an allow rule until the source host
and active profile are confirmed.

### 3. TLS and account policy

For approved remote database use, first provision server identity and trust
material through the organization PKI. A planned MariaDB server configuration
uses protected paths:

```ini
ssl_ca=C:/<APPROVED_PKI_PATH>/db-ca.pem
ssl_cert=C:/<APPROVED_PKI_PATH>/db-server-cert.pem
ssl_key=C:/<PROTECTED_PRIVATE_KEY_PATH>/db-server-key.pem
```

Validate MariaDB 10.4 compatibility and certificate permissions before
enabling this configuration. Once the service proves TLS is available, the
approved application account can be constrained to TLS:

```sql
ALTER USER '<APPROVED_RUNTIME_USER>'@'<APPROVED_CLIENT_HOST>' REQUIRE SSL;
```

Only after TLS is verified should the client URL use:

```text
jdbc:mysql://<APPROVED_DB_HOST>:3306/cybnexis?serverTimezone=UTC&sslMode=VERIFY_IDENTITY
```

Do not apply `REQUIRE SSL` before server certificates and clients are ready;
it can make the application unavailable. Do not use `sslMode=DISABLED`,
trust-all certificates, or HTTP fallbacks.

Credential changes must be entered via an approved secret-management/admin
workflow, not substituted into shell history or reports. Do not lock root
until an alternate tested administrator exists. Split migration and runtime
accounts only after required SQL operations are enumerated and tested.

### 4. Restart and post-change verification

The instance is XAMPP-launched, not a registered Windows MySQL service.
After a change is approved, use the owner-controlled XAMPP management
procedure to restart the **same** instance; do not start a duplicate
`mysqld.exe`.

Verify locally after the approved restart:

```powershell
Get-NetTCPConnection -LocalPort 3306 -State Listen |
  Select-Object LocalAddress,LocalPort,OwningProcess
```

```sql
SELECT VERSION(), @@port, @@bind_address, @@skip_networking, @@have_ssl;
SELECT CURRENT_USER();
```

Then verify application authentication and `SELECT 1` from the approved
application host, confirm TLS identity validation, and check central
read/write transactions against a disposable test schema. Do not validate
against retained data by inserting or deleting test rows.

## Rollback

1. If bind/TLS changes prevent startup, use the XAMPP owner procedure to stop
   the same instance, restore the exact protected `my.ini` backup, and restart
   it. Restoring the previous wildcard bind reintroduces the exposure; do so
   only under owner security approval and a time-bounded mitigation.
2. Remove only the firewall rule created for this change after verifying its
   exact identity:

   ```powershell
   Get-NetFirewallRule -DisplayName 'CYBNEXIS MariaDB from approved central host'
   Remove-NetFirewallRule -DisplayName 'CYBNEXIS MariaDB from approved central host'
   ```

3. Restore account grants from the owner-maintained privilege record and
   restore credentials only through the approved secret manager. Do not
   restore an exposed verifier or reintroduce passwordless access.
4. If data recovery is required, restore only into an isolated recovery
   instance first. Never overwrite or migrate the retained `cybnexis`
   database as a rollback shortcut.

No command in this plan was executed.
