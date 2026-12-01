# CYBNEXIS Phase 4 Batch 11 — Provenance Trust-Boundary Report

**Status:** Implemented with fail-closed behavior; automated regression passed.
**Deployment classification:** NOT QUALIFIED FOR PILOT DEPLOYMENT.
**Phase 4 Step 5:** PARTIAL.

## Outcome

The three collector protocols currently receive telemetry over UDP. UDP
source addresses, Syslog hostnames, and collector-supplied event fields do
not cryptographically authenticate a physical exporter. Collector mTLS
authenticates the collector connection, not the upstream device. An
exporter/IP allowlist therefore cannot, by itself, verify physical origin.

Accordingly, IPFIX, NetFlow v9 and Syslog collectors now default to
`UNKNOWN`, support explicit `SIMULATION`, and reject `REAL` at collector
configuration time. Central ingestion independently rejects `REAL` for
these UDP routes, even if a collector changes its payload or an operator
adds a policy entry. Central event API submissions also cannot claim `REAL`.
No source class is promoted automatically.

## Source-to-database provenance flow

```text
IPFIX UDP / NetFlow v9 UDP / RFC 5424 Syslog UDP
  -> collector source allowlist and protocol parser
  -> collector provenance config (default UNKNOWN; REAL rejected)
  -> normalized event and encrypted spool (provenance retained)
  -> collector HTTPS/mTLS delivery
       TLS identity = collector, not physical exporter
  -> central protocol controller (route and collector identity checks)
  -> EventIngestionService
       protocol + deployment + authenticated collector + explicit policy
       optional exporter identity/address scope for the configured route
       REAL always rejected for currently supported UDP inputs
  -> existing V4 event persistence
       provenance + legacy simulation_origin boolean
  -> alert/read DTOs preserve event provenance
  -> desktop displays SIMULATION / UNKNOWN; historical REAL is labeled
     "REAL (UNVERIFIED)" because physical verification is not persisted
```

The optional central exporter identity/address lists constrain event scope;
they are not proof that the upstream source is a physical device. A collector
certificate, hostname, UDP source address, and payload field are not
independent physical-exporter credentials.

## Enforcement details

- Collector provenance is strict: absent or blank values resolve to
  `UNKNOWN`; values outside `REAL`, `SIMULATION`, and `UNKNOWN` fail
  configuration parsing.
- Each UDP collector rejects `REAL` at startup, even when a UDP exporter
  allowlist is configured.
- Collector delivery routes require an explicit policy bound to collector
  ID, configured deployment ID, protocol and permitted provenance. The
  default policy list is empty; absent policy is a rejection, not a fallback.
- The policy checks payload collector ID against the authenticated collector
  identity. Configured exporter identity/address scopes are enforced when
  supplied.
- Central ingestion rejects `REAL` for the event API and for each UDP
  collector protocol before deduplication or persistence.
- An unauthorized or mismatched provenance value is rejected. It is not
  silently rewritten to `UNKNOWN` or accepted as a duplicate.
- Persistence continues to derive `simulation_origin` from
  `provenance == SIMULATION`. No migration or retained-record update was
  made.

## Backward compatibility

Older collectors that hardcode `REAL` will be rejected by central ingestion.
Rollout therefore requires coordinated collector and central-service
deployment. Collector routes also require explicit per-protocol policies;
the shipped central configuration has an empty policy list and remains
fail-closed until an operator configures a test or operational deployment.
No database schema or API field was added.

Existing records were not modified. The desktop now labels any persisted
`REAL` as unverified because the existing schema does not record proof of
physical exporter authentication or policy version. It would be unsafe to
retroactively describe historical `REAL` values as verified.

## Validation evidence

| Scope | Result |
|---|---|
| Focused collector config/listener tests | PASS: 19 tests, 0 failures/errors/skips |
| Full collector suite | PASS: 91 tests, 0 failures/errors/skips |
| Focused central provenance/controller/ingestion tests | PASS: 30 tests, 0 failures/errors/skips |
| Full central-service suite | PASS: 116 tests, 0 failures/errors, 7 skipped (6 Docker/Testcontainers and 1 opt-in MariaDB) |
| Desktop Java 17 source/target compile on JDK 21 and `TestSuite` | PASS: 15 test groups; repository DB integration skipped because its opt-in flag was not set |
| MariaDB-specific or live exporter qualification | NOT RUN |
| Live cross-protocol mTLS, OIDC reader readback, and physical-device provenance | NOT RUN |

Tests use unit fixtures, H2, and local loopback listeners only. No local
MariaDB service or retained database was accessed. No schema migration,
credential, certificate, network, firewall, or deployment setting was
changed.

## Remaining owner decisions and blockers

1. Security and product/data owners must approve the meaning and evidence
   standard for `REAL`.
2. A future design must provide exporter-origin authentication that the
   central service can verify independently. Source IP/hostname allowlists
   alone are insufficient. Current UDP/IPFIX, UDP/NetFlow v9 and
   UDP/Syslog therefore remain unable to produce verified `REAL`.
3. Platform/security owners must approve test deployment identities,
   collector certificates, policy values and isolated network before
   ingestion testing.
4. Historical REAL records cannot be upgraded to verified status without
   separate evidence; this batch preserves them unchanged.
5. Real exporter/device compatibility, live mTLS/MariaDB/OIDC acceptance,
   operational recovery and pilot gates remain open.

No live protocol qualification, physical exporter verification, pilot
readiness, or production readiness is claimed.
