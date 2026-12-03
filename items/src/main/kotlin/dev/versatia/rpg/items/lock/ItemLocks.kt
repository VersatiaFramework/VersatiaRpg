package dev.versatia.rpg.items.lock

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.items.ItemTypes
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockDispenseEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.MerchantInventory

/**
 * Keeps the items of a type with `droppable: false` from being dropped or dispensed, and in the inventory of a player who
 * dies; and those with `tradeable: false` out of the trades of villagers and wandering traders. Containers are not
 * restricted.
 */
@LocalBean
internal class ItemLocks(private val types: ItemTypes, private val messages: Messages) : Listener {
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDrop(event: PlayerDropItemEvent) {
        if (droppable(event.itemDrop.itemStack)) return
        event.isCancelled = true
        messages["locked.drop"].send(event.player)
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDispense(event: BlockDispenseEvent) {
        if (!droppable(event.item)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGH)
    fun onDeath(event: PlayerDeathEvent) {
        if (event.keepInventory) return
        val kept = event.drops.filterNot(::droppable)
        event.drops.removeAll(kept)
        event.itemsToKeep += kept
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onClick(event: InventoryClickEvent) {
        val merchant = event.view.topInventory as? MerchantInventory ?: return
        val player = event.whoClicked as? Player ?: return
        val intoTrade = event.clickedInventory == merchant
        val moved = when {
            // Choosing a trade may fill its slots by itself: taking the result is what trades
            event.slotType == InventoryType.SlotType.RESULT -> listOfNotNull(merchant.getItem(0), merchant.getItem(1))
            intoTrade && event.action == InventoryAction.HOTBAR_SWAP -> listOfNotNull(player.inventory.getItem(event.hotbarButton))
            intoTrade -> listOfNotNull(event.cursor)
            event.action == InventoryAction.MOVE_TO_OTHER_INVENTORY -> listOfNotNull(event.currentItem)
            else -> emptyList()
        }
        if (moved.all(::tradeable)) return
        event.isCancelled = true
        messages["locked.trade"].send(player)
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDrag(event: InventoryDragEvent) {
        val merchant = event.view.topInventory as? MerchantInventory ?: return
        if (tradeable(event.oldCursor) || event.rawSlots.none { it < merchant.size }) return
        event.isCancelled = true
        (event.whoClicked as? Player)?.let { messages["locked.trade"].send(it) }
    }

    private fun droppable(item: ItemStack) = types.typeOf(item)?.droppable ?: true

    fun tradeable(item: ItemStack) = types.typeOf(item)?.tradeable ?: true
}
