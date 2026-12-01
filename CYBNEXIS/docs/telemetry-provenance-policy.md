# CYBNEXIS Telemetry Provenance Policy

**Implemented policy status:** Fail-closed interim enforcement, 2026-11-27.
The [Batch 11 trust-boundary report](./phase4-batch11-provenance-trust-boundary-report.md)
records implementation and validation evidence.

## Approved values

| Value | Meaning | Use |
|---|---|---|
| `REAL` | Verified physical operational source under an approved deployment policy | Not currently available for the supported UDP collector protocols. |
| `SIMULATION` | Virtual appliances, generated packets, fixtures, packet/log replay, manually injected test data, and controlled test traffic | Use for known test/synthetic origins. |
| `UNKNOWN` | Origin or test/production context cannot be verified | Safe default; never promote automatically. |

No separate `VIRTUAL` value is introduced. Virtual sources are `SIMULATION`.

## Trust rules

1. Collector mTLS authenticates the collector identity only. It does not
   establish physical exporter identity.
2. UDP source IP, Syslog hostname, exporter identity text and payload
   provenance are not cryptographic proof of physical origin.
3. Missing provenance resolves to `UNKNOWN`; invalid values fail parsing.
4. IPFIX, NetFlow v9 and Syslog collector configurations reject `REAL`.
   Central ingestion independently rejects `REAL` for all three UDP routes
   and for the event API.
5. Collector-route ingestion requires an explicit central policy bound to
   authenticated collector ID, deployment ID, protocol and allowed
   provenance. An empty or mismatched policy rejects ingestion.
6. Central exporter identity/address scopes, when configured, constrain the
   request; they do not enable `REAL` or prove source hardware.
7. `UNKNOWN` is never converted to `REAL`. A collector cannot elevate
   provenance by changing its payload.
8. The service persists the selected provenance and derives the existing
   `simulation_origin` boolean from `SIMULATION`. Historical records are
   not rewritten.
9. A persisted historical `REAL` is displayed as unverified because the
   existing schema has no independently verifiable source-authentication
   record.
10. Provenance describes origin classification, not whether an event is an
    attack or whether an alert is confirmed.

## Current enforcement and future `REAL` gate

The current protocols use UDP from exporter to collector. Central service
cannot independently observe or authenticate the exporter-to-collector
network connection. No approved exporter authentication mechanism or
owner-approved source policy is present. Thus the safe implementation is to
reject `REAL`, not to infer it from collector identity or a source allowlist.

Enabling `REAL` in a future change requires a separately approved design that
provides verifiable exporter-origin evidence, binds it to collector,
deployment, protocol and device identity, and records the verification
decision. A new source class or schema field must be reviewed separately;
this batch does not add one.

## API and rollout behavior

- The event API accepts `SIMULATION` and `UNKNOWN`; `REAL` is rejected.
- Collector routes accept only the provenance configured in a matching
  central policy. Current supported UDP routes reject `REAL` regardless of
  policy content.
- Existing collectors that hardcode `REAL` must be upgraded before central
  policy is enabled.
- The central default policy list is empty. Configure explicit test policies
  only in an authorized deployment.
- No migration is required for the existing `REAL`, `SIMULATION`, and
  `UNKNOWN` values. Historical values remain unchanged and must not be
  treated as newly verified.

See the [collector configuration guide](./collector-deployment-configuration-guide.md)
and [central ingestion security guide](./central-ingestion-security-guide.md).
