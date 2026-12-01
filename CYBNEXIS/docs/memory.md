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
