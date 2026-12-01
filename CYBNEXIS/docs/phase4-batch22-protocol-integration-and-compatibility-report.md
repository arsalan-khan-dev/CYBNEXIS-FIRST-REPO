# CYBNEXIS Batch 22 — Protocol Integration and Compatibility Report

**Selection outcome:** No protocol can be selected for real integration in
this environment. No approved exporter or device model/firmware was supplied.

| Protocol | Current CYBNEXIS receiver | Stronger real-source path to qualify | Current result |
|---|---|---|---|
| IPFIX | UDP collector; source address checked against configured CIDR; template/data parsing and collector-to-central delivery exist in source. | Investigate RFC 7011 TLS/TCP or DTLS/UDP mutual authentication against the exact exporter model and firmware; bind the verified transport peer to observation-domain and deployment policy. | **BLOCKED.** The current listener does not terminate authenticated exporter TLS/DTLS; no exporter/device/credential available. |
| NetFlow v9 | UDP collector; source ID and source address are metadata/allowlist inputs. | Use an owner-approved per-device IPsec/tunnel or vendor-supported authenticated origin mechanism; verify that the authenticated peer is the device rather than a shared gateway. | **BLOCKED.** Native NetFlow v9 authentication is not assumed; no tunnel or device security configuration exists. |
| Syslog | UDP listener and message parsing. Hostname is payload text. | Qualify mutual-authenticated TLS/TCP, DTLS or signed messages with verified sender identity, replay controls and exact device compatibility. | **BLOCKED.** No secure exporter-facing Syslog listener or signing verification was identified. |

The collector-to-central mTLS path must remain a separate trust boundary. It
does not authenticate an exporter that sent unauthenticated UDP to a collector.

The collector listeners were not running during the inventory. No template,
message, packet, replay fixture or synthetic event was sent to them as
real-world evidence. No network scanning or external device contact was
performed.

The IPFIX allowlist now rejects hostnames and out-of-range prefixes; this is
only configuration hygiene and does not change the protocol compatibility
result. Because no authorized exporter is available, no model, firmware,
transport support, endpoint, template behavior or live telemetry compatibility
can be recorded.
