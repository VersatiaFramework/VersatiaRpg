package dev.versatia.rpg.quests.dialogue

import dev.versatia.npcs.dialogue.DialogueValue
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

/** The name of [what] of a quest, such as an objective. */
internal fun questName(value: DialogueValue, what: String) = value.string().also {
    if (!QuestReader.NAME.matches(it)) value.fail("is \"$it\", which cannot name $what: ${QuestReader.NAMING}")
}
