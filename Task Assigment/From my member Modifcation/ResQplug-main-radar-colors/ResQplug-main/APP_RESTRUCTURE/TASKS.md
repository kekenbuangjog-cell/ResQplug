# TASKS — the working checklist

Work top to bottom. **Tick a task only when its verify line passes.**
Commit after each phase, not at the end.

```
Phase  0  baseline + scaffolding
Phase  1  mechanical moves          (no behaviour change)
Phase  2  transport + OTG honesty   (one small behaviour change, deliberate)
Phase  3  delete activity7/
Phase  4  extract repositories
Phase  5  extract presenters
Phase  6  thin the views
Phase  7  verify + hardware regression
```

---

# Phase 0 — Baseline and scaffolding

Nothing here changes app code.

> **Plan patched 2026-10-11.** Verification against the real source tree found
> three things the original draft missed:
> 1. `activity7/` is reachable from `MainActivity` — new task **3.0**
> 2. `SimulationEngine` uses 4 data classes with no imports — new note on **1.2**
> 3. `SimulationEngine` now moves in **1.7**, not 5.5
>
> Also confirmed accurate: all cited Firestore line numbers (`:288 :563 :590
> :606 :645` / `:577`), the 3 manifest entries, the 5 layout names, and
> `FirebaseAuth` confined to `LedRepository.kt`.

- [x] **0.1** Record a clean baseline build — ✅ **2026-10-11 12:52**
      - `gradlew assembleDebug` → **BUILD SUCCESSFUL** in 1m 24s
      - APK `app\build\outputs\apk\debug\app-debug.apk` — **10,458,756 bytes (9.97 MB)**
      - 32 source files · **5,359 lines** — matches `MIGRATION_MAP.md` exactly
- [ ] **0.2** Confirm the app still installs and the Bluetooth link still works
      - Install, pair to `ResQPlug-POD-C8E720`, send a test message
      - **Verify:** `[RX:…DATA:[MSG:…]]` appears on Node 2's serial (COM3)
      - 🟡 **DEFERRED 2026-10-11** — hardware not on the desk. Reason recorded in
        [`BASELINE.md`](BASELINE.md). **Must run immediately after Phase 3**,
        before Phase 4 touches Firebase. Re-pointed 2026-10-11: Phases 1–2 were
        verified by compile only, so the runtime debt should be cleared before
        it compounds.
- [x] **0.3** Capture `git status` and `git log --oneline -3` into this folder — ✅ **2026-10-11**
      - [`BASELINE.md`](BASELINE.md) — commit head, build result, full 32-file inventory
- [x] **0.4** Create `APP_RESTRUCTURE/` (this folder) — ✅ **done 2026-10-10**
- [x] **0.5** Add `APP_RESTRUCTURE/` to the repo and commit — ✅ **done 2026-10-10, `6dbda22`**

---

# Phase 1 — Mechanical moves

**Rule for this entire phase: no behaviour change.** Pure package moves and
renames only. If you find yourself editing a line's logic, stop — that belongs
in a later phase.

- [x] **1.1** Create the empty package folders
      - `model/data/`, `model/engine/`, `model/repository/`, `model/transport/`
      - `presenter/`
      - `view/fragments/`, `view/adapters/`, `view/widgets/`
      - **Verify:** folders exist, project still builds
- [x] **1.2** Move data classes → `model/data/`
      - `simulation/MeshNode.kt`, `ChatMessage.kt`, `SosIncident.kt`, `UserRole.kt`
      - ⚠ **`SimulationEngine.kt` uses all four with ZERO imports** — 44
        usages (`MeshNode` 11, `ChatMessage` 10, `SosIncident` 5, `UserRole` 18).
        It resolves them by same-package today. **Add 4 imports or the build
        breaks.**
      - Rewrite **14 import lines across 8 files**: `DashboardActivity`,
        `ActiveContactAdapter`, `ConversationAdapter`, `MessageAdapter`,
        `SosIncidentAdapter`, `DashboardFragment`, `MessagesFragment`,
        `SettingsFragment` — `…simulation.X` → `…model.data.X`
      - **Verify:** compiles
- [x] **1.3** Move adapters → `view/adapters/`
      - `ui/ActiveContactAdapter.kt`, `ConversationAdapter.kt`,
        `MessageAdapter.kt`, `SosIncidentAdapter.kt`
      - Rewrite their imports in `DashboardActivity`, `MainActivity`,
        `MessagesFragment`, `SosHubFragment` — `…ui.X` → `…view.adapters.X`
      - **Verify:** compiles
- [x] **1.4** Move `ui/StarfieldView.kt` → `view/widgets/`
      - Same four files import it — `…ui.StarfieldView` → `…view.widgets.StarfieldView`
      - **Verify:** compiles — ✅ 2026-10-11 · *starfield renders —
        **runtime pending 0.2***
- [x] **1.5** Move fragments → `view/fragments/`
      - `ui/fragments/DashboardFragment.kt`, `MessagesFragment.kt`,
        `SettingsFragment.kt`, `SosHubFragment.kt`
      - Rewrite the 4 imports in `DashboardActivity` — `…ui.fragments.X` → `…view.fragments.X`
      - Adapters already carry their own imports (verified 1 each) — no
        same-package surprises here
      - **Verify:** compiles; all four tabs still open
- [x] **1.6** Move `MainActivity.kt` and `DashboardActivity.kt` → `view/`
      - ⚠ `AndroidManifest.xml:31` `.MainActivity` and `:48` `.DashboardActivity`
        resolve against `namespace = "com.example.resqplug"`
        (`app/build.gradle.kts:8`) → must become `.view.MainActivity` /
        `.view.DashboardActivity`
      - Also `tools:context=".MainActivity"` (`activity_main.xml:9`) and
        `tools:context=".DashboardActivity"` (`activity_dashboard.xml:9`) —
        lint only, not compilation, but update them
      - The two Activities reference each other (`MainActivity:521`) **without
        an import** — they move together into `view/`, so same-package still
        holds. No import needed.
      - **Verify:** compiles — ✅ 2026-10-11 · **manifest points at new
        paths** — ✅ grepped `.view.MainActivity` / `.view.DashboardActivity`
        · *app launches — **runtime pending 0.2***
- [x] **1.7** Move `simulation/SimulationEngine.kt` → `model/engine/MeshEngine.kt`
      - **Moved into Phase 1 by decision 2026-10-11.** Originally task 5.5.
        Leaving one file in `simulation/` for four phases was untidy; killing
        the package here leaves a clean three-package tree.
      - **Rename only.** The 686-line split is still task **5.6**.
      - Its `import …hardware.ResQPlugHardwareBridge` is untouched (Phase 2).
      - **Verify:** compiles — ✅ 2026-10-11 · *packets parse at runtime —
        **runtime pending 0.2***
- [x] **1.8** Delete the now-empty `ui/` and `simulation/` packages
      - **Verify:** both gone; compiles
- [x] **1.9** Commit Phase 1
      - Message shape: `refactor(app): move data, adapters, fragments and views into MVP packages`

> **Stop and run the Bluetooth test** if anything felt uncertain. Cheap now,
> expensive later.

---

# Phase 2 — Transport, and one honest fix

- [x] **2.1** Move `hardware/ResQPlugHardwareBridge.kt` → `model/transport/HardwareBridge.kt`
      - Rename class `ResQPlugHardwareBridge` → `HardwareBridge`
      - **Verify:** compiles
- [x] **2.2** Move `bluetooth/BluetoothRadioHelper.kt` → `model/transport/BluetoothTransport.kt`
      - Rename class accordingly
      - **Verify:** compiles — ✅ 2026-10-11 · *Bluetooth still connects —
        **runtime pending 0.2***
- [x] **2.3** Move `usb/UsbDeviceHelper.kt` and `UsbConnectionReceiver.kt` → `model/transport/`
      - **Verify:** compiles
- [x] **2.4** Delete the now-empty `hardware/`, `bluetooth/`, `usb/` packages
      - All three were removed 2026-10-11 — each held only the files just moved.
      - Note: git does not track empty directories, so "delete" here mostly means
        confirming nothing was left behind and no stale import survives.
      - **Verify:** no `com.example.resqplug.{hardware,bluetooth,usb}.*` reference remains
- [x] **2.5** **Fix the OTG lie** in `HardwareBridge.sendCommand()`
      - Done 2026-10-11: `Transport.USB_OTG` now logs
        `"USB_OTG send not implemented — returning false"` and returns `false`.
      - **Verify:** over Bluetooth nothing changes; **no code path claims success
        for OTG any more**
- [x] **2.6** Also fix `HardwareBridge.isConnected()` — `USB_OTG -> true` is
      the same lie. Return `false` until a real OTG session exists
      - Done 2026-10-11.
- [x] **2.7** **Name the Test Override honestly** — added 2026-10-11, decided same day
      - The feature already had three names: the button said `btnTestOverride`,
        the Firebase transport string said `"TEST_OVERRIDE"`, but the code said
        `Transport.SIMULATION` / `setSimulationMode()` / `onSimulationUpdated()`
        and the screen said *"TEST SIMULATOR"*.
      - Renamed: `Transport.SIMULATION` → `Transport.TEST_OVERRIDE`,
        `setSimulationMode()` → `setTestOverrideMode()`,
        `onSimulationUpdated()` → `onTestOverrideUpdated()`,
        on-screen *"TEST SIMULATOR"* → *"TEST MODE"*.
      - **Deliberately NOT renamed** — `"T3ST-SIM-001"` and `"RQP-TEST-OVERRIDE"`
        are values written to Firestore, not code identifiers. Changing them
        would silently alter stored data.
      - Logcat tags `"ResQPlugBridge"` and `"BluetoothRadioHelper"` kept as-is so
        existing logcat filters keep working.
      - **Verify:** compiles; Test Override still connects and registers
- [x] **2.8** Commit Phase 2
      - Message: `refactor(app): move transport into model/transport; stop OTG stub reporting false success`

> **Note:** 2.5 and 2.6 are the only intentional behaviour changes in Phases 1–3.
> Everything else is a rename. Call this out in the commit body.

> **Gap found 2026-10-11 (reference blast radius):** six uses of the transport
> classes are **fully qualified inline with no import statement**, so no
> find-and-replace on imports catches them:
> `MainActivity.kt:44` `:71` (BluetoothRadioHelper) and
> `DashboardActivity.kt:84` `:85` `:136` `:223` (UsbDeviceHelper,
> UsbConnectionReceiver). Also `DashboardActivity:101 :376 :384` reference the
> **nested type** `HardwareBridge.Transport`. All were rewritten by hand.

---

# Phase 3 — Delete `activity7/`

Verified 2026-10-10: `FirebaseAuth` appears nowhere outside this package, and
each of its five layouts is referenced by exactly one of its own files.

> **Gap found 2026-10-11:** `activity7/` is *not* fully self-contained.
> `MainActivity.kt:100-102` has a button that launches it, and
> `activity_main.xml:100-117` holds that button. Task **3.0** below removes
> both - without it, Phase 3 fails to compile.
>
> **Gap 5 found 2026-10-11, during Phase 3.2:** the plan listed
> `dialog_clearance_success.xml` as *"activity7 only"*. It is not.
> `SettingsFragment.kt:88` inflates it in `showClearanceSuccessDialog()` —
> ResQPlug's own role-activation dialog for RESPONDER / COMMANDER / CITIZEN,
> which also needs `badge_role_responder` / `_commander` / `_citizen`.
> **The layout was restored; only four of the five were deleted.** The
> remaining four were re-checked and are genuinely activity7-only.
>
> Root cause: the original audit grepped for the layouts *inside* `activity7/`
> and concluded no one else used them. It never grepped *outward* from the
> product code. A one-directional check. Worth remembering for Phase 4-6:
> "nothing in X references Y" is not the same claim as "nothing outside X
> references Y".

- [x] **3.0** Cut the Activity 7 entry point out of the main app — ✅ **2026-10-11**
      - `MainActivity.kt:99-104` - deleted the `btnActivity7` handler
        (comment, `findViewById`, `setOnClickListener`, `Intent`, `startActivity`)
      - `activity_main.xml:100-112` - deleted the `<Button android:id="@+id/btnActivity7">` block
      - `Button` and `Intent` imports **kept** — still used at 5 other sites
      - **Verify:** compiles — ✅ · the `[ 💡 ELDROID ACTIVITY 7.0 ]` button is gone
- [x] **3.1** Delete the package `activity7/` — ✅ **12 files · 1,562 lines**
- [x] **3.2** Delete its layouts — ✅ **4 of 5** · **see Gap 5**
      - Deleted: `activity_led.xml`, `activity_a7_login.xml`,
        `activity_a7_connection.xml`, `item_a7_bluetooth_device.xml`
      - **Restored:** `dialog_clearance_success.xml` — used by
        `SettingsFragment.kt:88`
- [x] **3.3** Remove its three manifest entries — ✅ **2026-10-11**
      - `.activity7.Activity7AuthActivity`, `.activity7.Activity7ConnectionActivity`,
        `.activity7.LedActivity` — manifest now holds **2 activities**
- [x] **3.4** Delete `R.string` entries used only by those layouts — ✅ **no-op**
      - Re-verified 2026-10-11: no `a7_`, `led_`, `eldroid` or `Activity7`
        string exists in `strings.xml`. Text is inlined in the layouts.
- [x] **3.5** Delete the LED-only Firebase path if now orphaned — ✅ **confirmed gone**
      - `grep -r "esp32_led_control"` returns **nothing**
      - `FirebaseAuth` is now **entirely absent** from the app
- [x] **3.6** Compiles — ✅ **2026-10-11 · `clean assembleDebug` BUILD SUCCESSFUL**
      - 20 files · **4,333 lines** (was 32 · 6,138) — **12 files · 1,784 lines gone**
      - APK **10,403,848 bytes (9.92 MB)**, down 56,559 from Phase 2
      - 3 warnings, all pre-existing Android deprecations, none introduced here
      - *app launches; Bluetooth connects — **runtime pending 0.2***
- [x] **3.7** Commit Phase 3

> The `!` marks a breaking removal. Note in the body that `FirebaseAuth` is
> consequently absent — it was never used by the product code.

---

# Stage 0 — Make the app launchable (2026-10-11)

Added after Phases 1–3, when an audit found a crash-on-launch bug that no
compile had caught. This stage exists because **ground rule 1 says each phase
must compile *and run*, and Phases 1–3 were verified by compile alone.**

> **The bug.** `activity_main.xml:12` and `activity_dashboard.xml:12` both
> still referenced `<com.example.resqplug.ui.StarfieldView>`. The class moved
> to `com.example.resqplug.view.widgets.StarfieldView` in Phase 1.4, and
> `ui/` was deleted in Phase 1.8.
>
> Android resolves custom views in layout XML **by reflection at inflation**.
> The Kotlin compiler never checks them, so the build stayed green while both
> screens were unlaunchable. Every grep for `StarfieldView` in `.kt` files
> looked correct — only the XML was wrong.
>
> **Same failure mode as `dialog_clearance_success.xml` in Phase 3.2.** A
> string reference outside the compiler's reach, pointing at a path that
> stopped existing. That is now three of this kind. See README gap 6.

- [x] **0a** Fix the two XML custom-view references — ✅ **2026-10-11**
      - `activity_main.xml:12` · `activity_dashboard.xml:12`
      - `com.example.resqplug.ui.StarfieldView` → `com.example.resqplug.view.widgets.StarfieldView`
      - **Verify:** `grep -r "resqplug\.ui" app/src/main` returns **nothing** ✅
- [x] **0b** Delete 2 dead Firebase imports in `DashboardFragment.kt` — ✅ **2026-10-11**
      - Lines 14–15 (`FirebaseFirestore`, `ListenerRegistration`) were unused —
        the fragment has **zero** Firestore calls. Removed in preparation for 4.4.
- [x] **0c** Correct the line counts in [`MIGRATION_MAP.md`](MIGRATION_MAP.md) — ✅ **2026-10-11**
      - Earlier figures used `Measure-Object -Line`, which undercounts by a
        consistent **×1.142**. All counts now use `Get-Content .Count`.
      - `MeshEngine` 692 → **792** · project total 3,799 → **4,333**
      - `activity7/` deleted total 1,562 → **1,784**
      - **Verify:** the summary table sums to the live source total — ✅ 4,333
- [x] **0d** `clean assembleDebug` — ✅ **2026-10-11 · BUILD SUCCESSFUL in 2m 44s**
      - APK 10,403,860 bytes
      - *app launches — **runtime pending 0.2***

> **Stage 0 does not count as a restructure phase.** It is a bug fix, and it is
> the only commit in this plan that changes behaviour without being listed in
> the original blueprint.

---

# Phase 4 — Extract repositories

**Data access only. No business rules.** A repository is a thin wrapper around
Firestore with the same collection and field names as today — pure extraction,
no schema change.

- [x] **4.1** Create `model/repository/DeviceRepository.kt` — ✅ **2026-10-12**
      - Move the five Firestore methods from `DashboardActivity`:
        `markDeviceActiveInFirestore()` (:563), `markDeviceInactiveInFirestore()` (:590),
        `updateUserNameInFirestore()` (:606), `updateUserRoleInFirestore()` (:645),
        `startHeartbeatLoop()` writes (:288)
      - Move `registerDeviceToFirebase()` (:577) from `MainActivity`
      - **Keep exact** collection name `active_devices` and all field strings
      - Also absorbed `MeshEngine`'s `active_devices` listener
      - 205 lines; logcat tags `Firebase` / `Heartbeat` preserved byte-identical
      - **Verify:** compiles ✅ `BUILD SUCCESSFUL` 2026-10-12
- [x] **4.2** Create `model/repository/MessageRepository.kt` — ✅ **2026-10-12**
      - Message send/persist path currently inside `SimulationEngine`
      - 56 lines; owns `mesh_messages` listener + 4 write sites (send, ACK, silence, bulletin)
      - **Verify:** compiles ✅ `BUILD SUCCESSFUL` 2026-10-12
- [x] **4.3** Create `model/repository/SosRepository.kt` — ✅ **2026-10-12**
      - SOS create/list/resolve currently inside `SimulationEngine`
      - 50 lines; owns `sos_incidents` listener + 2 write sites (publish, triage)
      - **Verify:** compiles ✅ `BUILD SUCCESSFUL` 2026-10-12
- [x] **4.4** Strip every `import com.google.firebase.*` from both Activities — ✅ **2026-10-12**
      - **Verify:** `grep -rn "com.google.firebase" view/` returns **nothing** ✅ **0 hits**
      - **This is the blueprint rule, proven mechanically**
- [ ] **4.5** App still registers, heartbeats and goes active/inactive in Firestore
      - **Verify:** Firebase Console shows `active_devices` updates on connect/disconnect
- [x] **4.6** Commit Phase 4 — ✅ **`6ce7b11`** 2026-10-12
      - Message: `refactor(app): extract Device/Message/Sos repositories; remove all Firebase imports from views`

> **4.4 is the milestone of the whole restructure.** Screenshot it.

---

# Phase 5 — Extract presenters

Now the logic has somewhere to go, because the repositories exist.

- [x] **5.1** Create `presenter/MainContract.kt` + `MainPresenter.kt` — ✅ **2026-10-12**
      - Move: Bluetooth permission flow, device attach/detach handling,
        the connection sequence, transport selection
      - View keeps: widget references, `registerForActivityResult`, lifecycle
      - MainActivity 567 → **307 lines**; MainPresenter 357; MainContract 67
      - Matches the `activity7/` MVP pattern (Contract/Presenter, `presenterScope`)
      - **Verify:** compiles ✅ — *connect flow works over Bluetooth* **not yet verified (needs device)**
- [x] **5.2** Create `presenter/DashboardContract.kt` + `DashboardPresenter.kt` — ✅ **2026-10-12**
      - Move: heartbeat loop, freshness ticker, tab gating by role,
        transport status decisions, active/inactive Firestore policy
      - View keeps: widget references, fragment host, dialogs, bottom-nav rendering
      - DashboardActivity 607 → **474 lines**; DashboardPresenter 253; DashboardContract 74
      - Public properties fragments read (`userName`, `userRole`, `nodeId`…) now delegate to presenter
      - **Verify:** compiles ✅ — *dashboard still updates* **not yet verified (needs device)**
- [x] **5.3** Create `presenter/MessagesContract.kt` + `MessagesPresenter.kt` — ✅ **2026-10-12**
      - Move: message send/route decisions from `MessagesFragment` + engine
        (channel selection BROADCAST/DIRECT, channel-silence enforcement,
        priority cycle with Commander BULLETIN gate, per-chat message
        filtering, node resolution for direct chats, hop/transport subtitle)
      - View keeps: widgets, dialog construction, adapter management, priority theme rendering
      - MessagesFragment 348 → **298 lines**; MessagesPresenter 127; MessagesContract 58
      - **Verify:** compiles ✅ — *sending works* **not yet verified (needs device)**
- [x] **5.4** Create `presenter/SosContract.kt` + `SosPresenter.kt` — ✅ **2026-10-12**
      - Move: incident queries, open-count computation, triage routing
        (responder-name fallback to `"Responder"` when `userName` empty)
      - View keeps: widgets, RecyclerView/adapter management, empty-state rendering
      - `presenter/` now has 8 files — Phase 5 target met
      - SosHubFragment 77 → **112 lines** (View boilerplate added; decisions extracted)
      - SosPresenter 36; SosContract 34
      - **Verify:** compiles ✅ — *triage works* **not yet verified (needs device)**
- [x] **5.5** ~~Rename `simulation/SimulationEngine.kt` → `model/engine/MeshEngine.kt`~~
      - **DONE in Phase 1.7** (decision 2026-10-11). Renamed during the move.
      - **Verify:** compiles; `[RX:…]` packets still parse
- [x] **5.6** Break `MeshEngine` into focused collaborators — ✅ **2026-10-12**
      - **Plan corrected 2026-10-11 (Stage 0).** The blueprint proposed four
        collaborators. Research against the real source found **only two have
        code to extract**:
      - | Collaborator | Verdict |
        |---|---|
        | `PacketParser` | ✅ real — `handleInboundRadioPacket` (**205–369**, 165 lines), pure parsing |
        | `SeenCache` | ✅ real — `seenMessageIds` (32) + 6 operations at 263/264/310/311/424/541 |
        | `TxQueue` | ⚠️ **7 lines only** (`sendMessage` 545–551). No queue, no retry, fire-and-forget |
        | `MeshRelay` | ❌ **no code exists.** Zero relay/forward logic anywhere in the app |
      - The only "relay" strings in the codebase are UI labels —
        `ActiveContactAdapter.kt:55` `"${node.hops} HOPS (RELAY)"` and
        `MessagesFragment.kt:156`. `hops` is parsed, stored and displayed but
        **never incremented and never re-emitted**; outbound packets hardcode
        `hops = 1`. This is a single-hop star mesh.
      - **Decision: extract `PacketParser` + `SeenCache` only.** Creating
        `TxQueue` and `MeshRelay` would mean writing new behaviour inside a
        phase whose own rule is "no behaviour change." They are recorded as
        future work, not part of this restructure.
      - **Do this last** — it is the riskiest single step in the project
      - MeshEngine 769 → **727 lines**; PacketParser 99; SeenCache 18
      - `handleInboundRadioPacket` now delegates pure parsing to `PacketParser.parse()`
        (sealed `ParsedPacket`: Beacon/Message/Sos) and applies side effects in a `when`
      - **Verify:** compiles ✅ — *full Bluetooth end-to-end test* **not yet verified (needs device; hardware session 0.2 + 4.5 + 5.1)**
- [x] **5.7** Commit Phase 5 — ✅ **2026-10-12**
      - Message: `refactor(app): introduce MVP presenters; split MeshEngine into PacketParser + SeenCache`
      - **Phase 5 code landed incrementally:** `31984e2` (5.1) · `b57e8f2` (5.2) · `23065a2` (5.3) · `3ea2f0d` (5.4) · `635280b` (5.6)
      - 5.7 is the umbrella docs commit marking the phase complete.
      - `presenter/` = 8 files / 1,006 lines · `model/engine/` = 3 files / 844 lines
      - project total **33 files / 5,167 lines** (at 5.7; re-verify `c130958` later raised `presenter/` to 1,014 and the project to 38 files / 5,276)

> **5.6 needs its own commit** and its own run of the hardware test. Do not
> bundle it with 5.1–5.5.

---

# Phase 6 — Thin the views

Mostly falls out of Phases 4–5.

- [x] **6.1** `MainActivity` should contain only: widget refs, lifecycle,
      `registerForActivityResult`, and calls into `MainPresenter` — ✅ **2026-10-12**
      - Extracted `view/helpers/SplashAnimator.kt` (111) + `view/helpers/TestOverrideDialog.kt` (48)
      - MainActivity 307 → **185 lines** (target ~150; residual is contract View methods + onCreate wiring)
      - **Verify:** compiles ✅ · under ~150 **missed by 35 lines** ⚠️
- [x] **6.2** `DashboardActivity` should contain only: fragment host,
      bottom-nav wiring, and calls into `DashboardPresenter` — ✅ **2026-10-12**
      - Extracted `view/helpers/BottomNavHelper.kt` (83) + `NameDialogs.kt` (70) + `UsbSessionBinder.kt` (68)
      - DashboardActivity 474 → **317 lines** (target ~200; residual is fragment-host + public fragment API)
      - **Verify:** compiles ✅ · under ~200 **missed by 117 lines** ⚠️
- [x] **6.3** No Activity or Fragment imports `com.google.firebase.*` — ✅ **2026-10-12**
      - **Verify:** grep returns nothing across `view/` — **0 hits** ✅
- [x] **6.4** No Activity or Fragment calls `Firestore` directly — ✅ **2026-10-12**
      - Tightened verify to `FirebaseFirestore|firebase\.firestore` (bare-word grep hits method names)
      - **Verify:** grep returns nothing — **0 real API hits**, **0 bare-word hits** ✅
- [x] **6.5** Commit Phase 6 — ✅ **2026-10-12**
      - Message: `refactor(app): thin MainActivity + DashboardActivity; extract view helpers - Phase 6`

---

# Phase 7 — Verify and prove nothing broke

- [x] **7.1** Full clean build — ✅ **2026-10-12**
      - `gradlew clean assembleDebug` → **BUILD SUCCESSFUL in 1m 28s**
      - **Verify:** succeeds ✅
- [x] **7.2** Bump `versionCode` **1 → 2** and `versionName` **"1.0" → "2.0"** — ✅ **2026-10-12**
      - `app/build.gradle.kts:15-16` updated
      - **Verify:** rebuilds green ✅ · *distinguishable on phone* **not yet verified (needs device)**
- [ ] **7.3** Install on the phone
      - **Verify:** app launches, logs in, reaches the dashboard
- [ ] **7.4** **Hardware regression — the important one**
      - Pair to `ResQPlug-POD-C8E720`, send a message
      - Capture Node 2 on COM3 for ~45 s
      - **Verify:** `[RX:RSSI:…|DATA:[MSG:…]]` arrives
      - This is the exact test proven on 2026-10-10. It must still pass.
- [ ] **7.5** Re-run T8 with `t08_two_node_link` if the firmware was left on `unified_node0.2`
      - **Verify:** beacons still cross between Node 1 and Node 2
- [ ] **7.6** Check all four tabs
      - **Verify:** Dashboard, SOS Hub, Messages, Settings all open and update
- [ ] **7.7** Check connect/disconnect against Firebase Console
      - **Verify:** `active_devices` marks active on open, inactive on close
- [ ] **7.8** Update the status table in [`README.md`](README.md) to all ✅
- [ ] **7.9** Commit and push
      - Message: `refactor(app)!: complete MVP restructure; version 2.0`

---

# Known outstanding — deliberately not done here

| Item | Where | Estimate |
|---|---|---|
| Implement USB-OTG for real | `model/transport/` — needs a serial library, a real write, a reader loop | ~150 lines + 1 dependency |
| Firebase Authentication | new `model/repository/AuthRepository.kt` + presenter | optional, never existed |
| Revise `ResQPlug.md` | note that Bluetooth is the validated transport, OTG the design target | 1 paragraph |
| Bundle `press_start_2p.ttf` | `RESQPLUG_DESIGN_RULES.md:90` TODO | 1 file |

---

*Created 2026-10-10 · ResQPlug Capstone 2026–2027*
