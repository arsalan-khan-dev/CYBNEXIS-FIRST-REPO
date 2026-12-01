# CYBNEXIS Batch 27 — Port and Network Access Matrix

**Status:** Required ports are derived from current configuration/code.
University firewall access is NOT approved or verified.

| Source → destination | Protocol / port | Required control | Current status |
|---|---|---|---|
| Desktop → central API | TCP 8443 default (production) | HTTPS hostname/chain validation, OIDC bearer token, API roles; production currently also requires client cert | BLOCKED: no production endpoint; desktop client-cert/ingress design unresolved |
| Desktop → OIDC provider | TCP 443 or provider-published HTTPS port | Public client, Authorization Code + PKCE S256; no client secret | BLOCKED: provider unknown |
| OIDC provider → desktop callback | Loopback TCP ephemeral port | Exact loopback callback path, state/nonce validation; no network ingress | CONFIGURED in desktop implementation; provider registration absent |
| Central → OIDC discovery/JWKS | TCP 443 or provider-published HTTPS port | HTTPS, issuer/JWK and audience validation | BLOCKED: provider unknown |
| Collector → central ingestion | TCP 8443 default (production) | HTTPS, collector mTLS certificate, central trust validation and collector authorization | CONFIGURED in software; production listener/certificates absent |
| Central → remote MariaDB | TCP 3306 default or owner-assigned port | `sslMode=VERIFY_IDENTITY`, least-privilege runtime identity, secret manager | BLOCKED: no approved database |
| Exporter → IPFIX collector | UDP 4739 default | Current implementation has CIDR allowlisting only; insufficient exporter identity for REAL | BLOCKED for trusted/REAL telemetry |
| Exporter → NetFlow v9 collector | UDP 2055 default | Current implementation has CIDR allowlisting only; insufficient exporter identity for REAL | BLOCKED for trusted/REAL telemetry |
| Exporter → Syslog collector | UDP 5514 default | Current implementation has CIDR allowlisting only; insufficient exporter identity for REAL | BLOCKED for trusted/REAL telemetry |
| Operator → secret manager / PKI | Owner-defined HTTPS endpoints | University-approved identity, role, audit, and egress policy | REQUIRES APPROVAL |

No firewall rule is requested or changed. Do not enable external access to the
current UDP collector ports as a substitute for exporter authentication. No
port is approved for the unknown PostgreSQL service.

## Port conflicts observed on the current workstation

- TCP 8080 is used by the local Java `dev` central service.
- TCP 5432 is used by local `postgres` and `com.docker.backend` listeners.
- No listener was observed on the other listed central/database/collector
  ports at assessment time.

These are workstation observations only; a free local port is not evidence
that a university host or firewall permits it.
