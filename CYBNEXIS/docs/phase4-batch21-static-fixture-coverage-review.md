# CYBNEXIS — Batch 21 Static Fixture Coverage Review

The fixture is [CSVExportSecurityTest](../test/com/cybnexis/util/CSVExportSecurityTest.java).
It is an executable Java test fixture, despite the Batch 20 description; it
should not be claimed as execution evidence.

## Cases covered

1. Export of `-1+SUM(1,1)` into an alert title.
2. Check that the exported text contains the apostrophe-neutralized cell.
3. Reflection access to `neutralizeSpreadsheetFormula`.
4. `-123.45` remains unchanged as a legitimate negative numeric value.
5. ASCII and full-width formula prefixes, tab, CR/LF and BOM cases are checked.
6. `-1.25e-3` remains unchanged as a legitimate negative exponent.

The fixture therefore covers the P20-001 mixed-negative and legitimate
negative cases.

It now includes direct neutralizer cases for `=`, `+`, `@`, full-width
formula characters, tabs, CR, LF, BOM and exponent negative numbers.

## Cases not covered

- commas, quote escaping and embedded multiline text;
- public incident resolution-note and audit-log exports;
- report entry-point behavior beyond direct alert export;
- spreadsheet application parsing.

## Fixture quality

The export assertion is meaningful for mixed-negative text and uses the real
export method. The reflection assertion for `-123.45` is meaningful for a
simple negative numeric compatibility case, but private-reflection testing can
be bypassed by implementation changes unless integrated with public export
behavior.

The fixture creates a temporary file and deletes it after the check.

## Runtime cases still required

Supported spreadsheet applications must be used to verify formula evaluation,
CSV parsing, apostrophe display, locale numeric behavior and Unicode/control
prefix handling. Fixture execution alone would not establish compatibility.
