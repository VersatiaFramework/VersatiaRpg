package dev.versatia.rpg.skills.bar

import dev.versatia.di.LocalBean
import io.papermc.paper.event.player.PlayerPickItemEvent
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerArmorStandManipulateEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.ItemStack

/**
 * Icons stay in their slots: they cannot be clicked, dragged, dropped, swapped to the other hand or into another
 * inventory, nor used, so that nothing but the end of skill mode takes them, and the items they keep, out of the bar.
 */
@LocalBean
internal class IconGuard(private val icons: SkillIcons) : Listener {
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onClick(event: InventoryClickEvent) {
        val swapped = if (event.click == ClickType.NUMBER_KEY) event.whoClicked.inventory.getItem(event.hotbarButton) else null
        if (isIcon(event.currentItem) || isIcon(event.cursor) || isIcon(swapped)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onDrag(event: InventoryDragEvent) {
        if (isIcon(event.oldCursor) || event.newItems.values.any(::isIcon)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onDrop(event: PlayerDropItemEvent) {
        if (isIcon(event.itemDrop.itemStack)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onSwapHands(event: PlayerSwapHandItemsEvent) {
        if (isIcon(event.mainHandItem) || isIcon(event.offHandItem)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onPick(event: PlayerPickItemEvent) {
        val inventory = event.player.inventory
        val source = event.sourceSlot.takeIf { it in 0 until inventory.size }?.let(inventory::getItem)
        if (isIcon(source) || isIcon(inventory.getItem(event.targetSlot))) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onInteract(event: PlayerInteractEvent) {
        if (!isIcon(event.item)) return
        event.setUseItemInHand(Event.Result.DENY)
        event.setUseInteractedBlock(Event.Result.DENY)
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onInteractEntity(event: PlayerInteractEntityEvent) {
        if (isIcon(event.player.inventory.getItem(event.hand))) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onArmorStand(event: PlayerArmorStandManipulateEvent) {
        if (isIcon(event.playerItem)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onConsume(event: PlayerItemConsumeEvent) {
        if (isIcon(event.item)) event.isCancelled = true
    }

    private fun isIcon(item: ItemStack?) = icons.skillOf(item) != null
}
