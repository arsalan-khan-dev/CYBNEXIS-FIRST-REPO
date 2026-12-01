# CYBNEXIS — Batch 18 Prioritized Remediation Roadmap

## P0 — Before any pilot or live infrastructure review

1. **Remove legacy default administrator credential**
   - Target: `UserService`, `LoginDialog`, database migration/startup state.
   - Acceptance: no hard-coded password or legacy auto-login path; forced reset;
     legacy accounts migrate or become inactive.
   - Runtime validation: positive/negative login and migration evidence.

2. **Fix alert/incident deployment isolation**
   - Target: V2 migration, alert/incident repositories/services and links.
   - Acceptance: deployment_id in alert/incident/link, scoped create/read/update,
     cross-deployment link rejection, migration/backfill proof.
   - Runtime validation: two isolated deployments, concurrent operations.

3. **Harden collector certificate identity**
   - Target: shared certificate helper and three collector controllers.
   - Acceptance: SAN/fingerprint registration, issuer constraints, expiry,
     revocation policy, no CN-only identity and protocol allowlist.
   - Runtime validation: valid, missing, expired, untrusted, wrong-SAN,
     wrong-identity and revoked certificates.

4. **Keep REAL disabled until exporter trust exists**
   - Target: collector config/provenance policy and owner gates.
   - Acceptance: REAL remains impossible for UDP; policies require explicit
     authenticated exporter evidence and independent central approval.
   - Runtime validation: protocol-specific negative and audit evidence.

## Batch 19 P0 source remediation status (2026-11-28)

P0 items 1 and 2 below are remediated in source; they remain unverified at runtime.

1. **Legacy administrator credential path — REMEDIATED IN SOURCE**
   - Removed the hard-coded credential constant/comparison.
   - Legacy hashes require forced unique-password migration.
   - Modern PBKDF2 accounts and initial administrator provisioning are preserved.
   - Runtime login, role and migration tests remain required.
2. **Legacy SHA-256 password fallback — REMEDIATED IN SOURCE**
   - Normal verification rejects legacy hashes.
   - Legacy verification is named and isolated as migration-only.
   - Replacement passwords use PBKDF2 with a fresh 16-byte salt.
   - Runtime migration and wrong-password tests remain required.
3. **CSV formula injection — REMEDIATED IN SOURCE**
   - All alert, incident and audit text exports use a common neutralization helper.
   - UTF-8 and existing CSV quote behavior are retained.
   - Negative numeric compatibility is preserved where syntactically numeric.
   - Spreadsheet-opening tests remain required.

## Batch 20 post-remediation additions (2026-11-28)

Post-remediation source review found two follow-up remediation items:

1. **P20-001 — Narrow negative-number CSV exception — REMEDIATED IN SOURCE**
   - The negative branch now uses strict full-cell numeric syntax.
   - Mixed formula/text values no longer qualify for the numeric exception.
   - Representative spreadsheet and CSV parsing tests remain.
2. **P20-002 — Constrain password migration concurrency — REMEDIATED IN SOURCE**
   - Password replacement now compares previous hash/salt and updates only if matched.
   - Last-login and audit remain separate operations; transaction semantics,
     failure-injection and concurrency tests remain open.

P20-003 remains a low-severity Unicode/control-character verification gap.
It requires supported-spreadsheet runtime evidence; it is not source-proven
exploitable.

## Batch 21 final verification additions (2026-11-28)

1. **P21-001 — Automatic PBKDF2 rehash — REMEDIATED IN SOURCE**
   - Rehash now uses previous hash/salt compare-and-set.
   - Concurrent credential change fails the stale rehash closed.
   - Database race/runtime verification remains open.
2. **P21-002 — Administrator reset — REMEDIATED IN SOURCE**
   - Administrator password reset now uses previous hash/salt compare-and-set.
   - Concurrent reset/change and transaction semantics require database testing.
3. **P21-003 — Full-width/control formula prefixes — SOURCE IMPROVED**
   - Full-width formula characters and control/format prefixes are recognized.
   - Spreadsheet runtime compatibility remains open.
4. **P21-004 — Static fixture — EXPANDED**
   - The fixture now covers ASCII and full-width formula forms and control prefixes.
   - It remains unexecuted and does not cover all public export paths.

## Batch 21 remaining source remediation status (2026-11-28)

1. **P21-001 — Weak-PBKDF2 automatic rehash stale write — REMEDIATED IN SOURCE**
   - Automatic rehash now uses the verified old hash/salt compare-and-set.
   - Database race and credential logging remain runtime verification items.
2. **P21-002 — Administrator reset stale write — REMEDIATED IN SOURCE**
   - Administrator reset now uses the target old hash/salt compare-and-set.
   - Database concurrency and transaction semantics remain runtime verification items.
3. **P21-003 — Unicode/control formula prefixes — SOURCE IMPROVED**
   - Full-width formula and control/format prefixes are now recognized/skipped.
   - Spreadsheet runtime compatibility remains open.
4. **P21-004 — Static fixture coverage — EXPANDED**
   - The fixture covers formula forms, control prefixes and negative/exponent numbers.
   - Public incident/audit export and spreadsheet runtime coverage remain open.

## P1 — Security and identity

5. **Remove legacy SHA-256 password verification**
   - Forced migration/reset after confirming modern PBKDF2 storage.
6. **Neutralize spreadsheet formula injection in CSV exports**
   - Cover all textual fields and test formula prefixes/line separators.
7. **Restrict forwarded-header proxy trust**
   - Define direct/proxied deployment mode and trusted proxy CIDRs.
8. **Enforce private spool filesystem permissions**
   - Service-account-owned directories, private ACL/mode, symlink/quarantine policy.
9. **Complete desktop OIDC refresh/expiry/logout behavior**
   - Refresh before expiry, revoke refresh token, handle subject/role changes.
10. **Document and restrict central management/health exposure**
    - Separate management listener or restrict it to approved operations network.

## P2 — Reliability and data integrity

11. Add fixed/exponential/attempt-aware central retry backoff and load metrics.
12. Add a database uniqueness constraint for alert-by-detection, if cross-worker
    tests show repository locking is insufficient.
13. Add central and collector data-retention/purge policy with owner-approved RPO/RTO.
14. Test database, spool, host and central restart recovery.
15. Define and test cross-process spool behavior on target OS/filesystem.
16. Add source/fairness/rate-limit metrics and owner-approved thresholds.
17. Define an exact supported MariaDB/PostgreSQL/MySQL/H2 matrix.

## P3 — API and maintainability

18. Extract shared central collector certificate/authentication helpers.
19. Move shared spool/encrypted transport code out of the IPFIX namespace.
20. Add formal OpenAPI or contract files for central REST endpoints.
21. Standardize API errors and validation behavior.
22. Add event/alert/incident/evidence DTO version compatibility tests.
23. Add desktop automated UI accessibility checks and loading-state consistency.
24. Add artifact signing/checksum and deployment package provenance.
25. Remove stale build/target/package artifacts from source or document release build policy.

## P4 — Evidence and qualification

26. Perform live mTLS, certificate rotation/revocation and hostname tests.
27. Run two-deployment alert/incident isolation tests.
28. Run all 12 Batch 16 scenarios on approved infrastructure.
29. Execute desktop OIDC positive/negative readback.
30. Run full database and central/collector recovery suites.

No item should be marked complete without artifact/evidence. Static source
presence or a package build does not close runtime/owner gates.
