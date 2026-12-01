# CYBNEXIS Batch 27 — Approved Lab Infrastructure Inventory

**Approved lab inventory:** BLOCKED — no university host or owner-provided
inventory was supplied

| Component | Status | Evidence / next requirement |
|---|---|---|
| Authorized university deployment host | BLOCKED | Only the current workstation was inspectable; its university ownership/authorization is unknown. |
| Approved router, firewall, switch, or virtual appliance | BLOCKED | No device inventory or lab authorization; no scanning or probing performed. |
| Isolated VLAN / test network | BLOCKED | No network diagram, VLAN ID, address plan, or permitted paths provided. |
| Physical telemetry exporter | BLOCKED | No approved device, model, firmware, or export settings identified. |
| OIDC identity provider | BLOCKED | No approved issuer, desktop client registration, audience, or role mapping supplied. |
| Approved database host | BLOCKED | No production host/account identified. Local PostgreSQL 18 service is unapproved and was not queried. |
| MariaDB | BLOCKED | No local process or port 3306 listener observed. Batch 24 findings are historical and require owner-led reassessment. |
| Collector deployment host | BLOCKED | No approved university host. Collector code exists; no collector service/listener is configured. |
| TLS certificates / CA | REQUIRES APPROVAL | No deployment certificates or approved trust anchors identified. |
| Secret management | REQUIRES APPROVAL | No approved secret store or deployment injection mechanism identified. |
| Docker runtime | AVAILABLE (current workstation only) | Docker engine 29.7.2 responds locally; approval for university/lab workloads is unknown. |
| Local PostgreSQL service | REQUIRES APPROVAL | `postgresql-x64-18` runs locally and shares port 5432 with Docker backend; do not use or alter without owner identification and approval. |

This inventory makes no claim that any component is university-provided,
approved, reachable, or suitable for production.
