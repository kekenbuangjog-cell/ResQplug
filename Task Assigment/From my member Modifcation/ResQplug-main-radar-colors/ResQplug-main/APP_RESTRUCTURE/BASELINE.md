# BASELINE — the known-good starting point

Everything in [`TASKS.md`](TASKS.md) is measured against this document.
If a later phase breaks something, this is what "worked before" looks like.

---

## Git

```
HEAD      6dbda22  docs(app): add APP_RESTRUCTURE plan for MVP refactor
          b19928c  feat(lora): two-node link and phone end-to-end proven; add Ra-02 bring-up kits
          702479c  feat: update hardware bridge, add LoRa troubleshooting guide and firmware iterations

Branch    main — fully pushed, no unpushed commits
```

`git status` at the moment the baseline was taken:

```
 M APP_RESTRUCTURE/TASKS.md   <- plan patched 2026-10-11, see below
?? SESSION_LOG_2026-10-10.md  <- session log, untracked by choice
```

**No application source file is modified.** The baseline is the app exactly as
it stood at `6dbda22`.

---

## Build

Taken **2026-10-11 12:52** on `gradlew assembleDebug`.

| | |
|---|---|
| Result | **BUILD SUCCESSFUL** in 1m 24s |
| Tasks | 33 actionable — 8 executed, 25 up-to-date |
| APK | `app\build\outputs\apk\debug\app-debug.apk` |
| Size | **10,458,756 bytes (9.97 MB)** |
| `versionCode` | **1** |
| `versionName` | **"1.0"** |
| JDK | OpenJDK 17.0.9 |
| SDK | `D:\DevTools\Android\SDK` |
| Namespace | `com.example.resqplug` |

> The previous APK on disk was dated **2026-09-26** — two weeks stale.
> This is the first build that can honestly be called the baseline.

---

## Source inventory — 32 files · **6,138 lines**

> **Counts corrected 2026-10-11 (Stage 0).** The table below records the
> figures as first measured, using `Measure-Object -Line`, which undercounts
> by a consistent **×1.142**. Re-measuring the same commit `6dbda22` with
> `Get-Content .Count` gives **32 files · 6,138 lines**, not 5,359.
>
> The per-file figures in the table are therefore all ~14% low. They are kept
> as-shipped rather than restated, because this document's job is to record
> what was believed at the time. The corrected baseline figure is the one
> everything after this point should be compared against.

Original measurement, 2026-10-11:

| File | Lines |
|---|---:|
| `activity7/Activity7AuthActivity.kt` | 148 |
| `activity7/Activity7ConnectionActivity.kt` | 225 |
| `activity7/AuthContract.kt` | 19 |
| `activity7/AuthPresenter.kt` | 110 |
| `activity7/ConnectionContract.kt` | 32 |
| `activity7/ConnectionPresenter.kt` | 98 |
| `activity7/DeviceScanAdapter.kt` | 39 |
| `activity7/HardwareSessionManager.kt` | 137 |
| `activity7/LedActivity.kt` | 227 |
| `activity7/LedContract.kt` | 27 |
| `activity7/LedPresenter.kt` | 189 |
| `activity7/LedRepository.kt` | 311 |
| `bluetooth/BluetoothRadioHelper.kt` | 109 |
| `DashboardActivity.kt` | 583 |
| `hardware/ResQPlugHardwareBridge.kt` | 200 |
| `MainActivity.kt` | 566 |
| `simulation/ChatMessage.kt` | 17 |
| `simulation/MeshNode.kt` | 13 |
| `simulation/SimulationEngine.kt` | 686 |
| `simulation/SosIncident.kt` | 15 |
| `simulation/UserRole.kt` | 17 |
| `ui/ActiveContactAdapter.kt` | 67 |
| `ui/ConversationAdapter.kt` | 130 |
| `ui/fragments/DashboardFragment.kt` | 162 |
| `ui/fragments/MessagesFragment.kt` | 302 |
| `ui/fragments/SettingsFragment.kt` | 170 |
| `ui/fragments/SosHubFragment.kt` | 66 |
| `ui/MessageAdapter.kt` | 125 |
| `ui/SosIncidentAdapter.kt` | 110 |
| `ui/StarfieldView.kt` | 240 |
| `usb/UsbConnectionReceiver.kt` | 37 |
| `usb/UsbDeviceHelper.kt` | 182 |
| | |
| **TOTAL** | **32 files · 5,359 lines** |

> 2 more Kotlin files exist under `src/test/` and `src/androidTest/` —
> `ExampleUnitTest.kt` and `ExampleInstrumentedTest.kt`. They are scaffolding,
> not product code, and are excluded from the count.

---

## What the baseline build proves, and what it doesn't

| Proven | Not proven |
|---|---|
| Compiles clean from source | That the APK installs on your phone |
| Packaging and dexing succeed | That Bluetooth connects |
| All 32 files resolve | That a packet crosses the radio |
| Manifest + resources process | That Firebase registers the device |

**0.2** covers the right-hand column.

---

## 0.2 — hardware baseline confirmation

| | |
|---|---|
| Status | ⬜ **DEFERRED** — re-pointed 2026-10-11 |
| Reason | Hardware not on the desk when Phase 0 ran (2026-10-11) |
| Required before | **Immediately after Phase 3**, not Phase 7.4 |
| Test | Install APK → pair `ResQPlug-POD-C8E720` → send a message → capture COM3 for ~45 s |
| Pass | `[RX:RSSI:…\|SNR:…\|DATA:[MSG:…]]` appears |

> **Re-pointed 2026-10-11.** Phases 1 and 2 ran with compile-only
> verification — four verify lines (`1.4`, `1.6`, `1.7`, `2.2`) promise a
> runtime behaviour we have not observed. Rather than carry that debt through
> five more phases, **0.2 runs right after Phase 3**, before Phase 4 touches
> any Firebase behaviour. That is the cheapest point at which the debt can
> still be cleared cheaply.
>
> If 0.2 fails there, `git bisect` across four commits is tractable. Across
> eleven, it is not.

This is the exact test proven on 2026-10-10 (see
[`../SESSION_LOG_2026-10-10.md`](../SESSION_LOG_2026-10-10.md) §6.7). It has
passed once on this hardware. It must pass again at the end of the restructure,
and it needs a "before" reading here to be meaningful.

### What Phases 1–2 proved, and what they did not

| Proven | Still unproven |
|---|---|
| 32 files still resolve | That the APK installs on your phone |
| Packaging and dexing succeed | That the starfield renders |
| 26 `HardwareBridge` / `BluetoothTransport` references rewritten | That Bluetooth connects |
| 6 fully-qualified inline transport refs rewritten | That a packet crosses the radio |
| OTG now returns `false` on both paths | That Firebase still registers the device |

The right-hand column is **0.2**.

---

## Plan patched 2026-10-11

Verification against the real source tree found three gaps in the original
`TASKS.md`. All three are fixed in place:

| # | Gap | Consequence if missed | Fixed as |
|---|---|---|---|
| 1 | `MainActivity.kt:100-102` launches `activity7`, and `activity_main.xml:100-117` holds the button | **Phase 3 fails to compile** | new task **3.0** |
| 2 | `SimulationEngine` uses 4 data classes with **zero** imports (44 usages) — plus nested `Priority` / `TriageStatus` the plan never listed | **Phase 1.2 fails to compile** | note on **1.2** |
| 3 | `AndroidManifest` `.MainActivity` / `.DashboardActivity` resolve against `namespace` | **Phase 1.6 fails to launch** | note on **1.6** |
| 4 | `R` is generated in the namespace package. Anything leaving `com.example.resqplug` loses the implicit reference | **Phase 1.6 fails to compile** | `+1 R import` each in `MainActivity`, `DashboardActivity` |
| 5 | `dialog_clearance_success.xml` was listed *"activity7 only"* but `SettingsFragment.kt:88` inflates it — ResQPlug's own role-activation dialog | **Phase 3.2 failed to build** | layout **restored**, 4 of 5 deleted |
| 6 | `activity_main.xml:12` / `activity_dashboard.xml:12` still referenced `com.example.resqplug.ui.StarfieldView` after the class moved in Phase 1.4 | **app was unlaunchable** | fixed in **Stage 0** |

Gaps **1–4** were caught by reading the source before touching it. Gaps **5
and 6** were caught the expensive way — 5 by the compiler, 6 only by an audit
that nothing in the original process would have triggered.

**Gaps 5 and 6 are the same bug twice**, and it is the most important lesson
written down in this plan:

> Android resolves layout references — custom views, drawables, strings —
> **by reflection at runtime**. The Kotlin compiler never checks them. A grep
> across `.kt` files that looks clean proves nothing about the XML. And a
> passing build is **not** evidence that the app can launch.

That is also why 0.2 exists. Phases 1–3 were verified by compile alone and the
app was unlaunchable throughout.

### Confirmed accurate in the original plan

- All six cited Firestore line numbers: `:288` `:563` `:590` `:606` `:645`,
  and `MainActivity:577`
- All three `activity7` manifest entries, by exact name
- All five activity7 layouts, by exact filename
- `FirebaseAuth` confined to `activity7/LedRepository.kt`
- `esp32_led_control` appears exactly once — `LedRepository.kt:36`
- No `a7_` or `led_` strings in `strings.xml` (task 3.4 is a no-op)

### One decision taken

`SimulationEngine.kt` moves to `model/engine/MeshEngine.kt` during **Phase 1.7**
instead of waiting for 5.5. Leaving a single file in `simulation/` for four
phases is untidy; killing the package in Phase 1 leaves a clean three-package
tree. The 686-line split remains task 5.6.

---

*Baseline recorded 2026-10-11 · commit `6dbda22` · ResQPlug Capstone 2026–2027*
