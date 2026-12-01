# Phase 3 Risk Assessment

**Status:** Design review only.

## Critical risks

| Risk | Impact | Mitigation |
|---|---|---|
| Mixed central/legacy writes | Split-brain data and lost operations | No automatic dual write; choose one adapter per workflow |
| OIDC not implemented | Protected APIs remain unreachable | Keep legacy login and central mode disabled until provider validation |
| Bearer token misuse/storage | Account/session compromise | Memory-only access tokens; OS store for refresh only; no source/log storage |
| Identity mapping mismatch | Wrong incident investigator/audit attribution | Resolve opaque subject through future server mapping; do not coerce legacy IDs |
| Service outage | UI appears stale or data loss | Timeout, stale indicator, mutation disable, bounded retries |
| Automatic mutation retry | Duplicate incident/alert/event writes | No retry without idempotency; require server-supported stable keys |
| Simulation sent as real telemetry | False operational conclusions | Explicit provenance field and prominent UI labels |
| Central API shape drift | Desktop runtime failures | Versioned DTO contract, contract tests, strict enum handling |
| Swing EDT blocking | Frozen UI | `SwingWorker` for all HTTP calls and bounded executors |
| Legacy password persistence | Continued weak/shared authentication | Migrate only after central OIDC and account mapping are approved |
| Database credential leakage | Central database compromise | Central credentials remain server-only; desktop never receives them |
| Permission UI mismatch | Actions shown but denied | Drive UI capability from `/me` and central permissions |
| Refresh/logout failure | Stale valid session | Clear local credentials immediately; remote revocation becomes recovery state |
| JSON dependency/build drift | Desktop package runtime failure | Add and pin an existing maintained library to `lib/` and Ant classpath |

## Reliability risks

- HTTP timeouts must not be reported as API success.
- A 401 can be caused by expiry or provider outage; refresh and login behavior
  must remain distinguishable.
- Central event processing is asynchronous; a successful HTTP acceptance may
  not mean detection processing is complete.
- Central keyset pagination requires stable cursor handling.
- Swing workers need cancellation, shutdown and stale-panel guards.
- Central audit reads are append-only and must not become editable desktop UI.

## Security acceptance gates

Do not enable central desktop mode until:

- HTTPS is used outside loopback development.
- `/me` and permission mappings are tested.
- `state`, `nonce`, issuer, audience and signature validation pass.
- OIDC provider claims exactly map documented CYBNEXIS roles.
- A real desktop login/logout/revocation test passes.
- Sensitive fields/tokens/refresh credentials are absent from logs.
- Central mode cannot read or write the legacy database.
- Service outage and 401/403 behavior is visibly distinct.

## Rollback

Every Phase 3 implementation step must retain a feature flag or direct legacy
implementation. Central mode must be reversible without data migration or
schema cleanup. Central database credentials must remain independent of Swing
configuration.
