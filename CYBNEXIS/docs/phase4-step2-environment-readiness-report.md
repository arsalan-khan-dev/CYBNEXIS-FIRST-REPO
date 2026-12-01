# Phase 4 Step 2 Environment Readiness Report

**Date:** 2026-11-23  
**Result:** MariaDB V1-V4 migration/schema validation PASS on the owner-approved
local database. Authorized API readback remains NOT RUN. IPFIX malformed-set
handling, options sequence accounting, state bounds and health counters were
remediated and retested; exporter boot epoch, crash timing and live load
remain unqualified. Phase 4 Step 2 remains PARTIAL.

## Controlled operational validation status

No real physical or virtual exporter was available. A synthetic IPFIX v10
template/data fixture passed loopback UDP, queue, spool and central-mock
checks. The bounded 201-datagram burst ran for 813 ms with 183 queue drops
and 17 successful deliveries; no sustained throughput, CPU or memory capacity
is claimed.

| Check | Result |
|---|---|
| Process-crash write boundary | PASS (simulated orphan `.tmp` quarantine) |
| Restart after completed spool write | PASS (pending `.enc` replayed after listener restart) |
| Central acceptance before ACK delete | PASS (simulated acknowledgment-loss replay/dedup boundary) |
| Corrupt spool record | PASS |
| Logical spool disk limit | PASS |
| Real power-loss/filesystem durability | NOT RUN / BLOCKED |
| Real exporter reboot/process restart | BLOCKED (synthetic reset tests only) |
| Collector health endpoint | PARTIAL (loopback-only JSON; no external alerting) |
| Sustained CPU/memory/load | NOT RUN |
| Real OIDC authorized readback | BLOCKED |

## Real-exporter discovery

Read-only environment discovery on 2026-11-23 found:

- Dell Latitude 7480, Windows 10 Pro 22H2.
- Wi-Fi `192.168.18.0/24`, WSL `172.18.128.0/20`, VirtualBox host-only
  `192.168.56.0/24`.
- WSL `docker-desktop` distribution stopped.
- No identified running VirtualBox VM or virtual appliance.
- No identified physical router/firewall/network exporter.
- No identified nProbe, softflowd, pmacct, packet exporter or exporter
  configuration file.
- No owner-approved test-device inventory or network authorization.

Status: real-exporter compatibility and real `Exporter → UDP collector →
mTLS central → MariaDB` validation are **BLOCKED / NOT RUN**. No network
device was modified and no exporter software was installed or started.

The owner-ready prerequisite is an authorized isolated exporter or virtual
appliance, with its vendor/model/firmware, IPFIX v10/UDP configuration,
exporter IP, Observation Domain, template refresh interval, sampling policy,
boot-epoch/export-time support and approved representative traffic. Collector,
central and MariaDB targets must remain isolated from production data.

## Phase 4 Step 3 NetFlow v9 readiness

NetFlow v9 implementation is now a separate synthetic foundation:

- version 9 header validation;
- template and options-template FlowSet parsing;
- data FlowSet decoding for a bounded standard field subset;
- Source-ID-scoped template and sequence state;
- bounded queues and state eviction;
- dedicated mTLS central route and encrypted spool reuse.

Validation: 42 collector tests passed (37 existing IPFIX/shared + 5 NetFlow),
and the central package passed 77 tests with 7 skips. Real exporter
compatibility and real `Exporter → NetFlow v9 collector → mTLS central →
MariaDB` validation are BLOCKED. No real exporter or authorized appliance is
available. OIDC EVENT_READ remains separately blocked.

Final package evidence:

- Collector: 42 tests, 0 failures/errors/skips, package exit 0.
- Central: 77 tests, 0 failures/errors, 7 skipped, package exit 0.
- The central NetFlow route compiled but has no live mTLS/exporter integration
  test yet.
- No database or retained record was modified for Step 3 validation.

## Queue saturation findings

The original 201-packet burst was repeated and remained stable at 813 ms,
201 received, 183 queue drops and 17 deliveries. This result includes one
template packet plus 200 data packets. Accounting is
`201 received = 18 accepted + 183 rejected`; the 17 successful data deliveries
plus the 183 drops equal 200, while the remaining accepted packet is the
template-only packet.

With queue 32 and two workers, every synthetic packet used the same exporter
and Observation Domain shard, giving an effective active queue high-water of
16. The one-shard producer burst saturated that queue. The central mock was
fast, so slow central I/O was not the cause of this baseline.

Progressive runs:

| Submitted | Pace | Drops | Queue high-water | Successful |
|---|---:|---:|---:|---:|
| 21 | 0 ms | 3 | 16 | 17 |
| 51 | 5 ms | 6 | 16 | 44 |
| 101 | 10 ms | 0 | 2 | 100 |

No queue limit correction was made. Queue 32/workers 2 remains a bounded
configuration; increasing it without owner-approved sizing is not performed.
The 20-data-packet outage test retained 21,207 bytes in encrypted spool,
recovered to zero after central restart and showed no unbounded memory/disk
growth. Real sustained CPU/memory sizing and production exporter pacing remain
NOT RUN/BLOCKED.

## Environment and isolation

The live validation used only loopback traffic and dedicated test material:

| Component | Test setting |
|---|---|
| Central profile | `mtls-test` |
| Central listener | HTTPS `127.0.0.1:57229` |
| Collector listener | UDP `127.0.0.1:53486` |
| Maximum IPFIX datagram | 1400 bytes |
| Deployment identity | `local-ipfix-test` |
| Collector identity | `local-ipfix-test-collector` |
| Exporter allowlist | `127.0.0.1/32` |
| H2 database | Isolated file-backed database, migrated through V4 |
| Test certificate and spool location | Session workspace outside the repository |

No production certificates, private keys, or credentials were used. MariaDB
validation used the owner-confirmed empty password for the dedicated local
development account. No remote exporters, network scanning, or active
response were involved.

## Owner-friendly prerequisite assessment

The initial owner-prerequisite assessment inspected project configuration and
local file/service metadata. Later, the owner-authorized MariaDB V4 validation
used read-only preflight and post-migration queries plus the normal Flyway
startup; no password lookup or credential reset was attempted.

### MariaDB: what is configured

The central service's local `dev` profile uses H2 unless
`CYBNEXIS_DATABASE_URL` is set. To target the isolated XAMPP schema, the
documented connection is:

| Setting | Expected value |
|---|---|
| Database | `cybnexis_local` |
| Host / port | `127.0.0.1` / `3306` |
| Database username | `cybnexis_local` |
| JDBC URL | `jdbc:mysql://127.0.0.1:3306/cybnexis_local?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true&characterEncoding=UTF-8` |
| Environment variables | `CYBNEXIS_DATABASE_URL`, `CYBNEXIS_DATABASE_USERNAME`, `CYBNEXIS_DATABASE_PASSWORD` |

Pool settings are optional: `CYBNEXIS_DATABASE_POOL_MAX` and
`CYBNEXIS_DATABASE_POOL_MIN`. These are central-service settings, not the
desktop application's legacy JDBC settings.

XAMPP is installed under `C:\xampp`. Its `my.ini` specifies port `3306` and
data directory `C:\xampp\mysql\data`; the phpMyAdmin configuration file is
present. The configured data directory contains a `cybnexis_local` folder
with central table files. Read-only preflight and JDBC checks confirmed the
MariaDB server at `127.0.0.1:3306`, the `cybnexis_local` database,
`cybnexis_local@127.0.0.1`, and V1-V3 history. The deployment owner reports
database-scoped `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `CREATE`, `DROP`,
`REFERENCES`, `INDEX`, and `ALTER` privileges with global `USAGE` only. The
grants remain **owner-reported**; the migration process did not change them.

The persistent central-service database variables remain unset. The owner
confirmed the local account uses an empty password; a read-only JDBC test
verified authentication and database selection. For the migration, the fixed
URL, username, and empty password were supplied only to the central-service
child process. The password was not logged or persisted.

With the current `dev` configuration and no `CYBNEXIS_DATABASE_URL`
override, the `dev` profile defaults to in-memory H2. The executed launcher
overrode the datasource with the exact loopback MariaDB URL. A read-only
preflight confirmed server 10.4.32, matched account
`cybnexis_local@127.0.0.1`, database `cybnexis_local`, successful V1-V3,
deployment identity `local-dev`, the expected nine tables, and no partial V4
objects.

The normal Flyway startup validated four migrations and applied V4. Read-only
post-migration checks confirmed V1-V4 success, all seven telemetry columns,
the collector/received-time index, and the provenance CHECK constraint. No
user, grant, password, or other database was changed. The central service's
existing startup check also updated `service_deployment.last_verified_at`.

The root desktop app has a separate legacy configuration in
`src/config.properties`: its default URL names database `cybnexis` on
`localhost:3306`, its username is blank unless configured, and the URL has
`createDatabaseIfNotExist=true`. Its overrides are `CYBNEXIS_DB_URL`,
`CYBNEXIS_DB_USERNAME`, and `CYBNEXIS_DB_PASSWORD`. Do not point that legacy
desktop configuration at `cybnexis_local`; it is not the central-service
database setup.

### Safely verify MariaDB in XAMPP/phpMyAdmin

1. In XAMPP Control Panel, start MySQL only if you are authorized to start
   this local instance. If it fails, stop and inspect the XAMPP log rather
   than changing or deleting data files.
2. Sign in to phpMyAdmin with an account you already administer. Do not paste
   any password into this report or chat.
3. Check whether the schema is listed, or run this read-only query:

   ```sql
   SELECT SCHEMA_NAME
   FROM INFORMATION_SCHEMA.SCHEMATA
   WHERE SCHEMA_NAME = 'cybnexis_local';
   ```

4. If you have database-administrator permission, check only the account
   name/host and its grants (not password metadata):

   ```sql
   SELECT User, Host
   FROM mysql.user
   WHERE User = 'cybnexis_local';

   SHOW GRANTS FOR 'cybnexis_local'@'127.0.0.1';
   ```

   The documented account should be restricted to `cybnexis_local.*`, with
   the documented application/migration privileges (`SELECT`, `INSERT`,
   `UPDATE`, `DELETE`, `CREATE`, `ALTER`, `INDEX`, and `REFERENCES`) only
   there. Do not grant global privileges or use the MariaDB root account for
   the application.
5. If the account exists but its password is genuinely unknown, ask the
   authorized XAMPP/database administrator to rotate only
   `cybnexis_local@127.0.0.1` after confirming the exact account and scope.
   The administrator can run the following in the DBA interface with a
   newly generated password in place of the placeholder:

   ```sql
   ALTER USER 'cybnexis_local'@'127.0.0.1'
       IDENTIFIED BY '<new-unique-password>';
   ```

   This requires administrative permission and will invalidate the old
   password. Coordinate any service using that account, retain its existing
   database-scoped grants, and do not reset MariaDB root. If the account is
   absent, create a dedicated restricted account only after confirming the
   schema and approval. Supply any new password interactively to the service
   process as documented in [local-development-setup.md](./local-development-setup.md);
   never save it in source, a report, command history, or persistent
   user/machine environment.

### OIDC and `EVENT_READ`: what is configured

No live OIDC provider or test reader is configured in the project or current
environment. The central service defaults OIDC to disabled. The desktop
`src/config.properties` explicitly sets OIDC disabled, with issuer, endpoints,
client ID, and audience blank. The relevant OIDC environment variables were
absent from process, user, and machine environment scopes. No external
provider or user directory was queried, so the presence of a test reader at
any provider cannot be determined.

The backend resource-server foundation is implemented: when enabled, it
validates bearer JWT signatures with the configured HTTPS JWK Set, issuer,
audience, expiry, and nonblank subject. The configured role claim (default
`groups`) maps exact CYBNEXIS role names to authorities. `/api/v1/events`
requires `EVENT_READ`, which is granted to `READ_ONLY_AUDITOR`,
`SECURITY_ANALYST`, `NETWORK_ADMIN`, and `PLATFORM_ADMIN`. It does not map
OAuth `scope` values to permissions; a token containing only an
`EVENT_READ` scope is insufficient unless the provider also issues the
configured role claim with an allowed role.

The desktop now connects the existing public-client Authorization Code +
PKCE S256 flow to a **Sign in to Central** status-bar action, shown only when
CENTRAL mode is explicitly requested. It opens the system browser, binds a
loopback callback on `127.0.0.1` with an ephemeral port, validates state,
exchanges the code using the PKCE verifier, validates the ID token and
required token-response fields, and retains tokens only in memory. The UI
provides cancel and sign-out actions. Sign-out immediately clears local
session state and then attempts configured refresh-token revocation in the
background.

After login, the desktop verifies the session through `/api/v1/me`. Central
API calls carry the access token as a Bearer token and are blocked after
session expiry or logout. An authentication failure leaves CENTRAL
unavailable; it does not switch to LEGACY. CENTRAL and OIDC remain disabled
by default, and the existing local CYBNEXIS login is unchanged. No desktop
client secret is used.

Central and desktop OIDC settings are separate:

| Purpose | Settings |
|---|---|
| Central API token validation | `CYBNEXIS_OIDC_ENABLED`, `CYBNEXIS_OIDC_ISSUER_URI`, `CYBNEXIS_OIDC_JWK_SET_URI`, `CYBNEXIS_OIDC_AUDIENCE`, `CYBNEXIS_OIDC_ROLE_CLAIM` |
| Desktop public-client login | `CYBNEXIS_OIDC_DESKTOP_ENABLED`, `CYBNEXIS_OIDC_ISSUER`, `CYBNEXIS_OIDC_AUTHORIZATION_ENDPOINT`, `CYBNEXIS_OIDC_TOKEN_ENDPOINT`, `CYBNEXIS_OIDC_JWK_SET_URI`, `CYBNEXIS_OIDC_CLIENT_ID`, `CYBNEXIS_OIDC_AUDIENCE`, `CYBNEXIS_OIDC_SCOPES`, `CYBNEXIS_OIDC_ROLE_CLAIM`; optional `CYBNEXIS_OIDC_REVOCATION_ENDPOINT` and `CYBNEXIS_OIDC_CALLBACK_TIMEOUT_MS` |
| Desktop central-mode routing | `CYBNEXIS_BACKEND_MODE=CENTRAL`, `CYBNEXIS_CENTRAL_ENABLED=true`, and `CYBNEXIS_CENTRAL_API_URL` |

The desktop routing variables are also absent from process, user, and machine
environment scopes; `src/config.properties` has `backend.mode=LEGACY`,
`central.enabled=false`, and an empty base URL. The OIDC desktop environment
names map to the `oidc.desktop.*` properties listed below, while the central
API server uses its separate `CYBNEXIS_OIDC_*` variables.

Central issuer and JWKS URLs must use HTTPS. The documented API audience is
`cybnexis-central-service` in project documentation and automated tests, but
the deployment owner must confirm the actual provider's access-token
audience. No issuer, endpoints, audience, or desktop client ID is currently
configured. The desktop defaults its scopes to `openid profile
offline_access` and its role claim to `groups`; `offline_access` is only
needed if refresh tokens are desired. A native desktop registration must be
a public client using Authorization Code + PKCE S256 and the
provider-approved loopback callback
`http://127.0.0.1:<ephemeral-port>/cybnexis/callback`; it must not have or
receive a client secret. The owner/provider must confirm support for the
ephemeral loopback port callback.
The equivalent `config.properties` keys use the `oidc.desktop.*` prefix
(`enabled`, `issuer`, `authorization.endpoint`, `token.endpoint`,
`jwk-set-uri`, `client-id`, `audience`, `scopes`, and `role-claim`), with
optional `revocation.endpoint` and `callback.timeout.ms` keys. The desktop
validates the ID token audience against the public desktop client ID. The
configured API audience is requested for the access token and validated by
the central service; OAuth scope alone does not grant `EVENT_READ`.

For `GET /api/v1/events`, the central service validates the **access token**:
signature, issuer, audience, expiry, and nonblank `sub`. The role claim
(default `groups`) must contain exact `READ_ONLY_AUDITOR` in that access
token. The desktop separately reads the configured role claim from the ID
token for its UI role mapping; that is not a substitute for the API access
token claim. An authenticated identity without `EVENT_READ` receives 403;
missing/invalid authentication receives 401.

**Validation evidence is distinct by status:**

- **IMPLEMENTED:** backend resource-server JWT validation, role-to-permission
  mapping, Swing PKCE sign-in/logout action, in-memory session handling,
  Bearer API client, and event read APIs.
- **CONFIGURED:** no provider settings, desktop client registration, or test
  reader are configured in the checked project/environment.
- **EXECUTED / PASS:** automated OIDC tests use isolated synthetic test keys
  and `issuer.example.test`; they cover signature, issuer, audience, expiry,
  subject/expiry presence, role mapping, and insufficient role. Desktop tests
  additionally exercise the test-only PKCE callback/token exchange, state
  rejection, timeout, token-response error handling, session expiry, and
  Bearer attachment. These are automated test evidence only, not a
  provider-backed login.
- **EXECUTED / PASS:** the mTLS collector identity received HTTP 403 from
  `GET /api/v1/events`, demonstrating denial without `EVENT_READ`.
- **NOT RUN / BLOCKED:** live Authorization Code + PKCE, real access-token
  validation, authorized desktop readback, and provider-token 401/403 checks.
  The provider configuration, client registration, and authorized reader are
  outstanding; the desktop integration itself is implemented and tested with
  synthetic-only fixtures.

**Desktop integration verification (2026-11-23):**

| Check | Result |
|---|---|
| Desktop source and test compilation | PASS; JDK 21, `--release 17` |
| OIDC/PKCE harness | PASS; 12 cases |
| Central API client harness | PASS; 11 cases, including Bearer attachment and rejecting redirect-following injected clients |
| Backend-mode harness | PASS; 8 cases, including expired-session and no-fallback checks |
| Full desktop `TestSuite` | PASS; process exit 0; repository DB integration skipped because `CYBNEXIS_RUN_DB_TESTS` was unset |
| Desktop JAR packaging | PASS; process exit 0 |
| Central-service Maven test | PASS; 77 tests, 0 failures/errors, 7 skipped; exit 0 |
| Central-service normal Maven package | PASS; tests enabled, 77 tests, 0 failures/errors, 7 skipped; exit 0 |
| Real-provider login and `EVENT_READ` readback | NOT RUN; owner configuration and reader identity are not available |

The central-service skips were six Docker/Testcontainers tests and the
opt-in MariaDB atomicity test. No stale Surefire reports were used as evidence
for this run.

## Final acceptance-gate audit update

The [final validation report's acceptance matrix](./phase4-step2-final-validation-report.md#final-step-2-acceptance-gate-audit-2026-11-23)
is the consolidated evidence/status source for the Step 2 audit. Key
readiness conclusions:

- The collector has been exercised only with isolated loopback traffic and
  local test certificates/exporters. There is no live deployment evidence;
  it is validated for local controlled integration testing only, not for an
  operational controlled deployment or a claim that IPFIX is a qualified
  supported source.
- Automated tests and local controlled E2E support the implemented parser,
  provenance, mTLS, central persistence, and worker transaction paths, but
  source inspection found malformed Data Sets can partially pass earlier
  records, options-template data records are omitted from sequence counts,
  restart-safe deduplication identity is missing, and template/sequence state
  lacks a global bound.
- After remediation, malformed-set rejection, fixed-length options sequence
  accounting, template/sequence bounds and loopback health counters are
  implemented and covered by 42 passing collector tests. Exporter boot epoch,
  exact crash timing, live restart and operational load remain untested.
- AES-GCM spool encryption and recovery were exercised. Required crash-point
  durability, batch/checksum-matched acknowledgment, and corrupt-spool
  recovery have not been qualified.
- The database investigation continues to identify row ID 1 as the sole
  retained orphan. The generated-key/catch-and-commit cause was corrected
  and transaction failure injection passed against MariaDB; no cleanup or
  record change is authorized. Owner-approved disposition remains required
  by the roadmap.
- OIDC backend validation and desktop PKCE integration are implemented and
  synthetic-test covered. No approved provider, public client registration,
  access-token audience/role assignment, or reader identity is configured.
  Real login and authorized `EVENT_READ` readback are blocked and are explicit
  Step 2 closure gates.
- This audit reran the IPFIX collector suite: 20 tests passed, 0
  failures/errors/skips, exit 0. Central `mvn package` passed with 77 tests,
  0 failures/errors, 7 skipped, exit 0. The central run used H2 for its
  normal tests; the MariaDB opt-in test was skipped and no database was
  accessed during this audit. Previously recorded MariaDB and desktop
  evidence is not represented as a new run.

No separate SRS file was found in the repository; the audit compared the
current roadmap against the product requirements and system architecture.

## Focused desktop OIDC security review

The source review found no confirmed authorization bypass. One concrete
low-severity issue was corrected: the `CentralApiClient` constructor accepting
an injected `HttpClient` now rejects clients configured to follow redirects,
preventing possible Bearer forwarding on a redirect. The default client was
already redirect-disabled; no repository caller injected a redirect-following
client. A regression test covers rejection.

The backend's `/api/v1/me` requires authentication but no event permission;
`/api/v1/events` list/get require `EVENT_READ`. The configured role claim maps
case-sensitively to CYBNEXIS roles. An explicitly assigned
`READ_ONLY_AUDITOR` in the access token receives event-read permission but
not write permissions. OAuth scopes alone do not grant that permission. The
collector has a separate mTLS identity and no `EVENT_READ`; the previously
executed controlled event-read request returned HTTP 403.

**Non-vulnerability UI note:** the central sidebar/admin visibility still
uses the local legacy `AppSession` role rather than OIDC roles. Server-side
permission checks remain authoritative, and the review found no API access
bypass. This can cause inconsistent UI visibility and remains an integration
readiness limitation; no redesign was made.

The review confirmed loopback-only ephemeral callback binding, PKCE S256,
secure state/nonce generation, first-callback-wins handling, HTTPS for remote
central API URLs, redirect rejection, in-memory token storage, sanitized
token-exchange errors, and no explicit token/code/verifier logging or display.
Live provider login, token refresh/revocation, and provider-backed
authorization remain NOT RUN.

OIDC is not needed to run the legacy desktop workflow or a local H2
development smoke test. It is required for real authenticated central API
readback and central-mode identity. Do not turn it on with placeholder
endpoints or a fabricated identity.

### Beginner-friendly next steps

**Already configured / observed**

- XAMPP MariaDB 10.4.32 is reachable at `127.0.0.1:3306`; the selected
  database and matched account were read-only verified.
- Flyway V1-V4 succeeded on `cybnexis_local`; telemetry columns, index, and
  provenance constraint were verified.
- Central service's expected schema/account names and environment variables
  are documented above. Local H2 remains the default without a DB URL.
- Desktop OIDC sign-in/logout integration and fail-closed central routing
  are implemented; OIDC remains disabled and no real provider settings are
  configured.

**Missing / not yet verified**

- Current database-scoped grants were owner-reported and were not
  independently re-audited; no grant changes were made.
- Authorized API readback is NOT RUN.
- The first MariaDB ingestion attempt exposed a generated-key defect. The
  defect was fixed and a subsequent insertion/deduplication test passed; the
  orphan row from the first attempt remains in the database and is documented.
- No issuer, JWKS endpoint, API audience configuration, desktop client
  registration, or real `READ_ONLY_AUDITOR` identity has been confirmed.
- Authorized central API readback is NOT RUN; Step 2 remains PARTIAL.

**Actions for the deployment owner**

1. If central API readback is required now, provide through the approved
   deployment channel (not chat or source files): the trusted HTTPS issuer
   and JWKS URLs; HTTPS authorization and token endpoints; the API audience
   to appear in the access token; the desktop public-client ID; the selected
   role-claim name; and an owner-approved test subject. Confirm that the
   provider issues the exact `READ_ONLY_AUDITOR` role in the **access token**
   (default claim `groups`), and supports the loopback redirect URI
   `http://127.0.0.1:<ephemeral-port>/cybnexis/callback`. Do not provide a
   client secret; the desktop is a public PKCE client.
2. Register the desktop client for Authorization Code + PKCE S256, assign the
   test subject the reader role, and approve the API audience/scopes. No
   `EVENT_READ` OAuth scope is mapped by this service; authorization is based
   on the role claim.
3. Configure the central service's OIDC variables and the desktop's OIDC
   variables separately in their intended process environments. For the
   desktop central route, also set `CYBNEXIS_BACKEND_MODE=CENTRAL`,
   `CYBNEXIS_CENTRAL_ENABLED=true`, and the HTTPS API base URL (loopback HTTP
   only for an explicitly local development server). Never paste passwords,
   secrets, or tokens into chat, reports, command arguments, or source files.
4. With those owner-approved values in place, start the desktop and use
   **Sign in to Central**. Confirm `/api/v1/me` succeeds, then read the
   controlled event through the event list. Confirm the collector-only 403
   and live invalid/expired/missing/insufficient-token outcomes without
   retaining or displaying token material.

**Actions we can safely perform after approval/configuration**

- After the login action and provider settings are ready, perform a real
  desktop Authorization Code + PKCE login, verify a controlled persisted
  event via the desktop event list, and record only sanitized status and
  response evidence.
- Confirm collector-only `COLLECTOR` identity remains denied with HTTP 403;
  verify missing/invalid/expired credentials receive 401 and authenticated
  insufficient roles receive 403. Do not retain token material.
- OIDC is not required for legacy desktop workflows or local H2 development;
  defer these provider-specific gates only if the deployment owner accepts
  that Phase 4 Step 2 remains PARTIAL.
- Update this report and the Phase 4 roadmap with the observed results.

## TLS configuration precedence and findings

Spring Boot only applies `application-mtls-test.yml` when the `mtls-test`
profile is active. The profile-only verification activated `mtls-test` without
any command-line or environment `server.ssl.*` overrides. Process, user, and
machine scopes had no SSL store/auth overrides or Spring config-location
overrides. The profile supplies loopback HTTPS, explicit PKCS12 key/trust
stores, `client-auth: need`, and isolated H2.

The Tomcat startup message was emitted by
`org.apache.tomcat.util.net.NioEndpoint.certificate` for
`https-jsse-nio-127.0.0.1-57439`. `AbstractEndpoint.logCertificate` reports
file-path metadata; Spring Boot's `SslConnectorCustomizer` applies the
configured key and trust stores as in-memory objects. Therefore Tomcat can
log `C:\Users\97ars\.keystore` and `trust store [null]` even though the
profile's stores are effective. The message was investigated, not suppressed.
The served leaf fingerprint matched the configured certificate, including
the expected `localhost` and `127.0.0.1` SANs.

Profile-only HTTPS endpoint results:

- Trusted test client: request reached central and received HTTP 200; the
  controlled collector E2E also delivered and persisted its REAL flow.
- Missing client certificate: rejected with `SSLHandshakeException`.
- Expired test-CA-signed certificate: rejected with `SSLHandshakeException`.
- Rogue certificate with the approved collector CN but a different signing
  CA: rejected with `SSLHandshakeException`.
- Client trusting only the rogue CA: rejected the central server with
  `SSLHandshakeException`.

The collector code requires both PKCS12 stores for HTTPS and initializes
explicit key/trust managers; it does not silently fall back to cleartext.
The central profile enables TLS and requires client authentication. The
standalone wrong-CA probe used the same Java TLS trust-manager mechanism; a
collector instance deliberately configured with a wrong server truststore was
not run. A bare `SSLSocket.startHandshake()` result before application data
was inconclusive; endpoint-level HTTPS requests are the recorded rejection
evidence.

The profile and local setup instructions are in
[application-mtls-test.yml](../central-service/src/main/resources/application-mtls-test.yml)
and [local-development-setup.md](./local-development-setup.md).

## Controlled IPFIX end-to-end result

A synthetic exporter generated an IPFIX v10 template/data pair locally. The
template declared IPv4 source/destination, source/destination ports,
protocol, packet count, and byte count. The listener received the UDP
datagrams, decoded the flow, and sent it through the real collector delivery
client over mTLS.

The persisted flow had:

- `provenance=REAL`;
- collector `local-ipfix-test-collector`;
- exporter `127.0.0.1`;
- Observation Domain 123 and sequence 100;
- source `192.0.2.11:23456`, destination `198.51.100.21:8443`;
- TCP, 14 packets, and 8192 bytes;
- event timestamp `2026-11-22 22:53:52` UTC;
- central received timestamp `2026-11-22 22:53:54.939088` UTC;
- collector ingestion timestamp `2026-11-22 22:53:53.079902` UTC.

In the recovery run, replaying the exact same flow after restarting the
collector left one row for that event identity, and the spool was empty after
the duplicate acknowledgment. A later direct query of the current isolated
`h2\central` snapshot found this REAL record:

| Field | Persisted value |
|---|---|
| Collector / exporter | `local-ipfix-test-collector` / `127.0.0.1` |
| Observation Domain / sequence | `55` / `11` |
| Source / destination | `192.0.2.112:34567` / `198.51.100.112:9443` |
| Transport / packets / bytes | `TCP` / `9` / `2048` |
| Event time | `2026-11-22 23:31:53` |
| Collector ingestion time | `2026-11-22 23:31:53.458329` |
| Central received time | `2026-11-22 23:31:56.976423` |

An approved source (`127.0.0.1`) produced the persisted row. A valid datagram
from unapproved `127.0.0.2` did not create an event. Malformed-version and
oversized (1401 byte) datagrams did not create events. The live test does not
make source-IP filtering cryptographic authentication.

## Spool and process recovery

When the central process became unavailable, the collector wrote one
encrypted `.enc` batch (865 bytes). Plaintext marker checks did not find the
flow address or event marker in the file. The collector was restarted while
the central service was still unavailable; the encrypted entry remained
pending and retries continued. After the central service restarted against
the same H2 database, the collector replayed the event, received the central
acknowledgment, and removed the spool entry.

Recovery of this single event across collector restart is PASS. This was not
a sustained-outage, disk-full, retry-exhaustion, or load test. The central
outage occurred during the validation run; it was not simulated through a
fault-injection harness.

## Database readiness: MariaDB 10.4.32

Persistent process, user, and machine environment variables remain unset:

| Variable | Present |
|---|---|
| `CYBNEXIS_DATABASE_URL` | No |
| `CYBNEXIS_DATABASE_USERNAME` | No |
| `CYBNEXIS_DATABASE_PASSWORD` | No |

The owner-authorized launcher supplied the fixed URL and username plus the
confirmed empty local password only to the central-service child process.
Read-only checks confirmed target database `cybnexis_local`, matched account
`cybnexis_local@127.0.0.1`, and MariaDB 10.4.32. Preflight found V1-V3
successful, deployment `local-dev`, the expected nine tables, and no partial
V4 objects. Normal application startup validated four migrations and applied
V4. Read-only postflight confirmed successful V1-V4 history, all seven V4
columns, the expected collector/received-time index, and provenance CHECK
constraint. No passwords were logged or persisted; no account, grant,
password, or unrelated database was changed.

After migration verification, a controlled live IPFIX test targeted the same
database with Flyway disabled. A valid template/data packet was received and
processed through the existing collector and mTLS central-ingestion path.
Read-only SQL confirmed a `REAL` event and its `PROCESSED` work row. Replaying
the same logical record left exactly one event and one processing row. The
first attempt before the persistence fix left an orphan test row; its
identifiers, status, and limitation are documented in the [MariaDB
compatibility report](./mariadb-10-4-compatibility.md). No manual data cleanup
was performed.

A subsequent read-only JDBC query confirmed row 1 is the only orphan in the
local database at that time (2 events); row 2 is processed. The event matches
the controlled test identity and sequence. Before the correction, failed
generated-ID extraction was caught inside the batch transaction, allowing the
prior insert to commit. The repository transaction correction now has passing
failure-injection evidence on H2 and MariaDB 10.4.32.

The worker's direct self-call also bypassed its transactional proxy. Worker
processing now uses an explicit transaction for detection writes and the paired
processing-state update.

## Phase 4 Step 4 Syslog environment readiness (2026-11-24)

**Status: PARTIAL for implementation; real-device readiness BLOCKED.** The
Syslog tests ran only against loopback UDP and an in-process loopback HTTP
central-service mock, with per-test temporary spool directories. No physical
or virtual device, actual network exporter, deployed central service, MariaDB,
or OIDC provider was configured or contacted. No network device or retained
database record was changed.

There is no owner-provided Syslog device inventory, vendor/model/software
version, authorized source CIDR, isolated test network, or permission to
configure a sender. Real exporter compatibility and device-to-central
persistence are therefore NOT RUN. Before enabling outside loopback, the
deployment owner must supply and approve:

- an RFC 5424/UDP-capable test sender and isolated test network;
- approved source IP/CIDR, destination bind address and UDP port;
- collector and deployment identities, central HTTPS endpoint, client
  certificate/key store and trust store;
- explicit message retention/size policy and authorization for `REAL`
  provenance (source allowlisting is not cryptographic authentication);
- queue/spool limits, local spool filesystem ownership and available capacity;
- health scraping/alert ownership while keeping `/health/syslog` loopback-only.

The current implementation default is disabled, binds to loopback, limits UDP
datagrams to 8192 bytes, uses a 2048-entry bounded queue with four workers,
caps the encrypted spool at 256 MiB by default, and defaults provenance to
`UNKNOWN`. TCP, Syslog-over-TLS, RFC 3164, real TLS handshakes, disk-full,
power-loss durability, real persistence, and authenticated event readback are
not validated. See the [Syslog architecture](./phase4-step4-syslog-architecture.md)
and [Step 4 acceptance matrix](./phase4-step4-syslog-validation-report.md).
processed-state updates; failure rolls those writes back before the retry state
is recorded transactionally. H2 and MariaDB failure-injection regressions
passed.

## Central API retrieval

H2 and MariaDB persistence were verified directly; authorized API readback is
a separate test and remains NOT RUN.
`GET /api/v1/events` requires `EVENT_READ`. A trusted mTLS collector request
to that route returned **403**, confirming that the authenticated
ingestion-only identity is denied read access.

Successful readback is **NOT RUN** because no live OIDC provider or
owner-approved reader identity is configured. The service expects HTTPS
issuer and JWKS URIs, an audience, and a validated token with nonblank `sub`,
expiration, valid signature/issuer/audience, and a role claim (default
`groups`) containing `READ_ONLY_AUDITOR`. The variables are
`CYBNEXIS_OIDC_ENABLED`, `CYBNEXIS_OIDC_ISSUER_URI`,
`CYBNEXIS_OIDC_JWK_SET_URI`, `CYBNEXIS_OIDC_AUDIENCE`, and optional
`CYBNEXIS_OIDC_ROLE_CLAIM`. No token was fabricated and no authorization was
weakened. An authenticated identity lacking `EVENT_READ` is expected to get
403; missing authentication is expected to get 401.

## Readiness decision

| Requirement | Status |
|---|---|
| Valid local IPFIX template/data reception | PASS |
| Exporter allowlist behavior | PASS |
| REAL provenance and metadata persistence | PASS |
| Dedicated mTLS delivery and server certificate validation | PASS |
| Missing/expired/untrusted client certificate rejection | PASS |
| Tomcat TLS log source and effective store explanation | PASS |
| Encrypted spool and collector restart recovery | PASS |
| H2 V1-V4 migration and event persistence | PASS |
| Authenticated collector denied event-read permission | PASS (HTTP 403) |
| API retrieval using an authorized OIDC reader | NOT RUN |
| Local MariaDB port 3306 listener | PASS |
| MariaDB 10.4.32 target/account and read-only JDBC connection | PASS |
| Persistent database environment variables | PASS (unset after validation; target values were scoped to the test process) |
| Effective migration datasource | PASS (`127.0.0.1:3306/cybnexis_local`) |
| Pre-migration V1-V3 history and safety preflight | PASS |
| MariaDB V4 migration and telemetry schema | PASS (normal Flyway startup; postflight verified) |
| Database-scoped grants | PASS (owner-reported; not changed) |
| MariaDB live IPFIX insertion and processing | PASS (one REAL event and one PROCESSED work row in `cybnexis_local`) |
| MariaDB duplicate delivery | PASS (one event and one processing row remained; raw HTTP response body not captured) |
| MariaDB initial failed insertion artifact | FAIL (fixed repository defect; orphan row ID 1 retained without manual cleanup) |
| Read-only investigation of retained row | PASS (row 1 remains the sole orphan; atomicity-run aggregate remained at one orphan) |
| MariaDB ingestion insertion rollback | PASS (injected processing-row failure returned `PERSISTENCE_ERROR`; counts unchanged) |
| MariaDB ingestion retry and deduplication | PASS (retry accepted; replay deduplicated; one event and one processing row) |
| MariaDB worker detection-insert failure | PASS (transaction active; detection absent after rollback; both states retryable; retry completed) |
| MariaDB worker processed-state failure | PASS (detection and partial status update rolled back; both states retryable; retry completed) |
| MariaDB transaction boundary runtime checks | PASS (active transaction observed at insert, detection, processed update, and retry updates) |
| MariaDB event/processing/detection/orphan counts | PASS (before both runs `2/1/0/1`; final `7/6/5/1`) |
| Event/processing-row atomicity correction | PASS (H2 and MariaDB injected-failure, retry, and deduplication tests) |
| Processing worker transaction boundary | PASS (H2 and MariaDB failure injections; no partial state committed) |
| Focused event-processing tests | PASS (7 tests, 0 failures/errors/skips) |
| Full central-service suite | PASS (77 tests, 0 failures/errors; 7 skipped: 6 Docker/Testcontainers tests and the opt-in MariaDB test when disabled) |
| Normal central-service package | PASS (`mvn package`, tests enabled; 77 tests, 0 failures/errors; 7 skipped) |
| MariaDB atomicity integration test | PASS (opt-in `MariaDbEventAtomicityIntegrationTests`: 1 test, 0 failures/errors/skips; Flyway disabled) |
| Docker/Testcontainers integration tests | NOT RUN (6 skipped because Docker was unavailable; these use MySQL 8.4.4, not the local MariaDB) |
| Static review of V4 SQL | PASS; MariaDB execution also passed |
| Targeted H2 migration/persistence/provenance tests | PASS (12 tests; H2 only) |
| Performance/load validation | NOT RUN |

## Regression and build results

- Maven was available at `C:\tools\apache-maven-3.9.9\bin\mvn.cmd` but was not
  on PATH; no Maven wrapper was found. The focused, full-suite, and package
  commands were run using that executable and exited successfully.
- `EventProcessingIntegrationTests`: PASS; 7 tests, 0 failures, 0 errors,
  0 skipped. The new tests verify ingestion rollback/retry/deduplication and
  worker detection rollback with consistent retry state.
- Full central Maven test suite after adding the opt-in MariaDB class: PASS;
  77 tests, 0 failures, 0 errors, 7 skipped (six Docker-dependent
  Testcontainers tests and the opt-in MariaDB test when its flag was unset).
- Normal central Maven package: PASS; all tests enabled, same 77/0/0/7 result;
  executable Spring Boot JAR rebuilt.
- Opt-in `MariaDbEventAtomicityIntegrationTests`: PASS; 1 test, 0 failures,
  0 errors, 0 skipped, exit code 0 against `cybnexis_local` on MariaDB
  10.4.32. The H2 event-processing tests were not pointed at MariaDB because
  their test profile and broad table cleanup are unsafe for the retained data.
- The MariaDB test used `spring.flyway.enabled=false`, queried four successful
  migration-history rows, and checked InnoDB for all telemetry tables. No
  migrations or cleanup were executed.
- Counts (events / processing rows / detections / orphan events): initial
  `2/1/0/1`; after the first focused run `4/3/2/1`; before the expanded run
  `4/3/2/1`; after its detection rollback `6/5/3/1`; after its processed-state
  rollback `7/6/4/1`; final `7/6/5/1`.
- Five uniquely identified test events and their processing/detection rows
  remain in `cybnexis_local`; no safe cleanup strategy was established. The
  original row ID 1 remains the sole orphan. Application startup also updated
  its normal `service_deployment.last_verified_at` field.
- Targeted `H2DatabaseIntegrationTests`, `FlywaySafetyTests`, and
  `TelemetryProvenancePolicyTests`: PASS; 12 tests, 0 failures, 0 errors,
  0 skipped in the prior validation. These runs predate the current
  atomicity correction; H2 is not MariaDB compatibility evidence.
- Collector Maven package: PASS; 20 tests, 0 failures, 0 errors, 0 skipped.
- Desktop deterministic regression suite: PASS. Repository database
  integration test: NOT RUN because `CYBNEXIS_RUN_DB_TESTS` was not enabled.
- Desktop sources/tests compiled with JDK 21 `--release 17`: PASS. Running on
  an actual JDK 17 runtime: NOT RUN (not installed).
- Central JAR: `central-service/target/cybnexis-central-service-0.1.0-SNAPSHOT.jar`;
  rebuilt by the normal package command after the transaction corrections.
- Collector JAR: `ipfix-collector/target/cybnexis-ipfix-collector-0.1.0-SNAPSHOT.jar`.
- Desktop JAR: `build/phase4-step2-final-validation/CYBNEXIS.jar`.

Phase 4 Step 2 is not fully validated. Do not begin NetFlow v9 until the open
items are completed or explicitly accepted by the deployment owner. See the
[updated Phase 4 roadmap](./phase4-implementation-roadmap.md) and
[final validation report](./phase4-step2-final-validation-report.md).
