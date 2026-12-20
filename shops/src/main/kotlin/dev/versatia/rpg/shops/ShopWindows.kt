package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.rpg.shops.config.ShopEntry
import dev.versatia.rpg.shops.config.WareLayout
import dev.versatia.rpg.shops.items.ShopLore
import dev.versatia.rpg.shops.trade.SellPricing
import dev.versatia.text.arg
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ItemLore
import io.papermc.paper.datacomponent.item.UseCooldown
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.key.Key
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
 * part shows a copy of the player's inventory, with what the shop pays for each stack it buys, by its tier and
 * upgrade, and for one item of it. A left click moves items: on a ware buys its stack, on one's own stack sells that
 * stack (with Shift all of the same), when the wallet and the room allow; anything else does nothing. Everything shown is a copy with the price written into its lore, so the real items
 * never change and closing the window restores every lore. Nothing is said in the chat. Server thread only.
 *
 * A ware sold once that the character bought is shown as sold out: its picture under the white veil the client draws
 * over an item on cooldown, its name struck through. The veil is a cooldown of a group of its own, which only the
 * copies in the window carry, so the player's real items are never touched.
 */
@LocalBean
internal class ShopWindows(
    private val service: ShopService,
    private val economy: CharacterEconomy,
    private val messages: Messages,
    private val shopLore: ShopLore,
    private val logger: Logger,
) {
    /** The view each player has open, so that closing an older window does not lift the veil of a newer one. */
    private val views = HashMap<UUID, View>()

    fun open(shop: Shop, viewer: Player) {
        if (!viewer.isOnline || !viewer.hasPermission(ShopService.USE_PERMISSION)) return
        safely(viewer) {
            val view = View(shop, viewer)
            val upper = Gui.empty(WareLayout.COLUMNS, WareLayout.ROWS)
            for (entry in shop.entries) {
                upper.setItem(shop.slots.getValue(entry.key), item({ wareStack(view, entry) }) { click -> buyWare(view, entry, click) })
            }
            val lower = Gui.empty(9, 4)
            for (index in 0 until LOWER_SLOTS) lower.setItem(index, item({ inventoryStack(view, index) }) { click -> sellOwn(view, index, click) })
            val window = Window.builder()
                .setUpperGui(upper)
                .setLowerGui(lower)
                .setTitleSupplier { title(view) }
                .setViewer(viewer)
                .addCloseHandler { _ -> closed(view) }
                .build()
            view.windows += ShopWindow(window, listOf(upper, lower), view)
            window.open()
            views[viewer.uniqueId] = view
            veil(view)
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
    private fun wareStack(view: View, entry: ShopEntry): ItemStack {
        val stack = service.stackOf(entry)
        if (service.isSoldOut(view.viewer, view.shop, entry)) return soldOut(stack)
        val lines = when {
            entry.forSale -> listOfNotNull(
                messages["shop.lore-buy"].get(arg("price", economy.format(entry.buy!!))),
                if (entry.once) messages["shop.lore-once"].get() else null,
            )
            else -> SellPricing.price(entry, SellPricing.variantOf(stack, entry.parameters + entry.sellParameters))
                ?.let { sellLines(it, stack.amount) }.orEmpty()
        }
        return withLore(stack, lines)
    }

    /** A copy of [stack] as a ware sold out: veiled, its name struck through, saying so instead of a price. */
    private fun soldOut(stack: ItemStack): ItemStack {
        val name = messages["shop.sold-name"].get(arg("name", stack.effectiveName()))
        val lore = listOf(messages["shop.lore-sold"].get(), messages["shop.lore-once"].get())
        return withLore(stack, lore).apply {
            setData(DataComponentTypes.CUSTOM_NAME, upright(name))
            setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(1f).cooldownGroup(SOLD_OUT))
        }
    }

    /** Veils what is sold out in [view], or lifts the veil when nothing is. */
    private fun veil(view: View) {
        val anySoldOut = view.shop.entries.any { service.isSoldOut(view.viewer, view.shop, it) }
        view.viewer.setCooldown(SOLD_OUT, if (anySoldOut) VEIL_TICKS else 0)
    }

    private fun closed(view: View) {
        if (views.remove(view.viewer.uniqueId, view)) view.viewer.setCooldown(SOLD_OUT, 0)
    }

    /** A stack of the player's own inventory shows only its price to sell, when the shop buys it. */
    private fun inventoryStack(view: View, index: Int): ItemStack? {
        val stack = view.inventory[storageSlot(index)]?.clone() ?: return null
        val offer = service.offerFor(view.shop, stack) ?: return stack
        return withLore(stack, sellLines(offer.price, stack.amount))
    }

    /** What the shop pays for [count] items at [each] apiece: the sum, and below it the price of one when there are several. */
    private fun sellLines(each: Long, count: Int) = listOfNotNull(
        messages["shop.lore-sell"].get(arg("price", economy.format(each * count))),
        if (count > 1) messages["shop.lore-sell-each"].get(arg("price", economy.format(each))) else null,
    )

    private fun buyWare(view: View, entry: ShopEntry, click: ClickType) {
        if (!click.isLeftClick) return
        service.buy(view.viewer, view.shop, entry, 1)
        view.redraw()
    }

    private fun sellOwn(view: View, index: Int, click: ClickType) {
        if (!click.isLeftClick) return
        service.sell(view.viewer, view.shop, storageSlot(index), all = click.isShiftClick)
        view.redraw()
    }

    /**
     * A copy of [stack] with [extra] lore lines appended after its own; the real item never changes. The lines are
     * also kept in the copy's data, for the items whose lore VersatiaModule-ItemViews renders for each player.
     */
    private fun withLore(stack: ItemStack, extra: List<Component>) = stack.clone().apply {
        if (extra.isEmpty()) return@apply
        val lines = extra.map(::upright)
        setData(DataComponentTypes.LORE, ItemLore.lore(getData(DataComponentTypes.LORE)?.lines().orEmpty() + lines))
        shopLore.write(this, lines)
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
            veil(this)
        }
    }

    companion object {
        private const val LOWER_SLOTS = 36

        private val SOLD_OUT = Key.key("versatiarpg-shops", "sold_out")

        /** A day: the veil shrinks with the cooldown, too slowly to be seen while a window is open. */
        private const val VEIL_TICKS = 20 * 60 * 60 * 24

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
