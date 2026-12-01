# Production TLS Configuration Guide

## Scope

This guide covers collector-to-central HTTPS and mutual TLS only. It does not
authenticate an upstream IPFIX, NetFlow v9, or Syslog exporter and does not
authorize REAL provenance.

## Central service

The central service defaults to the `prod` profile. The profile requires:

| Setting | Required value |
|---|---|
| `server.ssl.enabled` | `true` |
| `server.ssl.client-auth` | `need` |
| `server.ssl.key-store` | PKCS12 service key store |
| `server.ssl.key-store-password` | Supplied securely at runtime |
| `server.ssl.trust-store` | PKCS12 approved client trust store |
| `server.ssl.trust-store-password` | Supplied securely at runtime |
| `server.port` | `CYBNEXIS_SERVICE_PORT`, default `8443` |

Environment variable mapping:

- `CYBNEXIS_TLS_KEYSTORE`
- `CYBNEXIS_TLS_KEYSTORE_PASSWORD`
- `CYBNEXIS_TLS_TRUSTSTORE`
- `CYBNEXIS_TLS_TRUSTSTORE_PASSWORD`

The key store must have a private key and current X.509 certificate chain. The
trust store must contain current X.509 trust material. Startup rejects missing
or unreadable stores, wrong passwords/types, TLS disabled, optional client
authentication, and invalid/expired certificate material with diagnostics
that do not include passwords.

Provide store locations in the format supported by Spring Boot, preferably
`file:` URIs for external stores. Provision passwords from an approved secret
manager or protected service environment; do not commit them, print them, or
pass them as command-line arguments.

Configure the independent protocol allowlists through
`CYBNEXIS_ALLOWED_IPFIX_COLLECTOR_IDS`,
`CYBNEXIS_ALLOWED_NETFLOW_V9_COLLECTOR_IDS`, and
`CYBNEXIS_ALLOWED_SYSLOG_COLLECTOR_IDS`. Values are comma-separated collector
IDs. They default to empty and deny access until an owner explicitly approves
an identity for that route.

## Collectors

All three protocol collectors share `CentralIngestionClient`. Set
`CYBNEXIS_CENTRAL_BASE_URL` to an `https://` endpoint and supply:

- `CYBNEXIS_COLLECTOR_TLS_KEYSTORE`
- `CYBNEXIS_COLLECTOR_TLS_KEYSTORE_PASSWORD`
- `CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE`
- `CYBNEXIS_COLLECTOR_TLS_TRUSTSTORE_PASSWORD`

The client rejects HTTP even on loopback, missing or invalid key/trust stores,
expired or not-yet-valid client certificate chains, untrusted central server
certificates, and hostname mismatches. It does not follow redirects to
plaintext HTTP. It does not install an insecure trust manager or fallback.

If secure configuration cannot be established, the collector cannot create
its delivery client and must not send data. Delivery-time TLS failures follow
the existing retry/spool behavior; no plaintext retry is attempted.

## Explicit non-production profiles

For isolated local development, use `--spring.profiles.active=dev`; for tests,
use `--spring.profiles.active=test`. These profiles explicitly disable central
TLS and are not permitted deployment substitutes. Do not select either profile
in production. The application defaults to `prod` when no active profile is
specified.

## Deployment acceptance

Automated configuration tests and local mock TLS tests do not establish that a
deployed CA, certificate chain, DNS identity, firewall path, proxy, or service
manager is correct. The target environment must separately demonstrate:

1. A valid approved client certificate succeeds.
2. Missing, untrusted, expired, wrong-identity, and revoked credentials fail.
3. Server trust and DNS hostname verification are active.
4. HTTP and HTTPS-to-HTTP redirects cannot deliver protected requests.
5. Each protocol endpoint applies the expected collector and deployment
   authorization.

Runtime CRL/OCSP revocation is not configured by this implementation.
Revocation-specific acceptance must remain blocked until an owner-approved
revocation mechanism is implemented and independently validated.
