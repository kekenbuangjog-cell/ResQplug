# Technical Specification: ResQPlug USB-C Power Delivery & Hardware Architecture

**Document ID:** `RESQPLUG-HW-SPEC-001`  
**Classification:** Hardware Architecture & Electrical Design Specification  
**Target Audience:** Electrical Engineers, Embedded Firmware Developers, AI System Prompters  
**Status:** Approved for Implementation & Chapter V Future Work  

---

## 1. Executive Summary & Problem Definition

### 1.1 The Problem
When connecting custom DIY microcontrollers (such as ESP32 or RP2040) directly to modern Android smartphones via a male USB Type-C connector, the smartphone frequently **refuses to supply 5V VBUS power**. The device remains unpowered (0.0V), no LEDs light up, and the Android OS fails to enumerate any USB peripheral or fire the `ACTION_USB_DEVICE_ATTACHED` broadcast.

### 1.2 The Root Cause
This is **not a software defect or battery malfunction**. It is a mandatory physical-layer safety requirement defined by the **USB Type-C Cable and Connector Specification (Rev 2.0 / USB-IF)**.

* **Legacy USB-A / Micro-USB:** Ports were "hot sockets" (5V was permanently active on the bus) or relied on shorting a dedicated 5th ID pin to Ground (GND).
* **Modern USB Type-C:** Sockets on modern host smartphones (Downstream Facing Ports / DFP) are strictly **"Cold Sockets" (0.00 Volts on VBUS by default)**. Because USB-C ports can negotiate up to 100W–240W (up to 48V at 5A via USB-PD), modern smartphone Power Management ICs (PMICs) will **never output 5V blindly** to an unverified socket to prevent short circuits, fires, or reverse-current damage.

The host smartphone will only energize VBUS when it detects a specific passive resistance signature on its **Configuration Channel (CC)** pins.

---

## 2. Electrical Physics: The 5.1 kΩ CC Pulldown Resistor Law

```
+------------------------------------+                      +------------------------------------+
|   SMARTPHONE (Host / DFP / Source) |                      |    RESQPLUG DONGLE (Device / UFP)  |
|                                    |                      |                                    |
|   Internal 3.3V/5V Rail            |                      |                                    |
|             |                      |                      |                                    |
|         [ Rp (10k/22k/56kΩ) ]      |                      |                                    |
|             |                      |                      |                                    |
|   CC1 Pin --+----------------------+---- USB-C Cable ---->| CC1 Pin -------------------+        |
|                                    |                      |                            |        |
|                                    |                      |                        [ 5.1 kΩ ]   |
|                                    |                      |                            |        |
|                                    |                      |                           GND       |
|                                    |                      |                                    |
|   CC2 Pin --+----------------------+---- USB-C Cable ---->| CC2 Pin -------------------+        |
|             |                      |                      |                            |        |
|         [ Rp (10k/22k/56kΩ) ]      |                      |                        [ 5.1 kΩ ]   |
|             |                      |                      |                            |        |
|   Internal 3.3V/5V Rail            |                      |                           GND       |
|                                    |                      |                                    |
|   5V VBUS Switch [ MOSFET ] -------+--------------------->| VBUS (+5.0V Active Rail)           |
|                                    |                      |                                    |
|   GND -----------------------------+--------------------->| GND (Common Ground)                |
+------------------------------------+                      +------------------------------------+
```

### 2.1 The Voltage Divider Handshake
1. The smartphone monitors the voltage on **CC1 (Pin A5)** and **CC2 (Pin B5)** via internal pull-up resistors ($R_p$, typically $10\text{ k}\Omega$, $22\text{ k}\Omega$, or $56\text{ k}\Omega$) or calibrated current sources.
2. The peripheral (Upstream Facing Port / UFP / Sink) must present a **$5.1\text{ k}\Omega$ pull-down resistor ($R_d \pm 10\%$, standard $5.1\text{ k}\Omega$ 1% metal film or SMD)** between the CC pin and Ground (`GND`).
3. Connecting the dongle closes a voltage divider between $R_p$ and $R_d$. The phone's PMIC detects the voltage drop on the CC line, confirming:
   * A valid USB peripheral is physically connected.
   * The peripheral is a Sink requiring standard 5V VBUS power.
   * Cable orientation (which line is CC1 vs. CC2).
4. Upon confirmation, the PMIC closes its internal MOSFET power switch and applies **+5.0V VBUS (up to 500mA–1.5A)**.

### 2.2 Critical Design Rule: Dual Independent Resistors
* **Requirement:** CC1 must have its own dedicated $5.1\text{ k}\Omega$ resistor to GND, and CC2 must have its own dedicated $5.1\text{ k}\Omega$ resistor to GND.
* **Failure Mode:** **Never tie CC1 and CC2 together to share a single resistor.** Shorting CC1 and CC2 violates the USB-C specification, breaks reversible plug orientation, confuses smart E-Marker charging cables, and causes modern phones to reject the device.

---

## 3. The Four-Pillar Hardware Architecture

To transition from a bulky development breadboard into an ultra-low-cost, compact commercial USB-C disaster mesh dongle, the hardware stack consists of exactly **four functional pillars**:

```
[ Smartphone 5V VBUS ]
         │
         ▼
┌────────────────────────────────────────────────────────┐
│ Pillar 1: USB-C Male Plug Module                       │
│ - Pins: VBUS, GND, D+, D-, CC1, CC2                    │
│ - CC1 -> 5.1 kΩ -> GND                                 │
│ - CC2 -> 5.1 kΩ -> GND                                 │
└────────────────────────────────────────────────────────┘
         │
         ├─── +5.0V VBUS ───┐
         │                  ▼
         │         ┌──────────────────────────────────────────────────┐
         │         │ Pillar 2: 3.3V Low-Dropout Voltage Regulator     │
         │         │ - Model: ME6211C33 / XC6206 / AMS1117-3.3        │
         │         │ - Caps: 10µF Input, 10µF Output (Decoupling)     │
         │         └──────────────────────────────────────────────────┘
         │                  │
         │                  ├─── Clean 3.3V DC Rail ────────┐
         │                  │                               │
         ▼                  ▼                               ▼
┌───────────────────────────────────────┐       ┌───────────────────────────────┐
│ Pillar 3: Blank Native-USB MCU        │  SPI  │ Pillar 4: Semtech SX1278      │
│ (ESP32-S2 / ESP32-S3 / RP2040)        │◄─────►│ (Ra-02 433 MHz LoRa Module)   │
│ - Direct D+ / D- routing (No UART IC) │  Bus  │ - Operating Rail: 3.3V Only   │
│ - Operating Rail: 3.3V DC             │       │ - CSS Modulation Front-End    │
└───────────────────────────────────────┘       └───────────────────────────────┘
```

### Pillar 1: USB-C Male Plug Module (Power & Interface Handshake)
* **Function:** Physical insertion, USB 2.0 differential signaling, and host power negotiation.
* **Requirements:** Exposes `VBUS`, `GND`, `D+`, `D-`, `CC1`, and `CC2`. Includes dual $5.1\text{ k}\Omega$ 0402/0603 SMD resistors pulling CC1 and CC2 to GND.

### Pillar 2: 3.3V Low-Dropout Voltage Regulator (LDO)
* **Function:** Safe step-down power conversion.
* **Critical Electrical Constraint:** The phone provides **5.0V VBUS**, but the MCU core and the Semtech SX1278 (Ra-02) radio run strictly at **3.3V DC (Absolute Maximum Rating: 3.6V)**. 
* **Warning:** Supplying raw 5.0V directly to the Ra-02 transceiver will permanently destroy the Semtech silicon.
* **Component Selection:**
  * **ME6211C33M5G** (SOT-23-5): 500mA output, ultra-low dropout (100mV @ 100mA), 40µA quiescent current.
  * **AMS1117-3.3** (SOT-223): 800mA output, highly robust, widely available.
  * **Decoupling Capacitors:** $10\mu\text{F}$ ceramic on the 5V input rail; $10\mu\text{F} + 100\text{nF}$ on the 3.3V output rail to filter LoRa RF transmission switching transients.

### Pillar 3: Native-USB Microcontroller (Compute & Packet Framing)
* **Function:** USB CDC-ACM serial communication with Android companion app, LoRa SPI driver, circular packet deduplication cache, and store-and-forward routing.
* **The Optimization:** Standard ESP32 DevKits include Wi-Fi/Bluetooth radios and an external USB-to-UART bridge IC (CP2102/CH340), drawing 80–120 mA idle. 
* **Recommended Replacement:**
  * **Raspberry Pi RP2040 (Zero-RF Option):** Dual ARM Cortex-M0+ @ 133 MHz. Zero Wi-Fi/BT bloatware. Built-in Native USB 1.1 PHY. Idle draw: ~15–20 mA. Unit cost: ~$0.80.
  * **Espressif ESP32-S2 / ESP32-S3 (Native USB Option):** Single/Dual Xtensa core with Native USB-OTG/CDC on GPIO 19 (`D-`) and GPIO 20 (`D+`). Direct hardware connection with no bridge IC.
  * **All-in-One SoC Alternative:** **STM32WLE5** or **ASR6501** (integrates MCU + SX1262 LoRa into a single chip).

### Pillar 4: Semtech SX1278 (Ra-02) 433 MHz LoRa Transceiver
* **Function:** Long-range Chirp Spread Spectrum (CSS) off-grid wireless packet transmission.
* **Interconnect:** High-speed hardware SPI bus (MOSI, MISO, SCK, NSS/CS) + Hardware Interrupt GPIO (`DIO0` for RX packet completion) + `RESET` pin.

---

## 4. Complete Interconnect & Pinout Mapping

| Subsystem A | Pin Name | Subsystem B | Pin Name | Description |
| :--- | :--- | :--- | :--- | :--- |
| **USB-C Plug** | `VBUS (+5V)` | **3.3V LDO** | `VIN` | Unregulated 5V from phone PMIC |
| **USB-C Plug** | `GND` | **Common Rail** | `GND` | Common system ground |
| **USB-C Plug** | `CC1` | **Resistor 1** | Pin 1 ($5.1\text{ k}\Omega$) | Pull-down to GND for DFP detection |
| **USB-C Plug** | `CC2` | **Resistor 2** | Pin 1 ($5.1\text{ k}\Omega$) | Pull-down to GND for DFP detection |
| **USB-C Plug** | `D+ (A6/B6)` | **MCU (S2/RP2040)** | `USB_DP / GPIO 20` | USB Full-Speed differential data positive |
| **USB-C Plug** | `D- (A7/B7)` | **MCU (S2/RP2040)** | `USB_DM / GPIO 19` | USB Full-Speed differential data negative |
| **3.3V LDO** | `VOUT` | **MCU** | `3V3 / VDD` | Regulated 3.3V MCU power rail |
| **3.3V LDO** | `VOUT` | **Ra-02 (SX1278)** | `VCC (3.3V)` | Regulated 3.3V RF transceiver power |
| **MCU** | `SPI SCK` | **Ra-02 (SX1278)** | `SCK` | Serial Clock line |
| **MCU** | `SPI MISO` | **Ra-02 (SX1278)** | `MISO` | Master In, Slave Out data line |
| **MCU** | `SPI MOSI` | **Ra-02 (SX1278)** | `MOSI` | Master Out, Slave In data line |
| **MCU** | `SPI CS / NSS` | **Ra-02 (SX1278)** | `NSS` | Slave Select chip-enable |
| **MCU** | `Interrupt GPIO`| **Ra-02 (SX1278)**| `DIO0` | Packet RX/TX finished interrupt |
| **MCU** | `Reset GPIO` | **Ra-02 (SX1278)** | `RST` | Hardware module reset |

---

## 5. State Machine & Power-On Negotiation Sequence

```mermaid
sequenceDiagram
    autonumber
    participant Phone as Android Host (Phone)
    participant USBC as USB-C CC Lines
    participant LDO as 3.3V LDO Regulator
    participant MCU as Native-USB MCU
    participant LoRa as Ra-02 SX1278

    Note over Phone: Socket in Cold State (0.0V VBUS)
    Phone->>USBC: Dongle Inserted into Phone Socket
    USBC-->>Phone: 5.1 kΩ detected on CC1 or CC2 to GND
    Phone->>Phone: PMIC asserts 5.0V on VBUS Line
    Phone->>LDO: 5.0V VBUS current flows
    LDO->>LDO: Steps 5.0V down to stable 3.3V DC
    LDO->>MCU: Powers 3.3V VDD Rail
    LDO->>LoRa: Powers 3.3V VCC Rail
    MCU->>Phone: USB D+/D- Pull-up asserts; Enumerates as CDC-ACM (115200 baud)
    Phone->>MCU: Android UsbManager opens Serial Port interface
    MCU->>LoRa: Hardware SPI init (Sets RegOpMode, 433 MHz carrier, SF9, BW 125kHz)
    LoRa-->>MCU: Silicon version verified (0x12 SX1278 signature)
    Note over Phone,LoRa: System Ready for Bidirectional Off-Grid Mesh Packets
```

---

## 6. Bill of Materials (BOM) Comparison: Prototype vs. Commercial Dongle

| Component Layer | Academic Prototype (Current) | Production Dongle (Commercial) | Unit Cost (USD) | Unit Cost (PHP) |
| :--- | :--- | :--- | :--- | :--- |
| **Processing Unit** | ESP32-WROOM-32 DevKit (Dual Core, Wi-Fi+BT) | RP2040 or ESP32-S2 Bare IC / Module | ~$1.00 | ~₱58.00 |
| **RF Transceiver** | Ra-02 Breakout Board | SX1278 Bare IC / SMD Stamp Module | ~$1.80 | ~₱105.00 |
| **USB Interface** | External CP2102/CH340 Bridge on DevKit | On-chip Native USB PHY (Direct D+/D-) | $0.00 | ₱0.00 |
| **Connector & PD** | Micro-USB or Non-Compliant Type-C Clone | USB-C Male Plug + Dual $5.1\text{ k}\Omega$ Resistors | ~$0.35 | ~₱20.00 |
| **Power Regulation** | Generic On-board 1117 Regulator | ME6211C33 SOT-23-5 + Decoupling Caps | ~$0.35 | ~₱20.00 |
| **PCB & Enclosure** | Jumper Wires + Solderless Breadboard | Custom 2-Layer PCB + 3D Printed Thumb Casing | ~$0.80 | ~₱47.00 |
| **Total Estimated BOM**| **~$10.50–$12.00 (~₱600–₱700)** | **Commercial Production Unit** | **~$4.30** | **~₱250.00** |

**Net Optimization:** **~60% production cost reduction**, 80% idle current reduction (from 100mA down to ~18mA), and a form factor reduced from a breadboard to a pocket-sized USB thumb drive.

---

## 7. Implementation Guidelines for External AI / Developers

When generating PCB schematics, Gerber files, firmware drivers, or manuscript documentation based on this specification:
1. **Never omit the CC pull-down resistors.** The circuit must include two separate $5.1\text{ k}\Omega$ resistors ($R_d$), one on CC1 to GND and one on CC2 to GND.
2. **Never connect 5V VBUS directly to the Ra-02 transceiver.** A 3.3V regulator (minimum 300mA rating) is strictly mandatory.
3. **Firmware USB Stack:** For RP2040, use TinyUSB (`tusb_cdc_acm`). For ESP32-S2/S3, use the native `ESP-IDF USB CDC-ACM` or Arduino `USB.h` stack.
4. **Android Compatibility:** The Android companion app must interface via standard Android Open Accessory (AOA) or USB Host API (`UsbManager`, `UsbDeviceConnection`, `usb-serial-for-android` driver).

---
*End of Technical Specification — ResQPlug Hardware Engineering Group.*
