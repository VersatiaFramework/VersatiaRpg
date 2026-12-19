package dev.versatia.rpg.shops

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShopTitleTest {
    @Test
    fun `the glyphs take the advances of the default font`() {
        assertEquals(4, FontWidths.of(" "))
        assertEquals(6, FontWidths.of("1"))
        assertEquals(2, FontWidths.of("|"))
        assertEquals(2, FontWidths.of("i"))
        assertEquals(6, FontWidths.of("ż"))
        assertEquals(6 * 2 + 4, FontWidths.of("12 "))
    }

    @Test
    fun `the purse ends within two pixels of the right edge of the title`() {
        for (name in listOf("Pancerze", "Kowal", "Sklep z bronią", "Ż")) {
            for (purse in listOf("| 0p", "| 12345p", "| 9p")) {
                val gap = ShopTitle.gap(name, purse)
                val total = FontWidths.of(name) + FontWidths.of(gap) + FontWidths.of(purse)
                assertTrue(abs(ShopTitle.WIDTH - total) <= FontWidths.SPACE / 2, "$name, $purse: $total px")
            }
        }
    }

    @Test
    fun `the gap is made of spaces and never empty`() {
        val gap = ShopTitle.gap("Pancerze", "| 12345p")
        assertTrue(gap.isNotEmpty() && gap.all { it == ' ' })
    }

    @Test
    fun `a title too long for its width keeps one space and runs over the edge`() {
        assertEquals(" ", ShopTitle.gap("x".repeat(60), "| 12345p"))
    }
}
