# VERIFICATION — what we claim, and what proves it

Companion to [`TASKS.md`](TASKS.md).

> `TASKS.md` = **what to do next.**
> `VERIFICATION.md` = **what we claim, and what proves it.**

**A task is not verified until its method has been run and its evidence cited.**

This file exists because those two things came apart. Task `1.4` asks for
*"compiles — starfield renders"*. It was ticked on a compile alone. The XML
reference was broken, the app could not launch, and the claim sat unchecked
from Phase 1.4 until Stage 0 (`7180d08`) — three phases.

Evidence below was captured **2026-10-11 at HEAD `decc25c`**.

---

## 1. Verification methods

Every task carries a method code. The right-hand column is the important one:
each method was repeatedly mistaken for the method below it.

| Code | Method | Proves | **Does not prove** |
|---|---|---|---|
| **C** | `compileDebugKotlin` | types resolve, references bind | XML, resources, runtime |
| **B** | `clean assembleDebug` | packaging, dexing, resource linking | the app launches |
| **G** | `grep -r` | absence of a pattern | that what remains is correct |
| **FS** | filesystem / line count | files exist at the right path | they are wired up |
| **D** | install on phone | it runs, it renders | radio, cloud |
| **R** | COM3 serial capture @115200 | a packet crossed the radio | cloud writes |
| **F** | Firebase Console | a cloud write landed | radio, UI |

**The trap:** C and B feel conclusive. They are the two cheapest methods and
they are the two that let the StarfieldView bug through. G proves a negative
about *text*, not about *behaviour* — and XML references are invisible to
`grep` over `.kt` files.

---

## 2. Ground rule compliance

From [`README.md`](README.md) §rules.

| # | Requirement | Status | Evidence |
|---|---|---|---|
| 1 | each phase must compile **AND run** before the next begins | ❌ **broken ×3** | 1.4, 1.6, 1.7, 2.2, 3.6 all ticked on C/B with "runtime pending 0.2" |
| 2 | commit after each phase, not at the end | ✅ | 11 commits since `b19928c`, one per phase |
| 3 | Phase 7 is the real gate | ✅ | no device claim pre-empted it |
| 4 | no behaviour change inside a move phase | ✅ | Phase 2's OTG fix was authorised by the plan |
| — | work top to bottom | ⚠️ | 0.2 re-pointed past Phase 4; 5.5 pulled into 1.7 — both recorded |

**Rule 1 is the one that matters.** It was relaxed on 2026-10-11 when hardware
was unavailable, and never re-imposed. Every "run" half of a verify line since
has been deferred to 0.2. This file is the record of that debt.

---

## 3. The ledger

**Verified key:** ✅ method run and passed · ⚠️ partially verified · ❌ not
verified · ⬜ not started

### Phase 0 — baseline + scaffolding

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 0.1 | clean baseline build | B | ✅ | `BUILD SUCCESSFUL 1m24s`, APK 10,458,756 B, 2026-10-11 12:52 | at `6dbda22` |
| 0.2 | install + Bluetooth link | D+R | ❌ | — | COM3 @115200 not yet captured. **Gate.** |
| 0.3 | capture git state into folder | FS | ✅ | `BASELINE.md:8-26` | |
| 0.4 | create `APP_RESTRUCTURE/` | FS | ✅ | folder present | |
| 0.5 | commit the folder | git | ✅ | `6dbda22` | |

### Phase 1 — mechanical moves

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 1.1 | create package folders | FS+C | ✅ | `model/{data,engine,transport}`, `presenter/`, `view/*` exist | `model/repository/` still empty by design |
| 1.2 | move data classes → `model/data/` | C | ✅ | 4 files present | `ChatMessage`, `MeshNode`, `SosIncident`, `UserRole` |
| 1.3 | move adapters → `view/adapters/` | C | ✅ | 4 adapters present | |
| 1.4 | move `StarfieldView` → `view/widgets/` | **C + D** | ⚠️ | C ✅ · D ❌ | **XML ref broken until `7180d08`; never actually rendered** |
| 1.5 | move fragments → `view/fragments/` | **C + D** | ⚠️ | C ✅ · 4 fragments present · D ❌ | tabs have not been opened on a device |
| 1.6 | move both Activities → `view/` | **C + D** | ⚠️ | C ✅ · manifest updated · D ❌ | **app was unlaunchable from here to Stage 0** |
| 1.7 | rename `SimulationEngine` → `MeshEngine` | **C + R** | ⚠️ | C ✅ · R ❌ | `[RX:…]` packet parse never re-tested |
| 1.8 | delete `ui/` + `simulation/` | G | ✅ | `grep "resqplug.ui"` → **0 hits** | |
| 1.9 | commit Phase 1 | git | ✅ | `c54eb9c` | |

### Phase 2 — transport + OTG honesty

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 2.1 | move `hardware/` → `model/transport/` | C | ✅ | `HardwareBridge.kt` present | |
| 2.2 | move Bluetooth → `BluetoothTransport.kt` | **C + D** | ⚠️ | C ✅ · D ❌ | **Bluetooth connect never re-tested** |
| 2.3 | move USB helpers → `model/transport/` | C | ✅ | 2 files present | |
| 2.4 | delete old packages | G | ✅ | no `.{hardware,bluetooth,usb}.*` reference remains | |
| 2.5 | **fix the OTG lie** in `sendCommand()` | C+review | ✅ | no code path claims success it did not have | behaviour change, plan-authorised |
| 2.6 | fix `isConnected()` `USB_OTG → true` | C+review | ✅ | returns `false` until a real OTG session exists | |
| 2.7 | name Test Override honestly | C | ✅ | `Transport.TEST_OVERRIDE`; data values untouched | |
| 2.8 | commit Phase 2 | git | ✅ | `ff34b52` | |

### Phase 3 — delete `activity7/`

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 3.0 | cut the ELDROID entry point | C+G | ⚠️ | C ✅ · `btnActivity7` handler + XML button gone | button absence on screen not yet observed |
| 3.1 | delete `activity7/` | G | ✅ | `grep "activity7"` → **0 hits** | 12 files · **1,784 lines** |
| 3.2 | delete its layouts | FS | ✅ | 4 of 5 deleted | `dialog_clearance_success.xml` **restored** — Gap 6 |
| 3.3 | remove 3 manifest entries | G | ✅ | manifest holds **2 activities** | |
| 3.4 | delete `R.string` entries | G | ✅ | no-op; text is inlined in layouts | |
| 3.5 | delete orphaned LED Firebase path | G | ✅ | `grep "esp32_led_control"` → **0**; `FirebaseAuth` → **0** | |
| 3.6 | compiles | **B + D** | ⚠️ | B ✅ `BUILD SUCCESSFUL` · 20 files / 4,333 lines · APK 10,403,848 B · D ❌ | *"app launches; Bluetooth connects — runtime pending 0.2"* |
| 3.7 | commit Phase 3 | git | ✅ | `b30670e` | |

### Stage 0 — launchability fix (`7180d08`)

Not a numbered phase; inserted here because it sits between 3 and 4.

| Check | Method | Verified | Evidence |
|---|---|---|---|
| `activity_main.xml:12` + `activity_dashboard.xml:12` repointed to `.view.widgets.StarfieldView` | G | ✅ | `grep "resqplug.ui"` → **0** |
| `DashboardFragment.kt:14-15` dead Firebase imports removed | G | ✅ | no `com.google.firebase` in `view/fragments/` |
| all line counts corrected (×1.142 undercount) | FS | ✅ | map sums to **4,333** = live total |
| `clean assembleDebug` | B | ✅ | BUILD SUCCESSFUL 2m44s, APK 10,403,860 B |
| **the app now launches** | **D** | ❌ | **never run** — fix is reasoned, not observed |

> This is the same failure mode as 1.4, one phase later. We fixed the bug and
> then did not run the app to confirm the fix. Rule 1 still applies.

### Phase 4 — extract repositories

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 4.1 | `model/repository/DeviceRepository.kt` | C | ✅ | `BUILD SUCCESSFUL` 2026-10-12 · 205 lines | absorbs 6 Activity methods + `active_devices` listener |
| 4.2 | `model/repository/MessageRepository.kt` | C | ✅ | 56 lines | `mesh_messages` listener + 4 write sites |
| 4.3 | `model/repository/SosRepository.kt` | C | ✅ | 50 lines | `sos_incidents` listener + 2 write sites |
| 4.4 | strip every `com.google.firebase.*` import | G | ✅ | `grep -rn "com.google.firebase" view/` → **0 hits** | **the milestone — met 2026-10-12** |
| 4.5 | registers / heartbeats / active-inactive | F+D | ❌ | Firebase Console not checked | needs device |
| 4.6 | commit Phase 4 | git | ✅ | `6ce7b11` 2026-10-12 · 10 files · +465/−300 | only 4.5 (device) remains in Phase 4 |

### Phase 5 — extract presenters

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 5.1 | `MainContract` + `MainPresenter` | C+D | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · MainActivity 567→**307** · MainPresenter 357 · MainContract 67 | connect flow over Bluetooth **not device-verified** |
| 5.2 | `DashboardContract` + `DashboardPresenter` | C+D | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · DashboardActivity 607→**474** · DashboardPresenter 253 · DashboardContract 74 (both 254/81 after re-verify `c130958`) | dashboard updates **not device-verified** |
| 5.3 | `MessagesContract` + `MessagesPresenter` | C+D | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · MessagesFragment 348→**298** · MessagesPresenter 127 · MessagesContract 58 | sending **not device-verified** |
| 5.4 | `SosContract` + `SosPresenter` | C+D | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · SosPresenter 36 · SosContract 34 · `presenter/` = 8 files | triage **not device-verified** |
| 5.5 | ~~rename `SimulationEngine` → `MeshEngine`~~ | C | ✅ | **done in Phase 1.7**, ticked 2026-10-11 | struck; no longer a Phase 5 item |
| 5.6 | break `MeshEngine` into collaborators | C+D+R | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · MeshEngine 769→**727** · PacketParser 99 · SeenCache 18 | scope corrected: **PacketParser + SeenCache only** — TxQueue has 7 lines, MeshRelay has zero code · full Bluetooth E2E **not device-verified** |
| 5.7 | commit Phase 5 | git | ✅ | umbrella docs commit 2026-10-12 · code commits `31984e2` `b57e8f2` `23065a2` `3ea2f0d` `635280b` | phase marked complete; device debt still open |

### Phase 6 — thin the views

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 6.1 | `MainActivity` contains only widget refs + lifecycle | C+FS | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · 307→**185 lines** · SplashAnimator 111 + TestOverrideDialog 48 extracted | **target ~150 missed by 35** — residual is Contract View methods + onCreate wiring |
| 6.2 | `DashboardActivity` contains only fragment host | C+FS | ⚠️ | C ✅ `BUILD SUCCESSFUL` 2026-10-12 · 474→**317 lines** · BottomNavHelper 83 + NameDialogs 70 + UsbSessionBinder 68 extracted | **target ~200 missed by 117** — residual is fragment-host + public fragment API surface |
| 6.3 | no Activity/Fragment imports `com.google.firebase.*` | G | ✅ | **0** (was 6 at `decc25c`) — **already passing since 4.4**, re-confirmed 2026-10-12 | re-check if any new file lands in `view/` |
| 6.4 | no Activity/Fragment calls `Firestore` directly | G | ✅ | tightened to `FirebaseFirestore\|firebase\.firestore` → **0 hits** · bare-word also **0** (was 18 method names, removed with delegates in 5.2) | was ❌ due to loose grep; now genuinely clean |
| 6.5 | commit Phase 6 | git | ✅ | umbrella docs commit 2026-10-12 | |

### Phase 7 — verify + hardware regression

| Task | Claim | Method | Verified | Evidence | Remarks |
|---|---|---|---|---|---|
| 7.1 | full clean build | B | ✅ | `BUILD SUCCESSFUL in 1m 28s` 2026-10-12 | |
| 7.2 | `versionCode` 1 → 2, `versionName` "1.0" → "2.0" | G+D | ⚠️ | G ✅ `build.gradle.kts:15-16` bumped 2026-10-12 · rebuild green | distinguishable on phone **not device-verified** |
| 7.3 | install on phone | D | ❌ | — | |
| 7.4 | **hardware regression** | **R** | ❌ | `[RX:RSSI:…\|DATA:[MSG:…]]` never captured at this state | **the important one** |
| 7.5 | re-run T8 two-node link | R | ❌ | — | if firmware left on `unified_node0.2` |
| 7.6 | check all four tabs | D | ❌ | 4 fragments **present**, never opened | Dashboard, SOS Hub, Messages, Settings |
| 7.7 | connect/disconnect vs Firebase Console | F | ❌ | — | `active_devices` |
| 7.8 | README status table → all ✅ | G | ⚠️ | updated at `decc25c`; still shows 4 phases ⬜ | correct — run again at the end |
| 7.9 | commit and push | git | ❌ | — | |

---

## 4. Recheck triggers

**If this changes, re-run the listed checks.** This map exists because two
Plan gaps (6 and 7) and the StarfieldView bug were all the same mistake: a
file left a package, and only *inward* greps were run.

| If this changes | Re-verify | Why |
|---|---|---|
| any file moves **out of** a package | grep **outward** from every other package | gaps 6 & 7 and the StarfieldView bug — all three escaped this |
| any `res/layout/*.xml` | 1.4, Stage 0 | **XML is never compiled.** Android resolves custom views, drawables and strings by reflection at runtime |
| `AndroidManifest.xml` | 1.6, 3.3 | activity names resolve against `namespace` in `build.gradle.kts:8` |
| `app/build.gradle.kts` `namespace` | every `R.*` reference and every `tools:context` | generated `R` lives in the namespace package |
| `model/engine/**` | 1.7, 5.6, 7.4 | packet parsing is stringly-typed — `[RX:…]` format is not checked by the compiler |
| `view/**` imports | **4.4, 6.3, 6.4** | the milestone greps; a new import can land between checks |
| `model/transport/**` | 2.5, 2.6, 0.2, 7.4 | the OTG honesty fix and the radio path |
| `model/data/**` | 4.5, 7.7 | field names cross a wire into Firestore — invisible to the compiler |
| any dependency or Gradle change | 7.1, 3.6 | B is the only method that catches it |

---

## 5. Open verification debt

**Claimed done, not verified at runtime.** These five carry a "run" half that
was never executed.

| Task | Claimed | Actually verified | Missing |
|---|---|---|---|
| 1.4 | compiles · *starfield renders* | C | the render — and the claim was **false** until Stage 0 |
| 1.6 | compiles · *app launches* | C | the launch — **false** until Stage 0 |
| 1.7 | compiles · *packets parse at runtime* | C | `[RX:…]` parse on device |
| 2.2 | compiles · *Bluetooth still connects* | C | connect on device |
| 3.6 | compiles · *launches; BT connects* | B | launch + connect |

Plus **Stage 0 itself**: the launchability fix has never been launched.

**Every one of these clears on a single 0.2 hardware session.**

---

## 6. Sign-off checklist

Run immediately before 7.9. Re-execute each; do not carry forward prior
results. Paste output below each.

```
[ ] B   ./gradlew clean assembleDebug
[ ] G   grep -rn "com.google.firebase" app/src/main/java/.../view/     == 0
[ ] G   grep -rn "Firestore"          .../view/                        == 0
[ ] G   grep -rn "resqplug.ui"        app/src/main                     == 0
[ ] G   grep -rn "activity7"          app/src/main                     == 0
[ ] G   grep -rn "esp32_led_control"  app/src/main                     == 0
[ ] G   grep -rn "FirebaseAuth"       app/src/main                     == 0
[ ] FS  model/repository/*.kt         == 3
[ ] FS  presenter/*.kt                == 8
[ ] FS  MainActivity lines            <= ~150
[ ] FS  DashboardActivity lines       <= ~200
[ ] G   versionCode == 2, versionName == "2.0"
[ ] D   app launches, starfield renders, four tabs open
[ ] R   [RX:RSSI:...|DATA:[MSG:...]] on COM3 @115200
[ ] F   active_devices active on open, inactive on close
```

---

## 7. Sign-off

| | |
|---|---|
| Ledger written | 2026-10-11 · `decc25c` |
| State at writing | 30 of 57 ticked · 5 partially verified · build green |
| Unverified debt | **6 checks** (five tasks + Stage 0) |
| Next | 0.2 hardware session clears all six |
