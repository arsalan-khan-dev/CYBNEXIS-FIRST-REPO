# CYBNEXIS — Batch 18 Feature Completeness Matrix

Classification is from source presence only. Runtime success is not inferred.

| Feature | Classification | Evidence / limitation |
|---|---|---|
| IPFIX collection | IMPLEMENTED | UDP listener, parser, templates, sequence and normalized event delivery exist. Live vendor compatibility and exporter auth are not verified. |
| NetFlow v9 collection | IMPLEMENTED | UDP listener, parser, template cache and normalized delivery exist. Native IPFIX/TLS not inferred. |
| RFC 5424 Syslog UDP | IMPLEMENTED | UDP listener/parser and normalized delivery exist. TCP/TLS, RFC 5425 and RFC 6587 framing are not implemented. |
| Event normalization | IMPLEMENTED | Protocol-specific normalized events and central `EventRequest` validation exist. Semantic completeness depends on protocol fixtures. |
| Central event persistence | IMPLEMENTED | Flyway V1-V4, repositories and processing rows exist. MariaDB live migration/persistence is not verified. |
| Deduplication | IMPLEMENTED | Deployment/protocol-aware deduplication keys and unique constraints exist. Multi-node/load behavior is not verified. |
| Detection rules | IMPLEMENTED | Central deterministic rules and desktop legacy detectors exist. Rule coverage/accuracy is not audited as operational efficacy. |
| Alert generation | IMPLEMENTED | Detection transaction creates alerts and alert statuses exist. Central deployment scoping is missing. |
| Incident management | IMPLEMENTED | Create/update/link workflows and state transitions exist. Tenant scoping and cross-deployment linking are not present. |
| Evidence/forensics | PARTIALLY IMPLEMENTED | Desktop evidence collection, integrity and timelines exist; central evidence permissions and API workflows are incomplete/limited. |
| Audit logging | IMPLEMENTED at central and legacy levels | Central audit repository is deployment-scoped in reads; legacy audit storage is separate and runtime consistency is not verified. |
| Dashboard | IMPLEMENTED | Desktop dashboard/metrics components exist. Central/legacy data consistency and live refresh are not verified. |
| Desktop-central routing | IMPLEMENTED | `BackendModeRouter` and central adapters exist. Central startup/auth/readback runtime is not verified. |
| Legacy authentication | PARTIALLY IMPLEMENTED | Passwords, role checks and initial admin setup exist; hard-coded legacy admin compatibility remains. |
| Central OIDC | PARTIALLY IMPLEMENTED | Issuer/JWK/audience/sub/roles validation and method security exist. Provider readiness and live subject/role behavior are not verified. |
| Desktop PKCE login | IMPLEMENTED in source | PKCE S256, state, nonce, loopback callback and ID-token validation exist. Refresh automation and provider E2E are not verified. |
| TLS/mTLS central | IMPLEMENTED with operational gaps | Secure production profile and startup validation exist; live handshake/revocation/rotation are not verified. |
| Collector identity | PARTIALLY IMPLEMENTED | CN/header/deployment/protocol allowlists exist; fingerprint/SAN/revocation mapping is incomplete. |
| Exporter identity | NOT IMPLEMENTED for REAL | UDP cannot prove physical exporter identity; REAL is rejected. |
| Collector health | PARTIALLY IMPLEMENTED | Optional loopback health endpoints and metrics exist. Readiness semantics/alerts/authorization are not complete. |
| Data retention | NOT IMPLEMENTED or NOT VERIFICABLE | No source-evidenced centralized purge/retention scheduler or desktop cleanup policy was found. |
| Backup/restore | NOT IMPLEMENTED in source | Documentation references backup/restore as an operational prerequisite; no implementation or drills are evidenced. |
| Historical record migration | PARTIALLY IMPLEMENTED | V4 provenance migration is present. Historical alert/incident deployment scoping would require a separate migration. |
| Desktop accessibility | PARTIALLY IMPLEMENTED | Icon labels/theme and common components exist; keyboard navigation, screen-reader semantics and contrast audit are not source-verified. |
| Telemetry real collection | NOT IMPLEMENTED | UI and source explicitly reserve simulation/unknown behavior; no REAL enablement is present. |
