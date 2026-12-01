# CYBNEXIS — Batch 16 Isolated Lab Architecture

**Status:** Proposed architecture only; BLOCKED pending an approved host,
owners and prerequisites. No service, VM, container or network was configured.

## Target trust zones

```text
  Disposable virtual source zone
  softflowd/IPFIX + NetFlow v9; rsyslog/RFC 5424
  SIMULATION only; no default route; no bridged NIC
                 |
                 | UDP 4739 / 2055 / 5514
                 | source allowlist; lab ingress only
                 v
  Collector zone: IPFIX | NetFlow v9 | Syslog
  separate IDs, encrypted spools, separate test client identities
  no database credentials or database route
                 |
                 | HTTPS + mandatory mTLS
                 v
  Central service zone
  authenticated collector routes; deployment/protocol authorization;
  provenance enforcement; event processing and detections/alerts
                 |
                 | TCP to private MariaDB endpoint, central identity only
                 v
  Disposable MariaDB lab database

  Swing desktop -- HTTPS/OIDC --> central service / test identity provider
  No desktop-to-database access and no database credentials in the client.

  Offline test CA --> server certificate and three distinct collector client
  certificates. Test trust roots and private keys remain separate from
  production PKI and outside the source repository.
```

## Recommended placement

Use an owner-authorized dedicated lab machine or already-approved isolated VM
host that satisfies the [resource decision matrix](./phase4-batch16-resource-and-infrastructure-decision-matrix.md).
Run central service, MariaDB and OIDC in a restricted service zone; put
collectors on a controlled ingress zone; run exporters in a disposable source
VM on a network that cannot reach production or the public Internet. Where a
single approved host is used, keep service endpoints loopback/private and
preserve the same logical boundaries. Separate hosts/zones are preferred for
stronger isolation.

The existing Windows host is **not** the selected host: it fails the memory
and dedicated-disk thresholds and its guest capability is unverified. The
current host-only interface is useful evidence, not proof of guest isolation.
No cloud environment is assumed approved.

## Communication and data boundaries

1. Virtual sources send controlled UDP only to the explicitly bound collector
   address and allowlisted source identity. The UDP source address, observation
   domain, NetFlow Source ID or Syslog hostname is not cryptographic device
   authentication.
2. Each collector uses its own ID, encrypted spool path/key and client
   certificate. Collector delivery to central must use HTTPS and mandatory
   mTLS; no HTTP fallback, redirect downgrade or direct MariaDB access.
3. Central validates the authenticated certificate identity, deployment ID,
   protocol permission and provenance policy before persistence. Only central
   receives a least-privilege account for the disposable MariaDB database.
4. The Swing application uses the central API and a test OIDC public client
   with PKCE. It receives no database credentials.
5. Test CA material, exporter configs, spool keys, OIDC account data and test
   database contents remain lab-only. Production credentials and historical
   records are out of scope.

## Test source choice and provenance

After software supply-chain approval, a disposable Linux source VM may run
one protocol source at a time: `softflowd` configured separately for IPFIX
v10 and NetFlow v9, plus `rsyslog` producing RFC 5424 UDP. An already-approved
deterministic test generator can supplement malformed-input/duplicate cases.
No exporter software is installed or run in Batch 16.

All virtual, generated, replayed and fixture records are `SIMULATION`. Use
`UNKNOWN` if origin/authorization cannot be verified. REAL remains disabled
and rejected by collectors and central ingestion. Never change simulated data
to REAL or use production/retained databases for lab events. Source labels
are traceability metadata, not physical identity evidence. Refer to the
[test identity plan](./phase4-batch16-test-certificate-and-identity-plan.md).

## Configuration profile guard

The future lab configuration must retain the existing production HTTPS/mTLS
requirements while using an owner-approved disposable database. Do not use a
development or test profile that disables TLS for collector delivery. The
existing mTLS test setup is H2-backed; a MariaDB + mTLS lab configuration
requires explicit review and validation before use. Do not edit production
configuration to facilitate the lab.

## Start/stop and recovery boundary

The lab operator starts only approved lab-owned components after all gates
are signed off, one exporter protocol at a time. Stop conditions include
unexpected egress/listeners, unauthorized source traffic, production/test
identity mix-up, secret exposure, database access outside central, disk or
memory threshold breach, or any REAL record. Cleanup is limited to disposable
lab DB snapshots/schema, lab spools and lab credentials under the approved
retention procedure; never stop or delete pre-existing host services or data.
