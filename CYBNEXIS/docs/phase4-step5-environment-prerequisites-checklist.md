# CYBNEXIS Phase 4 Step 5 — Environment Prerequisites Checklist

Use this checklist before any live validation. Record owner, approval date,
target environment and evidence location outside this file; never record
passwords, private keys, bearer tokens or secret values here or in chat.
Provision credentials only through approved secure channels.

## Authorization and test scope

- [ ] Named network/device owner authorizes the exact exporter, collector,
  destination, protocols, traffic scope and test window.
- [ ] Written authorization, change ticket, emergency contact and stop
  conditions are approved.
- [ ] Isolated test VLAN/network or approved virtual exporter is available;
  test traffic cannot reach production or third-party targets.
- [ ] Sanitized exporter/device vendor, model, firmware, protocol version,
  templates/options, sampling and export settings are recorded.
- [ ] Expected volume, burst, outage duration, retention, storage headroom and
  acceptance thresholds are agreed before load or outage tests.
- [ ] Restart, certificate-negative, database-outage and disk-pressure actions
  have explicit owner approval.

## Platform and service environment

- [ ] Platform owner selects and documents supported OS/CPU architecture and
  Java runtime for central, collectors and desktop. Current code targets
  Java 21 for central/collector; desktop source/target is 17 and was exercised
  on JDK 21, not a JDK 17 runtime.
- [ ] Database owner selects a supported maintained MariaDB/MySQL version and
  creates an isolated non-production database using the approved least-
  privilege account. Do not use retained/production records for validation.
- [ ] Central host, collector hosts and desktop test workstations are
  provisioned with approved service accounts, file permissions, time sync,
  resource limits and documented administration.
- [ ] Installation artifact, Java runtime distribution, service manager,
  startup/shutdown, upgrade/rollback and integrity-verification process are
  approved and tested.
- [ ] Service and spool paths are persistent, owner-controlled and backed by
  approved capacity monitoring. Do not point multiple processes at one spool
  directory without an explicit shared-locking qualification. Batch 7
  multi-JVM evidence applies to local NTFS on Windows 10/JDK 21.0.12 only;
  qualify the exact target OS/filesystem, power-loss behavior and disk-full
  response before using shared directories elsewhere.
- [ ] Processes sharing a spool use the same canonical directory, 32-byte
  AES key and byte cap; provisioning permits creation/retention of the
  `.cybnexis-spool.lock`, `.cybnexis-spool-replay.lock`, and
  `.cybnexis-spool.policy` coordination files.
- [ ] If deploying NetFlow v9, install the dedicated
  `-netflow-v9.jar` package and select the `netflow-v9` Maven profile; verify
  the manifest start class and service-manager stop behavior. Do not use the
  default IPFIX artifact for the NetFlow v9 service.

## Network and protocols

- [ ] Network owner approves UDP paths and source ranges for IPFIX (configured
  default port 4739), NetFlow v9 (2055) and Syslog RFC 5424 (5514). Defaults
  must be reviewed against actual deployed configuration; listeners default
  disabled and bind loopback unless configured.
- [ ] For NetFlow v9, explicitly approve `CYBNEXIS_NETFLOWV9_BIND_ADDRESS`,
  `CYBNEXIS_NETFLOWV9_PORT` (default UDP 2055), exporter allowlist, and the
  matching firewall source/destination rules. Packaged smoke validation on
  loopback is not a real-exporter acceptance test.
- [ ] Firewall policy allows only approved exporter-to-collector traffic,
  collector-to-central HTTPS, desktop-to-central HTTPS, and central-to-
  database traffic; exact addresses/ports are documented by the owner.
- [ ] Network owner confirms whether Syslog TCP/TLS or RFC 3164 is required;
  current validation scope is RFC 5424 over UDP.
- [ ] DNS names, routes, MTU, NAT, time synchronization, asymmetric routing
  and proxy behavior are confirmed for the isolated environment.

## TLS and collector identities

- [ ] Approved CA issues a central server certificate with correct SANs and
  a unique client certificate per collector; use no shared collector
  certificate.
- [ ] Collector keystore and truststore are provisioned with least-privilege
  filesystem access and verified server identity; no trust-all configuration
  is permitted.
- [ ] Central TLS/mTLS is explicitly enabled on the actual app-facing path.
  Central production profile defaults TLS off and client-auth to `none`.
- [ ] If TLS terminates at a proxy, security owner verifies how the application
  receives authenticated client identity and prevents client spoofing of
  forwarded certificate headers.
- [ ] For each route, approved collector CN, collector ID, deployment ID and
  route-specific allowlist are configured. Negative tests cover missing,
  expired, untrusted, unregistered and mismatched identities.
- [ ] Certificate issuance, expiry alert, rotation overlap, revocation,
  compromised/lost collector and spool-key recovery procedures are tested.

## OIDC and authorized desktop readback

- [ ] Identity owner supplies issuer, JWKS URI, API audience, role-claim name,
  public desktop client ID, authorization/token endpoints and approved scopes.
- [ ] OIDC provider supports the desktop's Authorization Code + PKCE S256
  loopback callback behavior; exact redirect registration and callback port
  behavior are verified with the provider.
- [ ] A test reader is assigned the minimum approved role that maps to
  `EVENT_READ`; `DETECTION_READ` is granted only if required.
- [ ] Separate test identities exist for unauthorized, collector-only,
  read-only and cross-deployment negative checks.
- [ ] Central OIDC and desktop Central mode are enabled only in the isolated
  test configuration. They are disabled by default in current project config.
- [ ] Login, `/api/v1/me`, event list/detail, 401/403, token expiry, logout and
  deployment isolation are exercised without recording token values.

## Data, monitoring and operations

- [ ] Data owner approves sanitized test events, provenance expectations,
  field visibility, retention duration and acceptable event loss semantics.
- [ ] Database version, migration state, backup point and restoration target
  are verified before tests; retained production records are out of scope.
- [ ] Operations defines finite retention, database/spool/log retention,
  backup encryption/key custody, restore sequence, RPO/RTO and evidence
  retention.
- [ ] Central and collector logs have approved destinations, access controls,
  rotation, retention, time synchronization and secret/PII handling.
- [ ] Monitoring checks process liveness, DB readiness, durable acceptance,
  processing lag, queue depth/drops, spool bytes/oldest record, replay,
  certificate expiry and disk usage. Thresholds and escalation contacts are
  agreed; current collector `centralDeliveryReadiness` is `NOT_PROBED`.
- [ ] Disk-full, central outage, database outage, queue saturation, process
  restart, recovery and spool-key restore procedures are authorized and
  observable.
- [ ] Backup restore and retention/purge verification are performed in an
  isolated environment before pilot consideration.

## Evidence and approval

- [ ] Each of the 12 procedures in the
  [end-to-end validation matrix](./phase4-step5-end-to-end-validation-matrix.md)
  has an owner, test date, status, evidence location and limitations.
- [ ] Results identify exact software build, OS/JDK/database versions,
  configuration version, test data class and test commands.
- [ ] Test reports distinguish synthetic, integration, and real-infrastructure
  evidence; skipped tests are recorded as skipped, not passed.
- [ ] Network, security, database, operations, identity, data-owner and
  product owners review the [open risks register](./phase4-step5-open-risks-and-blockers.md).
- [ ] Named approvers authorize the exact pilot scope; unresolved blockers
  and accepted risks are recorded before deployment.

## Batch 8 infrastructure gate

**Current result: BLOCKED.** No approved exporter, isolated network/test
window, central endpoint, MariaDB target, test certificate/identity, or OIDC
reader was identified. The local desktop/JDK check is not an organizational
deployment environment; see the [Batch 8 report](./phase4-batch8-real-infrastructure-integration-report.md).

- [ ] Named device/network owner authorizes a real IPFIX, NetFlow v9, or
  RFC 5424/UDP source and records vendor/model/firmware and export settings.
- [ ] Isolated collector/central hosts, supported MariaDB target, approved
  firewall path and restart/outage test window are provisioned.
- [ ] CA-backed collector identity and central trust configuration are
  provisioned securely; valid and negative certificate cases are approved.
- [ ] OIDC issuer, public desktop client/redirect, and least-privilege
  authorized reader are available through approved configuration channels.
- [ ] Real event, processing, detection, alert and authorized desktop
  readback evidence is recorded in the
  [end-to-end matrix](./phase4-step5-end-to-end-validation-matrix.md).

Do not report the local desktop TestSuite pass as live API or database
acceptance. Step 5 remains PARTIAL.
