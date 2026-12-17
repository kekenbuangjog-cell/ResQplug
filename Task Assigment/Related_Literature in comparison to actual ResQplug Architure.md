# Related Literature

## 1. Introduction

ResQPlug is a disaster communication system designed for situations where
conventional infrastructure—cellular towers, internet gateways, and power
grids—is unavailable or degraded. Because such conditions violate the
assumptions of ordinary end-to-end networking, the standards most relevant to
the project come from the Delay-Tolerant Networking (DTN) family. This section
reviews the two foundational DTN specifications—the DTN architecture (RFC 4838)
and the Bundle Protocol Version 7 (RFC 9171)—summarizes the ResQPlug
architecture as actually implemented, and then compares and contrasts the
system against the cited literature.

## 2. Delay-Tolerant Networking (DTN) Standards

### 2.1 DTN Architecture (RFC 4838)

- **Link:** [https://www.rfc-editor.org/rfc/rfc4838](https://www.rfc-editor.org/rfc/rfc4838)

RFC 4838 defines the architectural model for Delay-Tolerant Networking: a
network characterized by long or variable delays, intermittent connectivity,
frequent link partitions, and potentially asymmetric data rates. Instead of
assuming a continuous end-to-end path, the DTN architecture uses
*store-and-forward* messaging: data is packaged into *bundles* that are held in
persistent storage on intermediate nodes and forwarded only when a contact
(opportunistic link) becomes available. The architecture introduces
endpoint-naming independent of network addresses, the *gateway* concept for
interconnecting dissimilar networks, and *custody transfer*, by which a node
accepts responsibility for delivering a bundle on behalf of a sender that has
already moved on [1]. The core insight for this project is that reliability in
such networks is achieved hop-by-hop rather than through any persistent
end-to-end circuit.

### 2.2 Bundle Protocol Version 7 — BPv7 (RFC 9171)

- **Link:** [https://www.rfc-editor.org/rfc/rfc9171](https://www.rfc-editor.org/rfc/rfc9171)

RFC 9171 specifies the wire format of the Bundle Protocol version 7, the
standard implementation of the DTN architecture. A bundle is composed of
CBOR-encoded (Concise Binary Object Representation) blocks: a *primary block*
carrying the protocol version, processing flags, CRC type, source, destination,
and report-to endpoint identifiers (EIDs, written as `dtn://` or `ipn://` URIs),
a creation timestamp, and a lifetime; followed by one or more *payload* and
optional *extension blocks*. BPv7 defines per-block integrity checks (CRC16,
CRC20, or CRC32), fragmentation and reassembly of oversized payloads,
administrative record/status reports for end-to-end accountability, and
canonical serialization rules that guarantee interoperability between
independent implementations [2]. It is a complete, general-purpose messaging
stack designed to run over any underlying link technology.

## 3. ResQPlug Architecture

The ResQPlug system as implemented in this repository follows this structure:

| Layer | Implementation |
|---|---|
| Topology | Android phone ↔ hardware dongle ↔ LoRa mesh; relay capped at 3 hops (`resqplug_unified_node.ino:562` refuses `hop >= 3`) |
| Host transports | Bluetooth SPP and USB-OTG serial at 115200 baud (`model/transport/`) |
| Radio | SX127x transceiver, 433 MHz, +17 dBm transmit power |
| Wire format | Plain-text, pipe-delimited: `[MSG:ID\|FROM_ID\|FROM_NAME\|PRIORITY\|HOPS\|TEXT]`, plus beacon (`BCN`) and emergency (`SOS`) tags |
| Store-and-forward | Firmware offline queue of 8 slots (`TX_QUEUE_SIZE 8`, drop-oldest) plus a non-blocking relay path with 100–300 ms backoff |
| Duplicate suppression | `SeenCache` in the app (18 lines) and an already-seen check in the firmware relay |
| Priority handling | Four levels ordered SOS > EVAC > STATUS > BULLETIN (`Priority` enum) |
| Cloud gateway | Firebase Firestore (`active_devices`) used as an opportunistic bridge to infrastructure when it exists |
| Implementation scale | Packet parser: 99 lines; firmware: 642 lines; measured packet for a 5-character message: ~73 bytes (~68 bytes of overhead) |

Operationally, a message created on the phone is serialized by `MeshEngine`,
delivered to the dongle over Bluetooth or USB-OTG, held in the firmware queue
while no link is available, transmitted over LoRa when a neighbor is heard,
relayed by intermediate nodes until the hop limit or destination is reached,
and deduplicated on arrival. Firebase presence is updated opportunistically
whenever a node has connectivity—functioning as a *gateway* in the sense of
RFC 4838.

## 4. Comparison — Similarities with the Cited Literature

| Aspect | RFC 4838 principle [1] | ResQPlug implementation |
|---|---|---|
| Network assumption | No continuous end-to-end path required | Designed for blackout conditions with intermittent LoRa contacts |
| Store-and-forward | Bundles held in storage, forwarded on contact | 8-slot offline TX queue, drop-oldest, held until a neighbor is heard |
| Hop-by-hop forwarding | Forwarding per contact, not per end-to-end session | Relay of the same packet with an incrementing HOPS field |
| Delay tolerance | Survive long/variable outages | Messages persist across offline periods rather than failing |
| Duplicate suppression | Required when contacts repeat | `SeenCache` + firmware already-seen check |
| Gateway pattern | Interworking between DTN and infrastructure networks | Firestore used as an opportunistic cloud gateway when reachable |
| Constrained links | Architecture must tolerate heterogeneous, poor links | Sized for 433 MHz LoRa at ~0.3–5.5 kbps |

The architectural alignment is genuine: ResQPlug realizes the RFC 4838
*model*—held messages, opportunistic contacts, hop-limited forwarding, and a
gateway to infrastructure—rather than merely borrowing its vocabulary.

## 5. Contrast — Differences from BPv7 (RFC 9171)

| Axis | RFC 9171 (BPv7) [2] | ResQPlug |
|---|---|---|
| Encoding | CBOR binary blocks with canonical rules | Human-readable text delimited by `\|` |
| Addressing | Structured EIDs (`dtn://…`, `ipn://…`) including report-to | Bare string node IDs (`RQP-NODE-…`, `POD-…`) |
| Integrity | CRC16/CRC20/CRC32 per block | None at application layer (LoRa PHY CRC only) |
| Expiry | Lifetime field in the primary block | Hop count only (maximum 3); no time-based expiry |
| Delivery accountability | Status reports / custody concept | Serial-level ACK phone ↔ dongle only |
| Fragmentation | Standard fragmentation and reassembly | Not supported; messages must fit within the LoRa MTU |
| Priority classes | Not part of core BPv7 | Four-level priority queue (an extension beyond both standards) |
| Complexity | Full bundle stack (thousands of lines in reference implementations) | 99-line parser; 642-line firmware |
| Byte efficiency | Compact with `ipn://` EIDs; larger with URI EIDs | ~68 bytes overhead for a short message |

Two nuances deserve honesty. First, byte-efficiency is a trade-off, not a
victory: ResQPlug's text header is larger than a compact binary encoding (and
than BPv7 with short `ipn` EIDs), though it can be *smaller* than BPv7 bundles
carrying full `dtn://` URIs. Second, the missing features—fragmentation,
lifetimes, and status reports—are real capabilities the literature provides
and this system does not.

## 6. Positioning

ResQPlug therefore implements the *architectural principles* of RFC 4838—
store-and-forward delivery, hop-limited relay, duplicate suppression, and
gateway interworking—while deliberately not implementing the *machinery* of
RFC 9171. The custom text format, absence of fragmentation, and reliance on a
hop-count bound instead of lifetimes are conscious simplifications sized for a
433 MHz bandwidth budget, constrained ESP32 hardware, and the debuggability
demanded by a field-deployable student system: a ~100-line parser that can be
inspected on a serial monitor versus a general-purpose bundle stack. In short,
the project trades some byte-efficiency and advanced reliability features for
simplicity, transparency, and suitability to its disaster-link regime, and it
extends both standards with priority-based message scheduling (SOS first) that
neither specification provides.

## References

[1] V. Cerf, S. Burleigh, A. Hooke, L. Torgerson, R. Durst, K. Scott, K. Fall,
and H. Wei, "Delay-Tolerant Networking Architecture," RFC 4838, Internet
Engineering Task Force, Apr. 2007. [Online]. Available:
[https://www.rfc-editor.org/rfc/rfc4838](https://www.rfc-editor.org/rfc/rfc4838)

[2] K. Fall, S. Burleigh, and L. Wood, "Bundle Protocol Version 7," RFC 9171,
Internet Engineering Task Force, Jan. 2022. [Online]. Available:
[https://www.rfc-editor.org/rfc/rfc9171](https://www.rfc-editor.org/rfc/rfc9171)
