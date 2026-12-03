package dev.versatia.rpg.quests.store

import dev.versatia.rpg.quests.QuestRun
import java.util.UUID

/** A quest of one owner: the player, or a character of theirs. */
internal data class QuestKey(val owner: UUID, val quest: String)

/** The quests every owner of one account started, by [QuestKey]. */
internal data class Progress(val account: UUID, val runs: Map<QuestKey, QuestRun> = emptyMap()) {
    operator fun get(key: QuestKey) = runs[key]

    fun with(key: QuestKey, run: QuestRun) = copy(runs = runs + (key to run))

    fun without(key: QuestKey) = copy(runs = runs - key)

    /** Forgets every quest of [owner], a character that is no more. */
    fun without(owner: UUID) = copy(runs = runs.filterKeys { it.owner != owner })

    /** The quests of [owner], in no particular order. */
    fun of(owner: UUID) = runs.filterKeys { it.owner == owner }.mapKeys { it.key.quest }
}
