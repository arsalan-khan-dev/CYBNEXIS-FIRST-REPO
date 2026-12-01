# CYBNEXIS — Batch 19 CSV Export Security Report

## Export entry points

The reviewed entry points are:

- alert CSV export;
- incident CSV export;
- audit-log CSV export;
- `ReportGenerator` alert and incident CSV methods.

All alert, incident and audit text fields pass through the private `csv()`
boundary in `CSVExporter`.

## Neutralization strategy

Before CSV delimiter quoting, `csv()` calls
`neutralizeSpreadsheetFormula(String)`.

The helper:

1. skips leading whitespace for detection;
2. detects `=`, `+`, `@` as formula triggers;
3. detects `-` unless the suffix is syntactically numeric;
4. prefixes a single apostrophe to the original value when formula-like.

Leading tabs and whitespace are handled by leading-character detection rather
than relying only on spreadsheet-visible trimming. Line-feed and carriage
return values remain subject to CSV quote escaping.

## Negative numeric compatibility

Negative numeric values are preserved as ordinary data where the character
after `-` is a digit or `.`. Examples remain `-123`, `-123.45` and `-.5`.

If `-` is followed by whitespace or text, it is treated as formula-like or
potentially spreadsheet-interpreted text and neutralized.

## Encoding and CSV quoting

CSV files are now written through `Files.newBufferedWriter` with UTF-8.
The existing quote/double-quote behavior is preserved. Comma, quote, CR and LF
values remain enclosed and escaped as required.

## Scope

This remediation changes export serialization only. It does not change database
records, incident/alert/audit values or report paths. Formula neutralization
is not applied to numeric severity/status columns because they are enum values,
not free text.

## Runtime validation still required

- formula-leading values in alert titles/source fields;
- incident titles and resolution notes;
- audit username/action/detail fields;
- leading tabs, CR/LF and whitespace;
- legitimate negative numeric values;
- comma/quote/newline compatibility;
- UTF-8 and spreadsheet-opening behavior.
