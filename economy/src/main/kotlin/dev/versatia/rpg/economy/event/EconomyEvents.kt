package dev.versatia.rpg.economy.event

import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/** After the money of [player] changed from [before] to [after], through any call of `Economy` or `/economy`. All events: docs/events.md. */
class BalanceChangedEvent(val player: Player, val before: Long, val after: Long) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
