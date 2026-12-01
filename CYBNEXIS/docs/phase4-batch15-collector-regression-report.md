# CYBNEXIS — Batch 15 Collector Regression Report

**Evidence date:** 2026-11-28  
**Environment:** Windows 10 x64, JDK 21.0.12, Maven 3.9.9, offline mode.

## Exact command and result

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml test
```

**Result:** BUILD SUCCESS. All 94 tests passed; 0 failures, 0 errors, 0
skipped. Maven compiled 31 production and 17 test Java sources with Java
release 21.

## Coverage

The suite includes the shared `CentralIngestionClient` HTTPS/mTLS, trust-chain,
hostname and redirect behavior; IPFIX, NetFlow v9 and Syslog parsers/listeners;
bounded queue and failure behavior; encrypted spool checksums, retries,
replay, deduplication and cross-process locking; and telemetry provenance
configuration.

The provenance tests confirm that all three UDP collector configurations
reject REAL even when exporter allowlists are present, while UNKNOWN defaults
and SIMULATION remain supported. These checks do not authenticate a real
exporter.

## Limits

Tests use local fixtures, simulated packets and test certificates. No real
exporter, production collector certificate, central service, live network, or
database was used. No package tests were repeated during packaging; the
independent package builds are recorded in the [packaging report](./phase4-batch15-packaging-and-launcher-verification-report.md).

**Disposition:** Automated collector regression PASS. Live exporter identity,
production mTLS, and pilot deployment remain unqualified. Phase 4 Step 5
remains PARTIAL; deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT.
