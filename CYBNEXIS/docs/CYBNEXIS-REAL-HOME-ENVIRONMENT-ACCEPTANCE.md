# CYBNEXIS Real Home Environment Acceptance

**Assessment date:** 2026-12-06
**Environment:** Windows 10 home PC
**Overall verdict:** PARTIAL

## Verified Runtime

| Component | Identity / Listener | Evidence |
|---|---|---|
| MySQL | PID `22920`, `127.0.0.1:3306` | Read-only identity and MySQL 8.4.9 verified |
| Keycloak | PID `31880`, `127.0.0.1:8080`, `127.0.0.1:8443` | HTTPS discovery HTTP 200 |
| Central | PID `42704`, `127.0.0.1:8445` | Ready HTTP 200, database UP |
| Syslog | PID `38736`, `::ffff:127.0.0.1:5514/UDP` | Loopback listener |
| Host Observer | PID `38304` | Passive 5-second polling process |

## Provenance and Counts

Latest integration QA snapshot:

- Central events: `1,316`
- UNKNOWN: `1,316`
- REAL: `0`
- Simulation origin: `0`
- Alerts: `0`
- Incidents: `0`

Counts vary as passive host-observer telemetry continues. The snapshot is not a static historical baseline.

## Live Acceptance Matrix

| Acceptance item | Status |
|---|---|
| HTTPS readiness | PASS |
| Database UP | PASS |
| Flyway V1–V4 | PASS |
| Loopback-only CYBNEXIS listeners | PASS |
| OIDC discovery/JWKS | PASS |
| Live Authorization Code + PKCE | PASS at API level |
| Analyst write/read | PASS |
| Auditor read-only | PASS |
| Unprivileged 403 | PASS |
| Existing telemetry preservation | PASS |
| Detection suites | PASS |
| Swing desktop authentication/readback | NOT TESTED / PARTIAL |
| Genuine external exporter | BLOCKED |
| Real provenance | BLOCKED |
| Alert/incident UI workflow | PARTIAL |
| Desktop PDF/CSV visual workflow | NOT TESTED |

## Provenance Limitation

Host-local passive TCP metadata is UNKNOWN. It is not promoted to REAL merely because it originates on the local computer. No genuine authorized network exporter was independently verified.
