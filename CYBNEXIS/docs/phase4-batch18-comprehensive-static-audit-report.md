# CYBNEXIS — Batch 18 Comprehensive Static Audit Report

**Audit date:** 2026-11-28  
**Mode:** Read-only source, configuration, migration and documentation inspection.  
**Runtime execution:** NOT PERFORMED. No tests, builds, services, databases, VMs,
containers, network changes or application launches were used.

## Executive conclusion

The repository contains three substantial subsystems: a Java Swing desktop
application, a Spring Boot central service, and a Java collector module with
IPFIX, NetFlow v9 and Syslog entry points. Core architectural interfaces are
visible and many central security controls, bounded queues, encrypted spools,
deduplication, transactional event processing and test structures exist.

The repository is not pre-deployment ready. The highest-priority static gaps are:

1. Cross-deployment scoping is missing for central alerts and incidents.
2. A hard-coded legacy administrator password and legacy SHA-256 password path remain.
3. Collector identity is CN-based and revocation/fingerprint/SAN binding is not
   implemented or runtime-validated.
4. CSV exports do not neutralize spreadsheet formulas.
5. Collector-to-exporter UDP authentication remains unresolved; REAL remains
   rejected and no physical exporter trust is established.
6. OIDC refresh and token lifecycle automation in the desktop are incomplete.
7. Central data retention, deletion and backup/recovery automation are not
   represented in source.
8. The desktop allows central HTTP URLs for loopback and is separate from the
   legacy database, with expected safe routing behavior but incomplete runtime
   verification.

The overall classification is **NOT QUALIFIED FOR PILOT DEPLOYMENT** and
Phase 4 Step 5 remains **PARTIAL**.

## Scope

Inspected:

- Java desktop source and tests.
- Central Spring Boot source, resources, migrations and POM.
- Collector source and POM.
- Desktop and central configuration properties.
- Launchers and package metadata.
- Existing architecture, security and phase reports.
- Repository TODO/FIXME/placeholder indicators.

Not performed:

- Application or unit/test execution.
- Maven/Ant invocation.
- Database connection or migration execution.
- VM/container/service startup.
- Network/firewall validation.
- Certificate generation or live TLS validation.

## Severity summary

| Severity | Count | Examples |
|---|---:|---|
| Critical | 0 | No source-evidenced unauthenticated remote code execution or direct SQL injection was identified. |
| High | 3 | Legacy administrator credential path, cross-deployment alert/incident access, CN-only collector identity. |
| Medium | 5 | Legacy password hashing, CSV formula injection, HTTP central loopback, OIDC refresh lifecycle, spool filesystem permissions. |
| Low / Informational | 5 | Fixed retry backoff, retention gaps, duplicate abstractions, generated artifacts, placeholder UI text. |

See [Security Findings Register](./phase4-batch18-security-findings-register.md)
for evidence and [Prioritized Remediation Roadmap](./phase4-batch18-prioritized-remediation-roadmap.md)
for priority.

## Major subsystem status

| Subsystem | Static status | Runtime status |
|---|---|---|
| Desktop Java Swing | IMPLEMENTED with documented LEGACY/CENTRAL routing | NOT VERIFIED from runtime |
| Central Spring Boot | IMPLEMENTED core API/event/alert/incident/OIDC/mTLS pieces | NOT VERIFIED from live infrastructure |
| IPFIX collector | IMPLEMENTED parser/listener/spool/mTLS client | NOT VERIFIED live |
| NetFlow v9 collector | IMPLEMENTED parser/listener/spool/mTLS client | NOT VERIFIED live |
| Syslog collector | UDP RFC 5424 implementation with parser/listener/spool/mTLS client | TCP/TLS and RFC 5425 not implemented |
| Legacy database | IMPLEMENTED in source with pooled MySQL access | NOT VERIFIED in this audit |
| Central database migrations | IMPLEMENTED Flyway V1-V4 | MariaDB compatibility/upgrade runtime NOT VERIFIED |
| REAL provenance | REJECTED | NOT ENABLED |

## Audit deliverables

- [Architecture and Dependency Audit](./phase4-batch18-architecture-and-dependency-audit.md)
- [Security Findings Register](./phase4-batch18-security-findings-register.md)
- [Feature Completeness Matrix](./phase4-batch18-feature-completeness-matrix.md)
- [API and Data Model Audit](./phase4-batch18-api-and-data-model-audit.md)
- [Reliability and Data Integrity Review](./phase4-batch18-reliability-and-data-integrity-review.md)
- [Desktop UI Workflow Review](./phase4-batch18-desktop-ui-workflow-review.md)
- [Configuration and Deployment Audit](./phase4-batch18-configuration-and-deployment-audit.md)
- [Code Quality Review](./phase4-batch18-code-quality-review.md)
- [Prioritized Remediation Roadmap](./phase4-batch18-prioritized-remediation-roadmap.md)
