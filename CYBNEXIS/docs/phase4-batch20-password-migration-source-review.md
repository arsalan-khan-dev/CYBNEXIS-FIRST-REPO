# CYBNEXIS — Batch 20 Password Migration Source Review

## New password hashing

[HashUtil.hashPassword](../src/com/cybnexis/util/HashUtil.java:102-121)
generates a fresh salt for new passwords and encodes PBKDF2-HMAC-SHA-256.
The implementation uses 310,000 iterations, a 16-byte salt and a 256-bit key.

## Normal verification

[HashUtil.verifyPassword](../src/com/cybnexis/util/HashUtil.java:124-130)
accepts only PBKDF2-format hashes. Legacy SHA-256 is not a normal fallback.
It validates iteration bounds, salt length and derived-key length before
constant-time comparison.

## Legacy migration verification

[verifyLegacyPasswordForMigration](../src/com/cybnexis/util/HashUtil.java:138-146)
requires the stored hash to be 64 hexadecimal characters and optionally uses
the legacy salt. It performs fast SHA-256 verification and returns only
whether the migration current password matches.

It cannot complete login alone. [UserService](../src/com/cybnexis/service/UserService.java:49-63)
returns a migration candidate, and [changeOwnPassword](../src/com/cybnexis/service/UserService.java:101-120)
requires a replacement password and re-verifies current credentials before
writing the PBKDF2 hash.

## Finding P20-002 — migration state and concurrency

`changeOwnPassword` first updates `password_hash`/`salt`, then separately
updates `last_login`, then writes an audit event. There is no explicit
transaction encompassing all three operations.

Repository `updatePassword` affects one user ID and throws if no row was
updated ([UserRepository.java](../src/com/cybnexis/repository/UserRepository.java:93-99)).
However, an update is not guarded by the expected previous hash, and multiple
concurrent migration/reset calls can both pass verification before writing.

The source does not silently authenticate after a migration failure:
`LoginDialog` completes login only after `changeOwnPassword` returns
successfully. Nevertheless, partial repository/audit outcomes can leave
an account migrated while the UI reports failure.

Source follow-up:

- password replacement now uses `updatePasswordIfMatches` with expected
  password hash and salt in the SQL predicate
  ([UserRepository.java](../src/com/cybnexis/repository/UserRepository.java:101-119),
  [UserStore.java](../src/com/cybnexis/repository/UserStore.java));
- a concurrent replacement causes the migration to fail closed;
- last-login and audit operations remain separate and require runtime failure
  and transaction policy review.

## Secret exposure

Password arrays are cleared in UI and HashUtil where practical. Password
strings are converted temporarily and not included in error/log messages.
The repository stores password hashes and salts by prepared statement.

## Runtime verification required

- migration correct/wrong password;
- concurrent migration/reset;
- database/audit failure injection;
- modern PBKDF2 rehash;
- no partial credential or silent authentication;
- no password/salt/hash logging.
