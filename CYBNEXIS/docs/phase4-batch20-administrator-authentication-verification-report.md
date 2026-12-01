# CYBNEXIS — Batch 20 Administrator Authentication Verification Report

## Provisioning flow

Initial administrator creation is performed by
[UserService.createInitialAdmin](../src/com/cybnexis/service/UserService.java:81-98).
The flow:

1. verifies that no user exists;
2. validates username and replacement-password length;
3. hashes the supplied password with PBKDF2;
4. sets the `ADMIN` role;
5. inserts the account through the repository;
6. logs initial-administrator creation.

[InitialAdminDialog](../src/com/cybnexis/ui/dialogs/InitialAdminDialog.java:70-98)
supplies the password and clears password arrays after use.

## Normal login flow

[UserService.authenticate](../src/com/cybnexis/service/UserService.java:49-73)
finds the active username and selects PBKDF2 or migration-only legacy verification.
It does not call legacy verification as normal password verification.
The legacy result is returned to the UI only as a migration candidate.

[LoginDialog](../src/com/cybnexis/ui/dialogs/LoginDialog.java:98-170)
does not finish login when `requiresCredentialChange` is true. It opens password
replacement and calls `finishLogin` only after `changeOwnPassword` succeeds.

## Legacy fallback determination

No hard-coded password constant or shared-credential comparison remains in the
inspected source. Legacy SHA-256 verification remains available only under
`verifyLegacyPasswordForMigration`; normal `verifyPassword` rejects legacy-format
hashes at [HashUtil.java](../src/com/cybnexis/util/HashUtil.java:124-130).

No alternate legacy login branch or application bypass was found.

## Role and missing credential behavior

Administrator operations use `requireAdministrator` and re-read the current
user from the repository. Missing/null users, inactive users and non-admin
performers fail closed. Missing username/password data in the login UI is
rejected before authentication.

## Static confidence

**Source-level PASS for absence of the original hard-coded credential path**
and for legacy verification isolation. This is not live account or role
verification.

**Runtime verification required:**

- legacy and modern account login;
- first-administrator provisioning;
- last-login/audit behavior after migration;
- wrong/missing credential rejection;
- role/permission enforcement after migration.
