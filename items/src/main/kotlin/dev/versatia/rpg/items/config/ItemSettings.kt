package dev.versatia.rpg.items.config

import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.rpg.items.ItemRequirements
import dev.versatia.rpg.items.ItemType
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.getDoubleOrThrow
import dev.versatia.util.config.getIntOrNull
import dev.versatia.util.config.getStringListOrNull
import dev.versatia.util.config.getStringOrNull
import dev.versatia.util.config.getStringOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.inventory.EquipmentSlot

/** items.yml of the data folder, read at start and at every reload: the types of items. See docs/items.md. */
@LocalBean
internal class ItemSettings {
    @Value("items", file = FILE, mapper = CatalogMapper::class)
    var catalog = Catalog.EMPTY

    companion object {
        const val FILE = "items.yml"
    }
}

/** The types of items.yml and, for each type that has one, its `requires`, which the kinds of other plugins read. */
internal class Catalog(val types: Map<String, ItemType>, val requires: Map<String, ConfigurationSection>) {
    /** The kinds of requirement of other plugins [type] names, in the file's order. */
    fun otherKindsOf(type: ItemType) = requires[type.id]?.getKeys(false).orEmpty().filter { it !in BUILT_IN_KINDS }

    companion object {
        val EMPTY = Catalog(emptyMap(), emptyMap())

        /** The kinds of requirement Items reads itself. */
        val BUILT_IN_KINDS = setOf("level", "classes", "stats")
    }
}

/** `items`: per type id, its `material`, optional `model` and `slot`, and its `stats` and `requires`. */
internal object CatalogMapper : SectionMapper<Catalog>() {
    /** A type id, and the id of a class or of a part of the lore. */
    val ID = Regex("[a-z0-9_-]{1,64}")

    /** The slots a type may give its stats in. */
    val SLOTS = listOf(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

    override fun map(section: ConfigurationSection): Catalog {
        val types = LinkedHashMap<String, ItemType>()
        val requires = HashMap<String, ConfigurationSection>()
        for (id in section.getKeys(false)) {
            if (!ID.matches(id)) {
                throw ConfigurationValueException(
                    "Value at \"${section.pathOf(id)}\" is under $id, which is not a type id; a type id is 1 to 64 lower-case letters, digits, _ or -, such as short_sword",
                )
            }
            val type = section.getConfigurationSectionOrThrow(id)
            val material = materialOf(type)
            val model = modelOf(type)
            val stats = amountsOf(type, "stats")
            val required = if (type.contains("requires")) type.getConfigurationSectionOrThrow("requires") else null
            val requirements = requirementsOf(required)
            types[id] = ItemType(id, material, model, slotOf(type, material), stats, requirements)
            if (required != null) requires[id] = required
        }
        return Catalog(types, requires)
    }

    private fun materialOf(type: ConfigurationSection): Material {
        val name = type.getStringOrThrow("material")
        val material = Material.matchMaterial(name)
        if (material == null || material.isAir || !material.isItem) {
            throw ConfigurationValueException("Value at \"${type.pathOf("material")}\" is $name, which is no item; write the id of a Minecraft item, such as iron_sword")
        }
        return material
    }

    private fun modelOf(type: ConfigurationSection) = type.getStringOrNull("model")?.let { model ->
        NamespacedKey.fromString(model)
            ?: throw ConfigurationValueException("Value at \"${type.pathOf("model")}\" is $model, which is not a model id; a model id is namespace:path, such as rpg:short_sword")
    }

    private fun slotOf(type: ConfigurationSection, material: Material): EquipmentSlot {
        val name = type.getStringOrNull("slot") ?: return material.equipmentSlot.takeIf { it in SLOTS } ?: EquipmentSlot.HAND
        return SLOTS.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: throw ConfigurationValueException("Value at \"${type.pathOf("slot")}\" is $name, which is not a slot; write hand, off_hand, head, chest, legs or feet")
    }

    private fun requirementsOf(requires: ConfigurationSection?): ItemRequirements {
        if (requires == null) return ItemRequirements()
        val level = requires.getIntOrNull("level")
        if (level != null && level < 0) throw ConfigurationValueException("Value at \"${requires.pathOf("level")}\" is $level; a level is 0 or more")
        val classes = requires.getStringListOrNull("classes").orEmpty()
        classes.firstOrNull { !ID.matches(it) }?.let {
            throw ConfigurationValueException("Value at \"${requires.pathOf("classes")}\" holds \"$it\"; a class id is 1 to 64 lower-case letters, digits, _ or -")
        }
        return ItemRequirements(level, classes, amountsOf(requires, "stats"))
    }

    /** The stat ids under [key] of [section] with their amounts, none when the key is missing. */
    private fun amountsOf(section: ConfigurationSection, key: String): Map<NamespacedKey, Double> {
        if (!section.contains(key)) return emptyMap()
        val stats = section.getConfigurationSectionOrThrow(key)
        return stats.getKeys(false).associate { id ->
            val stat = NamespacedKey.fromString(id)
                ?: throw ConfigurationValueException(
                    "Value at \"${stats.pathOf(id)}\" is under $id, which is not a stat id; a stat id is namespace:name, such as minecraft:attack_damage or rpg:critical_chance",
                )
            stat to stats.getDoubleOrThrow(id)
        }
    }
}
