package dev.versatia.rpg.shops.trade

import dev.versatia.rpg.shops.config.ShopEntry
import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/** The variant of an item a price depends on: its tier from 1, and its upgrade from 0. */
internal data class Variant(val tier: Int, val upgrade: Int)

/** The entry a shop buys a stack by, and what it pays for one item of it. */
internal data class SellOffer(val entry: ShopEntry, val price: Long)

/**
 * What a shop pays for the variants of an item, on purpose the simplest rule and all of it here, so that it can be
 * replaced. A price to sell is that of one item of tier 1, +0, and every step adds it once more: +1 pays twice, +9 ten
 * times, and tier n +0 as much as tier n-1 +9. An entry without `sell` takes [SHARE_OF_BUY] percent of what one item of
 * the ware costs, so selling back never pays more, and buys nothing that comes out below 1. An item without tiers or
 * upgrades is tier 1, +0.
 */
internal object SellPricing {
    const val SHARE_OF_BUY = 40
    const val STEPS_PER_TIER = 9
    const val UPGRADE = "upgradeLevel"
    const val TIER = "itemTier"

    /** The tiers of MaRPG (`tiers` of its config.yml), the lowest first, as it keeps them in an item's data. */
    private val TIERS = listOf("common", "solid", "exceptional", "splendid", "legendary", "divine")
    private val TIER_DATA = checkNotNull(NamespacedKey.fromString("marpg:tier"))

    /** The variant [stack] is, made with [parameters]. */
    fun variantOf(stack: ItemStack, parameters: Map<String, String>): Variant {
        val tier = stack.persistentDataContainer.get(TIER_DATA, PersistentDataType.STRING)
        return Variant(TIERS.indexOf(tier).coerceAtLeast(0) + 1, upgradeOf(parameters) ?: 0)
    }

    /** How many prices of tier 1, +0 a [variant] is worth. */
    fun steps(variant: Variant) = 1 + (variant.tier - 1) * STEPS_PER_TIER + variant.upgrade

    /**
     * The entry of [candidates], all of the same item, that buys [variant], and what it pays for one item; null when none
     * does. Entries that differ in their amount alone are stacks of one ware: of those without `sell`, only the smallest
     * says what is paid, or that nothing is. Then the entry narrowed the most wins, then the ware sold as this very
     * variant, then a `sell` written down, then the smallest stack, then the first.
     */
    fun offer(candidates: List<ShopEntry>, variant: Variant): SellOffer? = candidates
        .filterNot { entry ->
            entry.sell == null && candidates.any {
                it.sell == null && it.amount < entry.amount && it.ware == entry.ware && narrowing(it) == narrowing(entry)
            }
        }
        .mapNotNull { entry -> price(entry, variant)?.let { SellOffer(entry, it) } }
        .maxWithOrNull(
            compareBy<SellOffer> { narrowing(it.entry).size }
                .thenBy { it.entry.forSale && wareVariant(it.entry) == variant }
                .thenBy { it.entry.sell != null }
                .thenByDescending { it.entry.amount },
        )

    /** What [entry] pays for one item of [variant], null when it does not buy that variant. */
    fun price(entry: ShopEntry, variant: Variant): Long? {
        val wanted = narrowing(entry)
        if (wanted[TIER]?.let { it.toIntOrNull() != variant.tier } == true) return null
        if (wanted[UPGRADE]?.let { it.toIntOrNull() != variant.upgrade } == true) return null
        val base = entry.sell ?: run {
            val buy = entry.buy?.takeUnless { entry.noSell } ?: return null
            buy * SHARE_OF_BUY / 100 / steps(wareVariant(entry)) / entry.amount
        }
        return (base * steps(variant)).takeIf { it > 0 }
    }

    /**
     * The tier and upgrade [entry] buys alone: what its `sell-parameters` name, and for an entry the shop only buys by,
     * what its `parameters` name too. The parameters of a ware say what is sold, not what is bought back.
     */
    fun narrowing(entry: ShopEntry): Map<String, String> =
        (if (entry.forSale) emptyMap() else entry.parameters.filterKeys { it == TIER || it == UPGRADE }) + entry.sellParameters

    private fun wareVariant(entry: ShopEntry) =
        Variant(entry.parameters[TIER]?.toIntOrNull() ?: 1, upgradeOf(entry.parameters) ?: 0)

    private fun upgradeOf(parameters: Map<String, String>) = parameters[UPGRADE]?.toIntOrNull()?.coerceIn(0, STEPS_PER_TIER)
}
