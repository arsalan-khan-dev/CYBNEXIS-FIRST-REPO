# CYBNEXIS — Batch 15 Desktop Regression Report

**Evidence date:** 2026-11-28  
**Environment:** Windows 10 x64, Oracle JDK 21.0.12; Ant unavailable.

## Compile and suite execution

The repository's Ant `init` target depends on `clean` and deletes existing
`build` and `dist` directories. To preserve those artifacts, Ant was not run.
All desktop source and test Java files were compiled to a unique temporary
directory instead:

```powershell
javac --release 17 -encoding UTF-8 -cp "E:\CYBNEXIS\CYBNEXIS\lib\*" -d "<temporary-output>" <142 Java files>
java "-Dfile.encoding=UTF-8" -cp "<temporary-output>;E:\CYBNEXIS\CYBNEXIS\src;E:\CYBNEXIS\CYBNEXIS;E:\CYBNEXIS\CYBNEXIS\lib\*" com.cybnexis.TestSuite
```

Compilation succeeded for 142 Java source/test files. `TestSuite` exited 0;
all 15 configured groups completed. The runner does not provide one aggregate
test count. Counts it did print were: DSA stability 90,067 assertions;
detection logic 38; detection reliability 20; password hash 8; user service
14; incident service 19; forensics 10; central API client 11 cases; OIDC/PKCE
12 cases; backend mode 8 cases. DTO adapter, central incident, alert, event/
audit, and event-detail panel groups passed without printing counts. No total
has been inferred from heterogeneous assertion/case counters.

The database integration group reported
`Repository integration tests skipped (CYBNEXIS_RUN_DB_TESTS is not enabled)`.
The environment variable was left unset; no database URL or credential was
used and no MariaDB service was accessed.

## Covered behavior and limits

The suite covered desktop central/legacy routing, OIDC/PKCE, central API
client handling, DTO adaptation, alert/incident/event/audit services, backend
mode and the event detail panel. It is local automated regression evidence,
not a provider-backed OIDC test, live central readback, or full production UI
qualification. Expected fault-injection tests emitted warning/error logs but
completed successfully.

**Result:** Desktop compile and configured TestSuite PASS. DB integration and
live service scenarios remain unrun. Deployment remains NOT QUALIFIED FOR
PILOT DEPLOYMENT.
