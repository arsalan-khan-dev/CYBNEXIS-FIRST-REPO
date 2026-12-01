# CYBNEXIS — Batch 20 CSV Export Security Verification Report

## Export coverage

The implementation has three CSV methods:

- [exportAlerts](../src/com/cybnexis/util/CSVExporter.java:21-35);
- [exportIncidents](../src/com/cybnexis/util/CSVExporter.java:37-52);
- [exportAuditLog](../src/com/cybnexis/util/CSVExporter.java:54-68).

All exported text fields use `csv()`. The `ReportGenerator` alert and incident
methods delegate directly to `CSVExporter`, and no alternate application CSV
writer was found for those fields.

## Neutralization behavior

`csv()` trims only for formula-character detection and prefixes formula-like
text with an apostrophe.

Formula triggers:

- `=`;
- `+`;
- `@`;
- `-` unless the next character is a digit or period.

Leading `Character.isWhitespace` characters are skipped for trigger detection.
The original value is retained for the apostrophe prefix, not rewritten.

CSV commas, quotes, CR and LF are then quoted/escaped. UTF-8 is used.

## Finding P20-001 — negative mixed text
P20-001 was remediated at source level. The negative branch now requires the
whole value to match an explicit negative/decimal/exponent numeric pattern
([CSVExporter.java](../src/com/cybnexis/util/CSVExporter.java:9-12),
[CSVExporter.java](../src/com/cybnexis/util/CSVExporter.java:89-94)).
Mixed strings such as `-1+SUM(...)` no longer qualify as numeric and receive
the apostrophe neutralizer.
- preserve locale/decimal grammar explicitly.

## Whitespace and Unicode

Character whitespace is handled by Java code points as `char` values. CR/LF
are separately quote-escaped. Unicode whitespace or format characters may not
all have predictable spreadsheet behavior. The audit did not prove runtime
spreadsheet acceptance or rejection.

## Quoting limitations

CSV quotes are retained for delimiter safety, but they are not the formula
injection defense. Formula neutralization remains required and is present
before quote escaping.

## Negative numeric compatibility

Syntactically numeric `-123`, `-123.45` and `-.5` remain potential compatibility
examples. Runtime spreadsheet and parser verification is required.

## Runtime verification required

- `=`, `+`, `@`;
- mixed negative formula strings;
- strict negative decimals and integers;
- leading spaces/tabs/CR/LF;
- Unicode whitespace/BOM/control characters;
- comma, quote and embedded-line-field handling;
- alternate/report export paths;
- Excel and other supported spreadsheet behavior.
