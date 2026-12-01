# CYBNEXIS — Batch 15 Packaging and Launcher Verification Report

**Evidence date:** 2026-11-28  
**Environment:** Windows 10 x64, JDK 21.0.12, Maven 3.9.9, Git Bash.

## Package builds

All commands used Maven offline and skipped rerunning tests after the complete
collector regression had passed:

```powershell
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml -DskipTests package
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml -DskipTests -Pnetflow-v9 package
C:\tools\apache-maven-3.9.9\bin\mvn.cmd -o -f E:\CYBNEXIS\CYBNEXIS\ipfix-collector\pom.xml -DskipTests -Psyslog package
```

All three builds succeeded and produced freshly timestamped executable
artifacts:

| Protocol | Artifact | Size |
|---|---|---:|
| IPFIX | `cybnexis-ipfix-collector-0.1.0-SNAPSHOT.jar` | 2,748,300 bytes |
| NetFlow v9 | `cybnexis-ipfix-collector-0.1.0-SNAPSHOT-netflow-v9.jar` | 2,962,822 bytes |
| Syslog | `cybnexis-ipfix-collector-0.1.0-SNAPSHOT-syslog.jar` | 2,962,816 bytes |

## Packaged execution and launcher checks

| Check | Exact execution | Count and result |
|---|---|---|
| Packaged protocol entrypoints | `java -jar <each of the three JARs>` with protocol enabled flag `false` | 3/3 passed; each printed its protocol-specific disabled message and exited 0. No listener started. |
| Windows launcher guard | Invoke `ipfix-collector\scripts\run-netflow-v9.ps1` with enabled=true, first with missing mTLS values and then with an HTTP central URL | 2/2 passed; both cases rejected before Java startup. |
| Linux shell launcher guard | `C:\Program Files\Git\bin\bash.exe --noprofile --norc -c /e/CYBNEXIS/CYBNEXIS/ipfix-collector/scripts/run-netflow-v9.sh`, first missing mTLS values and then HTTP URL | 2/2 passed using Git Bash on Windows (not WSL); both cases rejected before Java startup. |
| Packaged NetFlow downgrade check | `ipfix-collector\scripts\validate-netflow-v9-package.ps1` | 1/1 passed; the freshly packaged artifact rejected loopback HTTP with the expected HTTPS-only diagnostic. No listener or remote endpoint was used. |

**Smoke-check total:** 8 passed, 0 failed, 0 skipped, 0 errors. These checks
were local/simulated validation, not live service deployment.

## Limitations

The launcher checks validate local guards, not Windows/Linux service
installation, process supervision, real certificate loading/rotation, a live
mTLS handshake, or production secret handling. Git Bash validated shell logic
on Windows; it is not evidence from a Linux host. The builds do not qualify
the packages for deployment.

**Result:** Three collector packages built; all available launcher/package
smoke checks passed. Deployment remains NOT QUALIFIED FOR PILOT DEPLOYMENT.
