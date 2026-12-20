package dev.versatia.rpg.stats.config

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The points settings as shipped validate at start; a bad stat id or pool figure fails naming its key. */
class PointSettingsTest {
    @Test
    fun `the shipped defaults validate`() {
        PointSettings().validate()
    }

    @Test
    fun `a stat id without a namespace of its own fails naming its key`() {
        val settings = PointSettings().apply { dexterity = "dexterity" }
        val failure = assertFailsWith<IllegalArgumentException> { settings.validate() }
        assertTrue(failure.message.orEmpty().contains("points.dexterity"), failure.message)
    }

    @Test
    fun `a stat id that is no id at all fails naming its key`() {
        val settings = PointSettings().apply { agility = "not a stat" }
        val failure = assertFailsWith<IllegalArgumentException> { settings.validate() }
        assertTrue(failure.message.orEmpty().contains("points.agility"), failure.message)
    }

    @Test
    fun `negative pool figures fail naming their key`() {
        val starting = assertFailsWith<IllegalArgumentException> { PointSettings().apply { this.starting = -1 }.validate() }
        assertTrue(starting.message.orEmpty().contains("points.starting"), starting.message)
        val perLevel = assertFailsWith<IllegalArgumentException> { PointSettings().apply { this.perLevel = -1 }.validate() }
        assertTrue(perLevel.message.orEmpty().contains("points.per-level"), perLevel.message)
    }
}
