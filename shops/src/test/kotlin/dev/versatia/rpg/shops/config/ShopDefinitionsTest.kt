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
    fun `a missing section maps to no shops`() {
        val empty = YamlConfiguration()
        assertNull(empty.getConfigurationSection("shops"))
    }
}
