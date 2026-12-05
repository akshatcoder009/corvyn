# Changelog — Corvyn

All notable milestones and builds for **Corvyn** (`com.kio.corvyn`) are recorded here so any new session or GitHub checkout has full history.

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
