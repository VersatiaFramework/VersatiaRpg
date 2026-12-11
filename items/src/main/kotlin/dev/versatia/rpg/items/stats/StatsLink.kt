package dev.versatia.rpg.items.stats

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.items.ItemStats
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.use.ItemUse
import dev.versatia.rpg.stats.Stat
import dev.versatia.rpg.stats.Stats
import dev.versatia.rpg.stats.event.StatsChangedEvent
import net.kyori.adventure.text.Component
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

/** What Items needs of VersatiaRpg-Stats: a bean with that plugin on the server, [NoStats] without it. */
internal interface StatsLink {
    /** Whether VersatiaRpg-Stats is on the server. */
    val onServer: Boolean

    /** Whether VersatiaRpg-Stats knows [stat]: a vanilla attribute or a stat of its stats.yml. */
    fun knows(stat: NamespacedKey): Boolean

    /** Whether [stat] is a stat of the stats.yml of VersatiaRpg-Stats. */
    fun isOwn(stat: NamespacedKey): Boolean

    fun nameOf(stat: NamespacedKey): Component

    /** The value of [stat] on [player] without what items give. */
    fun withoutItems(player: Player, stat: NamespacedKey): Double

    /** Makes [stats] the part of [player]'s stats that items give. */
    fun give(player: Player, stats: ItemStats)
}

/** Without VersatiaRpg-Stats on the server: no stat is known, and items give nothing. */
internal object NoStats : StatsLink {
    override val onServer = false

    override fun knows(stat: NamespacedKey) = false

    override fun isOwn(stat: NamespacedKey) = false

    override fun nameOf(stat: NamespacedKey) = Component.text(stat.asString())

    override fun withoutItems(player: Player, stat: NamespacedKey) = 0.0

    override fun give(player: Player, stats: ItemStats) = Unit
}

@ConditionalOnPlugin("VersatiaRpg-Stats")
@LocalBean
internal class StatsBridge(private val stats: Stats) : StatsLink {
    override val onServer = true

    override fun knows(stat: NamespacedKey) = Stat(stat) in stats

    override fun isOwn(stat: NamespacedKey) = Stat(stat).let { it.attribute == null && it in stats }

    override fun nameOf(stat: NamespacedKey) = stats.nameOf(Stat(stat))

    override fun withoutItems(player: Player, stat: NamespacedKey) = stats[player].without(SOURCE)[Stat(stat)]

    override fun give(player: Player, stats: ItemStats) = this.stats.contribute(player, SOURCE) {
        for ((key, amount) in stats.add) Stat(key).takeIf { it in this@StatsBridge.stats }?.let { add(it, amount) }
        for ((key, fraction) in stats.multipliers) Stat(key).takeIf { it in this@StatsBridge.stats }?.let { multiplyTotal(it, fraction) }
    }

    companion object {
        /** The source of the part items give. */
        const val SOURCE = "items"
    }
}

/** With VersatiaRpg-Stats, a change of a stat that items require checks again what the player wears and holds. */
@ConditionalOnPlugin("VersatiaRpg-Stats")
@LocalBean
internal class RequiredStatsWatch(private val use: ItemUse, private val settings: ItemSettings) : Listener {
    @EventHandler
    fun onChange(event: StatsChangedEvent) {
        val player = event.entity as? Player ?: return
        val changed = event.changes.keys.map { it.key }.toSet()
        if (settings.catalog.types.values.any { type -> type.requirements.stats.keys.any { it in changed } }) use.schedule(player, requirements = true)
    }
}
