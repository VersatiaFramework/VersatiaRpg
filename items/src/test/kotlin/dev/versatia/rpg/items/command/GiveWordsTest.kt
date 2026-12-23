package dev.versatia.rpg.items.command

import kotlin.test.Test
import kotlin.test.assertEquals

class GiveWordsTest {
    private fun read(first: String, rest: String = "") = GiveWords.of(first, rest) { it in setOf("sword", "set_barbarian_1") }

    @Test
    fun `without a player the sender is meant`() {
        assertEquals(GiveWords(null, "set_barbarian_1", ""), read("set_barbarian_1"))
        assertEquals(GiveWords(null, "sword", "3 upgradeLevel:8"), read("sword", "3 upgradeLevel:8"))
        assertEquals(GiveWords(null, "sword", "upgradeLevel:8"), read("sword", "upgradeLevel:8"))
    }

    @Test
    fun `a player before the type is read as before`() {
        assertEquals(GiveWords("Marcin", "set_barbarian_1", ""), read("Marcin", "set_barbarian_1"))
        assertEquals(GiveWords("Marcin", "sword", "3 upgradeLevel:8"), read("Marcin", "sword 3 upgradeLevel:8"))
        assertEquals(GiveWords("sword", "sword", "2"), read("sword", "sword 2"))
    }

    @Test
    fun `an unknown type is still told from the player`() {
        assertEquals(GiveWords(null, "swrod", ""), read("swrod"))
        assertEquals(GiveWords("Marcin", "swrod", "2"), read("Marcin", "swrod 2"))
    }
}
