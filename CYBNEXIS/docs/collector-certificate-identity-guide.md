# Collector Certificate Identity Guide

## Identity model in the current implementation

Collector certificates authenticate the collector connecting to the central
service. They do not authenticate the device that emitted UDP telemetry.
Exporter identity, source address, IPFIX Observation Domain ID, NetFlow v9
Source ID, and Syslog hostname remain observed or asserted metadata.

For each central collector route:

1. TLS validates the client certificate chain against the configured central
   trust store and checks the certificate validity period.
2. The route derives a collector ID from the certificate subject CN.
3. The certificate CN must equal `X-CYBNEXIS-Collector-ID`.
4. That ID must be in the protocol-specific central collector allowlist.
5. `X-CYBNEXIS-Deployment-ID` must match both trusted organization context and
   configured deployment identity.
6. Event collector IDs and event protocol/source type must agree with the
   route. Mismatches fail before ingestion.

The collector ID header, deployment header, and event payload are not proof
by themselves. The certificate chain, allowlist, trusted deployment context,
and route-specific checks are required together.

## Least-privilege mapping

Maintain distinct allowlists for IPFIX (`CYBNEXIS_ALLOWED_IPFIX_COLLECTOR_IDS`),
NetFlow v9 (`CYBNEXIS_ALLOWED_NETFLOW_V9_COLLECTOR_IDS`), and Syslog
(`CYBNEXIS_ALLOWED_SYSLOG_COLLECTOR_IDS`). Each is a comma-separated set of
collector IDs and defaults to empty (deny). Issue a separate collector
identity per deployment and protocol where practical.
Do not grant all collectors access to every route merely because their
certificate chains share a CA. Protect the truststore and allowlist changes
through approved administrative controls.

The current mapping uses certificate CN, not SAN URI or certificate
fingerprint. Avoid duplicate CNs across trust domains. Migration to unique
SAN/fingerprint mapping requires a separate compatibility and authorization
change.

## Revocation boundary

Runtime CRL/OCSP checking is not currently configured. Disabling a specific
collector requires removing/denying its allowlisted identity; invalidating a
certificate chain may require removing its trust anchor and restarting/reloading
the service. This does not provide immediate per-certificate revocation and
must be treated as an operational limitation.

## Security boundary

Collector mTLS ends at the collector-to-central connection. It is not exporter
authentication, physical-device verification, or evidence that the UDP packet
originated from an approved physical device. REAL remains rejected by all
collectors and central ingestion.
