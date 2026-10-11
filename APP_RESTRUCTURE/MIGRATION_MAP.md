# MIGRATION_MAP — every file's old path → new path

Snapshot taken 2026-10-10, before any code was moved.

```
Baseline:  32 Kotlin files · 5,359 lines
           app versionCode 1 · versionName "1.0"
           commit b19928c
```

Use this as the lookup table when you can't find something. Update the
**Status** column as phases complete.

> **Status updated 2026-10-11**, after Phases 1 and 2. Twenty files have moved
> and their rows now read ✅. Three line counts drifted — the compiler demanded
> eight new imports — and are corrected below, marked *(+n imports)*. Every
> other file is byte-identical to the 2026-10-10 snapshot, which is the proof
> the moves were clean.

---

## Summary by destination

| Destination | Files | Lines | Phase | Status |
|---|---:|---:|---|---|
| **DELETED** (`activity7/`) | 12 | 1,562 | 3 | ⬜ pending |
| `model/data/` | 4 | 62 | 1 | ✅ done |
| `model/engine/` | 1 | 692 *(+6)* | 1 | ✅ done |
| `model/repository/` | 3 *(new)* | *(extracted)* | 4 | ⬜ pending |
| `model/transport/` | 4 | 528 | 2 | ✅ done |
| `presenter/` | 8 *(new)* | *(extracted)* | 5 | ⬜ pending |
| `view/` *(moved 1, thinned 6)* | 2 | 1,151 *(+2)* → ~350 | 6 | ✅ moved · ⬜ thin |
| `view/fragments/` | 4 | 700 | 1 | ✅ done |
| `view/adapters/` | 4 | 432 | 1 | ✅ done |
| `view/widgets/` | 1 | 240 | 1 | ✅ done |
| **Total** | **32** | **5,367** | | **20 moved · 12 pending** |

> `model/engine/` moved in **Phase 1.7**, not Phase 5 — see the note on task
> 1.7 in [`TASKS.md`](TASKS.md). The 5.6 split is unaffected.

---

## DELETED — `activity7/` (Phase 3) · 12 files · 1,562 lines

The LED/Firebase coursework package. Pattern borrowed, package removed.
`FirebaseAuth` appears nowhere else — verified 2026-10-10.

| Old path | Lines | Status |
|---|---:|---|
| `activity7/Activity7AuthActivity.kt` | 148 | ⬜ delete |
| `activity7/Activity7ConnectionActivity.kt` | 225 | ⬜ delete |
| `activity7/AuthContract.kt` | 19 | ⬜ delete |
| `activity7/AuthPresenter.kt` | 110 | ⬜ delete |
| `activity7/ConnectionContract.kt` | 32 | ⬜ delete |
| `activity7/ConnectionPresenter.kt` | 98 | ⬜ delete |
| `activity7/DeviceScanAdapter.kt` | 39 | ⬜ delete |
| `activity7/HardwareSessionManager.kt` | 137 | ⬜ delete |
| `activity7/LedActivity.kt` | 227 | ⬜ delete |
| `activity7/LedContract.kt` | 27 | ⬜ delete |
| `activity7/LedPresenter.kt` | 189 | ⬜ delete |
| `activity7/LedRepository.kt` | 311 | ⬜ delete |

### Layouts deleted with it (5)

| Old path | Referenced by | Status |
|---|---|---|
| `res/layout/activity_led.xml` | `LedActivity` only | ⬜ delete |
| `res/layout/activity_a7_login.xml` | `Activity7AuthActivity` only | ⬜ delete |
| `res/layout/activity_a7_connection.xml` | `Activity7ConnectionActivity` only | ⬜ delete |
| `res/layout/item_a7_bluetooth_device.xml` | `DeviceScanAdapter` only | ⬜ delete |
| `res/layout/dialog_clearance_success.xml` | activity7 only | ⬜ delete |

### Manifest entries removed (3)

`.activity7.Activity7AuthActivity` · `.activity7.Activity7ConnectionActivity` ·
`.activity7.LedActivity`

---

## `model/data/` (Phase 1) · 4 files · 62 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `simulation/MeshNode.kt` | `model/data/MeshNode.kt` | 13 | ✅ moved Phase 1.2 |
| `simulation/ChatMessage.kt` | `model/data/ChatMessage.kt` | 17 | ✅ moved Phase 1.2 |
| `simulation/SosIncident.kt` | `model/data/SosIncident.kt` | 15 | ✅ moved Phase 1.2 |
| `simulation/UserRole.kt` | `model/data/UserRole.kt` | 17 | ✅ moved Phase 1.2 |

All four moved together. The compiler forced **4 imports** into
`MeshEngine.kt` that had never been written — it had resolved them by
same-package. See task 1.2.

---

## `model/engine/` · 1 file · 692 lines *(+6 imports)*

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `simulation/SimulationEngine.kt` | `model/engine/MeshEngine.kt` | 692 *(was 686)* | ✅ moved + renamed Phase 1.7 |

> **Moved in Phase 1.7, not 5.5.** Leaving one file in `simulation/` for four
> phases was untidy; killing the package in Phase 1 leaves a clean tree. The
> class renames `SimulationEngine` → `MeshEngine`, the property
> `simulationEngine` → `meshEngine`, and all fourteen log tags follow.
>
> **+6 lines are six Phase 1.2 imports**, not logic. The file used all four
> data classes with **zero** imports — it resolved them by same-package. It
> also used `Priority` (declared inside `ChatMessage.kt:18`) and
> `TriageStatus` (inside `SosIncident.kt:2`) the same way, which the plan did
> not anticipate:
>
> ```
> model.data.ChatMessage · MeshNode · SosIncident · UserRole
> model.data.Priority · TriageStatus          <- nested, missed by the plan
> ```
>
> The `model.transport.HardwareBridge` import was a rename of an existing
> line, so it cost nothing.
>
> The 692-line split into `PacketParser` / `SeenCache` / `TxQueue` /
> `MeshRelay` is task **5.6** and needs its own commit and its own hardware
> regression run. It is the riskiest single step in the project.

---

## `model/repository/` (Phase 4) · 3 new files

All new. Sources are **extracted**, not moved — the original Activities lose
these methods.

| New path | Extracted from | Status |
|---|---|---|
| `model/repository/DeviceRepository.kt` | `DashboardActivity` `:563` `:590` `:606` `:645` `:288` · `MainActivity` `:577` | ⬜ |
| `model/repository/MessageRepository.kt` | `SimulationEngine` send/persist path | ⬜ |
| `model/repository/SosRepository.kt` | `SimulationEngine` SOS create/list/resolve | ⬜ |

> **Keep the Firestore collection name `active_devices` and every field string
> byte-identical.** This is pure extraction — no schema change.

---

## `model/transport/` (Phase 2) · 4 files · 528 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `hardware/ResQPlugHardwareBridge.kt` | `model/transport/HardwareBridge.kt` | 200 | ✅ moved Phase 2.1 · class renamed |
| `bluetooth/BluetoothRadioHelper.kt` | `model/transport/BluetoothTransport.kt` | 109 | ✅ moved Phase 2.2 · class renamed |
| `usb/UsbDeviceHelper.kt` | `model/transport/UsbDeviceHelper.kt` | 182 | ✅ moved Phase 2.3 |
| `usb/UsbConnectionReceiver.kt` | `model/transport/UsbConnectionReceiver.kt` | 37 | ✅ moved Phase 2.3 |

Line counts are **byte-identical** to the snapshot — pure moves.

Logcat tags deliberately **not** renamed: `ResQPlugBridge` and
`BluetoothRadioHelper`. Existing logcat filters keep working; the tags were
never wrong.

### One deliberate behaviour change (Phase 2.5–2.6) — DONE

`HardwareBridge.kt` — the OTG stub no longer reports success:

| Location | Before | Now |
|---|---|---|
| `sendCommand()` `Transport.USB_OTG` branch | returned `true` | returns `false` + `Log.w` |
| `isConnected()` `Transport.USB_OTG` branch | returned `true` | returns `false` |

Bluetooth untouched — still the validated transport.

### Test Override rename (Phase 2.7) — DONE

| Before | After |
|---|---|
| `Transport.SIMULATION` | `Transport.TEST_OVERRIDE` |
| `setSimulationMode()` | `setTestOverrideMode()` |
| `onSimulationUpdated()` | `onTestOverrideUpdated()` |
| `[ LINKING TO TEST SIMULATOR ]` | `[ LINKING IN TEST MODE ]` |
| `[ TEST SIMULATOR LINKED ]` | `[ TEST MODE ACTIVE ]` |
| `(T3ST Sim Mode)` | `(T3ST Test Mode)` |

**Deliberately not renamed:** `T3ST-SIM-001` and `RQP-TEST-OVERRIDE` are
values written to Firestore, not code identifiers. Changing them would
silently alter stored data.

---

## `presenter/` (Phase 5) · 8 new files

All new. One Contract + one Presenter per screen.

| New path | Responsibilities taken from | Status |
|---|---|---|
| `presenter/MainContract.kt` | — | ⬜ |
| `presenter/MainPresenter.kt` | `MainActivity` — BT permissions, attach/detach, connection sequence, transport selection | ⬜ |
| `presenter/DashboardContract.kt` | — | ⬜ |
| `presenter/DashboardPresenter.kt` | `DashboardActivity` — heartbeat, freshness ticker, role gating, transport status | ⬜ |
| `presenter/MessagesContract.kt` | — | ⬜ |
| `presenter/MessagesPresenter.kt` | `MessagesFragment` + engine — send/route | ⬜ |
| `presenter/SosContract.kt` | — | ⬜ |
| `presenter/SosPresenter.kt` | `SosHubFragment` + engine — raise/resolve, responder gating | ⬜ |

---

## `view/` (Phase 1 move · Phase 6 thinning) · 2 files

| Old path | New path | Lines | Target | Status |
|---|---|---:|---|---|
| `MainActivity.kt` | `view/MainActivity.kt` | 567 *(was 566)* | ~150 | ✅ moved Phase 1.6 · ⬜ thin Phase 6 |
| `DashboardActivity.kt` | `view/DashboardActivity.kt` | 584 *(was 583)* | ~200 | ✅ moved Phase 1.6 · ⬜ thin Phase 6 |

**+1 line each** is `import com.example.resqplug.R`. `R` is generated in the
namespace package `com.example.resqplug`; both files left it, so both now
import explicitly. That is the whole delta — logic unchanged.

Both must end with **zero** `import com.google.firebase.*`.

> **Note:** 26 references to `ResQPlugHardwareBridge` and 6 fully-qualified
> inline transport references were rewritten in these files during Phase 2.
> None changed their line counts except the two `R` imports.

---

## `view/fragments/` (Phase 1) · 4 files · 700 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `ui/fragments/DashboardFragment.kt` | `view/fragments/DashboardFragment.kt` | 162 | ✅ moved Phase 1.5 |
| `ui/fragments/MessagesFragment.kt` | `view/fragments/MessagesFragment.kt` | 302 | ✅ moved Phase 1.5 |
| `ui/fragments/SettingsFragment.kt` | `view/fragments/SettingsFragment.kt` | 170 | ✅ moved Phase 1.5 |
| `ui/fragments/SosHubFragment.kt` | `view/fragments/SosHubFragment.kt` | 66 | ✅ moved Phase 1.5 |

Byte-identical to the snapshot.

---

## `view/adapters/` (Phase 1) · 4 files · 432 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `ui/ActiveContactAdapter.kt` | `view/adapters/ActiveContactAdapter.kt` | 67 | ✅ moved Phase 1.3 |
| `ui/ConversationAdapter.kt` | `view/adapters/ConversationAdapter.kt` | 130 | ✅ moved Phase 1.3 |
| `ui/MessageAdapter.kt` | `view/adapters/MessageAdapter.kt` | 125 | ✅ moved Phase 1.3 |
| `ui/SosIncidentAdapter.kt` | `view/adapters/SosIncidentAdapter.kt` | 110 | ✅ moved Phase 1.3 |

Byte-identical to the snapshot.

`ConversationAdapter.kt:14` also declares `class ConversationItem` — it moves
with the file. The plan listed it under `model/data/`; it was never separate.

---

## `view/widgets/` (Phase 1) · 1 file · 240 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `ui/StarfieldView.kt` | `view/widgets/StarfieldView.kt` | 240 | ✅ moved Phase 1.4 |

Byte-identical to the snapshot. **Rendering not yet confirmed at runtime** —
see task 1.4 in [`TASKS.md`](TASKS.md).

---

## Packages that disappear entirely

| Package | Files | Goes to | Status |
|---|---:|---|---|
| `activity7/` | 12 | **deleted** | ⬜ Phase 3 |
| `simulation/` | 5 | `model/data/` (4) + `model/engine/` (1) | ✅ **gone** |
| `hardware/` | 1 | `model/transport/` | ✅ **gone** |
| `bluetooth/` | 1 | `model/transport/` | ✅ **gone** |
| `usb/` | 2 | `model/transport/` | ✅ **gone** |
| `ui/` | 9 | `view/fragments/` (4) + `view/adapters/` (4) + `view/widgets/` (1) | ✅ **gone** |

Five of the six are already gone. Only `activity7/` remains, and Phase 3.1
takes it.

The tree currently holds **four** top-level packages — `model/`, `presenter/`,
`view/`, `activity7/`. Phase 3.1 reduces that to the three the blueprint wants:
`model/`, `presenter/`, `view/`.

---

*Snapshot 2026-10-10 · status updated 2026-10-11 after Phases 1–2
(commits `c54eb9c`, `2326053`, `ff34b52`, `e198f95`) · ResQPlug Capstone 2026–2027*
