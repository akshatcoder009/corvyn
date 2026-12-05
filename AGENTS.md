# AGENTS.md — Developer & AI Context for Corvyn

This file gives any new coding agent, developer, or future session immediate full context on **Corvyn** (`com.kio.corvyn`, crafted by **kio**).

---

## 1. Identity & Scope
- **App Name:** Corvyn (`com.kio.corvyn`)
- **Purpose:** Minimal, Niagara Launcher-styled Android **File Vault** with real-time automatic new-file protection, global **Volume Key Mapping** (`AccessibilityService`), and stealth access modes.
- **Explicit Scope Boundaries (Do Not Re-Add Unless Requested):**
  - **No App Hiding:** Shizuku, Root AppHider, Dhizuku, DSM, and Xposed/XHide were intentionally removed. Corvyn focuses exclusively on **File Hiding**.
  - **No Panic Button Overlay:** Floating `SYSTEM_ALERT_WINDOW` panic button was intentionally removed.
- **Target Device & Baseline:** Developed and verified on **Motorola Edge 20** (`berlin_global`, `192.168.1.2:5555`, `compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`).

---

## 2. Local Toolchain (Windows)
- `JAVA_HOME`: `C:\Users\ajha5\Android\jdk-17`
- `ANDROID_HOME`: `C:\Users\ajha5\AppData\Local\Android\Sdk` (`platforms;android-34`, `build-tools;34.0.0`)
- `ADB`: `E:\platform-tools\adb.EXE`
- `Gradle`: `8.7` via `.\gradlew.bat`
- **Build release APK:**
  ```powershell
  .\gradlew.bat assembleRelease --no-daemon
  Copy-Item app\build\outputs\apk\release\app-release.apk release\Corvyn.apk -Force
  ```
- **Install & Launch on connected phone:**
  ```powershell
  adb install -r release\Corvyn.apk
  adb shell am start -n com.kio.corvyn/.ui.MainActivity
  ```
- R8 Full Mode (`android.enableR8.fullMode=true`) + resource shrinking (`en`-only) are enabled in `gradle.properties` and `app/build.gradle.kts`.

---

## 3. Mandatory Post-Change Workflow (Every Session Must Follow)
Whenever **any** code, resource, UI, or behavior change is made to Corvyn:
1. **Rebuild & Sync Release APK:** Run `.\gradlew.bat assembleRelease --no-daemon` and copy `app\build\outputs\apk\release\app-release.apk` to `release\Corvyn.apk`.
2. **Install & Smoke-Check (when device connected):** Install `release\Corvyn.apk` via ADB, launch `com.kio.corvyn`, and confirm zero `AndroidRuntime:E` crashes in `logcat`.
3. **Update Repo Documentation:** Update `CHANGELOG.md` with the change summary and update `AGENTS.md` / `README.md` if architecture, files, features, or settings changed, so the project folder is always GitHub-ready and self-contained for the next session.

---

## 4. Core Architecture & Invariants (Do Not Break)
1. **UI, Boot Splash, Living Logo & Theme (`ui/theme/Theme.kt`, `ui/theme/Motion.kt`, `ui/components/`):**
   - Theme-adaptive Niagara Monochrome (`LocalDarkTheme`): OLED `#07080B` + `#FFFFFF` in Dark Mode, crisp Porcelain `#F7F8FB` + `#0C0E14` in Light Mode (plus Follow System / Night / Battery Saver / Android 12+ Dynamic Color).
   - `CorvynIntroOverlay` (`ui/components/CorvynIntro.kt`): Single-clock (`masterMs`) every-launch intro (`PathMeasure` draw, eye halo, `"Corvyn"` optical tracking compression, `"by kio"`, diagonal sheen, and weighted spring hero-crest flight into `HomeScreen`/`LockScreen`).
   - `NiagaraRidgeBackdrop` (`ui/components/NiagaraArtwork.kt`): Split-layer architecture separating a state-cached `RidgeLayer` (invalidates only on `isHidden`/`isProcessing` transitions) from an isolated `MotesLayer` particle overlay (auto-paused in Battery Saver and during hero flight).
   - `CorvynMinimalLogo`: Constantly alive monochrome crest using GPU `Modifier.graphicsLayer` rotation/hover/breath transforms, procedural blink, single-pass `clipPath` diagonal sheen (zero `CompositingStrategy.Offscreen` FBOs), plus interactive flap + pulse ring on tap (idle loop paused under Battery Saver).
   - `CorvynControls.kt` & `Motion.kt`: Zero-recomposition RenderThread motion (zero `Modifier.composed`, zero `by` continuous-animation delegates), flat single-pass scroll containers in `SettingsScreen`/`GesturesScreen`, liquid stretch-thumb `CorvynBouncySwitch`, `ladderItem` fades, and stacked depth `NavHost` transitions with `LocalReducedMotion`.
2. **File Hiding (`hider/filehider/FileHider.kt`, `hider/HiderEngine.kt`):**
   - Thread/mutex-serialized via `HiderEngine.mutex` with off-thread `syncSystemSurfaces()`.
   - **Obfuscation Mode:** Atomic rename-before-invert (`<= 250`-byte UTF-8 `NAME_MAX` guard with automatic rollback if content inversion fails; URL-safe Base64 `.` prefixed + `!crv`, `!crv1`, `!crv2` and Amarok legacy `!amk`, `!amk1`, `!amk2` decode support). Optional 8-byte header inversion (`!crv2`) and text content inversion (`!crv1`), preserving `lastModified` and skipping temporary files.
   - **NoMedia Mode:** Creates/removes `.nomedia` and triggers `MediaStoreHelper.scanDirectories`.
   - **Chmod Mode (Root):** Runs `su` `chmod -R 0` / `2770` on `/data/media/...` via `RootShell`.
3. **Auto-Hide Newly Added Files (`service/FolderWatchManager.kt`, `service/QuickHideService.kt`):**
   - Asynchronous recursive `FileObserver` (`syncWatching()` runs on `Dispatchers.IO`, zero UI-thread stalls) watching subdirectories up to depth 8 while `isHidden && autoHideNewFiles` is true; debounces `450 ms`.
4. **Volume Key Mapping (`key/KeyMappingDetector.kt`, `key/KeyMappingCoordinator.kt`, `service/CorvynKeyAccessibilityService.kt`, `ui/screens/KeyMappingScreen.kt`):**
   - Replaces all removed motion/sensor gestures with deterministic hardware volume key combinations (**Simultaneous Vol Up + Vol Down**, **Double-Press Vol Up**, **Double-Press Vol Down**).
   - Actions are strictly **Off**, **Hide Files**, or **Unhide Files** (no Toggle option).
   - Global system-wide detection via `CorvynKeyAccessibilityService` (`flagRequestFilterKeyEvents`) with an in-app `MainActivity.dispatchKeyEvent` fallback, optional unlock prompt, and double-thump haptic confirmation.
5. **Security, Disguise, Recents & No-Dial Hidden Access (`security/SecurityManager.kt`, `util/LauncherIconController.kt`, `ui/MainActivity.kt`):**
   - PBKDF2-HMAC-SHA256 (`50,000` iterations on `Dispatchers.Default`, fast cached `hasPassword` lookup so cold start avoids synchronous `MasterKey` init).
   - No `disableSecurityWhenUnhidden` bypass: Calendar Disguise and App Lock Password are **always** enforced when enabled, regardless of hidden state.
   - `MainActivity` re-arms Disguise/Lock in `onUserLeaveHint()`, `onStop()`, `onNewIntent()` (every Quick Tile / Widget / Launcher / Recents entry), `onCreate()`, and `AutoHideScheduler` (`ACTION_SCREEN_OFF`); transitions into `DISGUISE`/`LOCK` snap instantly (`EnterTransition.None togetherWith ExitTransition.None`); `SecurityAuthForQSActivity` runs in an isolated `taskAffinity=""` with `FLAG_SECURE`; `suppressNextLock` has a 15-second TTL and clears on `onResume()`/`onScreenOff()`.
   - `LauncherIconController` matches Amarok's exact mutually-exclusive `IconMode` (`CORVYN`, `CALENDAR`, `HIDDEN`): `Hide launcher icon` (`HIDDEN` = both `.launcher.default` & `.launcher.calendar` disabled, accessed via dialer `*#*#267896#*#*`, Quick Tile, or widget) and `App disguise (Calendar)` (`CALENDAR` = `.launcher.calendar` enabled) cannot be active at the same time (`CorvynPrefs` & `SettingsScreen` enforce mutual exclusion). `QS_TILE_PREFERENCES` includes `CATEGORY_DEFAULT` so tile long-press resolves directly to `MainActivity`.
   - Both `OpenCorvynQSTileService` and `CorvynQSTileService` dynamically mask their labels as `"Calendar"` and swap to `ic_qs_calendar` while Calendar Disguise is active; `MainActivity` also updates `setTaskDescription` dynamically.
   - **Calendar Disguise (`CalendarDisguiseScreen.kt`):** Exit via **long-pressing the Year number** OR **tapping the Year number 5 times**.
   - **Hidden Launcher Icon Access:** `OpenCorvynQSTileService`, long-press `CorvynQSTileService`, `StealthOpenWidget`, and backup dialer code `*#*#267896#*#*`.

---

## 5. Complete Source File Map
```text
corvyn-app/
├── AGENTS.md
├── CHANGELOG.md
├── README.md
├── .gitignore
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
├── release/
│   └── Corvyn.apk
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── drawable/
        │   │   │   ├── ic_calendar_background.xml
        │   │   │   ├── ic_calendar_foreground.xml
        │   │   │   ├── ic_launcher_background.xml   # #000000 AMOLED
        │   │   │   ├── ic_launcher_foreground.xml   # Pure #FFFFFF Corvyn crest
        │   │   │   ├── ic_qs_calendar.xml
        │   │   │   ├── ic_qs_tile.xml
        │   │   │   └── widget_bg.xml
        │   │   ├── layout/
        │   │   │   ├── stealth_open_widget.xml
        │   │   │   └── toggle_widget.xml
        │   │   ├── mipmap-anydpi-v26/
        │   │   ├── values/ & values-night/
        │   │   └── xml/
        │   │       ├── data_extraction_rules.xml
        │   │       ├── key_mapping_service.xml
        │   │       ├── stealth_open_widget_info.xml
        │   │       └── toggle_widget_info.xml
        │   └── java/com/kio/corvyn/
        │       ├── CorvynApplication.kt
        │       ├── data/
        │       │   ├── CorvynModels.kt
        │       │   └── CorvynPrefs.kt
        │       ├── hider/
        │       │   ├── HiderEngine.kt
        │       │   └── filehider/FileHider.kt
        │       ├── key/
        │       │   ├── KeyMappingCoordinator.kt
        │       │   └── KeyMappingDetector.kt
        │       ├── receivers/
        │       │   ├── ActionReceiver.kt
        │       │   ├── BootReceiver.kt
        │       │   └── DialerReceiver.kt
        │       ├── security/
        │       │   └── SecurityManager.kt
        │       ├── service/
        │       │   ├── AutoHideScheduler.kt
        │       │   ├── CorvynKeyAccessibilityService.kt
        │       │   ├── CorvynQSTileService.kt
        │       │   ├── FolderWatchManager.kt
        │       │   ├── OpenCorvynQSTileService.kt
        │       │   └── QuickHideService.kt
        │       ├── ui/
        │       │   ├── MainActivity.kt
        │       │   ├── SecurityAuthForQSActivity.kt
        │       │   ├── components/
        │       │   │   ├── CorvynControls.kt
        │       │   │   ├── CorvynIntro.kt
        │       │   │   └── NiagaraArtwork.kt
        │       │   ├── screens/
        │       │   │   ├── CalendarDisguiseScreen.kt
        │       │   │   ├── HomeScreen.kt
        │       │   │   ├── KeyMappingScreen.kt
        │       │   │   ├── LockScreen.kt
        │       │   │   ├── SetHideFilesScreen.kt
        │       │   │   └── SettingsScreen.kt
        │       │   └── theme/
        │       │       ├── Motion.kt
        │       │       └── Theme.kt
        │       ├── util/
        │       │   ├── LauncherIconController.kt
        │       │   ├── MediaStoreHelper.kt
        │       │   ├── RootShell.kt
        │       │   └── StoragePathResolver.kt
        │       └── widget/
        │           ├── StealthOpenWidget.kt
        │           └── ToggleWidget.kt
        └── test/java/com/kio/corvyn/
            └── CorvynStressTest.kt
```
