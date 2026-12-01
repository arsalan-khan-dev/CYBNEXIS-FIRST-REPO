# CYBNEXIS — Batch 19 Security Remediation Report

**Date:** 2026-11-28  
**Scope:** Remediation of the three source findings confirmed by Batch 18.
No test or application execution was performed.

## Findings disposition

| Finding | Disposition | Modified source |
|---|---|---|
| Legacy hard-coded admin credential path | REMEDIATED IN SOURCE | [UserService.java](../src/com/cybnexis/service/UserService.java:50-82), [LoginDialog.java](../src/com/cybnexis/ui/dialogs/LoginDialog.java:125-190) |
| Unsalted/fast SHA-256 password verification | REMEDIATED IN SOURCE through migration-only verification | [HashUtil.java](../src/com/cybnexis/util/HashUtil.java:124-158), [UserService.java](../src/com/cybnexis/service/UserService.java:50-82) |
| CSV formula injection | REMEDIATED IN SOURCE at export boundary | [CSVExporter.java](../src/com/cybnexis/util/CSVExporter.java:19-91) |

No source process was started and no test suite or application was executed.
No database record or schema was changed. Existing user records remain
unchanged until a successful runtime password migration.

## Implemented authentication changes

The hard-coded administrator credential constant and credential comparison
were removed. Legacy accounts now enter the normal migration flow: legacy hash
verification proves the current password, but no login update or audit-complete
login occurs until a new unique password is chosen and stored with PBKDF2.

Modern PBKDF2 verification remains unchanged. Low-iteration PBKDF2 records are
still recognized as modern-format, verified securely, and rehashed after
successful login.

## Implemented password changes

Normal `verifyPassword` methods now reject non-PBKDF2 hashes. A separate
`verifyLegacyPasswordForMigration` method is the only legacy SHA-256 verifier.
It is used only to prove the current password before forced password replacement
and is not used to complete normal login or upgrade without user action.

The existing SHA-256 functions remain for evidence integrity and are not used
as password-storage schemes.

## Implemented CSV changes

All alert, incident and audit text fields pass through one CSV cell helper.
The helper preserves CSV quoting and UTF-8 output. It prefixes formula-leading
text with an apostrophe after leading whitespace. Formula triggers include
`=`, `+`, `@`, and a leading `-` that is not a syntactic negative number.
Leading whitespace, tab, CR and LF are considered.

Ordinary negative numeric strings such as `-123` and `-.5` remain unchanged.
Values beginning `-` followed by text or formula syntax are neutralized.

## Static verification

Static source review confirmed:

- no hard-coded legacy credential constant/comparison remains;
- legacy verification is referenced only by migration/authentication change
  paths and is not normal verification;
- initial administrator creation still uses PBKDF2 and role enforcement;
- every inspected CSV export method uses the common `csv()` helper;
- no database, schema or retained record access was added or changed.

## Runtime verification still required

- legacy account migration positive/negative login;
- role and authorization after migration;
- PBKDF2 low-iteration rehash;
- legacy wrong-password rejection;
- formula fields in alert, incident and audit CSV exports;
- representative spreadsheet opening behavior;
- UTF-8 and negative-number compatibility.

No runtime PASS is claimed.
