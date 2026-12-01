# CYBNEXIS Batch 10 — Telemetry Provenance Policy Proposal

**Status:** Proposed policy, not implemented. No event or test data was
ingested. No source or schema change was made.

## Policy

`REAL` must mean **verified physical operational telemetry from an approved
physical source**, not merely “arrived over mTLS” or “the collector says REAL.”
Authentication proves the identity of the sending collector; it does not
prove whether the upstream source was a physical production device, a virtual
appliance, a packet generator, or replayed data.

| Actual origin / scenario | Proposed top-level provenance | Rationale and recording |
|---|---|---|
| Physical router/firewall/switch/server exporting operational telemetry under an approved source inventory and production scope | `REAL` | Require device/source identity, owner-approved production path, collector identity, deployment binding and auditable configuration evidence. |
| Physical device used in an isolated controlled test, including generated traffic injected into it for testing | `SIMULATION` | Test context controls classification; a physical exporter does not make deliberately generated test traffic production telemetry. |
| Virtual network appliance or virtual network device | `SIMULATION` | It emits real protocol packets but is a virtual/test source, not a verified physical production source. Record `virtual-appliance` subtype separately. |
| Protocol packet generator / software flowmeter observing controlled synthetic traffic | `SIMULATION` | Genuine wire-format packets do not turn generated test scenarios into operational telemetry. Record `generator` subtype and tool/version. |
| Unit/integration fixture or handcrafted protocol packet | `SIMULATION` | Test fixture, regardless of whether the packet parser is being exercised. Record `fixture` subtype. |
| Replayed PCAP or other captured packet/log replay | `SIMULATION` | Replay is not contemporaneous live telemetry; preserve only approved source provenance as descriptive evidence, not as `REAL`. Record `pcap-replay` subtype. |
| Manually injected or API-created test event | `SIMULATION` | Manually constructed content is test data. Record `manual` subtype and test scenario. |
| Origin, physical/virtual status, authorization or test/production context cannot be established | `UNKNOWN` | Fail closed; do not infer `REAL` from collector ID, exporter identity text or payload fields alone. |

### Is a separate `VIRTUAL` provenance value needed?

**Recommendation: no new top-level value in this batch.** The existing
`REAL`/`SIMULATION`/`UNKNOWN` model expresses the key trust decision:
verified operational physical source versus non-production/test source
versus unverified origin. A fourth top-level `VIRTUAL` category would
complicate existing API, persistence and desktop behavior without making a
virtual source more trustworthy.

Preserve subtype distinctions (`virtual-appliance`, `generator`,
`pcap-replay`, `fixture`, `manual`) as separate source-class metadata and
test/deployment identity, not as additional provenance levels. This subtype
must be supplied or validated by trusted server-side configuration, not
trusted merely because it appears in a collector payload.

## Current implementation findings

- The API enum and V4 database constraint support exactly `REAL`,
  `SIMULATION` and `UNKNOWN`.
- `TelemetryProvenancePolicy.resolve()` maps missing provenance to `UNKNOWN`.
  For `REAL`, it checks that payload collector ID matches the authenticated
  collector ID. It does not prove upstream physical origin, bind a collector
  identity to a source class, or prohibit `REAL` for a lab deployment.
- Central ingestion derives the legacy `simulation_origin` boolean from
  `provenance == SIMULATION` and persists both that boolean and the provenance
  string. The V4 `provenance` column and its CHECK constraint already support
  the proposed top-level policy.
- IPFIX and NetFlow v9 collectors currently serialize `REAL` unconditionally.
  Their current implementation therefore cannot label a virtual test source
  `SIMULATION`.
- Syslog has configurable `REAL`, `SIMULATION`, or `UNKNOWN` provenance and
  defaults to `UNKNOWN`. The Syslog batch endpoint requires a non-null
  provenance field; central ingestion applies its policy.
- Collector endpoints use certificate/collector/deployment checks and route
  registries. Those controls authenticate the collector, but current
  provenance logic does not maintain per-collector permitted provenance or
  distinguish test and production source classes.
- Existing columns include `provenance`, `simulation_origin`, collector and
  exporter identity, and `collection_metadata`. The last is an event payload
  field and is not an authoritative source registry.

## Enforcement gap and no-schema path

The top-level classification can fit the current API/database without a
schema migration, but the **policy is not enforceable end to end by current
behavior**. Before any virtual IPFIX or NetFlow v9 ingestion, a separate
approved implementation change is required to:

1. Let the flow collectors emit `SIMULATION` under an explicit lab identity
   or configuration, while retaining the existing default only where its
   origin is actually approved as `REAL`.
2. Make central policy bind collector identity + deployment + protocol to
   permitted provenance/source class; reject a request that claims `REAL`
   from a registered lab/generator identity. Do not rely solely on a payload
   label.
3. Keep test collector identities, spool/key paths, deployment and database
   separate from production identities and data.
4. Preserve subtype details as validated metadata or server-maintained
   identity/configuration. Do not present unvalidated `collection_metadata`
   as proof of physical origin.
5. Add focused tests for REAL/SIMULATION/UNKNOWN across the three protocol
   routes, including spoofed provenance and collector/deployment mismatch.

These changes use the existing enum/column/constraint and should not require
a schema migration if only the existing three values and fields are used.
Adding a new top-level provenance value or a separately queryable,
server-owned source-class field would require a distinct schema/API review.
No implementation is authorized by this proposal.

## Operational controls

- Separate production and lab deployments, DBs, collectors, certificates,
  spool paths and identities; do not replay tests into production.
- Preserve test scenario ID, source software/version, source class, observed
  exporter identity and timestamps in evidence.
- Do not upgrade `UNKNOWN` to `REAL` based on a successful TLS handshake or
  a collector-supplied label.
- Keep historic synthetic and virtual evidence identified as such even if
  protocol packets are standards-compliant.
- Display provenance consistently in API and Swing views; keep subtype
  distinctions descriptive and avoid presenting them as stronger
  authentication.

## Owner decisions

Product/data owner and security owner must approve the meaning of `REAL`, the
classification table above, provenance enforcement rules, source identity
registry, lab/production separation and any future implementation change.
Until approved and implemented, virtual flow ingestion remains blocked.
