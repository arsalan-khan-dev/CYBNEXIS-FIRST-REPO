# CYBNEXIS Batch 23 — Desktop Compilation and Regression Report

**Result:** PASS, with the explicitly gated database integration test skipped  
**Date:** 2026-11-29

## Compilation blocker and fix

`UserServiceTest.java` passed a `String` to `HashUtil.hashPassword`, whose
one-argument production overload accepts `char[]`. The test fixture now calls
`"existing administrator passphrase".toCharArray()` at that call site.

This is a test-only type correction. No authentication behavior, password
migration rules, assertions, or production source were weakened or changed.
See [UserServiceTest.java](../test/com/cybnexis/service/UserServiceTest.java)
and [HashUtil.java](../src/com/cybnexis/util/HashUtil.java).

## Build and suite execution

- Compiled every Java source under `src` and `test` with JDK 21.0.12 using
  `javac --release 17`, the project's local `lib` dependencies, and a
  temporary output directory.
- Copied the runtime `config.properties` resource to that temporary output.
- Ran `com.cybnexis.TestSuite` with headless AWT enabled.
- Compile and TestSuite both exited with code 0.
- Removed no project data; the exact temporary compile output was removed
  after verification.

## Current TestSuite results

The suite reported successful execution for:

- DSA stability (90,067 assertions)
- Detection logic (38 assertions)
- Detection engine reliability (20 assertions)
- Password hash (9 assertions)
- CSV export security
- User service/password migration (17 assertions)
- Incident service (19 assertions)
- Forensics stability (10 assertions)
- Desktop central API client (11 cases)
- Desktop OIDC/PKCE (12 cases)
- Desktop central DTO adapter
- Central incident, alert, event and audit service adapters
- Backend mode (9 cases)
- Dashboard panel (2 cases)
- Desktop event detail panel

`RepositoryIntegrationTest` was **skipped** because
`CYBNEXIS_RUN_DB_TESTS` was not enabled. Its guarded isolated-database
integration was not redirected to the retained `cybnexis` schema. No live
central service or production database readback is claimed by this suite.

## Security-specific regression status

| Area | Result |
|---|---|
| Password hashing and user-service authentication/migration tests | **PASS** |
| CSV formula/negative-number export checks | **PASS** |
| CENTRAL backend selection and simulation isolation | **PASS** |
| OIDC/PKCE and central API client tests | **PASS** |
| Full source and test compilation | **PASS** |
| Database-backed repository integration | **SKIPPED**, explicitly gated |
| Genuine central event/alert/incident retrieval | **NOT RUN**; no authorized configured central deployment |

No tests were disabled or weakened to obtain a passing result.
