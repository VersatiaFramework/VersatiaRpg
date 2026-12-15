package dev.versatia.rpg.characters.config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LobbySettingsTest {
    private val classes = listOf("warrior", "barbarian", "mage", "slayer")

    @Test
    fun `slot numbers and the classes of config yml are known, nothing is unknown`() {
        assertTrue(unknownMannequins(listOf("1", "2", "3", "4"), 4, classes).isEmpty())
        assertTrue(unknownMannequins(listOf("mage", "barbarian"), 4, classes).isEmpty())
    }

    @Test
    fun `old class names of a vanished class are unknown and point at the free slots in order`() {
        // lobby.yml of the test server: guard and shadow are no class of the config any more
        assertEquals(
            mapOf("guard" to 1, "shadow" to 2),
            unknownMannequins(listOf("guard", "barbarian", "mage", "shadow"), 4, classes).mapValues { it.value },
        )
    }

    @Test
    fun `an unknown key gets no slot once every slot has a mannequin`() {
        assertEquals(mapOf("typo" to null), unknownMannequins(listOf("1", "typo"), 1, classes))
    }

    @Test
    fun `a slot above the count of config yml is unknown`() {
        assertEquals(mapOf("5" to 2), unknownMannequins(listOf("1", "5"), 4, classes))
    }
}
