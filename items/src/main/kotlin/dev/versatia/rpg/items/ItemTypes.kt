package dev.versatia.rpg.items

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.event.ItemCreateEvent
import dev.versatia.rpg.items.event.ItemStatsEvent
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.rpg.items.stats.NoStats
import dev.versatia.rpg.items.stats.StatsLink
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/** The types of items.yml as items carry them: the type of an item, what it gives, whether a player may use it, new items. */
@LocalBean
internal class ItemTypes(
    plugin: ItemsPlugin,
    private val settings: ItemSettings,
    private val requirements: Requirements,
    private val stats: StatsLink = NoStats,
) {
    /** The key under which an item's persistent data holds the id of its type. */
    val typeKey = NamespacedKey(plugin, "type")

    /** The key under which an item's persistent data holds its own description, JSON lines. */
    private val descriptionKey = NamespacedKey(plugin, "description")

    val all get() = settings.catalog.types

    fun typeOf(item: ItemStack?): ItemType? {
        if (item == null || item.isEmpty) return null
        return item.persistentDataContainer.get(typeKey, PersistentDataType.STRING)?.let(all::get)
    }

    fun canUse(player: Player, item: ItemStack?) = typeOf(item)?.let { requirements.meets(player, it) } ?: true

    fun statsOf(item: ItemStack, type: ItemType): Map<NamespacedKey, Double> = LinkedHashMap(type.stats).also { ItemStatsEvent(item.clone(), type, it).callEvent() }

    /** New items of [type] with its id in their data, as the listeners of ItemCreateEvent finish them, still without their look. */
    fun create(type: ItemType, amount: Int): ItemStack {
        val most = ItemStack.of(type.material).maxStackSize
        require(amount in 1..most) { "$amount items of ${type.id} make no stack; ${type.material.name.lowercase()} stacks 1 to $most" }
        val item = ItemStack.of(type.material, amount)
        item.editPersistentDataContainer { it.set(typeKey, PersistentDataType.STRING, type.id) }
        ItemCreateEvent(item, type).callEvent()
        return item
    }

    /** Gives [item] a description of its own, [lines]; none takes it away. */
    fun describe(item: ItemStack, lines: List<Component>) = item.editPersistentDataContainer { data ->
        if (lines.isEmpty()) data.remove(descriptionKey) else data.set(descriptionKey, LINES, lines.map(json::serialize))
    }

    /** The description [item] has of its own, below its type's; on any thread. */
    fun descriptionOf(item: ItemStack): List<Component> = item.persistentDataContainer.get(descriptionKey, LINES)?.map(json::deserialize).orEmpty()

    /** The stats a type gives must be those of VersatiaRpg-Stats, so that a mistake fails the start or the reload. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkStats() {
        for (type in all.values.filter { it.stats.isNotEmpty() }) {
            check(stats.onServer) { "items.yml: ${type.id} gives stats, which needs VersatiaRpg-Stats on the server" }
            val unknown = type.stats.keys.filter { !stats.knows(it) }
            check(unknown.isEmpty()) { "items.yml: ${type.id} gives $unknown, which are neither vanilla attributes nor stats of the stats.yml of VersatiaRpg-Stats" }
        }
    }

    private companion object {
        val LINES = PersistentDataType.LIST.strings()
        val json = GsonComponentSerializer.gson()
    }
}
