package dev.versatia.rpg.shops.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.bukkit.configuration.file.YamlConfiguration

class ShopDefinitionsTest {
    private val materials = MaterialLookup { name ->
        when (ShopEntries.keyOf(name)) {
            "bread" -> MaterialInfo(64, false)
            "wheat" -> MaterialInfo(64, false)
            "iron_sword" -> MaterialInfo(1, false)
            "air" -> MaterialInfo(64, true)
            else -> null
        }
    }

    private fun shops(body: String): Map<String, ShopRaw> {
        val yaml = "shops:\n" + body.prependIndent("  ")
        val section = YamlConfiguration.loadConfiguration(yaml.reader()).getConfigurationSection("shops")!!
        return ShopDefinitions.map(section, materials)
    }

    @Test
    fun `a full shop parses archetypes entries remove and prices`() {
        val parsed = shops(
            """
            kowal:
              title: Kowal
              archetypes: [swords]
              entries:
                - {material: bread, buy: 8}
              remove: [stone_sword]
              prices:
                iron_sword: {buy: 120}
            """.trimIndent(),
        )
        val shop = parsed.getValue("kowal")
        assertEquals("Kowal", shop.title)
        assertEquals(listOf("swords"), shop.archetypes)
        assertEquals(listOf(ShopEntry("bread", 1, buy = 8, sell = null)), shop.entries)
        assertEquals(listOf("stone_sword"), shop.remove)
        assertEquals(mapOf("iron_sword" to PriceChange(120, null, hasBuy = true, hasSell = false)), shop.prices)
    }

    @Test
    fun `an entry sold once says so, and the rest are sold again and again`() {
        val parsed = shops("s:\n  title: S\n  entries:\n    - {material: iron_sword, buy: 90, once: true}\n    - {material: bread, buy: 8, once: false}\n    - {item: sword_1, buy: 120, sell: 10, once: true}\n")
        assertEquals(listOf(true, false, true), parsed.getValue("s").entries.map { it.once })
    }

    @Test
    fun `once without a price to buy, or that is no yes or no, is refused`() {
        for (entry in listOf("{material: bread, sell: 1, once: true}", "{material: bread, buy: 1, once: tak}")) {
            assertFailsWith<ConfigurationValueException>(entry) { shops("s:\n  title: S\n  entries:\n    - $entry\n") }
        }
    }

    @Test
    fun `missing lists default to empty`() {
        val parsed = shops("s:\n  title: S\n")
        assertEquals(ShopRaw("s", "S", emptyList(), emptyList(), emptyList(), emptyMap()), parsed.getValue("s"))
    }

    @Test
    fun `a namespaced material shares its key`() {
        val parsed = shops("s:\n  title: S\n  entries:\n    - {material: minecraft:bread, buy: 1}\n")
        assertEquals("bread", parsed.getValue("s").entries.single().material)
    }

    @Test
    fun `an id outside the pattern is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("Kowal:\n  title: Kowal\n")
        }
    }

    @Test
    fun `an unknown material is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: mithril, buy: 1}\n")
        }
    }

    @Test
    fun `an unknown archetype id is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  archetypes: [Swords]\n")
        }
    }

    @Test
    fun `a price change with no price is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  prices:\n    bread: {}\n")
        }
    }

    @Test
    fun `an item entry names its type and parameters and needs no material`() {
        val parsed = shops("s:\n  title: S\n  entries:\n    - {item: sword_1, parameters: {upgradeLevel: 0}, buy: 120, sell: 45}\n")
        val entry = parsed.getValue("s").entries.single()
        assertEquals(ShopEntry(null, 1, buy = 120, sell = 45, item = "sword_1", parameters = mapOf("upgradeLevel" to "0")), entry)
        assertEquals("item:sword_1/upgradeLevel=0", entry.key)
    }

    @Test
    fun `an item entry without parameters has none`() {
        val entry = shops("s:\n  title: S\n  entries:\n    - {item: bow_1, buy: 140}\n").getValue("s").entries.single()
        assertEquals(emptyMap(), entry.parameters)
        assertEquals("item:bow_1", entry.key)
    }

    @Test
    fun `an entry naming both a material and an item is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: bread, item: sword_1, buy: 1}\n")
        }
    }

    @Test
    fun `an entry naming neither a material nor an item is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {buy: 1}\n")
        }
    }

    @Test
    fun `parameters on a material entry are refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: bread, parameters: {upgradeLevel: 0}, buy: 1}\n")
        }
    }

    @Test
    fun `an item entry names an amount from 1 to 99`() {
        for (amount in listOf(0, 100)) {
            assertFailsWith<ConfigurationValueException> {
                shops("s:\n  title: S\n  entries:\n    - {item: arrow_quiver, amount: $amount, buy: 1}\n")
            }
        }
        shops("s:\n  title: S\n  entries:\n    - {item: arrow_quiver, amount: 16, buy: 1}\n")
    }

    @Test
    fun `an item id outside the pattern is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {item: Sword_1, buy: 1}\n")
        }
    }

    @Test
    fun `a parameter value outside the pattern is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {item: sword_1, parameters: {upgradeLevel: \"a b\"}, buy: 1}\n")
        }
    }

    @Test
    fun `a missing section maps to no shops`() {
        val empty = YamlConfiguration()
        assertNull(empty.getConfigurationSection("shops"))
    }

    @Test
    fun `entries and the shop name slots of the window`() {
        val shop = shops(
            """
            s:
              title: S
              archetypes: [swords]
              entries:
                - {material: bread, buy: 8, slot: 35}
                - {item: sword_1, buy: 120, slot: 0}
              slots:
                iron_sword: 12
            """.trimIndent(),
        ).getValue("s")
        assertEquals(listOf<Int?>(35, 0), shop.entries.map { it.slot })
        assertEquals(mapOf("iron_sword" to 12), shop.slots)
    }

    @Test
    fun `a slot outside the window, or one that is no whole number, is refused`() {
        for (slot in listOf("36", "-1", "1.5", "top")) {
            assertFailsWith<ConfigurationValueException>(slot) {
                shops("s:\n  title: S\n  entries:\n    - {material: bread, buy: 1, slot: $slot}\n")
            }
            assertFailsWith<ConfigurationValueException>(slot) { shops("s:\n  title: S\n  slots:\n    bread: $slot\n") }
        }
    }

    @Test
    fun `two entries of one list in one slot are refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: bread, buy: 1, slot: 4}\n    - {material: wheat, buy: 1, slot: 4}\n")
        }
    }

    @Test
    fun `prices removals and slots name an item by its key, parameters included`() {
        val key = "item:sword_1/upgradeLevel=0"
        val shop = shops("s:\n  title: S\n  remove: [\"$key\"]\n  prices:\n    \"$key\": {buy: 5}\n  slots:\n    \"$key\": 7\n").getValue("s")
        assertEquals(listOf(key), shop.remove)
        assertEquals(setOf(key), shop.prices.keys)
        assertEquals(mapOf(key to 7), shop.slots)
    }

    @Test
    fun `a price change drops a price with none`() {
        val parsed = shops("s:\n  title: S\n  prices:\n    bread: {buy: none}\n")
        assertEquals(mapOf("bread" to PriceChange(null, null, hasBuy = true, hasSell = false)), parsed.getValue("s").prices)
    }

    @Test
    fun `an entry without sell is bought back unless it says sell none`() {
        val entries = shops("s:\n  title: S\n  entries:\n    - {material: bread, buy: 8}\n    - {material: wheat, buy: 8, sell: none}\n").getValue("s").entries
        assertEquals(listOf(true, false), entries.map { it.bought })
        assertEquals(listOf(false, true), entries.map { it.noSell })
        assertFailsWith<ConfigurationValueException> { shops("s:\n  title: S\n  entries:\n    - {material: bread, sell: none}\n") }
    }

    @Test
    fun `sell-parameters name the only tier or upgrade bought`() {
        val entry = shops("s:\n  title: S\n  entries:\n    - {item: sword_1, buy: 120, sell-parameters: {itemTier: 2, upgradeLevel: 3}}\n").getValue("s").entries.single()
        assertEquals(mapOf("itemTier" to "2", "upgradeLevel" to "3"), entry.sellParameters)
        for (wrong in listOf("{itemTier: 7}", "{upgradeLevel: 10}", "{quality: 1}")) {
            assertFailsWith<ConfigurationValueException>(wrong) {
                shops("s:\n  title: S\n  entries:\n    - {item: sword_1, buy: 120, sell-parameters: $wrong}\n")
            }
        }
    }
}
