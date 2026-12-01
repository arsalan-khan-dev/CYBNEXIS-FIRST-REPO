# CYBNEXIS Batch 27 — Exact Deployment Execution Plan

**Execution status:** NOT STARTED — no approved university host or
infrastructure is available  
**Provenance rule:** Keep telemetry `UNKNOWN` or `SIMULATION`; never set
`REAL` for current UDP collectors.

## Gate 0 — Obtain authorization and inventory

Obtain written approval for the university host, VLAN, permitted network
paths/ports, exporter and harmless test traffic, database access, identity
provider, certificates, secret manager, maintenance window, and rollback
owner. Record host OS/build, CPU/RAM, disk, Java, build tools, virtualization,
database/services, listeners, and routing on that host before deployment.
Do not scan other university networks.

## Gate 1 — Qualify the host

- Require Java 21 for the central service and collectors; the desktop source
  targets Java 17 and can run on a supported Java 17/21 runtime.
- Install only university-approved Ant/Maven versions if authorized. The
  current workstation has Java 21 but no Ant/Maven/Gradle on PATH.
- Check free disk, memory, port conflicts, and approved runtime. Do not
  assume the current workstation's Docker or virtual adapters are approved.

## Gate 2 — Build in an isolated workspace

Use an approved source revision and a fresh isolated checkout. The root Ant
`init` target depends on `clean` and deletes `build` and `dist`; do not run it
in a workspace containing artifacts that must be preserved.

After Ant and Maven are approved and available, run:

```powershell
ant -f build.xml test jar
mvn -f central-service\pom.xml verify
mvn -f ipfix-collector\pom.xml verify
mvn -f ipfix-collector\pom.xml -Pnetflow-v9 verify
mvn -f ipfix-collector\pom.xml -Psyslog verify
```

Review all failures/skips. Do not interpret H2 or Docker-backed test success
as qualification of the approved MariaDB deployment.

## Gate 3 — Provision dependencies

1. Owner provisions the production database, runtime/migration identities,
   least-privilege grants, identity-verified TLS, backup/restore, and
   rollback.
2. Owner provisions TLS certificates/trust anchors and secret-store bindings.
   Never place secret values in source, shell history, desktop JAR, or reports.
3. Owner provides the approved OIDC issuer, client ID, audience, scopes, role
   claims, and logout policy. Register a public client with PKCE; no secret.
4. Resolve the production listener's mandatory client-certificate requirement
   for the desktop through an approved architecture. Do not weaken TLS or
   collector mTLS.

## Gate 4 — Deploy central and collectors

- Start the central JAR under the `prod` profile using the approved service
  manager and secret injection. Confirm HTTPS chain/hostname, mandatory
  collector mTLS, database readiness, and sanitized logs.
- Configure collector IDs, deployment ID, central HTTPS URL, PKCS#12 client
  identity, central truststore, encrypted spool key, and bounded queue/spool
  settings through the approved secret/configuration mechanism.
- Enable only explicitly approved collector listeners and firewall paths.
  Current UDP listener configurations do not authenticate exporters and
  cannot accept `REAL`.

## Gate 5 — Onboard and accept genuine telemetry

Only after exporter authentication is implemented and approved: enroll the
physical exporter, authorize harmless test traffic, verify exporter
identity, deliver through separate collector mTLS, persist the exact event
with source/protocol evidence, verify detection and alert, authenticate the
desktop with OIDC, and read back the same event/alert. Test expiry, revocation,
restart, retry, duplicate delivery, outage recovery, and backup/restore.

Stop and roll back on identity/TLS failure, unexpected listener exposure,
database privilege mismatch, or inability to reconcile event counts. No gate
was executed in Batch 27.
