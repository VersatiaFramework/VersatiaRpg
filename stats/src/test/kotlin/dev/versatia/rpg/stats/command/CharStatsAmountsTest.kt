package dev.versatia.rpg.stats.command

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CharStatsAmountsTest {
    @Test
    fun `a number sets the points`() = assertEquals(12, CharStatsAmounts.resolve(5, "12"))

    @Test
    fun `a sign adds or takes away`() {
        assertEquals(8, CharStatsAmounts.resolve(5, "+3"))
        assertEquals(2, CharStatsAmounts.resolve(5, "-3"))
    }

    @Test
    fun `points never fall below 0`() = assertEquals(0, CharStatsAmounts.resolve(2, "-5"))

    @Test
    fun `no number is refused`() = assertNull(CharStatsAmounts.resolve(5, "many"))
}
