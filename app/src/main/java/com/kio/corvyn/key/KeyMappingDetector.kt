package com.kio.corvyn.key

import android.os.SystemClock
import android.view.KeyEvent
import com.kio.corvyn.data.KeyTriggerType

/**
 * Deterministic, low-overhead Volume Key combo detector.
 * Supports:
 * - Simultaneous Volume Up + Volume Down press (within 550ms overlap or 220ms roll)
 * - Double-Press Volume Up
 * - Double-Press Volume Down
 *
 * Normal single volume clicks/holds always pass through untouched unless a mapped trigger fires.
 */
class KeyMappingDetector(
    private val onTrigger: (KeyTriggerType) -> Unit
) {
    private var watchVolBoth = false
    private var watchVolUpDouble = false
    private var watchVolDownDouble = false

    private var volUpPressed = false
    private var volDownPressed = false
    private var volUpDownAtMs = 0L
    private var volDownDownAtMs = 0L

    private var consumeNextVolUpUp = false
    private var consumeNextVolDownUp = false

    private var lastVolUpTapDownMs = 0L
    private var lastVolUpTapUpMs = 0L
    private var lastVolDownTapDownMs = 0L
    private var lastVolDownTapUpMs = 0L

    private var comboArmedThisHold = false
    private var lastAnyTriggerMs = 0L

    @Synchronized
    fun updateConfig(
        volBoth: Boolean,
        volUpDouble: Boolean,
        volDownDouble: Boolean
    ) {
        watchVolBoth = volBoth
        watchVolUpDouble = volUpDouble
        watchVolDownDouble = volDownDouble
        if (!volBoth && !volUpDouble && !volDownDouble) {
            reset()
        }
    }

    @Synchronized
    fun reset() {
        volUpPressed = false
        volDownPressed = false
        volUpDownAtMs = 0L
        volDownDownAtMs = 0L
        consumeNextVolUpUp = false
        consumeNextVolDownUp = false
        lastVolUpTapDownMs = 0L
        lastVolUpTapUpMs = 0L
        lastVolDownTapDownMs = 0L
        lastVolDownTapUpMs = 0L
        comboArmedThisHold = false
    }

    @Synchronized
    fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val now = event.eventTime.takeIf { it > 0L } ?: SystemClock.uptimeMillis()
        val isDown = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return false
        }
        return processKey(code, isDown, event.repeatCount, now)
    }

    @Synchronized
    fun processKey(
        keyCode: Int,
        isDown: Boolean,
        repeatCount: Int,
        uptimeMs: Long
    ): Boolean {
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        if (!watchVolBoth && !watchVolUpDouble && !watchVolDownDouble) {
            return false
        }
        return if (isDown) {
            handleDown(keyCode, repeatCount, uptimeMs)
        } else {
            handleUp(keyCode, uptimeMs)
        }
    }

    private fun handleDown(code: Int, repeatCount: Int, now: Long): Boolean {
        if (repeatCount > 0) {
            return if (code == KeyEvent.KEYCODE_VOLUME_UP) consumeNextVolUpUp else consumeNextVolDownUp
        }

        val inCooldown = lastAnyTriggerMs > 0L && (now - lastAnyTriggerMs) < COOLDOWN_MS

        if (code == KeyEvent.KEYCODE_VOLUME_UP) {
            volUpPressed = true
            volUpDownAtMs = now

            if (watchVolBoth && !comboArmedThisHold && !inCooldown && isSimultaneousWith(volDownPressed, volDownDownAtMs, now)) {
                fireCombo(KeyTriggerType.VOL_BOTH, now)
                consumeNextVolUpUp = true
                return true
            }

            if (watchVolUpDouble && !volDownPressed && !comboArmedThisHold && !inCooldown &&
                isValidDoubleTap(lastVolUpTapDownMs, lastVolUpTapUpMs, now)
            ) {
                clearTapHistories()
                lastAnyTriggerMs = now
                consumeNextVolUpUp = true
                onTrigger(KeyTriggerType.VOL_UP_DOUBLE)
                return true
            }

            if (!volDownPressed) {
                lastVolUpTapDownMs = now
            } else {
                clearTapHistories()
            }
            return false
        } else {
            volDownPressed = true
            volDownDownAtMs = now

            if (watchVolBoth && !comboArmedThisHold && !inCooldown && isSimultaneousWith(volUpPressed, volUpDownAtMs, now)) {
                fireCombo(KeyTriggerType.VOL_BOTH, now)
                consumeNextVolDownUp = true
                return true
            }

            if (watchVolDownDouble && !volUpPressed && !comboArmedThisHold && !inCooldown &&
                isValidDoubleTap(lastVolDownTapDownMs, lastVolDownTapUpMs, now)
            ) {
                clearTapHistories()
                lastAnyTriggerMs = now
                consumeNextVolDownUp = true
                onTrigger(KeyTriggerType.VOL_DOWN_DOUBLE)
                return true
            }

            if (!volUpPressed) {
                lastVolDownTapDownMs = now
            } else {
                clearTapHistories()
            }
            return false
        }
    }

    private fun handleUp(code: Int, now: Long): Boolean {
        return if (code == KeyEvent.KEYCODE_VOLUME_UP) {
            volUpPressed = false
            if (!volDownPressed) {
                comboArmedThisHold = false
            }
            lastVolUpTapUpMs = now
            val consume = consumeNextVolUpUp
            consumeNextVolUpUp = false
            consume
        } else {
            volDownPressed = false
            if (!volUpPressed) {
                comboArmedThisHold = false
            }
            lastVolDownTapUpMs = now
            val consume = consumeNextVolDownUp
            consumeNextVolDownUp = false
            consume
        }
    }

    private fun isSimultaneousWith(otherPressed: Boolean, otherDownAtMs: Long, now: Long): Boolean {
        if (otherDownAtMs <= 0L) return false
        val delta = now - otherDownAtMs
        return if (otherPressed) {
            delta in 0L..SIMULTANEOUS_HOLD_WINDOW_MS
        } else {
            delta in 0L..SIMULTANEOUS_ROLL_WINDOW_MS
        }
    }

    private fun isValidDoubleTap(prevDownMs: Long, prevUpMs: Long, now: Long): Boolean {
        if (prevDownMs <= 0L || prevUpMs < prevDownMs) return false
        val firstHoldDuration = prevUpMs - prevDownMs
        if (firstHoldDuration > MAX_SINGLE_TAP_HOLD_MS) return false
        val gapBetweenDowns = now - prevDownMs
        return gapBetweenDowns in DOUBLE_MIN_GAP_MS..DOUBLE_MAX_GAP_MS
    }

    private fun fireCombo(trigger: KeyTriggerType, now: Long) {
        clearTapHistories()
        comboArmedThisHold = true
        lastAnyTriggerMs = now
        onTrigger(trigger)
    }

    private fun clearTapHistories() {
        lastVolUpTapDownMs = 0L
        lastVolUpTapUpMs = 0L
        lastVolDownTapDownMs = 0L
        lastVolDownTapUpMs = 0L
    }

    companion object {
        private const val SIMULTANEOUS_HOLD_WINDOW_MS = 550L
        private const val SIMULTANEOUS_ROLL_WINDOW_MS = 220L
        private const val MAX_SINGLE_TAP_HOLD_MS = 320L
        private const val DOUBLE_MIN_GAP_MS = 55L
        private const val DOUBLE_MAX_GAP_MS = 420L
        private const val COOLDOWN_MS = 850L
    }
}
