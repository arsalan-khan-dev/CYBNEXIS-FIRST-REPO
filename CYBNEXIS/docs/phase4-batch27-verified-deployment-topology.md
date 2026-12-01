# CYBNEXIS Batch 27 — Verified Deployment Topology

**Deployed university topology:** BLOCKED — no approved endpoints or lab
infrastructure have been verified  
**Topology below:** Conditional logical design based on the implemented
CYBNEXIS boundaries; it is not a deployment record

```text
Authorized exporter
    -- authenticated exporter-to-collector transport (not implemented) -->
Protocol collector (IPFIX / NetFlow v9 / Syslog)
    -- HTTPS + distinct collector mTLS identity -->
Central service (production profile, HTTPS)
    -- MySQL TLS with VERIFY_IDENTITY, least-privilege account -->
Approved database

Desktop CENTRAL-only client -- HTTPS + OIDC access token --> Central service
Desktop -- Authorization Code + PKCE --> Approved OIDC provider
Central service -- HTTPS/JWKS --> Approved OIDC provider
```

No hostname, address, VLAN, route, exporter identity, database, or certificate
is assigned in this design.

## Verified implementation constraints

- Production central service is configured separately from `dev`; HTTPS uses
  port 8443 by default and requires client certificates (`client-auth: need`).
- Collector-to-central ingestion requires HTTPS, a collector certificate and
  truststore, and central collector authorization. This boundary does not
  establish exporter identity.
- Current collector inputs are UDP IPFIX, NetFlow v9, and Syslog. The
  exporter registry uses source-CIDR matching; `REAL` provenance is rejected
  for unauthenticated UDP sources.
- Desktop OIDC uses a public client with PKCE and no client secret. The
  desktop does not present a client certificate. The production listener's
  mandatory client-certificate requirement therefore needs an owner-approved
  ingress/listener design that preserves collector mTLS.
- Central-to-database remote MySQL connections require
  `sslMode=VERIFY_IDENTITY`.

## Topology qualification

The candidate boundaries are defined, but no end-to-end network path is
verified. Do not configure production endpoints or enable `REAL` provenance
until the university owner supplies the approved host inventory, network
policy, exporter identity/authentication method, PKI, secret store, database,
and identity provider.
