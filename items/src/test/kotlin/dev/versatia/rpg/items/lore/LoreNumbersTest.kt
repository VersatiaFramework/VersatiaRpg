package dev.versatia.rpg.items.lore

import dev.versatia.rpg.items.config.LoreSettings
import dev.versatia.rpg.items.config.StatDecimals
import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.NamespacedKey
import org.bukkit.configuration.file.YamlConfiguration

/** The numbers of the lore: the server's decimal separator, and as many decimals as `lore.decimals` gives their stat. */
class LoreNumbersTest {
    private val speed = NamespacedKey.minecraft("attack_speed")
    private val defense = NamespacedKey("rpg", "defense")
    private val health = NamespacedKey.minecraft("max_health")

    private fun decimals(yaml: String) = StatDecimals.map(YamlConfiguration().apply { loadFromString(yaml) }, "decimals")

    private val settings = LoreSettings().apply {
        decimalSeparator = ","
        decimals = decimals("decimals: {minecraft: {attack_speed: 1}, rpg: {defense: 0}}")
    }

    @Test
    fun `a stat shows all its decimals`() {
        assertEquals("1,0", settings.numberOf(speed, 1.0))
        assertEquals("1,6", settings.numberOf(speed, 1.6000000001))
        assertEquals("49", settings.numberOf(defense, 48.73))
    }

    @Test
    fun `a stat without decimals of its own shows up to two`() {
        assertEquals("2", settings.numberOf(health, 2.0))
        assertEquals("2,35", settings.numberOf(health, 2.346))
        assertEquals("2.5", LoreSettings().numberOf(health, 2.5))
    }

    @Test
    fun `what is missing never reads zero`() {
        assertEquals("1", settings.missingOf(defense, 0.04))
        assertEquals("0,1", settings.missingOf(health, 30 - 29.9))
    }

    @Test
    fun `too many decimals fail`() = assertContains(assertFailsWith<ConfigurationValueException> { decimals("decimals: {rpg: {defense: 9}}") }.message.orEmpty(), "0 to 4")
}
