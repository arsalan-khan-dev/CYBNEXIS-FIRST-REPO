# CYBNEXIS — Batch 21 Final Security Verification Report

**Audit date:** 2026-11-28  
**Scope:** Independent source review of Batch 20 fixes and Batch 19 remediations.
No source modification, test, fixture execution, application execution,
database access or infrastructure action was performed.

## Executive conclusion

The CSV fix is structurally improved: a full-string numeric pattern prevents
mixed negative text such as `-1+SUM(...)` from qualifying as a numeric value.
Every reviewed application CSV export uses the shared `csv()` boundary.

Automatic weak-PBKDF2 rehash and administrator reset now use compare-and-set
with the verified old hash/salt. The remaining gaps are database concurrency
and last-login/audit transaction semantics, not the original unconditional
password replacement.

## Findings

| ID | Severity | Area | Source evidence | Status |
|---|---|---|---|---|
| P21-001 | Medium | Password rehash race | [UserService.java](../src/com/cybnexis/service/UserService.java:65-72) vs [UserRepository.java](../src/com/cybnexis/repository/UserRepository.java:102-119) | REMEDIATED IN SOURCE / RUNTIME OPEN |
| P21-002 | Medium | Administrator reset race | [UserService.java](../src/com/cybnexis/service/UserService.java:188-194) vs [UserRepository.java](../src/com/cybnexis/repository/UserRepository.java:102-119) | REMEDIATED IN SOURCE / RUNTIME OPEN |
| P21-003 | Low | CSV full-width/Unicode formula characters | [CSVExporter.java](../src/com/cybnexis/util/CSVExporter.java:82-112) | SOURCE IMPROVED / RUNTIME OPEN |
| P21-004 | Low | Static fixture coverage | [CSVExportSecurityTest.java](../test/com/cybnexis/util/CSVExportSecurityTest.java:13-67) | EXPANDED / NOT EXECUTED |

No source-level alternate CSV writer or legacy authentication fallback was
identified. Runtime spreadsheet behavior and database concurrency are not
verified.

**Phase 4 Step 5 remains PARTIAL. Deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.**
