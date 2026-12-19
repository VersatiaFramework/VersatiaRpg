package dev.versatia.rpg.shops

import dev.versatia.rpg.shops.config.ShopCatalog
import kotlin.test.Test
import kotlin.test.assertEquals

class WareLayoutTest {
    @Test
    fun `the wares fill the columns from the top down, then the next column`() {
        assertEquals(0, ShopWindows.wareSlot(0))
        assertEquals(9, ShopWindows.wareSlot(1))
        assertEquals(27, ShopWindows.wareSlot(3))
        assertEquals(1, ShopWindows.wareSlot(4))
        assertEquals(5, ShopWindows.wareSlot(20))
        assertEquals(35, ShopWindows.wareSlot(35))
    }

    @Test
    fun `every entry the window shows has its own slot of the four rows`() {
        val slots = (0 until ShopCatalog.MAX_ENTRIES).map(ShopWindows::wareSlot)
        assertEquals(ShopCatalog.MAX_ENTRIES, slots.toSet().size)
        assertEquals((0 until 36).toSet(), slots.toSet())
    }
}
