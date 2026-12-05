package com.kio.corvyn.data

enum class FileHiderMode(val id: String, val displayName: String, val description: String) {
    NONE("none", "Disabled", "Turn off file-hiding."),
    OBFUSCATE("obfuscate", "Obfuscation", "Obfuscate filenames and file signatures without root."),
    NOMEDIA("nomedia", "NoMedia", "Place .nomedia markers so media apps skip folders."),
    CHMOD("chmod", "Chmod (Root)", "Revoke folder permissions instantly using root access.")
}

enum class ThemeMode(val id: String, val displayName: String) {
    FOLLOW_SYSTEM("system", "Follow System"),
    DARK("dark", "Always Dark"),
    LIGHT("light", "Always Light"),
    AUTO_NIGHT("night", "At Night"),
    AUTO_BATTERY("battery", "When Battery Saver is On")
}

enum class GestureAction(val id: String, val displayName: String) {
    DISABLED("disabled", "Off"),
    TOGGLE("toggle", "Toggle Hide / Unhide"),
    HIDE("hide", "Hide Files"),
    UNHIDE("unhide", "Unhide Files")
}

enum class GestureSensitivity(val id: String, val displayName: String) {
    LOW("low", "Low (Firm)"),
    MEDIUM("medium", "Medium (Balanced)"),
    HIGH("high", "High (Light)")
}

enum class GestureType(val displayName: String, val hint: String) {
    DOUBLE_TWIST("Double Twist", "Twist your wrist briskly back and forth twice"),
    SHAKE("Shake", "Give your phone a quick double chop or shake"),
    BACK_TAP("Double Back Tap", "Tap the back of your phone twice firmly")
}

data class CorvynSettingsState(
    val isHidden: Boolean = false,
    val isProcessing: Boolean = false,
    val fileHiderMode: FileHiderMode = FileHiderMode.OBFUSCATE,
    val hideFilePaths: Set<String> = emptySet(),
    val autoHideNewFiles: Boolean = true,
    val enableObfuscateFileHeader: Boolean = false,
    val enableObfuscateTextFile: Boolean = false,
    val enableObfuscateTextFileEnhanced: Boolean = false,
    val enableQuickHideService: Boolean = false,
    val enableAutoHide: Boolean = false,
    val autoHideDelayMinutes: Int = 5,
    val invertTileColor: Boolean = false,
    val hasPassword: Boolean = false,
    val enableBiometricAuth: Boolean = false,
    val enableDisguise: Boolean = false,
    val disableSecurityWhenUnhidden: Boolean = false,
    val hideLauncherIcon: Boolean = false,
    val blockScreenshots: Boolean = false,
    val hideFromRecents: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val enableDynamicColor: Boolean = false,
    val disableToasts: Boolean = false,
    val twistAction: GestureAction = GestureAction.DISABLED,
    val shakeAction: GestureAction = GestureAction.DISABLED,
    val backTapAction: GestureAction = GestureAction.DISABLED,
    val gestureSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    val gestureOnlyScreenOn: Boolean = true,
    val gestureRequireUnlock: Boolean = false,
    val gestureHapticFeedback: Boolean = true
) {
    val hasAnyGestureEnabled: Boolean
        get() = twistAction != GestureAction.DISABLED ||
            shakeAction != GestureAction.DISABLED ||
            backTapAction != GestureAction.DISABLED

    val activeGestureCount: Int
        get() = listOf(twistAction, shakeAction, backTapAction).count { it != GestureAction.DISABLED }
}

data class FolderEntry(
    val path: String,
    val name: String,
    val exists: Boolean,
    val childCount: Int
)

data class HiderCheckResult(
    val available: Boolean,
    val message: String
)
