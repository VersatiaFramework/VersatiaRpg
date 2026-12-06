package dev.versatia.rpg.monsters.definition

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.kyori.adventure.text.Component

/** The example for a server, in the workspace's dev/monsters-example, which the reader must take whole; skipped where that folder is not. */
class ExampleFilesTest {
    private val folder = File("../../dev/monsters-example/VersatiaRpg-Monsters")

    @Test
    fun `the example is read whole`() {
        if (!folder.isDirectory) return
        val reader = DefinitionReader(emptyMap(), { false }, { it.startsWith("expowisko") }, { Component.text(it) }, { it.startsWith("minecraft:") })
        val definitions = DefinitionFiles.read(folder, reader)
        assertTrue(definitions.monsters.keys.containsAll(setOf("corrupted_wolf", "corrupted_cow")))
        assertEquals(setOf(5, 6, 7, 8), definitions.monsters.getValue("corrupted_cow").levels.keys)
        assertEquals(69..74, definitions.packs.getValue("corrupted_wolves").places.getValue("expowisko-1-4lvl").y)
        assertEquals(68..72, definitions.packs.getValue("corrupted_cows").places.getValue("expowisko-5-8lvl").y)
    }
}
