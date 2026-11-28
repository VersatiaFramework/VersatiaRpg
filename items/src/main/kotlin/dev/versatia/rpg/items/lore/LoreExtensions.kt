package dev.versatia.rpg.items.lore

import dev.versatia.di.LocalBean
import dev.versatia.rpg.items.ItemNameHook
import dev.versatia.rpg.items.ItemPart
import dev.versatia.rpg.items.ItemScopeHook
import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.LoreOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import org.bukkit.plugin.Plugin

/** What a plugin added, kept until it stops. */
internal class Added<T>(val plugin: Plugin, val value: T)

/**
 * The parts, name hooks and scope hooks other plugins add to items, each until its plugin stops. Added and dropped on
 * the server thread, read on any while VersatiaModule-ItemViews renders a lore.
 */
@LocalBean
internal class LoreExtensions {
    private val parts = ConcurrentHashMap<String, Added<ItemPart>>()
    private val names = CopyOnWriteArrayList<Added<ItemNameHook>>()
    private val scopes = CopyOnWriteArrayList<Added<ItemScopeHook>>()

    val nameHooks get() = names.map { it.value }

    val scopeHooks get() = scopes.map { it.value }

    fun part(id: String) = parts[id]?.value

    fun addPart(plugin: Plugin, id: String, part: ItemPart) {
        require(CatalogMapper.ID.matches(id)) { "\"$id\" is not a part id; a part id is 1 to 64 lower-case letters, digits, _ or -, such as tier" }
        require(id !in LoreOrder.OWN) { "$id is a name of VersatiaRpg-Items itself in lore.order; give your part another id" }
        parts[id]?.let { require(it.plugin == plugin) { "The part $id is already added by ${it.plugin.name}" } }
        parts[id] = Added(plugin, part)
    }

    fun addNameHook(plugin: Plugin, hook: ItemNameHook) {
        names += Added(plugin, hook)
    }

    fun addScopeHook(plugin: Plugin, hook: ItemScopeHook) {
        scopes += Added(plugin, hook)
    }

    /** Drops what [plugin] added; true when it had added anything. */
    fun removeAllOf(plugin: Plugin) = parts.values.removeIf { it.plugin == plugin } or names.removeIf { it.plugin == plugin } or scopes.removeIf { it.plugin == plugin }
}
