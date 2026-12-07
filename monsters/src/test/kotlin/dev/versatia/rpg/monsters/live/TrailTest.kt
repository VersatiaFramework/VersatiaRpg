package dev.versatia.rpg.monsters.live

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The points a monster leaves on its way out of its region, and how it takes them up again. */
class TrailTest {
    private fun at(x: Double, y: Double = 64.0, z: Double = 0.0) = Crumb(null, x, y, z)

    @Test
    fun `a point is due only at its spacing`() {
        val trail = Trail()
        trail.begin(at(0.0))
        assertFalse(trail.due(at(29.9), 30.0))
        assertTrue(trail.due(at(30.0), 30.0))
        assertEquals(1, trail.size)
    }

    @Test
    fun `points keep their spacing`() {
        val trail = Trail()
        trail.begin(at(0.0))
        assertFalse(trail.offer(at(10.0), 30.0))
        assertFalse(trail.offer(at(29.9), 30.0))
        assertTrue(trail.offer(at(30.0), 30.0))
        assertFalse(trail.offer(at(40.0), 30.0))
        assertTrue(trail.offer(at(30.0, z = 31.0), 30.0))
        assertEquals(3, trail.size)
        assertEquals(at(30.0, z = 31.0), trail.last)
    }

    @Test
    fun `height counts for the spacing`() {
        val trail = Trail()
        trail.begin(at(0.0))
        assertTrue(trail.offer(at(0.0, y = 94.0), 30.0))
    }

    @Test
    fun `a monster takes the points up last first`() {
        val trail = Trail()
        trail.begin(at(0.0))
        trail.offer(at(30.0), 30.0)
        trail.offer(at(60.0), 30.0)
        assertEquals(0, trail.dropReached(at(45.0), 3.0))
        assertEquals(1, trail.dropReached(at(58.0, y = 66.0), 3.0))
        assertEquals(at(30.0), trail.last)
        // Too far above or below does not reach a point
        assertEquals(0, trail.dropReached(at(30.0, y = 70.0), 3.0))
        // The first point stays, where the monster left its region
        assertEquals(1, trail.dropReached(at(0.0), 40.0))
        assertEquals(at(0.0), trail.last)
        trail.clear()
        assertTrue(trail.isEmpty)
        assertNull(trail.last)
    }

    @Test
    fun `beginning drops the old way`() {
        val trail = Trail()
        trail.begin(at(0.0))
        trail.offer(at(30.0), 30.0)
        trail.begin(at(5.0))
        assertEquals(1, trail.size)
        trail.clear()
        assertTrue(trail.isEmpty)
    }
}
