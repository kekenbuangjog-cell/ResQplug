# APP_RESTRUCTURE — moving ResQPlug to Model-View-Presenter

Plan and task record for rearranging the Android app so it follows the MVP
architecture already written down in
[`../EXTERNAL_LED_FIREBASE_MVP_ACTIVITY_GUIDE.md`](../EXTERNAL_LED_FIREBASE_MVP_ACTIVITY_GUIDE.md).

---

## Read these in order

| File | What it is | When you need it |
|---|---|---|
| [`PLAN.md`](PLAN.md) | **The decisions** — why MVP, why these folders, why Bluetooth, what we deleted | Before touching any code |
| [`TASKS.md`](TASKS.md) | **The work** — ordered phases, one checkbox per task, each with a verify step | Every session |
| [`MIGRATION_MAP.md`](MIGRATION_MAP.md) | **The lookup table** — every file's old path → new path, with line counts | When you can't find something |

---

## Why this is happening

The blueprint is explicit (`EXTERNAL_LED_FIREBASE_MVP_ACTIVITY_GUIDE.md:95`):

> *"The deliverable **strictly forbids** placing business and Firebase logic
> inside Activities or Fragments."*

The app does not currently obey that. Two files hold almost all the logic:

| File | Lines | Problem |
|---|---|---|
| `MainActivity.kt` | 566 | UI + USB detection + Bluetooth permissions + Bluetooth connect + Firebase writes, all inline |
| `DashboardActivity.kt` | 583 | UI + USB + heartbeat loop + **five** separate Firestore methods + tab gating, all inline |
| `SimulationEngine.kt` | 686 | God object — packet parsing, mesh nodes, messages, SOS, roles, Bluetooth, Firebase |

`activity7/` — the LED/Firebase course assignment — already obeys the blueprint
perfectly. It is the proof the pattern works here, and it is being **deleted**
once its pattern has been borrowed.

---

## The decisions, one line each

| Question | Answer |
|---|---|
| What shape? | Layer-based MVP — `model/` `view/` `presenter/`, sub-folders inside |
| How many top-level packages? | **Exactly three** |
| `activity7/`? | **Delete** — pattern borrowed, package removed |
| Transport? | **Bluetooth primary**, USB-OTG kept as a documented stub |
| Dashboard? | **Single Activity + 4 fragments** — which, it turns out, already exists |
| `versionCode`? | Bump to `2` at the end so the new build is distinguishable |

Full reasoning in [`PLAN.md`](PLAN.md).

---

## Ground rules

1. **One phase at a time.** Each phase must compile *and* run before the next begins.
2. **Commit after each phase**, not at the end. If something breaks you can bisect.
3. **Phase 7 is the real gate** — re-run the Bluetooth end-to-end test from
   2026-10-10. We have proven hardware; most refactors never get a regression
   test this strong. Use it.
4. **No behaviour changes inside a move phase.** Phases 1–3 are pure renames and
   deletions. If a phase says "no behaviour change", do not "improve" anything
   while you're in it.

---

## Status

**Position: 6 of 8 phases complete · Phase 0 partial (0.2 pending) · 48 of 57 tasks ticked · build green · not device-verified since Stage 0**

| Phase | Name | State |
|---|---|---|
| 0 | Baseline + scaffolding | 🟡 build + baseline recorded 2026-10-11 · hardware gate (0.2) **re-pointed to after Phase 3** |
| 1 | Mechanical moves | ✅ **done 2026-10-11** — 16 files moved, no behaviour change |
| 2 | Transport + OTG honesty fix | ✅ **done 2026-10-11** — 4 files moved, OTG stub now honest, Test Override renamed |
| 3 | Delete `activity7/` | ✅ **done 2026-10-11** — 12 files · 1,784 lines removed, `FirebaseAuth` gone, tree now `model/` `presenter/` `view/` |
| — | **Stage 0** — launchability fix | ✅ **done 2026-10-11** — `7180d08` repaired `StarfieldView` XML refs; all line counts corrected |
| 4 | Extract repositories | 🟡 **code + commit done `6ce7b11` 2026-10-12** — 3 repos · 311 lines · **4.4 milestone met** (`view/` → 0 Firebase imports); only 4.5 (device) remains |
| 5 | Extract presenters | ✅ **code done 2026-10-12** — 8 presenter files (1,014 lines) · MeshEngine split → PacketParser + SeenCache (MeshEngine 769→**727**); umbrella commit marks phase complete; device debt open |
| 6 | Thin the views | ✅ **code done 2026-10-12** — MainActivity 307→**185** · DashboardActivity 474→**317** · 5 view helpers extracted; 6.3 + 6.4 greps clean (0 hits); line targets missed (see VERIFICATION) |
| 7 | Verify + hardware regression | 🟡 **started 2026-10-12** — 7.1 clean build ✅ · 7.2 version bump to 2.0 ✅ (`82d1dd1`); 7.3–7.9 pending (device) |

Update this table as you go. [`TASKS.md`](TASKS.md) holds the detail,
[`BASELINE.md`](BASELINE.md) holds the starting point everything is measured against.

---

## Where the tree stands after Phase 2 — HISTORICAL SNAPSHOT

> **Archival exhibit.** This is what the tree looked like at the end of
> Phase 2 (2026-10-11). For current counts see the Position line above and
> [`MIGRATION_MAP.md`](MIGRATION_MAP.md).

```
com.example.resqplug/
├── model/
│   ├── data/          MeshNode · ChatMessage · SosIncident · UserRole
│   │                  (+ Priority, TriageStatus — enums inside those files)
│   ├── engine/        MeshEngine.kt                  (692 — was SimulationEngine)
│   └── transport/     HardwareBridge.kt              (200 — was ResQPlugHardwareBridge)
│                      BluetoothTransport.kt          (109 — was BluetoothRadioHelper)
│                      UsbDeviceHelper.kt · UsbConnectionReceiver.kt
├── presenter/         (empty at that time — filled by Phase 5)
└── view/
    ├── MainActivity.kt · DashboardActivity.kt
    ├── adapters/      ActiveContact · Conversation · Message · SosIncident
    ├── fragments/     Dashboard · Messages · Settings · SosHub
    └── widgets/       StarfieldView
```

**`hardware/`, `bluetooth/`, `usb/`, `ui/`, `simulation/` and `activity7/` are all
gone.** The tree holds exactly the three top-level packages the blueprint wanted
— and has since Phase 3, three phases early. **Then: 23 files · 4,494 lines.
Now: 38 files · 5,276 lines** (adds `presenter/` 8, `model/repository/` 3,
`view/helpers/` 5, `model/engine/PacketParser` + `SeenCache`).

> **Line counts corrected 2026-10-11.** Earlier figures used
> `Measure-Object -Line`, which undercounts by a consistent ×1.142. All counts
> now use `Get-Content .Count`. The baseline is restated as **32 files · 6,138
> lines**, not 5,359 — re-measured directly from commit `6dbda22`.

### The one behaviour change so far

Over USB-OTG the app used to report success for operations it never performed:

```kotlin
Transport.USB_OTG -> { true }        // sendCommand — wrote nothing
Transport.USB_OTG -> true            // isConnected — no session existed
```

Both now return `false`. Bluetooth is unaffected. This is deliberate: a transport
that fails loudly beats one that fails silently, especially when the payload is
an emergency message.

### Seven things the compiler caught that the plan didn't

| # | Gap | Cost of missing it |
|---|---|---|
| 1 | `SimulationEngine` used 4 data classes with **zero** imports | Phase 1.2 fails |
| 2 | `Priority` hides in `ChatMessage.kt:18`, `TriageStatus` in `SosIncident.kt:2` | 5 files fail |
| 3 | `ConversationItem` hides inside `ConversationAdapter.kt:14` | 1 file fails |
| 4 | **`R` is generated in the `namespace` package** — Activities leaving it lose implicit access | Phase 1.6 fails |
| 5 | **6 fully-qualified inline transport refs with no import** — `MainActivity:44 :71`, `DashboardActivity:84 :85 :136 :223` | Phase 2 fails |
| 6 | **`dialog_clearance_success.xml` was listed "activity7 only"** — but `SettingsFragment.kt:88` inflates it | **Phase 3.2 failed to build** |
| 7 | **`activity_main.xml:12` and `activity_dashboard.xml:12` still referenced `com.example.resqplug.ui.StarfieldView`** after the class moved in Phase 1.4 | **app was unlaunchable** — Stage 0 |

Gaps 1–5 were caught by reading the source before touching it. Gaps 6 and 7
were caught the expensive way — 6 by the compiler, 7 only by an audit that
nothing in the original process would have triggered.

**Gaps 6 and 7 are the same bug twice**, and it is the most important lesson in
this plan: Android resolves layout references — custom views, drawables,
strings — **by reflection at runtime**. The Kotlin compiler never checks them.
So a grep across `.kt` files that looks clean proves nothing about the XML.

> **`"nothing in X references Y"` is not the same claim as
> `"nothing outside X references Y"`.**
> And **a passing build is not evidence that the app can launch.**

Every remaining phase extracts code *out of* a package, so the outward check
is the one that applies. Phases 4, 5 and 6 must be verified by **grep in both
directions, plus a launch**, not by compile alone.

---

*Created 2026-10-10 · updated 2026-10-11 · ResQPlug Capstone 2026–2027 · University of Cebu Banilad*
