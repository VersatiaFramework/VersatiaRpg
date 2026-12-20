package dev.versatia.rpg.shops.config

import dev.versatia.di.LocalBean
import dev.versatia.util.config.ConfigurationValueException

/**
 * A shop of shops.yml with its archetypes pulled in: the entries the window shows, each told apart by its key, and in
 * [slots] the slot of the window each stands in, by that key (0 is top left, 9 under it, 35 bottom right).
 */
data class Shop(val id: String, val title: String, val entries: List<ShopEntry>, val slots: Map<String, Int>)

/**
 * Resolves raw shops against the archetypes: pulled entries first (a later archetype wins a key twice pulled),
 * minus [ShopRaw.remove], the shop's own entries winning what is left, and [ShopRaw.prices] changing the merged
 * prices (a present value replaces, `none` drops, a missing key keeps). Entries are told apart by [ShopEntry.key], so
 * an item of VersatiaRpg-Items and a material of the same name stay two entries. A change naming a key the shop does
 * not trade, and an entry left with no price, is refused. Pure: the window and the tests resolve the same way.
 *
 * An entry stands in the slot it names; the rest fill the free slots down the columns. A slot the shop gives, by
 * [ShopRaw.slots] or in an entry of its own, wins over one of an archetype, and a later archetype's over an earlier
 * one's; the entry that loses its slot is placed like one that names none. Two entries the shop itself puts in one
 * slot are refused.
 */
@LocalBean
internal class ShopCatalog {
    fun resolve(raw: ShopRaw, archetypes: Map<String, List<ShopEntry>>): Shop {
        val merged = linkedMapOf<String, ShopEntry>()
        val archetypeSlots = linkedMapOf<String, Int>()
        val shopSlots = linkedMapOf<String, Int>()
        for (id in raw.archetypes) {
            val pulled = archetypes[id]
                ?: throw ConfigurationValueException("Shop ${raw.id} pulls unknown archetype $id; add archetypes/$id.yml")
            for (entry in pulled) {
                merged[entry.key] = entry
                archetypeSlots.remove(entry.key)
                entry.slot?.let { archetypeSlots[entry.key] = it }
            }
        }
        for (material in raw.remove) {
            if (merged.remove(material) == null) {
                throw ConfigurationValueException("Shop ${raw.id} removes $material, which its archetypes do not pull")
            }
            archetypeSlots.remove(material)
        }
        for (entry in raw.entries) {
            merged[entry.key] = entry
            archetypeSlots.remove(entry.key)
            shopSlots.remove(entry.key)
            entry.slot?.let { shopSlots[entry.key] = it }
        }
        for ((material, change) in raw.prices) {
            val base = merged[material]
                ?: throw ConfigurationValueException("Shop ${raw.id} reprices $material, which it does not trade")
            val buy = if (change.hasBuy) change.buy else base.buy
            val sell = if (change.hasSell) change.sell else base.sell
            if (buy == null && sell == null) {
                throw ConfigurationValueException("Shop ${raw.id} leaves $material with neither buy nor sell; keep at least one price")
            }
            merged[material] = base.copy(buy = buy, sell = sell, noSell = if (change.hasSell) change.sell == null else base.noSell)
        }
        for ((key, slot) in raw.slots) {
            if (key !in merged) throw ConfigurationValueException("Shop ${raw.id} gives a slot to $key, which it does not trade")
            shopSlots[key] = slot
        }
        val entries = merged.values.toList()
        if (entries.size > MAX_ENTRIES) {
            throw ConfigurationValueException("Shop ${raw.id} trades ${entries.size} entries, above the window's $MAX_ENTRIES")
        }
        return Shop(raw.id, raw.title, entries, WareLayout.place(merged.keys, chosenSlots(raw.id, archetypeSlots, shopSlots)))
    }

    /** The slots entries keep, each given to one entry: the shop's own first, then those of the archetypes still free. */
    private fun chosenSlots(id: String, archetypeSlots: Map<String, Int>, shopSlots: Map<String, Int>): Map<String, Int> {
        val owners = mutableMapOf<Int, String>()
        for ((key, slot) in archetypeSlots) if (key !in shopSlots) owners[slot] = key
        val ownedByShop = mutableMapOf<Int, String>()
        for ((key, slot) in shopSlots) {
            ownedByShop.put(slot, key)?.let { other ->
                throw ConfigurationValueException("Shop $id puts both $other and $key in slot $slot; a slot holds one entry")
            }
        }
        return (owners + ownedByShop).entries.associate { (slot, key) -> key to slot }
    }

    companion object {
        /** How many entries the window shows: four rows of nine. */
        const val MAX_ENTRIES = WareLayout.SLOTS
    }
}
