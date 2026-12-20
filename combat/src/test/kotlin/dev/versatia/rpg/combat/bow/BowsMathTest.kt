package dev.versatia.rpg.combat.bow

import java.util.Random
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.bukkit.util.Vector

class BowsMathTest {
    @Test
    fun `a draw time is rounded to a step and kept within bounds`() {
        assertEquals(135, BowDraws.variantOf(1.37))
        assertEquals(25, BowDraws.variantOf(0.01))
        assertEquals(300, BowDraws.variantOf(9.0))
    }

    @Test
    fun `a full draw takes its time in ticks, a release before it shoots nothing`() {
        assertEquals(20, BowDraws.fullTicks(1.0))
        assertEquals(30, BowDraws.fullTicks(1.5))
        assertEquals(27, BowDraws.fullTicks(1.37))
    }

    @Test
    fun `the power follows vanilla's curve over the draw time`() {
        assertEquals(1.0, BowDraws.power(20, 1.0))
        assertEquals((0.25 + 1.0) / 3, BowDraws.power(15, 1.5), 1e-9)
        assertEquals(1.0, BowDraws.power(40, 1.5))
    }

    @Test
    fun `a stray arrow keeps its speed and stays within the cap`() {
        val random = Random(1)
        val aim = Vector(3.0, 0.0, 0.0)
        repeat(2000) {
            val shot = BowSpreads.spread(aim.clone(), 4.0, random)
            assertEquals(3.0, shot.length(), 1e-6)
            assertTrue(Math.toDegrees(shot.angle(aim).toDouble()) <= 4.0 * BowSpreads.CAP + 1e-3)
        }
    }

    @Test
    fun `no spread leaves the aim alone and a vertical shot strays too`() {
        assertEquals(Vector(1.0, 2.0, 3.0), BowSpreads.spread(Vector(1.0, 2.0, 3.0), 0.0, Random(1)))
        val shot = BowSpreads.spread(Vector(0.0, 3.0, 0.0), 10.0, Random(2))
        assertTrue(sqrt(shot.x * shot.x + shot.z * shot.z) > 0.0)
    }
}
