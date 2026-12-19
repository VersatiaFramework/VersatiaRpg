package dev.versatia.rpg.shops.items

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.items.Items
import org.bukkit.inventory.ItemStack

/**
 * What shops need of VersatiaRpg-Items for entries naming one of its items: a bean with that plugin on the server,
 * [NoItems] without it, so the shops still open and the entries of items say why they cannot. Server thread only.
 */
internal interface ItemsLink {
    /** Why an entry of [typeId] made with [parameters] cannot trade here, null when it can. */
    fun problemOf(typeId: String, parameters: Map<String, String>): String?

    /** One item of [typeId] made with [parameters], as VersatiaRpg-Items makes it; [problemOf] must be null for them. */
    fun create(typeId: String, parameters: Map<String, String>): ItemStack

    /** The type id of [item], null for an item of no type of items.yml. */
    fun typeIdOf(item: ItemStack): String?

    /** The values [item] was made with, by parameter name; empty for none. */
    fun parametersOf(item: ItemStack): Map<String, String>
}

/** Without VersatiaRpg-Items on the server: no item is of any type, and no entry of an item trades. */
internal object NoItems : ItemsLink {
    override fun problemOf(typeId: String, parameters: Map<String, String>) = "VersatiaRpg-Items is not on the server"

    override fun create(typeId: String, parameters: Map<String, String>): ItemStack =
        error("VersatiaRpg-Items is not on the server, so it makes no $typeId")

    override fun typeIdOf(item: ItemStack): String? = null

    override fun parametersOf(item: ItemStack): Map<String, String> = emptyMap()
}

@ConditionalOnPlugin("VersatiaRpg-Items")
@LocalBean
internal class ItemsBridge(private val items: Items) : ItemsLink {
    override fun problemOf(typeId: String, parameters: Map<String, String>): String? {
        val type = items.types[typeId] ?: return "$typeId is no type of items.yml"
        val known = type.requiredParameters + type.optionalParameters
        val unknown = parameters.keys - known.toSet()
        if (unknown.isNotEmpty()) return "$typeId takes no parameter $unknown"
        // A required parameter with a default in parameter-defaults of config.yml is not missing: the item is made with it
        val missing = type.requiredParameters - parameters.keys - items.parameterDefaults.keys
        if (missing.isNotEmpty()) return "$typeId needs the parameters $missing"
        return null
    }

    override fun create(typeId: String, parameters: Map<String, String>): ItemStack = items.create(typeId, 1, parameters)

    override fun typeIdOf(item: ItemStack): String? = items.typeOf(item)?.id

    override fun parametersOf(item: ItemStack): Map<String, String> = items.parametersOf(item)
}
