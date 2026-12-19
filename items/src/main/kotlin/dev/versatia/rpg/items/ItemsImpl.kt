package dev.versatia.rpg.items

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.items.lore.ItemLooks
import dev.versatia.rpg.items.lore.LoreExtensions
import dev.versatia.rpg.items.lore.LoreRefresh
import dev.versatia.rpg.items.requirement.Requirements
import dev.versatia.rpg.items.use.ItemUse
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin

/** The [Items] of the server. */
@ExposeSingleton
internal class ItemsImpl(
    private val itemTypes: ItemTypes,
    private val itemSets: ItemSets,
    private val looks: ItemLooks,
    private val use: ItemUse,
    private val extensions: LoreExtensions,
    private val requirements: Requirements,
    private val refresh: LoreRefresh,
) : Items {
    override val types get() = itemTypes.all

    override val parameterDefaults get() = itemTypes.parameterDefaults

    override fun create(typeId: String, amount: Int, parameters: Map<String, String>): ItemStack {
        val type = requireNotNull(types[typeId]) { "items.yml has no type $typeId (types: ${types.keys.joinToString().ifEmpty { "none" }})" }
        val item = itemTypes.create(type, amount, parameters)
        return looks.refreshed(item) ?: item
    }

    /** The sets of items.yml, by id, in the file's order. */
    val sets: Map<String, ItemSet> get() = itemSets.all

    /** Stacks of [type] holding [amount] items in all, made with [parameters], as many as the material stacks to. */
    fun createStacks(type: ItemType, amount: Int, parameters: Map<String, String>): List<ItemStack> {
        val most = ItemStack.of(type.material).maxStackSize
        return (0 until amount step most).map { create(type.id, minOf(most, amount - it), parameters) }
    }

    /** The names of all values an item of [type] may be made with, those other plugins added last. */
    fun parameterNamesOf(type: ItemType) = type.parameters + itemTypes.addedTo(type).keys

    /** The names of all values the items of [set] may be made with, those other plugins added last. */
    fun parameterNamesOf(set: ItemSet) = set.parameters + addedTo(set).keys

    /** The values the parameter [name] a plugin added takes, none for a type's own, which takes any. */
    fun valuesOf(name: String) = extensions.parameters[name]?.values.orEmpty()

    private fun addedTo(set: ItemSet) = set.types.flatMap { itemTypes.addedTo(it).entries }.associate { it.key to it.value }.filterKeys { it !in set.parameters }

    /** Stacks of every type of [set] holding [amount] of its items each, the values of [parameters] going to each type that takes them. */
    fun createStacks(set: ItemSet, amount: Int, parameters: Map<String, String>): List<ItemStack> {
        problemOf(set, parameters)?.let { throw IllegalArgumentException(it.describe(set.id, parameterNamesOf(set))) }
        return set.types.flatMap { createStacks(it, amount, set.parametersFor(it, parameters, itemTypes.addedTo(it).keys)) }
    }

    /** What is wrong with [parameters] for an item of [type], null when nothing. */
    fun problemOf(type: ItemType, parameters: Map<String, String>) = itemTypes.problemOf(type, parameters)

    /** What is wrong with [parameters] for the items of [set], null when nothing. */
    fun problemOf(set: ItemSet, parameters: Map<String, String>) =
        set.problemOf(itemTypes.withDefaults(set.requiredParameters, parameters), addedTo(set).mapValues { it.value.values })

    override fun typeOf(item: ItemStack?) = itemTypes.typeOf(item)

    override fun parametersOf(item: ItemStack?) = item?.let(itemTypes::parametersOf).orEmpty()

    override fun canUse(player: Player, item: ItemStack?) = itemTypes.canUse(player, item)

    override fun statsOf(item: ItemStack) = itemTypes.typeOf(item)?.let { itemTypes.statsOf(item, it).add }.orEmpty()

    override fun multipliersOf(item: ItemStack) = itemTypes.typeOf(item)?.let { itemTypes.statsOf(item, it).multipliers }.orEmpty()

    override fun refresh(player: Player) = use.recheck(player)

    override fun describe(item: ItemStack, lines: List<Component>) {
        itemTypes.describe(item, lines)
    }

    override fun addPart(plugin: Plugin, id: String, part: ItemPart) {
        extensions.addPart(plugin, id, part)
        refresh.refreshOnline()
    }

    override fun addNameHook(plugin: Plugin, hook: ItemNameHook) {
        extensions.addNameHook(plugin, hook)
        refresh.refreshOnline()
    }

    override fun addScopeHook(plugin: Plugin, hook: ItemScopeHook) {
        extensions.addScopeHook(plugin, hook)
        refresh.refreshOnline()
    }

    override fun addTooltipStyleHook(plugin: Plugin, hook: ItemTooltipStyleHook) {
        extensions.addTooltipStyleHook(plugin, hook)
        refresh.refreshOnline()
    }

    override fun addModelHook(plugin: Plugin, hook: ItemModelHook) {
        extensions.addModelHook(plugin, hook)
        refresh.refreshOnline()
    }

    override fun addEquipmentHook(plugin: Plugin, hook: ItemEquipmentHook) {
        extensions.addEquipmentHook(plugin, hook)
        refresh.refreshOnline()
    }

    override fun addParameter(plugin: Plugin, name: String, parameter: ItemParameter) = extensions.addParameter(plugin, name, parameter)

    override fun <T : Any> addRequirement(plugin: Plugin, kind: String, requirement: Requirement<T>) {
        requirements.add(plugin, kind, requirement)
        refresh.refreshOnline()
    }
}
