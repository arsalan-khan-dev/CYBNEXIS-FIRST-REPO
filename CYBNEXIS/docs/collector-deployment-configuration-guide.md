# Collector Deployment Configuration Guide — Provenance

This guide covers the Batch 11 provenance settings for IPFIX, NetFlow v9 and
Syslog collectors. It does not authorize service startup or live traffic.
Deployment must follow the approved environment, certificate and network
procedures.

## Collector provenance values

| Environment variable | Default | Accepted values | Current behavior |
|---|---|---|---|
| `CYBNEXIS_IPFIX_PROVENANCE` | `UNKNOWN` | `REAL`, `SIMULATION`, `UNKNOWN` | `REAL` fails collector configuration. |
| `CYBNEXIS_NETFLOWV9_PROVENANCE` | `UNKNOWN` | `REAL`, `SIMULATION`, `UNKNOWN` | `REAL` fails collector configuration. |
| `CYBNEXIS_SYSLOG_PROVENANCE` | `UNKNOWN` | `REAL`, `SIMULATION`, `UNKNOWN` | `REAL` fails collector configuration. |

Values are parsed strictly; invalid values fail rather than falling back.
Missing or blank values resolve to `UNKNOWN`. The UDP exporter/source
allowlists remain network admission controls and do not establish physical
source provenance.

For an authorized simulation deployment, configure the corresponding
protocol variable as `SIMULATION`. For unverified origin, leave it unset or
set `UNKNOWN`. Never use a collector payload, hostname, IP address or mTLS
certificate as grounds for setting `REAL`.

## Central policy requirements

Collector routes require an explicit central policy keyed by collector ID,
deployment ID and ingestion protocol. The shipped
`cybnexis.telemetry.provenance.policies` list is empty, so routes fail closed
until an authorized operator configures the correct test or operational
deployment. Example for an isolated test deployment:

```yaml
cybnexis:
  deployment:
    id: isolated-test
  telemetry:
    provenance:
      policies:
        - collector-id: lab-collector
          deployment-id: isolated-test
          protocol: IPFIX
          provenance: SIMULATION
          exporter-identities:
            - lab-exporter
          exporter-addresses:
            - 192.0.2.10
```

Use one policy per collector/protocol pair and match the actual deployment
ID. `protocol` accepts the supported collector protocol values (`IPFIX`,
`NETFLOW_V9`, `SYSLOG`); `EVENT_API` is not a collector policy. Source scopes
are optional exact-value constraints. They constrain the reported event
fields but do not authenticate a physical exporter.

Central configuration rejects any `REAL` collector policy. Current UDP
collectors also reject `REAL` locally, including when an exporter IP
allowlist is configured. Do not configure production provenance as a
workaround.

## Identity and secret handling

- Give each collector a unique collector ID and deployment ID consistent
  with its central policy and mTLS identity mapping.
- Keep collector private keys, keystore passwords, spool encryption keys,
  database credentials and OIDC credentials outside source control and
  ordinary command-line/log output.
- Do not embed desktop client secrets. The desktop is a public client using
  Authorization Code with PKCE.
- Use test-only certificates and credentials in a test deployment.
- Collector processes communicate with central HTTP routes only; they must
  not connect directly to MariaDB.
- Apply the existing narrow source allowlist and network controls, but do
  not interpret them as physical-device verification.

## Compatibility and rollout

Older collectors may continue to send hardcoded `REAL`. Updated central
ingestion rejects that value. Upgrade collector binaries and configure
matching central policies together; do not enable an empty, permissive or
wildcard provenance policy to preserve old behavior. No database migration
or retained-record conversion is part of this rollout.

For central rejection semantics and source trust limitations, see the
[central ingestion security guide](./central-ingestion-security-guide.md).
