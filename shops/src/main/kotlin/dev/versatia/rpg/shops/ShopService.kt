package dev.versatia.rpg.shops

import dev.versatia.di.LocalBean
import dev.versatia.economy.CharacterEconomy
import dev.versatia.economy.EconomyResult
import dev.versatia.messages.Messages
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.shops.config.Archetypes
import dev.versatia.rpg.shops.config.Shop
import dev.versatia.rpg.shops.config.ShopCatalog
import dev.versatia.rpg.shops.config.ShopEntry
import dev.versatia.rpg.shops.config.ShopSettings
import dev.versatia.rpg.shops.items.ItemsLink
import dev.versatia.rpg.shops.items.NoItems
import dev.versatia.rpg.shops.purchases.Purchase
import dev.versatia.rpg.shops.purchases.Purchases
import dev.versatia.rpg.shops.trade.SellOffer
import dev.versatia.rpg.shops.trade.SellPricing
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
 * A buy gets the stack of the entry. A sale takes whole stacks of the player's and pays for every item of them: an
 * entry of a material buys that material (Bukkit-similar), an entry of an item of VersatiaRpg-Items any item of its
 * type, whatever its tier and upgrade unless the entry narrows them, for a price that grows with both (see
 * SellPricing). The type's other parameters are those the item stores for the entry (the defaults of
 * config.yml filled in, see ItemParameters).
 *
 * An entry sold once is bought a single time by each character at each shop, see [Purchases]; selling it stays open.
 */
@LocalBean
internal class ShopService(
    private val settings: ShopSettings,
    private val archetypes: Archetypes,
    private val catalog: ShopCatalog,
    private val economy: CharacterEconomy,
    private val characters: Characters,
    private val purchases: Purchases,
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
                items.problemOf(typeId, madeWith(entry))?.let { problem ->
                    throw ConfigurationValueException("Shop $id trades the item $typeId: $problem")
                }
                if (entry.amount == 1) continue
                val most = items.create(typeId, madeWith(entry)).maxStackSize
                if (entry.amount > most) {
                    throw ConfigurationValueException("Shop $id trades ${entry.amount} of the item $typeId at once, which stacks to $most")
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
        val character = characters.get(player)?.id
        if (character != null && resolved.entries.any { it.once } && !purchases.isRead(character)) {
            // Read when the character was selected; asked again in case that read failed or has not answered yet
            purchases.load(character)
            messages["open.loading"].send(player)
            return null
        }
        return resolved
    }

    /**
     * Whether [entry] of [shop] is sold out for the character [player] plays: sold once and bought by them already.
     * Also while that is not known, so that nothing is sold twice.
     */
    fun isSoldOut(player: Player, shop: Shop, entry: ShopEntry): Boolean {
        if (!entry.once || !entry.forSale) return false
        val character = characters.get(player)?.id ?: return true
        return purchases.has(character, Purchase(shop.id, entry.key)) != false
    }

    /**
     * The stack one unit of [entry] is, its amount of its material or of the item of VersatiaRpg-Items; of an entry the
     * shop only buys by, the variant it buys.
     */
    fun stackOf(entry: ShopEntry): ItemStack {
        val typeId = entry.item ?: return entry.stack()
        // Items makes one and MaRPG may let it stack higher than its material does, so the amount is set afterwards.
        return items.create(typeId, madeWith(entry)).apply { amount = entry.amount }
    }

    private fun madeWith(entry: ShopEntry) = if (entry.forSale) entry.parameters else entry.parameters + entry.sellParameters

    /** What [shop] pays for one item of [stack], a stack of the player's own, and by which entry; null when it does not buy it. */
    fun offerFor(shop: Shop, stack: ItemStack): SellOffer? {
        val typeId = items.typeIdOf(stack)
        val parameters = items.parametersOf(stack)
        val candidates = shop.entries.filter { entry ->
            val item = entry.item
            if (item == null) {
                typeId == null && stack.isSimilar(entry.stack())
            } else {
                typeId == item && parameters - SellPricing.UPGRADE == items.storedValues(item, entry.parameters) - SellPricing.UPGRADE
            }
        }
        return SellPricing.offer(candidates, SellPricing.variantOf(stack, parameters))
    }

    /**
     * Buys [units] of [entry] when the wallet and the room allow, and of an entry sold once one unit, while it is not sold
     * out; otherwise nothing changes and nothing is said.
     */
    fun buy(player: Player, shop: Shop, entry: ShopEntry, units: Int) {
        val price = entry.buy ?: return
        if (entry.once && (units != 1 || isSoldOut(player, shop, entry))) return
        val character = characters.get(player)?.id ?: return
        val total = price * units
        val balance = economy.balance(player) ?: return
        if (balance < total) return
        val template = stackOf(entry)
        if (ShopTransactions.spaceFor(slotsOf(player), LiveStack(template)) < template.amount * units) return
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
            return
        }
        if (entry.once) purchases.record(character, Purchase(shop.id, entry.key))
    }

    /**
     * Sells the stack in the player's storage slot [slot], or with [all] every item they hold of that very variant, the
     * price of one times their number. Nothing changes when the shop does not buy it.
     */
    fun sell(player: Player, shop: Shop, slot: Int, all: Boolean) {
        if (economy.balance(player) == null) return
        val clicked = player.inventory.storageContents.getOrNull(slot)?.clone() ?: return
        val offer = offerFor(shop, clicked) ?: return
        val matches = sameVariant(clicked)
        val slots = slotsOf(player)
        val sold = if (all) ShopTransactions.count(slots, matches) else clicked.amount
        // The stacks as they were before the sale: when the payment fails, these very items go back, not copies of the entry.
        val before = player.storageSnapshot()
        if (!ShopTransactions.takeFirst(slots, slot, sold, matches)) return
        player.inventory.storageContents = slots.map { (it as? LiveStack)?.stack }.toTypedArray()
        val total = offer.price * sold
        if (economy.deposit(player, total) != EconomyResult.DONE) {
            logger.log(Level.SEVERE, "Could not pay $total to player ${player.uniqueId} for shop ${shop.id}; gave the items back.")
            player.inventory.storageContents = before
        }
    }

    /**
     * Whether a slot holds the same as [stack] for a sale: the same material by Bukkit, or the same type, parameters
     * and tier, so that one price fits all of them. A slot that is no live stack holds nothing of it.
     */
    private fun sameVariant(stack: ItemStack): (TradedStack) -> Boolean {
        val typeId = items.typeIdOf(stack) ?: return { slot -> slot is LiveStack && slot.stack.isSimilar(stack) }
        val parameters = items.parametersOf(stack)
        val variant = SellPricing.variantOf(stack, parameters)
        return { slot ->
            slot is LiveStack && items.typeIdOf(slot.stack) == typeId && items.parametersOf(slot.stack) == parameters &&
                SellPricing.variantOf(slot.stack, parameters) == variant
        }
    }

    /** The inventory's storage as slots; a slot holds the live stack, so the math writes through. */
    private fun slotsOf(player: Player): MutableList<TradedStack?> =
        player.inventory.storageContents.mapTo(mutableListOf<TradedStack?>()) { stack -> stack?.let { LiveStack(it) } }

    companion object {
        const val USE_PERMISSION = "versatia.shops.use"

        /** The contents of the storage of the player's inventory, copied, so that it can be put back as it was. */
        private fun Player.storageSnapshot(): Array<ItemStack?> = inventory.storageContents.map { it?.clone() }.toTypedArray()
    }

    /** A [TradedStack] over a live inventory stack; amounts write through, and stacks merge by Bukkit's similarity. */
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
