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
import dev.versatia.rpg.shops.items.ItemsLink
import dev.versatia.rpg.shops.items.NoItems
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
 * with nothing in between, so a buy or a sell moves everything or nothing. A trade that does not go through says
 * nothing in the chat; only the log tells of a failed withdrawal or deposit.
 *
 * An entry of a material is the same item as a stack of that material (Bukkit-similar); an entry of an item of
 * VersatiaRpg-Items is the same item as one of its type made with the same parameters, whatever its material.
 */
@LocalBean
internal class ShopService(
    private val settings: ShopSettings,
    private val archetypes: Archetypes,
    private val catalog: ShopCatalog,
    private val economy: CharacterEconomy,
    private val messages: Messages,
    private val logger: Logger,
    private val items: ItemsLink = NoItems,
) {
    fun ids(): Set<String> = settings.shops.keys.toSortedSet()

    fun archetypeIds(): Set<String> = archetypes.ids()

    /**
     * The resolved shop [id] without player checks, or null when it has none or does not resolve, also when one of its
     * items cannot be made here (VersatiaRpg-Items missing, or a type or parameter it lacks); the log tells which.
     */
    fun peek(id: String): Shop? {
        val raw = settings.shops[id] ?: return null
        return try {
            val shop = catalog.resolve(raw, archetypes.ids().associateWith { archetypes.entries(it)!! })
            for (entry in shop.entries) {
                val typeId = entry.item ?: continue
                items.problemOf(typeId, entry.parameters)?.let { problem ->
                    throw ConfigurationValueException("Shop $id trades the item $typeId: $problem")
                }
            }
            shop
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

    /** The stack one unit of [entry] is: a stack of its material, or one item of VersatiaRpg-Items. */
    fun stackOf(entry: ShopEntry): ItemStack {
        val typeId = entry.item ?: return entry.stack()
        return items.create(typeId, entry.parameters)
    }

    /**
     * The entry a stack of the player's own sells as in [shop], null when the shop does not buy it: an item of
     * VersatiaRpg-Items by its type and parameters, any other stack by its material.
     */
    fun sellEntryOf(shop: Shop, stack: ItemStack): ShopEntry? {
        val typeId = items.typeIdOf(stack)
        return shop.entries.firstOrNull { entry ->
            entry.bought && when (val item = entry.item) {
                null -> typeId == null && entry.material == stack.type.name.lowercase()
                else -> typeId == item && parametersMatch(entry.parameters, items.parametersOf(stack))
            }
        }
    }

    /** How many whole units of [entry] the player holds. */
    fun unitsHeld(player: Player, entry: ShopEntry): Int {
        val matches = matcherOf(entry)
        val template = stackOf(entry)
        return ShopTransactions.count(slotsOf(player, matches), LiveStack(template, matches)) / template.amount
    }

    /** Buys [units] of [entry] when the wallet and the room allow; otherwise nothing changes and nothing is said. */
    fun buy(player: Player, shop: Shop, entry: ShopEntry, units: Int) {
        val price = entry.buy ?: return
        val total = price * units
        val balance = economy.balance(player) ?: return
        if (balance < total) return
        val matches = matcherOf(entry)
        val template = stackOf(entry)
        if (ShopTransactions.spaceFor(slotsOf(player, matches), LiveStack(template, matches)) < template.amount * units) return
        // The stacks are made before the money moves, so a failure to make one takes nothing from the player.
        val stacks = List(units) { if (it == 0) template else stackOf(entry) }
        if (economy.withdraw(player, total) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not take $total from player ${player.uniqueId} for shop ${shop.id}.")
            return
        }
        val before = player.storageSnapshot()
        val leftovers = buildList { stacks.forEach { addAll(player.inventory.addItem(it).values) } }
        if (leftovers.isNotEmpty()) {
            // The room counted above is gone: a concurrent change, which the server thread makes unlikely. The stacks
            // that did fit come out again, so that the money and the items go back exactly as they were.
            player.inventory.storageContents = before
            logger.log(Level.SEVERE, "Bought $units x ${template.type} at shop ${shop.id} did not fit player ${player.uniqueId}; gave the money back.")
            if (economy.deposit(player, total) != EconomyResult.DONE) {
                logger.log(Level.SEVERE, "Could not give $total back to player ${player.uniqueId} after shop ${shop.id} failed to fit the items.")
            }
        }
    }

    /** Sells [units] of [entry] from the player's inventory when they hold them; otherwise nothing changes. */
    fun sell(player: Player, shop: Shop, entry: ShopEntry, units: Int) {
        val price = entry.sell ?: return
        if (economy.balance(player) == null) return
        val matches = matcherOf(entry)
        val template = stackOf(entry)
        val wanted = template.amount * units
        val slots = slotsOf(player, matches)
        val held = ShopTransactions.count(slots, LiveStack(template, matches))
        if (held < wanted) return
        // The stacks as they were before the sale: when the payment fails, these very items go back, not copies of the entry.
        val before = player.storageSnapshot()
        ShopTransactions.take(slots, LiveStack(template, matches), wanted)
        player.inventory.storageContents = slots.map { (it as? LiveStack)?.stack }.toTypedArray()
        val total = price * units
        if (economy.deposit(player, total) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not pay $total to player ${player.uniqueId} for shop ${shop.id}; gave the items back.")
            player.inventory.storageContents = before
        }
    }

    /** Whether a stack is an item of [entry]: the same material by Bukkit, or the same type and parameters of VersatiaRpg-Items. */
    private fun matcherOf(entry: ShopEntry): (ItemStack) -> Boolean {
        val typeId = entry.item
        if (typeId == null) {
            val template = entry.stack()
            return { stack -> stack.isSimilar(template) }
        }
        return { stack -> items.typeIdOf(stack) == typeId && parametersMatch(entry.parameters, items.parametersOf(stack)) }
    }

    /** The inventory's storage as slots of [matches]; a slot holds the live stack, so the math writes through. */
    private fun slotsOf(player: Player, matches: (ItemStack) -> Boolean): MutableList<TradedStack?> =
        player.inventory.storageContents.mapTo(mutableListOf<TradedStack?>()) { stack -> stack?.let { LiveStack(it, matches) } }

    companion object {
        const val USE_PERMISSION = "versatia.shops.use"

        /**
         * Whether an item with the [have] values is an item of an entry that names [wanted]: every name the entry gives must
         * have the same value on the item; a name the entry leaves out is no condition, so an item may have more of them.
         */
        internal fun parametersMatch(wanted: Map<String, String>, have: Map<String, String>): Boolean =
            wanted.all { (name, value) -> have[name] == value }

        /** The contents of the storage of the player's inventory, copied, so that it can be put back as it was. */
        private fun Player.storageSnapshot(): Array<ItemStack?> = inventory.storageContents.map { it?.clone() }.toTypedArray()
    }

    /** A [TradedStack] over a live inventory stack: the same item when [matches] says so, amounts write through. */
    private class LiveStack(val stack: ItemStack, private val matches: (ItemStack) -> Boolean) : TradedStack {
        override var amount: Int
            get() = stack.amount
            set(value) {
                stack.amount = value
            }
        override val max: Int
            get() = stack.maxStackSize
        override fun sameAs(other: TradedStack) = other is LiveStack && matches(other.stack)
    }
}
