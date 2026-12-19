package dev.versatia.rpg.shops.config

import dev.versatia.di.LocalBean
import dev.versatia.util.config.ConfigurationValueException

/** A shop of shops.yml with its archetypes pulled in: the entries the window shows, each told apart by its key. */
data class Shop(val id: String, val title: String, val entries: List<ShopEntry>)

/**
 * Resolves raw shops against the archetypes: pulled entries first (a later archetype wins a key twice pulled),
 * minus [ShopRaw.remove], the shop's own entries winning what is left, and [ShopRaw.prices] changing the merged
 * prices (a present value replaces, null drops, a missing key keeps). Entries are told apart by [ShopEntry.key], so
 * an item of VersatiaRpg-Items and a material of the same name stay two entries. A change naming a key the shop does
 * not trade, and an entry left with no price, is refused. Pure: the window and the tests resolve the same way.
 */
@LocalBean
internal class ShopCatalog {
    fun resolve(raw: ShopRaw, archetypes: Map<String, List<ShopEntry>>): Shop {
        val merged = linkedMapOf<String, ShopEntry>()
        for (id in raw.archetypes) {
            val pulled = archetypes[id]
                ?: throw ConfigurationValueException("Shop ${raw.id} pulls unknown archetype $id; add archetypes/$id.yml")
            for (entry in pulled) merged[entry.key] = entry
        }
        for (material in raw.remove) {
            if (merged.remove(material) == null) {
                throw ConfigurationValueException("Shop ${raw.id} removes $material, which its archetypes do not pull")
            }
        }
        for (entry in raw.entries) merged[entry.key] = entry
        for ((material, change) in raw.prices) {
            val base = merged[material]
                ?: throw ConfigurationValueException("Shop ${raw.id} reprices $material, which it does not trade")
            val buy = if (change.hasBuy) change.buy else base.buy
            val sell = if (change.hasSell) change.sell else base.sell
            if (buy == null && sell == null) {
                throw ConfigurationValueException("Shop ${raw.id} leaves $material with neither buy nor sell; keep at least one price")
            }
            merged[material] = base.copy(buy = buy, sell = sell)
        }
        val entries = merged.values.toList()
        if (entries.size > MAX_ENTRIES) {
            throw ConfigurationValueException("Shop ${raw.id} trades ${entries.size} entries, above the window's $MAX_ENTRIES")
        }
        return Shop(raw.id, raw.title, entries)
    }

    companion object {
        /** How many entries the window shows: three rows of nine. */
        const val MAX_ENTRIES = 27
    }
}
