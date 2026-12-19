package dev.versatia.rpg.stats.points

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The derived pool and the staged rules of the distribution window, at the shipped starting pool and per-level gain. */
class PointPoolTest {
    private val id = UUID.randomUUID()
    private val zero = CharacterPoints(id)

    @Test
    fun `the pool is what the level earned minus what was given out`() {
        assertEquals(30, PointPool.available(1, 0, 30, 1))
        assertEquals(18, PointPool.available(1, 12, 30, 1))
        assertEquals(39, PointPool.available(10, 0, 30, 1))
        assertEquals(0, PointPool.available(1, 30, 30, 1))
        assertEquals(-1, PointPool.available(1, 31, 30, 1))
    }

    @Test
    fun `a plus is staged only while the pool is above zero`() {
        assertTrue(Allocation.canPlus(1, zero, 30, 1))
        assertFalse(Allocation.canPlus(1, zero.copy(strength = 30), 30, 1))
        assertFalse(Allocation.canPlus(1, zero.copy(strength = 31), 30, 1))
    }

    @Test
    fun `points earned up to level nineteen can all be given out`() {
        val staged = zero.copy(dexterity = 10, agility = 10, constitution = 10, strength = 10, intelligence = 8)
        assertEquals(48, staged.total)
        assertEquals(0, PointPool.available(19, staged.total, 30, 1))
        assertFalse(Allocation.canPlus(19, staged, 30, 1))
        assertTrue(Allocation.canPlus(20, staged, 30, 1))
    }

    @Test
    fun `a minus below the saved points only evens out a deficit`() {
        val base = zero.copy(strength = 5)
        // Within what was earned: taken back to the saved points, no further.
        assertTrue(Allocation.canMinus(base, base.copy(strength = 6), PointStat.STRENGTH, 1, 30, 1))
        assertFalse(Allocation.canMinus(base, base, PointStat.STRENGTH, 1, 30, 1))
        // One level lost by a command earned one less: the deficit is evened out below the saved points, then no further.
        val over = base.copy(intelligence = 26)
        assertEquals(-1, Allocation.available(1, over, 30, 1))
        assertTrue(Allocation.canConfirm(1, over.copy(intelligence = 25), 30, 1))
        assertFalse(Allocation.canConfirm(1, over, 30, 1))
        assertEquals(1, Allocation.deficit(1, over, 30, 1))
        assertTrue(Allocation.canMinus(base, over, PointStat.STRENGTH, 1, 30, 1))
        assertTrue(Allocation.canMinus(base, over, PointStat.INTELLIGENCE, 1, 30, 1))
        assertFalse(Allocation.canMinus(base, over, PointStat.DEXTERITY, 1, 30, 1))
        val evened = over.copy(strength = 4)
        assertFalse(Allocation.canMinus(base, evened, PointStat.STRENGTH, 1, 30, 1))
        assertTrue(Allocation.canConfirm(1, evened, 30, 1))
    }

    @Test
    fun `level zero earns one less than the starting pool`() {
        assertEquals(29, PointPool.earned(0, 30, 1))
        assertEquals(29, PointPool.available(0, 0, 30, 1))
    }

    @Test
    fun `huge figures clamp instead of wrapping`() {
        assertEquals(Int.MAX_VALUE, PointPool.earned(2, Int.MAX_VALUE, 1))
        assertEquals(Int.MAX_VALUE, zero.copy(dexterity = Int.MAX_VALUE, agility = Int.MAX_VALUE).total)
        assertEquals(30 - Int.MAX_VALUE, PointPool.available(1, Int.MAX_VALUE, 30, 1))
    }

    @Test
    fun `clamped points keep every stat at least zero`() {
        val points = zero.copy(dexterity = -3, strength = 5)
        assertEquals(zero.copy(strength = 5), points.clamped())
    }

    @Test
    fun `points by stat read and replace one stat`() {
        val points = zero.with(PointStat.AGILITY, 7)
        assertEquals(7, points[PointStat.AGILITY])
        assertEquals(7, points.total)
        assertEquals(7, PointStat.byId("agility")?.let { points[it] })
    }
}
