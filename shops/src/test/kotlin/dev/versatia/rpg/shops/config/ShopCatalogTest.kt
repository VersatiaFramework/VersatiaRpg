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
        slots: Map<String, Int> = emptyMap(),
    ) = ShopRaw("s", "S", archetypes, entries, remove, prices, slots)

    @Test
    fun `a repriced entry is still sold once`() {
        val once = listOf(ShopEntry("bow", 1, buy = 80, sell = 30, once = true))
        val shop = catalog.resolve(
            raw(archetypes = listOf("bows"), prices = mapOf("bow" to PriceChange(90, null, hasBuy = true, hasSell = false))),
            mapOf("bows" to once),
        )
        assertEquals(listOf(ShopEntry("bow", 1, buy = 90, sell = 30, once = true)), shop.entries)
    }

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

    @Test
    fun `a ware singly and by the stack are two entries, changed by their own keys`() {
        val single = ShopEntry(null, 1, buy = 50, sell = null, item = "health_potion_weak")
        val pack = ShopEntry(null, 10, buy = 400, sell = null, item = "health_potion_weak")
        val shop = catalog.resolve(
            raw(entries = listOf(single, pack), prices = mapOf("item:health_potion_weak*10" to PriceChange(350, null, hasBuy = true, hasSell = false))),
            emptyMap(),
        )
        assertEquals(listOf("item:health_potion_weak", "item:health_potion_weak*10"), shop.entries.map { it.key })
        assertEquals(listOf<Long?>(50, 350), shop.entries.map { it.buy })
    }

    private val placed = listOf(
        ShopEntry("bread", 1, buy = 1, sell = null, slot = 8),
        ShopEntry("apple", 1, buy = 1, sell = null),
    )

    @Test
    fun `entries without a slot fill the window down its columns`() {
        val shop = catalog.resolve(raw(archetypes = listOf("swords")), mapOf("swords" to swords))
        assertEquals(mapOf("wooden_sword" to 0, "stone_sword" to 9, "iron_sword" to 18), shop.slots)
    }

    @Test
    fun `an archetype places its entries and the shop may place them elsewhere`() {
        val archetypes = mapOf("food" to placed)
        assertEquals(mapOf("bread" to 8, "apple" to 0), catalog.resolve(raw(archetypes = listOf("food")), archetypes).slots)
        val moved = catalog.resolve(raw(archetypes = listOf("food"), slots = mapOf("bread" to 0, "apple" to 35)), archetypes)
        assertEquals(mapOf("bread" to 0, "apple" to 35), moved.slots)
    }

    @Test
    fun `a slot of the shop wins over an archetype's, whose entry is placed like the others`() {
        val own = ShopEntry("bow", 1, buy = 80, sell = null, slot = 8)
        val shop = catalog.resolve(raw(archetypes = listOf("food"), entries = listOf(own)), mapOf("food" to placed))
        assertEquals(mapOf("bread" to 0, "apple" to 9, "bow" to 8), shop.slots)
    }

    @Test
    fun `a later archetype wins a slot two archetypes name`() {
        val later = listOf(ShopEntry("bow", 1, buy = 80, sell = null, slot = 8))
        val shop = catalog.resolve(raw(archetypes = listOf("food", "bows")), mapOf("food" to placed, "bows" to later))
        assertEquals(mapOf("bread" to 0, "apple" to 9, "bow" to 8), shop.slots)
    }

    @Test
    fun `two entries the shop puts in one slot are refused`() {
        assertFailsWith<ConfigurationValueException> {
            catalog.resolve(raw(archetypes = listOf("food"), slots = mapOf("bread" to 3, "apple" to 3)), mapOf("food" to placed))
        }
    }

    @Test
    fun `a slot for an untraded material is refused`() {
        assertFailsWith<ConfigurationValueException> { catalog.resolve(raw(slots = mapOf("bow" to 1)), emptyMap()) }
    }
}
