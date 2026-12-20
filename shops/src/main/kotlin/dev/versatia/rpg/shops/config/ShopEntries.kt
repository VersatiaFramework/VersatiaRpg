package dev.versatia.rpg.shops.config

import dev.versatia.rpg.shops.trade.SellPricing
import dev.versatia.util.config.ConfigurationValueException
import org.bukkit.Material
import org.bukkit.inventory.ItemStack

/**
 * One line of an offer that changes hands for [buy] (the player pays) or [sell] (the shop pays). It names either a
 * stack of [material] (a Bukkit material name, such as iron_sword, resolved to a material when the entry trades, on the
 * server) or of an item of VersatiaRpg-Items: its type [item] (an id of items.yml, such as sword_1) made with
 * [parameters] (such as upgradeLevel 0). [amount] is how many the shop sells at once, for [buy]; [sell] is paid for
 * each single item. Whether an item type stacks that high only the server knows, see ShopService. Parsing only checks
 * the names, so the rules test without Bukkit or VersatiaRpg-Items. [slot] is the slot of the window the entry stands in,
 * null for one placed after the others, see WareLayout. An entry [once] is bought a single time by each character.
 * An entry without [sell] is still bought back, at a price worked out from [buy] (SellPricing), unless it says
 * `sell: none` ([noSell]); [sellParameters] name the only tier or upgrade it buys.
 */
data class ShopEntry(
    val material: String?,
    val amount: Int,
    val buy: Long?,
    val sell: Long?,
    val item: String? = null,
    val parameters: Map<String, String> = emptyMap(),
    val slot: Int? = null,
    val once: Boolean = false,
    val noSell: Boolean = false,
    val sellParameters: Map<String, String> = emptyMap(),
) {
    init {
        require((material == null) != (item == null)) { "an entry names a material or an item of VersatiaRpg-Items, not both or neither" }
        require(item != null || parameters.isEmpty() && sellParameters.isEmpty()) { "only an item of VersatiaRpg-Items has parameters" }
    }

    val forSale = buy != null
    val bought = sell != null || buy != null && !noSell

    /** What the entry trades: the material, or the type of an item with its parameters, `item:sword_1/upgradeLevel=0`. */
    val ware: String
        get() = item?.let { id ->
            ITEM_PREFIX + id + parameters.toSortedMap().map { (name, value) -> "/$name=$value" }.joinToString("")
        } ?: checkNotNull(material)

    /**
     * What tells the entries of a shop apart: the [ware], and for a stack of more than one its [amount], `bread*5`, so
     * that a ware can be sold singly and by the stack side by side.
     */
    val key: String
        get() = if (amount == 1) ware else "$ware*$amount"

    /** The stack of a material entry; an item of VersatiaRpg-Items is made by that plugin, see ShopService. */
    fun stack(): ItemStack {
        val name = checkNotNull(material) { "$item is an item of VersatiaRpg-Items, which makes it, not a material" }
        val matched = Material.matchMaterial(name)
            ?: throw IllegalStateException("$name parsed as a material but matches none now")
        return ItemStack.of(matched, amount)
    }

    companion object {
        const val ITEM_PREFIX = "item:"
    }
}

/** A material an entry names, as the parser sees it: its stack size and whether it is air, which no shop trades. */
internal data class MaterialInfo(val maxStackSize: Int, val isAir: Boolean)

/** Looks a material name up, null when no material has it; the server reads Bukkit, the tests a fixed map. */
internal fun interface MaterialLookup {
    fun lookup(name: String): MaterialInfo?
}

/**
 * Entries of a shop or an archetype: `[{material, amount?, buy?, sell?, slot?, once?}]` or
 * `[{item, parameters?, buy?, sell?, sell-parameters?, slot?, once?}]`, each with a price; `once: true` needs `buy`,
 * and so does `sell: none`.
 */
internal object ShopEntries {
    /** The largest stack vanilla lets any item have, the most an entry of an item may name. */
    private const val MOST_STACKED = 99
    private val MATERIAL_KEYS = setOf("material", "amount", "buy", "sell", "slot", "once")
    private val ITEM_KEYS = setOf("item", "parameters", "amount", "buy", "sell", "sell-parameters", "slot", "once")
    /** What `sell` names for an entry the shop does not buy back. */
    const val NO_PRICE = "none"
    private val SELL_PARAMETERS = mapOf(SellPricing.TIER to 1..6, SellPricing.UPGRADE to 0..SellPricing.STEPS_PER_TIER)
    private val ITEM_ID = Regex("[a-z0-9][a-z0-9_-]*")
    private val PARAMETER_VALUE = Regex("[a-z0-9_.-]{1,64}")

    /**
     * The key entries, removals, price changes and slots share: a material lowercase, without a `minecraft:` namespace;
     * the key of an item entry as written, because the names of its parameters tell case (`upgradeLevel`).
     */
    fun keyOf(name: String) =
        if (name.startsWith(ShopEntry.ITEM_PREFIX)) name else name.lowercase().removePrefix("minecraft:")

    /** A slot of the window's upper part: a whole number from 0 (top left) to 35 (bottom right), row by row. */
    fun slot(path: String, raw: Any?): Int {
        val slot = (raw as? Int) ?: throw ConfigurationValueException("Value at \"$path\" is $raw, which is no whole number")
        if (slot !in 0 until WareLayout.SLOTS) {
            throw ConfigurationValueException("Value at \"$path\" is $slot, outside the window's slots, 0 to ${WareLayout.SLOTS - 1}")
        }
        return slot
    }

    fun parseList(path: String, rawEntries: List<*>, materials: MaterialLookup): List<ShopEntry> {
        if (rawEntries.isEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" has no entries; give at least one entry")
        }
        val entries = rawEntries.mapIndexed { index, raw -> parseEntry("$path[$index]", raw, materials) }
        entries.filter { it.slot != null }.groupBy { it.slot }.forEach { (slot, sharing) ->
            if (sharing.size > 1) {
                throw ConfigurationValueException("Value at \"$path\" puts ${sharing.map { it.key }} in slot $slot; a slot holds one entry")
            }
        }
        return entries
    }

    private fun parseEntry(path: String, raw: Any?, materials: MaterialLookup): ShopEntry {
        val map = raw as? Map<*, *>
            ?: throw ConfigurationValueException("Value at \"$path\" is not an entry; an entry names a material, such as {material: bread, amount: 5, buy: 8}, or an item, such as {item: sword_1, parameters: {upgradeLevel: 0}, buy: 120}")
        val hasMaterial = map.containsKey("material")
        val hasItem = map.containsKey("item")
        if (hasMaterial && hasItem) {
            throw ConfigurationValueException("Value at \"$path\" names both a material and an item; give one: material for a Bukkit material, item for a type of VersatiaRpg-Items")
        }
        if (!hasMaterial && !hasItem) {
            throw ConfigurationValueException("Value at \"$path\" has no material or item; name a Bukkit material, such as iron_sword, or a type of VersatiaRpg-Items, such as sword_1")
        }
        return if (hasItem) parseItem(path, map) else parseMaterial(path, map, materials)
    }

    private fun parseMaterial(path: String, map: Map<*, *>, materials: MaterialLookup): ShopEntry {
        val unknown = map.keys.filterIsInstance<String>().filter { it !in MATERIAL_KEYS }
        if (unknown.isNotEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" names $unknown, which no entry of a material has; such an entry names only $MATERIAL_KEYS")
        }
        val materialName = map["material"] as? String
            ?: throw ConfigurationValueException("Value at \"$path\" has no material; name a Bukkit material, such as iron_sword")
        val info = materials.lookup(materialName)
            ?: throw ConfigurationValueException("Value at \"$path\" names \"$materialName\", which is no material; name a Bukkit material, such as iron_sword")
        if (info.isAir) {
            throw ConfigurationValueException("Value at \"$path\" names air, which no shop trades")
        }
        val amount = number(map["amount"], "$path.amount", default = 1)
        if (amount < 1 || amount > info.maxStackSize) {
            throw ConfigurationValueException("Value at \"$path\" has an amount of $amount, outside 1 to ${info.maxStackSize} for $materialName")
        }
        val (buy, sell) = prices(path, map)
        return ShopEntry(
            keyOf(materialName), amount.toInt(), buy, sell, slot = slotOf(path, map), once = onceOf(path, map, buy),
            noSell = map["sell"] == NO_PRICE,
        )
    }

    private fun parseItem(path: String, map: Map<*, *>): ShopEntry {
        val unknown = map.keys.filterIsInstance<String>().filter { it !in ITEM_KEYS }
        if (unknown.isNotEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" names $unknown, which no entry of an item has; such an entry names only $ITEM_KEYS")
        }
        val itemId = map["item"] as? String
            ?: throw ConfigurationValueException("Value at \"$path\" has no item id; name a type of VersatiaRpg-Items, such as sword_1")
        if (!ITEM_ID.matches(itemId)) {
            throw ConfigurationValueException("Value at \"$path\" names \"$itemId\", which is no type id; a type of VersatiaRpg-Items is lowercase letters, digits, _ and -, such as sword_1")
        }
        val amount = number(map["amount"], "$path.amount", default = 1)
        if (amount < 1 || amount > MOST_STACKED) {
            throw ConfigurationValueException("Value at \"$path\" has an amount of $amount for item $itemId, outside 1 to $MOST_STACKED")
        }
        val parameters = parameters("$path.parameters", map["parameters"])
        val (buy, sell) = prices(path, map)
        val noSell = map["sell"] == NO_PRICE
        val sellParameters = sellParameters("$path.sell-parameters", map["sell-parameters"])
        if (noSell && sellParameters.isNotEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" has sell-parameters but sell: none; leave one of the two out")
        }
        return ShopEntry(
            null, amount.toInt(), buy, sell, item = itemId, parameters = parameters, slot = slotOf(path, map),
            once = onceOf(path, map, buy), noSell = noSell, sellParameters = sellParameters,
        )
    }

    private fun slotOf(path: String, map: Map<*, *>) = map["slot"]?.let { slot("$path.slot", it) }

    /** Whether each character buys the entry only once: `true` or `false`, and `true` only with a price to buy. */
    private fun onceOf(path: String, map: Map<*, *>, buy: Long?): Boolean {
        val raw = map["once"] ?: return false
        val once = raw as? Boolean
            ?: throw ConfigurationValueException("Value at \"$path.once\" is $raw, which is neither true nor false")
        if (once && buy == null) {
            throw ConfigurationValueException("Value at \"$path\" is sold once but has no buy; give it a price to buy or leave once out")
        }
        return once
    }

    /** The parameters of an item entry, as its item takes them: each value a whole number or a short word, such as 0 or 8. */
    private fun parameters(path: String, raw: Any?): Map<String, String> {
        if (raw == null) return emptyMap()
        val map = raw as? Map<*, *>
            ?: throw ConfigurationValueException("Value at \"$path\" is $raw, which is no map; name parameters as {upgradeLevel: 0}")
        return map.entries.associate { (name, value) ->
            val key = name as? String
                ?: throw ConfigurationValueException("Value at \"$path\" has a name $name, which is no text; name parameters as {upgradeLevel: 0}")
            val text = when (value) {
                is String -> value
                is Number -> value.toString()
                else -> throw ConfigurationValueException("Value at \"$path.$key\" is $value, which is no parameter value; a value is a whole number or a short word, such as 0")
            }
            if (!PARAMETER_VALUE.matches(text)) {
                throw ConfigurationValueException("Value at \"$path.$key\" is \"$text\", which is no parameter value; a value is 1 to 64 lower-case letters, digits, _, - or ., such as 8")
            }
            key to text
        }
    }

    /** The only tier or upgrade an entry buys: `{itemTier: 2, upgradeLevel: 3}`, either or both. */
    private fun sellParameters(path: String, raw: Any?): Map<String, String> = parameters(path, raw).onEach { (name, value) ->
        val range = SELL_PARAMETERS[name]
            ?: throw ConfigurationValueException("Value at \"$path\" names $name; what an entry buys is narrowed only by ${SELL_PARAMETERS.keys}")
        if (value.toIntOrNull() !in range) {
            throw ConfigurationValueException("Value at \"$path.$name\" is $value, outside ${range.first} to ${range.last}")
        }
    }

    /** The buy and sell of an entry: at least one, each a positive whole number; `sell: none` is no sell. */
    private fun prices(path: String, map: Map<*, *>): Pair<Long?, Long?> {
        val buy = map["buy"]?.let { number(it, "$path.buy") }
        val sell = map["sell"]?.takeUnless { it == NO_PRICE }?.let { number(it, "$path.sell") }
        if (buy != null && buy <= 0) throw ConfigurationValueException("Value at \"$path\" has a buy of $buy, which is not positive")
        if (sell != null && sell <= 0) throw ConfigurationValueException("Value at \"$path\" has a sell of $sell, which is not positive")
        if (buy == null && sell == null) {
            throw ConfigurationValueException("Value at \"$path\" has neither buy nor sell; give at least one price")
        }
        return buy to sell
    }

    private fun number(raw: Any?, path: String, default: Long? = null): Long {
        if (raw == null) return default ?: throw ConfigurationValueException("Value at \"$path\" is missing; give a whole number")
        val value = (raw as? Number)?.toLong()
            ?: throw ConfigurationValueException("Value at \"$path\" is $raw, which is no whole number")
        return value
    }

    object BukkitMaterials : MaterialLookup {
        override fun lookup(name: String) =
            Material.matchMaterial(name)?.let { MaterialInfo(it.maxStackSize, it.isAir) }
    }
}
