package com.kio.corvyn

import android.view.KeyEvent
import com.kio.corvyn.data.KeyMappingAction
import com.kio.corvyn.data.KeyTriggerType
import com.kio.corvyn.key.KeyMappingDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CorvynStressTest {

    @Test
    fun simultaneousVolumeUpAndDownTriggersVolBothOnlyOnce() {
        val triggers = mutableListOf<KeyTriggerType>()
        val detector = KeyMappingDetector { triggers.add(it) }
        detector.updateConfig(volBoth = true, volUpDouble = true, volDownDouble = true)

        // Press Vol+ at t=100, then Vol- at t=180 while Vol+ is still held
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 100L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 180L))
        // Key repeats while holding must be consumed without re-triggering
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 1, uptimeMs = 350L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 380L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 400L))

        assertEquals(listOf(KeyTriggerType.VOL_BOTH), triggers)
    }

    @Test
    fun simultaneousVolumeDownThenUpTriggersAndPreventsDoubleTapMisfire() {
        val triggers = mutableListOf<KeyTriggerType>()
        val detector = KeyMappingDetector { triggers.add(it) }
        detector.updateConfig(volBoth = true, volUpDouble = true, volDownDouble = true)

        // Prior single Vol- tap at t=0..50
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 0L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 50L))

        // Wait 1000ms, then fast roll Vol- (1050..1120) + Vol+ (1130..1180)
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 1050L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 1120L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 1130L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 1180L))

        assertEquals(listOf(KeyTriggerType.VOL_BOTH), triggers)

        // Normal quick volume correction (Vol+ then Vol- 180ms later after release) must NOT misfire
        triggers.clear()
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 3000L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 3060L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 3180L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 3240L))
        assertTrue(triggers.isEmpty())
    }

    @Test
    fun longHoldVolUpFollowedByVolDownDoesNotMisfireCombo() {
        val triggers = mutableListOf<KeyTriggerType>()
        val detector = KeyMappingDetector { triggers.add(it) }
        detector.updateConfig(volBoth = true, volUpDouble = false, volDownDouble = false)

        // Hold Vol+ for 1500ms, then tap Vol-
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 100L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 1600L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 1650L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 1700L))

        assertTrue(triggers.isEmpty())
    }

    @Test
    fun doublePressVolumeDownAndVolumeUpWorkAndRejectLongHolds() {
        val triggers = mutableListOf<KeyTriggerType>()
        val detector = KeyMappingDetector { triggers.add(it) }
        detector.updateConfig(volBoth = false, volUpDouble = true, volDownDouble = true)

        // Valid 2x Vol Down
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 100L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 170L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = 310L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = 360L))
        assertEquals(listOf(KeyTriggerType.VOL_DOWN_DOUBLE), triggers)

        // Long hold Vol Up (400ms) then tap -> must NOT fire double press
        triggers.clear()
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 2000L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 2400L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 2500L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 2550L))
        assertTrue(triggers.isEmpty())

        // Valid 2x Vol Up after cooldown
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 4000L))
        assertFalse(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 4060L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = 4190L))
        assertTrue(detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = 4240L))
        assertEquals(listOf(KeyTriggerType.VOL_UP_DOUBLE), triggers)
    }

    @Test
    fun keyMappingActionContainsOnlyHideUnhideAndOffNeverToggle() {
        val ids = KeyMappingAction.entries.map { it.id }
        assertEquals(listOf("disabled", "hide", "unhide"), ids)
        assertFalse(ids.contains("toggle"))
    }

    @Test
    fun randomizedTenThousandKeyEventStressTestLeavesNoStuckState() {
        var count = 0
        val detector = KeyMappingDetector { count++ }
        detector.updateConfig(volBoth = true, volUpDouble = true, volDownDouble = true)

        val rng = Random(42)
        var t = 100L
        var upHeld = false
        var downHeld = false
        for (i in 0 until 10_000) {
            t += rng.nextLong(10L, 450L)
            val pickUp = rng.nextBoolean()
            val code = if (pickUp) KeyEvent.KEYCODE_VOLUME_UP else KeyEvent.KEYCODE_VOLUME_DOWN
            val isDown = if (pickUp) {
                upHeld = !upHeld
                upHeld
            } else {
                downHeld = !downHeld
                downHeld
            }
            detector.processKey(code, isDown = isDown, repeatCount = 0, uptimeMs = t)
        }
        // Release any held keys cleanly and verify detector recovers for an immediate combo
        t += 1000L
        if (upHeld) detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = false, repeatCount = 0, uptimeMs = t)
        if (downHeld) detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = false, repeatCount = 0, uptimeMs = t + 10L)

        val before = count
        detector.processKey(KeyEvent.KEYCODE_VOLUME_UP, isDown = true, repeatCount = 0, uptimeMs = t + 1000L)
        detector.processKey(KeyEvent.KEYCODE_VOLUME_DOWN, isDown = true, repeatCount = 0, uptimeMs = t + 1080L)
        assertEquals(before + 1, count)
    }
}
