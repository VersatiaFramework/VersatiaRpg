package dev.versatia.rpg.stats.points

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import kotlin.test.Test
import kotlin.test.assertEquals

/** The pixel alignment the distribution window's columns stand on: exact padding, equal line widths, a steady number slot. */
class DialogTextAlignmentTest {
    @Test
    fun `measures the default font with bold`() {
        assertEquals(6 + 2 + 3 + 4, DialogTextAlignment.width(Component.text("ail ")))
        assertEquals(22, DialogTextAlignment.width(Component.text("[x] ").decoration(TextDecoration.BOLD, true)))
        val mixed = Component.text("ł").append(Component.text("ą").decoration(TextDecoration.BOLD, true))
        assertEquals(5 + 7, DialogTextAlignment.width(mixed))
    }

    @Test
    fun `padding is exact from twelve pixels up`() {
        (12..80).forEach { pixels -> assertEquals(pixels, DialogTextAlignment.width(DialogTextAlignment.padding(pixels))) }
    }

    @Test
    fun `padded lines all reach the inner width`() {
        val lines = listOf(
            Component.text("Zręczność"),
            Component.text("Inteligencja"),
            Component.text("Budowa"),
        )
        val (padded, width) = DialogTextAlignment.pad(lines, DialogTextAlignment.innerWidth(250))
        assertEquals(242, width)
        padded.forEach { assertEquals(242, DialogTextAlignment.width(it)) }
    }

    @Test
    fun `a number right-aligned in its slot with the twelve pixel buffer ends at the same x`() {
        val slot = DialogTextAlignment.width(Component.text("999")) + 12
        listOf(0, 5, 12, 123, 999).forEach { value ->
            val number = Component.text(value.toString())
            val row = Component.empty()
                .append(DialogTextAlignment.padding(slot - DialogTextAlignment.width(number)))
                .append(number)
            assertEquals(slot, DialogTextAlignment.width(row), value.toString())
        }
    }
}
