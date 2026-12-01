# CYBNEXIS Batch 26 — Trusted Exporter Onboarding Report

**Approved exporter:** UNAVAILABLE  
**Exporter authentication:** NOT IMPLEMENTED  
**REAL provenance:** DISABLED / REJECTED for current UDP telemetry

## Environment qualification

No approved physical router, firewall, switch, or virtual appliance was
identified. Device model, firmware, exporter address, template behavior,
network restrictions, and permission to generate test traffic are therefore
unknown. No network scan or exporter probe was performed.

## Existing collector trust properties

The IPFIX collector currently listens for UDP. Its exporter registry matches
source IP addresses against configured CIDRs; this is an allowlist, not
cryptographic proof of physical exporter identity. `TelemetryProvenance`
rejects `REAL` for UDP telemetry without authenticated exporter identity.
NetFlow v9 and Syslog have no qualified authenticated exporter path in the
observed deployment.

Collector-to-central is a separate boundary: `CentralIngestionClient` requires
HTTPS, a PKCS#12 collector identity, a central truststore, and HTTPS endpoint
identification. This does not authenticate the exporter. Central collector
routes also require the collector authority.

## Conditional protocol choice

If an owner-approved device supports it, assess IPFIX over TLS/TCP with
mutual certificate authentication as the first candidate. This is a
conditional design, not an available feature: the current IPFIX listener is
UDP and no TLS/TCP exporter listener or exporter certificate registry is
qualified. If unsupported by the actual device, choose only after reviewing
its documented authenticated export options and approved lab constraints.

## Required before onboarding

- Owner-approved device inventory: make/model, firmware, and supported
  telemetry/export protocols.
- Isolated test network, authorized destination, permitted traffic profile,
  and owner-approved test window.
- Unique centrally governed exporter identity bound to a physical asset and
  deployment.
- Exporter-to-collector cryptographic authentication, strict chain and
  reference-identity validation, expiry/revocation handling, fail-closed
  authorization, and auditable revocation.
- Separate collector-to-central mTLS identity and central authorization.
- Template/schema validation and source evidence preserved through ingestion.
- End-to-end test proving source identity, database provenance, detection,
  alert, and OIDC desktop readback.

Neither IP allowlisting nor collector mTLS is sufficient to enable REAL
provenance. No exporter was configured and no telemetry was fabricated.
