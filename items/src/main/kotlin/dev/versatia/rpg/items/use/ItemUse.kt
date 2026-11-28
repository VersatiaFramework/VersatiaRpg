package dev.versatia.rpg.items.use

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.items.ItemTypes
import dev.versatia.rpg.items.ItemsPlugin
import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.lore.ItemLooks
import dev.versatia.rpg.items.stats.NoStats
import dev.versatia.rpg.items.stats.StatsLink
import dev.versatia.rpg.items.views.NoViews
import dev.versatia.rpg.items.views.ViewsLink
import dev.versatia.util.scheduler.runTask
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent
import java.util.UUID
import org.bukkit.GameMode
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockDispenseArmorEvent
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerGameModeChangeEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerLevelChangeEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.PlayerInventory

/**
 * What players wear and hold. In survival and adventure an item whose requirements a player does not meet goes neither
 * on them nor into their hands: they cannot put it on, the hotbar passes over its slot, and one that stopped being
 * theirs to use (a level lost) goes from their armor or off hand into their inventory where there is room. What the
 * rest gives in its slot is the part `items` of VersatiaRpg-Stats. A tick after anything a player wears or holds may
 * have changed, they are checked again, and the items of their inventory that changed get the look of their type; with
 * VersatiaModule-ItemViews, what they meet is worked out again too when it may have changed.
 */
@LocalBean
internal class ItemUse(
    private val plugin: ItemsPlugin,
    private val types: ItemTypes,
    private val looks: ItemLooks,
    private val stats: StatsLink = NoStats,
    private val views: ViewsLink = NoViews,
) : Listener {
    /** The players to check a tick from now, with what to do first. */
    private val pending = LinkedHashMap<UUID, Due>()

    /** What items last gave each player online, so that an unchanged part is not set again. */
    private val lastGiven = HashMap<UUID, Map<NamespacedKey, Double>>()

    /**
     * Checks [player] a tick from now, giving the items in [slots] of their inventory the look of their type first, and
     * working out again what they meet when [requirements] may have changed.
     */
    fun schedule(player: Player, slots: Collection<Int> = emptyList(), requirements: Boolean = false) {
        if (pending.isEmpty()) plugin.runTask(::flush)
        val due = pending.getOrPut(player.uniqueId, ::Due)
        due.slots += slots
        due.requirements = due.requirements || requirements
    }

    /** Gives everything [player] carries the look of its type, then checks them, a tick from now. */
    fun scheduleAll(player: Player, requirements: Boolean = false) = schedule(player, (0 until player.inventory.size).toList(), requirements)

    /** Works out again what [player] meets and checks them at once, after a change of what another plugin's kind of requirement reads. */
    fun recheck(player: Player) {
        views.update(player)
        check(player)
    }

    /** Moves off [player] what they must not wear or hold, then sets what the rest gives. */
    fun check(player: Player) {
        if (enforced(player)) {
            takeOffUnusable(player)
            passUnusableHeld(player)
        }
        if (!stats.onServer) return
        val given = given(player)
        if (lastGiven.put(player.uniqueId, given) != given) stats.give(player, given)
    }

    /** Everything players online carry gets its look again and is rendered again, and what they meet is worked out again. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun refreshOnline() = VersatiaEngine.onlinePlayers.forEach {
        scheduleAll(it, requirements = true)
        views.refresh(it)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onSlotChange(event: PlayerInventorySlotChangeEvent) = schedule(event.player, listOf(event.slot))

    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) = scheduleAll(event.player, requirements = true)

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        lastGiven.remove(event.player.uniqueId)
        views.forget(event.player)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onLevel(event: PlayerLevelChangeEvent) = schedule(event.player, requirements = true)

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onGameMode(event: PlayerGameModeChangeEvent) = schedule(event.player)

    /** The hotbar passes over a slot whose item the player must not hold, in the direction they scrolled. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onHeld(event: PlayerItemHeldEvent) {
        val player = event.player
        schedule(player)
        if (!enforced(player) || types.canUse(player, player.inventory.getItem(event.newSlot))) return
        event.isCancelled = true
        val step = if (Math.floorMod(event.newSlot - event.previousSlot, HOTBAR) <= HOTBAR / 2) 1 else -1
        usableSlotFrom(player, event.newSlot, step)?.takeIf { it != event.previousSlot }?.let { player.inventory.heldItemSlot = it }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onSwap(event: PlayerSwapHandItemsEvent) {
        val player = event.player
        if (enforced(player) && !(types.canUse(player, event.offHandItem) && types.canUse(player, event.mainHandItem))) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        if (enforced(player) && putOn(event, player).any { !types.canUse(player, it) }) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (!enforced(player) || event.view.topInventory.type != InventoryType.CRAFTING) return
        if (event.rawSlots.any { it in WORN_VIEW_SLOTS } && !types.canUse(player, event.oldCursor)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDispense(event: BlockDispenseArmorEvent) {
        val player = event.targetEntity as? Player ?: return
        if (enforced(player) && !types.canUse(player, event.item)) event.isCancelled = true
    }

    /** An item the player must not hold is not used either, nor put on from the hand. */
    @EventHandler(priority = EventPriority.HIGH)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.action.isRightClick && enforced(event.player) && !types.canUse(event.player, event.item)) event.setUseItemInHand(Event.Result.DENY)
    }

    private fun flush() {
        val due = pending.toMap()
        pending.clear()
        for ((id, what) in due) {
            val player = VersatiaEngine.playerOrNull(id) ?: continue
            val inventory = player.inventory
            for (slot in what.slots) looks.refreshed(inventory.getItem(slot))?.let { inventory.setItem(slot, it) }
            if (what.requirements) views.update(player)
            check(player)
        }
    }

    private fun takeOffUnusable(player: Player) {
        val inventory = player.inventory
        for (slot in WORN) {
            val item = inventory.getItem(slot)
            if (types.canUse(player, item)) continue
            val free = FREE_FIRST.firstOrNull { inventory.getItem(it).isNothing() } ?: continue
            inventory.setItem(free, item)
            inventory.setItem(slot, null)
        }
    }

    private fun passUnusableHeld(player: Player) {
        val inventory = player.inventory
        if (types.canUse(player, inventory.itemInMainHand)) return
        usableSlotFrom(player, inventory.heldItemSlot, 1)?.let { inventory.heldItemSlot = it }
    }

    /** The first slot of the hotbar after [from], going [step], whose item [player] may hold; null when there is none. */
    private fun usableSlotFrom(player: Player, from: Int, step: Int) =
        (1 until HOTBAR).map { Math.floorMod(from + it * step, HOTBAR) }.firstOrNull { types.canUse(player, player.inventory.getItem(it)) }

    /** What the items [player] wears and holds give, each in its type's slot and only while they meet its requirements. */
    private fun given(player: Player): Map<NamespacedKey, Double> {
        val sum = LinkedHashMap<NamespacedKey, Double>()
        for (slot in CatalogMapper.SLOTS) {
            val item = player.inventory.getItem(slot)
            val type = types.typeOf(item)?.takeIf { it.slot == slot } ?: continue
            if (!types.canUse(player, item)) continue
            for ((stat, amount) in types.statsOf(item, type)) sum[stat] = (sum[stat] ?: 0.0) + amount
        }
        return sum
    }

    /** The items [event] puts on [player]: into a slot of their armor or into their off hand. */
    private fun putOn(event: InventoryClickEvent, player: Player): List<ItemStack?> {
        val inventory = player.inventory
        val worn = event.clickedInventory == inventory && (event.slotType == InventoryType.SlotType.ARMOR || event.slot == OFF_HAND_SLOT)
        return when {
            event.click == ClickType.SWAP_OFFHAND -> listOfNotNull(event.currentItem, inventory.itemInOffHand.takeIf { worn })
            !worn -> listOfNotNull(event.currentItem?.takeIf { event.action == InventoryAction.MOVE_TO_OTHER_INVENTORY && wouldWear(it, event, inventory) })
            else -> when (event.action) {
                InventoryAction.PLACE_ALL, InventoryAction.PLACE_SOME, InventoryAction.PLACE_ONE, InventoryAction.SWAP_WITH_CURSOR -> listOf(event.cursor)
                InventoryAction.HOTBAR_SWAP -> listOf(inventory.getItem(event.hotbarButton.takeIf { it >= 0 } ?: OFF_HAND_SLOT))
                else -> emptyList()
            }
        }
    }

    /** Whether a shift-click on [item] in the player's own inventory puts it on them: into its armor slot, while that is empty. */
    private fun wouldWear(item: ItemStack, event: InventoryClickEvent, inventory: PlayerInventory): Boolean {
        if (event.view.topInventory.type != InventoryType.CRAFTING) return false
        val slot = item.getData(DataComponentTypes.EQUIPPABLE)?.slot()?.takeIf { it in ARMOR } ?: return false
        return inventory.getItem(slot).isEmpty
    }

    /** What to do for a player a tick from now: give the items in [slots] their look, and work out what they meet when [requirements] may have changed. */
    private class Due {
        val slots = HashSet<Int>()
        var requirements = false
    }

    private companion object {
        const val HOTBAR = 9
        const val OFF_HAND_SLOT = 40

        /** The armor and off hand slots in the view of a player's own inventory. */
        val WORN_VIEW_SLOTS = setOf(5, 6, 7, 8, 45)

        val ARMOR = setOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
        val WORN = ARMOR + EquipmentSlot.OFF_HAND

        /** Where an item taken off goes: the storage first, then the hotbar. */
        val FREE_FIRST = (9..35) + (0 until HOTBAR)

        /** Whether the rules of what a player may wear and hold apply to [player]: not in creative nor in spectator. */
        fun enforced(player: Player) = player.gameMode == GameMode.SURVIVAL || player.gameMode == GameMode.ADVENTURE

        fun ItemStack?.isNothing() = this == null || isEmpty
    }
}
