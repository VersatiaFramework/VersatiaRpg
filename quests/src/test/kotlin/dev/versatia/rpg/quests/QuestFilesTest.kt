package dev.versatia.rpg.quests

import dev.versatia.util.config.ConfigurationValueException
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** The quests folder: one quest per .yml file, its id the path, all read or none. */
class QuestFilesTest {
    private val folder = createTempDirectory("quests").toFile()
    private val reader = QuestReader(emptyMap())

    @AfterTest
    fun cleanUp() {
        folder.deleteRecursively()
    }

    private fun write(path: String, yaml: String) = File(folder, path).apply { parentFile.mkdirs() }.writeText(yaml)

    private fun quest(text: String = "S") = "title: T\nobjectives:\n  s: {type: start, text: $text}\n  f: {type: finish, text: F}\n  x: {type: fail, text: X}"

    @Test
    fun `every yml file to any depth is a quest named by its path`() {
        write("landfall.yml", quest())
        write("town/return_borrowed_sword.yml", quest())
        write("notes.txt", "not a quest")
        assertEquals(listOf("landfall", "town/return_borrowed_sword"), QuestFiles.read(folder, reader).keys.toList())
    }

    @Test
    fun `no folder means no quests`() = assertEquals(emptyMap(), QuestFiles.read(File(folder, "missing"), reader))

    @Test
    fun `every file that fails is named, and none is read`() {
        write("a.yml", "title: T\nobjectives:\n  s: {type: start, text: S}")
        write("b.yml", quest())
        write("Landfall.yml", quest())
        val message = assertFailsWith<ConfigurationValueException> { QuestFiles.read(folder, reader) }.message.orEmpty()
        assertContains(message, "quests/a.yml: Value at \"objectives\" needs an objective")
        assertContains(message, "quests/Landfall.yml")
        assertEquals(3, message.lines().size)
    }

    @Test
    fun `the stamp changes when a file is written, added or removed`() {
        write("a.yml", quest())
        val before = QuestFiles.stamp(folder)
        assertEquals(before, QuestFiles.stamp(folder))
        write("a.yml", quest("Changed"))
        val written = QuestFiles.stamp(folder)
        assertNotEquals(before, written)
        write("b.yml", quest())
        assertNotEquals(written, QuestFiles.stamp(folder))
        File(folder, "b.yml").delete()
        assertEquals(written, QuestFiles.stamp(folder))
    }
}
