package dev.versatia.rpg.stealth

import dev.versatia.rpg.stealth.Concealments.Companion.NEVER
import dev.versatia.rpg.stealth.Concealments.Companion.hasPassed
import dev.versatia.rpg.stealth.Concealments.Companion.isBeyondRange
import dev.versatia.rpg.stealth.Concealments.Companion.isDark
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConcealmentsTest {
    @Test
    fun `a light between the thresholds keeps what it was`() {
        assertTrue(isDark(6, wasDark = false, hideAtMost = 6, showAtLeast = 8))
        assertTrue(isDark(7, wasDark = true, hideAtMost = 6, showAtLeast = 8))
        assertFalse(isDark(7, wasDark = false, hideAtMost = 6, showAtLeast = 8))
        assertFalse(isDark(8, wasDark = true, hideAtMost = 6, showAtLeast = 8))
    }

    @Test
    fun `the range is the smaller of the two, as on the locator bar`() {
        assertFalse(isBeyondRange(49.0 * 49.0, transmitRange = 50.0, receiveRange = 100.0))
        assertTrue(isBeyondRange(50.0 * 50.0, transmitRange = 50.0, receiveRange = 100.0))
        assertTrue(isBeyondRange(30.0 * 30.0, transmitRange = 6.0E7, receiveRange = 20.0))
        assertTrue(isBeyondRange(0.0, transmitRange = 0.0, receiveRange = 6.0E7))
    }

    @Test
    fun `an interval passes from the last change, at once when there was none`() {
        assertTrue(hasPassed(now = 5, since = NEVER, interval = 1_000))
        assertFalse(hasPassed(now = 999, since = 0, interval = 1_000))
        assertTrue(hasPassed(now = 1_000, since = 0, interval = 1_000))
        assertTrue(hasPassed(now = Long.MIN_VALUE + 10, since = Long.MAX_VALUE - 10, interval = 20))
    }
}
