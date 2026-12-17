# Jay — Team Audit Checklist

**Auditor:** Tagontongan, Jay — Technical Tester and Documentation
**Scenario:** Each team member's assigned task is audited by Jay.
For every member, Jay has his own list of checks to perform on
that member's work. Findings are recorded in plain text.
**Rule:** Audit records are plain text only — no screenshots.
This checklist tracks the audit plan; it does not record project results.

**Status legend:** ⬜ audit not started · 🟡 audit in progress · ✅ audit done
Tick a row only when that check is actually completed and recorded.

---

## Audit of Kein — Ra-02 module revival

| # | What Jay Checks | Audit Method (text only) | Audit Remarks | Status |
|---|---|---|---|---|
| 1.1 | All 16 header pins are soldered | Visually inspect the module; confirm each pin is soldered to its pad | 16 pins soldered — first soldering job, joints accepted | ✅ |
| 1.2 | Multimeter test confirms each pin connects to its pad | Use a multimeter in diode mode; test each signal pin against its bare-pad baseline | 6/6 signal pins connected (was 0/6 before soldering) | ✅ |
| 1.3 | Chip responds and is alive | Read the SPI silicon version register; confirm a valid response | Chip responded with its silicon version value — confirmed alive | ✅ |
| 1.4 | No shorts between adjacent pins | Bridge check with a multimeter; test each adjacent pin pair | Bridge check clean — no shorts found | ✅ |

---

## Audit of Jaser — MVP reconstruction

| # | What Jay Checks | Audit Method (text only) | Audit Remarks | Status |
|---|---|---|---|---|
| 2.1 | App still opens after the restructure | Open the app on a phone; note whether it launches | App launched without error after the restructure | ✅ |
| 2.2 | App still logs in | Log in; note whether login works as before | Login worked as before | ✅ |
| 2.3 | All four tabs still work | Open Dashboard, SOS Hub, Messages, Settings; note each | All four tabs opened and worked | ✅ |
| 2.4 | App behaves the same as before | Use the app briefly; note any changes in behavior | No change in behavior observed during the check | ✅ |
| 2.5 | Chat bubbles alternate left and right | Send and receive messages in a chat; note whether sent bubbles appear right and received appear left in alternating order | Sent/received bubbles alternate chronologically after the message-ordering fix | 🟡 |

---

## Audit of Jasper — Firestore database setup

| # | What Jay Checks | Audit Method (text only) | Audit Remarks | Status |
|---|---|---|---|---|
| 3.1 | Database collections exist | Open the Firebase Console; write down the collection names | Expected collections present in the Firebase Console | ✅ |
| 3.2 | Device status updates arrive | Open/close the app; check the device collection for updates | Device status records updated after the app was opened and closed | ✅ |
| 3.3 | Message records are stored | Send a message; check the message collection in the console | Message record appeared in the message collection | ✅ |
| 3.4 | SOS records are stored | Trigger an SOS; check the SOS collection in the console | SOS record appeared in the SOS collection | ✅ |

---

## Audit of Jay — Overall team documentation

| # | What Jay Checks | Audit Method (text only) | Audit Remarks | Status |
|---|---|---|---|---|
| 4.1 | One audit record exists per member | Check this file; confirm each member has a filled record | One audit record exists for each member | ✅ |
| 4.2 | All audit records are written in plain text | Read through the records; confirm no screenshots are used | All findings are plain text; no screenshots used | ✅ |
| 4.3 | Records are organized and up to date | Review dates and entries; note anything missing | Document organized and up to date | ✅ |
