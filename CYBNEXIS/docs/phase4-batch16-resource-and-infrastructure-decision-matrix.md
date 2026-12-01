# CYBNEXIS — Batch 16 Resource and Infrastructure Decision Matrix

**Decision:** **BLOCKED — defer live qualification** until an owner-authorized
host satisfying the measured gates is available.

## Current host versus proposed gate

| Requirement | Proposed gate | Current observation | Decision |
|---|---:|---|---|
| Physical RAM | At least 16 GiB | 7.87 GiB installed | FAIL |
| Available memory after normal workload | At least 4 GiB | Snapshot readings 276–456 MiB; 383/426 MiB at 10:46 | FAIL |
| CPU | At least 4 logical processors | 4 logical, 2 physical cores | Count meets floor; actual full-stack capacity unmeasured |
| Dedicated free disk | At least 40 GiB on a selected lab volume | Maximum on one volume is D: 31.21 GiB | FAIL |
| Hypervisor / guest | Confirmed guest capability and approved isolation test | Windows CIM virtualization flags false; hypervisor present; VirtualBox installed but service stopped; no guest run | UNVERIFIED |
| Isolated source network | Approved, no bridge/default route/unauthorized egress | Host-only adapter 192.168.56.1/24 exists; no guest attached; firewall rules/effective isolation not verified | UNVERIFIED |
| Docker/Testcontainers | Approved backend, required image local or approved acquisition, adequate measured capacity | Linux Docker engine responds; server reports 4 CPUs / ~3.76 GiB; no MySQL/MariaDB image local | Available but not suitable for immediate full-stack run |
| Database | Owner-approved supported MariaDB, isolated DB, backup/restore | MariaDB 13.0.2 files only, no service/3306 listener; project compatibility not established | FAIL |
| Test identities | Approved test CA, unique identities, nonproduction OIDC | Not provisioned or approved | OPEN |
| Test sources | Approved software and versions | None approved/installed for this lab | OPEN |
| Owners and scope | Named approvals, test window, stop/cleanup rules | Not provided | OPEN |

These thresholds were proposed in Batch 10 as engineering gates for a
low-rate functional lab, not vendor guarantees. On a qualified host, the
60-minute run must preserve at least 1.5 GiB available memory, average CPU
below 80%, no sustained paging for 10 minutes, and at least 20 GiB free disk,
with no crashes, event loss, duplicates or unauthorized egress.

## Infrastructure options

| Option | Current evidence / availability | Security and operating prerequisites | Decision |
|---|---|---|---|
| 1. Existing Windows host | 7.87 GiB RAM; under 0.5 GiB available; maximum single-volume free space 31.21 GiB; VM guest unverified. Docker is already active but does not fix host headroom. | Would require a separately approved resource upgrade, verified hypervisor/guest capability, network isolation and a successful capacity run. | **REJECT for current lab run.** Do not start the stack here. |
| 2. Already authorized dedicated lab machine | No such host was identified during this read-only assessment. | Owner confirms capacity thresholds, supported OS/JDK/DB, dedicated isolated source/service zones, patching, access, backup and cleanup ownership. | Preferred if already available and authorized. Availability remains OPEN. |
| 3. Already approved, adequately resourced isolated VM host | No approved host/VM was identified. Current host's Docker VM is not a qualification host. | Platform owner verifies allocation/headroom, guest boot capability, no production route, network controls, image provenance and resource telemetry. | Conditional alternative; do not create or start a VM in this batch. |
| 4. Defer until suitable infrastructure exists | Immediately feasible; no system changes required. | Track owners and exact prerequisites in the [R17 plan](./phase4-batch9-r17-blocker-resolution-plan.md). | **SELECTED.** Phase 4 Step 5 remains PARTIAL. |

Cloud is not proposed unless the organization explicitly authorizes provider,
region, data residency, cost, identity, network and key-custody controls.

## Required owner decisions before reassessment

1. **Platform owner:** identify option 2 or 3; provide measured memory,
   CPU, dedicated storage, hypervisor/guest capability and supported OS/JDK.
2. **Network/security owners:** approve a disposable source network, source
   allowlist, no bridge/default route, egress denial, permitted ports and
   test stop conditions.
3. **Database/service owners:** approve a maintained MariaDB version,
   disposable empty database, central-only least-privilege access, migration,
   backup/restore and retention. The installed 13.0.2 binaries are not an
   approval.
4. **PKI/security owner:** approve a test-only offline CA, server certificate,
   three unique collector client identities, storage and expiry/revocation
   procedure. Do not reuse production PKI.
5. **Identity owner:** provide an approved nonproduction OIDC issuer/public
   client and read-only and no-read test identities.
6. **Product/data owners:** approve `SIMULATION` for every virtual/generated
   record, `UNKNOWN` for unverifiable sources, retention and proof that REAL
   remains rejected.
7. **Lab operator:** approve source-generator versions, scenario schedule,
   evidence handling, resource thresholds, recovery tests and cleanup scope.

Until these gates close, the lab is BLOCKED. No host upgrade, cloud service,
VM, container, database, service, network or firewall change is authorized by
this document.
