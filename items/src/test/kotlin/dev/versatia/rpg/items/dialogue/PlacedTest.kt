package dev.versatia.rpg.items.dialogue

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.mockbukkit.mockbukkit.MockBukkit

/** Where items a dialogue gives go in an inventory, as Inventory.addItem would put them, and whether they fit. */
class PlacedTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun stack(material: Material, amount: Int) = ItemStack.of(material, amount)

    @Test
    fun `items fit into an empty slot`() = assertNotNull(placed(listOf(null, stack(Material.STONE, 64)), listOf(stack(Material.DIRT, 64))))

    @Test
    fun `items stack onto similar ones before taking a slot`() =
        assertNotNull(placed(listOf(stack(Material.DIRT, 60), stack(Material.STONE, 64)), listOf(stack(Material.DIRT, 4))))

    @Test
    fun `items beyond the room of similar ones and empty slots do not fit`() =
        assertNull(placed(listOf(stack(Material.DIRT, 60), stack(Material.STONE, 64)), listOf(stack(Material.DIRT, 5))))

    @Test
    fun `two stacks need two slots`() {
        val swords = listOf(stack(Material.IRON_SWORD, 1), stack(Material.IRON_SWORD, 1))
        assertNull(placed(listOf(null, stack(Material.STONE, 64)), swords))
        assertNotNull(placed(listOf(null, null), swords))
    }

    @Test
    fun `the slots after placing hold the items`() {
        val after = assertNotNull(placed(listOf(stack(Material.DIRT, 60), null), listOf(stack(Material.DIRT, 10))))
        assertEquals(listOf(64, 6), after.map { it?.amount })
    }
}
