# CYBNEXIS — Batch 21 Password Migration Concurrency Review

## Compare-and-set migration

[changeOwnPassword](../src/com/cybnexis/service/UserService.java:101-121)
captures the current hash and salt, generates the replacement PBKDF2 hash, and
calls `updatePasswordIfMatches`.

[UserRepository.updatePasswordIfMatches](../src/com/cybnexis/repository/UserRepository.java:102-119)
updates `password_hash` and `salt` only when the user ID, old hash and old salt
all match. A failed update returns false and `changeOwnPassword` fails closed
with a concurrency error.

## Legacy migration

Normal verification rejects a legacy SHA-256 hash. Legacy verification is
limited to `verifyLegacyPasswordForMigration`, and no login completes until
`changeOwnPassword` succeeds.

## P21-001 — stale automatic PBKDF2 rehash

[authenticate](../src/com/cybnexis/service/UserService.java:65-72) verifies an
older PBKDF2 hash, captures the verified old hash/salt, creates a replacement
PBKDF2 hash, and calls `updatePasswordIfMatches`.

If the old credential changed during verification, the repository predicate
fails and authentication throws a concurrency error rather than updating stale
credentials. Database concurrency remains runtime-dependent.

## P21-002 — administrator reset stale-write risk

[changePassword](../src/com/cybnexis/service/UserService.java:188-194) captures
the target old hash/salt and calls `updatePasswordIfMatches`. A concurrent
change makes the update fail and prevents an ambiguous stale overwrite.
Last-login/audit/transaction semantics still require runtime validation.

## Secrets

HashUtil exposes no password/hash in normal logs or exceptions. Repository SQL
uses parameters. Migration and login errors do not include credential values.

## Runtime database verification required

- concurrent login/rehash versus administrator reset;
- concurrent login/rehash versus self-service change;
- compare-and-set on the target database engine;
- stale migration losing and failing closed;
- no stale password becoming valid again;
- no legacy or modern hash downgrade.
