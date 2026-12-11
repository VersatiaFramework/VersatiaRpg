package dev.versatia.rpg.items.event

import dev.versatia.VersatiaEngine
import dev.versatia.isPrimaryThread
import dev.versatia.rpg.items.ItemType
import org.bukkit.NamespacedKey
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import org.bukkit.inventory.ItemStack

/**
 * While [item], new items of [type], is made, before anyone gets it: a listener writes values of its own into the
 * item's data, such as a tier rolled for it. All events: docs/events.md.
 */
class ItemCreateEvent(val item: ItemStack, val type: ItemType) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Whenever the stats of [item], of [type], are read, for what it gives and for its lore: [stats] starts as the type's,
 * and a listener changes it from the item's data, such as a tier's multiplier or bonuses; [multipliers] starts as the type's
 * and holds what the item multiplies stats by, as fractions (-0.2 is -20%). [item] is a copy. While
 * VersatiaModule-ItemViews renders a lore for a player it fires off the server thread, as an asynchronous event: a
 * listener reads only the item and the event.
 */
class ItemStatsEvent(
    val item: ItemStack,
    val type: ItemType,
    val stats: MutableMap<NamespacedKey, Double>,
    val multipliers: MutableMap<NamespacedKey, Double> = LinkedHashMap(),
) : Event(!VersatiaEngine.isPrimaryThread()) {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
