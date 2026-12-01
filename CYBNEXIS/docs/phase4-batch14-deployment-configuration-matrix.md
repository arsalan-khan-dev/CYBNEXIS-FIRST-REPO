# Batch 14 Deployment Configuration Matrix

| Component/profile | TLS behavior | Required identity/configuration | Allowed use | Evidence |
|---|---|---|---|---|
| Central default / `prod` | HTTPS enabled; client auth required | PKCS12 server key store/private key, client trust store, passwords, deployment identity, database settings | Intended production profile; deployment still unqualified | Configuration validated by focused tests; no live deployment validation |
| Central explicit `dev` | TLS disabled | Isolated H2/local configuration | Local development only | Profile source; focused profile compatibility test passed |
| Central explicit `test` | TLS disabled unless using dedicated mTLS integration profile | Isolated H2 test configuration | Automated tests only | Profile source; focused profile compatibility test passed |
| Central `mtls-test` | HTTPS and `client-auth: need` | Test-only stores/environment properties | Isolated test environment only | Config source; live server test not run |
| IPFIX collector | HTTPS-only shared delivery client; client identity required | `CYBNEXIS_CENTRAL_BASE_URL` plus shared client key/trust store settings | All configured collector environments; no HTTP loopback exception | Focused client tests passed; package test not run |
| NetFlow v9 collector | Same shared HTTPS/mTLS client; launcher validates required TLS environment and HTTPS URL | Shared client key/trust store settings and NetFlow configuration | All configured collector environments | Focused shared-client tests passed; launcher/package tests not run |
| Syslog collector | Same shared HTTPS/mTLS client | Shared client key/trust store settings | All configured collector environments | Focused shared-client tests passed; package test not run |

`dev`, `test`, and `mtls-test` are explicit profile selections and must not be
used to qualify production. Collector-to-central mTLS does not establish
exporter identity. REAL remains rejected. Phase 4 Step 5 remains **PARTIAL**;
deployment remains **NOT QUALIFIED FOR PILOT DEPLOYMENT**.
