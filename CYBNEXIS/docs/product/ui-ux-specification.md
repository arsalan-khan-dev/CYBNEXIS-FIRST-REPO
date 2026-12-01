# CYBNEXIS Desktop UI/UX Specification

## 1. Product form

The primary product is an installed Java desktop application for desktop/laptop
operators. The current Swing interface is the starting client and is retained
by default; another Java desktop toolkit is only an option after a documented
technical evaluation. A local run is suitable for development/demo; a
production client should authenticate to the central organization service and
must not connect directly to a shared production database. A browser application
is not the primary UI.

English is the first interface language; layout and message resources should
allow later localization. No mobile-first requirement is set.

## 2. Navigation

Recommended primary navigation:

1. Overview dashboard
2. Sites and network segments
3. Asset inventory and identity conflicts
4. Logical topology
5. Physical topology and infrastructure health
6. Traffic analytics
7. Alerts and detections
8. Incidents and investigations
9. Threat intelligence
10. Response proposals and approvals
11. Collectors and integrations
12. Reports
13. Audit and compliance
14. System health
15. Administration and policies

Navigation and visible actions are permission-aware, but server authorization
is authoritative. Users should see the active organization, site scope, source
health/data freshness, and whether data is simulated or real.

## 3. Role-oriented workflows

- **Network administrator:** site/segment health → inventory conflicts →
  read-only infrastructure status → approve discovery scope → inspect
  topology provenance.
- **Security analyst:** potential alert queue → source/model/rule evidence →
  asset/site context → disposition or incident → timeline.
- **Incident responder:** assigned incidents → linked alerts/assets/evidence →
  investigation notes → propose response → track approver and confirmed
  execution result.
- **IT helpdesk:** assigned device/connectivity issues and limited inventory
  fields; no unrestricted detection, user, or response controls.
- **Manager:** scoped posture, risk and operational reports without low-level
  sensitive telemetry unless explicitly authorized.
- **Auditor:** read-only authorized records, exports, audit verification and
  retention status.
- **Platform administrator:** users/scopes, SSO, integrations, retention,
  notification policy, approvals, backups/health.

## 4. Key screens and content

### Overview

Show known/active/inactive assets, unknown/unapproved devices, critical assets,
sites/segments, alert severity, open incidents, high-risk devices, recent
suspicious activity, traffic trend, collector/source health, ingestion delay,
and pending approvals. Each metric links to a scoped detail view and displays
freshness/source status.

### Inventory

Search/filter by site, segment, owner, criticality, status, type, and identity.
Display known values alongside source and last-seen; unknown fields remain
unknown. Provide CSV preview/validation before import. Identity conflicts must
show before/after identifiers and explicit reviewed merge controls.

### Topology

Separate logical observed communications from physical verified connections.
Use different legends, provenance, time windows, and confidence/status. Never
draw a flow edge as a confirmed physical link. Unknown and stale links are
visually distinct. Site/building/floor/device/interface navigation supports
large layouts and filtering.

### Traffic analytics

Top talkers, volume/time trends, segment/site comparisons, protocol and service
views, and interface utilization only when source counters are available.
Explain when application identification is inferred or unavailable.

### Alerts and incidents

Prioritize by severity, age, site, category, assignment, and status. Mark
detector type (rule, indicator, behavior model), source data, confidence when
applicable, model/rule version, rationale, and links to assets/events. Use
“potential threat” language. Keep dispositions and analyst rationale visible.

### Response approvals

Show proposer, target/asset criticality, exact requested change, duration,
business reason, expected impact, exclusions, expiry, required approval count,
and integration status. Provide distinct approve/reject actions and require a
reason. Never present a proposal as an executed change.

### Reports, audit, health

Reports are role-filtered and export actions are audited. Audit screen supports
chain verification and time-scoped search. Health dashboard exposes last
success, delay, queue, errors, certificate/credential status without revealing
secrets.

## 5. Interaction and visual requirements

- Professional, consistent desktop layouts with resizable panels and readable
  dense tables.
- Clear severity colors plus text labels; color is never the only signal.
- Keyboard navigation, focus indication, accessible contrast, sortable/filterable
  lists, and meaningful empty/loading/error states.
- Confirm destructive or security-impacting actions, show their consequences,
  and make the required approval policy explicit.
- Never use success-shaped fallback for failed ingestion, authorization,
  report creation, or external action.
- Distinguish **Live**, **Delayed**, **Disconnected**, **Simulated**, and
  **Unknown** data states.
- Show original timestamp and receive timestamp where their distinction is
  useful.

## 6. Prototype-to-product gap

The current UI has Dashboard, Network Monitor, Alerts, Incidents, Threat Intel,
Graph Analysis, Forensics, Blocklist, and Administration panels. It has no
asset/sites/integrations/approval/report/system-health navigation. Existing
panels are Swing cards with database calls, some `SwingWorker` usage, and
prototype styling. They do not yet provide the central client/server workflows
specified above.
