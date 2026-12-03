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
    private val looks: ItemLooks,
    private val use: ItemUse,
    private val extensions: LoreExtensions,
    private val requirements: Requirements,
    private val refresh: LoreRefresh,
) : Items {
    override val types get() = itemTypes.all

    override fun create(typeId: String, amount: Int, parameters: Map<String, String>): ItemStack {
        val type = requireNotNull(types[typeId]) { "items.yml has no type $typeId (types: ${types.keys.joinToString().ifEmpty { "none" }})" }
        val item = itemTypes.create(type, amount, parameters)
        return looks.refreshed(item) ?: item
    }

    /** What is wrong with [parameters] for an item of [type], null when nothing. */
    fun problemOf(type: ItemType, parameters: Map<String, String>) = itemTypes.problemOf(type, parameters)

    override fun typeOf(item: ItemStack?) = itemTypes.typeOf(item)

    override fun parametersOf(item: ItemStack?) = item?.let(itemTypes::parametersOf).orEmpty()

    override fun canUse(player: Player, item: ItemStack?) = itemTypes.canUse(player, item)

    override fun statsOf(item: ItemStack) = itemTypes.typeOf(item)?.let { itemTypes.statsOf(item, it) }.orEmpty()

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

    override fun <T : Any> addRequirement(plugin: Plugin, kind: String, requirement: Requirement<T>) {
        requirements.add(plugin, kind, requirement)
        refresh.refreshOnline()
    }
}
