# Phase 4 Step 5 Environment Readiness

**Status: PARTIAL / BLOCKED for real-device and live central qualification.**

## Environment inspected

| Item | Finding |
|---|---|
| Workspace/OS | Windows; project at `E:\CYBNEXIS\CYBNEXIS` |
| Java/Maven | JDK 21.0.12; Maven 3.9.9 at `C:\tools\apache-maven-3.9.9\bin\mvn.cmd` |
| Isolated test facility | Loopback UDP sockets and temporary filesystem spool directories available; local mock HTTP central used for collector tests |
| IPFIX/NetFlow v9/Syslog exporter | No owner-authorized physical or virtual exporter identified in the available evidence |
| Authorized test network/device access | Not provided or confirmed |
| Live central mTLS endpoint | Not exercised in this task |
| MariaDB end-to-end target | Not exercised in this task; retained records, including the known orphan, were not modified |
| OIDC read-only identity | Provider/client/approved reader settings unavailable; authenticated event readback NOT RUN |
| Monitoring deployment | None validated; optional health endpoints are local-only |

## Batch 6 lifecycle validation environment (2026-11-27)

The central full suite ran against H2: 109 discovered, 102 passed, and 7
skipped (6 Docker/Testcontainers and 1 opt-in MariaDB atomicity test). The
default and Syslog collector packages each passed 82/82. The complete desktop
source and test trees compiled using Java 17 source/target settings on JDK
21.0.12; 15 TestSuite groups passed and the optional repository DB test was
skipped. A controlled H2 failure-injection test repeated alert-write rollback
and retry three times. No MariaDB alert-lock concurrency, live route-to-
database run, OIDC reader, mTLS deployment, or real exporter was available.
See the [Batch 6 report](./phase4-batch6-lifecycle-validation-report.md).

## Batch 4 validation environment (2026-11-27)

Central-service focused and complete tests ran against the configured H2 test
database; no migration was added and no MariaDB or retained database data was
used. The central focused class passed 10/10; the package passed 95 tests with
7 skips (6 Docker/Testcontainers and 1 opt-in MariaDB). The default and
Syslog-profile collector packages each passed 82/82. Desktop sources/tests
compiled with JDK 21.0.12 using the existing source/target 17 settings, and
the complete custom TestSuite passed. Its repository database test was
skipped because `CYBNEXIS_RUN_DB_TESTS` was unset. JDK 17 itself was not
installed; an Ant executable was unavailable, so compilation and test
execution used direct `javac`/`java` commands matching the `build.xml` release
settings.

These local tests used synthetic events and H2 only. There was no live OIDC
readback, mTLS endpoint, MariaDB end-to-end run, authorized exporter, or
production monitoring. A transient HTTP 401 mapping assertion occurred in one
desktop full-suite run and did not recur in two subsequent full runs; its
cause remains unverified. Earlier central asynchronous timing failures remain
unresolved despite passing current tests.

Earlier Phase 4 environment discovery also found no available authorized
exporter appliance/test environment. The Step 5 tests therefore used only
synthetic protocol datagrams and loopback mock HTTP. This is not real-exporter
compatibility.

## Safe test setup already used

The collector suite used temporary spool directories and loopback-only UDP
listeners. The new NetFlow v9 recovery test queued an AES-GCM encrypted batch,
observed a loopback mock central return HTTP 503, changed the mock to return
HTTP 200, then verified batch/checksum acknowledgement and spool drainage.
The oversized datagram test sent one 21-byte loopback datagram to a listener
configured for a 20-byte maximum. No uncontrolled load, external host, or
production network was targeted.

The central route regression used a mocked certificate and mocked ingestion
service. It did not establish TLS, persist a database row, or perform OIDC
readback.

## Missing owner prerequisites

Before real-exporter work, the owner must provide:

1. A named, authorized router/firewall/appliance or software exporter in an
   isolated test network, with vendor/model and firmware/software version.
2. Explicit written authorization to configure its destination, port,
   templates, refresh interval, Observation Domain/Source ID, sequence and
   representative traffic.
3. Approved collector bind address/UDP port, exporter source allowlist, and
   central deployment identity.
4. An isolated central HTTPS endpoint, registered client certificate,
   matching collector/deployment IDs, and a test database target that excludes
   retained/orphan data.
5. Approved rate/burst/per-source queue limits and maximum tracked-source
   state; do not substitute invented production thresholds.
6. Monitoring owner thresholds for queue, spool backlog/age, retry failure,
   central delivery recency, and readiness/liveness interpretation.
7. An owner-approved OIDC reader identity/provider setup for event readback.

## Owner-ready test plan once prerequisites are supplied

1. Record the device identity, software version, supported NetFlow v9/IPFIX
   export options, field templates, source/domain IDs, refresh timers, and
   restart behavior before changing configuration.
2. Configure only the isolated test exporter to send to the approved collector
   address and port; retain the collector source CIDR allowlist and mTLS
   settings.
3. Capture sanitized header/template diagnostics only. Verify template refresh,
   domain/source-ID isolation, sequence progression/gaps, record fields,
   timestamps, restart reset and template-ID reuse.
4. Send bounded valid, malformed, unknown-template, duplicate, delayed, and
   replayed cases. Verify one normalized event per dedup identity and no
   partial event on malformed input.
5. Pause only the test central service or route, send a bounded event count,
   verify spool cap/backlog and retry counters, restore service, and verify
   checksum ACK, deduplication, processing status, and bounded recovery.
6. Verify real collector certificate authentication, least-privilege
   ingestion-only authorization, no direct collector database connection, and
   provenance in persisted records; do not inspect or modify unrelated rows.
7. Perform OIDC readback with the approved read-only identity and record its
   authorization outcome without logging tokens.

Until then, real exporter compatibility and live three-protocol
collector-to-central-to-MariaDB validation remain BLOCKED. Step 5 remains
PARTIAL.

## Source-audit readiness gates (2026-11-24)

The source audit required no external environment and made no code or test
changes. It confirms the current tests do not establish:

- cross-protocol central persistence or verify event detail fields through the
  central read model;
- server-enforced protocol namespace for supplied deduplication keys;
- server-side recomputation of the batch checksum from submitted events;
- exact disk-cap enforcement for encrypted spool records or consistent
  retry-attempt counters;
- fair per-source admission, central delivery readiness, or externally
  deployed monitoring.

Remediation batch 1 has now verified NetFlow v9 header Count reconciliation
and explicit spool admission failure categories with synthetic loopback tests.
The complete collector suite passes 70/70; central-service package validation
passes 75 tests with 7 environment/opt-in skips. Standalone central test-only
reruns included two intermittent async processing assertion errors; see the
[final validation report](./phase4-step5-final-validation-report.md). These
tests do not establish device compatibility, live mTLS/MariaDB persistence,
OIDC readback, or deployed monitoring.

Before any fairness limiter is implemented, the owner must set per-source
rate/burst, queue quota, tracked-source cap, idle expiry, overflow policy, and
whether throttled records are rejected, delayed, or dropped. These values are
not inferred from the passing synthetic tests. The roadmap and ordered source
remediation plan are documented in
[the unified architecture report](./phase4-step5-unified-telemetry-architecture.md).

## Batch 3 environment update (2026-11-26)

The complete collector module passed 82/82. IPFIX passed 46/46, NetFlow v9
16/16, and Syslog 12/12 in scoped runs. Default and Syslog-profile collector
packages passed 82/82. The central suite and package passed 93 executed tests
with 7 skipped; skipped coverage remained six Docker-dependent database tests
and one opt-in MariaDB atomicity test.

Three repeated `EventProcessingIntegrationTests` runs passed 8/8 (zero
failures/errors/skips) with exit 0. Earlier intermittent async failures
remain documented; Batch 3 does not claim that the issue is root-caused or
production-stable.

The spool tests used temporary local directories and synthetic AES-GCM-
equivalent record lengths. No disk-full host fault, cross-process spool writer,
live mTLS, real exporter, MariaDB E2E, or production monitoring deployment was
tested. Owner authorization remains required for real-device and live
integration gates.

## Batch 2 environment update (2026-11-25)

This update supersedes the earlier source-audit readiness bullets above where
they describe server-side protocol namespaces, exact NetFlow event identity,
or server-side checksum verification as still missing.

Maven 3.9.9/JDK 21.0.12 remained available. Full collector and central test
runs and all requested package builds completed successfully. Central totals
were 100 tests reported, 93 passed, and 7 skipped: six Docker-dependent
database tests were skipped because a usable Docker environment was
unavailable, and one MariaDB atomicity test was skipped because its opt-in
property was unset. No live database, mTLS endpoint, exporter, or external
network target was used.

Batch 2 unit/regression evidence now covers central protocol-scoped
deduplication, exact NetFlow v9 route identity, and central checksum
recomputation. Central and collector checksum implementations passed their
synthetic tests; their actual inter-process behavior over live HTTPS/mTLS
remains unverified. Older collector binaries using the prior raw-event
checksum must not be mixed with updated central routes; upgrade coordination
is a rollout prerequisite. The encrypted spool only upgrades verified legacy
single-event checksums.

The asynchronous central processing timeout noted in the earlier environment
record did not recur in the two latest complete central test/package
invocations. This does not establish resolution or stable timing; prior
invocations were intermittent and no root-cause work was included in Batch 2.
Source fairness limits and operational thresholds remain owner decisions;
the environment provides no basis for inventing production settings.

See the [Batch 2 final validation report](./phase4-step5-final-validation-report.md)
for exact commands, exits, and test counts. Step 5 remains PARTIAL.

## Batch 8 real-infrastructure gate (2026-11-27)

**Result: BLOCKED before live integration.** The available workstation was
Windows 10 Pro 22H2, build 19045, x64, with JDK 21.0.12. Desktop Java 17
source/target compilation and all 15 custom TestSuite groups passed from
isolated temporary output between 16:46:03.223 and 16:46:49.232 +05:00.
The optional repository DB test was skipped because
`CYBNEXIS_RUN_DB_TESTS` was unset.

No authorized exporter/device, isolated test network, dedicated
collector/central host, approved MariaDB endpoint/version, test CA/certificate,
collector identity, OIDC provider/reader, or restart/outage approval was
identified. Configuration-variable presence was checked without exposing
values. No network discovery or external connection was attempted. No local
MariaDB/MySQL listener on 3306 or central listener on 8080, 8181, or 8443
was found. Docker CLI existed, but daemon/context readiness was not
established. The Maven executable could not start a JVM because the host
reported insufficient paging-file memory.

No real protocol, mTLS, database, OIDC, recovery, or desktop live-readback
scenario was run. Batch 7 loopback and local-NTFS evidence remains synthetic.
See the [Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md).
Step 5 remains PARTIAL and deployment remains NOT QUALIFIED FOR PILOT.
