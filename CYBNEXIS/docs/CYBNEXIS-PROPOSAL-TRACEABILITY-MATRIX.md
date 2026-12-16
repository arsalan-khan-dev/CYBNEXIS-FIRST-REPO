# CYBNEXIS Proposal Traceability Matrix

**Status values:** PASS, PARTIAL, FAIL, BLOCKED, NOT TESTED

| Requirement | Status | Evidence |
|---|---|---|
| Java Swing desktop | PASS | 127 desktop production sources and 23 test sources compile with JDK 17; `dist/CYBNEXIS.jar` packages |
| Java 17 desktop compatibility | PASS | JDK 17 build completed |
| MySQL 8.x persistence | PASS | Live MySQL 8.4.9 on loopback; `cybnexis_local` verified |
| JDBC prepared statements | PASS | Central repositories use bound parameters |
| Ant/NetBeans build compatibility | PASS | Ant `jar/test-compile` and JDK 17 compile verified |
| UI → Service → Repository → Database | PARTIAL | Desktop central adapters exist; legacy/central registration gaps remain |
| SwingWorker / EDT safety | PASS | Desktop API and SwingWorker tests pass in the final full Ant suite |
| Event generation and named simulation scenarios | PARTIAL | Desktop simulation/detection logic exists; live UI scenario execution not fully verified |
| FAILED_LOGIN | PASS | Central detection suite passes |
| PORT_PROBE | PASS | Central detection suite passes |
| HTTP_FLOOD | PASS | Central detection suite passes with unrelated-flow false-positive correction |
| SQL_INJECTION | PASS | Central detection suite passes, including redaction |
| ACCESS_POLICY | PASS | Central detection suite passes |
| IP reputation / threat scoring | PARTIAL | Reputation/threat classes exist; live authorized feed and complete UI qualification are not verified |
| BFS/DFS attack graph | PARTIAL | Custom `CyberQueue`/`CyberStack` traversal passes; visual live graph workflow is partial |
| Alerts | PASS | Central alert persistence and authorization tests pass |
| Incident lifecycle | PASS | Legacy and Central transitions, actor, timestamps and audit persistence are tested |
| Simulated IP blocking | PARTIAL | Simulated block logic exists; no live firewall integration; this must remain explicitly simulated |
| SHA-256 evidence integrity | PASS | Isolated forensics stability tests pass |
| Admin and Analyst roles | PASS | Central role/RBAC tests and live analyst/auditor API checks pass |
| CSV reports | PASS | CSV security tests and formula-injection coverage pass |
| PDF reports | PARTIAL | PDF/text fallback and report tests pass; actual visual export workflow is partial |
| Schema migration safety | PASS | Flyway V1–V5 validated in isolated H2; live home remains V1–V4 pending separate deployment |
| Secure password handling | PASS | Password hashing tests pass; no plaintext secrets committed |
| Project documentation | PARTIAL | Architecture, memory and implementation plan updated; master reports added |
| Desktop OIDC Authorization Code + PKCE | PARTIAL | 18 desktop and 12 Central OIDC tests pass; interactive visual login is not fully demonstrated |
| Central-to-desktop authenticated readback | PARTIAL | Desktop integration tests pass; visual live identity/readback session remains partial |
| Real authorized telemetry | BLOCKED | Host observer telemetry remains UNKNOWN; no genuine independently verified exporter |
