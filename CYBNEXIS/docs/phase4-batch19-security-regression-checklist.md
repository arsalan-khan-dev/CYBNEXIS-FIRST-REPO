# CYBNEXIS — Batch 19 Security Regression Checklist

**Execution status:** Static inspection only. No unit, integration, system,
database or application test was run.

## Authentication

- [ ] Remove all hard-coded credential constants and comparisons.
- [ ] Confirm initial admin provisioning requires explicit unique password.
- [ ] Confirm modern PBKDF2 login remains active.
- [ ] Confirm legacy login cannot complete until migration password is set.
- [ ] Confirm legacy wrong-password login is rejected.
- [ ] Confirm role remains ADMIN/ANALYST after migration.
- [ ] Confirm audit/last-login behavior is unchanged after successful migration.
- [ ] Confirm no password, salt or hash is logged.

**Static evidence:** complete. **Runtime evidence:** required.

## Password migration

- [ ] Confirm normal verification rejects legacy SHA-256 format.
- [ ] Confirm migration-only verification accepts the correct legacy password.
- [ ] Confirm migration-only verification rejects the wrong legacy password.
- [ ] Confirm fresh replacement passwords receive unique 16-byte salts.
- [ ] Confirm replacement passwords use 310,000-iteration PBKDF2.
- [ ] Confirm low-iteration PBKDF2 rehashes after successful login.
- [ ] Confirm no account/record/schema change occurs in this batch.

**Static evidence:** complete. **Runtime evidence:** required.

## CSV export

- [ ] Formula-leading `=`, `+`, `@` values are prefixed.
- [ ] Formula-leading `-` values are prefixed except valid negative numbers.
- [ ] Leading whitespace, tabs, CR and LF are considered.
- [ ] Comma, quote and newline CSV escaping remains correct.
- [ ] UTF-8 text remains readable.
- [ ] Negative numeric export compatibility is unchanged.
- [ ] Alert, incident and audit exports use the same boundary.

**Static evidence:** complete. **Runtime evidence:** required.

## Source review

- [ ] Final source diff contains only approved remediation and supporting updates.
- [ ] No existing credentials are added to source or documentation.
- [ ] No database schema or record migration is included.
- [ ] No insecure fallback or downgrade path is introduced.
- [ ] REAL provenance settings are unchanged.

**Static evidence:** pending final diff review. **Runtime evidence:** not applicable.
