# CYBNEXIS Batch 22 — Real Telemetry Acceptance Test Matrix

**Real-world acceptance:** NONE completed. Software tests below are not
evidence of an authorized physical exporter.

| Acceptance criterion | Required evidence | Batch 22 result | Evidence / blocker |
|---|---|---|---|
| Real exporter connected | Identified, owner-authorized device and active exporter session | **BLOCKED** | No device/exporter identified; no collector listener running. |
| Exporter authenticated | Verified protocol peer credential bound to device, deployment and collector | **BLOCKED** | Current receivers are UDP; IP/CIDR allowlist is not authentication. |
| REAL provenance accepted | Central auditable policy decision referencing verified evidence | **BLOCKED** | Central continues to reject REAL. |
| Collector ingestion | Actual telemetry received from approved device | **BLOCKED** | No device traffic was sent or received. |
| Central ingestion | Authenticated collector mTLS delivery with event provenance preserved | **BLOCKED** | No real collector delivery; no active integration configuration. |
| Database persistence | Read back same real event from the approved central database | **BLOCKED** | H2 test only; no central real event/database readback. |
| Detection | Deterministic detection result tied to that real source event | **BLOCKED** | Fixture-event processing test passed, not real telemetry. |
| Alert creation | Persisted alert traceable to that real event | **BLOCKED** | Test fixture path passed; no real-source alert exists. |
| Desktop integration | Authenticated CENTRAL backend reads the central event, alert and incident | **BLOCKED** | Central URL/OIDC are not configured; no real records. |
| Recovery | Verified collector retry, backlog delivery and recovery without loss/duplication | **BLOCKED** | No real outage/recovery cycle. |

## Test evidence boundary

| Test group | Result | Classification |
|---|---:|---|
| Exporter registry | 4 passed, 0 failed | Existing CIDR cases plus 2 new numeric-IP/prefix validation cases; no authentication claim. |
| Desktop dashboard mode | 2 passed, 0 failed | New UI behavior tests; no central service was contacted. |
| Desktop backend mode | 9 passed, 0 failed | 8 existing simulated HTTP-server/auth cases plus 1 new invalid-config warning case; confirms no silent central fallback. |
| Central provenance policy | 7 passed, 0 failed | Existing unit tests; REAL remains rejected. |
| Collector controllers/checksum/deduplication | 26 passed, 0 failed | Existing isolated tests; no live collector or certificate revocation. |
| Central event-processing integration | 15 passed, 0 failed | Existing `test` profile using in-memory H2 and test-fixture events only. |
| Full desktop suite | Not run | Test compilation blocked by the unrelated `UserServiceTest.java:78` type error. |
| Full collector/central suites | Not run | Only targeted tests listed above were executed. |
| Opt-in MariaDB atomicity test | Not run | Requires explicit target/credentials; actual desktop DB and retained telemetry were not touched. |
| Live device, OIDC, mTLS, REAL, revocation, recovery | Not run | No approved device, PKI, isolated network or central deployment configuration. |

No generated packets, replayed fixtures or manually injected data were used as
evidence of REAL telemetry. The H2 event-processing test's fixtures are solely
software regression inputs.
