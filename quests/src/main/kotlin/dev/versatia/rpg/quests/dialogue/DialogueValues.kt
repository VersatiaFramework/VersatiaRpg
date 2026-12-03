package dev.versatia.rpg.quests.dialogue

import dev.versatia.npcs.dialogue.DialogueValue
import dev.versatia.rpg.quests.Quest
import dev.versatia.rpg.quests.QuestBook
import dev.versatia.rpg.quests.QuestFiles
import dev.versatia.rpg.quests.QuestReader

/** Fails at the first key of this map not in [allowed], listing them. */
internal fun DialogueValue.onlyKeys(allowed: List<String>) =
    (keys - allowed.toSet()).firstOrNull()?.let { this[it].fail("is a key quest does not have; quest has: ${allowed.joinToString()}") }

/** A quest's id, its path under quests/ without `.yml` (`town/landfall`). */
internal fun questId(value: DialogueValue) = value.string().also { id ->
    if (id.length > QuestFiles.MAX_ID || id.split('/').any { !QuestReader.NAME.matches(it) }) {
        value.fail("is \"$id\", which cannot name a quest: its folders and its name are each ${QuestReader.NAMING}")
    }
}

/**
 * The quest [value] names, to check what a dialogue asks of it; null while the quest files fail, which their error names,
 * so that a mistake there leaves the dialogues alone.
 */
internal fun questOf(book: QuestBook, value: DialogueValue, id: String): Quest? {
    book.readFirst()
    if (book.failure != null) return null
    return book[id] ?: value.fail("names no quest; quests/ holds: ${book.ids.sorted().joinToString().ifEmpty { "none" }}")
}

/** Fails unless [quest] has the objective [id], which [value] names. */
internal fun requireObjective(quest: Quest?, value: DialogueValue, id: String) {
    if (quest != null && id !in quest.objectives) value.fail("names no objective of ${quest.id}; it has: ${quest.objectives.keys.joinToString()}")
}

/** The name of [what] of a quest, such as an objective. */
internal fun questName(value: DialogueValue, what: String) = value.string().also {
    if (!QuestReader.NAME.matches(it)) value.fail("is \"$it\", which cannot name $what: ${QuestReader.NAMING}")
}
