# CYBNEXIS — Batch 18 Architecture and Dependency Audit

## System boundaries

```text
Desktop (legacy DB)  <->  optional central HTTPS/JWT API
UDP exporters          ->  protocol collector -> HTTPS/mTLS central API
Collectors             -x- no direct database access
Central service        ->  central MariaDB/MySQL-compatible database
OIDC issuer            ->  desktop token acquisition and central JWT validation
```

## Desktop application

**Status:** IMPLEMENTED.

- `build.xml` packages Java 17 Swing sources.
- `MainFrame` owns navigation and backend state.
- `BackendModeRouter` chooses LEGACY or CENTRAL.
- Legacy repositories use a separate JDBC pool and local/domain services.
- Central integration uses dedicated DTO, adapter, HTTP client and OIDC packages.

The split is visible and avoids direct central database access in the desktop.
It does add substantial adapter and dual-mode complexity. `MainFrame` and
panels often branch by mode, but the central and legacy domain objects are
translated rather than mixed in repository calls.

Architectural concerns:

- [MainFrame.java](../src/com/cybnexis/ui/MainFrame.java) owns authentication,
  routing, shutdown and panel refresh coordination, giving it broad responsibility.
- Central DTO classes duplicate legacy models and require manual adapter maintenance.
- Legacy database initialization is independent of the central Flyway migrations.
- The desktop has no central API offline cache; central availability is a runtime
  prerequisite for CENTRAL mode.

## Central service

**Status:** IMPLEMENTED.

The Spring module separates controllers, services, repositories, auth,
organization context, event processing, persistence and configuration. REST
routes are clear. The central organization context derives deployment identity
from server configuration rather than request organization fields.

Key architectural concerns:

- Alert and incident schemas are not deployment-scoped.
- Alert and incident repositories perform global ID/page queries.
- Alert-to-event data is joined through detections; this allows richer source
  context but has no deployment predicate in repository reads.
- H2/Mysql/Flyway/MySQL Testcontainers dependencies coexist; runtime target
  database compatibility is not source-verifiable.

## Collector module

**Status:** IMPLEMENTED.

The module uses one Maven package with protocol profiles and shared collector
transport/spool/checksum code. Entry classes isolate IPFIX, NetFlow v9 and
Syslog listener startup. Shared code is appropriate for common encrypted spool
and central delivery behavior, while protocol listeners retain parser/template
differences.

Concerns:

- Protocol-specific data classes are not fully isolated: NetFlow/Syslog reuse
  `IpfixCollectorConfig` and `IpfixMetrics` delivery/spool types.
- `CentralIngestionClient` receives a protocol path and shared config rather
  than a protocol-specific delivery interface.
- `EncryptedSpool` lives in the IPFIX package even though all collectors use it.
- Three independent launch profiles/package classifiers exist, but one shared
  Maven module means an artifact/profile defect can affect cross-protocol builds.

## API boundaries

The central exposes dedicated collector routes and general event/alert/
incident/audit/identity routes. Collectors must not access the database. The
desktop uses central read/write APIs in CENTRAL mode. Legacy mode uses direct
JDBC and desktop services.

This boundary is mostly consistent. Remaining issues:

- Alert and incident central APIs lack deployment scoping at repository level.
- Collector routes depend on servlet certificate attributes and duplicated CN
  logic across three controllers.
- Event ingestion has a general event API and separate collector routes.
- Health endpoints are public and return limited readiness information.

## Dependency and module separation

- Central POM is a standalone Spring Boot package.
- Collector POM is a standalone package with three executable profiles.
- Desktop build.xml compiles legacy and central integration sources together.
- There is no Gradle/Maven parent coordinating the desktop and server modules.
- Central and legacy DTO/model duplication is intentional for migration, but
  schema/protocol semantics must be kept synchronized manually.

Dependency metadata also includes H2 runtime/test dependencies in the central
module and MySQL/Flyway integration dependencies. That supports test profiles
but introduces ambiguity about the supported production DB unless deployment
documentation names an exact server.
