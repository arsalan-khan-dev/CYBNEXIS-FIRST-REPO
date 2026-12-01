# Central Ingestion Security Guide — Provenance

## Authentication versus source provenance

Collector mTLS proves which configured collector connected to central
service. It does not prove which physical device emitted an upstream UDP
datagram. IPFIX, NetFlow v9 and Syslog inputs currently use UDP; their
source-address and hostname values are observed or parsed by the collector
and then carried in its authenticated request. They are useful for
allowlisting and investigation, but are not independent cryptographic proof
of a physical exporter.

## Fail-closed central decision

For each collector event, the central service requires:

1. An authenticated collector identity.
2. A payload collector ID matching that authenticated identity.
3. A matching configured deployment ID and protocol.
4. An explicit allowed provenance value in the central deployment policy.
5. Any configured exporter identity/address scope to match the request.

Missing policy, mismatched identity/deployment/protocol/provenance, invalid
source scope, and `REAL` on the event API or any currently supported UDP
collector route are rejected. The decision runs before deduplication and
persistence so a mismatched provenance claim cannot be accepted as a
duplicate.

`REAL` is disabled even if an operator puts it in a collector policy.
Configuration validation rejects such policy at service startup. This is
intentional until a separate, independently verifiable exporter identity
mechanism is implemented and approved. Do not relax this gate to make a lab
or legacy collector work.

## Policy configuration

The default value in `application.yml` is an empty
`cybnexis.telemetry.provenance.policies` list. Only authorized, deployment
specific entries for `SIMULATION` or `UNKNOWN` should be added for current
UDP collector protocols. See the [collector deployment configuration
guide](./collector-deployment-configuration-guide.md) for a test-only
example and configuration fields.

No unauthenticated external request can set the policy. Policy changes are
deployment configuration changes and require the owning security and
platform approvals. Do not place secrets in the policy list.

## Persistence and history

The existing V4 schema stores provenance in its constrained enum column and
stores `simulation_origin` for compatibility. Ingestion sets the latter
from whether provenance is `SIMULATION`. No schema migration or update of
retained rows was made. Existing historical `REAL` values do not contain a
separate provenance-verification record. The desktop therefore displays
them as `REAL (UNVERIFIED)`, not as verified physical sources.

## Negative-test expectations

Automated coverage verifies payload elevation rejection, authenticated
collector identity mismatch, protocol/deployment policy binding, policy
absence, source-scope mismatch, REAL rejection despite matching exporter
fields, UNKNOWN defaulting, SIMULATION preservation, and rejection before
deduplication/persistence. Full-suite evidence and limitations are in the
[Batch 11 report](./phase4-batch11-provenance-trust-boundary-report.md).

## Operational restrictions

- Do not use the unapproved local MariaDB or touch retained data for this
  validation.
- Do not create certificates, change OIDC settings, alter firewalls, or
  start network-facing services without separate approval.
- Do not claim physical exporter verification, live mTLS qualification,
  pilot readiness or production readiness from unit/H2/loopback tests.
- Keep Phase 4 Step 5 PARTIAL and deployment NOT QUALIFIED FOR PILOT
  DEPLOYMENT.
