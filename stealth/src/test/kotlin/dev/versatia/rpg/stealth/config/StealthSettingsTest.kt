package dev.versatia.rpg.stealth.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import org.bukkit.configuration.file.YamlConfiguration

class StealthSettingsTest {
    private fun yaml(text: String) = YamlConfiguration().apply { loadFromString(text) }

    @Test
    fun `a light level is 0 to 15`() {
        assertEquals(0, LightLevel.map(yaml("level: 0"), "level"))
        assertContains(assertFailsWith<ConfigurationValueException> { LightLevel.map(yaml("level: 16"), "level") }.message.orEmpty(), "from 0 to 15")
    }

    @Test
    fun `no light ends stealth at 16`() {
        assertEquals(16, ShowLevel.map(yaml("level: 16"), "level"))
        assertContains(assertFailsWith<ConfigurationValueException> { ShowLevel.map(yaml("level: 17"), "level") }.message.orEmpty(), "or 16")
        StealthSettings().apply { hideAtMost = 15; showAtLeast = 16 }.checkLight()
    }

    @Test
    fun `a crouch modifier is from -1 to 0`() {
        assertEquals(-0.5, CrouchModifier.map(yaml("crouch-modifier: -0.5"), "crouch-modifier"))
        assertContains(assertFailsWith<ConfigurationValueException> { CrouchModifier.map(yaml("crouch-modifier: 0.5"), "crouch-modifier") }.message.orEmpty(), "from -1")
    }

    @Test
    fun `a waypoint range is 0 to vanilla's base`() {
        assertEquals(32.0, WaypointRange.map(yaml("base: 32"), "base"))
        assertContains(assertFailsWith<ConfigurationValueException> { WaypointRange.map(yaml("base: -1"), "base") }.message.orEmpty(), "from 0 to 60000000")
        assertContains(assertFailsWith<ConfigurationValueException> { WaypointRange.map(yaml("base: 60000001"), "base") }.message.orEmpty(), "from 0 to 60000000")
    }

    @Test
    fun `a zero check interval fails`() =
        assertContains(assertFailsWith<ConfigurationValueException> { PositiveDuration.map(yaml("check-interval: 0s"), "check-interval") }.message.orEmpty(), "longer than zero")

    @Test
    fun `crossed thresholds fail`() {
        val settings = StealthSettings().apply { hideAtMost = 8; showAtLeast = 8 }
        assertContains(assertFailsWith<IllegalStateException> { settings.checkLight() }.message.orEmpty(), "light.show-at-least")
    }

    @Test
    fun `the shipped config reads`() {
        val config = YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream("/resources/config.yml")).reader())
        assertEquals(250.milliseconds, PositiveDuration.map(config, "check-interval"))
        val range = config.getConfigurationSection("range")!!
        assertEquals(-1.0, CrouchModifier.map(range, "crouch-modifier"))
        for (key in listOf("transmit-base", "receive-base")) assertEquals(6.0E7, WaypointRange.map(range, key))
        val light = config.getConfigurationSection("light")!!
        StealthSettings().apply { hideAtMost = LightLevel.map(light, "hide-at-most"); showAtLeast = ShowLevel.map(light, "show-at-least") }.checkLight()
        for (key in listOf("min-change-interval", "reveal.duration", "reveal.on-attack", "reveal.on-shot", "reveal.on-hit", "reveal.on-stand-up", "particles.enabled", "hide-from-creatures")) assertTrue(config.contains(key), "config.yml lacks $key")
    }
}
