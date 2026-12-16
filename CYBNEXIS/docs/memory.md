# CYBNEXIS — Project Memory

## Project Overview
CYBNEXIS is a Java Swing desktop application for cybersecurity monitoring, intrusion detection,
threat intelligence, incident management, and digital forensics. Academic DSA semester project.

## Project Scope
- Simulated network event processing (NOT live packet capture)
- Rule-based detection: brute force, port scan, DDoS patterns, SQL injection, unauthorized access
- IP reputation and threat intelligence database
- Threat scoring (Low / Medium / High / Critical) with configurable weights
- Attack relationship graph with BFS and DFS traversal
- Alert and incident management full lifecycle
- Simulated IP blocking (no real firewall modification)
- Digital evidence collection with SHA-256 integrity verification
- Role-based access control: Admin and Analyst roles
- CSV and PDF reporting
- MySQL 8.x persistence via JDBC

## Technology Stack
- Java 17+ (JDK 17 target)
- Java Swing + Java 2D (custom graph drawing)
- MySQL 8.x with JDBC (prepared statements mandatory)
- SHA-256 via java.security.MessageDigest
- OpenPDF (lib/openpdf-*.jar) for PDF generation
- **Apache Ant build system** — build.xml, nbproject/ for NetBeans IDE
- NO Maven, NO pom.xml
- Custom DSA package — Java Collections forbidden for core structures

## Build System
- Apache Ant (build.xml in project root)
- NetBeans IDE compatible (nbproject/project.xml, nbproject/build-impl.xml, nbproject/project.properties)
- Source root: src/
- Build output: build/classes/
- Dist JAR: dist/CYBNEXIS.jar
- Libraries in: lib/ (mysql-connector, openpdf, bcprov for password hashing)

## Architecture Decisions
- Layered: UI → Service → Repository → Database
- Custom DSA package: com.cybnexis.dsa
- Event pipeline: Generator → EventQueue → DetectionEngine → ThreatAnalyzer → AlertManager
- Swing EDT respected — background processing on SwingWorker
- Database initialised on first run from sql/schema.sql
- Passwords: SHA-256 + random salt (stored as hex in DB)
- Evidence files stored in evidence/ folder; SHA-256 hash stored in DB
- Configuration: src/config.properties loaded at startup
- Dark SOC-inspired UI theme via UITheme constants class

## Package Structure
src/com/cybnexis/
  dsa/              — All custom data structures and algorithms
  model/            — Domain model POJOs (NetworkEvent, Alert, Incident, Evidence, User, IPRecord…)
  repository/       — JDBC data-access classes (one per major entity)
  service/          — Business logic services (DetectionService, ThreatService, IncidentService…)
  detection/        — Detection rule engines (BruteForceDetector, PortScanDetector…)
  intelligence/     — IP reputation, threat scoring, graph analysis
  forensics/        — Evidence collection, SHA-256, timeline
  response/         — Alert manager, blocklist manager, incident manager
  admin/            — User management, audit logging, reporting
  ui/
    components/     — Reusable Swing components (StatusBadge, SeverityBadge, CyberTable…)
    panels/         — Main content panels (DashboardPanel, AlertsPanel, IncidentsPanel…)
    dialogs/        — Modal dialogs (LoginDialog, EvidenceDialog, ReportDialog…)
    util/           — UI helpers (UITheme, IconUtil, TableModelFactory…)
  config/           — AppConfig (loads config.properties), DatabaseManager
  util/             — General utilities (HashUtil, DateUtil, CSVExporter…)
  AppLauncher       — main() entry point

## Module Status
Phase 1  — Planning & Docs:            COMPLETED
Phase 2  — Project Foundation:         COMPLETED
Phase 3  — Custom DSA Library:         COMPLETED (12 structures)
Phase 4  — Database & Domain Layer:    COMPLETED (schema + 9 repos + 6 models)
Phase 5  — UI Foundation:              COMPLETED (UITheme, Sidebar, CyberTable, MetricCard)
Phase 6  — Event Simulation/Detection: COMPLETED (6 detectors + DetectionEngine)
Phase 7  — Threat Intelligence:        COMPLETED (scoring, graph, BFS, DFS)
Phase 8  — Alerts, Incidents, Response:COMPLETED (full lifecycle + undo stack)
Phase 9  — Digital Forensics:          COMPLETED (SHA-256 + timeline + steps)
Phase 10 — Administration/Reporting:   COMPLETED (users, audit, CSV/PDF)
Phase 11 — Integration:                COMPLETED (all panels wired to engine)

## Completed Components
- docs/memory.md, docs/architecture.md, docs/implementation_plan.md
- Project directory structure (Ant layout)

## Next Steps
1. build.xml (Ant build script)
2. nbproject/ files (NetBeans metadata)
3. config.properties
4. sql/schema.sql (complete DB schema)
5. DatabaseManager.java
6. AppConfig.java
7. AppLauncher.java (main)
8. All DSA classes (Phase 3)

## Decisions That Must Not Be Forgotten
- Build system = Apache Ant ONLY. No pom.xml ever.
- All custom DSA in com.cybnexis.dsa — NO java.util.LinkedList, TreeMap, PriorityQueue etc for core structures
- No business logic inside Swing components
- Prepared statements for ALL DB operations
- IP blocking is 100% simulated — no OS/firewall calls
- Detection results labelled "potential threat", never "confirmed attack"
- Event generator must support repeatable named scenarios (stored in DB or JSON files)

## Reporting Behavior
- Alert and incident CSV exports include every record returned by their services;
  the status filters in the alerts/incidents panels do not restrict these exports.
- CSV text cells share spreadsheet-formula neutralization and RFC-style quoting;
  generated PDF/plain-text summaries do not include per-record source provenance.
- PDF/plain-text generated-at timestamps include the system UTC offset; CSV/PDF
  filenames use high-precision local timestamps. Exported record timestamps
  retain their source `LocalDateTime` representation and no timezone/offset.
- Report disclaimers describe potential detections and unknown provenance without
  claiming that all underlying events are simulated or confirmed attacks.

## 2026-12-06 Master Completion Update
- Batch 34 Central JAR remains live on `127.0.0.1:8445`, PID `42704`, with SHA-256
  `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`.
- Batch 34 live Central/JAR/deployment evidence is in
  `CYBNEXIS-BATCH34-HOME-DEPLOYMENT-ACCEPTANCE.md`.
- Central Maven suite passed `137` tests with `7` Testcontainers/Docker skips.
- Targeted processing/detection suite passed `52/52`.
- Collector flakiness-sensitive rerun passed `25/25`.
- Desktop JDK 17 package compilation passed, but the desktop full suite stopped at
  `CentralApiClientTest.testSuccessfulResponseAndCorrelationHeader` due to a
  loopback request timeout.
- Fresh runtime snapshots retained `UNKNOWN` provenance and zero REAL/simulation
  origin; counts vary while the passive Host Observer continues.
- Central has an expanded Spring Boot API, MySQL persistence, OIDC/RBAC, and
  collector ingestion modules in addition to the original Java Swing desktop.
- Genuine authorized exporter qualification remains BLOCKED; no REAL provenance
  has been fabricated.
