# Changelog — Corvyn

All notable milestones and builds for **Corvyn** (`com.kio.corvyn`) are recorded here so any new session or GitHub checkout has full history.

---

## [1.2.2] — 2026-12-06

### Removed `Hide Launcher Icon` & Fixed Unexpected Pop-Up / Biometric Exit Race
- **Removed `Hide launcher icon` (`CorvynModels.kt`, `CorvynPrefs.kt`, `LauncherIconController.kt`, `SettingsScreen.kt`, `HomeScreen.kt`):**
  - Removed the `Hide launcher icon` option and `IconMode.HIDDEN` completely so Android 10+ never synthesizes a `"Corvyn" -> App info` fallback icon in the app drawer.
  - `LauncherIconController` now switches cleanly between `IconMode.CORVYN` (`.launcher.default`) and `IconMode.CALENDAR` (`.launcher.calendar`), and `CorvynPrefs.loadState()` automatically removes any legacy `hideLauncherIcon` preference on upgrade.
  - Quick Settings tiles (`Open Corvyn` / `Calendar` and `Corvyn`), the 1×1 Quick Open widget, and the secret dialer code (`*#*#267896#*#*`) remain available for fast access.
- **Fixed Background Biometric Prompt, Accidental Volume Roll Pop-Ups & Boot Intro Freeze (`MainActivity.kt`, `CorvynIntro.kt`, `LockScreen.kt`, `HomeScreen.kt`, `KeyMappingDetector.kt`):**
  - Added `isActivityForeground` gating on `LockScreen`'s auto-biometric launch (`allowBiometricPrompt = !showBootIntro && isActivityForeground`) and incremented `bootEpoch` in `onUserLeaveHint()` so `BiometricPrompt` never pops up while the user is leaving the app to the Home screen.
  - Keyed `CorvynIntroOverlay` cleanly on `key(bootEpoch)`, drove the handoff with `LaunchedEffect(bootEpoch, introFinishing)` (replacing untracked `scope.launch`), accumulated frame deltas strictly inside `repeatOnLifecycle(Lifecycle.State.RESUMED)`, and keyed `LockScreen` / `HomeScreen` entrance clocks on `introEpoch` so rapid app switching, backgrounding, or screen-off can never freeze the boot animation.
  - Tightened `KeyMappingDetector.SIMULTANEOUS_ROLL_WINDOW_MS` from `220 ms` to `85 ms` so normal sequential volume adjustments (`Vol+` then `Vol-`) never misfire and launch `SecurityAuthForQSActivity`.

---

## [1.2.1] — 2026-12-06

### Amarok-Matched Icon Hide vs Calendar Disguise Mutual Exclusion & Dialer Fix
1. **Mutually Exclusive `Hide launcher icon` vs `App disguise (Calendar)` (`LauncherIconController.kt`, `CorvynPrefs.kt`, `SettingsScreen.kt`):**
   - **Found:** Keeping `Hide launcher icon` and `App disguise (Calendar)` toggleable simultaneously caused `LauncherIconController` to override `Hide launcher icon` with `.launcher.calendar` on Android 10+, preventing the launcher icon from actually hiding and causing mode interference.
   - **Fixed (matching Amarok's `PrivacyCategory` & `LauncherIconController`):** `Hide launcher icon` and `App disguise (Calendar)` are now strictly mutually exclusive:
     - Enabling **Hide launcher icon** turns OFF and disables **App disguise (Calendar)**, disables both `.launcher.default` and `.launcher.calendar` (`IconMode.HIDDEN`), and shows a 5-second countdown confirmation dialog highlighting the secret dialer code **`*#*#267896#*#*`** (`267896` = `corvyn` on T9 keypad) with one-tap copy, Quick Tile, and Quick Open widget access.
     - Enabling **App disguise (Calendar)** turns OFF and disables **Hide launcher icon**, enables `.launcher.calendar` (`IconMode.CALENDAR`), and immediately arms Calendar Disguise.
     - Legacy dual-enabled preferences from older builds are automatically sanitized on startup.
2. **Dialer & Key Mapping Polish (`DialerReceiver.kt`, `CorvynKeyAccessibilityService.kt`):**
   - Hardened `DialerReceiver` to validate `android.provider.Telephony.SECRET_CODE`, clear any pending background lock suppression, and always arm `lockAndDisguise()` before starting `MainActivity`.
   - Overrode `CorvynKeyAccessibilityService.onUnbind()` so toggling the Accessibility service off updates live status immediately.

---

## [1.2.0] — 2026-12-06

### Stealth, Calendar Disguise, Quick Tile & Recents Bug Fixes
1. **Quick Tile / Re-Entry Bypassing Calendar Disguise & Password (`MainActivity.kt`, `OpenCorvynQSTileService.kt`, `StealthOpenWidget.kt`, `DialerReceiver.kt`, `QuickHideService.kt`):**
   - **Found:** `MainActivity` uses `launchMode="singleTask"`, and `onNewIntent()` only checked `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`. Launching from the Quick Settings tile (`OpenCorvynQSTileService`), long-pressing the Hide/Unhide tile (`QS_TILE_PREFERENCES`), tapping the widget, or using the dialer code while the task was paused (e.g., notification shade pulled down) or excluded from Recents delivered `onNewIntent()` without re-arming `lockAndDisguise()`, opening straight into the Vault.
   - **Fixed:** `MainActivity.onNewIntent()` now unconditionally clears `suppressNextLock`, calls `lockAndDisguise()`, increments `bootEpoch`, and refreshes privacy flags; `OpenCorvynQSTileService.onClick()` also pre-arms `lockAndDisguise()` and passes `EXTRA_FORCE_DISGUISE_GATE`; `onUserLeaveHint()` always locks regardless of which stealth flags are active.
2. **All-Stealth-Toggles Clash (`CorvynModels.kt`, `CorvynPrefs.kt`, `SecurityManager.kt`, `LauncherIconController.kt`, `SettingsScreen.kt`):**
   - **Found:** Enabling all toggles under *Security & Stealth* turned on `disableSecurityWhenUnhidden`, which silently bypassed Calendar Disguise, App Lock Password, Launcher Icon Disguise (causing Android 10+ to fall back to a synthetic `"Corvyn"` App Info icon), and Quick Tile Disguise whenever the vault was unhidden.
   - **Fixed:** Removed `disableSecurityWhenUnhidden` and cleaned up legacy preference keys on upgrade so Calendar Disguise, App Password, Hide Launcher Icon, Block Screenshots, and Hide from Recents always work together without clashing.
3. **Vault Flash During Re-Lock & Recents / Task Metadata Leaks (`MainActivity.kt`, `Motion.kt`, `SecurityAuthForQSActivity`, `AndroidManifest.xml`, `OpenCorvynQSTileService.kt`, `CorvynQSTileService.kt`):**
   - **Found:** `AnimatedContent` faded out the Vault over ~190 ms when re-arming `DISGUISE`/`LOCK`; `SecurityAuthForQSActivity` shared `MainActivity`'s task affinity; Quick Tiles kept the raven icon and `SettingsScreen` hardcoded `"Open Corvyn"` in the Add Tile prompt; and `MainActivity`'s Recents task description exposed `"Corvyn"` even when Calendar Disguise was active.
   - **Fixed:** Made re-lock transitions (`VAULT -> DISGUISE` / `LOCK`) instant (`EnterTransition.None togetherWith ExitTransition.None`), isolated `SecurityAuthForQSActivity` with `android:taskAffinity=""`, added dynamic `R.drawable.ic_qs_calendar` Quick Tile icon + `"Calendar"` task description (`setTaskDescription`), and added a 15-second TTL + `onScreenOff()` wipe for `suppressNextLock` (`AutoHideScheduler.kt`).

### Removed G-Motion Gestures & Added Global Volume Key Mapping
- **Removed Every Gesture:** Deleted `GMotionDetector.kt`, `GMotionCoordinator.kt`, `GesturesScreen.kt`, and all motion sensor listeners, preferences, and background sensor wakeups.
- **Added System-Wide Volume Key Mapping (`KeyMappingDetector.kt`, `KeyMappingCoordinator.kt`, `CorvynKeyAccessibilityService.kt`, `KeyMappingScreen.kt`):**
  - Powered by a lightweight `AccessibilityService` (`flagRequestFilterKeyEvents`, zero screen-content reading) so mapped Volume shortcuts work everywhere — inside or outside Corvyn — plus an automatic in-app `MainActivity.dispatchKeyEvent` fallback.
  - Supports **Simultaneous Volume Up + Volume Down**, **Double-Press Volume Up**, and **Double-Press Volume Down**.
  - Strictly provides **Off**, **Hide Files**, and **Unhide Files** actions (**no Toggle option**) with optional unlock verification, crisp double-thump haptic feedback, and a **Live Key Tester** pad.

### Performance & Efficiency Optimizations + Stress Testing
- **I/O & Main Thread:** Increased `ObfuscateFileHider.invertWholeFile` buffer from `1 KB` to `64 KB` (64× fewer syscalls on large text files); moved password removal (`prefs.setPassword(null)`) off the Main UI thread; eliminated idle foreground `QuickHideService` notifications/wakeups when neither Quick Hide notification nor `FolderWatchManager` is needed.
- **Rendering:** Replaced `Float.pow(0.75f)` and Double boxing in `NiagaraArtwork.kt` with `sqrt(sin(Float))` and pre-remembered sheen gradient colors in `CorvynIntro.kt`.
- **Stress Testing & Verification:** Caught and fixed a first-boot `lastAnyTriggerMs == 0L` cooldown bug via `CorvynStressTest` (6 JUnit4 tests including 10,000 randomized key-event sequences), passed `testReleaseUnitTest` + `lintVitalRelease` + `assembleRelease` (`1.93 MB`), and verified 24× rapid ADB entry cycles on Motorola Edge 20 (Android 13) with `27.6 MB` PSS, 1 active activity, `"Calendar"` task description, and zero `AndroidRuntime:E` crashes.

---

## [1.1.0] — 2026-12-06

### Bugs Found & Fixed (Full Stealth Stress-Test & Device Audit)
1. **Quick Settings Long-Press & `Hide Launcher Icon` vs `App Info (Uninstall / Force stop)` Bug (`AndroidManifest.xml`, `LauncherIconController.kt`, `SettingsScreen.kt`):**
   - **Found:** `MainActivity`'s `QS_TILE_PREFERENCES` `<intent-filter>` lacked `<category android:name="android.intent.category.DEFAULT" />`, causing `cmd package resolve-activity` to return `No activity found` and Android SystemUI to fall back to the `InstalledAppDetails` ("Uninstall / Force stop") screen on Quick Tile long-press. Furthermore, enabling both `Calendar Disguise` and `Hide launcher icon` disabled `.launcher.calendar`, triggering Android 10+'s synthetic `AppDetailsActivity` fallback with Corvyn's real icon/name in the drawer.
   - **Fixed:** Added `CATEGORY_DEFAULT` to `QS_TILE_PREFERENCES`; updated `LauncherIconController` so active `Calendar Disguise` keeps `.launcher.calendar` enabled on Android 10+ instead of exposing a synthetic `AppDetailsActivity` ("Corvyn") entry; and documented the Android 10+ OS rule clearly inside `SettingsScreen`.
2. **Quick Settings Tile Disguise Leaks (`OpenCorvynQSTileService.kt`, `CorvynQSTileService.kt`):**
   - **Found:** Both Quick Tiles displayed `"Open Corvyn"` / `"Corvyn"` even when `App disguise (Calendar)` was enabled.
   - **Fixed:** Both tiles now dynamically switch to `"Calendar"` / `"Open"` while Calendar Disguise is active.
3. **Recents Hide & Fallback-to-Calendar Hardening (`MainActivity.kt`):**
   - **Found:** Android captures the Recent Apps snapshot before `onStop()` finishes recomposing, allowing the unlocked Vault UI to appear in Recents previews or on relaunch from Recents history when `hideFromRecents` or `enableDisguise` was active.
   - **Fixed:** Added `onUserLeaveHint()` immediate `lockAndDisguise()`, `onNewIntent()` / `onCreate()` `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` guard (guaranteeing any launch from Recents lands on Calendar Disguise or Lock), `FLAG_SECURE` enforcement when `hideFromRecents` is enabled, and `setExcludeFromRecents()` sync in `onCreate`/`onResume`.
4. **Biometric Prompt Racing Over Boot Splash (`MainActivity.kt`, `LockScreen.kt`):**
   - **Found:** When `App Lock` + `Biometric` (+ optional `Disguise`) were enabled, `LockScreen` auto-launched `BiometricPrompt` behind the opaque `CorvynIntroOverlay` curtain, allowing unlock to transition `LOCK -> VAULT` mid-intro flight.
   - **Fixed:** Added `allowBiometricPrompt = !showBootIntro` so `BiometricPrompt` waits cleanly until the boot crest lands on `LockScreen`.
5. **Transient QS/Gesture Unlock Bypass & Missing `FLAG_SECURE` (`SecurityAuthForQSActivity.kt`):**
   - **Found:** Unlocking via Quick Tile or G-Motion gesture called `markUnlockedBiometric()`, leaving `securityManager.unlocked == true` permanently after `SecurityAuthForQSActivity.finish()` and omitting `FLAG_SECURE`.
   - **Fixed:** `SecurityAuthForQSActivity` now verifies credentials transiently without unlocking `MainActivity`'s vault session and honors `FLAG_SECURE`.
6. **`suppressNextBackgroundLock` Leak After Permission Dialogs (`SecurityManager.kt`, `MainActivity.kt`):**
   - **Found:** System overlay dialogs (`POST_NOTIFICATIONS`, `"Add Quick Tile"`) trigger `onPause()` -> `onResume()` without `onStop()`, leaving `suppressNextLock = true` until the next full app exit and accidentally bypassing one background lock.
   - **Fixed:** Cleared `suppressNextLock` automatically in `MainActivity.onResume()` and added non-consuming `isSuppressingBackgroundLock()` for `onUserLeaveHint()`.
7. **Silent Data Corruption Risk on Long Filenames in `ObfuscateFileHider` (`FileHider.kt`):**
   - **Found:** `invertWholeFile` / `invertFileHeader` ran *before* `renameFilename()`, and `renameTo()` ignored its `Boolean` return value. Filenames exceeding Android's 255-byte `NAME_MAX` after Base64 expansion (~185+ bytes) failed `renameTo()` silently while leaving bytes inverted without `!crv1`/`!crv2` tags.
   - **Fixed:** Enforced `<= 250`-byte UTF-8 target length checks, moved `renameTo()` *before* content inversion (with automatic rollback on failure), and added byte-revert safety on failed `unhide()` renames.
8. **Main-Thread Disk & Crypto Stalls Under Stress (`FolderWatchManager.kt`, `SetHideFilesScreen.kt`, `HiderEngine.kt`, `CorvynPrefs.kt`, `LockScreen.kt`, `SettingsScreen.kt`):**
   - **Found:** `FolderWatchManager.syncWatching()` ran recursive `walkTopDown()`, `SetHideFilesScreen` ran `File.list()`, `CorvynPrefs` initialized `EncryptedSharedPreferences` MasterKey on launch, and `LockScreen`/`SettingsScreen` ran 50,000-iteration PBKDF2 all synchronously on the Main UI Thread.
   - **Fixed:** Moved `syncWatching()`, `SetHideFilesScreen` counts, `HiderEngine.syncSystemSurfaces()`, and PBKDF2 hashing/verification to background `IO`/`Default` dispatchers, cached `hasPassword` safely to skip synchronous Keystore init at boot, and added storage-root guard in `StoragePathResolver`.
9. **44% 144Hz Janky Draw Commands & Stress Frame Drops (`NiagaraArtwork.kt`, `GMotionDetector.kt`):**
   - **Found:** `dumpsys gfxinfo` measured `9,093` slow draw commands (`44.07%` janky frames at 144Hz `6.94 ms` budget) caused by continuous `moteClock` invalidating full-screen mountain Bezier paths + `withTransform { rotate(...) }` forcing CPU path re-tessellation on `CorvynMinimalLogo`. Also `GMotionDetector` used wall-clock `System.currentTimeMillis()` with zero batching (`216` sensor events/sec).
   - **Fixed:** Split `NiagaraRidgeBackdrop` into a static/state-cached `RidgeLayer` + isolated `MotesLayer`, moved `CorvynMinimalLogo` rotation/float/scale strictly into GPU `Modifier.graphicsLayer`, paused idle ambient ticks completely in `PowerManager.isPowerSaveMode`, and upgraded `GMotionDetector` to monotonic `event.timestamp` with 20 ms sensor FIFO batching.

---

## [1.0.0] — 2026-12-05

### Initial Build & Feature Parity
- Reverse-engineered `deltazero.amarok` (v0.10.1) into `reverse-eng/` (excluded from Git via `.gitignore`) to capture full file-hiding, stealth, and automation capabilities.
- Built **Corvyn** (`com.kio.corvyn`) in `E:\corvyn-app` using Kotlin, Jetpack Compose, Material Design 3, and R8 Full Mode (`release/Corvyn.apk`).

### Niagara Launcher Aesthetic Redesign
- Switched to an OLED monochrome theme (`#07080B` background, `#FFFFFF` primary, `#939AA7` slate metadata) with a procedural `NiagaraRidgeBackdrop`.
- Created the minimal white geometric raven-wing emblem (`CorvynMinimalLogo`) across the UI, widgets, QS tiles, and `#000000` AMOLED adaptive launcher icon.
- Redesigned `HomeScreen` to match Niagara Launcher's editorial header + bottom-left monochrome list with staggered spring entrance and `niagaraRowTouch` magnetic glide.
- Improved `CalendarDisguiseScreen` exit ergonomics (larger Year touch target + 5-tap fallback alongside long-press, plus `CorvynApplication.onCreate()` launcher alias auto-sync).

### Focused File Vault, Auto-Hide New Files & No-Dial Hidden Access
- **Removed App Hiding & Panic Button:** Removed Shizuku, Root AppHider, Dhizuku, DSM, Xposed/XHide, `:xposed-stub`, `SetHideAppsScreen`, and the `SYSTEM_ALERT_WINDOW` floating panic button to keep Corvyn lean and focused on File Vault protection.
- **Auto-Hide New Files (`FolderWatchManager`):** Added recursive `FileObserver` monitoring across hidden folders so newly created, copied, or moved files/folders are automatically hidden after a `450 ms` settle debounce (skipping `.pending-*` / `.tmp` files).
- **Easy No-Dial Access:** Added `OpenCorvynQSTileService`, in-app `StatusBarManager.requestAddTileService` shortcut, long-press-to-open on `CorvynQSTileService`, and `StealthOpenWidget` (1×1 quick open widget).

### Tactile Fluid Motion, Living Emblem & Apple-Grade Boot Splash
- **Every-Launch Opening Splash & Hero Crest Flight (`CorvynIntroOverlay`):** Plays the precision `PathMeasure` outline-to-fill emblem draw, eye gleam halo, optical tracking `"Corvyn"` + `"by kio"` staggered entrance, and diagonal titanium sheen sweep, then curves the hero crest along a weighted physics spring (`damping = 0.89, stiffness = 185`) directly into the `HomeScreen` (or `LockScreen`) crest while dissolving `#07080B` seamlessly into the Niagara horizon.
- **Zero-Recomposition Engine & Light Mode Fix (`NiagaraArtwork`, `CorvynIntro`, `Theme`, `Motion`, `CorvynControls`):** Replaced 22 boot `Animatable` coroutines with one `masterMs` frame clock; removed the `RuntimeShader` mist pass (which previously drew dark `#07080B` over Light Mode and burned extra GPU ALU cycles) in favor of pure pre-cached radial mist washes over `MaterialTheme.colorScheme.surface` with crisp `#0C0E14` / `#F7F8FB` Light Mode contrast; switched `CorvynMinimalLogo` sheen to single-pass `clipPath` (zero `Offscreen` FBOs); eliminated `Modifier.composed` and per-frame recompositions across switches, chips, row touches, and radar rings; and flattened `SettingsScreen` & `GesturesScreen` to single-pass `verticalScroll`/`horizontalScroll` containers for locked framerate even in Battery Saver Mode.

### G-Motion Hardware Gestures & Crisp Haptics
- Added `GMotionDetector` & `GMotionCoordinator` supporting **Double Twist** (`TYPE_GYROSCOPE`), **Shake** (`TYPE_LINEAR_ACCELERATION` / high-pass accelerometer), and **Double Back Tap** (`100 Hz` Z-axis impulse + gyro stillness gate).
- Added `GesturesScreen` with a **Live Gesture Tester**, per-gesture actions (`Off`, `Toggle`, `Hide`, `Unhide`), sensitivity levels (`Low`, `Medium`, `High`), screen-on battery guard, and optional unlock check.
- Upgraded gesture haptic confirmation to a full-amplitude (`255`) double-thump waveform (`42ms` + `72ms`) with `VibrationAttributes.USAGE_NOTIFICATION`.
