# Batch 14 — Production Transport Security Hardening

## Outcome

Production collector-to-central transport now has fail-closed configuration:
the central service defaults to the `prod` profile and requires HTTPS with
mandatory client-certificate authentication; all three protocol collectors
share an HTTPS-only mTLS delivery client. REAL telemetry remains rejected.
No database schema, retained records, production credentials, certificates,
network settings, or live infrastructure were changed.

**Status:** implementation and focused regression tests added. All 28 focused
security tests passed through the cached JUnit Platform launcher after complete
central/collector source and test compilation. Maven full suites and packaging
are **NOT RUN** because Maven and Maven Wrapper are unavailable in the current
workspace. Live certificate deployment validation is **NOT RUN**.
Phase 4 Step 5 remains **PARTIAL**. Deployment remains **NOT QUALIFIED FOR
PILOT DEPLOYMENT**.

## Batch 11/14 source audit

| Area | Finding |
|---|---|
| IPFIX, NetFlow v9, Syslog listeners | All three currently ingest exporter traffic over UDP. The protocol listeners pass normalized batches to the shared `CentralIngestionClient`; they do not themselves establish exporter identity. |
| Collector-to-central client | `CentralIngestionClient` now requires an HTTPS URL, a current client certificate/private key, and a valid truststore. It enables HTTPS hostname verification and does not configure redirect following. HTTP—including loopback HTTP—is rejected. TLS handshake and response failures do not switch to HTTP. |
| Certificate trust and identity | JSSE validates the configured server trust chain and the central service validates client chains during TLS handshake. The client checks configured certificate validity; central routes also check certificate validity, bind certificate CN to the collector-ID header and protocol allowlist, and compare the deployment header to trusted server context. |
| Central service TLS | The `prod` profile enables HTTPS and `client-auth: need`; an `EnvironmentPostProcessor` rejects TLS-disabled/optional-client-auth settings and missing, invalid, or expired PKCS12 trust/key material before startup. No secondary HTTP connector is configured. |
| Production defaults | `application.yml` now selects `prod` by default. `dev` and `test` are explicit profiles with TLS disabled for isolated development/testing only. |
| Provenance | Existing UDP listeners still reject REAL; central provenance policy remains authoritative and rejects REAL. Collector mTLS only authenticates the collector-to-central connection and does not authenticate upstream UDP exporters. |

### Trust and authorization limitations

- Central authorization is currently based on a trusted TLS client chain,
  certificate CN, protocol-specific collector allowlist, and deployment
  identity. A CA-trusted certificate alone is not sufficient for the
  collector routes.
- The production config does not establish a CRL/OCSP revocation check.
  Removing a trust anchor or denying a collector through its allowlist requires
  an approved configuration change and service reload/restart; this is not an
  instant centralized revocation service.
- CN-based collector mapping remains the current contract. Unique SAN or
  certificate-fingerprint identity binding has not been implemented.
- No client-to-exporter authentication was added. REAL remains disabled.

## Changes made

- Enforced HTTPS and required mTLS material in the shared collector client,
  including server hostname validation and current certificate-chain checks.
- Made the central `prod` profile the default and required server TLS,
  `client-auth: need`, and loadable/current key and trust stores.
- Added distinct empty-by-default production allowlist properties for
  IPFIX, NetFlow v9, and Syslog so protocol permissions remain explicit and
  each route can be enabled by owner-approved configuration.
- Kept explicit `dev`/`test` profiles for non-production test/development.
- Updated the NetFlow v9 launcher and package smoke test to fail closed for
  HTTP endpoints.
- Added tests for TLS configuration validation, current/invalid stores,
  profile behavior, authenticated and untrusted client connections, expiry,
  hostname verification, redirect downgrade rejection, and protocol route
  identity/deployment checks.
- Updated collector/central operator documentation, configuration matrix,
  security evidence, roadmap, and risk register.

## Validation and evidence

The complete central and collector production/test source trees compiled with
JDK 21 using cached dependencies. Focused TLS and route authorization
regressions passed: 28 tests, 0 failures, 0 skipped, executed through the
cached JUnit Platform launcher. The Maven full regression suites and package
smoke tests were not run because `mvn` and `mvnw.cmd` are unavailable. No live
production certificate deployment was attempted.

See the [TLS configuration guide](./production-tls-configuration-guide.md),
[collector identity guide](./collector-certificate-identity-guide.md),
[central enforcement guide](./central-service-tls-enforcement-guide.md),
[certificate lifecycle guide](./certificate-lifecycle-and-rotation-guide.md),
[regression evidence](./phase4-batch14-security-regression-evidence.md), and
[deployment matrix](./phase4-batch14-deployment-configuration-matrix.md).

## Remaining blockers

1. Run collector and central test suites, then all protocol and package
   regressions using the project's supported Maven environment.
2. Verify actual TLS handshakes and invalid-certificate rejection for all
   protocol routes in an isolated approved deployment.
3. Decide and implement certificate revocation, unique identity binding, and
   trusted proxy behavior before operational rollout.
4. Validate certificate issuance, rotation, monitoring, recovery, and
   service-manager behavior with deployment owners.
5. Complete separate exporter-to-collector authentication and REAL evidence
   work; this batch does not address that trust boundary.
