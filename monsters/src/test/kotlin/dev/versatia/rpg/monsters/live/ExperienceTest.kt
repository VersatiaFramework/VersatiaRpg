package dev.versatia.rpg.monsters.live

import kotlin.test.Test
import kotlin.test.assertEquals

/** Parts of an experience point, added to a bar the usual way. */
class ExperienceTest {
    @Test
    fun `levels are filled by the usual numbers`() {
        assertEquals(7, Experience.toNextLevel(0))
        assertEquals(17, Experience.toNextLevel(5))
        assertEquals(37, Experience.toNextLevel(15))
        assertEquals(112, Experience.toNextLevel(30))
        assertEquals(121, Experience.toNextLevel(31))
    }

    @Test
    fun `a part adds to the bar`() {
        // Level 5 takes 17 points: 8.5 of them are on the bar, 0.5 more is 9
        val (level, progress) = Experience.add(5, 0.5, 0.5)
        assertEquals(5, level)
        assertEquals(9.0 / 17, progress, 1e-9)
    }

    @Test
    fun `a full bar is a level up, and the rest is kept`() {
        // 16.5 of 17 points are on the bar of level 5; one point more fills it and leaves 0.5 of level 6 (19 points)
        val (level, progress) = Experience.add(5, 16.5 / 17, 1.0)
        assertEquals(6, level)
        assertEquals(0.5 / 19, progress, 1e-9)
    }

    @Test
    fun `a message shows two decimals at most`() {
        assertEquals("0.25", Experience.show(0.25))
        assertEquals("0.35", Experience.show(0.3500000000001))
        assertEquals("1", Experience.show(1.0))
        assertEquals("4.5", Experience.show(4.5))
        assertEquals("0.01", Experience.show(0.001))
        assertEquals("0", Experience.show(0.0))
    }
}
