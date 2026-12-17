# ResQPlug — App Update Plan (Pending Features)

> Reminder tracker: features the DESIGN / manuscript / concept video promise,
> but the APP does not have yet. This file itself changes nothing — it exists
> so we don't forget. Each feature is implemented later, one at a time, each
> with a phone test.

**Legend:** ⬜ pending | 🟨 in progress | ✅ done | ❌ dropped

---

## Rules of Engagement

1. **Firmware / dongles are NEVER in scope here** — the firmware is proven and
   frozen (`APP_RESTRUCTURE/PLAN.md:224` "Do not touch it"). Everything below
   runs on the **phone** (chat UI).
2. **Every feature ships as APP + MANUSCRIPT PHRASE together** — keep the
   document and the app true to each other.
3. **Program Workflow figures are unaffected** by any feature here — all of
   these are payload-text or UI-display changes, not flowchart steps.
4. After a feature is done: flip ⬜ → ✅ here, and note any manuscript change
   in `Chapter3_Program_Workflow_Guide.md` §7.

---

## 1. ❌ GPS Coordinates in SOS Packets — DROPPED (Nov 2026)

**Why dropped:** the approved Nov 2026 brief contains no GPS, Chapter 1's two
GPS claims were removed, and ResQPlug's novelty is the priority queue — not
positioning. Details below kept for reference only (e.g., future Capstone 2) —
**DO NOT implement.**

<details>
<summary>Original plan (reference only — cancelled)</summary>

**Why:** Chapter 1 claims (×2) "location-tagged SOS alerts" and "user location
markers" in the distress signal; Chapter 2 claims "embedding GPS coordinates
into emergency distress messages"; the concept video shows a responder using
the coordinates. The app currently has **no GPS code at all** — so all three
are promises-not-yet-kept.

**What:** when the user sends an SOS, append plain-text coordinates to the
message:

```
URGENT: SOS DISTRESS SIGNAL BROADCASTED - GPS:10.31234,123.88567
```

- Format rule: **no `|` characters, no `]` characters** in the appended text
  (those are structural to the packet format — the firmware relay parses them).
- If permission denied / no fix: append `- GPS:UNAVAILABLE` instead.
- GPS works offline (satellite receive-only) — fits the offline thesis.

**Touch points (phone only):**

| # | File | Change |
|---|------|--------|
| 1 | `app\src\main\AndroidManifest.xml:11` | `ACCESS_FINE_LOCATION` currently has `maxSdkVersion="30"` → remove the cap (add an uncapped declaration) so Android 12+ devices can get location |
| 2 | App entry (MainActivity / dash) | request location permission at app start with graceful fallback if denied |
| 3 | `DashboardActivity.kt:261` (`sendBroadcastMessage`) | when `priority == Priority.SOS`, append the coords string |

**Auto-works once appended (no extra edits):**
- Incident cards on the Dashboard — `MeshEngine.kt:271-274` passes the whole
  packet text into `distressMessage`
- Chat bubbles — the text is displayed as-is

**Firmware: NOT needed (do not flash):**
- TX path is opaque: `resqplug_unified_node.ino:282-295` forwards the payload
  verbatim with `LoRa.print()`
- Relay parses only structural fields (packet ID + hop), `:515-568` — text
  rides in the last field, untouched
- Size: ~130 bytes total vs the SX1278 LoRa limit of **255 bytes**
- App has no message-text truncation (verified: only `PacketParser.kt:60` parse)

**Manuscript side:** one row in `Chapter3_Program_Workflow_Guide.md` §4
(ground truth) + the phrase "including the device's GPS coordinates when
available" in the SOS lines of descriptions **3.1 / 4.1 / 5.1** and the
incident lines of **4.3 / 5.3**. Chapters 1, 2 and the video need **zero
edits** — they become true.

**Test:** outdoor SOS from phone A → phone B incident card shows coordinates;
deny permission → `GPS:UNAVAILABLE`.

</details>

---

## 2. ✅ Node ID Displayed in Chat Bubbles — DONE (Dec 2026)

**Why:** sender names are user-typed — anyone can type "RESCUER-1". The Node
ID (Phone UID) is the **hardware identity that cannot be faked**, so a
responder can identify exactly which device sent a message. Bubbles currently
show only name + role badge.

**What:** print the sender's Node ID inside every chat bubble — **both
received and sent** (decision: both sides):

```
BEFORE                              AFTER
┌────────────────────┐             ┌────────────────────┐
│ ● Node-A [RESPONDER]│            │ ● Node-A [RESPONDER]│
│ "On my way"         │            │ UID: A7F3K9Q2       │ ← new
│ 12:34 STATUS         │           │ "On my way"          │
└────────────────────┘             │ 12:34 STATUS         │
                                   └────────────────────┘
                                   (sent bubble footer gets the same line)
```

**Data layer: ALREADY DONE (UI-only feature):**
- `ChatMessage.kt:12` — `senderId` field exists
- Populated on send: `MeshEngine.kt:482 / 504` (`senderId = userNode.id`)
- Populated on LoRa receive: `PacketParser.kt:80/86 → MeshEngine.kt:240`
- Populated on cloud path: `MeshEngine.kt:334 / 365`

**Touch points (10 lines total):**

| # | File | Change |
|---|------|--------|
| 1 | `res\layout\item_message_received.xml` | add `tvNodeId` TextView — 6sp monospace, gray, own line under the header row (after :58) so it doesn't crowd name + badge |
| 2 | `res\layout\item_message_sent.xml` | add `tvSentNodeId` TextView — 6sp monospace, gray, in the footer row (after :88) |
| 3 | `view\adapters\MessageAdapter.kt` `ReceivedViewHolder.bind` (:97-106) | `tvNodeId.text = "UID: ${msg.senderId}"` — show only if `senderId.isNotEmpty()`, else `GONE` |
| 4 | `view\adapters\MessageAdapter.kt` `SentViewHolder.bind` (:74-87) | same one-liner for `tvSentNodeId` |

System bubbles (`item_message_system.xml`) are excluded — no sender identity.

**Manuscript side (optional):** add "…showing the sender's Node ID…" to the
chat-bubble descriptions **3.2 / 4.2 / 5.2** — decide at implementation time.

**Test:** two phones on mesh chat → received bubble shows the sender's UID;
sent bubble shows your own UID.

---

## 3. ⬜ Commander Generates Responder Clearance Codes

**Why:** LDRRMO provisions Commander dongles at factory. Commanders must be able to issue Responder clearance codes in the field — no cloud dependency, works offline. Responder enters code → app verifies locally + optionally syncs to cloud.

**What:**
- Commander dongle flashed at factory with unique Commander code (LDRRMO provisioned).
- In Commander Controls: **"Generate Responder Code"** button.
- Generates code: `RQP-RESC-<COMMANDER_DONGLE_ID>-<SEQ>` (e.g., `RQP-RESC-C8E720-001`).
- Code shown on screen (copy/share); one-time use.
- Responder enters code in Settings → Verify.
- **Verification (both):**
  - **Local:** format valid + `<COMMANDER_DONGLE_ID>` matches a known Commander dongle in local cache.
  - **Cloud:** optional Firestore `commander_codes` doc check (if online) — records `{code, commanderDongleId, issuedAt, expiresAt, revoked, usedBy}`.
- **Expiry:** configurable (default 30 days) stored in code payload or cloud doc.
- **Revocation:** Commander can revoke any un-used code from Commander Controls → cloud doc `revoked = true` → propagates on next sync.

**Data layer (new):**
- Local: `CommanderCodeCache` (Room/SharedPreferences) — known commander dongle IDs + issued codes with expiry/revoked flags.
- Cloud (optional): `commander_codes/{codeId}` Firestore doc.
- `ChatMessage`/`SosIncident` unchanged — only clearance flow affected.
- Sequence number is **per Commander dongle** (001, 002…) — simpler offline.
- Commander dongle ID = `active_devices.nodeId` (existing field).

**Touch points (phone only):**

| # | File | Change |
|---|------|--------|
| 1 | `view/fragments/CommanderControlsFragment.kt` (new) | "Generate Responder Code" button, shows dialog with code + copy/share, list issued codes with revoke button |
| 2 | `view/fragments/SettingsFragment.kt` | Verify dialog accepts new format, runs local + cloud check, writes `USER_ROLE=RESPONDER` on success |
| 3 | `model/repository/CommanderCodeRepository.kt` (new) | Local cache + Firestore sync, generate/validate/revoke logic |
| 4 | `model/engine/MeshEngine.kt` | No change — clearance only affects role badge/tab visibility |
| 5 | `model/data/UserRole.kt` | No change — `CODE_RESPONDER` constant removed (dynamic now) |

**Manuscript side:**
- `Chapter3_Program_Workflow_Guide.md` §4 ground truth: add "Commander generates Responder clearance codes offline; Responder verifies locally + cloud" to clearance lines in 3.2/4.2/5.2.
- Chapter 3.12 Commander paragraph: add "Commander Controls includes Generate Responder Code".
- Update `Chapter3_InterfaceDesign_Guide.md` §4 Commander Controls UI spec.

**Test:**
1. Commander (factory-flashed dongle) → Generate Code → shows `RQP-RESC-C8E720-001`.
2. Responder enters code → offline → **verified → role = RESPONDER** (SOS Hub appears).
3. Responder enters same code again → **rejected (already used)**.
4. Commander revokes un-used code → Responder enters revoked code → **rejected**.
5. Code expires after 30 days → Responder enters expired code → **rejected**.
6. Online sync → cloud `commander_codes` doc matches local state.

---

## 4. ⬜ Role-Based System Channels (Fixed Display Rooms)

**Why:** Chat is only BROADCAST (everyone) and DIRECT (1-to-1). Manuscript needs
role-aware coordination rooms without real group-chat infra or firmware changes.
LoRa is one shared net — rooms are a **UI filter**, not private frequencies.
Dynamic group creation rejected: membership traffic would stress the dongle's
255-byte frames, 8-deep TX queue, and 3-hop lossy relay with no firmware packet
types for join/leave — fixed role rooms keep the frozen dongle protocol unchanged.

**What:** Four conversation streams in Messages:
- `ALL` — every message (default; SOS/EVAC/system always land here)
- `RESPONDERS` — field coordination (Responders + Commander)
- `COMMANDERS` — command strategy (Commander)
- `CITIZENS` — public/community traffic (Citizens; others may read if permitted)

Tabs filter by `ChatMessage.channel`. Role gates which tabs you can open / post to.
Radio still relays one mesh; each phone tags the room on TX and filters on RX.

**Packet (app-only, firmware untouched):**
- TX: `[MSG:id|from|name|PRIORITY|HOPS|CHANNEL|text]` — CHANNEL after HOPS
- Firmware hop parse unchanged (still reads after PRIORITY)
- RX `PacketParser`: channel = field after HOPS; stop forcing BROADCAST when tag present
- ~+10 bytes; both phones must run the same app version for correct bubbles

**Data layer:**
- No new Firestore collections — reuse `mesh_messages.channel`
- Values: `BROADCAST` | `DIRECT` | `RESPONDERS` | `COMMANDERS` | `CITIZENS`
- Constants live in `ChatMessage.kt`
- Offline: room tag rides the packet (Design B)

**Touch points (phone only):**

| # | File | Change |
|---|------|--------|
| 1 | `model/data/ChatMessage.kt` | Channel constants + defaults |
| 2 | `model/engine/MeshEngine.kt` | TX append CHANNEL after HOPS; RX parse channel (no force-BROADCAST if present) |
| 3 | `model/engine/PacketParser.kt` | Parse channel field after HOPS |
| 4 | `presenter/MessagesPresenter.kt` | Selected channel + role gate for open/post; keep existing silence (STATUS block) |
| 5 | `view/fragments/MessagesFragment.kt` | 4 tabs, default All |
| 6 | `view/adapters/ConversationAdapter.kt` | Channel chip on rows |

**Firmware:** NOT changed (opaque TX + hop-only relay).

**Manuscript side:**
- `Chapter3_Program_Workflow_Guide.md` §4: ground-truth line on role display channels
- Messages paragraphs 3.2 / 4.2 / 5.2: mention All + role rooms
- `Chapter3_InterfaceDesign_Guide.md` §4: 4-tab Messages spec
- Phrase to reuse: "presentation filter on a single shared 433 MHz net, not separate radio channels"

**Test:**
1. Responder posts RESPONDERS → shows under that tab for Responder/Commander; Citizen tab list doesn't offer Responders
2. Commander posts COMMANDERS → only Commander tab shows it
3. Citizen posts CITIZENS → Citizens (and permitted roles) see it under Citizens
4. SOS from anyone → appears under **All** always
5. Two phones offline (no cloud) → room tag still splits tabs (Design B)
6. Silence ON → STATUS still blocked (unchanged); SOS/EVAC still send
7. Legacy-looking packet without channel → falls back to All/BROADCAST

---

## 5. ⬜ Commander Improvements Pack (A–G)

**Why:** Commander Command & Control today is only three buttons (silence, evac,
compose). Panel needs richer ICS-style oversight without firmware changes.
Statuses below are from code audit — adjust freely later.

**What (A–G):**

| # | Feature | Status (audit) | Scope note |
|---|---------|----------------|------------|
| A | Multi-template bulletins | 🟡 ~done | Swap templates → FLOOD / EARTHQUAKE / TSUNAMI / CUSTOM (free text already exists). Drop or keep RELIEF/SHELTER/UTILITY = adjustable |
| B | Incident oversight panel | 🟡 data ready | Compact OPEN/DISPATCHED/RESOLVED list inside Commander Controls (SOS Hub already has full triage) |
| C | Mesh health monitor | 🟡 half done | Add last-heard, silent nodes (>90s), online list — data already on MeshNode |
| D | Bulletin history / audit log | 🔴 new | Scrollable log: time, template/author. Storage: local-only (default) or cloud `bulletin_history` = adjustable |
| E | Mesh Silence toggle | ✅ already in app | No work — keep as reference only |
| F | Resource request approval | 🔴 fully new | Not in manuscript. Offline needs packet type (frozen) → default **cloud-only** or ❌ drop = adjustable |
| G | Responder deployment view | 🟡 partial | **List only — NO map (GPS dropped).** Optional: add ON SCENE / TRANSPORTING to TriageStatus |

**Touch points (phone only, grouped):**

| Area | Files |
|------|-------|
| A | `dialog_compose_bulletin.xml`, `DashboardFragment.kt` (template strings), manuscript template names |
| B | `fragment_dashboard.xml` (Commander panel), `DashboardFragment.kt` (bind `getSosIncidents()`) |
| C | `fragment_dashboard.xml` + `DashboardFragment.kt` (last-seen / silent from `MeshNode`) |
| D | new local log (SharedPreferences/Room) **or** `bulletin_history` collection + small list UI |
| E | none — done |
| F | (if kept) new model + `SosHub`-style request UI + Commander queue; cloud-first |
| G | `SosIncident.kt` (optional statuses), `SosHubFragment`/`SosIncidentAdapter`, Commander deployment list |

**Firmware:** NOT changed.

**Manuscript side (Rule 2):**
- A: update template names in Interface Design §compose + Program Spec 6.3 + Storyboard template step
- B/C: Commander dashboard paragraph (Program Workflow 5.1 / Interface Design Fig 21)
- D: new phrase — bulletin history log (Commander only)
- F: new procedure + access matrix row if kept
- G: SOS Hub / triage status phrases if statuses added

**Test (fill in per sub-feature when implementing):**
1. A → tap EARTHQUAKE template → body fills → BROADCAST works offline
2. B → open incident list → statuses match SOS Hub
3. C → silent node shows last-heard >90s
4. D → send 2 bulletins → history shows both (after app restart if local)
5. E → silence toggle still works (regression)
6. F → (if kept) Responder request → Commander APPROVE/DENY
7. G → list shows EN ROUTE with assigned responder; no map anywhere

**Adjust freely:** split into separate items, change A template set, D storage
choice, F include/drop, G add statuses — edit this block anytime.

---

## 6. ⬜ *(template — copy this block for the next feature)*

```
## N. ⬜ Feature name
**Why:** what document/video/hardware promises it
**What:** user-visible behavior
**Touch points:** files + lines
**Manuscript side:** which chapter/figure text must change (or NONE)
**Test:** how we prove it works on the phones
```

---

*Created as a reminder doc — features get implemented and ticked off here one
at a time, each merged with its manuscript phrase, never with firmware changes.*
