# CYBNEXIS — Batch 19 Password Hash Migration Design

## Existing formats

### Modern

`pbkdf2-sha256$<iterations>$<base64-salt>$<base64-derived-key>`

The implementation uses PBKDF2-HMAC-SHA-256 with a 16-byte random salt and
310,000 iterations for new passwords.

### Legacy

A 64-character SHA-256 hash, optionally associated with a legacy salt string.
Some legacy records may have an empty salt. Legacy verification has been
separated from normal authentication.

SHA-256 remains implemented for evidence-integrity functions only.

## Migration algorithm

1. Find active user by username.
2. Detect PBKDF2 format.
3. If PBKDF2:
   - verify the password normally;
   - rehash if iteration count is below the current threshold;
   - update last-login and audit success.
4. If legacy:
   - verify through `verifyLegacyPasswordForMigration`;
   - return the user to the UI as a migration candidate;
   - do not update last-login or complete login;
   - require a unique replacement password meeting 12-128 character rules;
   - re-verify the current legacy password and replace it with PBKDF2;
   - update last-login and record a password-change audit.

## Safety properties

- Normal authentication never accepts a legacy hash.
- Legacy verification cannot persist as a permanent login fallback.
- Each replacement password receives a fresh random 16-byte salt.
- Empty-salt legacy records can be migrated only after the current password is
  proved and a replacement is entered.
- A wrong legacy password is rejected.
- No database schema or existing record is changed automatically in this batch.

## Compatibility decision

This is a rehash-on-successful-password-change design rather than silent legacy
hash rewriting. It preserves legitimate users and avoids an administrator reset
without explicit user credential proof.

The migration dialog applies to any legacy-format account, not only the former
administrator naming pattern. Therefore no hard-coded credential or username
exception is retained.

## Runtime evidence still required

- new account PBKDF2 format and encoded length;
- legacy correct/wrong password migration;
- modern correct/wrong password login;
- low-iteration PBKDF2 rehash;
- audit/last-login behavior;
- failure handling during password update;
- no legacy hash remains after successful migration.
