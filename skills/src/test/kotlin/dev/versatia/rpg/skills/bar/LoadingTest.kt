package dev.versatia.rpg.skills.bar

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/** How the bar of a loading skill fills: evenly from the moment its loading was set, never falling back. */
class LoadingTest {
    private val start = Instant.parse("2026-12-30T10:00:00Z")
    private var known: Loading? = null

    /** The percent the bar shows [after] the start, with [left] to go. */
    private fun shown(after: Duration, left: Duration): Int {
        val now = start.plus(after.toJavaDuration())
        return (Loading.of(known, now, left).also { known = it }.passed(now) * 100 + 1e-6).toInt()
    }

    @Test
    fun `it fills evenly from empty to the end`() {
        assertEquals(0, shown(0.seconds, 8.seconds))
        assertEquals(25, shown(2.seconds, 6.seconds))
        assertEquals(50, shown(4.seconds, 4.seconds))
        assertEquals(99, shown(7950.milliseconds, 50.milliseconds))
    }

    @Test
    fun `a loading shortened jumps ahead and goes on`() {
        shown(0.seconds, 8.seconds)
        assertEquals(25, shown(2.seconds, 6.seconds))
        assertEquals(37, shown(2.seconds, 5.seconds))
        assertEquals(50, shown(3.seconds, 4.seconds))
        assertEquals(100, shown(7.seconds, 0.seconds))
    }

    @Test
    fun `the same end set again changes nothing, however often it drifts`() {
        shown(0.seconds, 8.seconds)
        repeat(5) { assertEquals(50, shown(4.seconds, 4.seconds)) }
        shown(4.seconds, 4090.milliseconds)
        assertEquals(8.seconds, known?.whole)
        assertEquals(start.plusSeconds(8), known?.end)
    }

    @Test
    fun `a later end starts it anew`() {
        shown(0.seconds, 8.seconds)
        shown(4.seconds, 4.seconds)
        assertEquals(0, shown(5.seconds, 6.seconds))
        assertEquals(50, shown(8.seconds, 3.seconds))
    }

    @Test
    fun `it never falls back while its end stays or comes sooner`() {
        val fills = listOf(8000, 7000, 6050, 4000, 3150, 1000).mapIndexed { i, left -> shown((i * 900).milliseconds, left.milliseconds) }
        assertTrue(fills.zipWithNext().all { (before, after) -> after >= before }, "$fills")
    }
}
