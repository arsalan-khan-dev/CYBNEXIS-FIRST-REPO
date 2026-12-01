# Central Service TLS Enforcement Guide

## Production listener

The default central profile is `prod`. It enables HTTPS on
`CYBNEXIS_SERVICE_PORT` (default `8443`) and requires client authentication
(`server.ssl.client-auth=need`). No additional plaintext connector is
configured. A protected request arriving without a valid trusted client
certificate cannot complete the TLS handshake.

Before application startup, `ProductionTlsEnvironmentPostProcessor` verifies:

- production HTTPS is enabled and client authentication is exactly `need`;
- configured PKCS12 key/trust stores can be loaded with their supplied
  passwords;
- the server key store contains a private key and current X.509 certificate
  chain; and
- the trust store contains current X.509 trust material.

Spring/Tomcat TLS validates the peer chain during handshake. Collector
controllers then apply identity and protocol authorization. A trusted CA
certificate is not by itself permission to ingest: the collector CN must match
the collector header and protocol-specific allowlist, deployment identity must
match trusted server context, and the event identity must match its endpoint.

## Protected routes and behavior

- `POST /api/v1/collector/ipfix/batches`
- `POST /api/v1/collector/netflow-v9/batches`
- `POST /api/v1/collector/syslog/batches`

All three routes share the required TLS listener and enforce certificate
validity, collector identity, deployment identity, and protocol/event identity.
Other protected APIs are also served only by the configured TLS connector in
production. Authorization remains least-privilege and route-specific.

The explicit `dev` and `test` profiles set TLS off for isolated local
development and test. They must not be used in production; an unqualified
profile does not silently select them.

## Proxy and load-balancer boundary

The application currently expects to receive and validate the client
certificate itself. Do not terminate client mTLS at a proxy and forward
caller-controlled certificate headers. A proxy design needs a separately
approved authenticated proxy-to-service channel and a verifiable, tamper-proof
identity propagation mechanism; that design is not implemented here.

## Revocation and audit limits

The configured trust manager validates chains and dates but has no demonstrated
CRL/OCSP revocation policy. Collector allowlist/configuration changes and
truststore changes must be audited by the deployment owner; this code does not
provide an append-only certificate administration audit log or instant
centralized revocation.
