package dev.versatia.rpg.shops.items

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.mockbukkit.mockbukkit.MockBukkit

class ShopLoreTest {
    private lateinit var lore: ShopLore

    @BeforeTest
    fun start() {
        MockBukkit.mock()
        lore = ShopLore(MockBukkit.createMockPlugin())
    }

    @AfterTest
    fun stop() = MockBukkit.unmock()

    @Test
    fun `an item no shop shows has no lines`() = assertEquals(emptyList(), lore.read(ItemStack.of(Material.IRON_SWORD)))

    @Test
    fun `the lines written on a copy are read back with their look, the original untouched`() {
        val original = ItemStack.of(Material.IRON_SWORD)
        val copy = original.clone()
        val lines = listOf(
            Component.text("Kupno: 10", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false),
            Component.text("Wyprzedane"),
        )
        lore.write(copy, lines)
        assertEquals(lines, lore.read(copy))
        assertEquals(emptyList(), lore.read(original))
    }
}
