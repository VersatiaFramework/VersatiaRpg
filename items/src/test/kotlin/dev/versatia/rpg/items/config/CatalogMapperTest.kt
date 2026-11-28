package dev.versatia.rpg.items.config

import dev.versatia.rpg.items.ItemRequirements
import dev.versatia.rpg.items.ItemType
import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.EquipmentSlot
import org.mockbukkit.mockbukkit.MockBukkit

/** items.yml read into types: defaults derived from the material, every mistake reported with its place. */
class CatalogMapperTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun read(yaml: String) = CatalogMapper.map(YamlConfiguration().apply { loadFromString(yaml) }.getConfigurationSection("items")!!)

    private fun failure(yaml: String) = assertFailsWith<ConfigurationValueException> { read(yaml) }.message.orEmpty()

    @Test
    fun `a type reads its material, model, slot, stats and requirements`() {
        val catalog = read(
            """
            items:
              great_axe:
                material: iron_axe
                model: rpg:great_axe
                slot: off_hand
                stats: {minecraft:attack_damage: 9, rpg:strength: 2.5}
                requires: {level: 20, classes: [barbarian], stats: {rpg:strength: 30}, rank: noble}
            """.trimIndent(),
        )
        val expected = ItemType(
            "great_axe",
            Material.IRON_AXE,
            NamespacedKey.fromString("rpg:great_axe"),
            EquipmentSlot.OFF_HAND,
            mapOf(NamespacedKey.minecraft("attack_damage") to 9.0, NamespacedKey.fromString("rpg:strength")!! to 2.5),
            ItemRequirements(20, listOf("barbarian"), mapOf(NamespacedKey.fromString("rpg:strength")!! to 30.0)),
        )
        assertEquals(mapOf("great_axe" to expected), catalog.types)
        assertEquals(listOf("rank"), catalog.otherKindsOf(expected))
    }

    @Test
    fun `a type without requires requires nothing`() =
        assertEquals(ItemRequirements(), read("items:\n  stick: {material: stick, slot: hand}\n").types.getValue("stick").requirements)

    @Test
    fun `a material that is no item fails naming it`() = assertContains(failure("items:\n  sword: {material: iron_swrod}\n"), "iron_swrod")

    @Test
    fun `a slot outside the six fails naming them`() = assertContains(failure("items:\n  sword: {material: iron_sword, slot: body}\n"), "hand, off_hand, head")

    @Test
    fun `a stat that is no id fails naming it`() = assertContains(failure("items:\n  sword: {material: iron_sword, stats: {Attack Damage: 3}}\n"), "Attack Damage")

    @Test
    fun `a type id with upper-case letters fails`() = assertContains(failure("items:\n  ShortSword: {material: iron_sword}\n"), "not a type id")

    @Test
    fun `a negative level fails`() = assertContains(failure("items:\n  sword: {material: iron_sword, requires: {level: -1}}\n"), "0 or more")
}
