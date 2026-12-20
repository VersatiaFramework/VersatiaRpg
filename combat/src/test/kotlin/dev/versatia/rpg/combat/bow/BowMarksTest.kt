package dev.versatia.rpg.combat.bow

import kotlin.test.Test
import kotlin.test.assertEquals

class BowMarksTest {
    @Test
    fun `the dashes start as far as the arrow strays, within the glyphs of the font`() {
        assertEquals(66, BowMarks.offset(4.0, 3.0, 5.5, 80))
        assertEquals(12, BowMarks.offset(0.7, 3.0, 5.5, 80))
        assertEquals(0, BowMarks.offset(0.0, 3.0, 5.5, 80))
        assertEquals(80, BowMarks.offset(20.0, 3.0, 5.5, 80))
    }

    @Test
    fun `each offset has its own glyph`() {
        assertEquals("\uE000", BowMarks.glyph(0))
        assertEquals("\uE050", BowMarks.glyph(80))
    }
}
