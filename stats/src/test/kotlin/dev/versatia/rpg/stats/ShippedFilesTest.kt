package dev.versatia.rpg.stats

import dev.versatia.rpg.stats.config.StatDefinitions
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.bukkit.configuration.file.YamlConfiguration

/** A key the code reads missing from the shipped messages fails that message on the server, so it fails the build. */
class ShippedFilesTest {
    private fun yaml(resource: String) =
        YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream(resource)) { "$resource is not on the classpath" }.reader())

    @Test
    fun `the messages hold every key the code names`() {
        val messages = yaml("/resources/messages/stats.yml")
        val key = Regex("messages\\[\"((?:sheet|points|charstats)(?:\\.[a-z-]+)+)\"\\]")
        val named = File("src/main/kotlin").walk().filter { it.extension == "kt" }.flatMap { file -> key.findAll(file.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue(named.size >= 10, "found only $named in the sources")
        for (name in named) assertTrue(messages.isString(name), "messages/stats.yml lacks $name")
    }

    @Test
    fun `the shipped stats yml defines no stat`() = assertEquals(emptyMap(), StatDefinitions.map(yaml("/resources/stats.yml").getConfigurationSection("stats")!!))
}
