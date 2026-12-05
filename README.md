# Corvyn

A minimal, Niagara Launcher-inspired Android **File Vault** crafted by **kio** with **Kotlin**, **Jetpack Compose**, **Material Design 3**, hardware **G-Motion Gestures**, and real-time automatic folder protection.

- **Package ID:** `com.kio.corvyn`
- **Version:** `1.1.0` (`versionCode = 2`)
- **Min / Compile / Target SDK:** `26` / `34` / `34`
- **Prebuilt APK:** [`release/Corvyn.apk`](release/Corvyn.apk) (`1.95 MB`, R8 Full Mode minified, `en`-only resources, debug-signed for direct ADB / sideload install)

---

## Key Features

### 1. Niagara Monochrome UI, Living Crest & Fluid Motion
- **Apple-Inspired Every-Launch Splash & Hero Crest Morph (`CorvynIntroOverlay`):** Precision `PathMeasure` outline-to-crest draw, eye gleam halo, optical tracking `"Corvyn"` + `"by kio"` reveal, and diagonal titanium sheen sweep—followed by an arched hero flight of the crest straight into the Home header alongside an Apple ladder wave.
- **Living Emblem (`CorvynMinimalLogo`):** Always subtly alive with ambient hover/breathing, periodic eye blinks, diagonal metallic silver sheen sweeps (`BlendMode.SrcAtop`), radial pulse halo, and interactive spring flap + expanding pulse ring + haptic detent on tap.
- **Monochrome Dark & Crisp Light Canvas (`NiagaraRidgeBackdrop`):** Pre-cached radial mist washes, drifting motes, and sculpted Niagara mountain ridges over `MaterialTheme.colorScheme.surface` (`#07080B` Dark / `#F7F8FB` Light) for high-contrast readability and near-zero processing cost even under Battery Saver.
- **Apple-Fluid Micro-Interactions (`CorvynControls` & `CorvynMotion`):** Elastic squircle row touch with subtle specular glow (`niagaraRowTouch`), liquid pill-stretch `CorvynBouncySwitch` with outer halo, spring-detent `CorvynBouncyFilterChip` & `CorvynBouncyIconButton`, Dynamic Island pill `animateContentSize`, icon hops on state changes, expanding radar & shockwave rings in `GesturesScreen`, deterministic stacked depth `NavHost` transitions, and `ladderItem` stagger waves with `ANIMATOR_DURATION_SCALE` support.
- **Theme Options:** Follow System, Always Dark, Always Light, At Night, Battery Saver, and Material You Dynamic Color (Android 12+).

### 2. File Hiding & Auto-Hide New Files
- **Obfuscation Mode (No Root):** Reversible URL-safe Base64 filename obfuscation (`!crv` / `!crv1` / `!crv2`, plus legacy Amarok `!amk` decoding), optional 8-byte file-header inversion, and optional full text-file obfuscation (extension + enhanced content inspection), preserving file modification timestamps.
- **NoMedia Mode (No Root):** Places/removes `.nomedia` markers and refreshes `MediaStore`.
- **Chmod Mode (Root):** Instant `chmod -R 0` / `2770` via `su`.
- **Automatic New-File Hiding (`FolderWatchManager`):** Recursive `FileObserver` monitors hidden folders while the vault is hidden and automatically hides any newly added, copied, or moved files/subfolders (debounced `450 ms`, skipping in-progress `.pending-*` / `.tmp` files).

### 3. G-Motion Hardware Gestures
- **Double Twist:** Moto-style 3-reversal wrist twist (`TYPE_GYROSCOPE` Y-axis).
- **Shake:** Multi-peak chop/shake detection (`TYPE_LINEAR_ACCELERATION` / high-pass `TYPE_ACCELEROMETER`).
- **Double Back Tap:** `100 Hz` perpendicular Z-axis impulse detector gated by gyroscope stillness.
- **Per-Gesture Actions:** Assign each gesture independently to **Off**, **Toggle Hide / Unhide**, **Hide Files**, or **Unhide Files**.
- **Live Gesture Tester & Crisp Haptics:** Test all 3 gestures live in-app with full-amplitude (`255`) double-thump haptic feedback and battery-saving screen-off sensor pause.

### 4. Security, Stealth & Easy No-Dial Access
- **App Lock:** PBKDF2-HMAC-SHA256 password stored in `EncryptedSharedPreferences` (`AES256_GCM`) + `BiometricPrompt` fingerprint/face unlock.
- **Calendar Disguise:** Disguises both the launcher icon and entry screen as a working Material 3 Calendar. Exit anytime by **long-pressing the Year number** or **tapping it 5 times**.
- **Hide Launcher Icon (Easy Access Without Dialing):**
  - One-tap **"Open Corvyn"** Quick Settings tile (can be pinned directly from Settings on Android 13+)
  - Long-press the **Corvyn** Hide/Unhide Quick Settings tile
  - **1×1 "Corvyn Quick Open"** home screen widget
  - Secret dialer backup `*#*#267896#*#*`
- **Quick Hide & Automation:** Persistent Quick Hide notification, Auto-Hide on screen off (`0–60 min`), Force Unhide (5-second safety countdown), Block Screenshots (`FLAG_SECURE`), Hide from Recents, Home Toggle Widget, and `com.kio.corvyn.HIDE` / `UNHIDE` / `TOGGLE` broadcast intents.

---

## Build & Install

### Requirements
- **JDK 17** (`JAVA_HOME`)
- **Android SDK** (`ANDROID_HOME`) with Platform `android-34` and Build-Tools `34.0.0`
- **Gradle 8.7** (included via `gradlew.bat`)

### Commands
```powershell
# Build R8-minified release APK
.\gradlew.bat assembleRelease --no-daemon
Copy-Item app\build\outputs\apk\release\app-release.apk release\Corvyn.apk -Force

# Install onto connected Android device
adb install -r release\Corvyn.apk

# Launch Corvyn
adb shell am start -n com.kio.corvyn/.ui.MainActivity
```

---

## Required Android Permissions
1. **All Files Access (`MANAGE_EXTERNAL_STORAGE`):** Required for hiding/restoring files in selected local folders.
2. **Notifications (`POST_NOTIFICATIONS`, Android 13+):** Keeps the background service alive for Quick Hide, auto-hiding new files, and background G-Motion gestures.
3. **Biometric (`USE_BIOMETRIC`, optional):** Enables fingerprint/face unlock on the lock gate.
4. **Vibrate (`VIBRATE`):** Delivers crisp haptic confirmation on G-Motion gesture detection.
5. **Boot Completed (`RECEIVE_BOOT_COMPLETED`):** Resumes background folder watching and G-Motion monitoring after device reboot.
