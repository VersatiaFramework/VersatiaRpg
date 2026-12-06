package dev.versatia.rpg.monsters.definition

import dev.versatia.util.config.ConfigurationValueException
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import net.kyori.adventure.text.Component

/** The folders of the data folder: every file read, or none, with every failing file named. */
class DefinitionFilesTest {
    private val folder = createTempDirectory("monsters").toFile()
    private val reader = DefinitionReader(emptyMap(), { false }, null, { Component.text(it) }, { false })

    @AfterTest
    fun clean() {
        folder.deleteRecursively()
    }

    private fun write(path: String, text: String) = File(folder, path).apply { parentFile.mkdirs() }.writeText(text.trimIndent())

    @Test
    fun `ids are paths, and packs find monsters in folders`() {
        write("monsters/forest/wolf.yml", "{name: Wilk, entity: wolf, levels: {1: {health: 8}}}")
        write("packs/wolves.yml", "{members: [{monster: forest/wolf, level: 1, count: 2}], regions: {anywhere: {}}}")
        val definitions = DefinitionFiles.read(folder, reader)
        assertEquals(setOf("forest/wolf"), definitions.monsters.keys)
        assertEquals(setOf("anywhere"), definitions.regions.keys)
    }

    @Test
    fun `every failing file is named, and nothing is read`() {
        write("monsters/Wolf.yml", "{name: Wilk, entity: wolf, levels: {1: {health: 8}}}")
        write("monsters/bear.yml", "{name: Niedźwiedź, entity: polar_bear}")
        write("packs/bad.yml", "members: [")
        val message = assertFailsWith<ConfigurationValueException> { DefinitionFiles.read(folder, reader) }.message.orEmpty()
        assertContains(message, "monsters/Wolf.yml: Its folders and its name")
        assertContains(message, "monsters/bear.yml: Value at \"levels\" is missing")
        assertContains(message, "packs/bad.yml: Not YAML")
    }

    @Test
    fun `no folders, nothing defined`() {
        assertEquals(0, DefinitionFiles.read(folder, reader).monsters.size)
    }
}
