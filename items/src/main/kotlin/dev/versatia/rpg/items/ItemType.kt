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
    /** The model of the server's resource pack the item shows, null for the one it has. */
    val model: NamespacedKey?,
    /** Where the item gives its stats: HAND, OFF_HAND, HEAD, CHEST, LEGS or FEET. */
    val slot: EquipmentSlot,
    /** What the item adds to each stat in its slot, before the listeners of ItemStatsEvent change it. */
    val stats: Map<NamespacedKey, Double>,
    /** What a player needs to wear or hold the item. */
    val requirements: ItemRequirements,
)

/** The requirements of a type that Items reads itself; the kinds other plugins add are read by them ([Requirement]). */
data class ItemRequirements(
    /** The least experience level, null for any. */
    val level: Int? = null,
    /** The classes of VersatiaRpg-Characters whose characters may use the item, empty for every class. */
    val classes: List<String> = emptyList(),
    /** The least value of stats of VersatiaRpg-Stats' stats.yml, read without what items give. */
    val stats: Map<NamespacedKey, Double> = emptyMap(),
)
