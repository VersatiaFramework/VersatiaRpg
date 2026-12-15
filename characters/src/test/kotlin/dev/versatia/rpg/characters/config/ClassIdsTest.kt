package dev.versatia.rpg.characters.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.configuration.file.YamlConfiguration

class ClassIdsTest {
    private fun read(yaml: String) = ClassIds.map(YamlConfiguration().apply { loadFromString(yaml) }, "classes")

    @Test
    fun `the ids are read in order`() = assertEquals(listOf("warrior", "mage", "dark_knight"), read("classes: [warrior, mage, dark_knight]"))

    @Test
    fun `an id with capitals fails naming it`() = assertContains(assertFailsWith<ConfigurationValueException> { read("classes: [Warrior]") }.message.orEmpty(), "\"Warrior\"")

    @Test
    fun `a class listed twice fails`() = assertContains(assertFailsWith<ConfigurationValueException> { read("classes: [mage, mage]") }.message.orEmpty(), "mage twice")

    @Test
    fun `a class named none fails, since none is the look of no character`() =
        assertContains(assertFailsWith<ConfigurationValueException> { read("classes: [warrior, none]") }.message.orEmpty(), "holds none")

    @Test
    fun `no class fails`() = assertContains(assertFailsWith<ConfigurationValueException> { read("classes: []") }.message.orEmpty(), "names no class")
}

class SlotSettingsTest {
    private fun slots(yaml: String) = SlotCount.map(YamlConfiguration().apply { loadFromString(yaml) }, "slots")

    private fun look(yaml: String) = LookId.map(YamlConfiguration().apply { loadFromString(yaml) }, "unclassed-look")

    @Test
    fun `a count from 1 to the maximum is read`() {
        assertEquals(1, slots("slots: 1"))
        assertEquals(MAX_SLOTS, slots("slots: $MAX_SLOTS"))
    }

    @Test
    fun `no slot and too many fail`() {
        assertContains(assertFailsWith<ConfigurationValueException> { slots("slots: 0") }.message.orEmpty(), "1 to $MAX_SLOTS")
        assertContains(assertFailsWith<ConfigurationValueException> { slots("slots: 100") }.message.orEmpty(), "is 100")
    }

    @Test
    fun `a look is an id and not none`() {
        assertEquals("novice", look("unclassed-look: novice"))
        assertContains(assertFailsWith<ConfigurationValueException> { look("unclassed-look: none") }.message.orEmpty(), "not none")
        assertContains(assertFailsWith<ConfigurationValueException> { look("unclassed-look: Novice") }.message.orEmpty(), "\"Novice\"")
    }
}
