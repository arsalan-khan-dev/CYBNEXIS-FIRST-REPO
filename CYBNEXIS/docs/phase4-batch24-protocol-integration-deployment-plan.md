# CYBNEXIS Batch 24 — Protocol Integration Deployment Plan

**Status:** Conditional design; not deployable until an approved exporter,
lab, owner policy, and implementation are available  
**Current protocol selection:** NONE — no actual exporter was identified

## Preferred conditional candidate

If the approved device directly supports IPFIX over TLS/TCP with mutual
certificate authentication, use it as the first candidate. Do not repurpose
the existing UDP listener or its port as a TLS endpoint. If the device lacks
this support, reassess Syslog TLS/TCP or device-terminated IPsec for NetFlow
v9 based on the actual model and firmware.

## Four independent trust boundaries

| Boundary | Required control | Current state / gap |
|---|---|---|
| Exporter → collector | Exporter-held unique credential; mutual authentication; certificate chain, reference identity, validity and revocation; central registry mapping to owner-approved physical asset, deployment and protocol | **Not implemented.** Current collectors use UDP and source metadata/allowlists. |
| Collector → central | HTTPS with a distinct collector client certificate; central server identity validation; collector/deployment binding, route authorization, checksum/deduplication | Shared code path exists, but active production mTLS is not qualified. The observed development central profile has TLS disabled. |
| Central → database | Externalized DB secret, TLS identity verification for remote DB, restricted runtime role, migration role separated, audited backup/restore | Production properties are externalized. Runtime account/grants and production DB have not been verified. Local MariaDB is not qualified. |
| Desktop → central | OIDC Authorization Code + PKCE, verified issuer/audience/JWKs, role/authorization checks, HTTPS, no local DB credential | Central-only launcher and supported panels are implemented; no local DB connection is initialized. OIDC/API are disabled or unconfigured on this host, so provider-backed authentication/readback is not yet verified. |

No one boundary substitutes for another. In particular, collector mTLS does
not authenticate an exporter, and an exporter certificate does not validate
the central database account.

## Configuration contract — placeholders only

The values below are **unassigned placeholders, not current environment
variables or a working deployment file**. Do not deploy them as-is.

| Setting | Required owner-provided value | Validation |
|---|---|---|
| Exporter identity | `<OWNER_ASSIGNED_UNIQUE_ASSET_ID>` | Must map to approved physical inventory and deployment. |
| Exporter credential | `<UNIQUE_EXPORTER_CLIENT_CERTIFICATE>` | Private key remains on exporter; certificate has correct usage, validity, chain and revocation policy. |
| Collector listener | `<APPROVED_PRIVATE_COLLECTOR_ADDRESS>:<IPFIX_TLS_TCP_PORT>` | New TLS/TCP listener must be implemented; current IPFIX implementation listens for UDP only. |
| Exporter trust anchors | `<TEST_CA_TRUST_STORE>` | Test-only, owner-approved CA; reject missing, expired, revoked, misbound and wrong-issuer peers. |
| Collector identity | `<CENTRAL_REGISTERED_COLLECTOR_ID>` | Separate client certificate from exporter credential. |
| Deployment identity | `<APPROVED_DEPLOYMENT_ID>` | Must match central registry and runtime configuration. |
| Central base URL | `https://<APPROVED_CENTRAL_FQDN>:<PORT>` | Full certificate and hostname validation; no HTTP fallback. |
| Central ingestion route | `/api/v1/collector/ipfix/batches` | Existing route requires collector mTLS/identity/checksum; extend only after peer-evidence design review. |
| Database secret/account | `<CENTRAL_RUNTIME_SECRET_FROM_APPROVED_STORE>` | No credential in desktop package, source, command history or report. Restrict grants and use TLS when remote. |
| Desktop OIDC | `<APPROVED_ISSUER>`, `<CLIENT_ID>`, `<AUDIENCE>`, approved scopes/role claim | Verify issuer, keys, audience, PKCE, token expiry and role policy. |

The current collector variables such as `CYBNEXIS_IPFIX_PORT` configure the
existing UDP collector; setting them does not create an IPFIX TLS/TCP
listener. A future implementation needs a distinct, explicit TLS listener
configuration and tests before this table can become executable.

## Event and end-to-end verification contract

An accepted IPFIX record should map to a validated central event containing,
as applicable: event ID/schema version, `NETWORK_FLOW`, IPFIX event type,
source/destination addresses and ports, protocol, packet/byte counts,
timestamp, exporter identity, collector ID, observation domain/sequence
metadata, and central-assigned provenance/evidence reference. The
`EventRequest` contract constrains these fields; payload text alone cannot
prove exporter identity.

After a genuine authorized record is received:

1. Verify the TLS session peer against the approved exporter registration;
   reject invalid, unknown, expired, revoked, replayed, or misbound identity.
2. Verify templates and decode the record; preserve source metadata and
   evidence references. Do not allow payload fields to elevate provenance.
3. Deliver the collector batch over distinct collector-to-central mTLS to
   the route above; verify acknowledgement, checksum, duplicate behavior,
   and retry/backlog handling.
4. Read the same owner-known event ID and deployment from `central_events`;
   verify processing status in `central_event_processing`.
5. Verify deterministic detection in `central_detection_results` and any
   linked alert/incident records. Establish normal baseline and harmless
   traffic permissions first.
6. Configure the approved OIDC provider and central API, then use an
   authenticated CENTRAL desktop session to read those exact central records.
   The launcher no longer connects directly to MariaDB; verify that this
   remains true in the packaged application.
7. Test a controlled collector/central outage and recovery without deletion
   or manual event injection. Generated/replayed data remains SIMULATION.

No step above has been completed with a genuine exporter in Batch 24.
