package dev.versatia.rpg.items.config

import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.rpg.items.ItemRequirements
import dev.versatia.rpg.items.ItemType
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getBooleanOrNull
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

/** items.yml of the data folder, the types of items, and the defaults of their parameters in config.yml, read at start and at every reload. See docs/items.md. */
@LocalBean
internal class ItemSettings {
    @Value("items", file = FILE, mapper = CatalogMapper::class)
    var catalog = Catalog.EMPTY

    @Value("sets", file = FILE, mapper = SetsMapper::class)
    var sets: Map<String, List<String>> = emptyMap()

    /** The values of required parameters an item is made without, by parameter name. */
    @Value("parameter-defaults", mapper = ParameterDefaultsMapper::class)
    var parameterDefaults: Map<String, String> = emptyMap()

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

/** `parameter-defaults`: per parameter name, the value of a required parameter left out, such as `upgradeLevel: 0`. */
internal object ParameterDefaultsMapper : SectionMapper<Map<String, String>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { name ->
        val value = section.get(name).toString()
        if (!CatalogMapper.PARAMETER_VALUE.matches(value)) {
            throw ConfigurationValueException("Value at \"${section.pathOf(name)}\" is \"$value\", which is no value of a parameter; write 1 to 64 lower-case letters, digits, _, - or ., such as 0")
        }
        value
    }
}

/** `sets`: per set id, the ids of the types it gives together, such as `set_mage: [mage_helmet, mage_chestplate]`. */
internal object SetsMapper : SectionMapper<Map<String, List<String>>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { id ->
        if (!CatalogMapper.ID.matches(id)) {
            throw ConfigurationValueException(
                "Value at \"${section.pathOf(id)}\" is under $id, which is not a set id; a set id is 1 to 64 lower-case letters, digits, _ or -, such as set_mage",
            )
        }
        val types = section.getStringListOrNull(id).orEmpty()
        if (types.isEmpty()) {
            throw ConfigurationValueException("Value at \"${section.pathOf(id)}\" lists no type; a set is a list of type ids, such as [mage_helmet, mage_chestplate]")
        }
        types.firstOrNull { !CatalogMapper.ID.matches(it) }?.let {
            throw ConfigurationValueException("Value at \"${section.pathOf(id)}\" holds \"$it\", which is not a type id; a type id is 1 to 64 lower-case letters, digits, _ or -")
        }
        types
    }
}

/** `items`: per type id, its `material`, optional `model`, `equipment`, `slot` and `attack-range`, its `stats`, `requires` and `parameters`. */
internal object CatalogMapper : SectionMapper<Catalog>() {
    /** A type id, and the id of a class or of a part of the lore. */
    val ID = Regex("[a-z0-9_-]{1,64}")

    /** The slots a type may give its stats in. */
    val SLOTS = listOf(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

    /** A parameter's name in `parameters.required` or `parameters.optional` of a type. */
    val PARAMETER = Regex("[A-Za-z][A-Za-z0-9_-]{0,63}")

    /** The lists of `parameters` of a type. */
    val PARAMETER_LISTS = listOf("required", "optional")

    /** A value of a parameter an item is made with: it may fill a model or equipment id, so it is written like one's path. */
    val PARAMETER_VALUE = Regex("[a-z0-9_.-]{1,64}")

    /** A parameter named in a model or equipment id. */
    val PLACEHOLDER = Regex("\\{([^}]*)}")

    /** The slots an item is worn in, on the body. */
    val WORN = setOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)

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
            val (requiredParameters, optionalParameters) = parametersOf(type)
            val parameters = requiredParameters + optionalParameters
            val model = templateOf(type, "model", parameters)
            val stats = amountsOf(type, "stats")
            val multipliers = amountsOf(type, "multipliers")
            val required = if (type.contains("requires")) type.getConfigurationSectionOrThrow("requires") else null
            val requirements = requirementsOf(required)
            val slot = slotOf(type, material)
            val droppable = type.getBooleanOrNull("droppable") ?: true
            val tradeable = type.getBooleanOrNull("tradeable") ?: true
            types[id] = ItemType(id, material, model, equipmentOf(type, slot, parameters), slot, stats, requirements, requiredParameters, optionalParameters, droppable, tradeable, multipliers, attackRangeOf(type, slot))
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

    /** `parameters`: the names of the values every item of [type] is made with (`required`) and may be made with (`optional`). */
    private fun parametersOf(type: ConfigurationSection): Pair<List<String>, List<String>> {
        if (!type.contains("parameters")) return emptyList<String>() to emptyList()
        val parameters = type.getConfigurationSectionOrThrow("parameters")
        parameters.getKeys(false).firstOrNull { it !in PARAMETER_LISTS }?.let {
            throw ConfigurationValueException("Value at \"${parameters.pathOf(it)}\" is no list of parameters; parameters holds required and optional, such as required: [upgradeLevel]")
        }
        val (required, optional) = PARAMETER_LISTS.map { list ->
            parameters.getStringListOrNull(list).orEmpty().onEach { name ->
                if (!PARAMETER.matches(name)) {
                    throw ConfigurationValueException("Value at \"${parameters.pathOf(list)}\" holds $name, which is not a parameter name; a parameter name is a letter, then up to 63 letters, digits, _ or -, such as upgradeLevel")
                }
            }
        }
        (required + optional).groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
            throw ConfigurationValueException("Value at \"${type.pathOf("parameters")}\" names ${it.key} twice; a parameter is either required or optional")
        }
        return required to optional
    }

    /** The id under [key] of [type], a model or an equipment of the resource pack, which may name [parameters] as `{name}`. */
    private fun templateOf(type: ConfigurationSection, key: String, parameters: List<String>) = type.getStringOrNull(key)?.also { id ->
        PLACEHOLDER.findAll(id).map { it.groupValues[1] }.firstOrNull { it !in parameters }?.let {
            throw ConfigurationValueException(
                "Value at \"${type.pathOf(key)}\" is $id, whose {$it} is no parameter of the type; parameters: ${parameters.joinToString().ifEmpty { "none" }}",
            )
        }
        NamespacedKey.fromString(PLACEHOLDER.replace(id, "0"))
            ?: throw ConfigurationValueException("Value at \"${type.pathOf(key)}\" is $id, which is not a $key id; a $key id is namespace:path, such as rpg:short_sword")
    }

    private fun equipmentOf(type: ConfigurationSection, slot: EquipmentSlot, parameters: List<String>) = templateOf(type, "equipment", parameters)?.also {
        if (slot !in WORN) {
            throw ConfigurationValueException("Value at \"${type.pathOf("equipment")}\" is $it, but the type's slot is ${slot.name.lowercase()}; equipment shows on the body, so the slot is head, chest, legs or feet")
        }
    }

    private fun attackRangeOf(type: ConfigurationSection, slot: EquipmentSlot): ClosedFloatingPointRange<Double>? {
        if (!type.contains("attack-range")) return null
        val range = type.getConfigurationSectionOrThrow("attack-range")
        val min = range.getDoubleOrThrow("min")
        val max = range.getDoubleOrThrow("max")
        if (min < 0 || max < min || max > FURTHEST) {
            throw ConfigurationValueException("Value at \"${type.pathOf("attack-range")}\" is $min to $max blocks; write min and max from 0 to ${FURTHEST.toInt()}, min no more than max, such as {min: 2, max: 4.5}")
        }
        if (slot != EquipmentSlot.HAND) {
            throw ConfigurationValueException("Value at \"${type.pathOf("attack-range")}\" is set, but the type's slot is ${slot.name.lowercase()}; only an item attacked with in the main hand has a range")
        }
        return min..max
    }

    /** The furthest vanilla lets an item reach. */
    private const val FURTHEST = 64.0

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
