# CYBNEXIS Batch 22 — Real Environment Integration Report

**Assessment date:** 2026-11-29  
**Outcome:** BLOCKED — real-world acceptance criteria not met  
**REAL provenance:** Remains disabled and rejected

## Summary

Batch 22 inspected the local host, existing runtime configuration, collectors,
central service, persistence path, provenance policy and desktop routing. No
approved network exporter, device credentials, isolated test network, central
OIDC provider or production database configuration was identified. No external
network probing, infrastructure changes, certificate creation, or real
telemetry transmission was performed.

The safe source changes are limited to:

- strict numeric IPv4/IPv6 CIDR parsing for the existing IPFIX source
  allowlist, including prefix-bound validation; this remains an address
  filter, not exporter authentication;
- explicit desktop simulation labels and disabled local simulation/legacy
  dashboard summaries when CENTRAL mode is requested.

Central `REAL` rejection and existing collector-to-central mTLS protections
were preserved. No centrally governed exporter registry or exporter
authentication transport was implemented because the device, credential
lifecycle, revocation authority, audit model and owner decisions remain
unavailable/open.

## Acceptance status

| Criterion | Result | Evidence / blocker |
|---|---|---|
| Real exporter connected | **BLOCKED** | No authorized device/exporter was identified; no collector listener is running. |
| Exporter authenticated | **BLOCKED** | Collectors accept UDP; source allowlists and collector mTLS do not authenticate the upstream exporter. |
| REAL provenance accepted | **BLOCKED** | Central policy rejects REAL; no exporter proof or approved policy exists. |
| Collector ingestion | **BLOCKED** | No real telemetry source or configured collector runtime. |
| Central ingestion | **BLOCKED** | No authenticated real collector delivery. Central dev process is loopback-only; unauthenticated health probes return HTTP 401. |
| Database persistence | **BLOCKED** | Desktop MariaDB exists, but it is not the central telemetry database. Central dev/test paths use H2; no real central event was persisted. |
| Detection | **BLOCKED for real telemetry** | Isolated test-fixture event processing passed; it is not real network evidence. |
| Alert creation | **BLOCKED for real telemetry** | Test fixture path produced traceable software results; no real-source alert exists. |
| Desktop integration | **BLOCKED for central readback** | CENTRAL routing has no silent fallback and dashboard simulation is disabled, but central URL/OIDC are not configured and no real central records exist. |
| Recovery | **BLOCKED** | No real collector outage, backlog, retry or recovery cycle was exercised. |

## Verification snapshot

- **New tests passed:** 2 exporter-registry cases, 2 dashboard-mode cases,
  and 1 invalid-backend-configuration warning case.
- **Backend-mode tests:** 9 passed (8 existing plus 1 new).
- **Other existing targeted tests passed:** 7 central provenance-policy cases;
  26 collector authorization/checksum/deduplication cases; 15 isolated H2
  event-processing integration cases.
- **Full desktop suite:** not run; its test compilation is blocked by the
  existing `UserServiceTest.java:78` call passing a `String` where
  `char[]` is required. This unrelated failure was not changed.
- **Real-world tests:** none completed.
- **Skipped/not run:** full collector and central suites, opt-in MariaDB
  atomicity test, external device/transport tests, revocation tests, and
  central desktop readback.

The event-processing integration test uses test-fixture events in an isolated
in-memory H2 database. It verifies software behavior only and is not evidence
of real telemetry or REAL provenance.

## Reports

1. [Environment capability and blocker report](./phase4-batch22-environment-capability-and-blocker-report.md)
2. [Trusted exporter authentication report](./phase4-batch22-trusted-exporter-authentication-report.md)
3. [Protocol integration and compatibility report](./phase4-batch22-protocol-integration-and-compatibility-report.md)
4. [Central database end-to-end verification report](./phase4-batch22-central-database-end-to-end-verification-report.md)
5. [Desktop central-backend integration report](./phase4-batch22-desktop-central-backend-integration-report.md)
6. [Real telemetry acceptance test matrix](./phase4-batch22-real-telemetry-acceptance-test-matrix.md)
7. [Security findings and remediation register](./phase4-batch22-security-findings-and-remediation-register.md)
8. [Phase 4 roadmap and deployment readiness report](./phase4-batch22-phase4-roadmap-and-deployment-readiness-report.md)

**Batch 22 is not successful or production-ready.** Resume only after the
required owner approvals, exporter/device identity evidence, authenticated
transport, trust registry, central deployment configuration and isolated test
network are supplied.
