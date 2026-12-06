package dev.versatia.rpg.monsters.definition

import java.math.BigDecimal
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Drop tables: first whether anything drops, then which line, each as likely as its share of the weights. */
class DropTableTest {
    private val table = DropTable(
        0.25,
        listOf(DropEntry("item1", 0.7, 1..1), DropEntry("item2", 0.5, 1..1), DropEntry("item3", 1.0, 1..1)),
    )

    @Test
    fun `weights make 100 percent, rounded half up to three decimals`() {
        assertEquals(listOf("31.818", "22.727", "45.455"), table.percentages().map { it.second.toPlainString() })
        assertEquals(BigDecimal("100.000"), table.percentages().sumOf { it.second })
    }

    @Test
    fun `half up rounding`() {
        assertEquals("12.346", DropTable.percent(0.123455).toPlainString())
        assertEquals("100.000", DropTable.percent(1.0).toPlainString())
    }

    @Test
    fun `the chance comes first, then the weights`() {
        val rolls = 200_000
        val random = Random(42)
        val drops = (1..rolls).mapNotNull { table.roll(random)?.item }
        assertTrue(drops.size.toDouble() / rolls in 0.24..0.26, "dropped in ${drops.size} of $rolls rolls")
        val shares = drops.groupingBy { it }.eachCount().mapValues { it.value.toDouble() / drops.size }
        assertTrue(shares.getValue("item1") in 0.31..0.33, "item1 ${shares["item1"]}")
        assertTrue(shares.getValue("item2") in 0.215..0.24, "item2 ${shares["item2"]}")
        assertTrue(shares.getValue("item3") in 0.445..0.465, "item3 ${shares["item3"]}")
    }

    @Test
    fun `an empty table or no chance drops nothing`() {
        assertNull(DropTable.NONE.roll(Random(1)))
        val never = DropTable(0.0, table.entries)
        assertTrue((1..1000).all { never.roll(Random(it)) == null })
    }
}
