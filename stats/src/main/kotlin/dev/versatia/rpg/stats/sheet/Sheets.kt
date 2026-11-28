package dev.versatia.rpg.stats.sheet

import dev.versatia.rpg.stats.Contribution
import dev.versatia.rpg.stats.Stat
import dev.versatia.rpg.stats.config.StatDefinition
import dev.versatia.rpg.stats.event.StatChange
import dev.versatia.rpg.stats.event.StatsChangedEvent
import java.util.UUID
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.attribute.AttributeModifier.Operation
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

/** What one source gives one stat: the sum of what it adds, the sum of its fractions, the product of its total factors. */
internal data class Amounts(val add: Double = 0.0, val multiply: Double = 0.0, val totalFactor: Double = 1.0) {
    /** The amount of vanilla's modifier of [operation] that has the same effect. */
    fun of(operation: Operation) = when (operation) {
        Operation.ADD_NUMBER -> add
        Operation.ADD_SCALAR -> multiply
        Operation.MULTIPLY_SCALAR_1 -> totalFactor - 1
    }
}

/** A stat of stats.yml summed up as vanilla sums an attribute: (default + adds) × (1 + fractions) × total factors, within min and max. */
internal fun StatDefinition.sum(parts: Collection<Amounts>) =
    ((default + parts.sumOf { it.add }) * (1 + parts.sumOf { it.multiply }) * parts.fold(1.0) { product, it -> product * it.totalFactor })
        .coerceIn(min, max)

/** An attribute's value from [base] and [modifiers] as vanilla sums it up, before keeping it within the attribute's range. */
internal fun vanillaValue(base: Double, modifiers: Collection<AttributeModifier>): Double {
    val added = base + modifiers.filter { it.operation == Operation.ADD_NUMBER }.sumOf { it.amount }
    val scaled = added + added * modifiers.filter { it.operation == Operation.ADD_SCALAR }.sumOf { it.amount }
    return modifiers.filter { it.operation == Operation.MULTIPLY_SCALAR_1 }.fold(scaled) { value, it -> value * (1 + it.amount) }
}

/** The [Contribution] a source's block builds; [known] tells the stats it may name. */
internal class PartBuilder(private val known: (Stat) -> Boolean, private val defined: () -> Collection<Stat>) : Contribution {
    val amounts = LinkedHashMap<Stat, Amounts>()

    override fun add(stat: Stat, amount: Double) = change(stat, amount) { it.copy(add = it.add + amount) }

    override fun multiply(stat: Stat, fraction: Double) = change(stat, fraction) { it.copy(multiply = it.multiply + fraction) }

    override fun multiplyTotal(stat: Stat, fraction: Double) = change(stat, fraction) { it.copy(totalFactor = it.totalFactor * (1 + fraction)) }

    private fun change(stat: Stat, number: Double, change: (Amounts) -> Amounts) {
        require(known(stat)) { "$stat is neither a vanilla attribute nor a stat of stats.yml (stats.yml: ${defined().joinToString().ifEmpty { "none" }})" }
        require(number.isFinite()) { "$stat was given $number; a part takes finite numbers only" }
        amounts[stat] = change(amounts[stat] ?: Amounts())
    }
}

/**
 * The parts sources give living entities, summed up: a stat of stats.yml from [definitions], a vanilla attribute by
 * transient modifiers, one per source and operation, so that vanilla gives the effect and nothing goes into a save.
 * Server thread only.
 */
internal open class Sheets(private val plugin: Plugin, private val definitions: () -> Map<Stat, StatDefinition>) {
    private val parts = HashMap<UUID, MutableMap<String, Map<Stat, Amounts>>>()

    /** The health each player lost as they joined, clamped to the maximum without parts; given back as the parts come. */
    private val lostHealth = HashMap<UUID, Double>()

    fun knows(stat: Stat) = stat.attribute != null || stat in definitions()

    fun partsOf(entity: LivingEntity): Map<String, Map<Stat, Amounts>> = parts[entity.uniqueId].orEmpty()

    /** The ids of the living entities some source gives a part. */
    val withParts: Set<UUID> get() = parts.keys

    /** Tells who listens how the stats of stats.yml changed on [entity] as their definitions went from [before] to the current ones. */
    fun redefined(entity: LivingEntity, before: Map<Stat, StatDefinition>) {
        val now = definitions()
        val parts = partsOf(entity).values
        val changes = (before.keys + now.keys).mapNotNull { stat ->
            val amounts = parts.mapNotNull { it[stat] }
            val was = before[stat]?.sum(amounts) ?: 0.0
            val value = now[stat]?.sum(amounts) ?: 0.0
            if (value != was) stat to StatChange(was, value) else null
        }.toMap()
        if (changes.isNotEmpty()) StatsChangedEvent(entity, changes).callEvent()
    }

    /** The value of [stat] on [entity], the parts of the sources [without] left out. */
    fun value(entity: LivingEntity, stat: Stat, without: Set<String> = emptySet()): Double {
        val parts = partsOf(entity)
        val attribute = stat.attribute
        if (attribute != null) {
            val instance = entity.getAttribute(attribute) ?: return 0.0
            val left = without.filter { parts[it]?.containsKey(stat) == true }
            if (left.isEmpty()) return instance.value
            val dropped = left.flatMap { source -> Operation.entries.map { keyOf(source, it) } }.toSet()
            return vanillaValue(instance.baseValue, instance.modifiers.filter { it.key !in dropped })
        }
        val definition = definitions()[stat] ?: return 0.0
        return definition.sum(parts.filterKeys { it !in without }.values.mapNotNull { it[stat] })
    }

    /** Replaces the part of [source] on [entity] with [amounts], none removing it, then tells who listens what changed. */
    fun contribute(entity: LivingEntity, source: String, amounts: Map<Stat, Amounts>) {
        require(SOURCE.matches(source)) { "\"$source\" is not a source; a source is 1 to 64 lower-case letters, digits, _ or -, such as items" }
        val touched = partsOf(entity)[source].orEmpty().keys + amounts.keys
        if (touched.isEmpty()) return
        val before = touched.associateWith { value(entity, it) }
        if (amounts.isEmpty()) {
            parts[entity.uniqueId]?.let { own ->
                own.remove(source)
                if (own.isEmpty()) parts.remove(entity.uniqueId)
            }
        } else {
            parts.getOrPut(entity.uniqueId) { HashMap() }[source] = amounts
        }
        for (stat in touched) stat.attribute?.let { modify(entity, it, source, amounts[stat]) }
        if (entity is Player && touched.any { it.attribute == Attribute.MAX_HEALTH }) giveBackHealth(entity)
        val changes = touched.mapNotNull { stat ->
            val now = value(entity, stat)
            val was = before.getValue(stat)
            if (now != was) stat to StatChange(was, now) else null
        }.toMap()
        if (changes.isNotEmpty()) StatsChangedEvent(entity, changes).callEvent()
    }

    /** Puts the modifiers of every part on [entity] again, after vanilla dropped them (a player's respawn). */
    fun reapply(entity: LivingEntity) {
        for ((source, amounts) in partsOf(entity)) for ((stat, amount) in amounts) stat.attribute?.let { modify(entity, it, source, amount) }
    }

    /** Drops the parts of [entity], which left the world or the server. */
    fun forget(entity: LivingEntity) {
        parts.remove(entity.uniqueId)
        lostHealth.remove(entity.uniqueId)
    }

    /** [player] joined with [lost] health less than they left with, to be given back as the parts raise their maximum. */
    fun owe(player: Player, lost: Double) {
        lostHealth[player.uniqueId] = lost
    }

    /** Gives up giving [player] back their health, the moment of their join being over. */
    fun forgive(player: Player) {
        lostHealth.remove(player.uniqueId)
    }

    private fun giveBackHealth(player: Player) {
        val lost = lostHealth[player.uniqueId] ?: return
        val given = lost.coerceAtMost(maxHealthOf(player) - player.health)
        if (given <= 0) return
        player.health += given
        if (lost - given <= 0) lostHealth.remove(player.uniqueId) else lostHealth[player.uniqueId] = lost - given
    }

    private fun modify(entity: LivingEntity, attribute: Attribute, source: String, amounts: Amounts?) {
        val instance = entity.getAttribute(attribute) ?: return
        for (operation in Operation.entries) {
            val key = keyOf(source, operation)
            instance.removeModifier(key)
            val amount = amounts?.of(operation) ?: 0.0
            if (amount != 0.0) instance.addTransientModifier(AttributeModifier(key, amount, operation))
        }
    }

    private fun keyOf(source: String, operation: Operation) = NamespacedKey(plugin, "$source/${operation.name.lowercase()}")

    companion object {
        private val SOURCE = Regex("[a-z0-9_-]{1,64}")

        fun maxHealthOf(entity: LivingEntity) = entity.getAttribute(Attribute.MAX_HEALTH)?.value ?: 20.0
    }
}
