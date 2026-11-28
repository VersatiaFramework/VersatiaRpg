package dev.versatia.rpg.stats

import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.attribute.Attribute

/**
 * A stat of a living entity, by its [key]: a vanilla attribute (`minecraft:max_health`), whose effect vanilla gives, or
 * a stat of the server's stats.yml (`rpg:critical_chance`), whose meaning the plugin reading it gives.
 */
data class Stat(val key: NamespacedKey) {
    /** The vanilla attribute this stat is, null for a stat of stats.yml. */
    val attribute: Attribute? get() = Registry.ATTRIBUTE.get(key)

    override fun toString() = key.asString()

    companion object {
        /** The stat of [id], `namespace:name`. */
        fun of(id: String) = Stat(requireNotNull(NamespacedKey.fromString(id)) { "\"$id\" is not a stat id; a stat id is namespace:name, such as rpg:critical_chance" })

        /** The stat of a vanilla [attribute]. */
        fun of(attribute: Attribute) = Stat(attribute.key)
    }
}

/**
 * The part one source gives one entity, built in [Stats.contribute] with the operations of vanilla's attribute
 * modifiers; the calls for one stat add up.
 */
interface Contribution {
    /** Adds [amount] to [stat]. */
    fun add(stat: Stat, amount: Double)

    /** Multiplies [stat], before the totals, by 1 plus the sum of every such [fraction]: 0.1 is +10%. */
    fun multiply(stat: Stat, fraction: Double)

    /** Multiplies the whole of [stat] by 1 + [fraction], after every other operation. */
    fun multiplyTotal(stat: Stat, fraction: Double)
}

/** The stats of one entity, read when asked. */
interface Sheet {
    /**
     * The value of [stat]: a vanilla attribute's as the entity has it, its other modifiers included (0 for one it
     * lacks), else the default of stats.yml with every source's part, kept within its min and max.
     */
    operator fun get(stat: Stat): Double

    /**
     * These stats without the part of [source]: what the entity would have if the source gave nothing, such as the
     * stats an item requires, read without what items give.
     */
    fun without(source: String): Sheet
}
