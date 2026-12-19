package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.economy.EconomyResult
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.rpg.shops.config.ShopEntry
import dev.versatia.rpg.shops.config.ShopSettings
import dev.versatia.rpg.shops.trade.ShopTransactions
import dev.versatia.rpg.shops.trade.TradedStack
import dev.versatia.text.arg
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * Buying and selling at the shops of shops.yml, for the wallet of the character the player plays. Every call runs
 * on the server thread: balance, withdrawal and deposit are memory-only, and the inventory is read and written back
 * with nothing in between, so a buy or a sell moves everything or nothing. Returns the status line the window shows.
 */
@LocalBean
internal class ShopService(
    private val settings: ShopSettings,
    private val economy: CharacterEconomy,
    private val messages: Messages,
    private val logger: Logger,
) {
    fun ids(): Set<String> = settings.shops.keys.toSortedSet()

    fun shop(id: String): Shop? = settings.shops[id]

    /** The shop [id] for [player], or null after telling them why they cannot trade now. */
    fun shopFor(player: Player, id: String): Shop? = when {
        !player.hasPermission(USE_PERMISSION) -> {
            messages["open.no-permission"].send(player)
            null
        }
        economy.balance(player) == null -> {
            messages["open.no-character"].send(player)
            null
        }
        else -> settings.shops[id] ?: run {
            messages["open.unknown"].send(player, arg("shop", id))
            null
        }
    }

    fun buy(player: Player, shop: Shop, entry: ShopEntry): Component {
        val price = entry.buy ?: return messages["shop.not-for-sale"].get(arg("item", entry.stack()))
        val balance = economy.balance(player) ?: return messages["open.no-character"].get()
        if (balance < price) return messages["trade.no-money"].get(arg("price", economy.format(price)), arg("balance", economy.format(balance)))
        val stack = entry.stack()
        val room = player.inventory.storageContents.map { it?.let(::LiveStack) }
        if (!ShopTransactions.fits(room, LiveStack(stack))) return messages["trade.no-room"].get()
        if (economy.withdraw(player, price) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not take $price from player ${player.uniqueId} for shop ${shop.id}.")
            return messages["trade.economy-failed"].get()
        }
        val leftovers = player.inventory.addItem(stack)
        if (leftovers.isNotEmpty()) {
            // The room counted above is gone: a concurrent change, which the server thread makes unlikely.
            logger.log(Level.SEVERE, "Bought ${stack.amount} x ${stack.type} at shop ${shop.id} did not fit player ${player.uniqueId}; gave the money back.")
            economy.deposit(player, price)
            return messages["trade.economy-failed"].get()
        }
        return messages["trade.bought"].get(arg("item", stack), arg("price", economy.format(price)))
    }

    fun sell(player: Player, shop: Shop, entry: ShopEntry): Component {
        val price = entry.sell ?: return messages["shop.not-bought"].get(arg("item", entry.stack()))
        if (economy.balance(player) == null) return messages["open.no-character"].get()
        val template = entry.stack()
        val slots = player.inventory.storageContents.map { it?.let(::LiveStack) as TradedStack? }.toMutableList()
        val held = ShopTransactions.count(slots, LiveStack(template))
        if (held < template.amount) {
            return messages["trade.no-item"].get(arg("item", template), arg("count", template.amount - held))
        }
        ShopTransactions.take(slots, LiveStack(template), template.amount)
        player.inventory.storageContents = slots.map { (it as? LiveStack)?.stack }.toTypedArray()
        if (economy.deposit(player, price) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not pay $price to player ${player.uniqueId} for shop ${shop.id}; gave the items back.")
            player.inventory.addItem(template)
            return messages["trade.economy-failed"].get()
        }
        return messages["trade.sold"].get(arg("item", template), arg("price", economy.format(price)))
    }

    companion object {
        const val USE_PERMISSION = "versatia.shops.use"
    }

    /** A [TradedStack] over a live inventory stack: same item means Bukkit-similar, amounts write through. */
    private class LiveStack(val stack: ItemStack) : TradedStack {
        override var amount: Int
            get() = stack.amount
            set(value) {
                stack.amount = value
            }
        override val max: Int
            get() = stack.maxStackSize
        override fun sameAs(other: TradedStack) = other is LiveStack && stack.isSimilar(other.stack)
    }
}
