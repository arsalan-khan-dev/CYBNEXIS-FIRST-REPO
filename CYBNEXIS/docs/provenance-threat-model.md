# Provenance Authorization Threat Model

**Scope:** Proposed future authorization architecture for IPFIX, NetFlow v9
and Syslog. The current Batch 11 REAL rejection remains in force.

## Assets and trust boundaries

- Event provenance and the integrity of downstream detections/alerts.
- Central exporter and collector authorization records and their audit
  history.
- Collector private keys and exporter transport credentials.
- Deployment separation and operational-source inventory.
- Encrypted collector spool and central event store.
- Trust boundary A: exporter to collector (currently UDP, unauthenticated).
- Trust boundary B: collector to central service (mTLS for collector routes).
- Trust boundary C: authorized administrator to central policy control plane
  (no governed exporter control plane is currently evidenced).

## Threats and mitigations

| Threat | Impact | Proposed mitigation | Residual risk / current status |
|---|---|---|---|
| Forged UDP source address | Attacker injects flow/log data appearing from an approved address | Authenticated exporter transport or signed messages; ingress filtering and anti-spoof controls; centrally checked address scope | Network controls reduce but do not cryptographically prove source. Current UDP paths remain ineligible for REAL. |
| Spoofed Observation Domain ID, NetFlow Source ID or Syslog hostname | Attacker selects a registered protocol identity or causes ambiguous mapping | Bind protocol identifiers to an authenticated transport peer and central exporter registration; reject duplicates/mismatch | Values remain sender-controlled until authenticated association is implemented. |
| Compromised collector | Fabricated events, provenance claims, arbitrary source metadata, denial or replay | Keep central REAL gate; isolate and harden collector; least-privilege certificate; central policy; immutable decision records; monitoring and rapid revocation | If central later trusts collector-only attestations, a compromised collector can forge the attestation. Require exporter-authenticated evidence and treat collector compromise as a material residual risk. |
| Stolen collector certificate/private key | Unauthorized ingestion as that collector | HSM/OS keystore protection as approved, short-lived unique certs, fingerprint binding, revocation/denylist, monitoring and rotation | Key use before revocation may be indistinguishable from legitimate collector. |
| Malicious or accidental collector configuration change | Reclassifies or redirects test telemetry | Local REAL rejection remains; central policy is authoritative; signed/reviewed deployment config, separation of duties and change audit | Privileged configuration administrators can still cause outages or alter SIMULATION/UNKNOWN routing; no local config alone grants REAL. |
| Cross-deployment injection | Data enters wrong tenant or operational environment | Derive tenant from central context; bind collector certificate and policy to deployment; compare header and event identity; reject cross-scope | Compromised shared infrastructure or mistaken policy mapping can still bridge deployments; require negative tests and independent review. |
| Replay of valid telemetry | Duplicate events, stale evidence or misleading operational timeline | Existing deterministic deduplication and checksum validation; future authenticated sequence/nonces or signed message freshness; policy decision time | Existing deduplication is not cryptographic freshness and may not prevent replay with changed event IDs. Define per-protocol replay controls. |
| Unauthorized provenance elevation | Simulation/unknown events presented as REAL | Current central rejection for API and UDP routes; future central-only decision from active registry and authenticated exporter evidence; no trust in payload field | Current defense is explicit; future change must not remove reject tests or add collector-only bypass. |
| Misconfigured virtual exporter in operational deployment | Test data appears to originate from a production scope | Separate lab credentials/deployment/network; inventory physical verification; ensure generated/replay origins remain SIMULATION | A valid production credential may be misused by a virtual host; require physical-to-key binding and revalidation after changes. |
| Stale or ambiguous policy | Wrong device authorized after replacement/address reuse | Revisioned policy, validity interval, unique-match requirement, expiry alert, revocation and emergency suspension | Delayed propagation/cache inconsistency; central must check authoritative status or bounded signed cache epoch. |
| Compromised exporter credential or device | Attacker emits apparently authenticated telemetry | Device hardening, unique credentials, rotation/revocation, device monitoring, scope restrictions | Authenticated but malicious device is still trusted as that device; REAL means authorized source, not truthful measurement or confirmed attack. |
| Administrator abuse / unauthorized policy edit | Attacker grants REAL to an arbitrary source | RBAC, two-person approval, immutable audit, signed change artifacts, alert on authorization changes | Collusion or compromise of privileged accounts remains possible; independent audit and emergency suspension required. |

## Security invariants

1. Payload provenance never grants authority.
2. Collector identity is not exporter identity.
3. Address/hostname allowlists are not cryptographic source proof.
4. Missing, revoked, expired, ambiguous or mismatched identity fails closed.
5. Known test sources remain SIMULATION; uncertain sources remain UNKNOWN.
6. Central service makes and audits the final REAL decision.
7. Existing user read/write authorization and deployment scoping are not
   weakened to support provenance.
8. Policy failure or audit-storage failure must not result in a success-shaped
   REAL acceptance.
9. A REAL decision states only source/deployment authorization, not threat
   confirmation or sensor accuracy.

## Tests required before a future REAL implementation

Test valid, invalid, expired, revoked, mismatched and ambiguous collector and
exporter credentials; wrong deployment/protocol; spoofed source address and
protocol identifiers; missing authenticated transport; config rollback;
policy change during ingestion; collector certificate theft/revocation;
replay and duplicate edge cases; registry/audit persistence failure; and
atomic event-to-policy decision persistence. Test every implemented
protocol-specific transport against the actual authorized device class.

No threat in this model has been validated through live network testing in
Batch 12.

## Batch 13 secure-transport threat extension

This extension assesses possible future exporter-to-collector
authentication. No secure transport is implemented by this assessment;
current IPFIX, NetFlow v9 and Syslog ingress remains UDP, with REAL rejected.
See the [Batch 13 feasibility report](./phase4-batch13-secure-transport-feasibility-report.md)
and [protocol comparison](./phase4-batch13-protocol-authentication-comparison.md).

| Threat | Impact | Required mitigation before any REAL consideration | Residual risk |
|---|---|---|---|
| UDP packet or source-address spoofing | Forged source appears to be an approved device | Keep UDP limited to UNKNOWN/SIMULATION; use protocol-authenticated transport or exporter-specific cryptographic proof; use ingress filtering only as defense-in-depth | Address checks cannot authenticate a device |
| Spoofed Observation Domain ID, Source ID or Syslog HOSTNAME | Attacker selects a registered protocol identity | Bind these fields to authenticated peer identity and active central registration; reject mismatch/ambiguity | Protocol identifiers remain asserted metadata |
| Credential theft or cloned certificate | Attacker authenticates as registered exporter | Unique per-device keys, protected key storage, issuance/rotation/revocation, alerting and emergency suspension | Use before detection/revocation may be accepted; stolen key still represents authorized identity cryptographically |
| Compromised exporter | Authentic but malicious telemetry or fabricated measurement | Harden device, isolate, constrain scope, monitor, rotate/revoke credentials, retain audit | Authentication proves credential use, not measurement truth or non-compromise |
| Compromised collector | Fabricated events or false reports of an authenticated exporter session | Central-verifiable source evidence or central transport termination; otherwise independently protected/attested evidence component and explicit TCB acceptance; maintain central REAL policy | A normal collector signature/JSON report does not defeat compromise of that collector |
| Misconfigured IPsec/tunnel termination | Traffic from a host behind a trusted gateway is attributed to the gateway identity | Per-device tunnel endpoint or independently verifiable device-to-gateway identity; map SA to one exporter and prohibit ambiguous shared identity | Gateway compromise exposes all traffic behind it |
| Relay, proxy, NAT or TLS-terminating intermediary | Transport peer differs from original device; certificate identity becomes relay identity | Explicitly register relay role; propagate end-to-end signed source proof or classify origin UNKNOWN | Hop-by-hop encryption does not preserve device identity through an untrusted relay |
| Cross-deployment injection | Credential or route from one deployment is accepted in another | Bind exporter and collector identities, protocol and evidence to organization/deployment; central scoped registry and negative tests | Shared roots, copied keys or infrastructure misconfiguration can cross scopes |
| Replay or reordering | Stale but valid telemetry is reintroduced as fresh | Transport replay controls plus signed event/batch digest, sequence/freshness policy, bounded replay window and central audit | Transport replay resistance does not automatically prevent application-level replay |
| Certificate revocation failure / stale policy | Revoked exporter remains accepted | Online authoritative status or tightly bounded signed cache; fail closed on stale/ambiguous state; test emergency suspension | Availability loss may result from fail-closed outage |
| Downgrade to UDP or weak protocol version | Attacker bypasses authentication while telemetry appears accepted | Separate explicit endpoints/policy; no REAL fallback; reject obsolete versions; alert on downgrade and credential mismatch | Operator error or unmonitored alternate path remains possible |
| Incorrect physical enrollment | Virtual/test device receives a physical exporter registration | Two-person approval, asset evidence, controlled credential enrollment, revalidation after replacement or migration | Administrative collusion or mistaken inventory can still misbind identity |
| IPFIX DTLS datagram loss or DoS | Missing records, state exhaustion, misleading event sequence | Rate/state limits, cookie/association controls, loss monitoring, freshness and continuity checks | DTLS does not provide UDP delivery reliability |
| Syslog TLS/DTLS termination with untrusted message | Sender is authenticated but payload or downstream relay behavior is misunderstood | Bind certificate or RFC 5848 signer to sender inventory; verify message signatures when used; keep host field separate | Authenticated senders can still emit false content; TLS protects only its hop |

NetFlow v9's RFC 3954 Section 10 describes no native confidentiality,
integrity or authentication requirements. IPFIX RFC 7011 supports mutual
TLS/DTLS authentication; Syslog has TLS/DTLS mappings and a signed-message
standard. These standards do not establish device support or physical
identity. The protocol-specific transport recommendation and evidence
limitations are in the linked Batch 13 documents.

### Updated security invariants

1. No source address, hostname, protocol identifier, collector certificate
   or tunnel-gateway identity alone grants REAL.
2. A secure transport's authenticated endpoint must be mapped to an
   owner-verified physical source before any REAL decision.
3. Evidence relayed by a collector must be verifiable centrally or through
   an explicitly approved, independently protected trust component.
4. Transport downgrade, relay ambiguity, stale revocation, evidence/audit
   failure, and missing identity fail closed.
5. REAL indicates an authorized operational origin only; it is not an
   assertion of truthful measurement or confirmed attack.
