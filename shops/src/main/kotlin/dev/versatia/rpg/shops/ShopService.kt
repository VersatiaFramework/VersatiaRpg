package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.economy.EconomyResult
import dev.versatia.messages.Messages
import dev.versatia.rpg.shops.config.Archetypes
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.rpg.shops.config.ShopCatalog
import dev.versatia.rpg.shops.config.ShopEntry
import dev.versatia.rpg.shops.config.ShopSettings
import dev.versatia.rpg.shops.trade.ShopTransactions
import dev.versatia.rpg.shops.trade.TradedStack
import dev.versatia.text.arg
import dev.versatia.util.config.ConfigurationValueException
import java.util.logging.Level
import java.util.logging.Logger
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * Buying and selling at the resolved shops, for the wallet of the character the player plays. Every call runs on
 * the server thread: balance, withdrawal and deposit are memory-only, and the inventory is read and written back
 * with nothing in between, so a buy or a sell moves everything or nothing. Outcomes go to the chat.
 */
@LocalBean
internal class ShopService(
    private val settings: ShopSettings,
    private val archetypes: Archetypes,
    private val catalog: ShopCatalog,
    private val economy: CharacterEconomy,
    private val messages: Messages,
    private val logger: Logger,
) {
    fun ids(): Set<String> = settings.shops.keys.toSortedSet()

    fun archetypeIds(): Set<String> = archetypes.ids()

    /** The resolved shop [id] without player checks, or null when it has none or does not resolve. */
    fun peek(id: String): Shop? {
        val raw = settings.shops[id] ?: return null
        return try {
            catalog.resolve(raw, archetypes.ids().associateWith { archetypes.entries(it)!! })
        } catch (exception: ConfigurationValueException) {
            logger.log(Level.SEVERE, "Could not resolve shop $id: ${exception.message}")
            null
        }
    }

    /** The resolved shop [id] for [player], or null after telling them why they cannot trade now. */
    fun shopFor(player: Player, id: String): Shop? {
        if (!player.hasPermission(USE_PERMISSION)) {
            messages["open.no-permission"].send(player)
            return null
        }
        if (economy.balance(player) == null) {
            messages["open.no-character"].send(player)
            return null
        }
        if (settings.shops[id] == null) {
            messages["open.unknown"].send(player, arg("shop", id))
            return null
        }
        val resolved = peek(id) ?: run {
            messages["shop.broken"].send(player, arg("shop", id))
            return null
        }
        if (resolved.entries.isEmpty()) {
            messages["shop.empty"].send(player)
            return null
        }
        return resolved
    }

    /** How many whole units of [entry] the player holds. */
    fun unitsHeld(player: Player, entry: ShopEntry): Int {
        val template = entry.stack()
        val slots = player.inventory.storageContents.map { it?.let(::LiveStack) as TradedStack? }
        return ShopTransactions.count(slots, LiveStack(template)) / template.amount
    }

    fun buy(player: Player, shop: Shop, entry: ShopEntry, units: Int) {
        val price = entry.buy ?: run {
            messages["shop.not-for-sale"].send(player, arg("item", entry.stack()))
            return
        }
        val total = price * units
        val balance = economy.balance(player) ?: run {
            messages["open.no-character"].send(player)
            return
        }
        if (balance < total) {
            messages["trade.no-money"].send(player, arg("price", economy.format(total)), arg("balance", economy.format(balance)))
            return
        }
        val stack = entry.stack()
        val room = player.inventory.storageContents.map { it?.let(::LiveStack) as TradedStack? }
        if (ShopTransactions.spaceFor(room, LiveStack(stack)) < stack.amount * units) {
            messages["trade.no-room"].send(player)
            return
        }
        if (economy.withdraw(player, total) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not take $total from player ${player.uniqueId} for shop ${shop.id}.")
            messages["trade.economy-failed"].send(player)
            return
        }
        val leftovers = buildList { repeat(units) { addAll(player.inventory.addItem(entry.stack()).values) } }
        if (leftovers.isNotEmpty()) {
            // The room counted above is gone: a concurrent change, which the server thread makes unlikely.
            logger.log(Level.SEVERE, "Bought $units x ${stack.type} at shop ${shop.id} did not fit player ${player.uniqueId}; gave the money back.")
            economy.deposit(player, total)
            messages["trade.economy-failed"].send(player)
            return
        }
        messages["trade.bought"].send(player, arg("item", stack), arg("count", stack.amount * units), arg("price", economy.format(total)))
    }

    fun sell(player: Player, shop: Shop, entry: ShopEntry, units: Int) {
        val price = entry.sell ?: run {
            messages["shop.not-bought"].send(player, arg("item", entry.stack()))
            return
        }
        if (economy.balance(player) == null) {
            messages["open.no-character"].send(player)
            return
        }
        val template = entry.stack()
        val wanted = template.amount * units
        val slots = player.inventory.storageContents.map { it?.let(::LiveStack) as TradedStack? }.toMutableList()
        val held = ShopTransactions.count(slots, LiveStack(template))
        if (held < wanted) {
            messages["trade.no-item"].send(player, arg("item", template), arg("count", wanted - held))
            return
        }
        ShopTransactions.take(slots, LiveStack(template), wanted)
        player.inventory.storageContents = slots.map { (it as? LiveStack)?.stack }.toTypedArray()
        val total = price * units
        if (economy.deposit(player, total) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not pay $total to player ${player.uniqueId} for shop ${shop.id}; gave the items back.")
            repeat(units) { player.inventory.addItem(entry.stack()) }
            messages["trade.economy-failed"].send(player)
            return
        }
        messages["trade.sold"].send(player, arg("item", template), arg("count", wanted), arg("price", economy.format(total)))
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
