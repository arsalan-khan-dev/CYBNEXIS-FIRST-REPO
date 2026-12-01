# CYBNEXIS Batch 23 — Updated Security Findings Register

**Evidence date:** 2026-11-30  
**Scope:** Batch 23 blocker verification and read-only local database/service
assessment. Historical findings remain in the
[Batch 18 register](./phase4-batch18-security-findings-register.md) and
[Batch 22 register](./phase4-batch22-security-findings-and-remediation-register.md).

## New and updated findings

| ID | Finding | Severity / status | Evidence and owner action |
|---|---|---|---|
| P23-001 | Passwordless MariaDB root TCP login | **High — confirmed; owner action required** | No-password TCP login to `127.0.0.1` succeeded as `root@localhost`. Do not infer the authentication plugin from blank metadata. Owner must review all root host entries and establish an approved protected administration path. |
| P23-002 | MariaDB wildcard listeners and disabled TLS | **High — confirmed; remote reachability unknown** | Current listeners were `0.0.0.0:3306` and `[::]:3306`; `bind_address=NULL`, `skip_networking=0`, `have_ssl=DISABLED`. Firewall and external reachability were not tested. Owner approval is required before bind/firewall/TLS changes. |
| P23-003 | Desktop JDBC transport and account defaults | **High — configuration risk; runtime credentials unknown** | Checked-in [config.properties](../src/config.properties) uses `sslMode=DISABLED` and an empty default username; environment overrides are supported. Do not assume the desktop uses root or that its effective credentials are blank. Owner must approve secure account/TLS configuration. |
| P23-004 | MariaDB legacy version | **Medium — owner review required** | Active version observed as 10.4.32. Plan a supported-version upgrade after compatibility, backup, and recovery review. |
| P23-005 | Health probe 401 interpreted as unhealthy | **Closed as a misclassification** | Protected Actuator routes returned 401, while the dedicated minimal API live/ready routes returned 200 and readiness reported the development DB UP. This does not qualify production health. No authentication was weakened. |
| P23-006 | Central test used racy shared-spy injection | **Remediated in test code** | Replaced the event-processing rollback test's Mockito injection with a temporary test-only H2 constraint removed in `finally`. The targeted case and full central suite passed; no production source changed. |

## Carry-forward blockers

| Finding | Current disposition |
|---|---|
| Centrally governed exporter registry, authenticated exporter-to-collector transport, device binding, expiry/revocation, and auditable REAL policy | **OPEN — REAL remains rejected.** UDP allowlists and collector mTLS do not prove physical exporter identity. |
| Collector certificate identity binding and revocation enforcement | **OPEN — runtime certificate lifecycle validation remains required.** |
| Cross-deployment alert/incident scoping | **OPEN — retain the Batch 18 S-004/S-012 remediation requirement.** |
| Desktop CENTRAL against a real authenticated central deployment | **BLOCKED — no configured production-equivalent backend/readback evidence.** |
| Proxy trust, spool filesystem ACL, desktop token refresh lifecycle, and fixed central retry backoff | **OPEN — retain the Batch 18 findings and their required runtime tests.** |

## Resolved prior items

- P22-001 numeric IPFIX allowlist parsing and prefix validation: source fix and
  focused tests remain complete; this does not authenticate exporters.
- P22-003 CENTRAL dashboard simulation/local-summary presentation: source fix
  and desktop tests passed.
- P22-007 invalid backend configuration warning: source fix and backend-mode
  tests passed.
- P22-005's interpretation is superseded by P23-005 above; Actuator's 401 is
  expected under the current security policy, while the purpose-built health
  routes are available.

## Verification boundary

No external scanning, unauthorized network access, production changes,
credential disclosure, hash inspection, TLS downgrade, REAL enablement, or
retained telemetry modification occurred. The complete current test results
are summarized in the [Batch 23 remediation report](./phase4-batch23-security-blocker-remediation-report.md).
