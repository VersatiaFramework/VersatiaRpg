package dev.versatia.rpg.characters

import dev.versatia.rpg.characters.config.LobbyPlace
import dev.versatia.rpg.characters.config.StartPart
import dev.versatia.rpg.characters.skin.LooksMapper
import dev.versatia.rpg.characters.skin.RanksMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.bukkit.configuration.file.YamlConfiguration

/** A key the code reads missing from the shipped messages fails that message on the server, so it fails the build. */
class ShippedFilesTest {
    private fun yaml(resource: String) =
        YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream(resource)) { "$resource is not on the classpath" }.reader())

    @Test
    fun `the messages hold every key the code names`() {
        val messages = yaml("/resources/messages/characters.yml")
        val key = Regex("\"((?:list|play|admin|start|skin|lobby|selection)(?:\\.[a-z-]+)+|deleted)\"")
        val named = File("src/main/kotlin").walk().filter { it.extension == "kt" }
            .flatMap { file -> key.findAll(file.readText()).map { it.groupValues[1] } }
            .filterNot { it.endsWith(".yml") }
            .toSet()
        assertTrue(named.size > 30, "found only $named in the sources")
        val perPart = StartPart.entries.flatMap { listOf("start.set.${it.id}", "start.cleared.${it.id}") } +
            LobbyPlace.entries.flatMap { listOf("lobby.${it.id}", "lobby.set.${it.id}", "lobby.cleared.${it.id}") } +
            AssignResult.entries.map { "admin.class.${it.name.lowercase().replace('_', '-')}" }
        for (name in named + perPart) assertTrue(messages.isString(name), "messages/characters.yml lacks $name")
    }

    @Test
    fun `the shipped lobby sends nobody anywhere, and players play on their last character`() {
        val lobby = yaml("/resources/lobby.yml")
        for (key in LobbyPlace.entries.map { it.id } + "mannequins") assertFalse(lobby.contains(key), "lobby.yml sets $key")
        assertTrue(yaml("/resources/config.yml").getBoolean("resume-last-character"))
    }

    @Test
    fun `every class of the shipped config has a name`() {
        val messages = yaml("/resources/messages/characters.yml")
        val classes = yaml("/resources/config.yml").getStringList("classes")
        assertTrue(classes.isNotEmpty())
        for (id in classes) assertTrue(messages.isString("class.$id"), "messages/characters.yml lacks class.$id")
        assertTrue(messages.isString("class.unassigned"), "messages/characters.yml lacks class.unassigned")
    }

    @Test
    fun `the shipped config has slots and the look of a character without a class`() {
        val config = yaml("/resources/config.yml")
        assertEquals(4, config.getInt("slots"))
        assertEquals("novice", config.getString("unclassed-look"))
    }

    @Test
    fun `the shipped skins give no rank and no look`() {
        val skins = yaml("/resources/skins/players.yml")
        assertEquals(emptyList(), RanksMapper.map(skins.getConfigurationSection("ranks")!!))
        assertEquals(emptyMap(), LooksMapper.map(skins.getConfigurationSection("looks")!!))
        assertEquals(emptyMap(), LooksMapper.map(skins.getConfigurationSection("free-slots")!!))
    }

    @Test
    fun `the shipped starts set nothing`() {
        val starts = yaml("/resources/starts.yml")
        assertEquals(emptySet(), starts.getConfigurationSection("every-class")?.getKeys(false))
        assertEquals(emptySet(), starts.getConfigurationSection("classes")?.getKeys(false))
    }
}
