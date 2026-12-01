# Exporter Onboarding, Change and Revocation Procedure

**Proposed controlled procedure.** No exporter was onboarded and no
certificate or policy was created in Batch 12. REAL remains disabled.

## Roles

- **Requester:** device/service owner supplies purpose, deployment, protocol
  and planned test/operational scope.
- **Device/network owner:** verifies physical inventory and approved
  network/transport capability.
- **Security/PKI owner:** approves trust model and issues or binds credentials
  through the organization's approved CA and procedures.
- **Central policy approvers:** two authorized people approve exporter and
  collector bindings, scope, validity and provenance.
- **Platform operator:** deploys the approved policy revision and confirms
  its effective central version.
- **Auditor:** reviews the immutable change and decision history.

## Onboarding gate

1. Open a tracked request with business purpose, deployment, protocol,
   owner, device asset ID, hardware/firmware, network zone, requested source
   scope, exporter identifier fields and lifecycle contact.
2. Classify source origin. Lab, virtual, generator, fixture, replay and
   manual sources are SIMULATION when known. Unknown origin stays UNKNOWN.
3. Verify physical device and operational role out of band. Record evidence
   reference without copying secrets or sensitive device configuration.
4. Establish whether the exporter supports authenticated transport or
   signed telemetry and whether the collector can validate and associate
   that identity with each event. Document relay termination points and
   device-to-key binding.
5. If exporter authentication is unavailable, stop REAL onboarding. Do not
   substitute IP allowlisting, hostname, Observation Domain ID, Source ID or
   VLAN membership. Use UNKNOWN for unverified origin.
6. Register unique exporter ID, protocol-specific identifiers, allowed
   address scope, authenticated peer credential identity, deployment and
   proposed validity bounds in a future central registry.
7. Bind the collector certificate fingerprint/SAN to collector ID,
   deployment and allowed protocol. Issue through the approved CA. Do not
   use a self-signed production identity.
8. Obtain independent two-person security/data-owner approval for any REAL
   policy; require network/device owner approval for path and identity
   evidence.
9. Run isolated negative and positive tests using a nonproduction deployment
   and approved test source. A test pass does not itself authorize production
   REAL.
10. Activate a centrally audited, versioned policy only after the required
    REAL standard is met and the owner explicitly approves activation.
11. Confirm event-level policy decision evidence, monitoring, expiry alerts,
    backup/restore and revocation runbook before operational use.

The current application has no exporter-registry administration workflow,
policy expiry/revocation model or event-to-policy evidence record. Do not
attempt to carry out these steps with ad hoc environment-variable edits.

## Change management

- **Exporter replacement:** Revoke the old registration, verify replacement
  hardware and credentials, issue a new identity, then approve a new policy
  revision. Do not transfer a device identity to a different physical unit.
- **Address change:** Suspend authorization until new network ownership and
  anti-spoof controls are verified, update a new revision and test old/new
  address rejection.
- **Certificate rotation:** Overlap old/new credentials only for a
  documented bounded period; audit both identities; remove old trust after
  verified cutover. Do not extend an expired credential silently.
- **Deployment migration:** Create a new deployment-bound authorization.
  Never carry policy authority across deployments implicitly.
- **Protocol change:** Require separate review/testing for protocol and
  transport identity semantics; do not inherit REAL permission.
- **Policy scope change:** Two-person approval, reason, change record and
  post-change negative tests are required.

## Revocation and emergency suspension

1. Any designated security/operations owner may request immediate suspension
   for compromise, unexplained source changes, lost credentials or device
   replacement.
2. Central policy must reject new matching telemetry immediately or within a
   formally approved, tested propagation bound.
3. Revoke the exporter credential at its issuer and disable the collector
   registration/policy. Revoke the collector certificate separately if the
   collector is suspect.
4. Preserve logs, policy revisions, affected event IDs and evidence. Do not
   rewrite or delete historical events during incident response.
5. Review events received since the last known-good state. Existing REAL
   values remain historically recorded but may need an external incident
   annotation; do not silently relabel them.
6. Require root-cause review and fresh two-person approval before
   reactivation.
7. Record actor, reason, timestamp, scope, affected deployment, old/new
   policy revision, certificate revocation action and verification outcome
   in immutable audit history.

## Operational acceptance tests

Demonstrate expiry and revocation taking effect; old certificate rejection;
new certificate rotation; source address and protocol-identity changes;
duplicate policy rejection; cross-deployment denial; emergency suspension;
audit record integrity; and service restart without reverting to an old
policy revision. No policy cache may outlive its owner-approved bound.
