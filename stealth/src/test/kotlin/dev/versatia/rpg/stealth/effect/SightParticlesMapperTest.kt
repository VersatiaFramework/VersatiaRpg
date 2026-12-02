package dev.versatia.rpg.stealth.effect

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.bukkit.Color
import org.bukkit.Particle
import org.bukkit.configuration.file.YamlConfiguration
import org.mockbukkit.mockbukkit.MockBukkit

/** The particles of config.yml read, with their defaults and their mistakes. */
class SightParticlesMapperTest {
    @BeforeTest
    fun mockServer() {
        MockBukkit.mock()
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun read(text: String) = SightParticlesMapper.map(YamlConfiguration().apply { loadFromString(text) }, "list")

    @Test
    fun `the shipped particles read`() {
        val config = YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream("/resources/config.yml")).reader())
        val particles = config.getConfigurationSection("particles")!!
        assertEquals(3, SightParticlesMapper.map(particles, "vanish").size)
        val appear = SightParticlesMapper.map(particles, "appear")
        assertEquals(listOf(1.3, 1.3, 1.3, 0.0), appear.map { it.ring })
        assertEquals(Particle.WHITE_SMOKE, appear.first().particle)
    }

    @Test
    fun `a particle takes its defaults`() {
        val particle = read("list: [{particle: cloud}]").single()
        assertEquals(1, particle.count)
        assertEquals(1.0, particle.lift)
        assertEquals(0.0, particle.ring)
    }

    @Test
    fun `dust takes a colour and a size`() {
        val data = read("list: [{particle: dust, color: '#7fd4ff', size: 1.5}]").single().data as Particle.DustOptions
        assertEquals(Color.fromRGB(0x7fd4ff), data.color)
        assertEquals(1.5f, data.size)
    }

    @Test
    fun `a mistake names its place`() {
        assertContains(assertFailsWith<ConfigurationValueException> { read("list: [{particle: cloud}, {particle: nothing}]") }.message.orEmpty(), "list[2].particle")
        assertContains(assertFailsWith<ConfigurationValueException> { read("list: [{particle: cloud, count: 0}]") }.message.orEmpty(), "at least 1")
    }
}
