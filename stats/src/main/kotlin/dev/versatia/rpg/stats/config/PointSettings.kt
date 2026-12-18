package dev.versatia.rpg.stats.config

import dev.versatia.Phase
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.stats.Stat
import dev.versatia.rpg.stats.points.PointStat
import org.bukkit.NamespacedKey

/**
 * The `points` section of stats.yml: the pool a character starts with, what every further experience level adds, and
 * the stat of this file each of the five [PointStat]s adds its points to. The pool left to give out is never stored:
 * it is [starting] plus ([level] - 1) times [perLevel] minus the points already given (see PointPool).
 */
@LocalBean
internal class PointSettings {
    @Value("points.starting", file = FILE)
    var starting = 30

    @Value("points.per-level", file = FILE)
    var perLevel = 1

    @Value("points.dexterity", file = FILE)
    var dexterity = "marpg:dexterity"

    @Value("points.agility", file = FILE)
    var agility = "marpg:agility"

    @Value("points.constitution", file = FILE)
    var constitution = "marpg:constitution"

    @Value("points.strength", file = FILE)
    var strength = "marpg:strength"

    @Value("points.intelligence", file = FILE)
    var intelligence = "marpg:intelligence"

    /** Fails the start naming the key when a pool figure is negative or a stat id is not a stat id. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun validate() {
        require(starting >= 0) { "points.starting is $starting; it cannot be negative" }
        require(perLevel >= 0) { "points.per-level is $perLevel; it cannot be negative" }
        PointStat.entries.forEach { statOf(it) }
    }

    /** The stat [stat]'s points add to. */
    fun statOf(stat: PointStat): Stat {
        val id = when (stat) {
            PointStat.DEXTERITY -> dexterity
            PointStat.AGILITY -> agility
            PointStat.CONSTITUTION -> constitution
            PointStat.STRENGTH -> strength
            PointStat.INTELLIGENCE -> intelligence
        }
        val key = requireNotNull(NamespacedKey.fromString(id)) {
            "points.${stat.id} is $id, which is not a stat id; a stat id is namespace:name, such as marpg:dexterity"
        }
        require(key.namespace != NamespacedKey.MINECRAFT) {
            "points.${stat.id} names a stat of the minecraft namespace, which holds the vanilla attributes; give it a namespace of your own, such as marpg:"
        }
        return Stat(key)
    }

    companion object {
        const val FILE = "stats.yml"
    }
}
