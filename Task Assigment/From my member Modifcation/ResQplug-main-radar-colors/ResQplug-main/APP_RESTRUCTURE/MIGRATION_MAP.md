# MIGRATION_MAP — every file's old path → new path

Snapshot taken 2026-10-10, before any code was moved.

```
Baseline:  32 Kotlin files · 5,359 lines
           app versionCode 1 · versionName "1.0"
           commit b19928c
```

Use this as the lookup table when you can't find something. Update the
**Status** column as phases complete.

> **Status updated 2026-10-11**, after Phases 1, 2 and 3.
>
> **Line counts corrected 2026-10-11 (Stage 0).** Earlier figures were produced
> with `Measure-Object -Line`, which undercounts by a consistent factor of
> **1.142**. All counts in this file now use `Get-Content .Count`, which is
> accurate. Every number in the "was" column has been restated.
>
> | | was | now |
> |---|---:|---:|
> | `MeshEngine` | 692 | **727** |
> | `MainActivity` | 561 | **185** |
> | `DashboardActivity` | 584 | **317** |
> | `activity7/` (deleted) | 1,562 | **1,784** |
> | project total | 3,799 | **5,276** |
>
> Thirty-eight files remain. All six legacy packages are gone. The tree holds
> exactly the three top-level packages the blueprint wanted, and has since
> Phase 3 — three phases early. Phase 5 added `presenter/` (8 files) and split
> `MeshEngine` into `PacketParser` + `SeenCache`. Phase 6 added
> `view/helpers/` (5 files) and thinned both Activities.

---

## Summary by destination

| Destination | Files | Lines | Phase | Status |
|---|---:|---:|---|---|
| **DELETED** (`activity7/`) | 12 | 1,784 | 3 | ✅ deleted Phase 3.1 |
| `model/data/` | 4 | 66 | 1 | ✅ done |
| `model/engine/` | 3 | 844 | 1, 5.6 | ✅ done |
| `model/repository/` | 3 *(new)* | 311 | 4 | ✅ done |
| `model/transport/` | 4 | 595 | 2 | ✅ done |
| `presenter/` | 8 *(new)* | 1,014 | 5 | ✅ done |
| `view/` *(moved 1, thinned 6)* | 2 | 502 | 6 | ✅ thinned 6.1–6.2 |
| `view/fragments/` | 4 | 792 | 1 | ✅ done |
| `view/adapters/` | 4 | 495 | 1 | ✅ done |
| `view/helpers/` | 5 *(new)* | 380 | 6 | ✅ done |
| `view/widgets/` | 1 | 277 | 1 | ✅ done |
| **Remaining total** | **38** | **5,276** | | |

> `model/engine/` moved in **Phase 1.7**, not Phase 5 — see the note on task
> 1.7 in [`TASKS.md`](TASKS.md). The 5.6 split is unaffected.

---

## DELETED — `activity7/` (Phase 3) · 12 files · 1,784 lines ✅ **gone 2026-10-11**

The LED/Firebase coursework package. Pattern borrowed, package removed.
`FirebaseAuth` appears nowhere else — verified 2026-10-10.

| Old path | Lines | Status |
|---|---:|---|
| `activity7/Activity7AuthActivity.kt` | 148 | 🗑 deleted Phase 3.1 |
| `activity7/Activity7ConnectionActivity.kt` | 225 | 🗑 deleted Phase 3.1 |
| `activity7/AuthContract.kt` | 19 | 🗑 deleted Phase 3.1 |
| `activity7/AuthPresenter.kt` | 110 | 🗑 deleted Phase 3.1 |
| `activity7/ConnectionContract.kt` | 32 | 🗑 deleted Phase 3.1 |
| `activity7/ConnectionPresenter.kt` | 98 | 🗑 deleted Phase 3.1 |
| `activity7/DeviceScanAdapter.kt` | 39 | 🗑 deleted Phase 3.1 |
| `activity7/HardwareSessionManager.kt` | 137 | 🗑 deleted Phase 3.1 |
| `activity7/LedActivity.kt` | 227 | 🗑 deleted Phase 3.1 |
| `activity7/LedContract.kt` | 27 | 🗑 deleted Phase 3.1 |
| `activity7/LedPresenter.kt` | 189 | 🗑 deleted Phase 3.1 |
| `activity7/LedRepository.kt` | 311 | 🗑 deleted Phase 3.1 |

### Layouts — **4 of 5 deleted**

| Old path | Referenced by | Status |
|---|---|---|
| `res/layout/activity_led.xml` | `LedActivity` only | 🗑 deleted Phase 3.2 |
| `res/layout/activity_a7_login.xml` | `Activity7AuthActivity` only | 🗑 deleted Phase 3.2 |
| `res/layout/activity_a7_connection.xml` | `Activity7ConnectionActivity` only | 🗑 deleted Phase 3.2 |
| `res/layout/item_a7_bluetooth_device.xml` | `DeviceScanAdapter` only | 🗑 deleted Phase 3.2 |
| `res/layout/dialog_clearance_success.xml` | ~~activity7 only~~ **also `SettingsFragment.kt:88`** | ✅ **kept** |

> **The plan was wrong about the fifth layout.** It listed
> `dialog_clearance_success.xml` as *"activity7 only"*. It is not —
> `SettingsFragment.kt:88` inflates it in `showClearanceSuccessDialog()`,
> ResQPlug's own role-activation dialog for RESPONDER / COMMANDER / CITIZEN.
> It also needs `badge_role_responder` / `_commander` / `_citizen`, all still
> present. The layout was restored and the build recovered.
>
> The original audit grepped for these layouts *inside* `activity7/` and
> concluded nobody else used them. It never grepped *outward* from the product
> code — a one-directional check. **`"nothing in X references Y"` is not the
> same claim as `"nothing outside X references Y"`.** The other four were
> re-checked outward after this and are genuinely activity7-only.

### Manifest entries removed — ✅ **3 of 3**

`.activity7.Activity7AuthActivity` · `.activity7.Activity7ConnectionActivity` ·
`.activity7.LedActivity`. The manifest now declares **2 activities**.

---

## `model/data/` (Phase 1) · 4 files · 66 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `simulation/MeshNode.kt` | `model/data/MeshNode.kt` | 13 | ✅ moved Phase 1.2 |
| `simulation/ChatMessage.kt` | `model/data/ChatMessage.kt` | 18 | ✅ moved Phase 1.2 |
| `simulation/SosIncident.kt` | `model/data/SosIncident.kt` | 16 | ✅ moved Phase 1.2 |
| `simulation/UserRole.kt` | `model/data/UserRole.kt` | 19 | ✅ moved Phase 1.2 |

All four moved together. The compiler forced **4 imports** into
`MeshEngine.kt` that had never been written — it had resolved them by
same-package. See task 1.2.

---

## `model/engine/` · 3 files · 844 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `simulation/SimulationEngine.kt` | `model/engine/MeshEngine.kt` | 727 | ✅ moved + renamed Phase 1.7 · ✅ split 5.6 |
| — | `model/engine/PacketParser.kt` *(new)* | 99 | ✅ extracted Phase 5.6 |
| — | `model/engine/SeenCache.kt` *(new)* | 18 | ✅ extracted Phase 5.6 |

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
> The 792-line split into `PacketParser` / `SeenCache` is task **5.6**. The
> plan also named `TxQueue` and `MeshRelay`, but research during Stage 0 found
> **no code for either** — see TASKS 5.6. **Done 2026-10-12:** MeshEngine
> 769 → **727**, PacketParser 99, SeenCache 18.

---

## `model/repository/` (Phase 4) · 3 new files

All new. Sources are **extracted**, not moved — the original Activities lose
these methods.

| New path | Extracted from | Lines | Status |
|---|---|---:|---|
| `model/repository/DeviceRepository.kt` | `DashboardActivity` `:563` `:590` `:606` `:645` `:288` · `MainActivity` `:577` · `MeshEngine` `active_devices` listener | 205 | ✅ |
| `model/repository/MessageRepository.kt` | `MeshEngine` `mesh_messages` listener + 4 write sites | 56 | ✅ |
| `model/repository/SosRepository.kt` | `MeshEngine` `sos_incidents` listener + 2 write sites | 50 | ✅ |

> **Keep the Firestore collection name `active_devices` and every field string
> byte-identical.** This is pure extraction — no schema change.

---

## `model/transport/` (Phase 2) · 4 files · 595 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `hardware/ResQPlugHardwareBridge.kt` | `model/transport/HardwareBridge.kt` | 225 | ✅ moved Phase 2.1 · class renamed |
| `bluetooth/BluetoothRadioHelper.kt` | `model/transport/BluetoothTransport.kt` | 124 | ✅ moved Phase 2.2 · class renamed |
| `usb/UsbDeviceHelper.kt` | `model/transport/UsbDeviceHelper.kt` | 206 | ✅ moved Phase 2.3 |
| `usb/UsbConnectionReceiver.kt` | `model/transport/UsbConnectionReceiver.kt` | 40 | ✅ moved Phase 2.3 |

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

## `presenter/` (Phase 5) · 8 new files · 1,014 lines

All new. One Contract + one Presenter per screen. **Done 2026-10-12.**
Re-verify `c130958` added `isHardwareConnected()` + `onUsbScanResult()` to
`DashboardContract` so the Activity only talks through the interface.

| New path | Responsibilities taken from | Lines | Status |
|---|---|---:|---|
| `presenter/MainContract.kt` | — | 67 | ✅ |
| `presenter/MainPresenter.kt` | `MainActivity` — BT permissions, attach/detach, connection sequence, transport selection | 357 | ✅ |
| `presenter/DashboardContract.kt` | — | 81 | ✅ |
| `presenter/DashboardPresenter.kt` | `DashboardActivity` — heartbeat, freshness ticker, role gating, transport status | 254 | ✅ |
| `presenter/MessagesContract.kt` | — | 58 | ✅ |
| `presenter/MessagesPresenter.kt` | `MessagesFragment` + engine — send/route | 127 | ✅ |
| `presenter/SosContract.kt` | — | 34 | ✅ |
| `presenter/SosPresenter.kt` | `SosHubFragment` + engine — raise/resolve, responder gating | 36 | ✅ |

---

## `view/` (Phase 1 move · Phase 6 thinning) · 2 files · 502 lines

| Old path | New path | Lines | Target | Status |
|---|---|---:|---|---|
| `MainActivity.kt` | `view/MainActivity.kt` | 633 → **185** | ~150 | ✅ moved · ✅ thinned 6.1 |
| `DashboardActivity.kt` | `view/DashboardActivity.kt` | 668 → **317** | ~200 | ✅ moved Phase 1.6 · ✅ thinned 6.2 |

Both must end with **zero** `import com.google.firebase.*` — **confirmed 0, 2026-10-12**.

> **Note:** 26 references to `ResQPlugHardwareBridge` and 6 fully-qualified
> inline transport references were rewritten in these files during Phase 2.
> None changed their line counts except the two `R` imports.
>
> **Phase 6 (2026-10-12):** animations/dialogs moved to `view/helpers/`
> (SplashAnimator, TestOverrideDialog, NameDialogs, BottomNavHelper,
> UsbSessionBinder). Line targets missed — see VERIFICATION 6.1/6.2.

---

## `view/helpers/` (Phase 6) · 5 new files · 380 lines

All new. Pure view plumbing extracted from the two Activities.

| New path | Extracted from | Lines | Status |
|---|---|---:|---|
| `view/helpers/SplashAnimator.kt` | `MainActivity` — stepped search, emoticon blink, starfield, linking, fade | 111 | ✅ |
| `view/helpers/TestOverrideDialog.kt` | `MainActivity` — T3ST gate dialog | 48 | ✅ |
| `view/helpers/BottomNavHelper.kt` | `DashboardActivity` — nav binding + colour/selection render | 83 | ✅ |
| `view/helpers/NameDialogs.kt` | `DashboardActivity` — first-boot + edit callsign dialogs | 70 | ✅ |
| `view/helpers/UsbSessionBinder.kt` | `DashboardActivity` — USB receiver + HardwareBridge listener wiring | 68 | ✅ |

---

## `view/fragments/` (Phase 1) · 4 files · 792 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `ui/fragments/DashboardFragment.kt` | `view/fragments/DashboardFragment.kt` | 187 | ✅ moved Phase 1.5 |
| `ui/fragments/MessagesFragment.kt` | `view/fragments/MessagesFragment.kt` | 348 | ✅ moved Phase 1.5 |
| `ui/fragments/SettingsFragment.kt` | `view/fragments/SettingsFragment.kt` | 195 | ✅ moved Phase 1.5 |
| `ui/fragments/SosHubFragment.kt` | `view/fragments/SosHubFragment.kt` | 77 | ✅ moved Phase 1.5 |

Byte-identical to the snapshot.

---

## `view/adapters/` (Phase 1) · 4 files · 495 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `ui/ActiveContactAdapter.kt` | `view/adapters/ActiveContactAdapter.kt` | 78 | ✅ moved Phase 1.3 |
| `ui/ConversationAdapter.kt` | `view/adapters/ConversationAdapter.kt` | 146 | ✅ moved Phase 1.3 |
| `ui/MessageAdapter.kt` | `view/adapters/MessageAdapter.kt` | 143 | ✅ moved Phase 1.3 |
| `ui/SosIncidentAdapter.kt` | `view/adapters/SosIncidentAdapter.kt` | 128 | ✅ moved Phase 1.3 |

Byte-identical to the snapshot.

`ConversationAdapter.kt:14` also declares `class ConversationItem` — it moves
with the file. The plan listed it under `model/data/`; it was never separate.

---

## `view/widgets/` (Phase 1) · 1 file · 277 lines

| Old path | New path | Lines | Status |
|---|---|---:|---|
| `ui/StarfieldView.kt` | `view/widgets/StarfieldView.kt` | 277 | ✅ moved Phase 1.4 |

Byte-identical to the snapshot. **Rendering not yet confirmed at runtime** —
see task 1.4 in [`TASKS.md`](TASKS.md).

---

## Packages that disappear entirely

| Package | Files | Goes to | Status |
|---|---:|---|---|
| `activity7/` | 12 | **deleted** | ✅ **gone** Phase 3.1 |
| `simulation/` | 5 | `model/data/` (4) + `model/engine/` (1) | ✅ **gone** |
| `hardware/` | 1 | `model/transport/` | ✅ **gone** |
| `bluetooth/` | 1 | `model/transport/` | ✅ **gone** |
| `usb/` | 2 | `model/transport/` | ✅ **gone** |
| `ui/` | 9 | `view/fragments/` (4) + `view/adapters/` (4) + `view/widgets/` (1) | ✅ **gone** |

**All six are gone.** Every legacy package has been eliminated.

The tree now holds exactly the **three** top-level packages the blueprint
wanted — `model/`, `presenter/`, `view/` — and it has held them since Phase 3,
three phases earlier than planned. Only their internal subdivision remains:
`presenter/` is still empty, waiting on Phase 5.

---

*Snapshot 2026-10-10 · status updated 2026-10-11 after Phases 1–3
(commits `c54eb9c`, `2326053`, `ff34b52`, `e198f95`, `ff0ba10`)
· ResQPlug Capstone 2026–2027*
