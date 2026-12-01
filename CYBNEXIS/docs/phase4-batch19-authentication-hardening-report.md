# CYBNEXIS — Batch 19 Authentication Hardening Report

## Call path before remediation

1. `LoginDialog` calls `UserService.authenticate`.
2. `UserService` verified legacy SHA-256 or modern PBKDF2.
3. `requiresCredentialChange` recognized only an administrator username and
   a legacy-format hash plus a fixed credential comparison.
4. The UI opened a replacement-password dialog and `changeOwnPassword` stored
   a modern PBKDF2 hash.

The fixed credential branch has been removed.

## Call path after remediation

1. `LoginDialog` calls `UserService.authenticate`.
2. Modern PBKDF2 hashes use normal password verification.
3. Legacy-format hashes use migration-only SHA-256 verification.
4. Legacy users return to the UI only as a migration candidate; no login audit,
   last-login update or session completion occurs.
5. `LoginDialog` requests a unique replacement password.
6. `changeOwnPassword` verifies the current modern or migration password and
   stores a fresh 16-byte-salt PBKDF2 hash.
7. The UI completes login only after the replacement succeeds.

## Compatibility

- Existing modern PBKDF2 accounts retain their normal login behavior.
- PBKDF2 hashes below the current 310,000 iteration threshold remain
  verifiable and are rehashed after successful login.
- Legacy accounts require password migration. The application does not reset,
  mutate or delete them before a successful current-password proof.
- There is no emergency bypass or hard-coded provisioning credential.
- Initial administrator provisioning still requires an explicitly entered
  password and uses `HashUtil.hashPassword`.

## Security properties

- Normal `verifyPassword` does not accept legacy hashes.
- Legacy verification is exposed under an explicitly migration-only method.
- Legacy login cannot update last-login or complete login before replacement.
- Password arrays are retained in UI/method flows and cleared after use.
- No passwords, salts or complete hashes are logged.

## Remaining blocker

An existing legacy account cannot be migrated silently. It must supply the
current password and choose a replacement password. If a legacy account cannot
provide or recover its current credential, an owner-approved account reset
process is required. Batch 19 does not reset or modify any account.
