package dev.versatia.rpg.quests.objective

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The distance the action bar tells: to ten blocks, and past a thousand only that it is further. */
class DistancesTest {
    @Test
    fun `a distance is rounded to ten blocks`() {
        assertEquals(0, Distances.rounded(4.9))
        assertEquals(10, Distances.rounded(5.0))
        assertEquals(120, Distances.rounded(118.0))
        assertEquals(1000, Distances.rounded(1004.0))
    }

    @Test
    fun `past a thousand blocks there is no number`() = assertNull(Distances.rounded(1006.0))
}
