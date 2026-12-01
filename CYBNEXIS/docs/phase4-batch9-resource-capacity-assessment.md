# CYBNEXIS Batch 9 — Resource and Capacity Assessment

**Measured values** below are a one-time host snapshot from 2026-11-27.
**Planning estimates** are conservative sizing gates, not benchmarks,
vendor requirements, or measured CYBNEXIS performance. Validate against an
approved disposable environment before any test.

## Observed host capacity

| Resource | Measured snapshot | Assessment |
|---|---:|---|
| CPU | Intel Core i5-7300U, 2 cores / 4 logical processors | Below the proposed minimum for concurrent central, DB, identity, collector and guest services. |
| RAM | 8,055 MiB installed; approximately 0.4 GiB free at inspection | Insufficient headroom to assume the full stack can be run reliably. Current usage may vary. |
| Batch 10 fresh RAM snapshot | 8,248,832 KiB total; 562,588 KiB free by Windows CIM (~0.54 GiB); VirtualBox reported 8,055 MiB total and 580 MiB available | Second read-only snapshot, not additive capacity. Small source/tool measurement differences do not alter the insufficient-headroom conclusion. |
| C: free | 24.7 GiB | Not a suitable allocation without approval and additional headroom. |
| D: free | 31.2 GiB | Largest observed free space; still below the proposed minimum for a reproducible full lab. |
| E: free | 13.8 GiB | Insufficient alone for guest + database + logs/evidence. |
| Hypervisor | VirtualBox 7.2.16; no registered VM; hardware virtualization diagnostics conflict | Actual guest boot/isolation remains unverified. |
| Database/identity | MariaDB binary installed but stopped/unapproved; no OIDC provider. | Resource consumption cannot be measured from current installation. |
| Docker | CLI available; Linux engine unreachable. | Not a current deployment option and not required for the recommended design. |

## Planning estimates for the recommended one-guest design

These are **estimates for a bounded low-volume qualification lab**, excluding
long-term retention, high-rate load tests and production-like availability:

| Resource | Estimated minimum gate | Recommended planning target | Notes |
|---|---:|---:|---|
| Host RAM | 16 GiB total, with at least 4 GiB available before starting lab | 32 GiB total, with at least 8 GiB available before starting lab | Minimum assumes one small Linux guest and host processes started sequentially. Keycloak, MariaDB caches, desktop, IDE and OS compete for memory. Must measure working set and paging during a pilot run. |
| CPU | 4 logical processors | 8 logical processors | Two cores on the observed host may serialize exporter, TLS, DB migrations and event processing. This is a usability gate, not a throughput guarantee. |
| Free disk | 40 GiB for disposable VM, software, DB/spool and short-lived evidence | 80 GiB or more | Assumes one guest image and bounded short scenarios. Keep spool/test-data limits unchanged; do not intentionally fill disk. Provision additional storage only through owner approval. |
| Virtual machines | One Linux source VM | One source VM; optionally separate Central/DB/IdP VMs only on a larger host | Central, DB, Keycloak and desktop are host processes in primary design. Separate VMs improve isolation but increase resource demand. |
| Containers | Zero required | Zero required | Docker is not operational and is not part of recommended topology. |
| Ports | UDP 4739, 2055, 5514 from guest to host-only collectors; loopback TCP 18443 central, 3306 DB, 18444 planned OIDC | Same, with ephemeral loopback OAuth callback | Confirm exact effective config and binds before tests; listed ports are not currently listening. |
| Setup complexity | Moderate; one VM, host-only networking, test PKI, DB and OIDC configuration | Moderate to high when PKI, identity claims and all three services are included | Planning estimate, not measured labor. Allow owner/security review time and stop at any unapproved gate. |

## Expected limitations

- Not suitable for throughput benchmarking, sustained high-rate telemetry,
  production-scale sizing, HA, disaster recovery certification, or long
  unattended tests.
- Laptop sleep, thermal throttling, OS updates, background applications and
  shared user activity can invalidate timing and reliability observations.
- Host-local Central/MariaDB/OIDC placement provides logical reachability
  boundaries, not independent host compromise boundaries.
- Memory and disk availability are time-varying. Record free/committed memory,
  paging, CPU, DB and guest disk/spool usage before and during each bounded
  scenario. Stop if the approved headroom threshold is crossed.
- Do not infer queue, spool, retry, retention or performance limits from
  these estimates. Existing configured values must remain unchanged unless a
  separately approved change explicitly requires them.

## Batch 10 feasibility classification

**CURRENTLY UNSAFE** for the full lab on this host. The refreshed free-memory
snapshot remained below 0.6 GiB. This is not a judgment that Windows or
CYBNEXIS is inherently unsafe; it means the observed host does not meet the
minimum planning thresholds for the requested concurrent workload.

Reassessment outcomes and proposed measurable criteria:

| Outcome | Proposed criteria |
|---|---|
| CURRENTLY UNSAFE | Any missing owner approval, unverified isolation/guest ability, less than 16 GiB RAM, fewer than 4 logical processors, less than 40 GiB dedicated free disk, or less than 4 GiB free memory after the normal development workload. |
| CONDITIONALLY FEASIBLE | Meets those preflight hardware/headroom conditions; guest starts under approved conditions; host-only/isolated egress policy is demonstrated; full-stack runtime thresholds are not yet measured. |
| FEASIBLE WITH MEASURED EVIDENCE | A 60-minute low-rate full-stack run is recorded; minimum available host memory stays >=1.5 GiB; aggregate CPU 5-minute average stays <80%; no sustained paging for 10 minutes; at least 20 GiB disk remains free; service/guest remain stable; protocol workflows complete with no unexplained loss/duplicates or unauthorized egress. This is only low-rate functional feasibility, not performance or pilot qualification. |

These are **proposed engineering gates**, not measured product requirements or
vendor specifications. A future workload must be explicitly bounded; do not
silently change existing spool, queue, retry or storage settings to pass.

## Recommendation

The measured host fails the proposed capacity gate (8 GiB RAM, 2 cores and
31.2 GiB maximum observed free disk) and its virtualization status is
unresolved. Prefer an owner-provided authorized VM/host meeting the gates, or
a separate dedicated lab machine. Reassess the current machine only after
hardware upgradeability is verified, an approved resource plan, fresh
measurements, successful guest/isolation checks and owner sign-off. Do not
install, allocate or start anything as part of this assessment.
