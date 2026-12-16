# CYBNEXIS Deployment and Rollback Guide

## Live Batch 34 Runtime

- Central: `127.0.0.1:8445`
- JAR: `CYBNEXIS\central-service\target\cybnexis-central-service-0.1.0-SNAPSHOT.jar`
- PID: `42704`
- SHA-256: `2B915F0D085FF63B987BEFD6FABCA4B83674497654F9A9666C33B1896A635352`
- MySQL: `127.0.0.1:3306/cybnexis_local`
- Keycloak: `127.0.0.1:8443`

## Pre-Deployment Gate

1. Confirm the live JAR PID and SHA-256.
2. Confirm ready health and loopback binding.
3. Confirm Batch 33 or a newer valid SQL backup and SHA-256.
4. Confirm rollback JAR and companion classpath checksums.
5. Confirm staged JAR checksum.
6. Confirm MySQL, Keycloak, Syslog and Host Observer PIDs/listeners.
7. Abort on mismatch or unavailable prerequisite.

Do not restart MySQL, Keycloak, collector or observer as part of a Central-only cutover.

## Deployment

1. Archive the live Central JAR.
2. Gracefully stop only Central on `127.0.0.1:8445`.
3. Copy only the checksum-matching staged fat JAR.
4. Start with JDK 21, the approved `central-home.yml`, HTTPS keystore/truststore, OIDC environment, and loopback binding.
5. Verify health, MySQL, Flyway, OIDC, RBAC, telemetry counts, and staged JAR identity.
6. Do not add alerts/incidents or modify existing telemetry except for explicitly approved isolated fixtures.

## Rollback

If startup, health, security, database, or artifact acceptance fails:

1. Stop only the new Central PID.
2. Restore the exact thin rollback JAR.
3. Start it in classpath mode with:
   `C:\Tools\cybnexis-home-deploy\central-cp.txt`
4. Restore the approved home YAML/environment configuration.
5. Verify HTTP 200 ready and database UP on `127.0.0.1:8445`.
6. Verify telemetry rows, provenance distribution, alerts and incidents are unchanged.

Rollback artifacts:

- JAR: `C:\Tools\cybnexis-home-deploy\backups\cybnexis-central-service-0.1.0-SNAPSHOT.pre-detection.jar`
- JAR SHA-256: `5F5E23CC5D2806E7EDC21681929E5A0CAF5A75C6A5F8ADC1986BC28BDE88B3DB`
- Classpath SHA-256: `A8076D122CBBCE7940A7DDB59592BE5D6490D012E0A807605FD2110A97CD2DD7`

## Safety Restrictions

- Preserve UNKNOWN provenance.
- Never fabricate REAL provenance.
- Never disable TLS, OIDC, RBAC or loopback binding.
- Never truncate/reset the home database.
- Never restore historical SQL over the current database.
- Never expose the services to public interfaces.
