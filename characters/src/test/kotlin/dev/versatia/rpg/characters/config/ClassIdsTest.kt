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
