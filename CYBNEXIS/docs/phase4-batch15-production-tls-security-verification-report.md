# CYBNEXIS — Batch 15 Production TLS Security Verification Report

**Evidence date:** 2026-11-28  
**Result:** Automated security regression PASS; live mTLS qualification NOT RUN.

## Automated evidence

The exact full-suite commands were:

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\central-service\pom.xml "-Dtest=!CentralServiceDatabaseIntegrationTests" test
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml test
```

The complete executed central suite passed 118 tests (117 passed, one
opt-in MariaDB test skipped; zero failures/errors) with the six
MySQL/Testcontainers tests excluded to avoid pulling an unavailable image.
The complete collector suite passed all 94 tests. Relevant covered paths
include:

- Central production startup rejects disabled TLS, non-mandatory client
  authentication, and missing/invalid TLS stores.
- Collector delivery requires HTTPS, client key/trust configuration, valid
  certificate material and hostname verification; no HTTP fallback or
  downgrade redirect is accepted.
- Central routes test certificate identity, deployment identity and
  protocol-specific authorization.
- Existing development/test profile behavior remains tested.
- Packaged NetFlow v9 rejects loopback HTTP and does not fall back to plaintext.

These are automated unit/integration tests using local test certificates and
fixtures. They are not a live production TLS handshake or certificate rollout.
See the [Batch 14 security regression evidence](./phase4-batch14-security-regression-evidence.md)
and the [Batch 15 central](./phase4-batch15-central-service-regression-report.md)
and [collector](./phase4-batch15-collector-regression-report.md) reports.

## Authentication and provenance boundary

Collector-to-central mTLS identifies/authenticates the collector transport
endpoint under the configured trust and central authorization policy. It does
not authenticate the upstream IPFIX, NetFlow v9, or Syslog UDP exporter and
does not prove a physical device. No exporter-authentication mechanism was
implemented in Batch 15.

The UDP collectors and central ingestion continue to reject REAL. UNKNOWN and
SIMULATION behavior remains covered by automated policy/configuration tests.
No retained telemetry, database schema, certificate, or production secret was
changed.

## Unvalidated requirements

- Live valid, missing, expired and untrusted certificate handshakes against an
  approved central deployment.
- Certificate rotation, revocation behavior, deployment-specific PKI
  operations, and cross-protocol live routing.
- MySQL Testcontainers behavior (six tests), MariaDB event atomicity (one
  opt-in test), and desktop database integration.
- Exporter-to-collector cryptographic identity and physical exporter
  qualification.

**Disposition:** Automated production TLS controls remain enforced in the
tested code paths, but live certificate deployment is not demonstrated.
Phase 4 Step 5 remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT
DEPLOYMENT.
