package dev.versatia.rpg.items.requirement

import dev.versatia.rpg.items.ItemStats
import dev.versatia.rpg.items.ItemType
import dev.versatia.rpg.items.LoreView
import dev.versatia.rpg.items.Requirement
import dev.versatia.rpg.items.characters.CharactersLink
import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.stats.StatsLink
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.kyori.adventure.text.Component
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock

/** What a player misses of a type's requirements, each apart, as the lore marks it for them. */
class RequirementsTest {
    private lateinit var server: ServerMock
    private val strength = NamespacedKey("rpg", "strength")

    @BeforeTest
    fun mockServer() {
        server = MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun axeFor(playedClass: String?, strengthWithoutItems: Double): Pair<Requirements, ItemType> {
        val settings = ItemSettings()
        val yaml = """
            items:
              great_axe:
                material: iron_axe
                slot: hand
                requires:
                  level: 10
                  classes: [barbarian]
                  stats: {rpg:strength: 30}
                  rank: noble
            """.trimIndent()
        settings.catalog = CatalogMapper.map(YamlConfiguration().apply { loadFromString(yaml) }.getConfigurationSection("items")!!)
        val characters = object : CharactersLink {
            override val onServer = true
            override val classes = listOf("warrior", "barbarian")

            override fun classOf(player: Player) = playedClass

            override fun className(classId: String) = Component.text(classId)
        }
        val stats = object : StatsLink {
            override val onServer = true

            override fun knows(stat: NamespacedKey) = true

            override fun isOwn(stat: NamespacedKey) = true

            override fun nameOf(stat: NamespacedKey) = Component.text(stat.asString())

            override fun withoutItems(player: Player, stat: NamespacedKey) = strengthWithoutItems

            override fun give(player: Player, stats: ItemStats) = Unit
        }
        val requirements = Requirements(settings, Logger.getAnonymousLogger(), characters, stats)
        requirements.checkRequirements()
        return requirements to settings.catalog.types.getValue("great_axe")
    }

    @Test
    fun `a player who misses everything misses each requirement apart`() {
        val (requirements, axe) = axeFor(playedClass = "warrior", strengthWithoutItems = 20.0)
        val player = server.addPlayer().apply { level = 5 }
        assertEquals(Unmet(levels = 5, classes = true, stats = mapOf(strength to 10.0), kinds = setOf("rank")), requirements.unmet(player, axe))
        assertFalse(requirements.meets(player, axe))
    }

    @Test
    fun `a kind a plugin adds is met as that plugin says`() {
        val (requirements, axe) = axeFor(playedClass = "barbarian", strengthWithoutItems = 30.0)
        requirements.add(MockBukkit.createMockPlugin(), "rank", object : Requirement<String> {
            override fun read(section: ConfigurationSection, key: String) = section.getString(key).orEmpty()

            override fun isMet(player: Player, value: String) = value == "noble"

            override fun lines(value: String, view: LoreView) = listOf(Component.text(value))
        })
        val player = server.addPlayer().apply { level = 10 }
        assertTrue(requirements.unmet(player, axe).isEmpty)
        assertTrue(requirements.meets(player, axe))
    }
}
