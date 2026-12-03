package dev.versatia.rpg.items

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.config.CatalogMapper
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

    /** The key under which an item's persistent data holds the values it was made with, `name=value` lines. */
    private val parametersKey = NamespacedKey(plugin, "parameters")

    /** The key under which an item's persistent data holds its own description, JSON lines. */
    private val descriptionKey = NamespacedKey(plugin, "description")

    val all get() = settings.catalog.types

    fun typeOf(item: ItemStack?): ItemType? {
        if (item == null || item.isEmpty) return null
        return item.persistentDataContainer.get(typeKey, PersistentDataType.STRING)?.let(all::get)
    }

    fun canUse(player: Player, item: ItemStack?) = typeOf(item)?.let { requirements.meets(player, it) } ?: true

    fun statsOf(item: ItemStack, type: ItemType): Map<NamespacedKey, Double> = LinkedHashMap(type.stats).also { ItemStatsEvent(item.clone(), type, it).callEvent() }

    /**
     * New items of [type] with its id and the values of its [parameters] in their data, as the listeners of ItemCreateEvent
     * finish them, still without their look.
     */
    fun create(type: ItemType, amount: Int, parameters: Map<String, String> = emptyMap()): ItemStack {
        val most = ItemStack.of(type.material).maxStackSize
        require(amount in 1..most) { "$amount items of ${type.id} make no stack; ${type.material.name.lowercase()} stacks 1 to $most" }
        problemOf(type, parameters)?.let { throw IllegalArgumentException(it.describe(type)) }
        val item = ItemStack.of(type.material, amount)
        item.editPersistentDataContainer { data ->
            data.set(typeKey, PersistentDataType.STRING, type.id)
            if (parameters.isNotEmpty()) data.set(parametersKey, LINES, type.parameters.filter { it in parameters }.map { "$it=${parameters.getValue(it)}" })
        }
        ItemCreateEvent(item, type).callEvent()
        return item
    }

    /** What is wrong with [parameters] for an item of [type], null when nothing. */
    fun problemOf(type: ItemType, parameters: Map<String, String>): ParameterProblem? {
        parameters.keys.firstOrNull { it !in type.parameters }?.let { return ParameterProblem.Unknown(it) }
        type.requiredParameters.firstOrNull { it !in parameters }?.let { return ParameterProblem.Missing(it) }
        parameters.entries.firstOrNull { !CatalogMapper.PARAMETER_VALUE.matches(it.value) }?.let { return ParameterProblem.BadValue(it.key, it.value) }
        return null
    }

    /** The values [item] was made with, by parameter name; on any thread. */
    fun parametersOf(item: ItemStack): Map<String, String> =
        item.persistentDataContainer.get(parametersKey, LINES)?.associate { it.substringBefore('=') to it.substringAfter('=') }.orEmpty()

    /** [template], a model or equipment id of a type, with the parameters it names filled from [item]; null when one is missing. */
    fun idOf(template: String?, item: ItemStack): NamespacedKey? {
        if (template == null) return null
        val values = parametersOf(item)
        if (CatalogMapper.PLACEHOLDER.findAll(template).any { it.groupValues[1] !in values }) return null
        return NamespacedKey.fromString(CatalogMapper.PLACEHOLDER.replace(template) { values.getValue(it.groupValues[1]) })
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

/** What is wrong with the values an item is made with. */
internal sealed interface ParameterProblem {
    /** A parameter the type does not have. */
    data class Unknown(val name: String) : ParameterProblem

    /** A required parameter left out. */
    data class Missing(val name: String) : ParameterProblem

    /** A value that is not 1 to 64 lower-case letters, digits, `_`, `-` or `.`. */
    data class BadValue(val name: String, val value: String) : ParameterProblem

    fun describe(type: ItemType) = when (this) {
        is Unknown -> "${type.id} has no parameter $name (parameters: ${type.parameters.joinToString().ifEmpty { "none" }})"
        is Missing -> "${type.id} needs the parameter $name"
        is BadValue -> "$value is no value of $name; a value is 1 to 64 lower-case letters, digits, _, - or ."
    }
}
