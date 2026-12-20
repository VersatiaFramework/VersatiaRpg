package dev.versatia.rpg.shops.items

import dev.versatia.di.LocalBean
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin

/**
 * The lines a shop adds under an item, kept in the data of the copy its window shows. With VersatiaModule-ItemViews
 * a lore written on an item of VersatiaRpg-Items never reaches the client: the module puts the one Items renders for
 * the player in its place, so the lines go into that lore as a part of it ([ShopLorePart]), read back from the copy.
 * Only copies in a window carry them, never a player's own item.
 */
@LocalBean
internal class ShopLore(plugin: Plugin) {
    private val key = NamespacedKey(plugin, "shop_lore")

    fun write(copy: ItemStack, lines: List<Component>) {
        val serialized = lines.map(GsonComponentSerializer.gson()::serialize)
        copy.editPersistentDataContainer { it.set(key, PersistentDataType.LIST.strings(), serialized) }
    }

    /** The lines written on [item], none for an item no shop window shows. On any thread. */
    fun read(item: ItemStack): List<Component> =
        item.persistentDataContainer.get(key, PersistentDataType.LIST.strings()).orEmpty().map(GsonComponentSerializer.gson()::deserialize)
}
