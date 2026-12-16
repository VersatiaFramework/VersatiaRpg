package dev.versatia.rpg.items

import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.config.ParameterDefaultsMapper
import dev.versatia.rpg.items.lore.LoreExtensions
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.util.config.ConfigurationValueException
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin
import org.mockbukkit.mockbukkit.MockBukkit

/** The defaults of required parameters, and a parameter a plugin adds to some types. */
class ItemParametersTest {
    private lateinit var plugin: Plugin
    private lateinit var types: ItemTypes
    private val settings = ItemSettings()
    private val extensions = LoreExtensions()
    private val applied = mutableListOf<String>()
    private val sword get() = types.all.getValue("sword")
    private val apple get() = types.all.getValue("apple")

    private val quality = object : ItemParameter {
        override val values = listOf("1", "2")

        override fun appliesTo(type: ItemType) = type.id == "sword"

        override fun apply(item: ItemStack, value: String) {
            applied += value
        }
    }

    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
        plugin = MockBukkit.createMockPlugin()
        settings.catalog = CatalogMapper.map(section("{sword: {material: iron_sword, parameters: {required: [upgradeLevel]}}, apple: {material: apple}}"))
        settings.parameterDefaults = ParameterDefaultsMapper.map(section("{upgradeLevel: 0, dye: red}"))
        types = ItemTypes(plugin, settings, Requirements(settings, Logger.getAnonymousLogger()), extensions)
        extensions.addParameter(plugin, "quality", quality)
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun section(yaml: String) = YamlConfiguration().apply { loadFromString("it: $yaml") }.getConfigurationSection("it")!!

    @Test
    fun `a required parameter left out takes its default, a given one its value`() {
        assertEquals(mapOf("upgradeLevel" to "0"), types.parametersOf(types.create(sword, 1)))
        assertEquals(mapOf("upgradeLevel" to "7"), types.parametersOf(types.create(sword, 1, mapOf("upgradeLevel" to "7"))))
        assertEquals(emptyMap(), types.parametersOf(types.create(apple, 1)))
    }

    @Test
    fun `a required parameter without a default is missing`() {
        settings.parameterDefaults = emptyMap()
        assertEquals(ParameterProblem.Missing("upgradeLevel"), types.problemOf(sword, emptyMap()))
    }

    @Test
    fun `a default that is no value fails the load`() {
        assertFailsWith<ConfigurationValueException> { ParameterDefaultsMapper.map(section("{upgradeLevel: '+1'}")) }
    }

    @Test
    fun `an added parameter is applied when given and stays out of the type's own`() {
        assertEquals(mapOf("upgradeLevel" to "0"), types.parametersOf(types.create(sword, 1, mapOf("quality" to "2"))))
        types.create(sword, 1)
        assertEquals(listOf("2"), applied)
    }

    @Test
    fun `an added parameter takes only its values, on the types it applies to`() {
        assertNull(types.problemOf(sword, mapOf("quality" to "1")))
        assertEquals(ParameterProblem.UnknownValue("quality", "3", listOf("1", "2")), types.problemOf(sword, mapOf("quality" to "3")))
        assertEquals(ParameterProblem.Unknown("quality"), types.problemOf(apple, mapOf("quality" to "1")))
    }

    @Test
    fun `a set gives an added parameter to the types it applies to`() {
        val set = ItemSet("set", listOf(sword, apple))
        val given = mapOf("upgradeLevel" to "0", "quality" to "1")
        assertNull(set.problemOf(given, mapOf("quality" to quality.values)))
        assertEquals(given, set.parametersFor(sword, given, types.addedTo(sword).keys))
        assertEquals(emptyMap(), set.parametersFor(apple, given, types.addedTo(apple).keys))
    }

    @Test
    fun `an added parameter goes with its plugin`() {
        extensions.removeAllOf(plugin)
        assertEquals(ParameterProblem.Unknown("quality"), types.problemOf(sword, mapOf("quality" to "1")))
    }
}
