package dev.versatia.rpg.stats.icon

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.stats.StatsPlugin
import dev.versatia.rpg.stats.config.PointSettings
import dev.versatia.rpg.stats.points.CharacterPointStore
import dev.versatia.rpg.stats.points.PointPool
import dev.versatia.text.arg
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.CraftingInventory
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/**
 * The stats icon pinned in the bottom-right slot of the 2x2 crafting grid (index [BOTTOM_RIGHT_MATRIX_INDEX]), under
 * where a journal may sit: an enchanted book while there are points left to give out, a plain book otherwise (the exact
 * pool is in its lore). It is not a real item: copies anywhere else are taken away, and it follows the player only while
 * they play a character.
 */
@ConditionalOnPlugin("VersatiaRpg-Characters", "VersatiaModule-Database")
@LocalBean
internal class StatsIconSlot(
    plugin: StatsPlugin,
    private val messages: Messages,
    private val characters: Characters,
    private val store: CharacterPointStore,
    private val settings: PointSettings,
) {
    private val marker = NamespacedKey(plugin, "stats-icon")

    fun ensure(player: Player) {
        ensure(player.openInventory, player)
    }

    /**
     * Pins the icon to the grid of the player's own inventory. In creative and spectator mode it is taken away instead:
     * those players cannot use it there, and it would only land among their items. It comes back once they leave the mode.
     */
    fun ensure(view: InventoryView, player: Player) {
        if (player.gameMode == GameMode.CREATIVE || player.gameMode == GameMode.SPECTATOR) return remove(player)
        if (view.type != InventoryType.CRAFTING) return
        removeLooseCopies(player)
        val crafting = view.topInventory as? CraftingInventory ?: return
        val matrix = crafting.matrix
        val current = matrix.getOrNull(BOTTOM_RIGHT_MATRIX_INDEX)
        if (isIcon(current)) {
            matrix[BOTTOM_RIGHT_MATRIX_INDEX] = createIcon(player)
            crafting.matrix = matrix
            crafting.result = null
            return
        }
        if (current != null && !current.type.isAir) return

        matrix[BOTTOM_RIGHT_MATRIX_INDEX] = createIcon(player)
        crafting.matrix = matrix
        crafting.result = null
    }

    /** Refreshes the icon's look and pool number in an open crafting view, such as after a level change; a player without a character gets no icon. */
    fun refresh(player: Player) {
        if (characters[player] == null) return
        ensure(player.openInventory, player)
    }

    fun isIcon(item: ItemStack?): Boolean {
        val meta = item?.itemMeta ?: return false
        return meta.persistentDataContainer.has(marker, PersistentDataType.BYTE)
    }

    fun isPinned(view: InventoryView): Boolean {
        if (view.type != InventoryType.CRAFTING) return false
        val crafting = view.topInventory as? CraftingInventory ?: return false
        return isIcon(crafting.matrix.getOrNull(BOTTOM_RIGHT_MATRIX_INDEX))
    }

    fun hasIconInMatrix(inventory: CraftingInventory): Boolean =
        inventory.matrix.any(::isIcon)

    /** Removes every icon copy from the player, e.g. just before they leave the server. */
    fun remove(player: Player) {
        val inventory = player.inventory
        clearSlots(inventory.storageContents) { inventory.storageContents = it }
        clearSlots(inventory.armorContents) { inventory.armorContents = it }
        clearSlots(inventory.extraContents) { inventory.extraContents = it }
        if (isIcon(player.itemOnCursor)) {
            player.setItemOnCursor(null)
        }
        takeFromGrid(player.openInventory)
    }

    /**
     * Takes the icon out of the grid of [view] when it is the player's own inventory. Called while the window closes,
     * it leaves the server nothing to move into the player's slots, which would swap the held item for a tick.
     */
    fun takeFromGrid(view: InventoryView) {
        // The own inventory of a player in creative mode is reported as CREATIVE, with the same grid
        if (view.type != InventoryType.CRAFTING && view.type != InventoryType.CREATIVE) return
        val crafting = view.topInventory as? CraftingInventory ?: return
        clearSlots(crafting.matrix) {
            crafting.matrix = it
            crafting.result = null
        }
    }

    /** The pool left for the character [player] plays; 0 while they play none or their points are not loaded. */
    private fun poolOf(player: Player): Int {
        val character = characters[player] ?: return 0
        val own = store[character.id] ?: return 0
        return PointPool.available(player.level, own.total, settings.starting, settings.perLevel)
    }

    private fun createIcon(player: Player): ItemStack {
        val pool = poolOf(player)
        val item = ItemStack(materialFor(pool))
        val meta = item.itemMeta
        meta.displayName(messages["points.icon-title"].get())
        meta.lore(
            listOf(
                messages["points.icon-pool"].get(arg("points", pool)),
                messages["points.icon-hint"].get(),
            ),
        )
        meta.persistentDataContainer.set(marker, PersistentDataType.BYTE, 1.toByte())
        item.itemMeta = meta
        return item
    }

    private fun removeLooseCopies(player: Player) {
        val inventory = player.inventory
        clearSlots(inventory.storageContents) { inventory.storageContents = it }
        clearSlots(inventory.armorContents) { inventory.armorContents = it }
        clearSlots(inventory.extraContents) { inventory.extraContents = it }
        if (isIcon(player.itemOnCursor)) {
            player.setItemOnCursor(null)
        }
    }

    /** Nulls out icon slots and writes the array back through [write] only when something was removed. */
    private fun clearSlots(slots: Array<ItemStack?>, write: (Array<ItemStack?>) -> Unit) {
        var changed = false
        slots.indices.forEach { index ->
            if (isIcon(slots[index])) {
                slots[index] = null
                changed = true
            }
        }
        if (changed) write(slots)
    }

    internal companion object {
        private const val BOTTOM_RIGHT_MATRIX_INDEX = 3

        /** An enchanted book while [pool] has points to give out, a plain book when it is empty or negative. */
        fun materialFor(pool: Int): Material = if (pool > 0) Material.ENCHANTED_BOOK else Material.BOOK
    }
}
