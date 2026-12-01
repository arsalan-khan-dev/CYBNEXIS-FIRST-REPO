# Certificate Lifecycle and Rotation Guide

This is an operational procedure for an approved deployment. It does not
generate or distribute certificates and does not claim that a live deployment
has completed these steps.

## Issuance and binding

1. The security/PKI owner approves the deployment, protocol permissions,
   collector identity, certificate subject/SAN policy, validity period, and
   renewal lead time.
2. Issue the central server certificate and each collector client certificate
   through the approved CA. Do not use self-signed production identities.
3. Bind each collector CN to its deployment and protocol allowlist. Keep
   private keys in approved protected storage and distribute only through
   controlled provisioning.
4. Provision the central trust store with the approved client trust anchors;
   provision each collector trust store with the central server trust anchors.
5. Record certificate serial/fingerprint, subject, issuer, validity interval,
   deployment, owner, permitted routes, and approval reference in the approved
   external inventory. No such administrative registry is implemented by this
   batch.
6. Validate the complete handshake and negative cases in an isolated
   environment before enabling collector delivery.

## Rotation

1. Obtain owner approval and issue the replacement certificate before the
   current certificate approaches its expiry.
2. During a controlled overlap, deploy the replacement identity and any
   required trust anchors to central and collectors.
3. Validate server hostname, client chain, CN/allowlist binding, deployment
   binding, and all three collector routes.
4. Restart/reload services as required by the deployment method; the current
   application loads TLS material at startup and has no demonstrated
   hot-reload mechanism.
5. Remove the old trust anchor or collector authorization only after
   successful validation, and record approvals, timestamps, serials, test
   results, and rollback actions.

## Replacement, migration, and revocation

- For a lost or compromised key, suspend its collector allowlist entry and
  follow the organization's incident procedure immediately.
- Rotate the credential and remove compromised trust as required. Truststore
  changes generally require a service restart; instantaneous revocation is not
  implemented.
- For source-address changes or collector replacement, preserve the
  certificate-to-deployment/protocol binding and separately re-approve any
  exporter/source registry change. Network source identity is not proven by
  this mTLS channel.
- For deployment migration, issue deployment-scoped identities and validate
  new central deployment context before switching traffic. Do not reuse the
  prior deployment identity by default.
- Maintain an external auditable change record with approver, operator,
  certificate serial/fingerprint, previous/new state, validation evidence,
  rollback, and revocation time.

## Emergency suspension

Use the approved service-management process to remove the affected collector
from the route allowlist and/or remove the compromised trust anchor. Restart
or reload central service if needed, verify the connection is rejected, and
record the incident and evidence. CRL/OCSP-based immediate revocation is not
configured by this batch.
