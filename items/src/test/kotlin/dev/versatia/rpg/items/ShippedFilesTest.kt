package dev.versatia.rpg.items

import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.LoreOrder
import dev.versatia.rpg.items.config.LoreSettings
import dev.versatia.rpg.items.config.SetsMapper
import dev.versatia.rpg.items.config.StatDecimals
import dev.versatia.rpg.items.config.TooltipStyleId
import dev.versatia.rpg.items.config.Unusable
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.bukkit.configuration.file.YamlConfiguration
import org.mockbukkit.mockbukkit.MockBukkit

/** A key the code reads missing from the shipped messages fails that message on the server, so it fails the build. */
class ShippedFilesTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun yaml(resource: String) =
        YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream(resource)) { "$resource is not on the classpath" }.reader())

    @Test
    fun `the messages hold every key the code names`() {
        val messages = yaml("/resources/messages/items.yml")
        val key = Regex("\"((?:lore|give|list)(?:\\.[a-z-]+)+)\"")
        val named = File("src/main/kotlin").walk().filter { it.extension == "kt" && it.parentFile.name != "config" }.flatMap { file -> key.findAll(file.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue(named.size >= 10, "found only $named in the sources")
        for (name in named) assertTrue(messages.isString(name), "messages/items.yml lacks $name")
        for (kind in listOf("level", "classes", "stat")) for (state in listOf("neutral", "met", "unmet")) assertTrue(messages.isString("lore.requirement.$kind.$state"), "messages/items.yml lacks lore.requirement.$kind.$state")
        for (part in listOf("stats", "requirements")) assertTrue(messages.isString("lore.header.$part"), "messages/items.yml lacks lore.header.$part")
        for (slot in CatalogMapper.SLOTS) assertTrue(messages.isString("lore.kind.${slot.name.lowercase()}"), "messages/items.yml lacks lore.kind.${slot.name.lowercase()}")
    }

    @Test
    fun `the shipped items yml has no type`() = assertEquals(emptyMap(), CatalogMapper.map(yaml("/resources/items.yml").getConfigurationSection("items")!!).types)

    @Test
    fun `the shipped items yml has no set`() = assertEquals(emptyMap(), SetsMapper.map(yaml("/resources/items.yml").getConfigurationSection("sets")!!))

    @Test
    fun `the shipped config yml lays out the default order`() {
        val config = yaml("/resources/config.yml")
        assertEquals(LoreOrder.DEFAULT, LoreOrder.map(config, "lore.order"))
        assertEquals(emptyList(), config.getStringList("lore.hidden-stats"))
        assertEquals(Unusable.REQUIREMENTS.name.lowercase(), config.getString("lore.unusable"))
        val settings = LoreSettings()
        assertEquals(settings.unusableTooltip, TooltipStyleId.map(config, "lore.unusable-tooltip"))
        assertEquals(settings.decimalSeparator, config.getString("lore.decimal-separator"))
        assertEquals(settings.decimals, StatDecimals.map(config, "lore.decimals"))
    }

    @Test
    fun `the shipped styles define the variants of an item a player cannot use`() {
        val styles = yaml("/styles.yml")
        assertTrue(styles.isString("itemLore"))
        for (variant in listOf("unusableItem", "unmetRequirement")) assertTrue(styles.isString("$variant.style"), "styles.yml lacks $variant")
    }
}
