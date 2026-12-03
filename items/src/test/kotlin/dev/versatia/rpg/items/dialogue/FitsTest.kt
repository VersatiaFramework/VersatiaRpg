package dev.versatia.rpg.items.dialogue

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.mockbukkit.mockbukkit.MockBukkit

/** Whether items a dialogue gives fit into an inventory, as Inventory.addItem would put them. */
class FitsTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun stack(material: Material, amount: Int) = ItemStack.of(material, amount)

    @Test
    fun `items fit into an empty slot`() = assertTrue(fits(listOf(null, stack(Material.STONE, 64)), listOf(stack(Material.DIRT, 64))))

    @Test
    fun `items stack onto similar ones before taking a slot`() =
        assertTrue(fits(listOf(stack(Material.DIRT, 60), stack(Material.STONE, 64)), listOf(stack(Material.DIRT, 4))))

    @Test
    fun `items beyond the room of similar ones and empty slots do not fit`() =
        assertFalse(fits(listOf(stack(Material.DIRT, 60), stack(Material.STONE, 64)), listOf(stack(Material.DIRT, 5))))

    @Test
    fun `two stacks need two slots`() {
        val swords = listOf(stack(Material.IRON_SWORD, 1), stack(Material.IRON_SWORD, 1))
        assertFalse(fits(listOf(null, stack(Material.STONE, 64)), swords))
        assertTrue(fits(listOf(null, null), swords))
    }
}
