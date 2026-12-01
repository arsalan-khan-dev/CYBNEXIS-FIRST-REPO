# Batch 14 Security Regression Evidence

## Execution status

**Focused tests PASS; full suite NOT RUN.** The workspace has JDK 21 but no
`mvn` command and no Maven Wrapper. All central and collector production/test
sources compiled against cached dependencies, then the focused security
classes ran through the cached JUnit Platform launcher: **28 passed, 0 failed,
0 skipped**. No dependency installation was attempted. Full Maven regression
and package tests remain required before acceptance.

## Automated coverage added or retained

| Security case | Test evidence | Status |
|---|---|---|
| Valid trusted client certificate | Collector HTTPS fixture/test validates successful delivery using a test CA, client identity, and server certificate. | PASS (focused tests) |
| Missing client identity | Collector client rejects a key store with no private client identity. | PASS (focused tests) |
| Untrusted certificate | mTLS fixture rejects an untrusted client before the request handler is reached. | PASS (focused tests) |
| Expired certificate | Collector client rejects expired client identity; all three central controller tests reject expired route certificates. | PASS (focused tests) |
| Wrong collector identity | IPFIX, NetFlow v9, and Syslog route tests reject CN/header mismatches. | PASS (focused tests) |
| Wrong deployment identity | IPFIX, NetFlow v9, and Syslog route tests reject deployment mismatch. | PASS (focused tests) |
| Unauthorized protocol access | Existing route tests reject foreign source/event types; central controllers check protocol-specific allowlists. | PASS (focused route tests) |
| TLS disabled in production | Central TLS environment post-processor test asserts startup validation failure. | PASS (focused tests) |
| Invalid trust/key store | Central startup validator tests invalid store inputs; collector client checks absent/unreadable/invalid material. | PASS (focused tests) |
| Insecure downgrade | Collector rejects HTTP URLs and verifies HTTPS redirects are not followed to HTTP. | PASS (focused tests) |
| HTTP to protected production routes | Production TLS listener uses HTTPS only with `client-auth=need`; no secondary HTTP connector exists in configuration. | Config/source review; live test not run |
| Development/test compatibility | Central validator tests explicit `dev`/`test` profile exemptions; existing test profile sets TLS off. | PASS (focused tests) |

## Required commands when Maven is available

From `central-service`:

```powershell
mvn -Dtest=ProductionTlsEnvironmentPostProcessorTest,CollectorIpfixControllerTest,CollectorNetflowV9ControllerTest,CollectorSyslogControllerTest test
mvn test
```

From `ipfix-collector`:

```powershell
mvn -Dtest=CentralIngestionClientTest,IpfixUdpListenerTest,NetflowV9UdpListenerTest,SyslogUdpListenerTest test
mvn test
mvn package
mvn -Pnetflow-v9 package
mvn -Psyslog package
```

Then run the NetFlow package validation script with its isolated environment.
Do not point any test at the unapproved MariaDB service.

## Limits

Generated test certificates validate code paths only. They are not production
credentials and provide no evidence that a deployed PKI, DNS name, truststore,
proxy, firewall, service manager, certificate revocation policy, or exporter
is configured correctly.
