package dev.versatia.rpg.characters.config

import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock

/** starts.yml read and written, and which part of which level a new character gets. */
class StartsTest {
    private lateinit var server: ServerMock

    @BeforeTest
    fun mockServer() {
        server = MockBukkit.mock()
        server.addSimpleWorld("world")
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    private fun at(x: Double) = Location(server.getWorld("world"), x, 64.0, 0.5)

    @Test
    fun `a written start reads back as it was`() {
        val start = Start(
            location = at(10.5),
            inventory = mapOf(0 to ItemStack(Material.WOODEN_SWORD), 40 to ItemStack(Material.SHIELD)),
            effects = listOf(PotionEffect(PotionEffectType.SPEED, 600, 1)),
        )
        val yaml = YamlConfiguration()
        StartMapper.write(yaml.createSection("every-class"), start)
        val read = StartMapper.map(YamlConfiguration().apply { loadFromString(yaml.saveToString()) }.getConfigurationSection("every-class")!!)
        assertEquals(start.location, read.location)
        assertEquals(mapOf(0 to Material.WOODEN_SWORD, 40 to Material.SHIELD), read.inventory?.mapValues { it.value.type })
        assertEquals(start.effects, read.effects)
    }

    @Test
    fun `an empty inventory is a part of its own, unlike no inventory`() {
        val yaml = YamlConfiguration().apply { loadFromString("start:\n  inventory: {}\n") }
        assertEquals(emptyMap(), StartMapper.map(yaml.getConfigurationSection("start")!!).inventory)
        assertNull(StartMapper.map(YamlConfiguration().createSection("start")).inventory)
    }

    @Test
    fun `an item under no slot fails naming the place`() {
        val yaml = YamlConfiguration().apply { loadFromString("start:\n  inventory:\n    helmet: stone\n") }
        assertContains(assertFailsWith<ConfigurationValueException> { StartMapper.map(yaml.getConfigurationSection("start")!!) }.message.orEmpty(), "start.inventory.helmet")
    }

    @Test
    fun `a class's own part wins, every class's fills the rest, vanilla's the remainder`() {
        val sword = mapOf(0 to ItemStack(Material.IRON_SWORD))
        val every = Start(location = at(1.0), effects = listOf(PotionEffect(PotionEffectType.SPEED, 200, 0)))
        val own = Start(location = at(2.0), inventory = sword)
        val resolved = resolve(own, every) { at(0.0) }
        assertEquals(at(2.0), resolved.location)
        assertEquals(sword, resolved.inventory)
        assertEquals(every.effects, resolved.effects)
        val vanilla = resolve(null, null) { at(0.0) }
        assertEquals(at(0.0), vanilla.location)
        assertEquals(emptyMap(), vanilla.inventory)
        assertEquals(emptyList(), vanilla.effects)
    }
}
