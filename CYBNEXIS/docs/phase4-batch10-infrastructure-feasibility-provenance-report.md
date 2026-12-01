# CYBNEXIS Batch 10 — Infrastructure Feasibility and Provenance Decision

**Assessment date:** 2026-11-27  
**Scope:** Read-only reassessment of the Batch 9 host, virtualization indicators,
database approval prerequisites, OIDC/mTLS dependencies, and telemetry
provenance enforcement. No software was installed; no VM or service was
started; no database was accessed; no system, firmware, network or firewall
setting, application source, schema, credential or authentication setting
was changed; no test data was ingested.

## Executive decision

### Host capacity

**Outcome: CURRENTLY UNSAFE** for running the complete proposed lab on this
Windows host. The Batch 9 measured baseline was 8,055 MiB RAM, 2 CPU cores /
4 logical processors, and approximately 0.4 GiB free memory. A fresh
read-only snapshot during Batch 10 measured 8,248,832 KiB total memory and
562,588 KiB free (about 0.54 GiB); VirtualBox independently reported 8,055
MiB installed and 580 MiB available. The small snapshot difference does not
change the decision. Disk figures remain the Batch 9 snapshot: maximum
observed free volume space was 31.2 GiB.

Running a Linux guest, CYBNEXIS collectors and central service, MariaDB,
desktop, test PKI and OIDC provider together would leave inadequate observed
memory and disk headroom. The machine is not demonstrated capable of safely
running even a partial concurrent lab workload. Installed RAM is not the same
as available capacity.

### Virtualization

**Outcome: UNVERIFIED for starting/running a guest.** The sources report
different layers/capabilities:

| Capability | Evidence | Conclusion |
|---|---|---|
| CPU hardware virtualization support | `VBoxManage list hostinfo` at the installed executable path reports “Processor supports HW virtualization: yes”; CPU identified as Intel Core i5-7300U. | Hardware virtualization capability is reported by VirtualBox; this is not proof that a guest can start. |
| Firmware virtualization state visible to Windows | `Win32_Processor.VirtualizationFirmwareEnabled=False`; `VMMonitorModeExtensions=False`; `SecondLevelAddressTranslationExtensions=False`. | Windows CIM does not report firmware-enabled virtualization or SLAT. The cause was not established. |
| VirtualBox capability view | VirtualBox reports hardware virtualization and nested paging support; it reports unrestricted guest and nested hardware virtualization as unavailable. | VirtualBox's host capability probe is positive for some features and negative for others. Do not infer firmware setup or compatibility with the current Windows hypervisor. |
| Windows hypervisor presence | `Win32_ComputerSystem.HypervisorPresent=True`. | A hypervisor is active/visible to Windows. This property does not identify it as the Hyper-V optional feature or prove nested virtualization is exposed. |
| Hyper-V/WSL optional feature installation state | Read-only `Get-WindowsOptionalFeature` queries for Hyper-V, VirtualMachinePlatform and WSL returned “requires elevation.” | Installation/enabled state remains UNVERIFIED; no elevated query or setting change was made. |
| Host-only networking | VirtualBox host-only adapter is Up at `192.168.56.1`, no default gateway observed. | Adapter exists on the host. No guest was attached and no guest-to-host or egress-isolation path was tested. |
| Actual guest execution | No VM registered or started. | UNVERIFIED. A successful approved guest boot and isolation test is the evidence required. |

These are not necessarily contradictory measurements of one property.
VirtualBox reports hardware features exposed to its host process; Windows CIM
reports virtualization extensions as visible through its OS/hypervisor
context; `HypervisorPresent` reports a hypervisor but not which optional
Windows role owns it. A running hypervisor may mask or mediate feature
visibility, but the available evidence cannot establish that as the cause.
No firmware or Windows configuration was changed to investigate further.

The current host-only adapter is a networking prerequisite, not evidence of
guest virtualization or isolation. The installed VirtualBox version and
host-only adapter do not prove that the configured Windows hypervisor mode
can run a guest.

### Recommended practical path

Prefer an **already owner-authorized isolated test VM or dedicated lab
machine** with sufficient measured capacity, with source/exporter separated
from the service/database trust zone. If no such resource exists, delay
deployment until a suitable host is supplied or upgraded and passes the
resource and guest-isolation gates. Do not use the current Windows developer
host for the full lab on present evidence. Do not choose cloud without
security, data residency, cost and network approval.

### Provenance policy decision

Use the existing three-valued field:

- `REAL`: verified physical, authorized operational-source telemetry only.
- `SIMULATION`: virtual appliances, controlled test traffic, packet
  generators, synthetic fixtures, PCAP replay and manually injected test
  events. A physical appliance operated in a test scenario is also
  `SIMULATION` for that scenario.
- `UNKNOWN`: source class or authorization cannot be established.

Do **not** add a fourth top-level `VIRTUAL` provenance value now. Record a
specific non-production subtype (e.g. `virtual-appliance`, `generator`,
`pcap-replay`, `fixture`, `manual`) separately, under trusted lab identity
and deployment controls. `SIMULATION` distinguishes test/non-production
origin from `REAL`; the subtype helps investigation without implying
production authenticity.

The existing schema can store these three top-level values without migration.
The existing ingestion behavior cannot enforce the recommended policy by
itself: IPFIX and NetFlow v9 collectors hardcode `REAL`; the central policy
only checks that `REAL` payload collector ID matches the authenticated
collector identity; Syslog permits configurable values; and the central
service does not map each identity/deployment to an allowed provenance
policy. An approved follow-on source/configuration change is needed before
virtual IPFIX/NetFlow v9 ingestion. No source or schema change is made here.

## Alternative lab architectures

| Option | Cost | Resource requirements | Isolation/security | Reproducibility | Protocol coverage / decision |
|---|---|---|---|---|---|
| A. Current Windows host only, lightweight local exporters | No new hardware; nProbe may require per-server license and Npcap. | Exporters add less overhead than a guest, but CYBNEXIS central, DB, OIDC and desktop still compete for memory; current free memory is under 0.6 GiB. | Process separation only; a local packet generator does not create an isolated security zone. Strictly loopback/host-only binding and approved firewall controls would still be needed. | Easy to snapshot software/config but Windows-native exporter choices differ; packet fixtures are not real exporters. | Can test limited parser/UDP behavior; **not safe for full current host workload**. Not recommended. |
| B. External low-resource Linux machine or owner-authorized test VM | Low incremental cost if already provisioned; otherwise depends on owner capacity. No paid service assumed. | Must meet the same measured resource gate for the services it hosts. A source-only VM does not solve the Windows host's central/DB/OIDC capacity problem. | Good only with an owner-approved isolated network, no route to production/public networks, and separate service/data boundaries. | Guest images/configuration can be pinned and snapshotted. | Strong softflowd/YAF/rsyslog coverage. **Preferred when an existing authorized environment has enough capacity for the whole required stack or is paired with an approved service host.** |
| C. Separate physical lab machine | Hardware acquisition/support cost; no recurring cloud cost assumed. | Select hardware to meet the thresholds below, with disk for disposable DB/VM/spools and a separate source VM/device. | Strong host boundary; dedicated isolated VLAN/internal switch and tightly scoped access are possible. Security still depends on approved network controls and patching. | Reproducible through documented OS/images/config backups; hardware replacement/support effort is higher. | Best long-lived qualification option and supports a separate virtual source plus future physical device. **Safest durable option if an authorized existing host is unavailable and owner approves procurement.** |
| D. Cloud VM | Metered compute/storage/network and potential egress; no cost estimate without provider/region/runtime. | VM sizing can meet target, but concurrent roles/VMs and workload must be measured. | Requires security review, identity/network policy, data residency, inbound/outbound restrictions, key custody and provider risk approval. Public exposure must be prevented. | High image/config repeatability; provider dependencies and ephemeral networking add operational complexity. | Protocol software tests are possible, but UDP reachability, mTLS/OIDC endpoints and data-governance approvals are prerequisites. **Not approved or recommended absent explicit owner authorization.** |
| E. Delay until host is upgraded/replaced | Upgrade or replacement cost unknown; check actual model-supported options before deciding. | Requires verified RAM/disk upgrade limits or a replacement host meeting capacity thresholds; current CPU and active hypervisor constraints also need reassessment. | Can retain logical segmentation, but the same single-host trust-boundary limits remain. | Existing design remains repeatable after resource and hypervisor qualification. | Maintains the Windows-host hybrid if it passes measured gates. **Safe fallback when B/C is unavailable; do not assume the laptop is upgradeable.** |

**Recommendation:** first ask for option B as an already available,
authorized isolated test environment; require it to include adequate capacity
for the central persistence/identity stack, not merely an exporter VM. If
none exists, use option C with owner approval or delay under option E. Do not
run the full stack on the current host and do not infer cloud approval.

## Capacity outcome definitions and future thresholds

The Batch 9 estimate is retained as a planning gate, not a measured product
requirement. These proposed acceptance thresholds are engineering criteria
for a future low-rate functional lab only:

| Outcome | Measurable criteria |
|---|---|
| CURRENTLY UNSAFE | Any critical prerequisite is absent, observed resources fall below the minimum, free-memory headroom is insufficient, virtualization/egress isolation is unverified, or owner approvals are missing. Current Windows host is in this state. |
| CONDITIONALLY FEASIBLE | Host has at least 16 GiB physical RAM, at least 4 logical processors, at least 40 GiB dedicated free disk, and at least 4 GiB available memory after normal development workload; required hypervisor guest capability and owner-approved isolation are verified. No complete-stack runtime measurement yet. |
| FEASIBLE WITH MEASURED EVIDENCE | Conditioned host passes a 60-minute low-rate run with one source guest and all required services available, with recorded OS/VM/process/DB metrics; available host memory never below 1.5 GiB; 5-minute aggregate CPU average below 80%; no sustained paging for 10 minutes; at least 20 GiB disk remains free; no process crash, unexpected listener, unauthorized egress, event loss, or duplicate logical event. A bounded end-to-end event and readback completes for each protocol. This does not qualify performance, HA, physical devices or pilot deployment. |

The threshold numbers above are **proposed acceptance criteria**, not current
measurements, vendor requirements or throughput guarantees. A failed
threshold means stop and reassess; do not compensate by silently changing
spool caps, queues, retry behavior or security settings.

## MariaDB approval gate

MariaDB 13.0.2 binaries and an installation data directory were observed in
Batch 9, but no service, process, active listener, verified configuration,
or approved CYBNEXIS test target was identified. Version support is not
declared by the project. Its mere local presence does not establish that it is
isolated, configured, safe to start, or compatible with the supported
migration set.

Historical evidence is separate: the Step 2 report describes a controlled
MariaDB 10.4.32 local test, including V1–V4 and persistence. It also documents
retained validation events and an orphaned row. That historical DB is not a
disposable blank lab target and must not be changed or reused for Batch 10.
No database was accessed in this batch.

Before any new DB test:

1. Database/platform owner selects an explicitly supported, maintained MariaDB
   version and approves the host/instance.
2. Security and data owners approve a separate empty test database/schema,
   deployment identity, data class, retention, test window and deletion/
   archival procedure.
3. DBA provisions a least-privilege application account with only required
   schema operations; bind database access to loopback or the private
   service network. Collectors receive no DB credential or direct access.
4. Confirm a tested backup/restore point and rollback plan before migrations.
   Record backup verification and restoration target without exposing secrets.
5. Review the lab-only service profile combining the intended database with
   required mTLS and deployment identity. Existing `application-mtls-test.yml`
   is loopback-bound and H2-backed; it does not demonstrate this combination.
6. Require migration compatibility, event/detection/alert persistence,
   rollback/retry, duplicate replay, restart recovery and restore evidence
   against the approved target before using it for acceptance.

## OIDC and certificate dependencies

| Category | Already implemented | Still required before controlled deployment |
|---|---|---|
| Desktop OIDC | Authorization Code with PKCE S256, state/nonce handling, dynamic loopback callback, HTTPS endpoint validation, ID-token RS256/JWKS signature, issuer, client audience, nonce and expiry checks, role-claim extraction, refresh and optional revocation paths exist. | OIDC is disabled by default. Configure exact HTTPS endpoints, client ID/audience/scopes/role claim, test trust chain and exact supported loopback redirect registration. Validate provider behavior, token claims and full desktop API readback. |
| Central OIDC | Conditional OIDC resource-server configuration exists; configured issuer/audience validators and authorization roles are implemented. | OIDC is disabled by default. Supply approved HTTPS issuer/JWKS, audience, role-claim and role mapping. Validate issuer, audience, signature/expiry, `EVENT_READ`, `DETECTION_READ`, 401/403 and deployment scoping with provider-issued test identities. |
| Identity provider | None configured or available in this assessment. | Owner-provided nonproduction issuer or approved local provider; dedicated test realm, public desktop client (no secret), test reader and non-reader, TLS endpoint and lifecycle. Provider must support the app's client and callback behavior. |
| mTLS | Central mTLS test profile requires client auth and binds `127.0.0.1:18443`; collector delivery and identity headers/allowlists exist in application code. | Issue central server cert and distinct client certs per collector; trust only test CA; map registered certificate identity to collector, deployment, route and permitted provenance. Configure all routes in an isolated profile. Reject missing/untrusted/expired/unregistered/mismatched identity. |
| Certificate trust | TLS keystore/truststore properties are configurable; no lab CA or approved certificate is present. | Security owner approves test CA issuance, SAN/EKU, expiry, rotation/revocation, storage/ACLs and Java trust configuration. Never reuse production keys or commit credentials. |
| Combined deployment | Individual pieces exist. | A reviewed lab-only configuration combining central mTLS + approved MariaDB + OIDC roles has not been validated; the existing mTLS profile uses H2 and has no provider-backed identity. |

## Blocking decisions

The [decision register](./phase4-batch10-decision-register.md) records owners
and exact gates. D01 host/resource strategy, D02 virtualization/isolation,
D03 provenance semantics and enforcement, D04 supported isolated MariaDB,
D05 test-network authorization, D06 OIDC provider/client, and D07 test PKI
block the next implementation/deployment step. No owner decision is presumed.

## Batch 10 changes and result

Batch 10 changes documentation only: the new [decision register](./phase4-batch10-decision-register.md)
and [provenance policy proposal](./phase4-batch10-telemetry-provenance-policy-proposal.md),
plus updates to the Batch 9 prerequisites, R17 plan, architecture and capacity
documents, and the Phase 4 roadmap and acceptance matrix.

All lab execution remains blocked; no physical or virtual protocol workflow
was run. **Phase 4 Step 5 remains PARTIAL. Deployment remains NOT QUALIFIED
FOR PILOT DEPLOYMENT.**
