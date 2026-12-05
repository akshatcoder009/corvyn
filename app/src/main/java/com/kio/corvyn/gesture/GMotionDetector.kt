package com.kio.corvyn.gesture

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.kio.corvyn.data.GestureAction
import com.kio.corvyn.data.GestureSensitivity
import com.kio.corvyn.data.GestureType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Hardware sensor-based G-Motion detector supporting:
 * 1. Double Twist (wrist rotation back-and-forth around Y-axis via Gyroscope)
 * 2. Shake (multi-peak impulse detection via Linear Acceleration / high-passed Accelerometer)
 * 3. Double Back Tap (sharp Z-axis impulse perpendicular to screen with low rotational motion)
 *
 * Uses a dedicated background HandlerThread so sensor math never touches the UI thread.
 */
class GMotionDetector(
    context: Context,
    private val onGestureDetected: (GestureType) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val linearAccelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val gyroSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val hasGyroscope: Boolean get() = gyroSensor != null
    val hasAccelerometer: Boolean get() = accelSensor != null

    private var handlerThread: HandlerThread? = null
    private var sensorHandler: Handler? = null

    @Volatile
    private var isRunning = false

    @Volatile
    private var watchTwist = false

    @Volatile
    private var watchShake = false

    @Volatile
    private var watchBackTap = false

    @Volatile
    private var sensitivity = GestureSensitivity.MEDIUM

    // --- Shared Gyroscope state (used by Double Twist + Back Tap rejection) ---
    private var latestGyroMag = 0f
    private var latestGyroTimeMs = 0L

    // --- Double Twist state ---
    private var twistLastSign = 0
    private var twistLastPeakMs = 0L
    private var twistFlipCount = 0
    private var lastTwistCooldownMs = 0L

    // --- Shake state ---
    private val shakePeakTimes = ArrayDeque<Long>(4)
    private var lastShakePeakMs = 0L
    private var lastShakeCooldownMs = 0L
    private val gravityFallback = FloatArray(3)
    private var gravityFallbackInit = false

    // --- Double Back Tap state ---
    private val tapGravity = FloatArray(3)
    private var tapGravityInit = false
    private var lastTapCandidateMs = 0L
    private var tapFirstMs = 0L
    private var lastBackTapCooldownMs = 0L

    @Synchronized
    fun updateConfig(
        twist: GestureAction,
        shake: GestureAction,
        backTap: GestureAction,
        sensitivity: GestureSensitivity,
        forceAllForCalibration: Boolean = false
    ) {
        val newTwist = forceAllForCalibration || twist != GestureAction.DISABLED
        val newShake = forceAllForCalibration || shake != GestureAction.DISABLED
        val newBackTap = forceAllForCalibration || backTap != GestureAction.DISABLED
        val sensChanged = this.sensitivity != sensitivity

        val sensorsChanged = newTwist != watchTwist || newShake != watchShake || newBackTap != watchBackTap
        this.watchTwist = newTwist
        this.watchShake = newShake
        this.watchBackTap = newBackTap
        this.sensitivity = sensitivity

        if (!newTwist && !newShake && !newBackTap) {
            stop()
            return
        }

        if (isRunning && (sensorsChanged || sensChanged)) {
            stop()
            start()
        } else if (!isRunning) {
            start()
        }
    }

    @Synchronized
    fun start() {
        if (isRunning) return
        if (!watchTwist && !watchShake && !watchBackTap) return

        resetStates()
        val thread = HandlerThread("CorvynGMotion").apply { start() }
        val handler = Handler(thread.looper)
        handlerThread = thread
        sensorHandler = handler

        // Gyroscope needed for Double Twist AND as anti-shake gate for Back Tap
        if ((watchTwist || watchBackTap) && gyroSensor != null) {
            val gyroPeriodUs = if (watchTwist) 18_000 else 25_000
            sensorManager.registerListener(this, gyroSensor, gyroPeriodUs, 20_000, handler)
        }

        // Accelerometer needed for Back Tap (66Hz = 15ms) or Shake fallback
        val needsRawAccel = watchBackTap || (watchShake && linearAccelSensor == null)
        if (needsRawAccel && accelSensor != null) {
            val accelPeriodUs = if (watchBackTap) 14_000 else 20_000
            sensorManager.registerListener(this, accelSensor, accelPeriodUs, 20_000, handler)
        }

        // Linear Acceleration for Shake when hardware sensor is available
        if (watchShake && linearAccelSensor != null) {
            sensorManager.registerListener(this, linearAccelSensor, 20_000, 20_000, handler)
        }

        isRunning = true
        Log.d(TAG, "Started G-Motion (twist=$watchTwist, shake=$watchShake, backTap=$watchBackTap)")
    }

    @Synchronized
    fun stop() {
        if (!isRunning) return
        sensorManager.unregisterListener(this)
        handlerThread?.quitSafely()
        handlerThread = null
        sensorHandler = null
        isRunning = false
        resetStates()
        Log.d(TAG, "Stopped G-Motion")
    }

    private fun resetStates() {
        latestGyroMag = 0f
        twistLastSign = 0
        twistLastPeakMs = 0L
        twistFlipCount = 0
        shakePeakTimes.clear()
        lastShakePeakMs = 0L
        gravityFallbackInit = false
        tapGravityInit = false
        tapFirstMs = 0L
        lastTapCandidateMs = 0L
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        // Use hardware monotonic sensor timestamp so wall-clock adjustments cannot break detection
        val nowMs = event.timestamp / 1_000_000L
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyroscope(event.values, nowMs)
            Sensor.TYPE_LINEAR_ACCELERATION -> if (watchShake) handleShakeLinear(event.values, nowMs)
            Sensor.TYPE_ACCELEROMETER -> handleAccelerometer(event.values, nowMs)
        }
    }

    private fun handleGyroscope(values: FloatArray, nowMs: Long) {
        val gx = values[0]
        val gy = values[1] // Roll around longitudinal phone axis (Moto wrist twist)
        val gz = values[2]
        latestGyroMag = sqrt(gx * gx + gy * gy + gz * gz)
        latestGyroTimeMs = nowMs

        if (!watchTwist) return
        if (nowMs - lastTwistCooldownMs < 1800L) return

        val twistThreshold = when (sensitivity) {
            GestureSensitivity.LOW -> 4.6f
            GestureSensitivity.MEDIUM -> 3.3f
            GestureSensitivity.HIGH -> 2.4f
        }

        // Authentic Moto-style double twist: 3 alternating Y-axis wrist reversals within ~480ms gaps
        val absY = abs(gy)
        if (absY >= twistThreshold && absY > max(abs(gx), abs(gz)) * 1.1f) {
            val curSign = sign(gy).toInt()
            if (twistLastSign == 0 || (nowMs - twistLastPeakMs > 480L)) {
                twistLastSign = curSign
                twistLastPeakMs = nowMs
                twistFlipCount = 1
            } else if (curSign != twistLastSign && (nowMs - twistLastPeakMs >= 65L)) {
                twistLastSign = curSign
                twistLastPeakMs = nowMs
                twistFlipCount++
                if (twistFlipCount >= 3) {
                    twistLastSign = 0
                    twistLastPeakMs = 0L
                    twistFlipCount = 0
                    lastTwistCooldownMs = nowMs
                    onGestureDetected(GestureType.DOUBLE_TWIST)
                }
            }
        }
    }

    private fun handleAccelerometer(values: FloatArray, nowMs: Long) {
        val ax = values[0]
        val ay = values[1]
        val az = values[2]

        // Fallback Shake detector if device lacks TYPE_LINEAR_ACCELERATION
        if (watchShake && linearAccelSensor == null) {
            if (!gravityFallbackInit) {
                gravityFallback[0] = ax
                gravityFallback[1] = ay
                gravityFallback[2] = az
                gravityFallbackInit = true
            } else {
                val alpha = 0.8f
                gravityFallback[0] = alpha * gravityFallback[0] + (1f - alpha) * ax
                gravityFallback[1] = alpha * gravityFallback[1] + (1f - alpha) * ay
                gravityFallback[2] = alpha * gravityFallback[2] + (1f - alpha) * az
                val lx = ax - gravityFallback[0]
                val ly = ay - gravityFallback[1]
                val lz = az - gravityFallback[2]
                processShakeSample(lx, ly, lz, nowMs)
            }
        }

        if (watchBackTap) {
            handleBackTapSample(ax, ay, az, nowMs)
        }
    }

    private fun handleShakeLinear(values: FloatArray, nowMs: Long) {
        processShakeSample(values[0], values[1], values[2], nowMs)
    }

    private fun processShakeSample(lx: Float, ly: Float, lz: Float, nowMs: Long) {
        if (nowMs - lastShakeCooldownMs < 1800L) return

        val shakeThreshold = when (sensitivity) {
            GestureSensitivity.LOW -> 20.5f
            GestureSensitivity.MEDIUM -> 15.5f
            GestureSensitivity.HIGH -> 11.5f
        }

        val mag = sqrt(lx * lx + ly * ly + lz * lz)
        if (mag >= shakeThreshold && (nowMs - lastShakePeakMs >= 85L)) {
            lastShakePeakMs = nowMs
            shakePeakTimes.addLast(nowMs)
            while (shakePeakTimes.isNotEmpty() && nowMs - shakePeakTimes.first() > 750L) {
                shakePeakTimes.removeFirst()
            }
            if (shakePeakTimes.size >= 3) {
                shakePeakTimes.clear()
                lastShakeCooldownMs = nowMs
                onGestureDetected(GestureType.SHAKE)
            }
        }
    }

    private fun handleBackTapSample(ax: Float, ay: Float, az: Float, nowMs: Long) {
        if (!tapGravityInit) {
            tapGravity[0] = ax
            tapGravity[1] = ay
            tapGravity[2] = az
            tapGravityInit = true
            return
        }

        // Fast-adapting gravity baseline to isolate sharp 20-40ms tap spikes
        val alpha = 0.84f
        tapGravity[0] = alpha * tapGravity[0] + (1f - alpha) * ax
        tapGravity[1] = alpha * tapGravity[1] + (1f - alpha) * ay
        tapGravity[2] = alpha * tapGravity[2] + (1f - alpha) * az

        if (nowMs - lastBackTapCooldownMs < 1500L) return

        val jx = abs(ax - tapGravity[0])
        val jy = abs(ay - tapGravity[1])
        val jz = abs(az - tapGravity[2])

        val tapZThreshold = when (sensitivity) {
            GestureSensitivity.LOW -> 4.6f
            GestureSensitivity.MEDIUM -> 3.2f
            GestureSensitivity.HIGH -> 2.2f
        }

        // Reject if phone is being actively rotated/shaken (gyro gate)
        val gyroCalm = gyroSensor == null ||
            (nowMs - latestGyroTimeMs > 250L) ||
            latestGyroMag < 2.6f

        val isPerpendicularTap = jz >= tapZThreshold && jz > max(jx, jy) * 1.15f
        if (isPerpendicularTap && gyroCalm && (nowMs - lastTapCandidateMs >= 115L)) {
            lastTapCandidateMs = nowMs
            if (tapFirstMs == 0L || (nowMs - tapFirstMs > 560L)) {
                tapFirstMs = nowMs
            } else if (nowMs - tapFirstMs in 115L..560L) {
                tapFirstMs = 0L
                lastBackTapCooldownMs = nowMs
                onGestureDetected(GestureType.BACK_TAP)
            }
        }
    }

    companion object {
        private const val TAG = "GMotionDetector"
    }
}
