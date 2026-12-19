package dev.versatia.rpg.items

import net.kyori.adventure.text.Component
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin

/**
 * The items of items.yml, a bean VersatiaRpg-Items exposes to the plugins started after it. Server thread only. An item
 * keeps the id of its type in its data, beside the values other plugins write there; its name, lore and model follow
 * items.yml and the messages. docs/items.md tells the rest.
 */
interface Items {
    /** The types of items.yml, by id, in the file's order. */
    val types: Map<String, ItemType>

    /**
     * The values of required parameters an item is made without, by name, from `parameter-defaults` of config.yml; empty
     * on an implementation that predates it, which then makes no item without its required values.
     */
    val parameterDefaults: Map<String, String> get() = emptyMap()

    /**
     * New items of the type [typeId], [amount] of them in one stack, made with the values of the type's `parameters`, such
     * as `mapOf("upgradeLevel" to "8")`, as the listeners of ItemCreateEvent finish them. Throws for a type items.yml does
     * not have, for more than one stack holds, and for a parameter the type lacks, a required one left out that has no default
     * in `parameter-defaults` of config.yml, or a value that is not 1 to 64 lower-case letters, digits, `_`, `-` or `.`. A
     * parameter of [addParameter] is given the same way.
     */
    fun create(typeId: String, amount: Int = 1, parameters: Map<String, String> = emptyMap()): ItemStack

    /** The type of [item], null for an item of no type of items.yml. */
    fun typeOf(item: ItemStack?): ItemType?

    /** The values of its type's parameters [item] was made with, by name (`upgradeLevel` to `8`); empty for none. On any thread. */
    fun parametersOf(item: ItemStack?): Map<String, String>

    /** Whether [player] meets every requirement of the type of [item], so that they may wear and hold it; true for an item of no type. */
    fun canUse(player: Player, item: ItemStack?): Boolean

    /** What [item] gives in its slot: its type's stats as the listeners of ItemStatsEvent change them; none for an item of no type. */
    fun statsOf(item: ItemStack): Map<NamespacedKey, Double>

    /** What [item] multiplies stats by in its slot, as fractions (-0.2 is -20%): its type's `multipliers` as the listeners of ItemStatsEvent change them; none for an item of no type. */
    fun multipliersOf(item: ItemStack): Map<NamespacedKey, Double>

    /** Checks again what [player] wears and holds, and what it gives: after the state a kind of [addRequirement] reads changed for them. */
    fun refresh(player: Player)

    /**
     * Gives [item] a description of its own, [lines] shown in the part `description` below its type's, such as the
     * story of a unique item; no lines take it away. The lines stay in the item's data, so they go wherever it goes.
     */
    fun describe(item: ItemStack, lines: List<Component>)

    /** Adds [part] to the lore of every item, where `lore.order` of config.yml names [id], until [plugin] stops. */
    fun addPart(plugin: Plugin, id: String, part: ItemPart)

    /** Adds [hook] to the name of every item until [plugin] stops; hooks apply in the order they were added. */
    fun addNameHook(plugin: Plugin, hook: ItemNameHook)

    /** Adds [hook], a style around the lore of every item, until [plugin] stops; the scopes of later hooks lie inside earlier ones'. */
    fun addScopeHook(plugin: Plugin, hook: ItemScopeHook)

    /** Adds [hook] to the tooltip style of every item until [plugin] stops; of several hooks giving a style, the one added last wins. */
    fun addTooltipStyleHook(plugin: Plugin, hook: ItemTooltipStyleHook)

    /** Adds [hook] to the model items of a type with a `model` show, until [plugin] stops; hooks apply in the order they were added. */
    fun addModelHook(plugin: Plugin, hook: ItemModelHook)

    /** Adds [hook] to the equipment worn items of a type with an `equipment` show, until [plugin] stops; hooks apply in the order they were added. */
    fun addEquipmentHook(plugin: Plugin, hook: ItemEquipmentHook)

    /** Adds [parameter], which items may be made with under [name] where their type has none of that name, until [plugin] stops. */
    fun addParameter(plugin: Plugin, name: String, parameter: ItemParameter)

    /** Adds [requirement], written under [kind] in the `requires` of items.yml, until [plugin] stops. */
    fun <T : Any> addRequirement(plugin: Plugin, kind: String, requirement: Requirement<T>)
}
