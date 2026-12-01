# CYBNEXIS Batch 26 — Deployment Integration Report

**Overall status:** PARTIAL  
**Deployment status:** NOT QUALIFIED  
**Infrastructure changes:** None  
**Database or network changes:** None

## Assessment

The available host is a Windows 10 development workstation, not an approved
deployment host. A central service is reachable only at `127.0.0.1:8080` and
uses the `dev` Spring profile. Its readiness response reports `READY` and
`database: UP`; it does not identify the database engine or prove production
connectivity. No production listener was observed on port 8443.

No approved central host, database, identity provider, exporter, lab network,
certificate authority, or secret-management service has been established.
No external or unauthorized network scans or probes were performed; only
local loopback central health/readiness endpoints were checked. The presence
of network adapters does not establish segmentation or permission to
communicate.

## Prerequisite classification

| Prerequisite | Status | Evidence / limitation |
|---|---|---|
| Approved central deployment host | UNAVAILABLE | The observed service is local loopback development, not a deployment. |
| Production service profile | CONFIGURED | A separate `prod` profile exists; it is not active. |
| HTTPS production listener | CONFIGURED | Production settings require HTTPS and mTLS, but no production listener or TLS material is available. |
| Approved database host | UNAVAILABLE | No approved database host was identified. MariaDB is not currently running locally. |
| MariaDB instance | REQUIRES OWNER APPROVAL | Batch 24's MariaDB 10.4.32 findings are historical; no process or listener on 3306 was observed now. |
| Other database listener | REQUIRES OWNER APPROVAL | An unidentified PostgreSQL service/process and wildcard listener on 5432 were observed. It was not probed and is not assumed to be CYBNEXIS. |
| Approved identity provider | UNAVAILABLE | No approved issuer, client registration, audience, or provider configuration is known. |
| Physical or virtual exporter | UNAVAILABLE | No owner-approved device or appliance was identified; none was scanned. |
| Collector host | AVAILABLE | The workstation can run collector software, but no collector listener is configured or active. |
| Network segmentation and allowed paths | REQUIRES OWNER APPROVAL | Owner-provided topology and firewall policy are absent. |
| Certificates / trust material | REQUIRES OWNER APPROVAL | No TLS stores were found under central-service resources; external PKI status is unknown. |
| Secret management | REQUIRES OWNER APPROVAL | No approved secret store or deployment binding was established. |
| Central-only desktop artifact | CONFIGURED | Rebuilt JAR launched; it presented a `Central Mode Unavailable` warning. No authenticated API readback occurred. |

## Acceptance status

| Stage | Status |
|---|---|
| CENTRAL-only software implementation | VERIFIED by prior Batch 25 source, package, and regression evidence |
| Production configuration | CONFIGURED in source; not provisioned or deployed |
| Authenticated central integration | BLOCKED |
| Exporter authentication | NOT IMPLEMENTED / BLOCKED |
| Genuine telemetry ingestion and database persistence | NOT RUN |
| Detection and alerting on genuine telemetry | NOT RUN |
| OIDC desktop readback of genuine central data | NOT RUN |
| Phase 4 | PARTIAL |
| Deployment | NOT QUALIFIED |

No credentials were displayed, no retained data was changed, and no
unauthorized infrastructure was contacted. The unidentified PostgreSQL
listener and historical MariaDB exposure require owner-led identification and
approval before any interaction or remediation.
