package dev.versatia.rpg.shops.items

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.ItemPart
import dev.versatia.rpg.items.Items
import dev.versatia.rpg.items.LoreView
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin

/** The part `shop` of the lore of items: what [ShopLore] holds. It shows where `lore.order` of Items' config.yml names it. */
@ConditionalOnPlugin("VersatiaRpg-Items")
@LocalBean
internal class ShopLorePart(private val items: Items, private val plugin: Plugin, private val lore: ShopLore) : ItemPart {
    override fun lines(item: ItemStack, view: LoreView) = lore.read(item)

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = items.addPart(plugin, ID, this)

    companion object {
        const val ID = "shop"
    }
}
