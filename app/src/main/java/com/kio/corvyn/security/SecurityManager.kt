package com.kio.corvyn.security

import android.content.Context
import android.os.SystemClock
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

    /**
     * Calendar Disguise is ALWAYS required first whenever enableDisguise is active.
     */
    fun isDisguiseNeeded(): Boolean {
        return prefs.current.enableDisguise && !_disguiseDismissed.value
    }

    /**
     * App Password Lock is ALWAYS required whenever a password is configured.
     */
    fun isUnlockRequired(): Boolean {
        return prefs.current.hasPassword && !_unlocked.value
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
    private var suppressLockUntilElapsedMs: Long = 0L

    fun suppressNextBackgroundLock(ttlMs: Long = SUPPRESS_TTL_MS) {
        suppressLockUntilElapsedMs = SystemClock.elapsedRealtime() + ttlMs
    }

    fun isSuppressingBackgroundLock(): Boolean {
        val until = suppressLockUntilElapsedMs
        if (until == 0L) return false
        if (SystemClock.elapsedRealtime() > until) {
            suppressLockUntilElapsedMs = 0L
            return false
        }
        return true
    }

    fun clearSuppressBackgroundLock() {
        suppressLockUntilElapsedMs = 0L
    }

    fun consumeSuppressBackgroundLock(): Boolean {
        val active = isSuppressingBackgroundLock()
        suppressLockUntilElapsedMs = 0L
        return active
    }

    fun lockAndDisguise() {
        _unlocked.value = false
        _disguiseDismissed.value = false
    }

    fun onScreenOff() {
        clearSuppressBackgroundLock()
        lockAndDisguise()
    }

    companion object {
        private const val SUPPRESS_TTL_MS = 15_000L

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
