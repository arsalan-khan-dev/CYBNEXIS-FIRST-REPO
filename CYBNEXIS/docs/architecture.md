# CYBNEXIS — Technical Architecture

## 1. Architectural Style
Layered desktop architecture (Presentation → Application → Domain → Data).
Single-process Java Swing desktop application. No web server, no REST API.

```
┌─────────────────────────────────────────────────────┐
│  PRESENTATION LAYER  (com.cybnexis.ui)              │
│  Swing panels, dialogs, reusable components         │
├─────────────────────────────────────────────────────┤
│  SERVICE LAYER  (com.cybnexis.service, .detection,  │
│                  .intelligence, .forensics,          │
│                  .response, .admin)                  │
│  Business logic, detection engines, scoring, BFS/DFS│
├─────────────────────────────────────────────────────┤
│  DSA LAYER  (com.cybnexis.dsa)                      │
│  Custom LinkedList, Queue, Stack, Heap, BST,        │
│  Trie, Graph, BFS, DFS, MergeSort, SlidingWindow    │
├─────────────────────────────────────────────────────┤
│  REPOSITORY LAYER  (com.cybnexis.repository)        │
│  JDBC data-access objects, one per entity           │
├─────────────────────────────────────────────────────┤
│  DATABASE  (MySQL 8.x)                              │
│  Persistent storage for all application data        │
└─────────────────────────────────────────────────────┘
```

## 2. Event Processing Pipeline

```
EventGenerator
     │  produces NetworkEvent objects
     ▼
EventQueue  (custom FIFO Queue<NetworkEvent>)
     │  next()
     ▼
DetectionEngine  (orchestrator)
     │  routes each event through rule modules
     ├─► BruteForceDetector   (HashMap + SlidingWindow)
     ├─► PortScanDetector     (HashMap + SlidingWindow)
     ├─► DDoSDetector         (SlidingWindow + HashMap)
     ├─► SQLInjectionDetector (Trie)
     ├─► SuspiciousIPDetector (HashMap + LinkedList)
     └─► AccessPolicyDetector (HashMap + Queue)
     │  returns List<Detection>
     ▼
ThreatScorer  (MaxHeap + BST)
     │  scores, classifies Low/Medium/High/Critical
     ▼
AlertManager  (MaxHeap by severity, MinHeap by time)
     │  creates Alert records → DB
     ▼
UI notified via SwingWorker / EventBus callbacks
```

## 3. Package and File Structure
```
CYBNEXIS/
├── build.xml                    Ant build script
├── nbproject/                   NetBeans IDE metadata
│   ├── project.xml
│   ├── project.properties
│   └── build-impl.xml
├── src/
│   ├── config.properties        DB credentials, thresholds, weights
│   └── com/cybnexis/
│       ├── AppLauncher.java     main()
│       ├── config/
│       │   ├── AppConfig.java
│       │   └── DatabaseManager.java
│       ├── dsa/
│       │   ├── CyberLinkedList.java
│       │   ├── CyberQueue.java
│       │   ├── CyberStack.java
│       │   ├── CyberMinHeap.java
│       │   ├── CyberMaxHeap.java
│       │   ├── CyberBST.java
│       │   ├── CyberTrie.java
│       │   ├── CyberGraph.java
│       │   ├── BFSTraversal.java
│       │   ├── DFSTraversal.java
│       │   ├── MergeSort.java
│       │   └── SlidingWindow.java
│       ├── model/
│       │   ├── NetworkEvent.java
│       │   ├── Detection.java
│       │   ├── Alert.java
│       │   ├── Incident.java
│       │   ├── Evidence.java
│       │   ├── IPRecord.java
│       │   ├── ThreatRecord.java
│       │   ├── BlocklistEntry.java
│       │   ├── User.java
│       │   ├── AuditLog.java
│       │   └── enums/  (Severity, AlertStatus, IncidentStatus, Protocol, Role)
│       ├── repository/
│       │   ├── NetworkEventRepository.java
│       │   ├── AlertRepository.java
│       │   ├── IncidentRepository.java
│       │   ├── EvidenceRepository.java
│       │   ├── IPRecordRepository.java
│       │   ├── ThreatRepository.java
│       │   ├── BlocklistRepository.java
│       │   ├── UserRepository.java
│       │   └── AuditRepository.java
│       ├── service/
│       │   ├── DetectionService.java
│       │   ├── ThreatScoringService.java
│       │   ├── IPReputationService.java
│       │   ├── AlertService.java
│       │   ├── IncidentService.java
│       │   ├── EvidenceService.java
│       │   ├── BlocklistService.java
│       │   ├── ReportService.java
│       │   └── UserService.java
│       ├── detection/
│       │   ├── DetectionEngine.java
│       │   ├── BruteForceDetector.java
│       │   ├── PortScanDetector.java
│       │   ├── DDoSDetector.java
│       │   ├── SQLInjectionDetector.java
│       │   ├── SuspiciousIPDetector.java
│       │   └── AccessPolicyDetector.java
│       ├── intelligence/
│       │   ├── ThreatScorer.java
│       │   ├── AttackGraphBuilder.java
│       │   └── HistoricalAnalytics.java
│       ├── forensics/
│       │   ├── EvidenceCollector.java
│       │   ├── IntegrityVerifier.java
│       │   └── TimelineBuilder.java
│       ├── response/
│       │   ├── AlertManager.java
│       │   └── BlocklistManager.java
│       ├── admin/
│       │   ├── UserManager.java
│       │   ├── AuditLogger.java
│       │   └── ReportGenerator.java
│       ├── util/
│       │   ├── HashUtil.java
│       │   ├── DateUtil.java
│       │   └── CSVExporter.java
│       └── ui/
│           ├── MainFrame.java
│           ├── components/
│           │   ├── SeverityBadge.java
│           │   ├── StatusBadge.java
│           │   ├── CyberTable.java
│           │   ├── MetricCard.java
│           │   ├── Sidebar.java
│           │   └── TopBar.java
│           ├── panels/
│           │   ├── DashboardPanel.java
│           │   ├── NetworkMonitorPanel.java
│           │   ├── AlertsPanel.java
│           │   ├── IncidentsPanel.java
│           │   ├── ThreatIntelPanel.java
│           │   ├── GraphAnalysisPanel.java
│           │   ├── ForensicsPanel.java
│           │   ├── BlocklistPanel.java
│           │   └── AdminPanel.java
│           ├── dialogs/
│           │   ├── LoginDialog.java
│           │   ├── IncidentDialog.java
│           │   ├── EvidenceDialog.java
│           │   ├── UserDialog.java
│           │   └── ReportDialog.java
│           └── util/
│               ├── UITheme.java
│               └── TableModelFactory.java
├── lib/
│   ├── mysql-connector-j-8.x.jar
│   ├── openpdf-*.jar
│   └── bcprov-jdk18on-*.jar
├── sql/
│   └── schema.sql
├── evidence/           (runtime: evidence files stored here)
├── reports/            (runtime: exported reports)
└── docs/
    ├── memory.md
    ├── architecture.md
    └── implementation_plan.md
```

## 4. Database Schema (MySQL)

### Core Tables
- **users** (id, username, password_hash, salt, role, created_at, last_login, active)
- **network_events** (id, source_ip, dest_ip, source_port, dest_port, protocol, event_type, request_detail, timestamp, scenario_name)
- **ip_records** (id, ip_address, reputation_score, threat_category, status[trusted/flagged/blocked], first_seen, last_seen, notes)
- **detections** (id, event_id, detector_type, matched_signature, severity, score, created_at)
- **alerts** (id, detection_id, source_ip, title, description, severity, status[New/Acknowledged/Linked/Closed], created_at, updated_at, assigned_to)
- **incidents** (id, title, description, severity, status[Open/Investigating/Resolved/Closed], investigator_id, created_at, updated_at, resolution_notes)
- **incident_alerts** (incident_id, alert_id) — join table
- **evidence** (id, incident_id, title, description, source_event_id, file_path, sha256_hash, collected_at, collected_by)
- **blocklist** (id, ip_address, reason, added_by, added_at, removed_at, active)
- **blocklist_history** (id, ip_address, action[ADD/REMOVE], performed_by, performed_at, reason)
- **threat_scores** (id, detection_id, frequency_score, severity_score, reputation_score, category_score, total_score, classification, created_at)
- **audit_logs** (id, user_id, action, target_type, target_id, detail, timestamp)

## 5. Custom DSA — Role Mapping

| Structure | Used In | Purpose |
|---|---|---|
| CyberQueue | EventQueue, BFS | FIFO event buffer |
| CyberStack | BlocklistManager, Timeline | Undo/LIFO history |
| CyberLinkedList | SuspiciousIPDetector, AlertManager | Per-IP event history |
| SlidingWindow | BruteForce, PortScan, DDoS | Time-bounded counters |
| CyberMaxHeap | ThreatScorer, AlertManager | Top priority in O(1) |
| CyberMinHeap | AlertManager | Oldest unacknowledged alert |
| CyberBST | ThreatScorer, Reports | Ordered threat lookup |
| CyberTrie | SQLInjectionDetector | Signature prefix matching |
| CyberGraph | AttackGraphBuilder | IP/event relationships |
| BFSTraversal | GraphAnalysisPanel | Level-order neighbour expansion |
| DFSTraversal | GraphAnalysisPanel | Deep chain traversal |
| MergeSort | Reports, Timeline, ThreatList | Stable O(n log n) sort |

## 6. UI Navigation Structure

```
LoginDialog
    └── MainFrame
         ├── Sidebar (always visible)
         │   ├── Dashboard
         │   ├── Network Monitor
         │   ├── Alerts
         │   ├── Incidents
         │   ├── Threat Intel
         │   ├── Graph Analysis
         │   ├── Forensics
         │   ├── Blocklist        [Admin only]
         │   └── Administration   [Admin only]
         └── ContentArea (CardLayout)
              └── Panels above
```

## 7. Role-Based Access Control
- ANALYST: Dashboard, Network Monitor, Alerts, Incidents, Threat Intel, Graph Analysis, Forensics
- ADMIN: All Analyst panels + Blocklist + Administration
- Access enforced in service layer, not just by hiding buttons
- Session stored in AppSession singleton

## 8. Security Design
- Passwords: SHA-256(password + salt), salt is random 16-byte hex, stored separately
- All DB queries use PreparedStatement — no string concatenation
- Evidence folder write-protected after collection (read-only file permission)
- Audit log written for every admin action and login attempt
- Role checked in service methods, not only in UI

## 9. Swing EDT and Threading
- All DB calls from SwingWorker or background thread
- UI updates only on EDT via SwingUtilities.invokeLater()
- DetectionEngine runs on a scheduled ScheduledExecutorService (1-second tick)
- Live dashboard refreshes every 2 seconds via Timer
