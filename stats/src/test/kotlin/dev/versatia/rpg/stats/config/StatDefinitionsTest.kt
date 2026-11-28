package dev.versatia.rpg.stats.config

import dev.versatia.rpg.stats.Stat
import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.configuration.file.YamlConfiguration

class StatDefinitionsTest {
    private fun read(yaml: String) = StatDefinitions.map(YamlConfiguration().apply { loadFromString(yaml) }.getConfigurationSection("stats")!!)

    private fun failure(yaml: String) = assertFailsWith<ConfigurationValueException> { read(yaml) }.message.orEmpty()

    @Test
    fun `a stat reads its default and bounds, default 0 and unbounded when left out`() = assertEquals(
        mapOf(
            Stat.of("rpg:critical_chance") to StatDefinition(5.0, 0.0, 100.0),
            Stat.of("rpg:monster_damage") to StatDefinition(0.0, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY),
        ),
        read("stats:\n  rpg:critical_chance: {default: 5, min: 0, max: 100}\n  rpg:monster_damage: {}\n"),
    )

    @Test
    fun `a stat of the minecraft namespace fails`() = assertContains(failure("stats:\n  minecraft:luck_bonus: {}\n"), "minecraft namespace")

    @Test
    fun `a min above the max fails`() = assertContains(failure("stats:\n  rpg:speed: {min: 5, max: 1}\n"), "above its max")

    @Test
    fun `a default outside the bounds fails`() = assertContains(failure("stats:\n  rpg:speed: {default: 9, max: 1}\n"), "outside its min and max")

    @Test
    fun `a key that is no stat id fails naming it`() = assertContains(failure("stats:\n  Critical Chance: {}\n"), "Critical Chance")
}
