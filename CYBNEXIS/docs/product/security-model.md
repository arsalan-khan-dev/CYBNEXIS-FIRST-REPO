# CYBNEXIS Security and Permission Model

## 1. Security objectives

- Monitor and manage only networks, systems, and records explicitly authorized
  by the deploying organization.
- Protect internal identifiers, telemetry, credentials, evidence, and audit
  records from unauthorized access or disclosure.
- Ensure control actions cannot execute without the required human approval.
- Make data source, inference, model output, and action status transparent.
- Preserve a verifiable audit trail while enforcing the finite global retention
  rule.

## 2. Desktop authentication and session

### Organization SSO

1. The Swing desktop is a **native public OAuth client**. It has a registered
   client ID but no embedded client secret, shared password, or permanent
   credential. A client ID is not a secret.
2. The desktop starts OpenID Connect Authorization Code flow with PKCE
   (`S256`) in the operating system's default browser. It generates and
   validates unpredictable `state` and `nonce`; the browser authenticates
   directly with the organization's identity provider, where MFA and
   organization sign-in policy are enforced.
3. Use a loopback redirect bound only to localhost on an ephemeral port (or a
   provider-approved claimed HTTPS redirect if loopback is unsupported).
   Validate exact redirect, issuer, audience, signature, nonce, state and PKCE
   result. Do not use an embedded webview or Resource Owner Password flow.
4. The identity provider issues an access token intended for the CYBNEXIS API.
   The desktop sends it as a bearer token over TLS. The central service
   validates issuer, signature/introspection result, audience, expiry and
   authentication assurance, then establishes/revokes its own session record
   as needed. It resolves user status, roles and resource/site scopes from
   trusted server-side mappings. The desktop never selects or asserts its own
   authorization roles; it does not mint a CYBNEXIS credential.
5. Access tokens are short-lived. Refresh tokens, if issued to this native
   client, are rotated/revocable and stored only in the OS credential store
   (Windows Credential Manager/DPAPI, macOS Keychain, or Linux Secret Service
   where supported). Keep tokens in memory for the active session; never log,
   export, or store them in ordinary preferences, source, or database files.
   If a supported OS has no secure credential store, disable persistent
   refresh-token storage and require interactive sign-in after expiry.
6. SAML is not implemented directly in the desktop app. If an organization
   requires SAML, broker it through the central service's approved identity
   integration or an organization-controlled OIDC/SAML federation broker; the
   desktop still uses the native OIDC public-client flow. Validate this
   arrangement with the selected provider before implementation.

### Session expiry, logout and revocation

- Proposed initial policy: short-lived access token (at most 10 minutes) and
  an absolute server session lifetime configurable by deployment (initial
  proposal 8 hours); refresh requires an active, unrevoked session and may
  require reauthentication for sensitive operations. Prefer the identity
  provider's token/refresh lifecycle; if a refresh token is issued, require
  rotation/reuse detection where supported. Values are proposals to approve
  and test against provider policy.
- On logout, revoke the server session and identity-provider refresh token
  where supported, clear in-memory tokens,
  delete OS-stored refresh credentials and close the local callback listener.
  If the server is unreachable, clear local credentials immediately and report
  that remote revocation is pending; revoke on next connection or via the
  identity administrator.
- Support administrator revocation for account disablement, role/scope
  changes, suspected compromise and device loss. The server checks session
  status and authorization on every request; stale desktop role caches are
  never authoritative.
- Reauthenticate for high-impact administrative actions and response approvals
  according to the deployment policy. MFA assurance must come from the trusted
  provider or approved break-glass mechanism, not a desktop checkbox.

### Break-glass recovery

- Provide a separate, disabled-by-default local central-service administrator
  identity only for IdP outage/recovery. It is not a desktop-only offline
  bypass and does not permit the desktop to operate authoritatively while the
  central service is unavailable.
- Provision unique credentials out-of-band, store only a modern slow password
  hash, enforce rate limits and lockout/alert policy, and require a second
  factor where operationally feasible. Protect recovery material under
  organization custody; do not ship a shared default account/password.
- Every use triggers immediate audit/alert and requires a post-use review,
  credential rotation and return to disabled/limited state. Define recovery
  custody and MFA fallback before production.

### Authorization boundary

- Do not trust role, site, organization or identity claims supplied by the
  desktop client. The central service validates signed identity assertions and
  enforces authorization on every API and background operation, including
  exports, reports, ingestion configuration and response actions.
- Revoke sessions and collector credentials on account/device compromise.
- Existing legacy SHA-256 local passwords are prototype behavior and must be
  migrated through the forced password-change workflow before production use.

## 3. Roles and permissions

Built-in least-privilege roles:

| Role | Intended permissions |
|---|---|
| Platform/Organization Administrator | Deployment policy, user/role administration, integrations, retention, security configuration, approval policy |
| Network Administrator | Asset inventory, topology, infrastructure health, approved discovery and network integrations |
| Security Analyst | Alerts, threat intelligence, detections, investigations and incident creation |
| Incident Responder | Assigned cases, evidence, recommendations and approval-bound response workflow |
| IT Helpdesk | Limited assigned device/connectivity issues; no broad security or control permissions |
| Manager | Scoped posture dashboards, reports, risks and operational summaries |
| Read-only Auditor | Authorized records, reports and audit trails; no changes or response actions |

Site/resource scope is separate from role. Users may have one or more scopes at
organization, site, building, segment, asset, or assigned incident level.
Combining roles must not bypass deny rules. Custom role authoring is deferred.

## 4. Discovery and collector trust

- Explicit allowlist of IP ranges, schedules, methods, and rate/impact limits is
  required before active discovery.
- A separate authorized actor approves scope; record who approved what and
  when, execution status, results, and errors.
- Prefer read-only credentials for network inventory/topology.
- Enroll collectors with per-instance identity and narrow site/source scope;
  authenticate and encrypt collector-to-server communication.
- Bound local spool storage, protect it with OS access controls/encryption as
  available, and erase expired queued records under the global retention rule.
- Endpoint agents, if ever introduced, collect only explicitly approved
  telemetry, not unrestricted private content.

## 5. Response action authorization

Each action proposal records proposer, target, source finding, action details,
scope, duration, business justification, exclusions, and expiry.

- Every individual firewall/NAC/network-control change requires a human
  approval before execution.
- Approval is role-based and impact-aware. Recommended baseline: one authorized
  approver for ordinary low-impact action; two distinct approvers for
  high-impact actions; additional restrictions for critical infrastructure.
- The proposer cannot bypass the configured approval requirement.
- Execution uses a separate narrowly scoped integration credential, is
  idempotent, and records the external system's actual response.
- Temporary blocks expire. Permanent blocks require privileged approval and
  justification. Protected critical assets are visible/audited.
- ML output alone cannot execute an action. No action may be reported as
  successful until the target system confirms it.
- Provide rollback or compensation where the integration supports it; disclose
  when rollback is not technically guaranteed.

## 6. Audit integrity

Record authentication success/failure, logout, role/scope changes, discovery
approvals/execution, source and rule configuration, sensitive record access,
exports, alert/incident/evidence changes, response proposals/decisions/results,
retention/purge, break-glass use, and security failures.

Proposed tamper-evidence:

1. Canonicalize audit event fields and assign a strictly ordered sequence.
2. Compute an event hash over the event and previous event hash (or equivalent
   signed batch chain).
3. Protect signing keys separately from the audit database; rotate/version
   keys and define verification.
4. Periodically export a signed checkpoint/stream to an independently
   controlled log/SIEM destination when configured.
5. Provide an integrity verification report and alert on chain gaps or
   mismatch.

Tamper evidence detects alteration; it does not by itself guarantee immutable
storage or prove that an event was truthful. The current audit repository
swallows write errors and is not sufficient for this target.

## 7. Data protection and privacy

- Encrypt client/server, collector/server, and integration connections.
- Encrypt persistent databases, backups, evidence, and collector spool at rest
  using deployment-managed keys.
- Keep secrets out of source, config exports, logs, reports, and desktop
  binaries. Use a secret manager/OS credential store and rotation.
- Apply configurable masking of IP/MAC and other identifiers to restricted
  roles while retaining authorized investigation access.
- Minimize collection; flow metadata is preferred over packet content.
- Treat provider lookup as external disclosure: off by default, per-provider
  approval, exact data disclosure, request history, and egress controls.
- Data residency and local legal requirements must be assessed per deployment;
  no jurisdiction is assumed.
- Apply one finite global retention duration to all stored platform data.
  Purge at expiry with no case/legal-hold exception. Warn and allow authorized
  export beforehand; exports do not extend expiry.
- Audit exports and sensitive data access. Notification payloads should contain
  only minimum necessary details.

## 8. Threat and abuse cases

- Stolen operator credentials → SSO/MFA, least privilege, short sessions,
  anomaly audit, revocation.
- Malicious/compromised collector → mutual identity, narrow scope, signed
  configuration, bounded ingestion, health and revocation.
- False-positive detection → potential-threat language, explainable provenance,
  human review; no automatic control action.
- Incorrect asset/topology inference → source/provenance/confidence, explicit
  unknown state, reviewed conflict resolution.
- Misconfigured discovery → explicit allowlist, schedule, approval, safe limits,
  audit and kill switch.
- Unauthorized action or accidental outage → per-action approvals, distinct
  approvers for high impact, critical-asset exclusions, time-bounded action,
  execution result and rollback where supported.
- Audit/database administrator alters history → hash chaining, key separation,
  external checkpoints, verification.
- Retention deletion misses replicas/indexes → inventory all controlled copies,
  deletion job verification, alert and audit.

## 9. Security validation gates

Before a production pilot: access-control negative tests for every role/scope;
SSO/MFA and break-glass tests; secret scan and dependency review; TLS/config
review; API authorization and input validation tests; collector revocation and
queue-protection tests; response approval bypass tests; audit-chain tamper
tests; retention purge tests across controlled copies; backup encryption and
restore tests; and a documented authorized security assessment.
