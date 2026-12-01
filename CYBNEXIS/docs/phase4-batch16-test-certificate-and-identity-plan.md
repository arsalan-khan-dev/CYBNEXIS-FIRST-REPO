# CYBNEXIS — Batch 16 Test Certificate and Identity Plan

**Status:** Plan only. No certificate, private key, truststore, OIDC identity
or exporter registration was created.

## Trust and deployment identities

After owner approval, allocate one nonproduction deployment identity, for
example `cybnexis-lab-<approved-ticket>`. Register a separate collector
identity for each protocol:

| Protocol | Proposed collector identity | Protocol permission | Test source identity (traceability only) |
|---|---|---|---|
| IPFIX | `lab-ipfix-01` | IPFIX batch route only | VM ID, source address, source software/version, Observation Domain ID and run ID |
| NetFlow v9 | `lab-netflow-v9-01` | NetFlow v9 route only | VM ID, source address, source software/version, Source ID and run ID |
| Syslog | `lab-syslog-01` | Syslog route only | VM ID, source address, configured hostname, RFC 5424 app/procid/structured run ID |

These names are examples, not registered identities. Central authorization
must bind each authenticated client certificate identity to its collector
ID, deployment ID and one protocol permission. Default allowlists stay empty;
no wildcard or cross-protocol permission is used. A source IP, hostname,
Observation Domain, Source ID or Syslog field is not cryptographic exporter
authentication.

## Test-only PKI lifecycle

After the PKI/security owner approves the lab:

1. Create a dedicated offline test root CA under the approved test process.
   Never use a production CA, key, certificate or truststore.
2. Issue one central server certificate with SANs matching the exact lab
   HTTPS hostname/IP and `serverAuth` EKU.
3. Issue three distinct collector client certificates with `clientAuth` EKU
   and identity values mapped to `lab-ipfix-01`, `lab-netflow-v9-01` and
   `lab-syslog-01`. Preserve unique serial numbers/fingerprints and an
   explicit deployment/protocol registry.
4. Trust only the test CA in the lab central client-auth trust configuration
   and collector server truststores. Production profile enforcement remains
   HTTPS and mandatory client authentication.
5. Define approved validity, owner, storage ACLs, rotation, expiry alerts,
   revocation and post-test disposal before issuance. Record only redacted
   certificate metadata (serial, SAN, EKU, issuer, validity and fingerprint)
   in evidence; never record private keys or passwords.
6. Prepare negative test cases for no client certificate, untrusted issuer,
   expired certificate, wrong server hostname, wrong collector identity and
   wrong deployment/protocol authorization. No negative certificate is
   generated in this batch.

The central service's production TLS profile must be retained. Do not rely on
the development/test profile that disables TLS. A lab-only overlay combining
mandatory mTLS and the owner-approved MariaDB target must be reviewed before
use; current H2 mTLS tests do not demonstrate that combined configuration.

## Test source identity and provenance

- Every virtual, generated, replayed, fixture or manually submitted event is
  marked `SIMULATION`; the subtype (virtual exporter, generator, replay,
  fixture, manual) is recorded separately in the test run evidence.
- Use `UNKNOWN` if source origin or authorization cannot be verified.
- REAL remains rejected by all three UDP collectors and central ingestion.
  Never promote test telemetry to REAL, even when collector-to-central mTLS
  succeeds.
- Register each source address and protocol-specific identifiers in the
  disposable lab deployment. IPFIX Observation Domain, NetFlow Source ID and
  Syslog hostname are useful for correlation, not physical-device proof.
- Use unique run IDs, event IDs and timestamps; do not reuse historical or
  production event identifiers or records.

Batch 15 automated provenance tests verified REAL rejection at the collectors
and central policy layer. The lab still requires owner approval for the test
deployment identity, protocol allowlists, test data retention and source
software.

## Desktop/OIDC identities

Use an approved nonproduction HTTPS issuer, a public desktop client using
Authorization Code with PKCE S256 (no embedded client secret), one authorized
read-only test user, and one authenticated user without event/alert read
permissions. Separate identity-provider records from collector certificate
identity. Never put tokens, passwords or key material in logs or source
control.
