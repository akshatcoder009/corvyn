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

enum class KeyMappingAction(val id: String, val displayName: String) {
    DISABLED("disabled", "Off"),
    HIDE("hide", "Hide Files"),
    UNHIDE("unhide", "Unhide Files")
}

enum class KeyTriggerType(val displayName: String, val hint: String) {
    VOL_BOTH("Volume Up + Down", "Press both Volume Up and Volume Down simultaneously"),
    VOL_UP_DOUBLE("Double-Press Volume Up", "Click Volume Up twice quickly"),
    VOL_DOWN_DOUBLE("Double-Press Volume Down", "Click Volume Down twice quickly")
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
    val hideLauncherIcon: Boolean = false,
    val blockScreenshots: Boolean = false,
    val hideFromRecents: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val enableDynamicColor: Boolean = false,
    val disableToasts: Boolean = false,
    val volBothAction: KeyMappingAction = KeyMappingAction.DISABLED,
    val volUpDoubleAction: KeyMappingAction = KeyMappingAction.DISABLED,
    val volDownDoubleAction: KeyMappingAction = KeyMappingAction.DISABLED,
    val keyMappingRequireUnlock: Boolean = false,
    val keyMappingHapticFeedback: Boolean = true
) {
    val hasAnyKeyMappingEnabled: Boolean
        get() = volBothAction != KeyMappingAction.DISABLED ||
            volUpDoubleAction != KeyMappingAction.DISABLED ||
            volDownDoubleAction != KeyMappingAction.DISABLED

    val activeKeyMappingCount: Int
        get() {
            var count = 0
            if (volBothAction != KeyMappingAction.DISABLED) count++
            if (volUpDoubleAction != KeyMappingAction.DISABLED) count++
            if (volDownDoubleAction != KeyMappingAction.DISABLED) count++
            return count
        }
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
