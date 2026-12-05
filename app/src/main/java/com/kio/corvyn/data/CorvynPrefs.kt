package com.kio.corvyn.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class CorvynPrefs(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val securePrefs: SharedPreferences by lazy { createSecurePrefs(appContext) }

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<CorvynSettingsState> = _state.asStateFlow()

    val current: CorvynSettingsState
        get() = _state.value

    private fun createSecurePrefs(ctx: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(ctx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                ctx,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            ctx.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    private fun loadState(): CorvynSettingsState {
        // Clean up legacy gesture/bypass keys from v1.1.0 so stale prefs never weaken stealth gates
        if (prefs.contains(LEGACY_DISABLE_SECURITY_UNHIDDEN) ||
            prefs.contains(LEGACY_TWIST_ACTION) ||
            prefs.contains(LEGACY_SHAKE_ACTION) ||
            prefs.contains(LEGACY_BACK_TAP_ACTION)
        ) {
            prefs.edit()
                .remove(LEGACY_DISABLE_SECURITY_UNHIDDEN)
                .remove(LEGACY_TWIST_ACTION)
                .remove(LEGACY_SHAKE_ACTION)
                .remove(LEGACY_BACK_TAP_ACTION)
                .remove(LEGACY_GESTURE_SENSITIVITY)
                .remove(LEGACY_GESTURE_ONLY_SCREEN_ON)
                .remove(LEGACY_GESTURE_REQUIRE_UNLOCK)
                .remove(LEGACY_GESTURE_HAPTIC)
                .apply()
        }

        val fileModeId = prefs.getString(KEY_FILE_HIDER_MODE, FileHiderMode.OBFUSCATE.id)
        val themeId = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.id)
        val volBothId = prefs.getString(KEY_VOL_BOTH_ACTION, KeyMappingAction.DISABLED.id)
        val volUpId = prefs.getString(KEY_VOL_UP_DOUBLE_ACTION, KeyMappingAction.DISABLED.id)
        val volDownId = prefs.getString(KEY_VOL_DOWN_DOUBLE_ACTION, KeyMappingAction.DISABLED.id)

        val hideLauncherIcon = prefs.getBoolean(KEY_HIDE_LAUNCHER_ICON, false)
        var enableDisguise = prefs.getBoolean(KEY_ENABLE_DISGUISE, false)
        // Mutual exclusion matching Amarok: Hide Icon and Calendar Disguise never coexist
        if (hideLauncherIcon && enableDisguise) {
            enableDisguise = false
            prefs.edit().putBoolean(KEY_ENABLE_DISGUISE, false).apply()
        }

        return CorvynSettingsState(
            isHidden = prefs.getBoolean(KEY_IS_HIDDEN, false),
            isProcessing = false,
            fileHiderMode = FileHiderMode.entries.find { it.id == fileModeId } ?: FileHiderMode.OBFUSCATE,
            hideFilePaths = prefs.getStringSet(KEY_HIDE_FILE_PATHS, emptySet())?.toSet() ?: emptySet(),
            autoHideNewFiles = prefs.getBoolean(KEY_AUTO_HIDE_NEW_FILES, true),
            enableObfuscateFileHeader = prefs.getBoolean(KEY_OBFUSCATE_HEADER, false),
            enableObfuscateTextFile = prefs.getBoolean(KEY_OBFUSCATE_TEXT, false),
            enableObfuscateTextFileEnhanced = prefs.getBoolean(KEY_OBFUSCATE_TEXT_ENHANCED, false),
            enableQuickHideService = prefs.getBoolean(KEY_ENABLE_QUICK_HIDE_SERVICE, false),
            enableAutoHide = prefs.getBoolean(KEY_ENABLE_AUTO_HIDE, false),
            autoHideDelayMinutes = prefs.getInt(KEY_AUTO_HIDE_DELAY, 5),
            invertTileColor = prefs.getBoolean(KEY_INVERT_TILE_COLOR, false),
            hasPassword = loadHasPasswordFast(),
            enableBiometricAuth = prefs.getBoolean(KEY_ENABLE_BIOMETRIC, false),
            enableDisguise = enableDisguise,
            hideLauncherIcon = hideLauncherIcon,
            blockScreenshots = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false),
            hideFromRecents = prefs.getBoolean(KEY_HIDE_FROM_RECENTS, false),
            themeMode = ThemeMode.entries.find { it.id == themeId } ?: ThemeMode.DARK,
            enableDynamicColor = prefs.getBoolean(KEY_ENABLE_DYNAMIC_COLOR, false),
            disableToasts = prefs.getBoolean(KEY_DISABLE_TOASTS, false),
            volBothAction = KeyMappingAction.entries.find { it.id == volBothId } ?: KeyMappingAction.DISABLED,
            volUpDoubleAction = KeyMappingAction.entries.find { it.id == volUpId } ?: KeyMappingAction.DISABLED,
            volDownDoubleAction = KeyMappingAction.entries.find { it.id == volDownId } ?: KeyMappingAction.DISABLED,
            keyMappingRequireUnlock = prefs.getBoolean(KEY_MAPPING_REQUIRE_UNLOCK, false),
            keyMappingHapticFeedback = prefs.getBoolean(KEY_MAPPING_HAPTIC, true)
        )
    }

    fun setIsHidden(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_IS_HIDDEN, hidden).apply()
        _state.update { it.copy(isHidden = hidden) }
    }

    fun setProcessing(processing: Boolean) {
        _state.update { it.copy(isProcessing = processing) }
    }

    fun setFileHiderMode(mode: FileHiderMode) {
        prefs.edit().putString(KEY_FILE_HIDER_MODE, mode.id).apply()
        _state.update { it.copy(fileHiderMode = mode) }
    }

    fun setHideFilePaths(paths: Set<String>) {
        val copy = paths.toSet()
        prefs.edit().putStringSet(KEY_HIDE_FILE_PATHS, copy).apply()
        _state.update { it.copy(hideFilePaths = copy) }
    }

    fun addHideFilePath(path: String) {
        setHideFilePaths(current.hideFilePaths + path)
    }

    fun removeHideFilePath(path: String) {
        setHideFilePaths(current.hideFilePaths - path)
    }

    fun setAutoHideNewFiles(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_HIDE_NEW_FILES, enabled).apply()
        _state.update { it.copy(autoHideNewFiles = enabled) }
    }

    fun setEnableObfuscateFileHeader(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OBFUSCATE_HEADER, enabled).apply()
        _state.update { it.copy(enableObfuscateFileHeader = enabled) }
    }

    fun setEnableObfuscateTextFile(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OBFUSCATE_TEXT, enabled).apply()
        _state.update { it.copy(enableObfuscateTextFile = enabled) }
    }

    fun setEnableObfuscateTextFileEnhanced(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OBFUSCATE_TEXT_ENHANCED, enabled).apply()
        _state.update { it.copy(enableObfuscateTextFileEnhanced = enabled) }
    }

    fun setEnableQuickHideService(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLE_QUICK_HIDE_SERVICE, enabled).apply()
        _state.update { it.copy(enableQuickHideService = enabled) }
    }

    fun setEnableAutoHide(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLE_AUTO_HIDE, enabled).apply()
        _state.update { it.copy(enableAutoHide = enabled) }
    }

    fun setAutoHideDelayMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 60)
        prefs.edit().putInt(KEY_AUTO_HIDE_DELAY, clamped).apply()
        _state.update { it.copy(autoHideDelayMinutes = clamped) }
    }

    fun setInvertTileColor(invert: Boolean) {
        prefs.edit().putBoolean(KEY_INVERT_TILE_COLOR, invert).apply()
        _state.update { it.copy(invertTileColor = invert) }
    }

    private fun loadHasPasswordFast(): Boolean {
        if (prefs.contains(KEY_HAS_PASSWORD_CACHE)) {
            return prefs.getBoolean(KEY_HAS_PASSWORD_CACHE, false)
        }
        val exists = !securePrefs.getString(KEY_PASSWORD_HASH, null).isNullOrEmpty()
        prefs.edit().putBoolean(KEY_HAS_PASSWORD_CACHE, exists).apply()
        return exists
    }

    fun setPassword(password: String?) {
        if (password.isNullOrEmpty()) {
            securePrefs.edit().remove(KEY_PASSWORD_HASH).remove(KEY_PASSWORD_SALT).apply()
            prefs.edit().putBoolean(KEY_HAS_PASSWORD_CACHE, false).apply()
            _state.update { it.copy(hasPassword = false) }
            return
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password, salt)
        securePrefs.edit()
            .putString(KEY_PASSWORD_SALT, salt.joinToString(",") { it.toInt().and(0xFF).toString(16).padStart(2, '0') })
            .putString(KEY_PASSWORD_HASH, hash.joinToString(",") { it.toInt().and(0xFF).toString(16).padStart(2, '0') })
            .apply()
        prefs.edit().putBoolean(KEY_HAS_PASSWORD_CACHE, true).apply()
        _state.update { it.copy(hasPassword = true) }
    }

    fun verifyPassword(password: String): Boolean {
        val saltHex = securePrefs.getString(KEY_PASSWORD_SALT, null) ?: return false
        val hashHex = securePrefs.getString(KEY_PASSWORD_HASH, null) ?: return false
        val salt = saltHex.split(",").mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        val expected = hashHex.split(",").mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        if (salt.isEmpty() || expected.isEmpty()) return false
        val actual = pbkdf2(password, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun pbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 50_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun setEnableBiometricAuth(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLE_BIOMETRIC, enabled).apply()
        _state.update { it.copy(enableBiometricAuth = enabled) }
    }

    fun setEnableDisguise(enabled: Boolean) {
        if (enabled) {
            prefs.edit()
                .putBoolean(KEY_ENABLE_DISGUISE, true)
                .putBoolean(KEY_HIDE_LAUNCHER_ICON, false)
                .apply()
            _state.update { it.copy(enableDisguise = true, hideLauncherIcon = false) }
        } else {
            prefs.edit().putBoolean(KEY_ENABLE_DISGUISE, false).apply()
            _state.update { it.copy(enableDisguise = false) }
        }
    }

    fun setHideLauncherIcon(hidden: Boolean) {
        if (hidden) {
            prefs.edit()
                .putBoolean(KEY_HIDE_LAUNCHER_ICON, true)
                .putBoolean(KEY_ENABLE_DISGUISE, false)
                .apply()
            _state.update { it.copy(hideLauncherIcon = true, enableDisguise = false) }
        } else {
            prefs.edit().putBoolean(KEY_HIDE_LAUNCHER_ICON, false).apply()
            _state.update { it.copy(hideLauncherIcon = false) }
        }
    }

    fun setBlockScreenshots(block: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, block).apply()
        _state.update { it.copy(blockScreenshots = block) }
    }

    fun setHideFromRecents(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_FROM_RECENTS, hide).apply()
        _state.update { it.copy(hideFromRecents = hide) }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.id).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setEnableDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLE_DYNAMIC_COLOR, enabled).apply()
        _state.update { it.copy(enableDynamicColor = enabled) }
    }

    fun setDisableToasts(disabled: Boolean) {
        prefs.edit().putBoolean(KEY_DISABLE_TOASTS, disabled).apply()
        _state.update { it.copy(disableToasts = disabled) }
    }

    fun setVolBothAction(action: KeyMappingAction) {
        prefs.edit().putString(KEY_VOL_BOTH_ACTION, action.id).apply()
        _state.update { it.copy(volBothAction = action) }
    }

    fun setVolUpDoubleAction(action: KeyMappingAction) {
        prefs.edit().putString(KEY_VOL_UP_DOUBLE_ACTION, action.id).apply()
        _state.update { it.copy(volUpDoubleAction = action) }
    }

    fun setVolDownDoubleAction(action: KeyMappingAction) {
        prefs.edit().putString(KEY_VOL_DOWN_DOUBLE_ACTION, action.id).apply()
        _state.update { it.copy(volDownDoubleAction = action) }
    }

    fun setKeyMappingRequireUnlock(requireUnlock: Boolean) {
        prefs.edit().putBoolean(KEY_MAPPING_REQUIRE_UNLOCK, requireUnlock).apply()
        _state.update { it.copy(keyMappingRequireUnlock = requireUnlock) }
    }

    fun setKeyMappingHapticFeedback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MAPPING_HAPTIC, enabled).apply()
        _state.update { it.copy(keyMappingHapticFeedback = enabled) }
    }

    companion object {
        const val PREFS_NAME = "com.kio.corvyn.prefs"
        private const val SECURE_PREFS_NAME = "com.kio.corvyn.secure_prefs"

        private const val KEY_IS_HIDDEN = "isHidden"
        private const val KEY_FILE_HIDER_MODE = "fileHiderMode"
        private const val KEY_HIDE_FILE_PATHS = "hideFilePaths"
        private const val KEY_AUTO_HIDE_NEW_FILES = "autoHideNewFiles"
        private const val KEY_OBFUSCATE_HEADER = "enableObfuscateFileHeader"
        private const val KEY_OBFUSCATE_TEXT = "enableObfuscateTextFile"
        private const val KEY_OBFUSCATE_TEXT_ENHANCED = "enableObfuscateTextFileEnhanced"
        private const val KEY_ENABLE_QUICK_HIDE_SERVICE = "enableQuickHideService"
        private const val KEY_ENABLE_AUTO_HIDE = "enableAutoHide"
        private const val KEY_AUTO_HIDE_DELAY = "autoHideDelay"
        private const val KEY_INVERT_TILE_COLOR = "invertTileColor"
        private const val KEY_HAS_PASSWORD_CACHE = "hasPasswordCache"
        private const val KEY_PASSWORD_HASH = "corvynPasswordHash"
        private const val KEY_PASSWORD_SALT = "corvynPasswordSalt"
        private const val KEY_ENABLE_BIOMETRIC = "enableBiometricAuth"
        private const val KEY_ENABLE_DISGUISE = "enableDisguise"
        private const val KEY_HIDE_LAUNCHER_ICON = "hideLauncherIcon"
        private const val KEY_BLOCK_SCREENSHOTS = "blockScreenshots"
        private const val KEY_HIDE_FROM_RECENTS = "hideFromRecents"
        private const val KEY_THEME_MODE = "darkTheme"
        private const val KEY_ENABLE_DYNAMIC_COLOR = "enableDynamicColor"
        private const val KEY_DISABLE_TOASTS = "disableToasts"

        private const val KEY_VOL_BOTH_ACTION = "keyVolBothAction"
        private const val KEY_VOL_UP_DOUBLE_ACTION = "keyVolUpDoubleAction"
        private const val KEY_VOL_DOWN_DOUBLE_ACTION = "keyVolDownDoubleAction"
        private const val KEY_MAPPING_REQUIRE_UNLOCK = "keyMappingRequireUnlock"
        private const val KEY_MAPPING_HAPTIC = "keyMappingHaptic"

        // Legacy keys cleaned up on upgrade
        private const val LEGACY_DISABLE_SECURITY_UNHIDDEN = "disableSecurityWhenUnhidden"
        private const val LEGACY_TWIST_ACTION = "gestureTwistAction"
        private const val LEGACY_SHAKE_ACTION = "gestureShakeAction"
        private const val LEGACY_BACK_TAP_ACTION = "gestureBackTapAction"
        private const val LEGACY_GESTURE_SENSITIVITY = "gestureSensitivity"
        private const val LEGACY_GESTURE_ONLY_SCREEN_ON = "gestureOnlyScreenOn"
        private const val LEGACY_GESTURE_REQUIRE_UNLOCK = "gestureRequireUnlock"
        private const val LEGACY_GESTURE_HAPTIC = "gestureHaptic"
    }
}
