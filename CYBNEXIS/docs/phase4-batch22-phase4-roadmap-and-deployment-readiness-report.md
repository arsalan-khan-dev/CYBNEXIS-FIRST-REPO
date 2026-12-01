# CYBNEXIS Batch 22 — Phase 4 Roadmap and Deployment Readiness

**Current Phase 4 Step 5:** PARTIAL  
**Pilot/deployment readiness:** NOT QUALIFIED  
**REAL provenance:** Disabled and rejected

## Batch 22 outcome

Completed a bounded environment/source review, hardened numeric IPFIX
allowlist parsing, and corrected the desktop dashboard's CENTRAL-mode
simulation presentation. Relevant targeted tests passed. No external
exporter, real telemetry or central production database was available, so
Batch 22 real-world acceptance remains BLOCKED.

## Updated readiness gates

| Gate | State | Remaining requirement |
|---|---|---|
| Owner-approved source/device | BLOCKED | Identify device model, firmware, asset owner and authorized test window. |
| Isolated network | REQUIRES OWNER APPROVAL | Establish and document a safe isolated path; existing interfaces do not prove isolation. |
| Authenticated exporter transport | BLOCKED | Select per protocol/device and implement peer identity, evidence binding and replay controls. |
| Central exporter registry | BLOCKED | Resolve Batch 12/13 governance, unique identity, audit, expiry, revocation and schema decisions. |
| REAL policy | BLOCKED | Keep central fail-closed rejection until all trust predicates are approved and independently verified. |
| Central database | BLOCKED | Configure an approved production-equivalent database and validate persistence/readback without touching retained desktop telemetry. |
| Desktop CENTRAL readback | BLOCKED | Configure HTTPS central URL, OIDC provider, user authorization and central API health; verify events/alerts/incidents. |
| Operational recovery | BLOCKED | Verify bounded retry, backlog delivery, deduplication and recovery with the approved real source. |
| Environment exposure | REQUIRES OWNER REVIEW | MariaDB is bound to all interfaces; assess and restrict only under explicit owner authorization. |

## Next execution order

1. Resolve applicable Batch 12/13 owner decisions and appoint device, PKI,
   platform, database and security approvers.
2. Provide an approved device/exporter and record model, firmware, identity,
   supported authenticated protocol options and change-control authorization.
3. Establish an isolated test network and central deployment with approved
   HTTPS/mTLS, OIDC and database configuration.
4. Implement a central, versioned exporter registry and protocol-specific
   authenticated ingress with auditable, fail-closed identity/revocation
   decisions. Keep collector-to-central mTLS separate.
5. Add negative tests for unknown, expired, revoked, misbound and replayed
   exporter identity, then conduct owner-supervised real-device qualification.
6. Verify real event receipt, central ingestion, database readback, detection,
   alert traceability, desktop readback and outage/backlog recovery. Preserve
   evidence and retain REAL only where every approved predicate passes.

No production readiness claim is made. See the [Batch 22 integration report](./phase4-batch22-real-environment-integration-report.md)
and [acceptance matrix](./phase4-batch22-real-telemetry-acceptance-test-matrix.md).
