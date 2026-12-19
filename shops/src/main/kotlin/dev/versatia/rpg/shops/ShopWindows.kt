package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.rpg.shops.config.ShopEntry
import dev.versatia.text.arg
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ItemLore
import io.papermc.paper.datacomponent.item.TooltipDisplay
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.inventory.ItemStack
import xyz.xenondevs.invui.gui.Gui
import xyz.xenondevs.invui.item.Item
import xyz.xenondevs.invui.item.ItemProvider
import xyz.xenondevs.invui.item.ItemWrapper
import xyz.xenondevs.invui.window.Window

/**
 * The shop window: a chest whose upper part shows what the shop trades, each with its prices, and whose lower part
 * shows a copy of the player's inventory, sellable stacks with what the shop pays. A click moves items: on a ware
 * buys (one, ten with Shift), on one's own stack sells (one unit, all of it with Shift), when the wallet and the
 * room allow; anything else only redraws. Everything shown is a copy with the prices written into its lore, so the
 * real items never change and closing the window restores every lore. Server thread only.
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
            val upper = Gui.empty(9, 4)
            shop.entries.forEachIndexed { index, _ -> upper.setItem(index, item({ wareStack(view, index) }) { click -> buyWare(view, index, click) }) }
            DIVIDER_SLOTS.forEach { upper.setItem(it, Item.simple(divider())) }
            upper.setItem(BALANCE_SLOT, item({ balanceStack(view) }))
            val lower = Gui.empty(9, 4)
            for (index in 0 until LOWER_SLOTS) lower.setItem(index, item({ inventoryStack(view, index) }) { click -> sellOwn(view, index, click) })
            val window = Window.builder()
                .setUpperGui(upper)
                .setLowerGui(lower)
                .setTitle(messages["shop.title"].get(arg("shop", shop.title)))
                .setViewer(viewer)
                .build()
            view.windows += ShopWindow(window, listOf(upper, lower), view)
            window.open()
        }
    }

    /** An item drawn by [draw] whenever its window redraws, null drawing an empty slot; [click] gets the click's type. */
    private fun item(draw: () -> ItemStack?, click: (ClickType) -> Unit = {}) = Item.builder()
        .setItemProvider { _: Player -> draw()?.let(::ItemWrapper) ?: ItemProvider.EMPTY }
        .addClickHandler { _, event -> click(event.clickType()) }
        .build()

    private fun wareStack(view: View, index: Int): ItemStack? {
        val entry = view.shop.entries.getOrNull(index) ?: return null
        val lines = buildList {
            if (entry.forSale) {
                add(messages["shop.lore-buy"].get(arg("price", economy.format(entry.buy!!))))
                add(messages["shop.lore-buy-hint"].get())
            }
            if (entry.bought) {
                add(messages["shop.lore-sell"].get(arg("price", economy.format(entry.sell!!))))
            }
        }
        return withLore(entry.stack(), lines)
    }

    private fun balanceStack(view: View): ItemStack {
        val money = economy.balance(view.viewer)?.let(economy::format) ?: "—"
        return withLore(
            named(Material.GOLD_INGOT, messages["shop.balance"].get(arg("money", money))),
            messages["shop.balance-lore"].lines(),
        )
    }

    private fun inventoryStack(view: View, index: Int): ItemStack? {
        val stack = view.inventory[storageSlot(index)]?.clone() ?: return null
        val entry = view.sellable[stack.type.name.lowercase()]
        if (entry == null) return stack
        return withLore(
            stack,
            listOf(
                messages["shop.lore-sell"].get(arg("price", economy.format(entry.sell!!))),
                messages["shop.lore-sell-hint"].get(),
            ),
        )
    }

    private fun divider() = ItemStack.of(Material.PAPER).apply {
        setData(DataComponentTypes.ITEM_NAME, Component.empty())
        setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hideTooltip(true).build())
    }

    private fun buyWare(view: View, index: Int, click: ClickType) {
        val entry = view.shop.entries.getOrNull(index) ?: return
        when {
            click.isShiftClick && click.isLeftClick -> service.buy(view.viewer, view.shop, entry, BULK_UNITS)
            click.isLeftClick -> service.buy(view.viewer, view.shop, entry, 1)
            else -> return
        }
        view.redraw()
    }

    private fun sellOwn(view: View, index: Int, click: ClickType) {
        val stack = view.inventory[storageSlot(index)] ?: return
        val entry = view.sellable[stack.type.name.lowercase()] ?: run {
            messages["shop.not-bought"].send(view.viewer, arg("item", stack.clone()))
            return
        }
        when {
            click.isShiftClick && click.isLeftClick -> service.sell(view.viewer, view.shop, entry, service.unitsHeld(view.viewer, entry))
            click.isLeftClick -> service.sell(view.viewer, view.shop, entry, 1)
            else -> return
        }
        view.redraw()
    }

    private fun named(material: Material, name: Component) = ItemStack.of(material).apply {
        setData(DataComponentTypes.ITEM_NAME, name)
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
        lateinit var sellable: Map<String, ShopEntry>

        init {
            update()
        }

        fun update() {
            inventory = viewer.inventory.storageContents.map { it?.clone() }.toTypedArray()
            sellable = shop.entries.filter { it.bought }.associateBy { it.material }
        }

        fun redraw() {
            if (!viewer.isOnline) return
            update()
            windows.forEach(ShopWindow::redraw)
        }
    }

    companion object {
        /** A left click moves one unit, Shift with it ten. */
        const val BULK_UNITS = 10
        private const val LOWER_SLOTS = 36
        private const val BALANCE_SLOT = 31
        private val DIVIDER_SLOTS = (27 until 36).filter { it != BALANCE_SLOT }

        /** The storage slot a slot of the lower part shows: its three upper rows the inventory, its last row the hotbar. */
        private fun storageSlot(index: Int) = if (index < 27) index + 9 else index - 27
    }
}

/** One player's shop window: redraws its GUIs, worked out fresh from the view. */
internal class ShopWindow(private val window: Window, private val guis: List<Gui>, private val view: ShopWindows.View) {
    fun redraw() {
        view.update()
        guis.forEach(Gui::notifyWindows)
    }

    fun close() = window.close()
}
