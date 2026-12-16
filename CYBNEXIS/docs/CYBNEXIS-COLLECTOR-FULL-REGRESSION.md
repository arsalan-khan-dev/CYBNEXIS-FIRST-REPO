# CYBNEXIS Collector Full Regression

**Final result:** PASS

## Full Suite

- Command: `mvn -B test`
- Total: 99
- Passed: 99
- Failed: 0
- Errors: 0
- Skipped: 0

## Suite Breakdown

- Host observer: 3
- Central delivery: 8
- Collector checksum: 6
- Cross-process spool: 6
- Encrypted spool: 16
- Exporter registry: 4
- IPFIX metrics: 1
- IPFIX parser: 12
- IPFIX listener: 6
- Sequence tracker: 7
- NetFlow parser: 11
- NetFlow listener: 5
- Syslog parser: 6
- Syslog listener: 6
- Telemetry provenance: 2

## Remediation

Cross-process spool lock acquisition was extended and randomized retry intervals were added. The previously flakiness-sensitive cases now pass in the clean full run.

No live collector was restarted or deployed.

