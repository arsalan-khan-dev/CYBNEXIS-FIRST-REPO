# CYBNEXIS — Batch 20 Post-Remediation Security Audit

**Audit date:** 2026-11-28  
**Scope:** Independent source review of Batch 19 changes only.  
**Execution status:** No source modification, test, build, application, database,
service, VM, container, network or infrastructure action was performed.

## Executive conclusion

The three original Batch 18 findings are substantially addressed in source:

1. The hard-coded legacy administrator credential and credential comparison
   are no longer present.
2. Normal password verification rejects legacy SHA-256 hash formats; legacy
   SHA-256 verification is isolated behind an explicitly named migration method.
3. CSV text fields pass through a shared formula-neutralization boundary.

Two source-level issues remain:
1. The legacy hash migration's last-login/audit state is not in the same explicit
   transaction as the password update.
2. Runtime cross-process/multi-thread migration behavior still requires validation,
   although the password update now uses a compare-and-set condition.

Batch 20 follow-up source fixes narrow CSV negative matching to strict full-cell
numeric syntax and add a repository compare-and-set password update. No test or
runtime process was executed.

One hardening gap should be treated as a follow-up:

- A leading negative sign should be neutralized unless the entire cell strictly
  matches an approved numeric grammar.

The audit did not identify a source-level alternate administrator credential,
legacy authentication bypass, password/secret logger, or alternate CSV writer
for the reviewed application paths.

**Batch 20 does not change deployment qualification.** Phase 4 Step 5 remains
**PARTIAL** and deployment remains **NOT QUALIFIED FOR PILOT DEPLOYMENT**.

## Findings

| ID | Severity | Area | Result |
|---|---|---|---|
| P20-001 | Medium | CSV export | Remediated in source; strict full-cell negative numeric matching now prevents mixed formula/text from qualifying. Spreadsheet behavior remains NOT VERIFIED. |
| P20-002 | Medium | Password migration | Compare-and-set previous hash/salt guard is implemented. Last-login/audit transaction semantics and concurrency behavior remain NOT VERIFIED. |
| P20-003 | Low | CSV whitespace / Unicode | `Character.isWhitespace` handling is broad but not proof of spreadsheet behavior for every Unicode/control character. |

Runtime behavior is NOT VERIFIED for all findings.

## Independent verification

### Administrator authentication

No hard-coded credential constant or comparison was found in the repository
source search. Initial administrator creation remains a first-user setup path
that validates an explicitly supplied password and stores a PBKDF2 hash.

### Password migration

Normal `verifyPassword` rejects non-PBKDF2 hashes. Legacy verification is
reachable only through `authenticate`/`changeOwnPassword` migration call paths
and `verifyLegacyPasswordForMigration`, not normal authentication.

The UI does not call `finishLogin` until password replacement succeeds.

### CSV exports

Alert, incident and audit export methods call the common `csv()` helper.
`ReportGenerator` delegates both CSV reports to those methods. No alternate
CSV writer for application alert/incident/audit exports was found.

## Runtime verification required

- login/migration with modern, legacy and wrong passwords;
- concurrent password migration/reset behavior;
- migration database/audit failure injection;
- representative spreadsheet opening for formula-leading values;
- strict negative numeric compatibility;
- Unicode whitespace/control-character compatibility.
