# ResQPlug — Project Task Assignment Plan

**Project:** ResQPlug: A Plug-and-Play USB-OTG LoRa Mesh Network
Giving Priority to Disaster Messages
**Section:** IT-ELDROID1
**Instructor:** Sir Roch Plando
**Date:** October 13, 2026
**Updated:** October 28, 2026 — added tasks 16–17 (chat bubble placement fix and verification)

## Members and Roles

| Member | Role |
|---|---|
| Buangjog, Kein Ivan F. | Hardware Lead |
| Vargas, Jaser | Mobile App Developer |
| Baltero, Jasper | Database Lead |
| Tagontongan, Jay | Technical Tester and Documentation |

> Role note: the FRS lists Jaser and Jasper in swapped roles.
> This plan follows the team's corrected assignment.

## Tasks and Assignments

| # | Task Name | Task Details | Assigned Member |
|---|---|---|---|
| 1 | Solder the 16 header pins on the Ra-02 module | Solder each of the 16 header pins to its module pad using a soldering iron. | Buangjog, Kein Ivan F. |
| 2 | Multimeter test — pin-to-pad connections | Use a multimeter in diode mode to test each signal pin against its bare-pad baseline. | Buangjog, Kein Ivan F. |
| 3 | Chip alive check — SPI register read | Read the SPI silicon version register to confirm the chip responds with a valid value. | Buangjog, Kein Ivan F. |
| 4 | Bridge check — no shorts | Test each adjacent pin pair with a multimeter to confirm no solder bridges exist. | Buangjog, Kein Ivan F. |
| 5 | Restructure app into MVP structure | Reorganize the Android application into model, presenter, and view sections without changing how the app behaves. | Vargas, Jaser |
| 6 | Verify app launches and login works | Open the app on a phone and log in; confirm it launches and login works as before. | Vargas, Jaser |
| 7 | Verify all four tabs work | Open Dashboard, SOS Hub, Messages, and Settings; confirm each tab opens and works. | Vargas, Jaser |
| 8 | Verify app behavior is unchanged | Use the app briefly; confirm the behavior matches the app before the restructure. | Vargas, Jaser |
| 9 | Create Firestore collections | Create collections for device status, messages, and SOS records in the Firebase Console. | Baltero, Jasper |
| 10 | Verify device status updates arrive | Open and close the app; check the device collection in the Firebase Console for status updates. | Baltero, Jasper |
| 11 | Verify message records are stored | Send a test message from the app; check the message collection in the console. | Baltero, Jasper |
| 12 | Verify SOS records are stored | Trigger an SOS from the app; check the SOS collection in the console. | Baltero, Jasper |
| 13 | Maintain one audit record per member | Check the audit checklist; confirm each member has a filled audit record. | Tagontongan, Jay |
| 14 | Keep all records in plain text | Review the audit records; confirm all findings are written in plain text with no screenshots. | Tagontongan, Jay |
| 15 | Keep documentation organized and up to date | Review dates and entries; note anything missing and keep the document organized. | Tagontongan, Jay |
| 16 | Fix chat bubble placement in message thread | Correct message ordering so sent and received bubbles alternate chronologically in the chat view instead of stacking by message source. | Vargas, Jaser |
| 17 | Verify chat bubble alignment on both nodes | Send and receive messages between Node 1 and Node 2; confirm sent bubbles appear right, received appear left, in alternating conversation order. | Tagontongan, Jay |

## Notes

- Hardware work references the two Ra-02 bring-up kits prepared for
  Node 1 and Node 2.
- All documentation is plain text — no screenshots.
- This plan lists assigned tasks only; it does not record test results.
