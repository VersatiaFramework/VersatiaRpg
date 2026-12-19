package dev.versatia.rpg.stats.config

import dev.versatia.rpg.stats.Stat
import dev.versatia.rpg.stats.points.PointStat
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.bukkit.NamespacedKey

/** The points settings as shipped validate at start; a bad stat id or pool figure fails naming its key. */
class PointSettingsTest {
    private fun settings(block: PointSettings.() -> Unit = {}): PointSettings {
        val definitions = StatSettings().apply {
            this.definitions = PointStat.entries.associate { stat ->
                Stat(NamespacedKey.fromString("marpg:${stat.id}")!!) to
                    StatDefinition(0.0, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)
            }
        }
        return PointSettings(definitions).apply(block)
    }

    @Test
    fun `the shipped defaults validate`() {
        settings().validate()
    }

    @Test
    fun `a stat id without a namespace of its own fails naming its key`() {
        val failure = assertFailsWith<IllegalArgumentException> { settings { dexterity = "dexterity" }.validate() }
        assertTrue(failure.message.orEmpty().contains("points.dexterity"), failure.message)
    }

    @Test
    fun `a stat id that is no id at all fails naming its key`() {
        val failure = assertFailsWith<IllegalArgumentException> { settings { agility = "not a stat" }.validate() }
        assertTrue(failure.message.orEmpty().contains("points.agility"), failure.message)
    }

    @Test
    fun `negative pool figures fail naming their key`() {
        val starting = assertFailsWith<IllegalArgumentException> { settings { this.starting = -1 }.validate() }
        assertTrue(starting.message.orEmpty().contains("points.starting"), starting.message)
        val perLevel = assertFailsWith<IllegalArgumentException> { settings { this.perLevel = -1 }.validate() }
        assertTrue(perLevel.message.orEmpty().contains("points.per-level"), perLevel.message)
    }

    @Test
    fun `two stats naming the same stat fail`() {
        val failure = assertFailsWith<IllegalArgumentException> { settings { dexterity = "marpg:agility" }.validate() }
        assertTrue(failure.message.orEmpty().contains("same stat twice"), failure.message)
    }

    @Test
    fun `a stat missing from the shipped definitions fails naming its key`() {
        val failure = assertFailsWith<IllegalArgumentException> { PointSettings(StatSettings()).validate() }
        assertTrue(failure.message.orEmpty().contains("points.dexterity"), failure.message)
        assertTrue(failure.message.orEmpty().contains("marpg:dexterity"), failure.message)
    }
}
