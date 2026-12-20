package dev.versatia.rpg.stats

import net.kyori.adventure.text.Component
import org.bukkit.entity.LivingEntity

/**
 * The stats of living entities, players and mobs, summed up from the parts sources give: a plugin sets its whole part
 * of an entity whenever it changes (an item put on, a buff over) and reads the sum. VersatiaRpg-Stats exposes it to the
 * plugins started after it. Server thread only. A part lasts while its entity is in the world, a player's until they
 * leave the server; docs/stats.md tells when sources set theirs again.
 */
interface Stats {
    /** Whether [stat] is a vanilla attribute or a stat of the server's stats.yml. */
    operator fun contains(stat: Stat): Boolean

    /** The most a value of [stat] can be, the `max` of stats.yml; infinity when it has none or the stat is not of the file. */
    fun maxOf(stat: Stat): Double = Double.POSITIVE_INFINITY

    /**
     * Replaces the part [source] gives [entity] with what [part] builds, a part giving nothing removing it. [source] is
     * lower-case letters, digits, `_` and `-`, such as `items`; every stat named must be one of these [Stats].
     */
    fun contribute(entity: LivingEntity, source: String, part: Contribution.() -> Unit)

    /** Removes the part [source] gives [entity]. */
    fun remove(entity: LivingEntity, source: String)

    /** The stats of [entity]. */
    operator fun get(entity: LivingEntity): Sheet

    /**
     * The name of [stat] as players read it: a vanilla attribute's from the game's language, a stat of stats.yml's from
     * messages/stats.yml. [stat] must be one of these [Stats].
     */
    fun nameOf(stat: Stat): Component
}
