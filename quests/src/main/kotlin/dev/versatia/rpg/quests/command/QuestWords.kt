package dev.versatia.rpg.quests.command

/** Whether a subcommand of `/quests` takes an objective after the quest. */
internal enum class Objective { NONE, OPTIONAL, REQUIRED }

/** What the words `[player] <quest> [objective]` of a subcommand of `/quests` name; without a [player], the sender is meant. */
internal data class QuestWords(val player: String?, val quest: String, val objective: String?) {
    companion object {
        /** Reads one to three [words], null when they lack an objective that is required. */
        fun of(words: List<String>, objective: Objective, isQuest: (String) -> Boolean): QuestWords? {
            val named = when (words.size) {
                1 -> false
                2 -> when (objective) {
                    Objective.NONE -> true
                    Objective.OPTIONAL -> isQuest(words[1]) || !isQuest(words[0])
                    Objective.REQUIRED -> !isQuest(words[0])
                }
                else -> true
            }
            val rest = if (named) words.drop(1) else words
            val read = QuestWords(if (named) words[0] else null, rest[0], rest.getOrNull(1))
            return read.takeIf { objective != Objective.REQUIRED || it.objective != null }
        }
    }
}
