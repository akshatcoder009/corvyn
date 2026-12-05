# Changelog — Corvyn

All notable milestones and builds for **Corvyn** (`com.kio.corvyn`) are recorded here so any new session or GitHub checkout has full history.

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
