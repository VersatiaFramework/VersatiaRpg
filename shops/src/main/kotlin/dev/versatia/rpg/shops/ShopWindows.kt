package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.text.arg
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ItemLore
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.inventory.ItemStack
import xyz.xenondevs.invui.gui.Gui
import xyz.xenondevs.invui.item.Item
import xyz.xenondevs.invui.item.ItemProvider
import xyz.xenondevs.invui.item.ItemWrapper
import xyz.xenondevs.invui.window.Window

/**
 * The shop window: a chest whose upper part shows what the shop trades, each with its price to buy, and whose lower
 * part shows a copy of the player's inventory, with the price the shop pays for each stack it buys. A left click moves items:
 * on a ware buys one, on one's own stack sells (one unit, all of it with Shift), when the wallet and the room allow;
 * anything else only redraws. Everything shown is a copy with the price written into its lore, so the real items
 * never change and closing the window restores every lore. Nothing is said in the chat. Server thread only.
 */
@LocalBean
internal class ShopWindows(
    private val service: ShopService,
    private val economy: CharacterEconomy,
    private val messages: Messages,
    private val logger: Logger,
) {
    fun open(shop: Shop, viewer: Player) {
        if (!viewer.isOnline || !viewer.hasPermission(ShopService.USE_PERMISSION)) return
        safely(viewer) {
            val view = View(shop, viewer)
            val upper = Gui.empty(9, WARE_ROWS)
            shop.entries.forEachIndexed { index, _ -> upper.setItem(wareSlot(index), item({ wareStack(view, index) }) { click -> buyWare(view, index, click) }) }
            val lower = Gui.empty(9, 4)
            for (index in 0 until LOWER_SLOTS) lower.setItem(index, item({ inventoryStack(view, index) }) { click -> sellOwn(view, index, click) })
            val window = Window.builder()
                .setUpperGui(upper)
                .setLowerGui(lower)
                .setTitleSupplier { title(view) }
                .setViewer(viewer)
                .build()
            view.windows += ShopWindow(window, listOf(upper, lower), view)
            window.open()
        }
    }

    /** The shop's name at the left of the title and the purse at its right, the gap between them worked out from both. */
    private fun title(view: View): Component {
        val name = view.shop.title
        val purse = purse(view.viewer)
        return messages["shop.title"].get(arg("shop", name), arg("gap", ShopTitle.gap(name, purse)), arg("purse", purse))
    }

    /** The purse as the title shows it, as plain text: the poteflons of the character, or nothing without one. */
    private fun purse(viewer: Player): String {
        val balance = economy.balance(viewer) ?: return ""
        return PlainTextComponentSerializer.plainText().serialize(messages["shop.purse"].get(arg("amount", balance)))
    }

    /** An item drawn by [draw] whenever its window redraws, null drawing an empty slot; [click] gets the click's type. */
    private fun item(draw: () -> ItemStack?, click: (ClickType) -> Unit = {}) = Item.builder()
        .setItemProvider { _: Player -> draw()?.let(::ItemWrapper) ?: ItemProvider.EMPTY }
        .addClickHandler { _, event -> click(event.clickType()) }
        .build()

    /** A ware shows only its price to buy; a ware the shop only buys shows its price to sell. */
    private fun wareStack(view: View, index: Int): ItemStack? {
        val entry = view.shop.entries.getOrNull(index) ?: return null
        val line = when {
            entry.forSale -> messages["shop.lore-buy"].get(arg("price", economy.format(entry.buy!!)))
            entry.bought -> messages["shop.lore-sell"].get(arg("price", economy.format(entry.sell!!)))
            else -> return service.stackOf(entry)
        }
        return withLore(service.stackOf(entry), listOf(line))
    }

    /** A stack of the player's own inventory shows only its price to sell, when the shop buys it. */
    private fun inventoryStack(view: View, index: Int): ItemStack? {
        val stack = view.inventory[storageSlot(index)]?.clone() ?: return null
        val entry = service.sellEntryOf(view.shop, stack) ?: return stack
        return withLore(stack, listOf(messages["shop.lore-sell"].get(arg("price", economy.format(entry.sell!!)))))
    }

    private fun buyWare(view: View, index: Int, click: ClickType) {
        val entry = view.shop.entries.getOrNull(index) ?: return
        if (!click.isLeftClick) return
        service.buy(view.viewer, view.shop, entry, 1)
        view.redraw()
    }

    private fun sellOwn(view: View, index: Int, click: ClickType) {
        val stack = view.inventory[storageSlot(index)] ?: return
        val entry = service.sellEntryOf(view.shop, stack) ?: return
        when {
            click.isShiftClick && click.isLeftClick -> service.sell(view.viewer, view.shop, entry, service.unitsHeld(view.viewer, entry))
            click.isLeftClick -> service.sell(view.viewer, view.shop, entry, 1)
            else -> return
        }
        view.redraw()
    }

    /** A copy of [stack] with [extra] lore lines appended after its own; the real item never changes. */
    private fun withLore(stack: ItemStack, extra: List<Component>) = stack.clone().apply {
        if (extra.isNotEmpty()) setData(
            DataComponentTypes.LORE,
            ItemLore.lore(getData(DataComponentTypes.LORE)?.lines().orEmpty() + extra.map(::upright)),
        )
    }

    private fun upright(line: Component) = line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

    private fun safely(player: Player, block: () -> Unit) {
        try {
            block()
        } catch (exception: Exception) {
            logger.log(Level.SEVERE, "Could not show the shop window to player ${player.uniqueId}.", exception)
        }
    }

    /** What one window shows, worked out fresh at every redraw from the wallet and the inventory of now. */
    internal inner class View(val shop: Shop, val viewer: Player) {
        val windows = mutableListOf<ShopWindow>()
        lateinit var inventory: Array<ItemStack?>

        init {
            update()
        }

        fun update() {
            inventory = viewer.inventory.storageContents.map { it?.clone() }.toTypedArray()
        }

        fun redraw() {
            if (!viewer.isOnline) return
            update()
            windows.forEach(ShopWindow::redraw)
        }
    }

    companion object {
        private const val LOWER_SLOTS = 36

        /** The rows of wares in the upper part: the shop's entries fill them column by column. */
        private const val WARE_ROWS = 4

        /**
         * The slot of the upper part an entry shows: down the first column, then the next one, so the entry at index 0
         * is top left and the one after it is under it.
         */
        internal fun wareSlot(index: Int) = (index % WARE_ROWS) * 9 + index / WARE_ROWS

        /** The storage slot a slot of the lower part shows: its three upper rows the inventory, its last row the hotbar. */
        private fun storageSlot(index: Int) = if (index < 27) index + 9 else index - 27
    }
}

/** One player's shop window: redraws its GUIs, worked out fresh from the view. */
internal class ShopWindow(private val window: Window, private val guis: List<Gui>, private val view: ShopWindows.View) {
    fun redraw() {
        view.update()
        window.updateTitle()
        guis.forEach(Gui::notifyWindows)
    }

    fun close() = window.close()
}
