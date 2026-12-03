package dev.versatia.rpg.skills

import dev.versatia.rpg.skills.bar.secondsOf
import dev.versatia.rpg.skills.config.IconMapper
import dev.versatia.rpg.skills.config.BarSize
import dev.versatia.rpg.skills.config.OutOfCombat
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.bukkit.Material
import org.bukkit.configuration.file.YamlConfiguration
import org.mockbukkit.mockbukkit.MockBukkit

/** A key the code reads missing from the shipped messages fails that message on the server, so it fails the build. */
class ShippedFilesTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun yaml(resource: String) =
        YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream(resource)) { "$resource is not on the classpath" }.reader())

    @Test
    fun `the messages hold every key the code names`() {
        val messages = yaml("/resources/messages/skills.yml")
        val key = Regex("messages\\[\"([a-z-]+)\"]")
        val named = File("src/main/kotlin").walk().filter { it.extension == "kt" }.flatMap { file -> key.findAll(file.readText()).map { it.groupValues[1] } }.toSet()
        assertEquals(setOf("cooling-down", "use-denied", "sneak-to-use", "region"), named)
        for (name in named) assertTrue(messages.isString(name), "messages/skills.yml lacks $name")
    }

    @Test
    fun `the shipped config gives a bar of six slots, no Shift and a grey dye while a skill cools down`() {
        val config = yaml("/resources/config.yml")
        assertEquals(6, BarSize.map(config, "bar-size"))
        assertEquals(OutOfCombat.ALWAYS, OutOfCombat.valueOf(config.getString("out-of-combat").orEmpty().uppercase()))
        assertEquals(Material.GRAY_DYE, IconMapper.map(config, "cooldown-icon").material)
    }

    @Test
    fun `a time left reads in whole seconds, rounded up and never 0`() {
        assertEquals(listOf(3L, 2L, 1L, 1L), listOf(2300.milliseconds, 2.seconds, 1.milliseconds, 0.milliseconds).map(::secondsOf))
    }
}
