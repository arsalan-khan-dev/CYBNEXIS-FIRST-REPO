# CYBNEXIS Batch 26 — Desktop Central Readback Report

**Artifact:** `dist/CYBNEXIS.jar`  
**Startup mode:** CENTRAL-only  
**Authenticated readback:** NOT AVAILABLE

## Runtime observation

The rebuilt JAR was launched through the desktop UI. It displayed a window
titled `Central Mode Unavailable`; the dialog was dismissed and the main
window remained open. The computer-use accessibility interface exposed only
limited window information and screenshot capture failed, so the exact
`CENTRAL - UNAVAILABLE` label inside the main content could not be visually
confirmed.

Source and Batch 25 tests/package inspection establish that the launcher is
central-only, has no packaged local MariaDB URL, and does not restore LEGACY
fallback. The JAR has no approved API or OIDC configuration on this host.
No authenticated `/api/v1/me`, events, alerts, incidents, or audit readback
was performed. No local simulation or fixture was presented as real telemetry.

## Qualification checks

| Requirement | Result |
|---|---|
| CENTRAL-only startup | VERIFIED by prior source/package checks and Batch 26 launch |
| Local MariaDB initialization / LEGACY fallback | ABSENT in prior source/package checks |
| Missing central configuration visibly fails closed | Warning window observed; exact main-panel label not visually verified |
| OIDC authentication and `/api/v1/me` identity | BLOCKED; no provider configuration |
| Central event/alert/incident readback | NOT RUN |
| Provenance/source display from a real exporter | NOT RUN |
| Local simulation labeled REAL | No such readback occurred; genuine telemetry is not accepted |

The only observed central service is the local `dev` service. Its ready
database status is not proof of production or MariaDB connectivity. Desktop
authenticated readback requires an approved central endpoint, OIDC provider,
and compatible TLS ingress design.
