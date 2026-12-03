package dev.versatia.rpg.economy

import kotlin.test.Test
import kotlin.test.assertEquals

class PolishPluralTest {
    private fun name(count: Long) = PolishPlural.pick(count, "poteflon", "poteflony", "poteflonów")

    @Test
    fun `one takes the singular form`() {
        assertEquals("poteflon", name(1))
    }

    @Test
    fun `two to four take the few form, except twelve to fourteen`() {
        listOf(2L, 3, 4, 22, 23, 24, 102, 1004).forEach { assertEquals("poteflony", name(it), "for $it") }
        listOf(12L, 13, 14, 112, 113, 114).forEach { assertEquals("poteflonów", name(it), "for $it") }
    }

    @Test
    fun `everything else takes the many form`() {
        listOf(0L, 5, 11, 20, 21, 25, 31, 100, 101, 1000).forEach { assertEquals("poteflonów", name(it), "for $it") }
    }

    @Test
    fun `the settings format a count with its name`() {
        val settings = CurrencySettings()
        assertEquals("1 poteflon", settings.format(1))
        assertEquals("3 poteflony", settings.format(3))
        assertEquals("12 poteflonów", settings.format(12))
    }
}
