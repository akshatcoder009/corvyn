# AGENTS.md — Developer & AI Context for Corvyn

This file gives any new coding agent, developer, or future session immediate full context on **Corvyn** (`com.kio.corvyn`, crafted by **kio**).

---

## 1. Identity & Scope
- **App Name:** Corvyn (`com.kio.corvyn`)
- **Purpose:** Minimal, Niagara Launcher-styled Android **File Vault** with real-time automatic new-file protection, **G-Motion hardware gestures** (Double Twist, Shake, Double Back Tap), and stealth access modes.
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
   - `NiagaraRidgeBackdrop` (`ui/components/NiagaraArtwork.kt`): Ultra-lightweight pre-cached radial mist layers, drifting motes, and sculpted Niagara mountain ridges over `MaterialTheme.colorScheme.surface` (zero `RuntimeShader`, Battery-Saver 30fps cap, paused during hero flight).
   - `CorvynMinimalLogo`: Constantly alive monochrome crest with single-clock hover, blink, and single-pass `clipPath` diagonal sheen (zero `CompositingStrategy.Offscreen` FBOs), plus interactive flap + pulse ring on tap.
   - `CorvynControls.kt` & `Motion.kt`: Zero-recomposition RenderThread motion (zero `Modifier.composed`, zero `by` continuous-animation delegates), flat single-pass scroll containers in `SettingsScreen`/`GesturesScreen`, liquid stretch-thumb `CorvynBouncySwitch`, `ladderItem` fades, and stacked depth `NavHost` transitions with `LocalReducedMotion`.
2. **File Hiding (`hider/filehider/FileHider.kt`, `hider/HiderEngine.kt`):**
   - Thread/mutex-serialized via `HiderEngine.mutex`.
   - **Obfuscation Mode:** URL-safe Base64 no-padding filename encoding prefixed with `.` and tagged (`!crv`, `!crv1`, `!crv2`), while also decoding Amarok legacy marks (`!amk`, `!amk1`, `!amk2`). Optional 8-byte header bitwise inversion (`!crv2`) and text content inversion (`!crv1`, extension + enhanced content scan). Preserves `lastModified`. Skips temporary incomplete files (`.pending-*`, `.tmp`, `.part`, `.crdownload`, `.download`).
   - **NoMedia Mode:** Creates/removes `.nomedia` and triggers `MediaStoreHelper.scanDirectories`.
   - **Chmod Mode (Root):** Runs `su` `chmod -R 0` / `2770` on `/data/media/...` via `RootShell`.
3. **Auto-Hide Newly Added Files (`service/FolderWatchManager.kt`, `service/QuickHideService.kt`):**
   - Recursive `FileObserver` (`CLOSE_WRITE | MOVED_TO | CREATE`) watches all subdirectories of `hideFilePaths` while `isHidden && autoHideNewFiles` is true.
   - Debounces `450 ms`, ignores marked/temp files, attaches observers to newly created subfolders, and calls `HiderEngine.hideNewAdditionsAsync()`.
   - Also sweeps on `CorvynApplication.onCreate()`, `MainActivity.onResume()`, and `BootReceiver`.
4. **G-Motion Hardware Gestures (`gesture/GMotionDetector.kt`, `gesture/GMotionCoordinator.kt`, `ui/screens/GesturesScreen.kt`):**
   - Runs on a dedicated background `HandlerThread("CorvynGMotion")`.
   - **Double Twist:** `TYPE_GYROSCOPE` Y-axis 3 alternating wrist reversals (`65–480 ms` spacing, `1800 ms` cooldown).
   - **Shake:** `TYPE_LINEAR_ACCELERATION` (or high-pass `TYPE_ACCELEROMETER` fallback) 3 peaks within `750 ms` (`85 ms` min spacing, `1800 ms` cooldown).
   - **Double Back Tap:** `100 Hz` `TYPE_ACCELEROMETER` perpendicular Z-axis tap impulses (`115–560 ms` apart) gated by `TYPE_GYROSCOPE` stillness (`< 2.6 rad/s`).
   - **Haptics:** Uses `VibrationEffect.createWaveform(longArrayOf(0L, 42L, 58L, 72L), intArrayOf(0, 255, 0, 255), -1)` with `VibrationAttributes.USAGE_NOTIFICATION` (or `EFFECT_HEAVY_CLICK` fallback).
   - **Battery Guard:** Automatically unregisters sensors on `ACTION_SCREEN_OFF` when `gestureOnlyScreenOn == true`.
   - **Live Calibration:** `GesturesScreen` attaches `calibrationListener` to test all 3 gestures without modifying vault state.
5. **Security, Disguise & No-Dial Hidden Access (`security/SecurityManager.kt`, `util/LauncherIconController.kt`):**
   - Password stored as PBKDF2-HMAC-SHA256 (`50,000` iterations + 16-byte `SecureRandom` salt) in `EncryptedSharedPreferences` (`AES256_GCM`).
   - `MainActivity.onStop()` re-arms lock/disguise unless `securityManager.consumeSuppressBackgroundLock()` was set prior to launching SAF picker or system permission/tile dialogs.
   - `CorvynApplication.onCreate()` calls `LauncherIconController.syncLauncherIcon` so launcher alias state always matches `prefs.current`.
   - **Calendar Disguise (`CalendarDisguiseScreen.kt`):** Exit via **long-pressing the Year number** OR **tapping the Year number 5 times**.
   - **Hidden Launcher Icon Access (No Dialing Needed):**
     - `OpenCorvynQSTileService` (dedicated 1-tap Quick Settings tile, addable in-app via `StatusBarManager.requestAddTileService` on Android 13+)
     - Long-press `CorvynQSTileService` (`QS_TILE_PREFERENCES`)
     - `StealthOpenWidget` (1×1 home screen quick-open widget)
     - Backup secret dialer code `*#*#267896#*#*` (`DialerReceiver`)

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
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── drawable/
        │   │   ├── ic_calendar_background.xml
        │   │   ├── ic_calendar_foreground.xml
        │   │   ├── ic_launcher_background.xml   # #000000 AMOLED
        │   │   ├── ic_launcher_foreground.xml   # Pure #FFFFFF Corvyn crest
        │   │   ├── ic_qs_tile.xml
        │   │   └── widget_bg.xml
        │   ├── layout/
        │   │   ├── stealth_open_widget.xml
        │   │   └── toggle_widget.xml
        │   ├── mipmap-anydpi-v26/
        │   ├── values/ & values-night/
        │   └── xml/
        │       ├── data_extraction_rules.xml
        │       ├── stealth_open_widget_info.xml
        │       └── toggle_widget_info.xml
        └── java/com/kio/corvyn/
            ├── CorvynApplication.kt
            ├── data/
            │   ├── CorvynModels.kt
            │   └── CorvynPrefs.kt
            ├── gesture/
            │   ├── GMotionCoordinator.kt
            │   └── GMotionDetector.kt
            ├── hider/
            │   ├── HiderEngine.kt
            │   └── filehider/FileHider.kt
            ├── receivers/
            │   ├── ActionReceiver.kt
            │   ├── BootReceiver.kt
            │   └── DialerReceiver.kt
            ├── security/
            │   └── SecurityManager.kt
            ├── service/
            │   ├── AutoHideScheduler.kt
            │   ├── CorvynQSTileService.kt
            │   ├── FolderWatchManager.kt
            │   ├── OpenCorvynQSTileService.kt
            │   └── QuickHideService.kt
            ├── ui/
            │   ├── MainActivity.kt
            │   ├── SecurityAuthForQSActivity.kt
            │   ├── components/
            │   │   ├── CorvynControls.kt
            │   │   ├── CorvynIntro.kt
            │   │   └── NiagaraArtwork.kt
            │   ├── screens/
            │   │   ├── CalendarDisguiseScreen.kt
            │   │   ├── GesturesScreen.kt
            │   │   ├── HomeScreen.kt
            │   │   ├── LockScreen.kt
            │   │   ├── SetHideFilesScreen.kt
            │   │   └── SettingsScreen.kt
            │   └── theme/
            │       ├── Motion.kt
            │       └── Theme.kt
            ├── util/
            │   ├── LauncherIconController.kt
            │   ├── MediaStoreHelper.kt
            │   ├── RootShell.kt
            │   └── StoragePathResolver.kt
            └── widget/
                ├── StealthOpenWidget.kt
                └── ToggleWidget.kt
```
