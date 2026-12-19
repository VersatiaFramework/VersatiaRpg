package dev.versatia.rpg.shops.config

import kotlin.test.Test
import kotlin.test.assertEquals

class WareLayoutTest {
    private fun keys(count: Int) = (0 until count).map { "ware$it" }

    @Test
    fun `the wares fill the columns from the top down, then the next column`() {
        val slots = WareLayout.place(keys(36), emptyMap())
        assertEquals(
            listOf(0, 9, 27, 1, 5, 35),
            listOf(0, 1, 3, 4, 20, 35).map { slots.getValue("ware$it") },
        )
        assertEquals((0 until 36).toSet(), slots.values.toSet())
    }

    @Test
    fun `a ware keeps the slot it is given and the others fill the rest`() {
        val slots = WareLayout.place(listOf("a", "b", "c", "d"), mapOf("c" to 9, "a" to 35))
        assertEquals(mapOf("a" to 35, "b" to 0, "c" to 9, "d" to 18), slots)
    }

    @Test
    fun `a slot given to a ware that is not there stays free`() {
        assertEquals(mapOf("a" to 0), WareLayout.place(listOf("a"), mapOf("gone" to 0)))
    }
}
