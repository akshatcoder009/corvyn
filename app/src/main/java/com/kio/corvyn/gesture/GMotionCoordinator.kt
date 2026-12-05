package com.kio.corvyn.gesture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.GestureAction
import com.kio.corvyn.data.GestureType
import com.kio.corvyn.hider.HiderEngine
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.ui.SecurityAuthForQSActivity

/**
 * Coordinates hardware G-Motion gesture sensing with screen power state,
 * haptic feedback, live calibration mode, and HiderEngine vault execution.
 */
class GMotionCoordinator(
    context: Context,
    private val prefs: CorvynPrefs,
    private val hiderEngine: HiderEngine,
    private val securityManager: SecurityManager
) {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var receiverRegistered = false

    @Volatile
    private var calibrationListener: ((GestureType) -> Unit)? = null

    val detector: GMotionDetector = GMotionDetector(appContext) { gesture ->
        handleDetectedGesture(gesture)
    }

    fun registerScreenReceiver() {
        if (receiverRegistered) return
        receiverRegistered = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                syncSensors()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        appContext.registerReceiver(receiver, filter)
    }

    fun setCalibrationListener(listener: ((GestureType) -> Unit)?) {
        calibrationListener = listener
        syncSensors()
    }

    fun syncSensors() {
        val state = prefs.current
        val isCalibrating = calibrationListener != null
        val isScreenOn = powerManager?.isInteractive ?: true

        if (isCalibrating) {
            detector.updateConfig(
                twist = state.twistAction,
                shake = state.shakeAction,
                backTap = state.backTapAction,
                sensitivity = state.gestureSensitivity,
                forceAllForCalibration = true
            )
            return
        }

        if (!state.hasAnyGestureEnabled || (state.gestureOnlyScreenOn && !isScreenOn)) {
            detector.stop()
            return
        }

        detector.updateConfig(
            twist = state.twistAction,
            shake = state.shakeAction,
            backTap = state.backTapAction,
            sensitivity = state.gestureSensitivity,
            forceAllForCalibration = false
        )
    }

    private fun handleDetectedGesture(gesture: GestureType) {
        val calListener = calibrationListener
        if (calListener != null) {
            if (prefs.current.gestureHapticFeedback) {
                triggerHaptic(isActionSuccess = true)
            }
            calListener.invoke(gesture)
            return
        }

        val state = prefs.current
        if (state.isProcessing) return

        val action = when (gesture) {
            GestureType.DOUBLE_TWIST -> state.twistAction
            GestureType.SHAKE -> state.shakeAction
            GestureType.BACK_TAP -> state.backTapAction
        }

        if (action == GestureAction.DISABLED) return

        val shouldHide = when (action) {
            GestureAction.HIDE -> !state.isHidden
            GestureAction.UNHIDE -> false
            GestureAction.TOGGLE -> !state.isHidden
            GestureAction.DISABLED -> return
        }
        val shouldUnhide = when (action) {
            GestureAction.UNHIDE -> state.isHidden
            GestureAction.TOGGLE -> state.isHidden
            else -> false
        }

        if (!shouldHide && !shouldUnhide) return

        if (state.gestureHapticFeedback) {
            triggerHaptic(isActionSuccess = true)
        }

        if (shouldHide) {
            hiderEngine.hideAsync()
        } else {
            if (state.gestureRequireUnlock && securityManager.isUnlockRequired()) {
                val intent = Intent(appContext, SecurityAuthForQSActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
            } else {
                hiderEngine.unhideAsync()
            }
        }
    }

    private fun triggerHaptic(isActionSuccess: Boolean) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            val effect = if (vibrator.hasAmplitudeControl()) {
                // Crisp full-amplitude double-thump (sharp onset + solid confirmation pulse)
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
