package dev.versatia.rpg.stats.event

import dev.versatia.rpg.stats.Stat
import org.bukkit.entity.LivingEntity
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/** A stat's value before and after a change. */
data class StatChange(val old: Double, val new: Double)

/**
 * After a source's part, or a reload of stats.yml, changed stats of [entity]: [changes] holds each stat that changed.
 * All events: docs/events.md.
 */
class StatsChangedEvent(val entity: LivingEntity, changes: Map<Stat, StatChange>) : Event() {
    val changes = changes.toMap()

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
