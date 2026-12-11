package dev.versatia.rpg.items

import kotlin.test.Test
import kotlin.test.assertEquals
import org.bukkit.NamespacedKey

class ItemStatsTest {
    private val speed = NamespacedKey.minecraft("movement_speed")
    private val health = NamespacedKey.minecraft("max_health")

    @Test
    fun `multipliers of items multiply and what they add sums`() {
        val helmet = ItemStats(mapOf(health to 2.0), mapOf(speed to -0.2))
        val chest = ItemStats(mapOf(health to 6.0), mapOf(speed to -0.15))
        val sum = ItemStats.NONE + helmet + chest
        assertEquals(mapOf(health to 8.0), sum.add)
        assertEquals(0.8 * 0.85 - 1, sum.multipliers.getValue(speed), 1e-12)
    }
}
