package dev.versatia.rpg.stats.points

import dev.versatia.ConditionalOnPlugin
import dev.versatia.database.Database
import dev.versatia.database.store
import dev.versatia.database.store.KeyedStore
import dev.versatia.di.LocalBean
import java.util.UUID

/** One of the five stats a character's points go to; its [id] is its key in the `points` section of stats.yml. */
enum class PointStat(val id: String) {
    DEXTERITY("dexterity"),
    AGILITY("agility"),
    CONSTITUTION("constitution"),
    STRENGTH("strength"),
    INTELLIGENCE("intelligence"),
    ;

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/** The points a character has of each of the five stats; one row of `{prefix}character_stats`. */
data class CharacterPoints(
    val id: UUID,
    val dexterity: Int = 0,
    val agility: Int = 0,
    val constitution: Int = 0,
    val strength: Int = 0,
    val intelligence: Int = 0,
) {
    operator fun get(stat: PointStat) = when (stat) {
        PointStat.DEXTERITY -> dexterity
        PointStat.AGILITY -> agility
        PointStat.CONSTITUTION -> constitution
        PointStat.STRENGTH -> strength
        PointStat.INTELLIGENCE -> intelligence
    }

    /** These points with [points] of [stat]. */
    fun with(stat: PointStat, points: Int) = when (stat) {
        PointStat.DEXTERITY -> copy(dexterity = points)
        PointStat.AGILITY -> copy(agility = points)
        PointStat.CONSTITUTION -> copy(constitution = points)
        PointStat.STRENGTH -> copy(strength = points)
        PointStat.INTELLIGENCE -> copy(intelligence = points)
    }

    /** These points with every stat at least 0. */
    fun clamped() = copy(
        dexterity = dexterity.coerceAtLeast(0),
        agility = agility.coerceAtLeast(0),
        constitution = constitution.coerceAtLeast(0),
        strength = strength.coerceAtLeast(0),
        intelligence = intelligence.coerceAtLeast(0),
    )

    /** All the points, whatever the stat, clamped to Int range when the fields themselves overflow it. */
    val total: Int
        get() = PointStat.entries.sumOf { this[it].toLong() }
            .coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
}

/** The points of the characters, in the database by the character's id, loaded while its player plays it ([StatPointsImpl]). */
@ConditionalOnPlugin("VersatiaModule-Database")
@LocalBean
internal class CharacterPointStore(database: Database) :
    KeyedStore<UUID, CharacterPoints> by database.store("character_stats", CharacterPoints::id, { CharacterPoints(it) })
