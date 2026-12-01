# CYBNEXIS Batch 13 — Exporter-to-Collector Trust Architecture

**Status:** Proposed architecture, not implemented or approved  
**REAL:** Disabled and rejected

## Trust boundaries and identities

| Identity/evidence | What it establishes | What it does not establish |
|---|---|---|
| Organization/deployment ID | Administrative tenant or deployment scope selected by central policy | Physical location, device identity or truthfulness |
| Collector certificate | The collector endpoint controls an accepted private key for collector-to-central delivery | Identity of an upstream UDP exporter or prior transport peer |
| Exporter TLS/DTLS certificate | The connected endpoint controls a registered private key, if peer validation is performed correctly | That key belongs to a physical device unless enrollment is independently verified |
| IPsec/VPN security association | The tunnel peer or security gateway controls an accepted credential | Identity of every sender behind a shared gateway |
| Network source address | Address observed at a receiving interface | Cryptographic origin; NAT, relay and spoofing may alter or misrepresent it |
| IPFIX Observation Domain ID / NetFlow v9 Source ID | Protocol-supplied domain/Source ID value | Authenticated device identity |
| RFC 5424 HOSTNAME | Message-supplied hostname string | Authenticated sender identity |
| Owner-approved exporter inventory | Administrative binding of an asset to organization, credential, protocols and scope | Runtime proof by itself; device compromise or key misuse remains possible |

## Recommended evidence flow

```text
Owner-verified device inventory and approval
       | binds physical asset, organization, credential and scope
       v
Central exporter registry ---- Central collector/deployment registry
       | active validity, protocol, scope, revocation, audit revision
       v
Exporter == authenticated protocol transport ==> Collector
       | peer credential / association / signature
       | protocol ID + observed address + event digest + receive time
       v
Collector evidence component
       | cryptographically binds verified transport evidence to event/batch
       | protected key; component identity and evidence provenance
       v
Collector == collector mTLS + evidence ==> Central ingestion
       | validates collector identity, deployment, protocol, exporter policy,
       | evidence signature/binding, validity, revocation, freshness and scope
       v
Central final decision: REAL only if every approved predicate passes;
otherwise SIMULATION for known test origin, UNKNOWN for unverified origin.
```

The drawing describes a future design. Current CYBNEXIS has UDP listeners,
collector-to-central client-certificate capability, and central REAL
rejection; it does not implement the exporter transport, evidence component,
registry lifecycle, or central evidence verification.

## How evidence can reach central

1. **Authenticate at the exporter-facing boundary.** Prefer protocol-native
   mutual TLS/DTLS for IPFIX and Syslog. For NetFlow v9, use an
   exporter-endpoint IPsec association or vendor-supported device
   authentication. Record the verified peer identity from the transport
   stack, not a payload field.
2. **Bind observed protocol context.** Associate peer identity with protocol,
   deployment, IPFIX Observation Domain ID / NetFlow v9 Source ID / Syslog
   signed sender identity, observed network address, session/association
   identifier, receive time, and exact event or canonical batch digest.
3. **Create verifiable evidence.** Prefer a source-signed message or central
   termination of the authenticated exporter transport where feasible.
   Otherwise a separately approved collector evidence component must sign a
   narrow receipt binding authenticated-session evidence to event digest.
   To withstand collector compromise, such a component would need its own
   protected signing key and independently verifiable integrity/attestation;
   ordinary collector JSON fields or a signature from the same
   fully-compromised process are not independent proof.
4. **Verify centrally.** Central validates the evidence cryptographically,
   resolves the credential to one current registry record, and checks
   organization/deployment, collector, protocol, exporter, scope, validity,
   revocation, freshness and policy revision. Any failed, absent, ambiguous,
   unsupported or downgraded evidence fails closed.
5. **Persist the decision reference.** Future REAL events need an auditable
   reference to the policy revision and evidence used. Current schema does
   not establish this lifecycle or proof reference. Any persistence change
   needs separate review and must be additive, without rewriting historical
   events.

## Central authority and collector limitations

The central service remains the final authorization authority: a collector
cannot choose REAL through local configuration or an event payload. It must
not accept an authenticated collector certificate as a substitute for
exporter identity. Central must also distinguish a collector's claim from
evidence that it can verify.

If the collector terminates exporter TLS/DTLS and sends only an ordinary
application assertion, central cannot independently know that the handshake
occurred. Central can choose to trust a narrowly defined collector
attestation only after an owner explicitly accepts the collector as part of
the trusted computing base and its compromise controls are implemented and
independently validated. Until then, absent central-verifiable binding means
UNKNOWN (or SIMULATION for known test data). A valid exporter credential
means authorized origin, not truthful measurement or confirmed attack.

## Required registry binding

The future central registry should bind, at minimum:

- organization and deployment;
- collector identity and collector credential;
- exporter identity and owner-verified asset record;
- protocol and protocol-specific identifier(s);
- authenticated certificate identity/fingerprint or tunnel peer identity;
- approved source scope as corroboration, not sole proof;
- permitted provenance (REAL only after owner approval);
- activation/expiry, revocation and suspension state;
- policy revision, approving parties, evidence references and audit history.

Ambiguous mapping, shared credentials without per-device identity, relay or
NAT without authenticated origin propagation, expired credentials, and
unavailable revocation state must not authorize REAL.

## Protocol-specific mapping

| Protocol | Authenticated evidence to bind | Additional checks | Important boundary |
|---|---|---|---|
| IPFIX | TLS client or DTLS peer identity/session; certificate reference identity | Observation Domain ID and observed source address match unique registry scope | Session proves exporter process/key holder, not physicality by itself |
| NetFlow v9 | Per-exporter IPsec/tunnel peer identity or vendor-specific authenticated device evidence | Source ID and address match one registration; association must not be shared ambiguously | Gateway SA does not identify a device behind the gateway |
| Syslog | TLS client/DTLS peer certificate or RFC 5848 signature identity | HOSTNAME and source address corroborate registry; message signature/replay sequence verified if used | HOSTNAME is untrusted text; TLS is hop-by-hop when relays terminate it |

## Security and lifecycle controls

Use unique device credentials, approved CA/trust anchors, current
cryptographic versions, key custody, short and documented validity,
rotation, revocation, emergency suspension, fail-closed behavior on stale
status, and change/audit history. Test unauthorized peer, expired/revoked
credential, mismatch, wrong deployment, duplicate identity, malformed
evidence, replay, failover, downgrade, collector compromise assumptions, and
audit/registry outages. Do not create self-signed production identities.

See the [migration plan](./phase4-batch13-secure-transport-migration-plan.md),
[REAL technical requirements](./phase4-batch13-real-provenance-technical-requirements.md),
and [owner decision register](./phase4-batch13-owner-decision-register.md).
