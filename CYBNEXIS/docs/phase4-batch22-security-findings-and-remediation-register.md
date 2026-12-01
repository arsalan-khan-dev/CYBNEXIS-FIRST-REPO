# CYBNEXIS Batch 22 — Security Findings and Remediation Register

**Scope:** Defensive source/configuration review and local runtime inventory.
No exploitation, external network scanning or production changes were
performed.

| ID | Finding | Severity / status | Evidence and action |
|---|---|---|---|
| P22-001 | IPFIX source allowlist previously resolved hostnames and did not reject out-of-range CIDR prefixes. | Low — remediated in source | [ExporterRegistry.java](../ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/ExporterRegistry.java) now accepts numeric IPv4/IPv6 literals only and validates prefix bounds. Four focused tests pass. This does not authenticate exporters. |
| P22-002 | MariaDB listener is bound to `0.0.0.0:3306` and `[::]:3306`; a prior local inspection found root accepted a local connection without a password. | High — requires owner review | Observed during local inventory; remote reachability was not tested. No bind, firewall, account or data changes were made. Owner should approve and perform a restricted listener/account review. |
| P22-003 | Desktop dashboard previously used local database metrics and simulation controls even when CENTRAL mode was selected. | Medium — remediated in source | [DashboardPanel.java](../src/com/cybnexis/ui/panels/DashboardPanel.java) receives the backend router, disables simulation and marks local summaries N/A in CENTRAL mode. Two focused UI tests pass. |
| P22-004 | No centrally governed exporter registry, authenticated exporter-to-collector transport, physical-device binding or exporter credential revocation workflow exists. | High — blocked | UDP source allowlists and collector mTLS are not exporter identity. Preserve REAL rejection; Batch 12/13 owner decisions remain open. |
| P22-005 | Current unauthenticated actuator liveness/readiness probes returned HTTP 401, preventing independent health verification. | Operational blocker — unresolved | No credentials were supplied; no authorization was bypassed and no endpoint exposure was changed. Do not report the central service as healthy from these responses. |
| P22-006 | Desktop CENTRAL endpoint configuration still permits loopback HTTP; non-loopback HTTP is rejected. | Medium — existing S-007 remains open | No transport policy was changed in this batch. Require owner-approved secure deployment configuration; no desktop credential was sent to the running central service during this batch. |
| P22-007 | Invalid or unreadable desktop backend configuration was displayed as ordinary LEGACY status. | Low — remediated in source | Status now reads `LEGACY - CONFIG WARNING`, a startup warning explains the downgrade, and central actions do not fall back silently. Backend-mode tests passed 9/9. |

## Preserved controls and verification

- Central REAL provenance checks were not changed. The central provenance
  policy test suite passed 7/7 and continues to reject REAL.
- Collector controller, checksum and deduplication tests passed 26/26,
  including existing expired/misbound collector certificate cases. Exporter
  certificate expiry/revocation remains unimplemented and untested.
- No production credentials, certificate material, historical events or
  MariaDB rows were accessed or altered for this batch.
- The full existing security findings remain in the
  [Batch 18 register](./phase4-batch18-security-findings-register.md), including
  deployment scoping, collector certificate binding/revocation, proxy trust,
  spool ACL and OIDC lifecycle findings.

**Readiness:** not qualified for pilot or production. The all-interface
MariaDB binding and absent exporter identity path require owner review before
any network integration.
