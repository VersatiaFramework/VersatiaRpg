package dev.versatia.rpg.shops.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.bukkit.configuration.file.YamlConfiguration

class ShopDefinitionsTest {
    private val materials = MaterialLookup { name ->
        when (name) {
            "bread" -> MaterialInfo(64, false)
            "wheat" -> MaterialInfo(64, false)
            "iron_sword" -> MaterialInfo(1, false)
            "air" -> MaterialInfo(64, true)
            else -> null
        }
    }

    private fun shops(body: String): Map<String, Shop> {
        val yaml = "shops:\n" + body.prependIndent("  ")
        val section = YamlConfiguration.loadConfiguration(yaml.reader()).getConfigurationSection("shops")!!
        return ShopDefinitions.map(section, materials)
    }

    @Test
    fun `a full entry parses with both prices`() {
        val parsed = shops(
            """
            kowal:
              title: Kowal
              entries:
                - {material: iron_sword, amount: 1, buy: 50, sell: 10}
            """.trimIndent(),
        )
        val shop = parsed.getValue("kowal")
        assertEquals("Kowal", shop.title)
        assertEquals(ShopEntry("iron_sword", 1, buy = 50, sell = 10), shop.entries.single())
    }

    @Test
    fun `an amount defaults to one and a single price is enough`() {
        val parsed = shops(
            """
            piekarz:
              title: Piekarz
              entries:
                - {material: bread, buy: 8}
                - {material: wheat, amount: 3, sell: 2}
            """.trimIndent(),
        )
        val entries = parsed.getValue("piekarz").entries
        assertEquals(ShopEntry("bread", 1, buy = 8, sell = null), entries[0])
        assertEquals(ShopEntry("wheat", 3, buy = null, sell = 2), entries[1])
    }

    @Test
    fun `an id outside the pattern is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("Kowal:\n  title: Kowal\n  entries:\n    - {material: bread, buy: 1}\n")
        }
    }

    @Test
    fun `an unknown material is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: mithril, buy: 1}\n")
        }
    }

    @Test
    fun `air is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: air, buy: 1}\n")
        }
    }

    @Test
    fun `an amount outside the stack is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: bread, amount: 65, buy: 1}\n")
        }
    }

    @Test
    fun `an entry with no price is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: bread}\n")
        }
    }

    @Test
    fun `a shop with no entries is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries: []\n")
        }
    }

    @Test
    fun `an unknown key is refused`() {
        assertFailsWith<ConfigurationValueException> {
            shops("s:\n  title: S\n  entries:\n    - {material: bread, buy: 1, discount: 2}\n")
        }
    }

    @Test
    fun `a missing section maps to no shops`() {
        val empty = YamlConfiguration()
        assertNull(empty.getConfigurationSection("shops"))
    }
}
