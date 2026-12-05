package com.kio.corvyn.key

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.KeyMappingAction
import com.kio.corvyn.data.KeyTriggerType
import com.kio.corvyn.hider.HiderEngine
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.ui.SecurityAuthForQSActivity

/**
 * Coordinates hardware volume key shortcuts with HiderEngine, SecurityManager,
 * live key-tester mode, and haptic confirmation.
 * Only supports explicit Hide or Unhide actions (never Toggle).
 */
class KeyMappingCoordinator(
    context: Context,
    private val prefs: CorvynPrefs,
    private val hiderEngine: HiderEngine,
    private val securityManager: SecurityManager
) {
    private val appContext = context.applicationContext

    @Volatile
    private var calibrationListener: ((KeyTriggerType) -> Unit)? = null

    val detector = KeyMappingDetector { trigger ->
        handleTrigger(trigger)
    }

    fun setCalibrationListener(listener: ((KeyTriggerType) -> Unit)?) {
        calibrationListener = listener
        syncConfig()
    }

    fun syncConfig() {
        val state = prefs.current
        val isCalibrating = calibrationListener != null
        detector.updateConfig(
            volBoth = isCalibrating || state.volBothAction != KeyMappingAction.DISABLED,
            volUpDouble = isCalibrating || state.volUpDoubleAction != KeyMappingAction.DISABLED,
            volDownDouble = isCalibrating || state.volDownDoubleAction != KeyMappingAction.DISABLED
        )
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        return detector.onKeyEvent(event)
    }

    private fun handleTrigger(trigger: KeyTriggerType) {
        val calListener = calibrationListener
        if (calListener != null) {
            if (prefs.current.keyMappingHapticFeedback) {
                triggerHaptic()
            }
            calListener.invoke(trigger)
            return
        }

        val state = prefs.current
        if (state.isProcessing) return

        val action = when (trigger) {
            KeyTriggerType.VOL_BOTH -> state.volBothAction
            KeyTriggerType.VOL_UP_DOUBLE -> state.volUpDoubleAction
            KeyTriggerType.VOL_DOWN_DOUBLE -> state.volDownDoubleAction
        }

        when (action) {
            KeyMappingAction.DISABLED -> return
            KeyMappingAction.HIDE -> {
                if (state.isHidden) return
                if (state.keyMappingHapticFeedback) triggerHaptic()
                hiderEngine.hideAsync()
            }
            KeyMappingAction.UNHIDE -> {
                if (!state.isHidden) return
                if (state.keyMappingHapticFeedback) triggerHaptic()
                if (state.keyMappingRequireUnlock && securityManager.isUnlockRequired()) {
                    val intent = Intent(appContext, SecurityAuthForQSActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                } else {
                    hiderEngine.unhideAsync()
                }
            }
        }
    }

    private fun triggerHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 42L, 58L, 72L),
                    intArrayOf(0, 255, 0, 255),
                    -1
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            } else {
                VibrationEffect.createWaveform(longArrayOf(0L, 45L, 55L, 75L), -1)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_NOTIFICATION)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        }
    }
}
