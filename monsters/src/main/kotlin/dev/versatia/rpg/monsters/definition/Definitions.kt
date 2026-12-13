package dev.versatia.rpg.monsters.definition

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random
import net.kyori.adventure.text.Component
import org.bukkit.entity.EntityType

/** Whom a monster attacks: every player within its range, or only those who hit it. */
internal enum class Behavior { AGGRESSIVE, NEUTRAL }

/** A type of monster, a file of `monsters/`; null settings take those of config.yml. */
internal class MonsterType(
    val id: String,
    val name: Component,
    val entity: EntityType,
    val behavior: Behavior,
    val aggroRange: Double?,
    val speed: Double,
    val attackCooldownTicks: Int?,
    /** How near, in blocks, it must be to strike, besides half its width; null takes `monsters.attack-reach` of config.yml. */
    val attackReach: Double?,
    /** The part of its maximum health it regains every `regeneration.interval`; null takes `regeneration.fraction` of config.yml. */
    val regeneration: Double?,
    val rewards: Rewards,
    val drops: DropTable,
    val attacks: List<String>,
    val levels: Map<Int, MonsterLevel>,
    val traits: List<String> = emptyList(),
) {
    fun rewardsAt(level: Int) = levels[level]?.rewards ?: rewards
}

/** What a monster has at one level: its health, the damage of its blows and its armour, and rewards of its own. */
internal data class MonsterLevel(val health: Double, val damage: DecimalRange, val defense: Double, val rewards: Rewards?)

/** A number drawn evenly from [min] to [max] each time: the damage of a blow, the experience of a kill. */
internal data class DecimalRange(val min: Double, val max: Double) {
    val average get() = (min + max) / 2

    fun roll(random: Random = Random.Default) = if (max <= min) min else random.nextDouble(min, max)

    companion object {
        val NONE = DecimalRange(0.0, 0.0)
    }
}

/** The experience and the money a kill gives, each drawn evenly from its range. */
internal data class Rewards(val exp: DecimalRange, val money: IntRange) {
    companion object {
        val NONE = Rewards(DecimalRange.NONE, 0..0)
    }
}

/** One line of a drop table: [item], a type of VersatiaRpg-Items or `minecraft:<material>`, [amount] of it, as likely as [weight]. */
internal data class DropEntry(val item: String, val weight: Double, val amount: IntRange)

/**
 * What a kill drops: first, with the probability [chance], whether anything drops at all; then which line, each as
 * likely as its weight against the sum of the weights, so the lines always make 100%.
 */
internal class DropTable(val chance: Double, val entries: List<DropEntry>) {
    private val total = entries.sumOf { it.weight }

    fun roll(random: Random): DropEntry? {
        if (entries.isEmpty() || random.nextDouble() >= chance) return null
        var left = random.nextDouble() * total
        for (entry in entries) {
            left -= entry.weight
            if (left < 0) return entry
        }
        return entries.last()
    }

    /** Every line with its share of what drops, in percent rounded half up to three decimals: `0.7, 0.5, 1.0` gives `31.818, 22.727, 45.455`. */
    fun percentages(): List<Pair<DropEntry, BigDecimal>> = entries.map { it to percent(it.weight / total) }

    companion object {
        val NONE = DropTable(0.0, emptyList())

        /** [share], from 0 to 1, in percent rounded half up to three decimals. */
        fun percent(share: Double): BigDecimal = BigDecimal(share.toString()).multiply(BigDecimal(100)).setScale(3, RoundingMode.HALF_UP)
    }
}

/**
 * A special attack, a file of `attacks/`: its [kind], how often and from how far it is used, and what the kind read of the
 * file; its [cooldown], in seconds, is drawn anew each time it is used.
 */
internal class AttackDefinition(val id: String, val kind: String, val cooldown: DecimalRange, val chance: Double, val range: Double, val value: Any)

/** A trait, a file of `traits/`: its [kind], how often it is used, and what the kind read of the file; its [cooldown] as an attack's. */
internal class TraitDefinition(val id: String, val kind: String, val cooldown: DecimalRange, val chance: Double, val value: Any)

/**
 * A pack, a file of `packs/`: who it is made of, the regions it lives in and how long it takes to come back.
 * No more than [maxPerRegion] packs of it stand in one region at once; any number when null.
 */
internal class PackType(
    val id: String,
    val members: List<PackMember>,
    val respawnSeconds: Int?,
    val weight: Double,
    val places: Map<String, PackPlace>,
    val maxPerRegion: Int? = null,
)

/** [count] monsters of the type [monster], each of a level of [level]. */
internal data class PackMember(val monster: String, val count: IntRange, val level: IntRange)

/** Where a pack appears in [region]: on the surface, or with [y] on the first ground in that range of heights, from its top. */
internal data class PackPlace(val region: String, val y: IntRange?)

/** Everything the files define. */
internal class Definitions(
    val monsters: Map<String, MonsterType>,
    val attacks: Map<String, AttackDefinition>,
    val packs: Map<String, PackType>,
    val traits: Map<String, TraitDefinition> = emptyMap(),
) {
    /** The packs of every region some pack lives in, by region id. */
    val regions: Map<String, List<PackType>> = packs.values.flatMap { pack -> pack.places.keys.map { it to pack } }.groupBy({ it.first }, { it.second })

    companion object {
        val EMPTY = Definitions(emptyMap(), emptyMap(), emptyMap())
    }
}
