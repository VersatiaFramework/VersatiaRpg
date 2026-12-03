package dev.versatia.rpg.items.lock

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.trade.event.TradeItemOfferEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

/** With VersatiaTrade on the server, items of a type with `tradeable: false` cannot be offered in a trade between players. */
@ConditionalOnPlugin("VersatiaTrade")
@LocalBean
internal class TradeLock(private val locks: ItemLocks, private val messages: Messages) : Listener {
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onOffer(event: TradeItemOfferEvent) {
        if (!locks.tradeable(event.item)) event.deny(messages["locked.trade"].get())
    }
}
