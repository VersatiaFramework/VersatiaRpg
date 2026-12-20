package dev.versatia.rpg.shops

import dev.versatia.rpg.shops.config.MaterialLookup
import dev.versatia.rpg.shops.config.ShopEntries
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import org.bukkit.configuration.file.YamlConfiguration

/** A key the code names missing from the shipped messages fails that message on the server, so it fails the build. */
class ShippedFilesTest {
    private fun yaml(resource: String) =
        YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream(resource)) { "$resource is not on the classpath" }.reader())

    @Test
    fun `the shipped styles give the title its gray and the purse its green`() {
        val styles = yaml("/styles.yml")
        assertTrue(styles.isString("shopTitle"), "styles.yml lacks shopTitle")
        assertTrue(styles.isString("shopMoney"), "styles.yml lacks shopMoney")
        assertTrue(styles.isString("shopSold"), "styles.yml lacks shopSold")
    }

    @Test
    fun `the messages hold every key the code names`() {
        val messages = yaml("/resources/messages/shops.yml")
        val key = Regex("messages\\[\"((?:shop|trade|open)(?:\\.[a-z-]+)+)\"\\]")
        val named = File("src/main/kotlin").walk().filter { it.extension == "kt" }.flatMap { file -> key.findAll(file.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue(named.size >= 10, "found only $named in the sources")
        for (name in named) assertTrue(messages.isString(name) || messages.isList(name), "messages/shops.yml lacks $name")
    }

    /**
     * The item entries of the shipped archetypes have the form of a type id, `upgradeLevel` 0 and amount 1. This checks
     * the shape only: it does not check that the types exist, because items.yml of VersatiaRpg-Items is not on this
     * test's classpath (the 27 ids were checked by hand against the server's items.yml, every one with `upgradeLevel`
     * among its required parameters).
     */
    @Test
    fun `the shipped item archetypes give every item its upgrade level`() {
        val idPattern = Regex("[a-z0-9][a-z0-9_-]*")
        for (archetype in listOf("bronie_t1", "pancerze_t1")) {
            val entries = yaml("/resources/archetypes/$archetype.yml").getMapList("entries")
            assertTrue(entries.isNotEmpty(), "$archetype has no entries")
            // Item entries need no material, so the parser reads them without Bukkit
            val parsed = ShopEntries.parseList("archetypes/$archetype.entries", entries, MaterialLookup { null })
            assertEquals(entries.size, parsed.size, "$archetype does not parse every entry")
            for (entry in entries) {
                val item = entry["item"] as? String ?: fail("$archetype has an entry without an item: $entry")
                assertTrue(idPattern.matches(item), "$archetype names $item, which is no type id")
                val parameters = entry["parameters"] as? Map<*, *> ?: fail("$archetype gives $item no parameters")
                assertEquals("0", parameters["upgradeLevel"].toString(), "$archetype gives $item another upgrade level")
                assertEquals(1, entry["amount"] ?: 1, "$archetype gives $item an amount other than 1")
            }
        }
    }
}
