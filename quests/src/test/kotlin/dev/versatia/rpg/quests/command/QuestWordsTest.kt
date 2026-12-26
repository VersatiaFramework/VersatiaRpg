package dev.versatia.rpg.quests.command

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuestWordsTest {
    private fun read(objective: Objective, vararg words: String) = QuestWords.of(words.toList(), objective) { it in setOf("landfall", "town/guard") }

    @Test
    fun `without a player the sender is meant`() {
        assertEquals(QuestWords(null, "landfall", null), read(Objective.NONE, "landfall"))
        assertEquals(QuestWords(null, "town/guard", null), read(Objective.OPTIONAL, "town/guard"))
        assertEquals(QuestWords(null, "landfall", "arrive"), read(Objective.OPTIONAL, "landfall", "arrive"))
        assertEquals(QuestWords(null, "landfall", "arrive"), read(Objective.REQUIRED, "landfall", "arrive"))
    }

    @Test
    fun `a player before the quest is read as before`() {
        assertEquals(QuestWords("ola", "landfall", null), read(Objective.NONE, "ola", "landfall"))
        assertEquals(QuestWords("ola", "landfall", null), read(Objective.OPTIONAL, "ola", "landfall"))
        assertEquals(QuestWords("ola", "unknown", null), read(Objective.OPTIONAL, "ola", "unknown"))
        assertEquals(QuestWords("ola", "landfall", "arrive"), read(Objective.REQUIRED, "ola", "landfall", "arrive"))
    }

    @Test
    fun `a required objective left out is no command`() {
        assertNull(read(Objective.REQUIRED, "landfall"))
        assertNull(read(Objective.REQUIRED, "ola", "landfall"))
    }
}
