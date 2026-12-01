# CYBNEXIS Batch 9 — Exporter Compatibility Matrix

Research snapshot: 2026-11-27. No candidate software was installed or run.
Project status is not a guarantee of CYBNEXIS interoperability; the collector's
supported fields and current transport are the acceptance boundary.

| Candidate | OS / protocol | Genuine exporter or generator? | Install/configuration and resources | License / maintenance evidence | CYBNEXIS compatibility and limitations |
|---|---|---|---|---|---|
| **softflowd** (preferred flow source for virtual lab) | Upstream README says tested on Linux and OpenBSD; preliminary untested Solaris support. Not a Windows-native product. Exports NetFlow v1/v5/v9 and IPFIX (version 10). | Genuine flowmeter: observes packets on an interface or reads PCAP, maintains flow state, emits NetFlow/IPFIX UDP datagrams with templates as appropriate. A PCAP is replay input, not a physical exporter. | C/autotools build; libpcap; optional system xxHash and pthread support. Defaults to 8,192 active flows; upstream manual estimates the flow table at under 800 KB of working data on default settings (not a CYBNEXIS benchmark). For repeatable exports, use live controlled guest traffic; PCAP mode may defer expiry until its flow table fills. | Two-term BSD license with compatibility components retaining their own notices. Upstream repo is active: API showed a commit dated 2026-11-26, but that commit was unverified/unsigned. Latest visible tagged release is v1.1.1; tag freshness and release artifact signatures/checksums require verification before use. | Good candidate for both v9 and IPFIX. CYBNEXIS expects standard address/port/protocol/counter IEs; enterprise fields are skipped by the IPFIX parser. Verify exact templates/IE lengths and that v9 Source ID is stable; do not assume configuration options that upstream does not document. Its bidirectional/aggregation semantics may differ from one-way device records. |
| **YAF (Yet Another Flowmeter)** | Linux/RPM/Debian/Ubuntu and macOS build instructions; exports IPFIX v10 over UDP/TCP/SCTP or writes IPFIX files. No Windows-native build claim in official install guide. | Genuine flow sensor: captures live packets or reads PCAP and generates IPFIX templates/records. | Source build requires compiler/build tools, GLib, libpcap and matching libfixbuf; optional DPI features add dependencies. No official resource figure suitable for this lab was found. | Official license page identifies GPL-2.0. Official docs identify 2.x stable and 3.x prerelease; current official download page's latest visible 3.x tarball is `3.0.0.alpha4` dated 2023-12-21 with published SHA-256. Release freshness must be rechecked; do not treat alpha as stable. | Strong IPFIX candidate and useful cross-check against softflowd. Standard template must contain source/destination IP addresses (IE 8/12 or 27/28); parser can decode ports/protocol/counters/timestamps when present. Enterprise-specific fields are ignored. Current template/event compatibility remains NOT TESTED. |
| **nProbe** (Windows-capable commercial alternative) | Official docs list Windows, BSD, Linux and macOS. Probe mode emits NetFlow v5/v9 or IPFIX; `-V 9` and `-V 10` select v9/IPFIX; UDP is default. | Genuine packet-capture probe; can also collect/relay/proxy. PCAP input is a debug/replay path. | Windows requires capture drivers (Npcap) installed separately per ntop's notes. Requires per-server binary license; hardware/CPU/feature usage is license/resource dependent. Do not assume a free commercial license. | Proprietary per-server license under EULA; paid subscription/license may be required. Official docs publish stable/nightly builds and version comparison. | Easiest Windows-native unified v9/IPFIX candidate if owner accepts commercial licensing and Npcap. Build a minimal `-T` template with fields CYBNEXIS decodes. Confirm v9 Source ID, IPFIX Observation Domain, template refresh and exact IDs in a packet capture. No device compatibility claim. |
| **rsyslog** (preferred Syslog source) | Official installation docs cover Debian/Ubuntu and RHEL/CentOS packages; not proposed as a Windows-native service. `omfwd` sends UDP/TCP/TLS; current CYBNEXIS accepts RFC 5424/UDP only. | Genuine syslog daemon/forwarder for real local OS/application logs; `logger` may create controlled test messages. Does not fabricate network-device logs. | Prefer distribution-signed packages. Configure an explicit RFC 5424 template and `omfwd` UDP target. Configuration validation is available with `rsyslogd -N1`. No vendor resource guarantee was found; light lab load should still be measured. | rsyslog source tree's COPYING is GPL-3.0; the rsyslog documentation site states its documentation is Apache-2.0. Upstream repo/docs show current maintained development. Review package dependencies separately. | Use `RSYSLOG_SyslogRFC5424Format` (not a legacy template) and UDP to 5514. Verify hostname, app, procid, facility, severity, structured data and UTF-8/length handling. `logger` test records prove protocol handling only, not device interoperability. |
| **PowerShell/.NET UDP message sender** (fixture only) | Windows; can send crafted UDP bytes. | Packet generator/test fixture only; not a syslog daemon, exporter, or device. | No external install; a reviewed one-off test harness can format RFC 5424. No tool was created in Batch 9. | Uses built-in platform APIs; any harness needs normal source review and repository license policy. | Useful only for deterministic parser/datagram edge cases. Must never be reported as a real Syslog-source test. |

## CYBNEXIS field/transport checks

- IPFIX listener: UDP 4739 by default. `IpfixParser` normalizes flow only when
  source/destination IPv4 or IPv6 addresses are present; maps standard IDs for
  ports, protocol, packet/byte counts and selected timestamps. It skips
  enterprise fields. The source/destination values are required for an event.
- NetFlow v9 listener: UDP 2055 by default. `NetflowV9Parser` expects
  standard field types for source/destination addresses and supports common
  ports/protocol/counters. Verify Source ID, template/data sequence and
  refresh from actual exporter packets.
- Syslog listener: RFC 5424 over UDP 5514 by default; no TCP/TLS ingress or
  RFC 3164 acceptance is claimed.

## Acquisition and integrity policy

No download/install was made in Batch 9. Before acquisition: use the
project/vendor's official release page or a signed OS package repository;
pin exact version and source; verify a publisher signature where available or
published digest through an independent trusted channel; record the digest,
license and dependency/SBOM inventory; scan packages per organization policy;
and keep all downloaded artifacts in an approved staging directory. Softflowd's
current GitHub commit was explicitly reported as unsigned by GitHub API, so
verify source tag/hash independently and do not treat its commit signature as
verified. YAF's official download page publishes SHA-256 for listed releases.

## Research sources

- [softflowd README](https://github.com/irino/softflowd), [manual](https://github.com/irino/softflowd/blob/master/softflowd.8), [license](https://github.com/irino/softflowd/blob/master/LICENSE), [latest commit API](https://api.github.com/repos/irino/softflowd/commits?per_page=1), and [releases](https://github.com/irino/softflowd/releases)
- [YAF overview/manual](https://tools.netsa.cert.org/yaf/), [install requirements](https://tools.netsa.cert.org/yaf/install.html), [license](https://tools.netsa.cert.org/yaf/license.html), and [download/checksum list](https://tools.netsa.cert.org/yaf/download.html)
- [nProbe OS/licensing](https://www.ntop.org/guides/nprobe/introduction.html), [modes](https://www.ntop.org/guides/nprobe/configurations.html), [formats/options](https://www.ntop.org/guides/nprobe/cli_options.html)
- [rsyslog install](https://docs.rsyslog.com/doc/getting_started/installation.html), [forwarding](https://docs.rsyslog.com/doc/configuration/modules/omfwd.html), [RFC 5424 template](https://docs.rsyslog.com/doc/reference/templates/templates-reserved-names.html), [source/license](https://github.com/rsyslog/rsyslog)
