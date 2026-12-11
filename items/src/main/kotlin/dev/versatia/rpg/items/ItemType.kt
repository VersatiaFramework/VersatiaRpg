package dev.versatia.rpg.items

import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.inventory.EquipmentSlot

/**
 * A type of items.yml: what every item of it is, gives and requires. Stats are named by the ids of VersatiaRpg-Stats, a
 * vanilla attribute (`minecraft:attack_damage`) or a stat of its stats.yml (`rpg:critical_chance`).
 */
data class ItemType(
    /** The id in items.yml, such as `short_sword`. */
    val id: String,
    val material: Material,
    /**
     * The model of the server's resource pack the item shows, `namespace:path` with `{parameter}`s of [parameters] filled from
     * the item's values; null for the one its material has.
     */
    val model: String?,
    /** The equipment of the server's resource pack a worn item shows on the body, like [model]; null for its material's own. */
    val equipment: String?,
    /** Where the item gives its stats: HAND, OFF_HAND, HEAD, CHEST, LEGS or FEET. */
    val slot: EquipmentSlot,
    /** What the item adds to each stat in its slot, before the listeners of ItemStatsEvent change it. */
    val stats: Map<NamespacedKey, Double>,
    /** What a player needs to wear or hold the item. */
    val requirements: ItemRequirements,
    /** The names of the values every item of the type is made with, such as `upgradeLevel`. */
    val requiredParameters: List<String> = emptyList(),
    /** The names of the values an item of the type may be made with. */
    val optionalParameters: List<String> = emptyList(),
    /** Whether a player may drop the items; an item that may not be dropped stays in the inventory when they die. */
    val droppable: Boolean = true,
    /** Whether a player may trade the items, with a villager or, with VersatiaTrade, with another player. */
    val tradeable: Boolean = true,
    /**
     * What the item multiplies each stat in its slot by, before the listeners of ItemStatsEvent change it: a fraction, so
     * -0.2 is -20%. A stat's multipliers of all items multiply together and the product multiplies the stat after
     * everything the items add.
     */
    val multipliers: Map<NamespacedKey, Double> = emptyMap(),
    /**
     * The distances in blocks, from the eyes, an attack with the item in the main hand reaches, such as `2.0..4.5` of a
     * long weapon that cannot strike what stands closer; null for what its material has.
     */
    val attackRange: ClosedFloatingPointRange<Double>? = null,
) {
    /** The names of all values an item of the type may be made with, the required ones first. */
    val parameters get() = requiredParameters + optionalParameters
}

/** The requirements of a type that Items reads itself; the kinds other plugins add are read by them ([Requirement]). */
data class ItemRequirements(
    /** The least experience level, null for any. */
    val level: Int? = null,
    /** The classes of VersatiaRpg-Characters whose characters may use the item, empty for every class. */
    val classes: List<String> = emptyList(),
    /** The least value of stats of VersatiaRpg-Stats' stats.yml, read without what items give. */
    val stats: Map<NamespacedKey, Double> = emptyMap(),
)
