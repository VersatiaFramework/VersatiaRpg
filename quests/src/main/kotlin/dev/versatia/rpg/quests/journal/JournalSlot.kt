package dev.versatia.rpg.quests.journal

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.rpg.quests.QuestSettings
import dev.versatia.rpg.quests.QuestsPlugin
import dev.versatia.task.PluginScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.inventory.PrepareItemCraftEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.CraftingInventory
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.BookMeta
import org.bukkit.persistence.PersistentDataType

/**
 * With `journal.crafting-slot`, the journal lies as a book in the top right corner of the inventory's crafting grid: a
 * click opens it, and it never leaves the corner, crafts or drops. It is taken out before the player leaves, when the
 * option is switched off and when the plugin stops, so it is never saved with the player.
 */
@LocalBean
internal class JournalSlot(
    plugin: QuestsPlugin,
    private val settings: QuestSettings,
    private val journal: QuestJournal,
    private val messages: Messages,
    private val scope: PluginScope,
) : Listener {
    private val marker = NamespacedKey(plugin, "journal")
    private val on get() = settings.journalCraftingSlot

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun apply() = VersatiaEngine.onlinePlayers.forEach { if (on) place(it.openInventory) else remove(it) }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun stop() = VersatiaEngine.onlinePlayers.forEach(::remove)

    @EventHandler
    fun onOpen(event: InventoryOpenEvent) {
        if (on) place(event.view)
    }

    // Out of the closing grid, or the server moves it into the player's slots and the held item flickers; the grid
    // of the player's own inventory is there again once the window closed
    @EventHandler
    fun onClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        takeFromGrid(event.view)
        if (on) scope.launch {
            yield()
            if (player.isOnline) place(player.openInventory)
        }
    }

    // The server drops what is left in the grid of a player leaving
    @EventHandler
    fun onQuit(event: PlayerQuitEvent) = remove(event.player)

    @EventHandler
    fun onSpawn(event: ItemSpawnEvent) {
        if (isJournal(event.entity.itemStack)) event.isCancelled = true
    }

    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        when {
            isJournal(event.currentItem) -> {
                event.isCancelled = true
                (event.whoClicked as? Player)?.let { player -> scope.launch { journal.open(player) } }
            }
            isJournal(event.cursor) || event.rawSlot == CORNER_SLOT && isPlaced(event.view) -> event.isCancelled = true
        }
    }

    @EventHandler
    fun onDrag(event: InventoryDragEvent) {
        if (isJournal(event.oldCursor) || CORNER_SLOT in event.rawSlots && isPlaced(event.view)) event.isCancelled = true
    }

    @EventHandler
    fun onCraft(event: PrepareItemCraftEvent) {
        if (event.inventory.matrix.any(::isJournal)) event.inventory.result = null
    }

    private fun place(view: InventoryView) {
        val grid = gridOf(view) ?: return
        val matrix = grid.matrix
        val corner = matrix[CORNER]
        if (corner != null && !corner.type.isAir) return
        matrix[CORNER] = icon()
        grid.matrix = matrix
        grid.result = null
    }

    private fun remove(player: Player) {
        val inventory = player.inventory
        inventory.storageContents.let { slots -> if (clear(slots)) inventory.storageContents = slots }
        if (isJournal(player.itemOnCursor)) player.setItemOnCursor(null)
        takeFromGrid(player.openInventory)
    }

    private fun takeFromGrid(view: InventoryView) {
        val grid = gridOf(view) ?: return
        val matrix = grid.matrix
        if (clear(matrix)) {
            grid.matrix = matrix
            grid.result = null
        }
    }

    private fun clear(slots: Array<ItemStack?>) = slots.indices.filter { isJournal(slots[it]) }.onEach { slots[it] = null }.isNotEmpty()

    private fun gridOf(view: InventoryView) = (view.topInventory as? CraftingInventory)?.takeIf { view.type == InventoryType.CRAFTING }

    private fun isPlaced(view: InventoryView) = gridOf(view)?.matrix?.getOrNull(CORNER).let(::isJournal)

    private fun isJournal(item: ItemStack?) = item?.persistentDataContainer?.has(marker, PersistentDataType.BYTE) == true

    private fun icon() = ItemStack(Material.WRITTEN_BOOK).apply {
        editMeta(BookMeta::class.java) { meta ->
            val title = messages["journal.title"].get()
            meta.title(title)
            meta.pages(listOf(title))
            meta.persistentDataContainer.set(marker, PersistentDataType.BYTE, 1)
        }
    }

    private companion object {
        /** The top right corner of the 2×2 grid: its index in the matrix, and its slot in the window. */
        const val CORNER = 1
        const val CORNER_SLOT = 2
    }
}
