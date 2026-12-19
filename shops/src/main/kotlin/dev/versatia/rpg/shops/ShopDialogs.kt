package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.rpg.shops.config.ShopEntry
import dev.versatia.text.arg
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.type.DialogType
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.kyori.adventure.text.event.ClickCallback
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * The shop window: a Paper dialog listing what the shop sells and buys, each with its price. A click buys or sells
 * one entry and reopens the window with the status line, so the prices, the wallet and the inventory are read fresh.
 * Single-use clicks only, for the player the window was drawn for.
 */
@LocalBean
internal class ShopDialogs(
    private val service: ShopService,
    private val economy: CharacterEconomy,
    private val messages: Messages,
    private val logger: Logger,
) {
    fun open(player: Player, shop: Shop, status: Component? = null) {
        if (!player.isOnline || !player.hasPermission(ShopService.USE_PERMISSION)) return
        safely(player) { show(player, shop.id, status) }
    }

    private fun show(player: Player, shopId: String, status: Component?) {
        if (!player.isOnline || !player.hasPermission(ShopService.USE_PERMISSION)) return
        val shop = service.shop(shopId) ?: return messages["open.unknown"].send(player, arg("shop", shopId))
        val balance = economy.balance(player) ?: return messages["open.no-character"].send(player)
        val lines = buildList {
            add(messages["shop.balance"].get(arg("money", economy.format(balance))))
            if (status != null) add(status)
            if (shop.entries.isEmpty()) add(messages["shop.empty"].get())
            addAll(shop.entries.map { entryLine(player, shop, it) })
        }
        val text = Component.join(JoinConfiguration.separator(Component.newline()), lines)
        val width = (lines.maxOf { PLAIN.serialize(it).length } * CHAR_WIDTH).coerceIn(WIDTH, MAX_WIDTH)
        val dialog = Dialog.create { builder ->
            builder.empty()
                .base(
                    DialogBase.builder(messages["shop.title"].get(arg("shop", shop.title)))
                        .body(listOf(DialogBody.plainMessage(text, width)))
                        .build(),
                )
                .type(DialogType.notice(messages["shop.close"].get().toActionButton()))
        }
        player.showDialog(dialog)
    }

    private fun entryLine(player: Player, shop: Shop, entry: ShopEntry): Component {
        val stack = entry.stack()
        var line = Component.empty()
            .append(itemName(stack))
            .append(Component.text(" x${stack.amount}  "))
        if (entry.forSale) {
            line = line.append(
                messages["shop.buy-button"].get(arg("price", economy.format(entry.buy!!)))
                    .clickEvent(buyCallback(player, shop, entry)),
            ).append(Component.text("  "))
        }
        if (entry.bought) {
            line = line.append(
                messages["shop.sell-button"].get(arg("price", economy.format(entry.sell!!)))
                    .clickEvent(sellCallback(player, shop, entry)),
            )
        }
        return line
    }

    private fun itemName(stack: ItemStack): Component {
        val custom = stack.itemMeta?.takeIf { it.hasDisplayName() }?.displayName()
        return custom ?: Component.translatable(stack.translationKey())
    }

    private fun buyCallback(player: Player, shop: Shop, entry: ShopEntry) = tradeCallback(player) { clicker ->
        show(clicker, shop.id, service.buy(clicker, shop, entry))
    }

    private fun sellCallback(player: Player, shop: Shop, entry: ShopEntry) = tradeCallback(player) { clicker ->
        show(clicker, shop.id, service.sell(clicker, shop, entry))
    }

    private fun tradeCallback(player: Player, trade: (Player) -> Unit) =
        ClickEvent.callback(
            ClickCallback<Audience> { audience ->
                val clicker = audience as? Player ?: return@ClickCallback
                if (clicker.uniqueId != player.uniqueId) return@ClickCallback
                safely(clicker) { trade(clicker) }
            },
            ClickCallback.Options.builder().uses(1).build(),
        )

    private fun safely(player: Player, block: () -> Unit) {
        try {
            block()
        } catch (exception: Exception) {
            logger.log(Level.SEVERE, "Could not show the shop window to player ${player.uniqueId}.", exception)
        }
    }

    private fun Component.toActionButton() = ActionButton.builder(this).build()

    private companion object {
        val PLAIN = PlainTextComponentSerializer.plainText()

        /** Same width as a dialogue choice; entry lines widen the window only as far as their longest line needs. */
        const val WIDTH = 250
        const val MAX_WIDTH = 1024
        const val CHAR_WIDTH = 7
    }
}
