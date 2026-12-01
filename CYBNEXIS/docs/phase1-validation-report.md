# CYBNEXIS Phase 1 Validation Report

Status date: 2026-11-22

## Release recommendation

**NOT READY**

Mandatory interactive Swing workflows were not executed successfully. Compilation, packaging, deterministic tests, and real MariaDB-compatible repository integration are not substitutes for desktop end-to-end evidence.

## Evidence summary

| Gate | Status | Evidence |
|---|---|---|
| Java source compilation | Passed | Java 21 `javac` compiled all source and test files with Java 17 source/target compatibility. |
| DSA tests | Passed | 90,067 assertions passed. |
| Detection logic tests | Passed | 38 assertions passed. |
| Detection engine tests | Passed | 20 assertions passed. |
| Password tests | Passed | 8 assertions passed. |
| User service tests | Passed | 14 assertions passed. |
| Incident service tests | Passed | 19 assertions passed. |
| Forensics tests | Passed | 10 assertions passed. |
| MariaDB 13.0.2 repository integration | Passed | 17 assertions passed against a disposable isolated database. |
| Oracle MySQL 8.4 integration | Not tested | No Oracle MySQL 8.4 instance was available. |
| Desktop Swing workflows | Blocked | Windows accessibility exposed no Swing field elements and the desktop backend could not capture a usable screenshot or safely route keyboard input. |
| JAR packaging | Passed | Clean JAR contains the application class, configuration, and SQL schema. |

## Independent packaged application launch

The JAR was launched independently with:

```powershell
javaw.exe -jar E:\CYBNEXIS\CYBNEXIS\dist\CYBNEXIS.jar
```

Using a temporary test environment, the application opened the exact window
`CYBNEXIS — Initial Administrator Setup`. No account was created and no form
was submitted because desktop automation could not safely route text into the
Swing fields.

## MariaDB integration

Tests ran against MariaDB 13.0.2 using:

- Database: `cybnexis_test`
- Dedicated test account: `cybnexis_test`
- JDBC URL: `jdbc:mysql://127.0.0.1:3306/cybnexis_test?serverTimezone=UTC&sslMode=DISABLED&createDatabaseIfNotExist=false`

The suite validated schema initialization, user/authentication persistence, event and detection persistence, alerts, incidents, incident-alert linking, evidence, audit records, uniqueness constraints, rollback, and concurrent initial-administrator behavior.

The disposable database and account were removed after testing.

## Desktop E2E blocker

The packaged JAR launched independently using `javaw.exe` and opened `CYBNEXIS — Initial Administrator Setup`. The desktop automation backend could identify only the Java window and title bar:

- Swing field controls were not exposed in the accessibility tree.
- Screenshot capture was unavailable for the Java process.
- Keyboard input could not be routed to an exposed field element.
- No workflow involving credential entry or form submission was successfully executed.

This is a validation-tool limitation, not evidence that the Swing UI passed or failed.

## Manual desktop procedure

Use a disposable database and account.

```powershell
cd E:\CYBNEXIS\CYBNEXIS
$env:CYBNEXIS_DB_URL="jdbc:mysql://127.0.0.1:3306/cybnexis_test?serverTimezone=UTC&sslMode=DISABLED&createDatabaseIfNotExist=false"
$env:CYBNEXIS_DB_USERNAME="cybnexis_test"
$env:CYBNEXIS_DB_PASSWORD="<isolated-test-password>"
java -jar dist\CYBNEXIS.jar
```

Execute and record results for:

1. First-run administrator provisioning.
2. Valid and invalid administrator login.
3. Logout.
4. Analyst role restrictions.
5. Dashboard loading.
6. Simulation event generation.
7. Detection and alert presentation.
8. Incident create/view/update/link.
9. Evidence registration and integrity verification.
10. Invalid and valid blocklist IP inputs.
11. Database stop and restart.
12. Graceful application shutdown.

For each workflow, record preconditions, exact steps, expected result, actual result, pass/fail/block status, screenshots/log lines, and defects.

## Clean build

```powershell
cd E:\CYBNEXIS\CYBNEXIS
Remove-Item build,dist -Recurse -Force
New-Item -ItemType Directory build\classes,dist,evidence,reports -Force
$sources = Get-ChildItem src -Recurse -Filter *.java | ForEach-Object FullName
$classpath = (Get-ChildItem lib -Filter *.jar | ForEach-Object FullName) -join ';'
javac -encoding UTF-8 -source 17 -target 17 -cp $classpath -d build\classes $sources
Copy-Item src\config.properties build\classes\config.properties
New-Item -ItemType Directory build\classes\sql -Force
Copy-Item sql\schema.sql build\classes\sql\schema.sql
jar cfm dist\CYBNEXIS.jar dist\manifest.txt -C build\classes .
```

Note: Apache Ant was not available, so no `ant` command is claimed as passed.

The clean rebuild was executed successfully. The JAR was verified to contain:

- `com/cybnexis/AppLauncher.class`
- `config.properties`
- `sql/schema.sql`
