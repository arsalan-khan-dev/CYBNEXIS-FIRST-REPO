# Protocol Identity Mapping Matrix

**Design proposal only.** Current collectors use UDP and central ingestion
continues to reject REAL. “Verified” below describes what a future transport
implementation could authenticate; it is not a claim about current code.

| Protocol / attribute | Current producer and meaning | Trust class today | Future verification and policy binding |
|---|---|---|---|
| IPFIX UDP peer address | `IpfixUdpListener` reads the datagram peer address and passes it to the parser | Observed by collector; not cryptographically authenticated at the exporter boundary | Match address to central inventory as a corroborating scope check; require authenticated exporter transport identity or signed message for REAL |
| IPFIX Observation Domain ID | Parsed from IPFIX message header; used with source address for exporter/template state | Asserted by packet sender; not globally unique or proof of device | Bind the expected domain ID to a specific exporter registration and authenticated transport session; reject absent, duplicate or ambiguous binding |
| IPFIX exporter identity field | Current normalization uses exporter IP derived from peer address | Derived from observed network metadata, not a separate device identity | Store a central exporter inventory ID separately from the reported value; do not treat payload name/IP as authoritative |
| IPFIX transport association | Current listener is UDP; no TLS session identity is available to the record | None for exporter authentication | If supported by the exact device and implementation, verify authenticated session peer and bind each decoded message/record to its session. Confirm specification and vendor behavior before selecting TLS/IPsec/device signature. |
| NetFlow v9 UDP peer address | `NetflowV9UdpListener` passes datagram peer address to parser | Observed by collector; not cryptographically authenticated | Match to registered network scope as corroboration; require independently authenticated exporter association for REAL |
| NetFlow v9 Source ID | Parsed from packet header and used with source address for parser state | Asserted by packet sender; scope/process ID, not physical identity | Register allowed Source ID values for a specific physical exporter and authenticated transport peer; reject ambiguity or unexpected change |
| NetFlow v9 transport association | Current listener is UDP | None for exporter authentication | Determine whether device supports a secure tunnel or vendor-specific authenticated transport. Bind its peer identity to records and verify replay/integrity properties. No universal capability is assumed. |
| RFC 5424 source address | UDP sender address returned by the socket | Observed by collector | Compare to approved sender network scope; do not call it authenticated. For TLS/DTLS, map authenticated peer cert to sender registration. |
| RFC 5424 HOSTNAME | Parsed from the message; current code uses it as `exporterIdentity`, falling back to source address if absent | Sender-asserted text; trivially distinct from authenticated transport identity | Treat as a protocol attribute only. Check it against registered names after transport auth; a mismatch rejects or quarantines, never upgrades provenance. |
| RFC 5424 APP-NAME / PROCID / MSGID / STRUCTURED-DATA | Parsed message fields copied into event metadata | Sender-asserted content | Use only as contextual event data; never as identity proof. |
| Syslog transport identity | Current listener accepts UDP and does not receive TLS/DTLS peer credentials | None | A separately implemented RFC 5425 TLS or RFC 6012 DTLS receiver may authenticate a peer if configured to validate sender certificates and map the peer to a registered exporter. Confirm updated cipher requirements and exact device support. |
| Collector certificate | Central TLS endpoint authenticates collector-to-central connection; controllers compare certificate CN to header and configured allowlist | Authenticated collector identity subject to server trust configuration; not exporter identity | Use unique certificate identity/fingerprint/SAN bound centrally to collector, deployment and protocol. Define renewal and revocation checks. |

## Required identity tuple

Future central selection should resolve exactly one active authorization using
the tuple:

```text
organization/deployment
+ authenticated collector certificate identity
+ protocol
+ authenticated exporter transport identity
+ registered exporter inventory ID
+ protocol-specific attributes (IPFIX domain / NetFlow v9 Source ID /
   Syslog sender identity)
+ observed network source scope
```

The transport peer is verified only if the implementation authenticates it.
Peer IP and protocol identifiers remain corroborating observations/claims.
A collector or relay changes the trust question: if it terminates the
authenticated session, its identity is the verified peer unless it provides
and binds a separately verifiable source attestation.

## Standards references

- [RFC 7011 — IPFIX Protocol](https://www.rfc-editor.org/rfc/rfc7011)
- [RFC 3954 — NetFlow v9](https://www.rfc-editor.org/rfc/rfc3954)
- [RFC 5424 — Syslog Protocol](https://www.rfc-editor.org/rfc/rfc5424)
- [RFC 5425 — Syslog over TLS](https://www.rfc-editor.org/rfc/rfc5425)
- [RFC 6012 — Syslog over DTLS](https://www.rfc-editor.org/rfc/rfc6012)
- [RFC 9662 — Secure Syslog cipher-suite updates](https://www.rfc-editor.org/rfc/rfc9662)

Standards do not establish CYBNEXIS implementation support, vendor support,
device identity, source authenticity, or physical-device qualification.
