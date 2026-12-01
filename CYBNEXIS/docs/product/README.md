# CYBNEXIS Product Requirements Package

This package records the audited state of the imported project and the approved
product direction for its next evolution. It is requirements and design
documentation only; it does not implement the proposed product.

## Status conventions

- **Verified now**: directly observed in the imported source, schema, or build.
- **Partial / needs improvement**: some implementation exists, but it does not
  fulfill the complete workflow or production requirement.
- **Planned**: part of the approved future requirements, not implemented.
- **Provisional target**: a planning or acceptance baseline that must be
  validated by pilot and test evidence. It is not a performance claim.
- **External dependency**: requires authorized organization infrastructure,
  credentials, policy, or a separately selected integration.

## Decisions and scope

- CYBNEXIS is intended to be industry-neutral, initially useful to
  organizations with centralized IT/network administration.
- The primary interface is an installed desktop application. The existing
  Java Swing application is the starting point. The product remains Java-based
  and desktop-first; improve or replace the UI toolkit only with another Java
  desktop toolkit if a documented technical evaluation justifies it.
- The immediate development/demo environment is local. The proposed
  production direction is an organization-specific, on-premises central
  deployment with a desktop client and explicitly authorized collectors.
- The production architecture starts as one modular Java central service;
  separately deployed collectors are used where network placement or failure
  isolation requires them. Durable stores are authoritative; DSA structures
  are bounded, rebuildable processing state.
- Collector batches are acknowledged only after central durable commit;
  backlog and spool hard limits, retention expiry and bounded delivery
  concurrency are deployment parameters to measure and approve.
- Each organization initially receives an isolated deployment; shared
  multi-tenancy is deferred.
- Monitoring and control are limited to explicitly authorized networks and
  data sources. No unrestricted scanning, credential collection, or
  unauthorized network manipulation is in scope.
- Passive flow metadata is preferred over packet contents. Application,
  endpoint, and security logs are in the target design; their live connectors
  are phased and not currently implemented.
- Active discovery requires administrator-approved ranges, methods, schedule,
  visible execution status, and an audit record.
- Firewall/NAC changes are proposals until a human approves each individual
  action. Integrated execution must be auditable, scoped, and report its
  actual result.
- Retention is one finite organization-selected global duration, configured
  before production. Expiry has no investigation or legal-hold exception.

The user approved the pasted 50-point requirements baseline. Values identified
there as provisional remain provisional. Decisions that depend on a pilot
survey (such as vendors, event throughput, legal requirements, and retention
duration) are not silently assumed.

## Deliverable map

The original requested deliverables are grouped into maintainable documents;
the production-readiness checklist is included as an additional release gate:

1. [Existing System Audit Report](existing-system-audit.md)
2. [Current vs Proposed Feature Comparison](product-requirements.md)
3. [Product Requirements Document (PRD)](product-requirements.md)
4. [Software Requirements Specification (SRS)](product-requirements.md)
5. [Functional and Non-Functional Requirements](product-requirements.md)
6. [Updated System Architecture](system-architecture.md)
7. [Component and Service Architecture](system-architecture.md)
8. [Network Monitoring and Collector Architecture](system-architecture.md)
9. [Database Design and Logical ERD](data-and-api-design.md)
10. [API and Integration Specifications](data-and-api-design.md)
11. [Security and Permission Model](security-model.md)
12. [DSA Preservation and Integration Plan](dsa-preservation.md)
13. [UI/UX Screen and Navigation Specification](ui-ux-specification.md)
14. [Testing and Validation Strategy](testing-strategy.md)
15. [Deployment and Scalability Strategy](deployment-strategy.md)
16. [Risk Assessment](risks-and-roadmap.md)
17. [Phased Development Roadmap](risks-and-roadmap.md)
18. [Module Acceptance Criteria](product-requirements.md)
19. [Production Readiness Checklist](production-readiness-checklist.md)

## Approval boundary

The desktop/Java direction, Swing starting point, modular service with
authorized collectors, separate simulation mode, and no-full-packet-capture
initial scope are confirmed. Protocol adapters, OS/JRE packaging, token/session
lifetimes, exporter/log profiles, retention clock and capacity assumptions
remain proposed until pilot evidence and the approvals identified in the
architecture/deployment documents.

These are design specifications, not an implementation authorization. This
update changes product design documentation only; no source code, schema, or
build configuration was changed.
Vendor selection, final production capacity, jurisdiction-specific compliance,
and measured acceptance thresholds remain subject to deployment discovery and
pilot evidence. The detailed DSA assessment is based on the source
implementations; no correctness, concurrency, or throughput claim is made
without the tests and measurements listed in [the DSA plan](dsa-preservation.md).
