package dev.versatia.rpg.items

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import org.bukkit.Material
import org.bukkit.inventory.EquipmentSlot

internal class ItemSetTest {
    private fun type(id: String, required: List<String> = emptyList(), optional: List<String> = emptyList()) =
        ItemType(id, Material.LEATHER_HELMET, null, null, EquipmentSlot.HEAD, emptyMap(), ItemRequirements(), required, optional)

    private val helmet = type("mage_helmet", required = listOf("upgradeLevel"))
    private val robe = type("mage_robe", required = listOf("upgradeLevel", "dye"))
    private val boots = type("mage_boots", required = listOf("upgradeLevel"), optional = listOf("dye", "glow"))
    private val set = ItemSet("set_mage", listOf(helmet, robe, boots))

    @Test
    fun `a set requires what any of its types requires, once`() = assertEquals(listOf("upgradeLevel", "dye"), set.requiredParameters)

    @Test
    fun `a parameter one type requires is not optional for the set`() = assertEquals(listOf("glow"), set.optionalParameters)

    @Test
    fun `a set without a required parameter reports it`() =
        assertEquals(ParameterProblem.Missing("dye"), set.problemOf(mapOf("upgradeLevel" to "6")))

    @Test
    fun `a parameter no type has is unknown`() =
        assertEquals(ParameterProblem.Unknown("color"), set.problemOf(mapOf("upgradeLevel" to "6", "dye" to "red", "color" to "x")))

    @Test
    fun `a bad value is reported`() {
        assertIs<ParameterProblem.BadValue>(set.problemOf(mapOf("upgradeLevel" to "+6", "dye" to "red")))
    }

    @Test
    fun `all required parameters make a good set`() = assertNull(set.problemOf(mapOf("upgradeLevel" to "6", "dye" to "red")))

    @Test
    fun `a value goes to each type that has a parameter of the name`() {
        val given = mapOf("upgradeLevel" to "6", "dye" to "red", "glow" to "1")
        assertEquals(mapOf("upgradeLevel" to "6"), set.parametersFor(helmet, given))
        assertEquals(mapOf("upgradeLevel" to "6", "dye" to "red"), set.parametersFor(robe, given))
        assertEquals(given, set.parametersFor(boots, given))
    }
}
