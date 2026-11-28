package dev.versatia.rpg.skills.store

import java.time.Instant
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.toKotlinDuration

/** A skill its owner knows: since when, its place on the bar (null when it has none) and when its cooldown ends. */
internal data class KnownSkill(val id: String, val learned: Instant, val place: Int?, val readyAt: Instant?) {
    /** How long it still cools down at [now]; null when it is ready. */
    fun left(now: Instant): Duration? = readyAt?.takeIf { it.isAfter(now) }?.let { java.time.Duration.between(now, it).toKotlinDuration() }
}

/** The skills one owner knows, a character or a player, in the order they learned them. */
internal data class SkillSet(val skills: List<KnownSkill> = emptyList()) {
    operator fun get(id: String) = skills.firstOrNull { it.id == id }

    operator fun contains(id: String) = skills.any { it.id == id }

    /** The skill on [place] of the bar, null for a free place. */
    fun at(place: Int) = skills.firstOrNull { it.place == place }

    /** The set after [id] was learned at [now], on the first of [places] that no skill takes, or none when all are taken. */
    fun learn(id: String, now: Instant, places: Int) =
        copy(skills = skills + KnownSkill(id, now, (0 until places).firstOrNull { at(it) == null }, null))

    /** The set after [id] was forgotten; the place it frees goes to the first skill learned without one, if any. */
    fun forget(id: String): SkillSet {
        val freed = get(id)?.place
        val left = skills.filterNot { it.id == id }
        val waiting = left.firstOrNull { it.place == null }?.id.takeIf { freed != null }
        return copy(skills = left.map { if (it.id == waiting) it.copy(place = freed) else it })
    }

    /** The set after [id] moved to [place]; the skill there takes the place [id] had, or none. */
    fun place(id: String, place: Int): SkillSet {
        val from = get(id)?.place
        return copy(skills = skills.map {
            when {
                it.id == id -> it.copy(place = place)
                it.place == place -> it.copy(place = from)
                else -> it
            }
        })
    }

    /** The set after the cooldown of [id] was set to end at [readyAt], null for ready. */
    fun cooled(id: String, readyAt: Instant?) = copy(skills = skills.map { if (it.id == id) it.copy(readyAt = readyAt) else it })
}

/** The skills of one account: a set per owner, each of its characters with VersatiaRpg-Characters, else the player. */
internal data class SkillBook(val account: UUID, val sets: Map<UUID, SkillSet> = emptyMap()) {
    operator fun get(owner: UUID) = sets[owner] ?: SkillSet()

    /** The book with [set] as the set of [owner]; an empty set leaves no entry. */
    fun with(owner: UUID, set: SkillSet) = copy(sets = if (set.skills.isEmpty()) sets - owner else sets + (owner to set))

    fun without(owner: UUID) = copy(sets = sets - owner)
}
