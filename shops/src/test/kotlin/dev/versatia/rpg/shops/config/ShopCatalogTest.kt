package dev.versatia.rpg.shops.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ShopCatalogTest {
    private val catalog = ShopCatalog()
    private val swords = listOf(
        ShopEntry("wooden_sword", 1, buy = 50, sell = 20),
        ShopEntry("stone_sword", 1, buy = 100, sell = 40),
        ShopEntry("iron_sword", 1, buy = 150, sell = 60),
    )
    private val bows = listOf(ShopEntry("bow", 1, buy = 80, sell = 30))

    private fun raw(
        archetypes: List<String> = emptyList(),
        entries: List<ShopEntry> = emptyList(),
        remove: List<String> = emptyList(),
        prices: Map<String, PriceChange> = emptyMap(),
    ) = ShopRaw("s", "S", archetypes, entries, remove, prices)

    @Test
    fun `pulled archetypes merge with later ones winning`() {
        val other = listOf(ShopEntry("bow", 1, buy = 90, sell = null))
        val shop = catalog.resolve(raw(archetypes = listOf("swords", "bows")), mapOf("swords" to swords, "bows" to other))
        assertEquals(
            listOf(
                ShopEntry("wooden_sword", 1, buy = 50, sell = 20),
                ShopEntry("stone_sword", 1, buy = 100, sell = 40),
                ShopEntry("iron_sword", 1, buy = 150, sell = 60),
                ShopEntry("bow", 1, buy = 90, sell = null),
            ),
            shop.entries,
        )
    }

    @Test
    fun `remove drops pulled entries and own entries win`() {
        val shop = catalog.resolve(
            raw(
                archetypes = listOf("swords"),
                entries = listOf(ShopEntry("bread", 5, buy = 8, sell = null)),
                remove = listOf("stone_sword"),
            ),
            mapOf("swords" to swords),
        )
        assertEquals(
            listOf(
                ShopEntry("wooden_sword", 1, buy = 50, sell = 20),
                ShopEntry("iron_sword", 1, buy = 150, sell = 60),
                ShopEntry("bread", 5, buy = 8, sell = null),
            ),
            shop.entries,
        )
    }

    @Test
    fun `prices replace drop and keep per key`() {
        val shop = catalog.resolve(
            raw(
                archetypes = listOf("swords"),
                prices = mapOf(
                    "iron_sword" to PriceChange(120, null, hasBuy = true, hasSell = false),
                    "stone_sword" to PriceChange(null, null, hasBuy = true, hasSell = false),
                ),
            ),
            mapOf("swords" to swords),
        )
        assertEquals(
            listOf(
                ShopEntry("wooden_sword", 1, buy = 50, sell = 20),
                ShopEntry("stone_sword", 1, buy = null, sell = 40),
                ShopEntry("iron_sword", 1, buy = 120, sell = 60),
            ),
            shop.entries,
        )
    }

    @Test
    fun `an unknown archetype is refused`() {
        assertFailsWith<ConfigurationValueException> {
            catalog.resolve(raw(archetypes = listOf("axes")), mapOf("swords" to swords))
        }
    }

    @Test
    fun `removing an unpulled material is refused`() {
        assertFailsWith<ConfigurationValueException> {
            catalog.resolve(raw(remove = listOf("bow")), emptyMap())
        }
    }

    @Test
    fun `repricing an untraded material is refused`() {
        assertFailsWith<ConfigurationValueException> {
            catalog.resolve(
                raw(prices = mapOf("bow" to PriceChange(1, null, hasBuy = true, hasSell = false))),
                emptyMap(),
            )
        }
    }

    @Test
    fun `dropping the last price is refused`() {
        assertFailsWith<ConfigurationValueException> {
            catalog.resolve(
                raw(
                    archetypes = listOf("bows"),
                    prices = mapOf("bow" to PriceChange(null, null, hasBuy = true, hasSell = true)),
                ),
                mapOf("bows" to bows),
            )
        }
    }

    @Test
    fun `an item and a material of one name stay two entries`() {
        val item = ShopEntry(null, 1, buy = 120, sell = 45, item = "sword_1", parameters = mapOf("upgradeLevel" to "0"))
        val shop = catalog.resolve(raw(entries = listOf(ShopEntry("sword_1", 1, buy = 10, sell = null), item)), emptyMap())
        assertEquals(listOf("sword_1", "item:sword_1/upgradeLevel=0"), shop.entries.map { it.key })
        assertEquals(listOf<ShopEntry>(ShopEntry("sword_1", 1, buy = 10, sell = null), item), shop.entries)
    }
}
