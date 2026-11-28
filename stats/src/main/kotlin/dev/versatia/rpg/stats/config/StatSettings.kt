package dev.versatia.rpg.stats.config

import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.rpg.stats.Stat
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.getDoubleOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection

/** A stat of stats.yml: its value while no source gives it anything, and the least and the most it can be. */
internal data class StatDefinition(val default: Double, val min: Double, val max: Double)

/** stats.yml of the data folder, read at start and at every reload: the stats of the server besides vanilla's attributes. See docs/stats.md. */
@LocalBean
internal class StatSettings {
    @Value("stats", file = FILE, mapper = StatDefinitions::class)
    var definitions = emptyMap<Stat, StatDefinition>()

    companion object {
        const val FILE = "stats.yml"
    }
}

/** `stats`: per stat id, `namespace:name`, its `default` (0 when left out) and optional `min` and `max`. */
internal object StatDefinitions : SectionMapper<Map<Stat, StatDefinition>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associate { id ->
        val path = section.pathOf(id)
        val key = NamespacedKey.fromString(id)
            ?: throw ConfigurationValueException("Value at \"$path\" is under $id, which is not a stat id; a stat id is namespace:name, such as rpg:critical_chance")
        if (key.namespace == NamespacedKey.MINECRAFT) {
            throw ConfigurationValueException("Value at \"$path\" names a stat of the minecraft namespace, which holds the vanilla attributes; give it a namespace of your own, such as rpg:")
        }
        val stat = section.getConfigurationSectionOrThrow(id)
        val min = if (stat.contains("min")) stat.getDoubleOrThrow("min") else Double.NEGATIVE_INFINITY
        val max = if (stat.contains("max")) stat.getDoubleOrThrow("max") else Double.POSITIVE_INFINITY
        val default = if (stat.contains("default")) stat.getDoubleOrThrow("default") else 0.0
        if (min > max) throw ConfigurationValueException("Value at \"$path\" has a min of $min above its max of $max")
        if (default !in min..max) throw ConfigurationValueException("Value at \"$path\" has a default of $default outside its min and max ($min to $max)")
        Stat(key) to StatDefinition(default, min, max)
    }
}
