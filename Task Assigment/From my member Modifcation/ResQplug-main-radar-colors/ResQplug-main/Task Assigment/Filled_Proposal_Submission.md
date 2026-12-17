# PROBLEM PROPOSAL SUBMISSION

**Submission Date:** August 15, 2026

**Members:** 
- Jay Tagotongan 
- Jaser Vargas
- Jasper Baltero
- Kein Ivan Buangjog

**Course - Section:** IT-ELDROID1

**Instructor:** Sir Roch Plando

**Status (Do fill this up):** Submitted

---

**System Name:** ResQPlug
**SUBTITLE:** A USB-OTG LoRa Mesh Communication Protocol with Priority Message Queuing for Off-Grid Disaster Response

**SELECTED AREA:**
- [x] IoT (Internet of Things)
- [ ] Green Technology
- [x] Community and Service
- [ ] Robotics
- [ ] Education
- [x] Health
- [ ] Artificial Intelligence
- [ ] Agriculture
- [ ] Aquaculture

---

## PROBLEM BEING SOLVED

**Primary Problem:**
During severe natural disasters, centralized telecommunication towers and power grids suffer catastrophic outages, leaving affected citizens and first responders in total information blackouts without means to coordinate rescue or medical aid.

**Supporting Problems:**
1. **Infrastructure Vulnerability:** Commercial cellular (4G/5G) and fiber internet networks are single-point-of-failure systems highly vulnerable to physical line severance, tower collapse, and power grid failures.
2. **Bandwidth Congestion in Low-Power Radio:** Standard long-range radio bands operate at narrow data transmission rates. Unregulated broadcast floods cause packet collision and drop critical emergency alerts.
3. **Complex Pairing & High Battery Drain:** Existing alternative radio prototypes frequently rely on Bluetooth pairing or standalone battery packs, increasing configuration failure rates and draining batteries rapidly.
4. **Lack of Offline Spatial Context:** Conventional off-grid SMS/radio solutions display messages as plain unmapped text strings, leaving responders without visual geographic context to easily locate victims.

---

## DESCRIPTION

### Background of the Problem
The Philippines is geographically situated in the Pacific Typhoon Belt, making it highly susceptible to severe natural disasters, including Category 5 typhoons, flash floods, and seismic events. Historically, when these catastrophic events strike, one of the first and most critical infrastructures to fail is the centralized commercial telecommunication network. Power grids are often shut down preemptively or destroyed, while cellular towers are damaged by high winds and debris. This leads to complete information blackouts in the immediate aftermath of a disaster, which is the most critical period for search and rescue operations. Historically, communities have been left isolated for days or even weeks without any means of communicating with the outside world. This lack of communication prevents victims from broadcasting their locations and prevents dispatchers from coordinating rescue missions, ultimately leading to delayed responses and preventable loss of life.

### Who Is Affected
This problem directly impacts multiple groups during a crisis. Primarily, it affects stranded victims, local community members, and evacuees who desperately need to transmit distress signals or communicate their safety status to loved ones. Secondarily, it severely hampers barangay emergency responders, local government units (LGUs), and medical dispatch teams who operate blindly without real-time data or geographic context. The inability to communicate effectively puts both the victims and the rescue personnel at a severe disadvantage, leading to inefficient deployment of life-saving resources.

### Current Situation / Existing Solutions
Currently, when commercial telecommunications (4G/5G and fiber internet) fail, emergency responders often fall back on traditional VHF/UHF handheld radios. However, these are generally not available to the average citizen. Recent off-grid technological solutions have attempted to use standard long-range radio bands (like 433 MHz / 915 MHz LoRa) paired with smartphones. Unfortunately, these existing systems are insufficient. They frequently rely on complex Bluetooth pairing that fails during high-stress situations, or they require bulky external battery packs that drain quickly during multi-day blackouts. Furthermore, they lack intelligent data management; standard low-power radios have narrow bandwidths (often under 2 kbps), which easily become congested when everyone broadcasts at once. Lastly, most current solutions just transmit plain text, lacking the offline spatial and geographic context needed for responders to actually map out and find the victims.

### Importance of Solving the Problem
Solving this communication blackout problem is of paramount importance as it directly correlates to saving lives. Technologically, implementing a USB-OTG LoRa hardware dongle that connects directly to a smartphone eliminates the failure points of Bluetooth pairing and external batteries, drawing minimal power directly from the phone. Socially, it democratizes emergency communication, allowing any citizen with a smartphone to become a node in an ad-hoc decentralized mesh network. By integrating an intelligent Priority Message Queuing Algorithm, life-threatening SOS distress signals and medical emergencies are automatically prioritized over non-critical status updates, ensuring that bandwidth congestion does not hinder critical aid. This system will dramatically reduce transmission latency, provide exact offline vector mapping for responders, and drastically improve the efficiency of search and rescue operations.
