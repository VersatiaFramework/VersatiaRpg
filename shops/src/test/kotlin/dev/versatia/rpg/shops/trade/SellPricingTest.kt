package dev.versatia.rpg.shops.trade

import dev.versatia.rpg.shops.config.ShopEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SellPricingTest {
    private fun ware(buy: Long? = 60, sell: Long? = 25, parameters: Map<String, String> = mapOf("upgradeLevel" to "0"), noSell: Boolean = false, only: Map<String, String> = emptyMap()) =
        ShopEntry(null, 1, buy, sell, item = "sword_1", parameters = parameters, noSell = noSell, sellParameters = only)

    private fun paid(entry: ShopEntry, tier: Int, upgrade: Int) = SellPricing.price(entry, Variant(tier, upgrade))

    @Test
    fun `every upgrade adds the price of tier 1, +0, and tier 2 starts where tier 1 ends`() {
        assertEquals(listOf(25L, 50L, 75L, 250L), listOf(0, 1, 2, 9).map { paid(ware(), 1, it) })
        assertEquals(250L, paid(ware(), 2, 0))
        assertEquals(475L, paid(ware(), 2, 9))
        assertEquals(475L, paid(ware(), 3, 0))
        assertEquals(1375L, paid(ware(), 6, 9))
    }

    @Test
    fun `without a price to sell the shop pays 40 percent of the price to buy`() {
        assertEquals(24L, paid(ware(sell = null), 1, 0))
        assertEquals(48L, paid(ware(sell = null), 1, 1))
        assertNull(paid(ware(buy = 2, sell = null), 1, 0))
        assertNull(paid(ware(sell = null, noSell = true), 1, 0))
    }

    @Test
    fun `the 40 percent is of the variant sold, so selling it back never pays more`() {
        val upgraded = ware(buy = 1000, sell = null, parameters = mapOf("upgradeLevel" to "9", "itemTier" to "2"))
        assertEquals(399L, paid(upgraded, 2, 9))
        assertEquals(21L, paid(upgraded, 1, 0))
    }

    @Test
    fun `a price to sell is for one item, and the share of a price to buy is split over the stack bought`() {
        fun arrows(buy: Long, sell: Long? = null) = ShopEntry(null, 16, buy, sell, item = "arrow_quiver")
        assertEquals(3L, paid(arrows(buy = 80, sell = 3), 1, 0))
        assertEquals(2L, paid(arrows(buy = 80), 1, 0))
        assertNull(paid(arrows(buy = 10), 1, 0))
    }

    @Test
    fun `of the stacks of one ware the smallest one says what is paid, unless a price to sell is written down`() {
        fun potion(amount: Int, buy: Long, sell: Long? = null, noSell: Boolean = false) =
            ShopEntry(null, amount, buy, sell, item = "health_potion_weak", noSell = noSell)
        val single = potion(1, buy = 50)
        val pack = potion(10, buy = 400)
        assertEquals(SellOffer(single, 20), SellPricing.offer(listOf(pack, single), Variant(1, 0)))
        assertNull(SellPricing.offer(listOf(pack, potion(1, buy = 50, noSell = true)), Variant(1, 0)))
        val priced = potion(10, buy = 400, sell = 12)
        assertEquals(SellOffer(priced, 12), SellPricing.offer(listOf(single, priced), Variant(1, 0)))
        val both = potion(1, buy = 50, sell = 15)
        assertEquals(SellOffer(both, 15), SellPricing.offer(listOf(priced, both), Variant(1, 0)))
    }

    @Test
    fun `a ware's parameters narrow nothing, those of an entry only bought by and sell-parameters do`() {
        assertEquals(100L, paid(ware(parameters = mapOf("upgradeLevel" to "0")), 1, 3))
        val tierOnly = ware(buy = null, parameters = mapOf("itemTier" to "2"))
        assertNull(paid(tierOnly, 1, 0))
        assertEquals(325L, paid(tierOnly, 2, 3))
        val exact = ware(only = mapOf("itemTier" to "1", "upgradeLevel" to "3"))
        assertEquals(100L, paid(exact, 1, 3))
        assertNull(paid(exact, 1, 4))
        assertNull(paid(exact, 2, 3))
    }

    @Test
    fun `the entry narrowed the most wins, then the ware sold as the very variant`() {
        val general = ware(sell = 25)
        val upgraded = ware(sell = 30, parameters = mapOf("upgradeLevel" to "3"))
        val named = ware(buy = null, sell = 40, parameters = mapOf("upgradeLevel" to "5"))
        val entries = listOf(general, upgraded, named)
        assertEquals(SellOffer(general, 25), SellPricing.offer(entries, Variant(1, 0)))
        assertEquals(SellOffer(upgraded, 120), SellPricing.offer(entries, Variant(1, 3)))
        assertEquals(SellOffer(named, 240), SellPricing.offer(entries, Variant(1, 5)))
        assertNull(SellPricing.offer(emptyList(), Variant(1, 0)))
    }
}
