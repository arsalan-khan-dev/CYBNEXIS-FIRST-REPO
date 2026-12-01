# CYBNEXIS Batch 24 — Updated Security Findings Register

**Assessment date:** 2026-11-30  
**Source:** read-only local assessment, project configuration review, and
current host inventory

| ID | Finding | Severity / status | Required action |
|---|---|---|---|
| P24-001 | Passwordless local TCP login to MariaDB root succeeded; root plugin is unresolved. | **High — awaiting owner authorization** | Establish an alternate tested admin path, rotate/secure root under change control, prohibit unnecessary remote admin access. |
| P24-002 | MariaDB uses wildcard IPv4/IPv6 listeners with TLS disabled. | **High — confirmed; firewall reachability unknown** | Bind to loopback or approved private interface, configure TLS for remote use, and restrict inbound firewall rules. Firewall rule enumeration was blocked by a CIM error; no remote probing occurred. |
| P24-003 | `cybnexis_app@localhost` has runtime DML plus CREATE/ALTER/INDEX/REFERENCES privileges. | **High — owner review required** | Separate runtime and migration identities after operation/compatibility testing; do not revoke grants before a tested replacement. |
| P24-004 | Former direct desktop-to-MariaDB launcher path. | **RESOLVED — software path verified** | Launcher now requires CENTRAL mode; `MainFrame` no longer constructs local repositories/services or exposes database-backed panels. No LEGACY fallback. Live central OIDC/API readback is still unverified. |
| P24-005 | A grant diagnostic response unintentionally included an account password-verifier field in its output. | **High — credential hygiene action required** | Value is not reproduced in this register. Owner should rotate the affected application credential using an approved secret-management process and review output retention. |
| P24-006 | Local workstation does not qualify as an authorized isolated university lab. | **Operational blocker** | Obtain approved lab/device inventory, isolated topology, authorized host/database, and traffic-generation permission. |
| P24-007 | Central `dev` profile defaults to H2 but accepts the shared external database URL variable as an override. | **Medium — configuration guard review** | Ensure dev/test cannot accidentally target retained or production MariaDB; add profile-specific validation before enabling external DB overrides. |
| P24-008 | Exporter-to-collector cryptographic identity, central registry, expiry/revocation, and evidence-to-event binding are not implemented. | **High — REAL remains rejected** | Select only after actual device capability and owner identity policy are verified. |
| P24-009 | Central production and desktop database credentials are externalized, but runtime secret-store/process state was not verified. | **Configuration evidence present; runtime verification open** | Verify deployment secret manager, rotation, access controls, and logs with the owner. |
| P24-010 | Production central DB runtime and migration accounts are not separately evidenced. | **High — deployment blocker** | Provision/verify least-privilege runtime and migration roles under approved change control. |

## Positive configuration observations

- No quoted literal password/secret/token assignment was found in scanned
  production source/config trees.
- Inspected desktop and central packaged configurations contained no
  nonempty literal database password; central profile values were
  environment placeholders.
- The central production database URL/username/password are externalized.
- These static/package observations do not verify runtime environment
  variables or secret-manager access.

## Verification boundary

No database, account, credential, service, firewall, TLS setting, VM,
container, or retained record was changed. No remote network was scanned.
Java 21.0.12 compiled all 145 desktop source/test files with `--release 17`;
the configured `com.cybnexis.TestSuite` passed, including central mode and
central navigation checks. The optional repository database integration was
skipped because `CYBNEXIS_RUN_DB_TESTS` was unset. No live central service or
genuine exporter was used. Phase 4 remains PARTIAL and deployment NOT
QUALIFIED.
