package com.kio.corvyn.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kio.corvyn.data.CorvynPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SecurityManager(private val prefs: CorvynPrefs) {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _disguiseDismissed = MutableStateFlow(false)
    val disguiseDismissed: StateFlow<Boolean> = _disguiseDismissed.asStateFlow()

    fun isDisguiseNeeded(): Boolean {
        val state = prefs.current
        if (!state.enableDisguise) return false
        if (state.disableSecurityWhenUnhidden && !state.isHidden) return false
        return !_disguiseDismissed.value
    }

    fun isUnlockRequired(): Boolean {
        val state = prefs.current
        if (!state.hasPassword) return false
        if (state.disableSecurityWhenUnhidden && !state.isHidden) return false
        return !_unlocked.value
    }

    fun dismissDisguise() {
        _disguiseDismissed.value = true
    }

    fun unlockWithPassword(password: String): Boolean {
        return if (prefs.verifyPassword(password)) {
            _unlocked.value = true
            true
        } else {
            false
        }
    }

    fun markUnlockedBiometric() {
        _unlocked.value = true
    }

    @Volatile
    private var suppressNextLock: Boolean = false

    fun suppressNextBackgroundLock() {
        suppressNextLock = true
    }

    fun isSuppressingBackgroundLock(): Boolean = suppressNextLock

    fun clearSuppressBackgroundLock() {
        suppressNextLock = false
    }

    fun consumeSuppressBackgroundLock(): Boolean {
        val current = suppressNextLock
        suppressNextLock = false
        return current
    }

    fun lockAndDisguise() {
        _unlocked.value = false
        _disguiseDismissed.value = false
    }

    companion object {
        fun isBiometricAvailable(context: Context): Boolean {
            val bm = BiometricManager.from(context)
            return bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }

        fun promptBiometric(
            activity: FragmentActivity,
            title: String = "Unlock Corvyn",
            subtitle: String = "Verify your identity to continue",
            negativeText: String = "Use password",
            onSuccess: () -> Unit,
            onError: (String) -> Unit
        ) {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_USER_CANCELED
                        ) {
                            onError(errString.toString())
                        }
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeText)
                .build()
            prompt.authenticate(info)
        }
    }
}
