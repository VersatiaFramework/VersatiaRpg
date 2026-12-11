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
            "rpg:great_axe",
            null,
            EquipmentSlot.OFF_HAND,
            mapOf(NamespacedKey.minecraft("attack_damage") to 9.0, NamespacedKey.fromString("rpg:strength")!! to 2.5),
            ItemRequirements(20, listOf("barbarian"), mapOf(NamespacedKey.fromString("rpg:strength")!! to 30.0)),
        )
        assertEquals(mapOf("great_axe" to expected), catalog.types)
        assertEquals(listOf("rank"), catalog.otherKindsOf(expected))
    }

    @Test
    fun `a type reads its multipliers as fractions`() {
        val type = read("items:\n  boots: {material: leather_boots, multipliers: {minecraft:movement_speed: -0.2}}\n").types.getValue("boots")
        assertEquals(mapOf(NamespacedKey.minecraft("movement_speed") to -0.2), type.multipliers)
    }

    @Test
    fun `a multiplier of a stat that is no id fails naming it`() =
        assertContains(failure("items:\n  boots: {material: leather_boots, multipliers: {Move Speed: -0.2}}\n"), "Move Speed")

    private fun sets(yaml: String) = SetsMapper.map(YamlConfiguration().apply { loadFromString(yaml) }.getConfigurationSection("sets")!!)

    private fun setFailure(yaml: String) = assertFailsWith<ConfigurationValueException> { sets(yaml) }.message.orEmpty()

    @Test
    fun `a set lists the ids of its types in order`() =
        assertEquals(mapOf("set_mage" to listOf("mage_helmet", "mage_boots")), sets("sets:\n  set_mage: [mage_helmet, mage_boots]\n"))

    @Test
    fun `a set without types fails naming it`() = assertContains(setFailure("sets:\n  set_mage: []\n"), "sets.set_mage")

    @Test
    fun `a set naming a bad type id fails naming it`() = assertContains(setFailure("sets:\n  set_mage: [Mage Helmet]\n"), "Mage Helmet")

    @Test
    fun `a set id that is no id fails naming it`() = assertContains(setFailure("sets:\n  Set Mage: [helmet]\n"), "Set Mage")

    @Test
    fun `a type may be dropped and traded unless it says otherwise`() {
        val types = read("items:\n  stick: {material: stick}\n  ring: {material: emerald, droppable: false, tradeable: false}\n").types
        assertEquals(true to true, types.getValue("stick").let { it.droppable to it.tradeable })
        assertEquals(false to false, types.getValue("ring").let { it.droppable to it.tradeable })
    }

    @Test
    fun `a flag that is no boolean fails naming its place`() =
        assertContains(failure("items:\n  ring: {material: emerald, slot: hand, droppable: maybe}\n"), "items.ring.droppable")

    @Test
    fun `a type without requires requires nothing`() =
        assertEquals(ItemRequirements(), read("items:\n  stick: {material: stick, slot: hand}\n").types.getValue("stick").requirements)

    @Test
    fun `a type reads the range its attacks reach`() =
        assertEquals(2.0..4.5, read("items:\n  hammer: {material: iron_sword, slot: hand, attack-range: {min: 2, max: 4.5}}\n").types.getValue("hammer").attackRange)

    @Test
    fun `a range ending before it starts fails naming it`() =
        assertContains(failure("items:\n  hammer: {material: iron_sword, slot: hand, attack-range: {min: 3, max: 2}}\n"), "attack-range")

    @Test
    fun `a worn type reads its equipment`() =
        assertEquals(
            "rpg:leather_coat",
            read("items:\n  coat: {material: leather_chestplate, slot: chest, equipment: rpg:leather_coat}\n").types.getValue("coat").equipment,
        )

    @Test
    fun `an equipment that is no id fails naming it`() =
        assertContains(failure("items:\n  coat: {material: leather_chestplate, slot: chest, equipment: Leather Coat}\n"), "Leather Coat")

    @Test
    fun `an equipment of a type held in the hand fails naming its slot`() =
        assertContains(failure("items:\n  sword: {material: iron_sword, slot: hand, equipment: rpg:sword}\n"), "slot is hand")

    @Test
    fun `a type reads its parameters, which its model and equipment may name`() {
        val coat = read(
            """
            items:
              coat:
                material: leather_chestplate
                slot: chest
                model: rpg:coat_{upgradeLevel}
                equipment: rpg:coat_{upgradeLevel}
                parameters:
                  required: [upgradeLevel]
                  optional: [colour]
            """.trimIndent(),
        ).types.getValue("coat")
        assertEquals(listOf("upgradeLevel"), coat.requiredParameters)
        assertEquals(listOf("colour"), coat.optionalParameters)
        assertEquals("rpg:coat_{upgradeLevel}", coat.equipment)
    }

    @Test
    fun `a model naming a parameter the type lacks fails naming it`() =
        assertContains(failure("items:\n  coat: {material: leather_chestplate, slot: chest, model: 'rpg:coat_{tier}'}\n"), "{tier} is no parameter")

    @Test
    fun `parameters other than required and optional fail naming them`() =
        assertContains(failure("items:\n  coat: {material: leather_chestplate, slot: chest, parameters: {tier: true}}\n"), "parameters.tier")

    @Test
    fun `a parameter both required and optional fails naming it`() =
        assertContains(
            failure("items:\n  coat: {material: leather_chestplate, slot: chest, parameters: {required: [tier], optional: [tier]}}\n"),
            "names tier twice",
        )

    @Test
    fun `a parameter name with a space fails naming it`() =
        assertContains(failure("items:\n  coat: {material: leather_chestplate, slot: chest, parameters: {optional: [upgrade level]}}\n"), "upgrade level")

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
