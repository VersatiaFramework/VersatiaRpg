package dev.versatia.rpg.shops.config

import dev.versatia.config.SectionMapper
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.inventory.ItemStack

/**
 * One line of a shop: a stack of [material] (a Bukkit material name, such as iron_sword) that changes hands for
 * [buy] (the player pays) or [sell] (the shop pays). The name resolves to a material when the entry trades, on the
 * server; the parser only checks the name against [MaterialLookup], so the rules test without Bukkit.
 */
data class ShopEntry(val material: String, val amount: Int, val buy: Long?, val sell: Long?) {
    val forSale = buy != null
    val bought = sell != null

    fun stack(): ItemStack {
        val matched = Material.matchMaterial(material)
            ?: throw IllegalStateException("$material parsed as a material but matches none now")
        return ItemStack.of(matched, amount)
    }
}

/** A shop of shops.yml, under its own id: a title the window shows and the entries it trades. */
data class Shop(val id: String, val title: String, val entries: List<ShopEntry>)

/** A material an entry names, as the parser sees it: its stack size and whether it is air, which no shop trades. */
internal data class MaterialInfo(val maxStackSize: Int, val isAir: Boolean)

/** Looks a material name up, null when no material has it; the server reads Bukkit, the tests a fixed map. */
internal fun interface MaterialLookup {
    fun lookup(name: String): MaterialInfo?
}

/** `shops`: per shop id its `title` and `entries`, each with a `material`, an `amount` (1 when left out) and at
 * least one of `buy` (what the player pays) and `sell` (what the shop pays), both positive whole coins. */
internal object ShopDefinitions : SectionMapper<Map<String, Shop>>() {
    private val ID = Regex("[a-z0-9][a-z0-9_-]*")
    private val ENTRY_KEYS = setOf("material", "amount", "buy", "sell")

    override fun map(section: ConfigurationSection) = map(section, BukkitMaterials)

    fun map(section: ConfigurationSection, materials: MaterialLookup) = section.getKeys(false).associate { id ->
        ID.matchEntire(id) ?: throw ConfigurationValueException(
            "Shop id \"$id\" is not an id; an id is lowercase letters, digits, _ and -, such as kowal-talmeria",
        )
        val path = section.pathOf(id)
        val shop = section.getConfigurationSectionOrThrow(id)
        val title = shop.getString("title")
            ?: throw ConfigurationValueException("Value at \"$path\" has no title; give every shop a title, such as \"Kowal\"")
        val rawEntries = shop.getList("entries")
            ?: throw ConfigurationValueException("Value at \"$path\" has no entries; give every shop at least one entry")
        if (rawEntries.isEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" has no entries; give every shop at least one entry")
        }
        id to Shop(id, title, rawEntries.mapIndexed { index, raw -> entry("$path.entries[$index]", raw, materials) })
    }

    private fun entry(path: String, raw: Any?, materials: MaterialLookup): ShopEntry {
        val map = raw as? Map<*, *>
            ?: throw ConfigurationValueException("Value at \"$path\" is not an entry; an entry names a material, such as {material: bread, amount: 5, buy: 8}")
        val unknown = map.keys.filterIsInstance<String>().filter { it !in ENTRY_KEYS }
        if (unknown.isNotEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" names $unknown, which no entry has; an entry names only $ENTRY_KEYS")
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
        val buy = map["buy"]?.let { number(it, "$path.buy") }
        val sell = map["sell"]?.let { number(it, "$path.sell") }
        if (buy != null && buy <= 0) throw ConfigurationValueException("Value at \"$path\" has a buy of $buy, which is not positive")
        if (sell != null && sell <= 0) throw ConfigurationValueException("Value at \"$path\" has a sell of $sell, which is not positive")
        if (buy == null && sell == null) {
            throw ConfigurationValueException("Value at \"$path\" has neither buy nor sell; give at least one price")
        }
        return ShopEntry(materialName, amount.toInt(), buy, sell)
    }

    private fun number(raw: Any?, path: String, default: Long? = null): Long {
        if (raw == null) return default ?: throw ConfigurationValueException("Value at \"$path\" is missing; give a whole number")
        val value = (raw as? Number)?.toLong()
            ?: throw ConfigurationValueException("Value at \"$path\" is $raw, which is no whole number")
        return value
    }

    private object BukkitMaterials : MaterialLookup {
        override fun lookup(name: String) =
            Material.matchMaterial(name)?.let { MaterialInfo(it.maxStackSize, it.isAir) }
    }
}
