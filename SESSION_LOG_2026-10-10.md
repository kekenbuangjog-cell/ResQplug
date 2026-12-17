# ResQPlug — Session Log, 2026-10-10

The day the mesh stopped being theoretical.

Companion to [`LORA_RA02_ESP32_TROUBLESHOOTING_LOG.md`](LORA_RA02_ESP32_TROUBLESHOOTING_LOG.md),
which covers the Ra-02 #1 fault hunt ending 2026-10-07.

---

## Table of Contents

1. [Session Profile](#1-session-profile)
2. [Starting Position](#2-starting-position)
3. [Chronological Work](#3-chronological-work)
4. [Key Findings](#4-key-findings)
5. [Firmware Fixes](#5-firmware-fixes)
6. [Evidence Archive](#6-evidence-archive)
7. [Decisions Taken](#7-decisions-taken)
8. [What Passed](#8-what-passed)
9. [Outstanding Work](#9-outstanding-work)
10. [Lessons Learned](#10-lessons-learned)

---

## 1. Session Profile

| | |
|---|---|
| **Date** | 2026-10-10 |
| **Objective** | Fix and prove `unified_node0.2` end-to-end on real hardware |
| **Outcome** | ✅ complete — every gate green |
| **Commits** | `702479c` → `b19928c` → `6dbda22` |

### Hardware on the desk

| | Node 1 | Node 2 |
|---|---|---|
| Module | Ra-02 **#1** | Ra-02 **#2** |
| ESP32 MAC | `20:e7:c8:a7:a0:c0` | `6c:c8:40:05:7b:20` |
| Dongle ID | `POD-C8E720` | `POD-40C86C` |
| Bluetooth | `ResQPlug-POD-C8E720` | `ResQPlug-POD-40C86C` |
| **COM port** | **COM4** | **COM3** |
| Role | base station | peer |
| History | unsoldered pins → fixed 2026-10-07 | never diagnosed before today |

> ⚠ **COM5 is on the machine but responds to no ESP32 tooling.** It is not a
> Node. `esptool read-mac` fails on it. Ignore it.

### Naming note

Earlier notes call the proven module **"module 2"** and the failed one
**"module 1"**. Those labels came from the order they were examined and do not
match conversation order. **This log uses Node 1 / Node 2 throughout**, tying
the name to the ESP32 the module is wired to.

---

## 2. Starting Position

At the start of the session:

| | State |
|---|---|
| Ra-02 #1 / Node 1 | T3, T6, T7 all PASS — proven 2026-10-07 |
| Ra-02 #2 / Node 2 | **never powered**, never soldered-checked |
| `unified_node0.2` | compiles, but **4 real bugs** unfixed |
| Packet between two ESP32s | **never proven** |
| Phone message over radio | **never proven** |
| Mesh relay | code existed, **never tested** |
| APK vs real hardware | **never tested** |
| App architecture | monolithic, violating the MVP blueprint |

Nothing in either kit had ever covered **receiving**. T1–T7 only ever prove one
board talking to its own chip.

---

## 3. Chronological Work

### Step 1 — Research: what does `unified_node0.2` actually do?

Read the firmware and the app before touching anything. Found the messaging
architecture was already complete end-to-end:

| Layer | Status |
|---|---|
| App builds packets | ✅ `SimulationEngine.kt:541-546` |
| App parses `[RX:…]` | ✅ `SimulationEngine.kt:201` gates on the prefix |
| App dedups by msgId | ✅ `:258` |
| App filters own echo | ✅ `:257` |
| Firmware TX over LoRa | ✅ |
| Firmware RX → phone | ✅ `:204-210` mirrors to USB *and* Bluetooth |
| **Radio settings match?** | ✅ both use SF7 / BW125 / CR4/5 / sync `0x12` |

The gap was never the architecture. It was **four bugs and one unproven module**.

### Step 2 — Four firmware bugs found and fixed

Written, compiled against 4 targets, all PASS. See [§5](#5-firmware-fixes).

### Step 3 — Node 1 flashed: production baseline PASS

First time the real firmware ran on real hardware.

```
[LORA]: Probe 1 (Standard CS) Reg 0x42 = 0x12
[LORA]: 🎉 SX1278 Radio Initialized Successfully at 433.00 MHz (+17 dBm)!
   [ DONGLE ID   ]: POD-C8E720
   [ BLUETOOTH   ]: ResQPlug-POD-C8E720 (SPP READY)
   [ LORA RADIO  ]: ONLINE @ 433.00 MHz (+17 dBm PA)
```

Probe 1 succeeded first try → **NSS on GPIO 17 confirmed on the library path**,
not just bit-bang.

### Step 4 — Ra-02 #2 Test E (meter) PASS

The single diagnostic that found Ra-02 #1's root cause, run first on #2 because
it is the cheapest decisive check.

| Pin | Ra-02 #1 (in breadboard) | **Ra-02 #2 (standalone)** |
|---|---|---|
| 3.3V | `345` | **`447`** |
| RESET | `527` | **`755`** |
| NSS | `533` | **`742`** |
| MOSI | `503` | **`742`** |
| MISO | `502` | **`742`** |
| SCK | `505` | **`742`** |
| GND ×4 | `001` | **`000`** |

**6/6 connected.** No `1` (open). No `000` on a signal pin (short).

Four identical `742` readings are the **healthy-die signature** — NSS, MOSI,
MISO and SCK each have their own ESD diode to ground, and on an intact die they
are all the same part. Ra-02 #1 showed the same shape and went on to pass T3.

The ~237 mV offset from Ra-02 #1 is measurement setup, not a fault: #1 was
measured in-breadboard (parallel paths pull readings down), #2 was loose in
hand (probe contact resistance pushes them up).

### Step 5 — `RA02_BRINGUP_NODE2/` kit created

14 files, sibling to `RA02_BRINGUP/`, same format and pass criteria so the two
records stay directly comparable. Plus **`t08_two_node_link`** — the first test
in either kit covering *receiving*.

### Step 6 — `t08` written; false `0xFF` probe found and fixed

First upload printed `Reg 0x42 = 0xFF` on a perfectly healthy chip — while
`LoRa.begin()` succeeded and beacons transmitted.

**Cause:** with the hardware CS pin configured by `SPI.begin(..., PIN_NSS)`,
`SPI.transfer()` toggles NSS itself and races the manual `digitalWrite` used by
the diagnostic probe.

**Fix:** run the probe under software CS, then hand the bus back:

```cpp
SPI.begin(PIN_SCK, PIN_MISO, PIN_MOSI, -1);   // software CS for the probe
... raw read ...
SPI.end();
SPI.begin(PIN_SCK, PIN_MISO, PIN_MOSI, PIN_NSS); // hardware CS for LoRa
```

After the fix: `Probe (Software CS) Reg 0x42 = 0x12`. See [§10](#10-lessons-learned).

Also hit a **stale-build** problem: `arduino-cli upload` alone used a cached
binary and printed the old `NODE_ID`. **Always `compile` before `upload`.**

### Step 7 — T3 on Node 2 → PASS

```
Reg 0x42 = 0x12
#1 = 0x12  #2 = 0x12  #3 = 0x12  #4 = 0x12  #5 = 0x12
Consistent : YES
[1..5] PD=0x12  float=0x12  PU=0x12  <== EXPECTED
[PASS] 0x12 - CHIP IS ALIVE AND RESPONDING.
       RST, NSS, SCK, MISO and power are all good.
```

5/5 identical, 7/7 pull-test rows all agreeing, zero `MARGINAL`, zero floating.
**Identical signature to Ra-02 #1's final T3.** No wiring rework needed — the
meter's prediction from Test E held exactly.

### Step 8 — Ports identified

`arduino-cli board list` then `esptool --port COMx read-mac` on each:

| Port | MAC | Identity |
|---|---|---|
| COM3 | `6c:c8:40:05:7b:20` | **Node 2** |
| COM4 | `20:e7:c8:a7:a0:c0` | **Node 1** |
| COM5 | — | not an ESP32 |

The earlier assumption that Node 1 was on COM3 was **wrong** — it had moved.

### Step 9 — T8 link test → PASS, both directions

Node 2's capture:

```
Node ID     : RA02-UNIT2
[1] Probe (Software CS) Reg 0x42 = 0x12
[2] LoRa.begin(433E6) ...  ok.
[TX] beacon 0 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=30  [BCN:RA02-UNIT1|seq=5|t=50009]
       ^^^ FROM ANOTHER NODE - link confirmed (1 so far)
=============================================================
  VERDICT T8: PASS - a packet arrived from another node.
  The link now works in both directions:
    power     OK
    SPI comms OK (register reads)
    library   OK (LoRa.begin)
    RF output OK (packets sent)
    RF input  OK (packets received)   <-- this test
=============================================================
[TX] beacon 1 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=30  [BCN:RA02-UNIT1|seq=6|t=60009]
       ^^^ FROM ANOTHER NODE - link confirmed (2 so far)
[TX] beacon 2 -> SENT
[RX] RSSI=-67 dBm  SNR=9.8 dB  len=30  [BCN:RA02-UNIT1|seq=7|t=70009]
       ^^^ FROM ANOTHER NODE - link confirmed (3 so far)
```

Node 1's capture, taken immediately after — mirrored:

```
Node ID     : RA02-UNIT1
[TX] beacon 0 -> SENT
[RX] RSSI=-66 dBm  SNR=9.8 dB  len=30  [BCN:RA02-UNIT2|seq=8|t=80003]
       ^^^ FROM ANOTHER NODE - link confirmed (1 so far)
=============================================================
  VERDICT T8: PASS - a packet arrived from another node.
=============================================================
[TX] beacon 1 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=30  [BCN:RA02-UNIT2|seq=9|t=90003]
[TX] beacon 2 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=32  [BCN:RA02-UNIT2|seq=10|t=100003]
```

| | Node 2 received | Node 1 received |
|---|---|---|
| RSSI | `-66 / -66 / -67 dBm` | `-66 / -66 / -66 dBm` |
| SNR | `9.5 / 9.5 / 9.8 dB` | `9.8 / 9.5 / 9.5 dB` |
| Packets | **3/3** | **3/3** |
| Drops | **0** | **0** |

**First proven packet-to-packet link in the project.** `-66 dBm` at `+9.5 dB`
SNR is a strong link with margin, not a marginal one.

### Step 10 — Production firmware on both boards → U1 PASS

`unified_node0.2` flashed to both. Node 2's boot and first beacon:

```
[LORA RADIO  ]: ONLINE @ 433.00 MHz (+17 dBm PA)
   [ DONGLE ID   ]: POD-40C86C
   [ BLUETOOTH   ]: ResQPlug-POD-40C86C (SPP READY)
[RX:RSSI:-67|SNR:9.8|DATA:[BCN:POD-C8E720|ResQPlug-POD-C8E720|CITIZEN|1]]
[BEACON_TX]: [BCN:POD-40C86C|ResQPlug-POD-40C86C|CITIZEN|1]
```

Node 1's *production* beacons arriving at Node 2 in exactly the
`[RX:RSSI:…|SNR:…|DATA:…]` format the app parses.

Note: this boot printed `Probe 1 Reg 0x42 = 0x00` and still initialised —
same probe race as Step 6, `LoRa.begin()` unaffected. Packets demonstrably
arrive.

### Step 11 — Phone end-to-end → U2 PASS

A 5-minute background serial capture on COM3 was started, and the phone was
paired to `ResQPlug-POD-C8E720`. Two messages were sent from the APK.

**Both arrived.**

```
38: [RX:RSSI:-66|SNR:9.8|DATA:[MSG:msg_1791614503565_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|1|hello]]
39: [RELAY_QUEUED]: [MSG:msg_1791614503565_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello]
40: [RELAY_TX]:     [MSG:msg_1791614503565_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello]
...
45: [RX:RSSI:-69|SNR:9.8|DATA:[MSG:msg_1791614554871_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|1|hello node 2 I am node 1]]
46: [RELAY_QUEUED]: [MSG:msg_1791614554871_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello node 2 I am node 1]
47: [RELAY_TX]:     [MSG:msg_1791614554871_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello node 2 I am node 1]
```

The chain:

```
phone (bluetoothtest, RQP-NODE-2330F0)
  ──Bluetooth──▶ Node 1 (POD-C8E720)
  ──433 MHz RF──▶ Node 2 (POD-40C86C)     RSSI -66 / -69 dBm    SNR +9.8 dB
```

**Three things confirmed at once:**

1. The app's send path works on real hardware.
2. The firmware's RX path formats correctly for the app's parser.
3. **The mesh relay fix fired live** — hop `1` → `2`, `[RELAY_QUEUED]` then
   `[RELAY_TX]`, with no `delay()` stall. The fourth fix, on real packets.

> The app UI showed `40C86C` online, which made it look as though the phone had
> paired to Node 2. It had not — the packets carry hop `1`, so they originated
> at the *other* node. The Bluetooth session was with **Node 1**.

> **No phone was ever paired to Node 2.** `resqplug_unified_node.ino:204-210`
> mirrors every received packet to USB serial as well as Bluetooth, so Node 2's
> output was read from COM3 on the PC. The PC serial monitor and the app are two
> windows onto the same stream.

### Step 12 — Docs completed, committed, pushed

`b19928c` — 33 files, 6,239 insertions. Both bring-up kits completed, the four
firmware fixes recorded, every transcript archived.

### Step 13 — APK question answered: BT works, OTG is a stub

The APK was suspected of being outdated. It was not — it already contained the
messaging code, proven by Step 11. The real finding was architectural:

```kotlin
// ResQPlugHardwareBridge.kt:148-150 — the entire USB-OTG "send"
Transport.USB_OTG -> {
    true        // pretends success, writes nothing
}
```

And `attachUsbSession()` never starts a reader, so nothing is ever received.

Over OTG today the app would show **LINK READY**, report the message **sent**,
and nothing would leave the phone. **Bluetooth is the only real transport.**

### Step 14 — MVP architecture researched, four decisions taken

The blueprint is `EXTERNAL_LED_FIREBASE_MVP_ACTIVITY_GUIDE.md:95`:

> *"The deliverable **strictly forbids** placing business and Firebase logic
> inside Activities or Fragments."*

Audit result:

| File | Lines | Violation |
|---|---:|---|
| `MainActivity.kt` | 566 | `registerDeviceToFirebase()` + direct Firestore, inline |
| `DashboardActivity.kt` | 583 | **five** `*InFirestore()` methods + heartbeat, inline |
| `SimulationEngine.kt` | 686 | god object — packets, mesh, SOS, roles, BT, Firebase |
| `activity7/` | 1,562 | ✅ **correct** — the pattern, ready to be borrowed |

Useful finding: `DashboardActivity.selectTab()` (:394-415) already implements
the single-Activity + 4-fragments shell. The work is moving logic *out*, not
restructuring navigation.

`FirebaseAuth` appears **nowhere outside `activity7/`** — verified, so deleting
that package loses nothing the product used.

### Step 15 — `APP_RESTRUCTURE/` written, committed, pushed

`6dbda22` — 4 documents, 781 lines:

| File | Lines | Purpose |
|---|---:|---|
| `README.md` | 61 | decisions table, ground rules |
| `PLAN.md` | 178 | architecture decisions, phase rationale |
| `TASKS.md` | 209 | 8 phases, ~50 checkboxes, each with a verify step |
| `MIGRATION_MAP.md` | 149 | all 32 files, old path → new path |

Baseline recorded: **32 files · 5,359 lines · `versionCode 1` · commit `b19928c`**.

No application code was changed. The plan is staged and waiting.

---

## 4. Key Findings

### 4.1 A `0xFF` register read is a probe artefact, not a chip fault

Hit twice today — `t08` printing `0xFF`, then `unified_node0.2` printing `0x00` —
both times on chips that went on to receive packets perfectly.

With the hardware CS pin configured by `SPI.begin(..., PIN_NSS)`,
`SPI.transfer()` toggles NSS itself and races the manual `digitalWrite` used by
a diagnostic probe. `t03_spi_bare` never had this problem because it bit-bangs
with no SPI library at all.

**`LoRa.begin()` is the real gate.** If a probe says `0xFF` but `LoRa.begin()`
says `ok`, suspect the probe.

### 4.2 Test E predicts T3

Ra-02 #2 passed Test E (`447 755 742×4`, GND `000`) and then passed T3 on the
first attempt, with zero floating rows. Same as Ra-02 #1 after soldering.

The meter reading is not a formality — it is a **prediction**. Four identical
SPI readings is the healthy-die signature, not a fault.

### 4.3 The firmware already worked. The bugs were in the honesty.

None of the four firmware bugs would stop a packet from being sent. What they
did was worse:

| Bug | What it actually did |
|---|---|
| Fake TX queue | **Discarded** messages and reported `[ACK:TX_QUEUED_SIMULATED]` |
| Dead external LED | Silently never initialised |
| Blocking relay | Stalled the main loop 100–300 ms per relay |
| No relay logging | Dropped packets **with no trace** |

A system that lies about success is more dangerous than one that fails loudly.

### 4.4 The serial capture caught what the app UI did not

The phone's UI gave no confirmation that a message had been received anywhere.
The proof was sitting on Node 2's serial port the whole time.

**A PC serial capture is better evidence than a screenshot** — timestamped,
copy-pasteable, and it includes RSSI/SNR the UI never shows.

### 4.5 The app's architecture does not match either its paper or its hardware

`ResQPlug.md:12` says the project's premise is USB-OTG, chosen because it
*"eliminates the need for… error-prone wireless pairing (such as Bluetooth)"*.

Reality: Bluetooth is the validated transport; OTG is a stub that lies. The
paper, the app, and the hardware are three different answers to the same
question. This is now recorded in `APP_RESTRUCTURE/PLAN.md` §5.

---

## 5. Firmware Fixes

All four in `firmware/resqplug_unified_node0.2/resqplug_unified_node.ino`.
Compiled against 4 targets, all PASS. Build: **1,081,991 bytes (82%)**.

### Fix 1 — Real 8-slot TX ring buffer

**Before:** the firmware answered `[ACK:TX_QUEUED_SIMULATED]` and threw the
message away. The app believed it had been queued.

**After:** `enqueueTx()` / `flushTxQueue()` with a genuine ring buffer, drained
from `loop()`.

```
[ACK:TX_LORA_SENT:…]    radio online
[ACK:TX_QUEUED:…]       radio offline, held until auto-recovery
[ACK:TX_QUEUE_FULL:…]   oldest entry dropped to make room
```

### Fix 2 — External LED initialised

**Before:** GPIO 4 was never given `pinMode(OUTPUT)`. The LED was dead from the
day the firmware was written.

**After:** `pinMode(EXTERNAL_LED_PIN, OUTPUT)` + `digitalWrite(LOW)` in `setup()`.

### Fix 3 — Non-blocking mesh relay

**Before:** `handleMeshRelay()` called `delay(random(100,300))` to de-conflict
retransmissions — **blocking the main loop**, so incoming packets were missed
during the backoff.

**After:** `pendingRelayPacket` + `pendingRelayAt` + `servicePendingRelay()`
called from `loop()`. The backoff is now waited, not slept through.

**Proven live in Step 11** — `[RELAY_QUEUED]` then `[RELAY_TX]` on real packets.

### Fix 4 — `[RELAY_SKIP]` logging

**Before:** three separate paths dropped relayed packets with no output at all.

**After:** each logs its reason:

```
[RELAY_SKIP]: … (no packet id)
[RELAY_SKIP]: … (no parseable hop field)
[RELAY_SKIP]: … (hop 3 >= max 3)
[RELAY_QUEUED]: …
```

---

## 6. Evidence Archive

Every transcript verbatim, so the record survives the hardware being unplugged.

### 6.1 Ra-02 #2 — Test E, meter readings

```
3.3V   447     ✅ connected
RESET  755     ✅ connected
NSS    742     ✅ connected
MOSI   742     ✅ connected
MISO   742     ✅ connected
SCK    742     ✅ connected
GND×4  000     ✅ correct (dead short to U.FL shell)
```

DT-830B diode mode, red probe on the U.FL metal shell as ground reference.

### 6.2 Ra-02 #2 — T3 bare SPI

```
Reg 0x42 = 0x12
#1 = 0x12  #2 = 0x12  #3 = 0x12  #4 = 0x12  #5 = 0x12
Consistent : YES
[1] PD=0x12  float=0x12  PU=0x12  <== EXPECTED
[2] PD=0x12  float=0x12  PU=0x12  <== EXPECTED
[3] PD=0x12  float=0x12  PU=0x12  <== EXPECTED
[4] PD=0x12  float=0x12  PU=0x12  <== EXPECTED
[5] PD=0x12  float=0x12  PU=0x12  <== EXPECTED
[PASS] 0x12 - CHIP IS ALIVE AND RESPONDING.
       RST, NSS, SCK, MISO and power are all good.
```

### 6.3 Ra-02 #2 — t08 boot, after the software-CS fix

```
=========================================================
  T8: TWO-NODE LINK
=========================================================
  Node ID     : RA02-UNIT2
  Frequency   : 433.00 MHz
=========================================================
[1] Probe (Software CS) Reg 0x42 = 0x12
[2] LoRa.begin(433E6) ...
    ok.
[3] Radio configured:
    TxPower=+18dBm  SF=7  BW=125kHz  CR=4/5
    Preamble=8  SyncWord=0x12  CRC=on
[4] Link is live.
=========================================================
  WAITING FOR THE OTHER NODE ...
=========================================================
```

### 6.4 T8 — Node 2 receiving (COM3)

```
[TX] beacon 0 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=30  [BCN:RA02-UNIT1|seq=5|t=50009]
       ^^^ FROM ANOTHER NODE - link confirmed (1 so far)
  VERDICT T8: PASS - a packet arrived from another node.
[TX] beacon 1 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=30  [BCN:RA02-UNIT1|seq=6|t=60009]
       ^^^ FROM ANOTHER NODE - link confirmed (2 so far)
[TX] beacon 2 -> SENT
[RX] RSSI=-67 dBm  SNR=9.8 dB  len=30  [BCN:RA02-UNIT1|seq=7|t=70009]
       ^^^ FROM ANOTHER NODE - link confirmed (3 so far)
```

### 6.5 T8 — Node 1 receiving (COM4)

```
[TX] beacon 0 -> SENT
[RX] RSSI=-66 dBm  SNR=9.8 dB  len=30  [BCN:RA02-UNIT2|seq=8|t=80003]
       ^^^ FROM ANOTHER NODE - link confirmed (1 so far)
  VERDICT T8: PASS - a packet arrived from another node.
[TX] beacon 1 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=30  [BCN:RA02-UNIT2|seq=9|t=90003]
       ^^^ FROM ANOTHER NODE - link confirmed (2 so far)
[TX] beacon 2 -> SENT
[RX] RSSI=-66 dBm  SNR=9.5 dB  len=32  [BCN:RA02-UNIT2|seq=10|t=100003]
       ^^^ FROM ANOTHER NODE - link confirmed (3 so far)
```

### 6.6 U1 — production firmware boot, Node 2

```
=========================================================
   ⚡ ResQPlug Unified Dual-Transport + LIVE LORA v3.3
=========================================================
[LORA]: Probing SX1278 on SPI Bus (SCK:18, MISO:19, MOSI:23, SS:17, RST:14)...
[LORA]: Probe 1 (Standard CS) Reg 0x42 = 0x00
[LORA]: 🎉 SX1278 Radio Initialized Successfully at 433.00 MHz (+17 dBm)!
   [ DONGLE ID   ]: POD-40C86C
   [ SILICON MAC ]: 20:7B:05:40:C8:6C
   [ CHIP MODEL  ]: ESP32-D0WD-V3
   [ CPU FREQ    ]: 240 MHz
   [ BLUETOOTH   ]: ResQPlug-POD-40C86C (SPP READY)
   [ USB-OTG     ]: 115200 Baud (CDC/UART READY)
   [ LORA RADIO  ]: ONLINE @ 433.00 MHz (+17 dBm PA)
=========================================================
[RX:RSSI:-67|SNR:9.8|DATA:[BCN:POD-C8E720|ResQPlug-POD-C8E720|CITIZEN|1]]
[BEACON_TX]: [BCN:POD-40C86C|ResQPlug-POD-40C86C|CITIZEN|1]
[RX:RSSI:-67|SNR:9.8|DATA:[BCN:POD-C8E720|ResQPlug-POD-C8E720|CITIZEN|1]]
```

Note `Probe 1 … Reg 0x42 = 0x00` followed by successful initialisation and
reception. See [§4.1](#41-a-0xff-register-read-is-a-probe-artefact-not-a-chip-fault).

### 6.7 U2 — the phone message (the important one)

```
[RX:RSSI:-66|SNR:9.8|DATA:[BCN:POD-C8E720|ResQPlug-POD-C8E720|CITIZEN|1]]
[BEACON_TX]: [BCN:POD-40C86C|ResQPlug-POD-40C86C|CITIZEN|1]
[RX:RSSI:-67|SNR:9.8|DATA:[BCN:POD-C8E720|ResQPlug-POD-C8E720|CITIZEN|1]]
[RX:RSSI:-66|SNR:9.8|DATA:[MSG:msg_1791614503565_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|1|hello]]
[RELAY_QUEUED]: [MSG:msg_1791614503565_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello]
[RELAY_TX]: [MSG:msg_1791614503565_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello]
[BEACON_TX]: [BCN:POD-40C86C|ResQPlug-POD-40C86C|CITIZEN|1]
[RX:RSSI:-67|SNR:9.8|DATA:[BCN:POD-C8E720|ResQPlug-POD-C8E720|CITIZEN|1]]
[RX:RSSI:-69|SNR:9.8|DATA:[MSG:msg_1791614554871_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|1|hello node 2 I am node 1]]
[RELAY_QUEUED]: [MSG:msg_1791614554871_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello node 2 I am node 1]
[RELAY_TX]: [MSG:msg_1791614554871_30F0|RQP-NODE-2330F0|bluetoothtest|STATUS|2|hello node 2 I am node 1]
```

### 6.8 The false alarm — `unified_node0.2` boot with `0x00`

Kept deliberately as a cautionary example. The chip is fine; the probe lied.

```
[LORA]: Probe 1 (Standard CS) Reg 0x42 = 0x00
[LORA]: 🎉 SX1278 Radio Initialized Successfully at 433.00 MHz (+17 dBm)!
```

---

## 7. Decisions Taken

### 7.1 Use Node 1 / Node 2, not "module 1 / module 2"

The older labels came from the order modules were *examined* and actively
mislead. Tying the name to the ESP32 the module is wired to removes the
ambiguity permanently.

### 7.2 Run the `t08` probe under software CS

Hand the bus to the LoRa library afterwards. Cost: two extra lines. Benefit: a
diagnostic that stops producing false negatives on healthy hardware.

### 7.3 Delete `activity7/` in the restructure

Coursework, not product. `FirebaseAuth` appears nowhere outside it, each of its
5 layouts is referenced by exactly one of its own files, and `activity7` tells a
future reader nothing. **The pattern is kept** — Contract → Presenter →
Repository → View — and applied to the rest of the app.

### 7.4 Bluetooth primary, USB-OTG as an honest stub

The paper says OTG; the hardware says Bluetooth. Rather than implement OTG now,
the stub will be changed to return **`false`** instead of `true`. A transport
that fails loudly beats one that fails silently — the current stub could let
someone send an emergency message, see "sent", and reach nobody.

### 7.5 Single Activity + 4 fragments

Turned out to be **already implemented** — `DashboardActivity.selectTab()`
(:394-415) swaps fragments into `R.id.fragmentContainerView`. The work is
extracting the five `*InFirestore()` methods and the heartbeat into a Presenter,
not restructuring navigation.

### 7.6 Exactly three top-level packages

```
model/       data · engine · repository · transport
presenter/   Contract + Presenter per screen
view/        Activity · fragments · adapters · widgets
```

Transport lives under `model/` because a Repository is what talks to it — it is
how the model reaches the outside world, not a fourth layer.

---

## 8. What Passed

| Gate | Ra-02 #1 | Ra-02 #2 | Date |
|---|---|---|---|
| Test E pin → pad | ✅ `345 527 533 503 502 505` | ✅ `447 755 742×4` | 2026-10-07 / 10-10 |
| **T3** bare SPI | ✅ `0x12`, 5/5, `PD=float=PU` | ✅ `0x12`, 5/5, 7/7 rows | 2026-10-07 / 10-10 |
| **T6** `LoRa.begin` | ✅ `Result : true` | ✅ `ok.` | 2026-10-07 / 10-10 |
| **T7** beacon TX | ✅ 5/5 SENT | ✅ SENT, 0 timeouts | 2026-10-07 / 10-10 |
| **T8** two-node link | ✅ **PASS** | ✅ **PASS** | 2026-10-10 |
| **U1** production firmware | ✅ `ONLINE @ 433.00 MHz` | ✅ receiving beacons | 2026-10-10 |
| **U2** phone → radio | ✅ sent | ✅ **received** | 2026-10-10 |

**Bring-up complete. 7/7 gates.**

---

## 9. Outstanding Work

| Item | Where | Notes |
|---|---|---|
| **App MVP restructure** | `APP_RESTRUCTURE/TASKS.md` | 8 phases, ~50 tasks. **No code moved yet.** |
| **USB-OTG stub lies** | `ResQPlugHardwareBridge.kt:148-150, :169` | returns `true` without sending. Scheduled for Phase 2.5–2.6 |
| **Implement OTG for real** | `model/transport/` | ~150 lines + a serial library. Separate job |
| **APK `versionCode` bump** | `app/build.gradle.kts:15-16` | still `1` / `"1.0"`. Never bumped, so the APK can't tell you its age |
| **`ResQPlug.md` revision** | root | paper says OTG eliminates Bluetooth; practice uses Bluetooth. Needs a note |
| **`press_start_2p.ttf`** | `RESQPLUG_DESIGN_RULES.md:90` | still a TODO |

---

## 10. Lessons Learned

### 10.1 Never trust a `0xFF` register read from a library-configured SPI bus

If `SPI.begin(..., PIN_NSS)` has run, the hardware CS pin is active and
`SPI.transfer()` toggles it itself. A manual `digitalWrite` alongside that is a
race. Use software CS (`SPI.begin(..., -1)`) for manual reads, or bit-bang with
no library at all — which is exactly why `t03_spi_bare` never had this problem.

**The rule:** probe says `0xFF` + `LoRa.begin()` says `ok` → **suspect the probe.**

### 10.2 Always `compile` before `upload`

`arduino-cli upload` alone happily used a stale cached binary and printed an
old `NODE_ID`. Cost an confusing detour. The fix is two commands, not one.

### 10.3 The meter is a prediction, not a formality

Test E ran first on Ra-02 #2 precisely because it found Ra-02 #1's fault. It
passed, and T3 then passed first time with zero floating rows. Running the
cheapest decisive check before the expensive one is worth the discipline.

### 10.4 Read the receiving end, not just the sending end

The phone UI gave no confirmation of anything. The proof — your message,
verbatim, at `-69 dBm` — was on Node 2's serial the whole time. When testing a
link, **capture the destination**, and capture to a file so it can be searched
afterwards rather than scrolled past.

### 10.5 A success response that isn't real is worse than an error

Four of today's firmware bugs were of this shape: `[ACK:TX_QUEUED_SIMULATED]`,
a silently dead LED, a blocked loop, an unlogged drop. None stopped a packet.
All of them made the system less trustworthy than if it had simply failed.

The same pattern exists in the app's OTG path and is being fixed for the same
reason.

### 10.6 Check the ports every session

The earlier assumption that Node 1 was on COM3 was wrong by the time it was
used — Node 1 was on COM4. `esptool read-mac` takes seconds and removes the
guesswork permanently.

### 10.7 Two ESP32s on the desk is worth more than any amount of reasoning

Today's biggest claims — the first packet between two boards, the first phone
message over radio — were settled by 45 seconds of serial capture each. Having
hardware to regression-test against is the difference between "this should
work" and "this works".

That is also why the app restructure plan has **Phase 7 as a hardware gate**.
Use it.

---

*Logged 2026-10-10 · ResQPlug Capstone 2026–2027 · University of Cebu Banilad*
