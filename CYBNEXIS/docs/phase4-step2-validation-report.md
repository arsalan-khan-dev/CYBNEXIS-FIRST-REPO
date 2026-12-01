# Phase 4 Step 2 Validation Report

## Files added

- `ipfix-collector/pom.xml`
- `ipfix-collector/src/main/java/com/cybnexis/collector/ipfix/`
- `ipfix-collector/src/test/java/com/cybnexis/collector/ipfix/`
- `central-service/src/main/java/com/cybnexis/service/api/v1/event/TelemetryProvenance.java`
- `central-service/src/main/java/com/cybnexis/service/api/v1/event/TelemetryProvenancePolicy.java`
- `central-service/src/main/java/com/cybnexis/service/api/v1/collector/CollectorIpfixController.java`
- `central-service/src/main/resources/db/migration/V4__telemetry_provenance_collection.sql`
- `docs/phase4-step2-ipfix-collector.md`
- `docs/phase4-step2-validation-report.md`

## Files modified

- `central-service/src/main/java/com/cybnexis/service/api/v1/event/EventRequest.java`
- `central-service/src/main/java/com/cybnexis/service/event/EventIngestionService.java`
- `central-service/src/main/java/com/cybnexis/service/event/EventRepository.java`
- `central-service/src/main/java/com/cybnexis/service/event/CentralEvent.java`
- `central-service/src/main/java/com/cybnexis/service/auth/SecurityConfiguration.java`
- `central-service/src/main/resources/application-prod.yml`
- `central-service/src/test/java/com/cybnexis/service/persistence/H2DatabaseIntegrationTests.java`
- `central-service/src/test/java/com/cybnexis/service/api/v1/TelemetryProvenancePolicyTests.java`
- `src/com/cybnexis/integration/dto/CentralEventDto.java`
- `src/com/cybnexis/integration/CentralDomainAdapter.java`
- `docs/phase4-implementation-roadmap.md`
- `docs/local-development-setup.md`

## Test results

IPFIX collector:

- 6 tests passed;
- valid template/data fixture passed;
- invalid version/length passed;
- unknown template passed;
- variable-length template passed;
- IPv4 CIDR allowlist passed;
- disabled exporter passed.

Central service:

- 74 tests executed;
- 68 passed;
- 6 Testcontainers/MariaDB integration tests skipped because Docker/MySQL
  runtime validation was unavailable;
- V4 H2 migration passed;
- provenance policy tests passed.

Desktop:

- full regression suite passed;
- repository integration test remained intentionally skipped.

No skipped test is reported as passed.

## Build and packaging

- Collector Maven package passed.
- Collector JAR: `ipfix-collector/target/cybnexis-ipfix-collector-0.1.0-SNAPSHOT.jar`.
- Central Maven package passed.
- Central JAR: `central-service/target/cybnexis-central-service-0.1.0-SNAPSHOT.jar`.
- Desktop Java 17 compile passed.
- Desktop JAR was rebuilt after contract changes.

## Migration and rollback

V4 is additive and non-destructive:

- V4 adds nullable/legacy-safe collection columns;
- provenance has a safe default;
- existing rows are backfilled UNKNOWN or SIMULATION;
- no existing record is converted to REAL.

Rollback requires stopping the collector and restoring the previous central
application artifact. V4 columns may remain unused because the migration is
additive. Do not drop V4 in a live rollback while an application may read it.

## Performance

No real exporter or live UDP benchmark was available. No production
throughput, latency or HA claim is made.

The only measured result is JUnit fixture parsing and bounded unit test
execution. Live datagram receive, delivery throughput and spool recovery
remain pending real-network validation.

## Known limitations

- Options Templates are parsed safely but not normalized into flow records.
- Enterprise IEs are frame-bounded and safely skipped unless standard IEs
  are also present.
- mTLS endpoint requires embedded/reverse-proxy TLS certificate configuration.
- Spool replay is implemented for encrypted `.enc` batches, but live recovery
  has not been benchmarked or tested against a running central service.
- UDP source spoofing and packet loss cannot be eliminated.
- Sequence restart detection is heuristic: it reports out-of-order/restart,
  not confirmed packet loss.
- No live exporter test, MariaDB live migration, mTLS handshake or central
  end-to-end delivery was performed.
