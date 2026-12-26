package dev.versatia.rpg.stats.icon

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterDeselectedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.stats.points.PointsDialog
import dev.versatia.task.PluginScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.inventory.PrepareItemCraftEvent
import org.bukkit.event.player.PlayerGameModeChangeEvent
import org.bukkit.event.player.PlayerLevelChangeEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.CraftingInventory

/** Pins the stats icon while a player plays a character, opens the distribution window on a click, and keeps the icon out of drops: the server drops whatever is left in the 2x2 grid of a leaving player. */
@ConditionalOnPlugin("VersatiaRpg-Characters", "VersatiaModule-Database")
@LocalBean
internal class StatsIconListener(
    private val icon: StatsIconSlot,
    private val dialog: PointsDialog,
    private val characters: Characters,
    private val scope: PluginScope,
) : Listener {
    @EventHandler
    fun onInventoryOpen(event: InventoryOpenEvent) {
        val player = event.player as? Player ?: return
        if (characters[player] != null) icon.ensure(event.view, player)
    }

    @EventHandler
    fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        icon.takeFromGrid(event.view)
        scope.launch {
            yield()
            if (player.isOnline && characters[player] != null) icon.ensure(player)
        }
    }

    /** Entering creative or spectator mode takes the icon away, leaving it pins it again; see [StatsIconSlot.ensure]. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onGameModeChange(event: PlayerGameModeChangeEvent) {
        val player = event.player
        scope.launch {
            yield()
            if (player.isOnline && characters[player] != null) icon.ensure(player)
        }
    }

    @EventHandler
    fun onSelected(event: CharacterSelectedEvent) = icon.ensure(event.player)

    @EventHandler
    fun onDeselected(event: CharacterDeselectedEvent) = icon.remove(event.player)

    /** Deleting the played character fires no deselect: take the icon off unless another character is played already. */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onDeleted(event: CharacterDeletedEvent) {
        VersatiaEngine.playerOrNull(event.character.account)?.let { player ->
            val current = characters[player]
            if (current == null || current.id == event.character.id) icon.remove(player)
        }
    }

    @EventHandler
    fun onLevel(event: PlayerLevelChangeEvent) = icon.refresh(event.player)

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        icon.remove(event.player)
    }

    /** Players kicked by a shutdown may leave after this plugin's listeners are already gone. */
    @AutoInvoke(Phase.PLUGIN_STOP)
    fun removeFromOnlinePlayers() {
        VersatiaEngine.onlinePlayers.forEach(icon::remove)
    }

    /** Safety net for every other way the server may try to drop the icon, e.g. closing with a full inventory. */
    @EventHandler
    fun onItemSpawn(event: ItemSpawnEvent) {
        if (icon.isIcon(event.entity.itemStack)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        if (icon.isIcon(event.currentItem)) {
            event.isCancelled = true
            val player = event.whoClicked as? Player ?: return
            if (event.click.isLeftClick || event.click.isRightClick) dialog.open(player)
            return
        }
        if (icon.isIcon(event.cursor)) {
            event.isCancelled = true
            return
        }
        if (event.rawSlot == BOTTOM_RIGHT_CRAFTING_SLOT && icon.isPinned(event.view)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onInventoryDrag(event: InventoryDragEvent) {
        if (icon.isIcon(event.oldCursor)) {
            event.isCancelled = true
            return
        }
        if (event.rawSlots.contains(BOTTOM_RIGHT_CRAFTING_SLOT) && icon.isPinned(event.view)) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onPrepareCraft(event: PrepareItemCraftEvent) {
        if (event.inventory.type == InventoryType.CRAFTING && icon.hasIconInMatrix(event.inventory)) {
            event.inventory.result = null
        }
    }

    private companion object {
        const val BOTTOM_RIGHT_CRAFTING_SLOT = 4
    }
}
