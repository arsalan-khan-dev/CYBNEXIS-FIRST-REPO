# CYBNEXIS — Batch 21 Remaining Runtime Verification Register

## Password and migration

| Item | Status | Required evidence |
|---|---|---|
| Weak-PBKDF2 automatic rehash race | SOURCE REMEDIATED / RUNTIME NOT VERIFIED | Concurrent database reset/change versus login rehash; stale password must fail. |
| Administrator reset race | SOURCE REMEDIATED / RUNTIME NOT VERIFIED | Concurrent reset versus stale migration; policy and final password are deterministic. |
| Compare-and-set self-service migration | NOT VERIFIED | Target database update count and stale migration failure. |
| Legacy migration | NOT VERIFIED | Correct/wrong password, no silent login and successful PBKDF2 replacement. |
| Modern hash downgrade | NOT VERIFIED | No valid stored hash becomes weaker or stale. |
| Credential logging | NOT VERIFIED | Runtime logs/exceptions contain no password, salt or complete hash. |

## CSV/spreadsheet

| Item | Status | Required evidence |
|---|---|---|
| Strict negative matching | SOURCE VERIFIED / RUNTIME NOT VERIFIED | Mixed text neutralized and negative numbers preserved in public exports. |
| `=`, `+`, `@` | SOURCE VERIFIED / RUNTIME NOT VERIFIED | Exact exported output and spreadsheet behavior. |
| Whitespace/CR/LF/tab | SOURCE VERIFIED / RUNTIME NOT VERIFIED | Exact exported output and spreadsheet behavior. |
| Unicode/full-width/control | SOURCE IMPROVED / RUNTIME NOT VERIFIED | Supported spreadsheet behavior for full-width and invisible prefixes. |
| Quoting/line breaks | NOT VERIFIED | CSV parser round-trip for quotes, commas and embedded line breaks. |

## Static-only outcome

No runtime PASS is claimed. Source confidence is high for the compare-and-set
self-service migration and strict numeric matcher, but medium for database
concurrency and low for spreadsheet/Unicode behavior.
