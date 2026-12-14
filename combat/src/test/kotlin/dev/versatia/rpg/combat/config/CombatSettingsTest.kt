package dev.versatia.rpg.combat.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds
import org.bukkit.configuration.file.YamlConfiguration

class CombatSettingsTest {
    private fun yaml(text: String) = YamlConfiguration().apply { loadFromString(text) }

    @Test
    fun `a duration is read with its unit`() = assertEquals(15.seconds, PositiveDuration.map(yaml("duration: 15s"), "duration"))

    @Test
    fun `a zero duration fails`() = assertContains(assertFailsWith<ConfigurationValueException> { PositiveDuration.map(yaml("duration: 0s"), "duration") }.message.orEmpty(), "longer than zero")

    @Test
    fun `a pace may be zero but not below`() {
        assertEquals(0.0, Pace.map(yaml("health: 0"), "health"))
        assertContains(assertFailsWith<ConfigurationValueException> { Pace.map(yaml("health: -0.5"), "health") }.message.orEmpty(), "at least 0")
    }

    @Test
    fun `the shipped config reads`() {
        val config = YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream("/resources/config.yml")).reader())
        assertEquals(10.seconds, PositiveDuration.map(config, "duration"))
        val regeneration = config.getConfigurationSection("regeneration")!!
        assertEquals(0.3, Pace.map(regeneration, "health"))
        assertEquals(0.3, Pace.map(regeneration, "food"))
        val dodge = config.getConfigurationSection("dodge")!!
        assertEquals(0.9, NonNegative.map(dodge, "strength"))
        assertEquals(1.seconds, NonNegativeDuration.map(dodge, "cooldown"))
    }

    @Test
    fun `a dodge cooldown may be zero but not below`() {
        assertEquals(0.seconds, NonNegativeDuration.map(yaml("cooldown: 0s"), "cooldown"))
        assertContains(assertFailsWith<ConfigurationValueException> { NonNegative.map(yaml("strength: -1"), "strength") }.message.orEmpty(), "at least 0")
    }
}
