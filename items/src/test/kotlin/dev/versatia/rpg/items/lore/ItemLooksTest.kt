package dev.versatia.rpg.items.lore

import dev.versatia.rpg.items.FakeMessages
import dev.versatia.rpg.items.ItemTypes
import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.config.LoreEntry
import dev.versatia.rpg.items.config.LoreSettings
import dev.versatia.rpg.items.config.Unusable
import dev.versatia.rpg.items.fakeText
import dev.versatia.rpg.items.plain
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.rpg.items.requirement.Unmet
import io.papermc.paper.datacomponent.DataComponentTypes
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import net.kyori.adventure.key.Key
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.mockbukkit.mockbukkit.MockBukkit

/** An item a player cannot use, with `lore.unusable: frame`, beside one they can and the one every player reads. */
class ItemLooksTest {
    private lateinit var plugin: Plugin
    private lateinit var player: Player
    private lateinit var types: ItemTypes
    private val settings = ItemSettings()
    private val extensions = LoreExtensions()
    private val lore = LoreSettings().apply {
        order = listOf(LoreEntry.Part("requirements"), LoreEntry.Space, LoreEntry.Part("unusable"))
        unusable = Unusable.FRAME
        unusableTooltip = "rpg:unusable"
    }
    private val texts = mapOf(
        "item.sword.name" to "Sword",
        "lore.header.requirements" to "",
        "lore.kind.hand" to "",
        "lore.requirement.level.neutral" to "Level: {level}",
        "lore.requirement.level.met" to "+ Level: {level}",
        "lore.requirement.level.unmet" to "- Level: {level} ({missing} more)",
        "lore.unusable-name-suffix" to " !",
        "lore.unusable-notice" to "You cannot use this item",
    )

    @BeforeTest
    fun mockServer() {
        player = MockBukkit.mock().addPlayer()
        plugin = MockBukkit.createMockPlugin()
        settings.catalog = CatalogMapper.map(YamlConfiguration().apply { loadFromString("items: {sword: {material: iron_sword, requires: {level: 10}}}") }.getConfigurationSection("items")!!)
        types = ItemTypes(plugin, settings, requirements(), extensions)
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun requirements() = Requirements(settings, Logger.getAnonymousLogger())

    private fun looks(texts: Map<String, String> = this.texts) = ItemLooks(types, settings, lore, extensions, requirements(), FakeMessages(texts), fakeText)

    private val sword get() = types.all.getValue("sword")
    private val item get() = types.create(sword, 1)
    private val unable get() = Reader(player, null, Unmet(levels = 7))
    private val able get() = Reader(player, null, null)

    private fun loreOf(reader: Reader, looks: ItemLooks = looks()) = looks.loreFor(item, sword, reader).map(::plain)

    @Test
    fun `an item a player cannot use is framed, marked and ends in the notice`() {
        assertEquals("Sword !", plain(looks().nameFor(item, sword, unable)))
        assertEquals(Key.key("rpg", "unusable"), looks().tooltipStyleFor(item, unable))
        assertEquals(
            listOf("<itemLore><unmetRequirement>- Level: 10 (7 more)</unmetRequirement></itemLore>", "", "<itemLore>You cannot use this item</itemLore>"),
            loreOf(unable),
        )
    }

    @Test
    fun `an item a player can use is left as it is`() {
        assertEquals("Sword", plain(looks().nameFor(item, sword, able)))
        assertNull(looks().tooltipStyleFor(item, able))
        assertEquals(listOf("<itemLore>+ Level: 10</itemLore>"), loreOf(able))
    }

    @Test
    fun `an empty suffix and an empty tooltip style change nothing`() {
        lore.unusableTooltip = ""
        assertEquals("Sword", plain(looks(texts + ("lore.unusable-name-suffix" to "")).nameFor(item, sword, unable)))
        assertNull(looks().tooltipStyleFor(item, unable))
    }

    @Test
    fun `one text serves a requirement met, missed and read by everyone`() {
        val looks = looks(texts.filterKeys { !it.startsWith("lore.requirement") } + ("lore.requirement.level" to "Level: {level}"))
        assertEquals("<itemLore>Level: 10</itemLore>", loreOf(able, looks).single())
        assertEquals("<itemLore><unmetRequirement>Level: 10</unmetRequirement></itemLore>", loreOf(unable, looks).first())
    }

    @Test
    fun `the last hook giving a tooltip style wins, below the one of an unusable item`() {
        extensions.addTooltipStyleHook(plugin) { _, _ -> Key.key("rpg", "common") }
        extensions.addTooltipStyleHook(plugin) { _, _ -> Key.key("rpg", "rare") }
        extensions.addTooltipStyleHook(plugin) { _, _ -> null }
        assertEquals(Key.key("rpg", "rare"), looks().tooltipStyleFor(item, able))
        assertEquals(Key.key("rpg", "unusable"), looks().tooltipStyleFor(item, unable))
        extensions.removeAllOf(plugin)
        assertNull(looks().tooltipStyleFor(item, able))
    }

    @Test
    fun `without ItemViews the item carries the neutral lore and the tooltip style of the hooks`() {
        extensions.addTooltipStyleHook(plugin) { _, _ -> Key.key("rpg", "rare") }
        val written = looks().refreshed(item)!!
        assertEquals(listOf("<itemLore>Level: 10</itemLore>"), written.getData(DataComponentTypes.LORE)?.lines()?.map(::plain))
        assertEquals(Key.key("rpg", "rare"), written.getData(DataComponentTypes.TOOLTIP_STYLE))
        assertNull(looks().refreshed(written))
    }

    @Test
    fun `model hooks change the model of a type that has one`() {
        settings.catalog = CatalogMapper.map(YamlConfiguration().apply { loadFromString("items: {sword: {material: iron_sword, model: 'rpg:sword'}}") }.getConfigurationSection("items")!!)
        extensions.addModelHook(plugin) { _, _ -> null }
        assertEquals(Key.key("rpg", "sword"), looks().refreshed(item)?.getData(DataComponentTypes.ITEM_MODEL))
        extensions.addModelHook(plugin) { _, model -> Key.key("${model.asString()}_rare") }
        assertEquals(Key.key("rpg", "sword_rare"), looks().refreshed(item)?.getData(DataComponentTypes.ITEM_MODEL))
    }

    @Test
    fun `equipment hooks change what a worn item shows, each what the one before gave`() {
        settings.catalog = CatalogMapper.map(YamlConfiguration().apply { loadFromString("items: {sword: {material: iron_helmet, slot: head, equipment: 'rpg:plate'}}") }.getConfigurationSection("items")!!)
        fun worn() = looks().refreshed(item)?.getData(DataComponentTypes.EQUIPPABLE)?.assetId()
        assertEquals(Key.key("rpg", "plate"), worn())
        extensions.addEquipmentHook(plugin) { _, equipment -> Key.key("${equipment.asString()}_rare") }
        extensions.addEquipmentHook(plugin) { _, _ -> null }
        extensions.addEquipmentHook(plugin) { _, equipment -> Key.key("${equipment.asString()}_old") }
        assertEquals(Key.key("rpg", "plate_rare_old"), worn())
        extensions.removeAllOf(plugin)
        assertEquals(Key.key("rpg", "plate"), worn())
    }
}
