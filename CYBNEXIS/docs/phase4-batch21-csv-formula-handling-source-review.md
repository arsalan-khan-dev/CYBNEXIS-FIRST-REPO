# CYBNEXIS — Batch 21 CSV Formula Handling Source Review

## Strict negative matching

[CSVExporter](../src/com/cybnexis/util/CSVExporter.java:22-23) defines an
ASCII numeric pattern for negative integers, decimals and exponent values.
The pattern is:

`-?(?:\d+(?:\.\d*)?|\.\d+)(?:[Ee][+-]?\d+)?`

It is matched against the entire string. A value such as `-1+SUM(1,1)` does
not match and is formula-neutralized. Negative integers and decimal values
that match the pattern remain unchanged.

## Formula prefixes

Leading whitespace is skipped only for detection. `=`, `+`, `@` trigger
neutralization. `-` triggers only if the complete string is not numeric.
Carriage return, line feed and tab remain whitespace for detection and
multiline cells remain CSV-quoted.

## Full-width and Unicode cases

Full-width `＝`, `＋`, `－`, and `＠` are now recognized for detection.
Whitespace, control and format characters are skipped for formula-prefix
detection, including BOM/zero-width format characters. Spreadsheet runtime
behavior remains unverified.

## Export coverage

All three CSV entry points call the shared `csv()` helper:

- alerts;
- incidents;
- audit logs.

[ReportGenerator](../src/com/cybnexis/admin/ReportGenerator.java:40-53)
delegates alert and incident CSV export to `CSVExporter`. No alternate
application CSV/spreadsheet exporter was found in the repository search.

## Static conclusion

The strict negative matcher closes the mixed-negative-text bypass in source.
CSV quoting remains quote/delimiter handling, not the formula defense.
Spreadsheet parser compatibility and full Unicode/control behavior remain
runtime-dependent.
