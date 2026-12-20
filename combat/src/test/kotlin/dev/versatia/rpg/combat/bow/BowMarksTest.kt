package dev.versatia.rpg.combat.bow

import kotlin.test.Test
import kotlin.test.assertEquals
import org.bukkit.util.Vector

class BowMarksTest {
    private val forward = Vector(0.0, 0.0, 1.0)
    private val right = Vector(-1.0, 0.0, 0.0)
    private val up = Vector(0.0, 1.0, 0.0)

    @Test
    fun `four dashes of the points asked, at the same angles whatever the distance`() {
        for (distance in listOf(1.0, 6.0)) {
            val offsets = BowMarks.offsets(forward, right, up, distance, 6.0, 3.0, 4)
            assertEquals(16, offsets.size)
            val angles = offsets.map { Math.toDegrees(it.angle(forward).toDouble()) }
            assertEquals(6.0, angles.min(), 1e-3)
            assertEquals(9.0, angles.max(), 1e-3)
        }
    }

    @Test
    fun `a dash of one point sits in its middle`() {
        val offsets = BowMarks.offsets(forward, right, up, 2.0, 6.0, 2.0, 1)
        assertEquals(4, offsets.size)
        assertEquals(7.0, Math.toDegrees(offsets.first().angle(forward).toDouble()), 1e-3)
    }
}
