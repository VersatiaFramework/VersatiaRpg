package dev.versatia.rpg.stats.icon

import org.bukkit.Material
import kotlin.test.Test
import kotlin.test.assertEquals

class StatsIconMaterialTest {
    @Test
    fun `points to give out make the book enchanted`() {
        assertEquals(Material.ENCHANTED_BOOK, StatsIconSlot.materialFor(1))
        assertEquals(Material.ENCHANTED_BOOK, StatsIconSlot.materialFor(100))
    }

    @Test
    fun `an empty or negative pool is a plain book`() {
        assertEquals(Material.BOOK, StatsIconSlot.materialFor(0))
        assertEquals(Material.BOOK, StatsIconSlot.materialFor(-3))
    }
}
