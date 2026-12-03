package dev.versatia.rpg.economy

import kotlin.test.Test
import kotlin.test.assertEquals

/** The form of "coins" after a number: one, few or many. */
class PluralTest {
    @Test
    fun `1 takes one`() = assertEquals(Plural.ONE, Plural.of(1))

    @Test
    fun `2 to 4 and their tens take few, but not 12 to 14`() =
        assertEquals(List(6) { Plural.FEW } + List(3) { Plural.MANY }, listOf(2L, 3, 4, 22, 103, 1_004, 12, 13, 14).map(Plural::of))

    @Test
    fun `0, 5 to 21 and 11 take many`() = assertEquals(List(5) { Plural.MANY }, listOf(0L, 5, 11, 21, 111).map(Plural::of))
}
