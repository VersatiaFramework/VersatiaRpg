package dev.versatia.rpg.items.lore

import dev.versatia.di.LocalBean
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.rpg.items.use.ItemUse
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.server.PluginDisableEvent

/**
 * The items of an inventory get the look of their type as a player opens it, and the items of every player online as
 * parts, name hooks and kinds of requirement come and go.
 */
@LocalBean
internal class LoreRefresh(
    private val looks: ItemLooks,
    private val use: ItemUse,
    private val extensions: LoreExtensions,
    private val requirements: Requirements,
) : Listener {
    fun refreshOnline() = use.refreshOnline()

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onOpen(event: InventoryOpenEvent) {
        val inventory = event.inventory
        for (slot in 0 until inventory.size) looks.refreshed(inventory.getItem(slot))?.let { inventory.setItem(slot, it) }
    }

    @EventHandler
    fun onDisable(event: PluginDisableEvent) {
        val dropped = extensions.removeAllOf(event.plugin) or requirements.removeKindsOf(event.plugin)
        if (dropped && !Bukkit.isStopping()) refreshOnline()
    }
}
