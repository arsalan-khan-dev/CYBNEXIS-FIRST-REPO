# Phase 4 Step 4: Syslog Validation Report

**Status: PARTIAL.** Evidence below is synthetic, loopback-only, and does not
qualify a real device or production deployment.

## Environment and exact commands

- Java: OpenJDK 21.0.12.
- Collector tests bind a UDP socket and mock central HTTP server on
  `127.0.0.1`, use an isolated temporary spool directory, and use a test-only
  key. No retained spool or deployment data is used.
- Central controller tests use mocked request/certificate/service objects.
  They do not perform a TLS handshake or database operation.
- No real Syslog device, approved source address, or isolated device test
  network was supplied. No network device or database was changed.

Focused tests:

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f .\ipfix-collector\pom.xml "-Dtest=SyslogParserTest,SyslogUdpListenerTest" test
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f .\central-service\pom.xml "-Dtest=CollectorSyslogControllerTest" test
```

Results:

- Collector Syslog tests: **11 passed, 0 failures, 0 errors, 0 skipped**.
  This includes six RFC parser tests and five loopback listener tests.
- Central Syslog route tests: **3 passed, 0 failures, 0 errors, 0 skipped**.
- A mock 503 was deliberately observed during the outage/recovery test; the
  expected warning is not a test failure.

Full regression/package commands:

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f .\ipfix-collector\pom.xml -Psyslog package
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -B -f .\central-service\pom.xml package
```

Final results:

- Collector package (IPFIX + NetFlow v9 + Syslog): **53 tests passed, 0
  failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- Central package: **81 tests, 0 failures, 0 errors, 7 skipped; BUILD
  SUCCESS**. Skips are six Docker/Testcontainers cases and one opt-in MariaDB
  atomicity case.
- `-Psyslog` package output contains two executable JARs. Manifest inspection
  confirmed the default artifact `Start-Class` remains
  `com.cybnexis.collector.ipfix.IpfixCollectorApplication`; the
  `-syslog.jar` artifact starts
  `com.cybnexis.collector.syslog.SyslogCollectorApplication`.
- No central database, retained records, schema, accounts, grants, or
  passwords were modified.

## Acceptance matrix

| Criterion | Status | Evidence / limitation |
|---|---|---|
| Dedicated RFC 5424 parser and Syslog collector | PASS | Separate package and entry point; no IPFIX/NetFlow parser reuse. |
| PRI 0 and 191; rejection outside 0–191 | PASS | Parser unit tests. |
| VERSION, required fields and field limits | PASS | Strict version-1 parsing and malformed-field tests. |
| Timestamp shape, calendar validation, offset conversion | PASS | RFC timestamp tests; NILVALUE uses receive-time fallback and is marked in metadata. |
| NILVALUE header and structured-data fields | PASS | Parser test covers NILVALUE and empty MSG. |
| Structured data, multiple elements, escaped quote/backslash/`]` | PASS | Parser fixture validates decoded values and element order. |
| Invalid structured-data syntax and duplicate parameters | PASS | Malformed input tests reject the entire message. |
| UTF-8 valid/invalid input and oversized datagrams | PASS | UTF-8 message parses; invalid bytes, empty and oversized input reject. |
| No partial persistence for malformed input | PASS | Strict parser rejects before event creation; listener does not spool malformed messages. |
| Source allowlisting | PASS | Loopback listener test with nonmatching CIDR confirms rejection; CIDR is not cryptographic authentication. |
| Bounded queue and measurable saturation | PASS | Blocked mock delivery with queue capacity 1 records queue drops; no limits were enlarged. |
| Per-source rate limiting/flood throttling | PARTIAL | No token-bucket limiter is implemented; bounded shard queues reject bursts and increment drop counters. |
| Encrypted spool, central outage and restart recovery | PASS (synthetic) | Mock 503 leaves encrypted spool data; second listener replays and ACKs it. No power-loss test. |
| Duplicate/replay ACK handling | PASS (synthetic) | Repeated datagram has stable event ID; central mock's duplicate ACK is accepted. Identical legitimate repeats may deduplicate. |
| Provenance preservation | PASS (synthetic) | Listener serializes configured `SIMULATION`; default config provenance is `UNKNOWN`. Real-device provenance not tested. |
| Dedicated central Syslog route identity checks | PASS (unit) | Tests cover missing certificate (401), approved certificate/deployment identity, and wrong protocol event (403). |
| Full collector-to-central mTLS handshake | NOT RUN | Collector tests use loopback HTTP mock; no client certificate exchange was exercised. |
| Central persisted event and processing state | PARTIAL | Central H2 regression includes acceptance/persistence of an empty Syslog message; no Syslog collector → dedicated route → processing or MariaDB end-to-end run was performed. |
| Real exporter/device compatibility and restart | BLOCKED | No authorized Syslog source/device/network or vendor configuration supplied. |
| TCP, TLS ingress, RFC 3164 | NOT RUN / NOT IMPLEMENTED | Explicitly deferred; initial implementation is UDP RFC 5424 only. |
| Disk-full and filesystem/power-loss durability | NOT RUN | Only configured spool cap and synthetic service outage were exercised. |
| Monitoring deployment / alerts | NOT RUN | Optional health endpoint is loopback-only; no scrape/alert deployment was configured. |
| Real OIDC `EVENT_READ` readback | BLOCKED | Provider and approved reader identity remain owner-dependent. |

## Security and integration notes

- Central route: `/api/v1/collector/syslog/batches`.
- The existing security chain requires an authenticated x509 principal for
  `/api/v1/collector/**`; the controller additionally checks certificate
  validity, certificate CN against the configured collector allowlist, event
  protocol identity, and deployment identity.
- The collector sends normalized events through the existing central client;
  it does not connect directly to MariaDB.
- Source IP allowlisting is only a network filter.
- Health, when enabled, is bound to `127.0.0.1`.
- No migrations, database accounts, grants, passwords, or retained records
  were modified. No detections or automatic response rules were added.

## Remaining owner gates

Provide an authorized Syslog-capable device/software exporter, device vendor
and version, approved isolated network, source CIDR, and permission to emit
RFC 5424/UDP to a dedicated test address and port. Also approve retention and
message-size policy, deployment/collector identity, TLS stores, and whether
real input may be labeled `REAL`. Then run real exporter, end-to-end central
TLS/persistence, operational restart, outage, disk-capacity, and authenticated
readback validation. Keep Step 4 PARTIAL until applicable gates have evidence.
