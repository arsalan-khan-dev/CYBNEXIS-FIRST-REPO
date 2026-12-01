# CYBNEXIS Batch 9 — Certificate and OIDC Preparation Guide

This is a lab-only preparation design. No certificates, keys, identities,
provider, truststore or OIDC configuration were created or changed.

## Test PKI design

1. Obtain security-owner approval for an **offline, disposable test CA**.
   Use an owner-approved tool such as Java `keytool` or OpenSSL; do not
   download unreviewed binaries. Keep the CA signing key offline and separate
   from service keys.
2. Issue a central server certificate with `serverAuth` EKU and SANs matching
   the exact loopback URI (`localhost` and/or `127.0.0.1`) selected for the
   lab. Do not rely on CN-only hostname verification.
3. Issue a distinct client certificate/key for each collector identity:
   IPFIX, NetFlow v9 and Syslog. Set `clientAuth` EKU and approved identity
   attributes; avoid a shared collector certificate.
4. Configure central to require client certificates, trust only the lab CA,
   and map each peer to its registered collector/deployment identity and
   route. Verify actual mapping in CYBNEXIS source/config before approval;
   do not infer identity from a caller-controlled HTTP header.
5. Configure collector-specific keystore/truststore paths using approved
   secret provisioning. Keep keys/passwords outside the repo, source VM,
   command history, reports and screenshots. Limit file ACLs to the service
   account; encrypt workstation storage per owner policy.
6. Configure HTTPS for the central-to-MariaDB path only if that is part of the
   approved DB design; the collector must have no DB credentials or direct
   route.
7. Record public certificate fingerprints, serials, subject/SAN/EKU,
   issuer, not-before/not-after, trust result and identity mapping. Never
   record private key bytes or passwords.
8. Use short-lived test leaf certificates, document renewal/rotation, and
   rehearse trust overlap and revocation without reusing production PKI.

### Required mTLS tests

- Valid registered test client certificate succeeds on only its allowed
  collector route and deployment.
- Missing, expired, wrong-EKU, untrusted-CA, unregistered-identity and
  collector/deployment-mismatch cases fail before event persistence.
- Server certificate hostname/CA validation succeeds for the configured
  central URI; an untrusted/wrong-name server is rejected.
- Confirm certificates cannot be used to call unrelated endpoints and that
  server logs contain no private key or bearer token data.

The existing CYBNEXIS mTLS test profile listens on `127.0.0.1:18443`, requires
client authentication and uses H2. A lab needing MariaDB must use a reviewed
lab-only configuration overlay. This profile fact does not prove a combined
MariaDB+mTLS deployment configuration.

## OIDC provider and Swing client

**Candidate:** self-hosted Keycloak community distribution if memory and
operational policy allow; otherwise use an owner-provided nonproduction
issuer. Keycloak is an OpenID Connect provider with client/user/role mapping
features; its upstream repository is Apache-2.0. No provider is currently
configured.

1. Use a dedicated test realm. Do not connect to production identity or
federate production accounts.
2. Configure local HTTPS with a server certificate issued by the lab CA.
   CYBNEXIS desktop and central properties require HTTPS issuer/JWKS and
   authorization/token URLs. Import only the test CA into the dedicated Java
   trust configuration.
3. Register the desktop as a **public** OIDC client with Authorization Code
   flow and PKCE S256 required. Client authentication/client secret must be
   disabled. Register only the exact loopback redirect used by
   `OidcAuthorizationClient`; confirm redirect construction from the current
   app rather than using a wildcard.
4. Configure issuer, authorization endpoint, token endpoint, JWKS URI,
   audience, scopes and role-claim consistently between desktop and central.
   The desktop defaults the role claim to `groups`; central's configured role
   claim must match. Confirm that roles map to CYBNEXIS `CentralRole` names
   and do not assume a Keycloak token mapper defaults to the expected claim.
5. Assign one test user the minimum read-only role that maps to
   `EVENT_READ`; test `DETECTION_READ` only if required. Create a separate
   authenticated identity without event-read permission and an invalid/
   expired-token case.
6. Verify issuer, audience, signature/JWKS, expiry and not-before checks, the
   `/api/v1/me` result, event list/detail, alert and incident endpoints, and
   deployment isolation. Capture only redacted status/role decisions and
   synthetic event IDs.
7. Verify logout/revocation behavior and ensure access/refresh/ID tokens never
   enter logs, source control, support tickets or screenshots.

CYBNEXIS uses Authorization Code + PKCE in the existing desktop; provider
configuration must not introduce an embedded desktop client secret. The
central service independently validates issuer/JWKS, audience and role
claims.

## Virtual test data and provenance

This is an owner decision that must precede data ingestion:

- IPFIX and NetFlow v9 collectors currently serialize `provenance: REAL`;
  they do not have a source-level simulation switch.
- Syslog supports `REAL`, `SIMULATION` or `UNKNOWN` configuration.
- Virtual software exporters generate genuine IPFIX/NetFlow v9 wire-format
  packets from controlled, synthetic lab traffic, but this does not establish
  a physical exporter or real organizational traffic.

The product/data owner must decide whether authenticated collector identity
alone permits `REAL` for virtual lab telemetry. If `REAL` means physical or
operational source, a separate approved code/configuration change to preserve
`SIMULATION` is required before IPFIX/NetFlow v9 virtual events are ingested.
Batch 9 makes no such change. In all cases use a separate disposable lab DB,
deployment ID, collector identities, spool directories and evidence labels;
never mix with production/retained records or call virtual results physical
device acceptance.

## Secret handling and closeout

Provision secrets only via owner-approved local secret channels. Do not put
passwords, key material, tokens, private keys or connection strings in this
guide, report, scripts, command-line arguments or repository. Store generated
test keys outside the repo with restricted ACLs and plan secure deletion/
revocation after owner-approved retention.

References: [CYBNEXIS OIDC desktop properties](../src/com/cybnexis/integration/auth/OidcDesktopProperties.java), [Keycloak administration guide](https://www.keycloak.org/docs/latest/server_admin/), [Keycloak upstream license](https://github.com/keycloak/keycloak), [mTLS profile](../central-service/src/main/resources/application-mtls-test.yml).
