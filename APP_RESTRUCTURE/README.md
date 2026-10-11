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

| Phase | Name | State |
|---|---|---|
| 0 | Baseline + scaffolding | 🟡 build + baseline recorded 2026-10-11 · hardware gate (0.2) **re-pointed to after Phase 3** |
| 1 | Mechanical moves | ✅ **done 2026-10-11** — 16 files moved, no behaviour change |
| 2 | Transport + OTG honesty fix | ✅ **done 2026-10-11** — 4 files moved, OTG stub now honest, Test Override renamed |
| 3 | Delete `activity7/` | ✅ **done 2026-10-11** — 12 files · 1,568 lines removed, `FirebaseAuth` gone, tree now `model/` `presenter/` `view/` |
| 4 | Extract repositories | ⬜ not started |
| 5 | Extract presenters | ⬜ not started |
| 6 | Thin the views | ⬜ not started |
| 7 | Verify + hardware regression | ⬜ not started |

Update this table as you go. [`TASKS.md`](TASKS.md) holds the detail,
[`BASELINE.md`](BASELINE.md) holds the starting point everything is measured against.

---

## Where the tree stands after Phase 2

```
com.example.resqplug/
├── model/
│   ├── data/          MeshNode · ChatMessage · SosIncident · UserRole
│   │                  (+ Priority, TriageStatus — enums inside those files)
│   ├── engine/        MeshEngine.kt                  (692 — was SimulationEngine)
│   └── transport/     HardwareBridge.kt              (200 — was ResQPlugHardwareBridge)
│                      BluetoothTransport.kt          (109 — was BluetoothRadioHelper)
│                      UsbDeviceHelper.kt · UsbConnectionReceiver.kt
├── presenter/         (empty — Phase 5)
└── view/
    ├── MainActivity.kt · DashboardActivity.kt
    ├── adapters/      ActiveContact · Conversation · Message · SosIncident
    ├── fragments/     Dashboard · Messages · Settings · SosHub
    └── widgets/       StarfieldView
```

**`hardware/`, `bluetooth/`, `usb/`, `ui/`, `simulation/` and `activity7/` are all
gone.** The tree holds exactly the three top-level packages the blueprint wanted
— and has since Phase 3, three phases early. **20 files · 3,799 lines**, down
from 32 · 5,367.

### The one behaviour change so far

Over USB-OTG the app used to report success for operations it never performed:

```kotlin
Transport.USB_OTG -> { true }        // sendCommand — wrote nothing
Transport.USB_OTG -> true            // isConnected — no session existed
```

Both now return `false`. Bluetooth is unaffected. This is deliberate: a transport
that fails loudly beats one that fails silently, especially when the payload is
an emergency message.

### Six things the compiler caught that the plan didn't

| # | Gap | Cost of missing it |
|---|---|---|
| 1 | `SimulationEngine` used 4 data classes with **zero** imports | Phase 1.2 fails |
| 2 | `Priority` hides in `ChatMessage.kt:18`, `TriageStatus` in `SosIncident.kt:2` | 5 files fail |
| 3 | `ConversationItem` hides inside `ConversationAdapter.kt:14` | 1 file fails |
| 4 | **`R` is generated in the `namespace` package** — Activities leaving it lose implicit access | Phase 1.6 fails |
| 5 | **6 fully-qualified inline transport refs with no import** — `MainActivity:44 :71`, `DashboardActivity:84 :85 :136 :223` | Phase 2 fails |
| 6 | **`dialog_clearance_success.xml` was listed "activity7 only"** — but `SettingsFragment.kt:88` inflates it | **Phase 3.2 failed to build** |

Gaps 1–5 were caught by reading the source before touching it. Gap 6 was
caught the expensive way: by the compiler, after the layout was already
deleted.

Gaps **4**, **5** and **6** are the general lessons:

- **Gap 4** — moving a file out of the namespace package silently breaks every
  `R` reference.
- **Gap 5** — **an import rewrite is not enough.** Search for the
  fully-qualified name too.
- **Gap 6** — **`"nothing in X references Y"` is not the same claim as
  `"nothing outside X references Y"`.** The audit that produced this plan
  grepped *inside* `activity7/` and concluded its layouts were private. It
  never grepped outward from the product code. Every remaining phase extracts
  code *out of* a package, so the outward check is the one that matters —
  Phases 4 and 5 should be verified in that direction.

---

*Created 2026-10-10 · updated 2026-10-11 · ResQPlug Capstone 2026–2027 · University of Cebu Banilad*
