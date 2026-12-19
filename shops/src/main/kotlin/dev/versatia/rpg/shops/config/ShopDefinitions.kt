package dev.versatia.rpg.shops.config

import dev.versatia.config.SectionMapper
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.configuration.ConfigurationSection

/**
 * A price change of one material in one shop: a present value replaces the price, `none` (here null) drops it, and a
 * missing key keeps it. At least one of [buy], [sell] must be present.
 */
internal data class PriceChange(val buy: Long?, val sell: Long?, val hasBuy: Boolean, val hasSell: Boolean)

/**
 * A shop of shops.yml before its archetypes resolve: its [title], the [archetypes] it pulls in, its own [entries],
 * [remove] naming pulled materials it does not trade, [prices] changing pulled or own prices by material, and [slots]
 * placing pulled or own entries in slots of the window.
 */
internal data class ShopRaw(
    val id: String,
    val title: String,
    val archetypes: List<String>,
    val entries: List<ShopEntry>,
    val remove: List<String>,
    val prices: Map<String, PriceChange>,
    val slots: Map<String, Int> = emptyMap(),
)

/**
 * `shops`: per shop id its `title`, and optionally `archetypes` (ids of files of archetypes/), its own `entries`
 * (as an archetype's), `remove` (pulled materials this shop does not trade), `prices` (pulled or own prices
 * this shop changes, per material: a present value replaces the price, `none` drops it, a missing key keeps it) and
 * `slots` (the slots of the window pulled or own entries stand in here, per material: 0 to 35).
 */
internal object ShopDefinitions : SectionMapper<Map<String, ShopRaw>>() {
    private val ID = Regex("[a-z0-9][a-z0-9_-]*")
    /** A material's name, or the key of an item entry (`item:sword_1/upgradeLevel=0`). */
    private val MATERIAL = Regex("[A-Za-z0-9_:/=.-]+")

    override fun map(section: ConfigurationSection) = map(section, ShopEntries.BukkitMaterials)

    fun map(section: ConfigurationSection, materials: MaterialLookup) = section.getKeys(false).associate { id ->
        ID.matchEntire(id) ?: throw ConfigurationValueException(
            "Shop id \"$id\" is not an id; an id is lowercase letters, digits, _ and -, such as kowal-talmeria",
        )
        val path = section.pathOf(id)
        val shop = section.getConfigurationSectionOrThrow(id)
        val title = shop.getString("title")
            ?: throw ConfigurationValueException("Value at \"$path\" has no title; give every shop a title, such as \"Kowal\"")
        val archetypes = shop.getStringList("archetypes").map { name ->
            ID.matchEntire(name) ?: throw ConfigurationValueException(
                "Value at \"$path\" pulls \"$name\", which is no archetype id; an id is lowercase letters, digits, _ and -, such as swords",
            )
            name
        }
        val entries = if (shop.contains("entries")) {
            ShopEntries.parseList("$path.entries", shop.getList("entries")!!, materials)
        } else emptyList()
        val remove = shop.getStringList("remove").map { name ->
            MATERIAL.matchEntire(name) ?: throw ConfigurationValueException(
                "Value at \"$path\" removes \"$name\", which is no material; name a Bukkit material, such as iron_sword",
            )
            ShopEntries.keyOf(name)
        }
        val prices = if (shop.contains("prices")) {
            val section = shop.getConfigurationSectionOrThrow("prices")
            section.getKeys(false).associate { name ->
                MATERIAL.matchEntire(name) ?: throw ConfigurationValueException(
                    "Value at \"$path\" reprices \"$name\", which is no material; name a Bukkit material, such as iron_sword",
                )
                ShopEntries.keyOf(name) to priceChange("$path.prices.$name", section.getConfigurationSectionOrThrow(name))
            }
        } else emptyMap()
        val slots = if (shop.contains("slots")) {
            val section = shop.getConfigurationSectionOrThrow("slots")
            section.getKeys(false).associate { name ->
                MATERIAL.matchEntire(name) ?: throw ConfigurationValueException(
                    "Value at \"$path\" gives a slot to \"$name\", which is no material; name a Bukkit material, such as iron_sword",
                )
                ShopEntries.keyOf(name) to ShopEntries.slot("$path.slots.$name", section.get(name))
            }
        } else emptyMap()
        id to ShopRaw(id, title, archetypes, entries, remove, prices, slots)
    }

    private fun priceChange(path: String, section: ConfigurationSection): PriceChange {
        val unknown = section.getKeys(false).filter { it != "buy" && it != "sell" }
        if (unknown.isNotEmpty()) {
            throw ConfigurationValueException("Value at \"$path\" names $unknown, which no price has; a price names only buy and sell")
        }
        if (!section.contains("buy") && !section.contains("sell")) {
            throw ConfigurationValueException("Value at \"$path\" changes no price; give buy, sell, or both")
        }
        val buy = if (section.contains("buy")) section.getLongIfPresent("buy", path) else null
        val sell = if (section.contains("sell")) section.getLongIfPresent("sell", path) else null
        if (buy != null && buy <= 0) throw ConfigurationValueException("Value at \"$path\" has a buy of $buy, which is not positive")
        if (sell != null && sell <= 0) throw ConfigurationValueException("Value at \"$path\" has a sell of $sell, which is not positive")
        return PriceChange(buy, sell, section.contains("buy"), section.contains("sell"))
    }

    /** The price under [key], null when it is `none`. YAML's own null cannot say so: Bukkit drops a key whose value is null. */
    private fun ConfigurationSection.getLongIfPresent(key: String, path: String): Long? {
        val raw = get(key) ?: return null
        if (raw == NO_PRICE) return null
        return (raw as? Number)?.toLong()
            ?: throw ConfigurationValueException("Value at \"$path\" has a $key of $raw, which is no whole number or $NO_PRICE")
    }

    /** What a price change names to leave the entry without that price. */
    private const val NO_PRICE = "none"
}
