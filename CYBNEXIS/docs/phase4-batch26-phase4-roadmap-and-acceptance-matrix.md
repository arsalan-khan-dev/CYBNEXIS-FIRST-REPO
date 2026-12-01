# CYBNEXIS Batch 26 — Phase 4 Roadmap and Acceptance Matrix

**Phase 4:** PARTIAL  
**Deployment:** NOT QUALIFIED

## Acceptance matrix

| Acceptance area | Status | Evidence required to advance |
|---|---|---|
| Central-only desktop implementation | VERIFIED | Preserve CENTRAL-only behavior and continue regression coverage |
| Production deployment configuration | CONFIGURED, not deployed | Owner-approved host, TLS stores, secret management, production profile, health checks |
| Database account/connectivity security | BLOCKED | Approved MariaDB host/version, least-privilege account, TLS verification, migration separation, backup/rollback |
| OIDC provider | NOT CONFIGURED | Approved issuer/client/audience/roles and provider-backed authentication |
| Desktop authenticated central readback | BLOCKED | `/api/v1/me`, authorized events/alerts/incidents/audit, logout and expiry tests |
| Trusted exporter identity | NOT IMPLEMENTED | Approved device and protocol-specific cryptographic identity, authorization, revocation |
| Genuine telemetry ingestion | NOT RUN | Authorized exporter event accepted with verified source identity over separate collector mTLS |
| Database persistence and provenance | NOT RUN | Same genuine event verified in approved database with trusted source/protocol context |
| Detection and alerting | NOT RUN | Deterministic result and alert linked to that event |
| Desktop end-to-end display | NOT RUN | OIDC-authenticated readback of the same event and alert with correct provenance |
| Reliability and recovery | PARTIAL SOFTWARE EVIDENCE | Approved live restart, outage, spool, duplicate, backup/restore, expiry/revocation tests |

## Ordered roadmap

1. **Owner inventory and authorization:** identify the approved central host,
   database, identity provider, exporter, collector host, network segments,
   permitted paths, PKI, and secret manager. Identify the unapproved
   PostgreSQL listener before any interaction.
2. **Database remediation and provisioning:** reassess the intended MariaDB
   instance read-only; obtain explicit authorization before changing accounts,
   credentials, bind addresses, firewall rules, TLS, or services. Establish
   least privilege, secret rotation, backup, rollback, and verified remote
   TLS.
3. **Production central deployment:** provision `prod` profile, HTTPS,
   mandatory collector mTLS, valid trust chains, external credentials,
   health/readiness, and an owner-approved desktop ingress that does not
   weaken collector mTLS.
4. **OIDC qualification:** configure only the approved public client and
   verify PKCE, discovery, token validation, roles, `/api/v1/me`, expiry,
   logout, and authorization.
5. **Exporter onboarding:** inspect actual device capability in the approved
   lab. Implement authenticated exporter-to-collector transport, centralized
   asset binding, revocation, and fail-closed behavior before enabling REAL.
6. **End-to-end acceptance:** use harmless authorized traffic and trace the
   same event through exporter authentication, collector mTLS, approved
   database persistence, provenance, detection, alerting, and desktop
   readback.
7. **Operational qualification:** run approved restart, saturation, spool,
   retry, duplicate, database backup/restore, certificate expiry/revocation,
   and rollback exercises; record actual results separately from software
   tests.

No production readiness or pilot readiness claim is supported until the
genuine authenticated telemetry path is completed end to end. Synthetic,
replayed, fixture, and manually injected data remain SIMULATION.
