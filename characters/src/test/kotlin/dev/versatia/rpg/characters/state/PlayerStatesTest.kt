package dev.versatia.rpg.characters.state

import dev.versatia.rpg.characters.config.ResolvedStart
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock

/** The state a character takes away and gets back, on a mocked Paper server. */
class PlayerStatesTest {
    private lateinit var server: ServerMock

    @BeforeTest
    fun mockServer() {
        server = MockBukkit.mock()
        server.addSimpleWorld("world")
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    @Test
    fun `a location keeps its world, coordinates and facing`() {
        val location = Location(server.getWorld("world"), 1.5, 64.0, -3.25, 90f, -10f)
        assertEquals(location, Locations.decode(Locations.encode(location)))
    }

    @Test
    fun `a location in a world that is gone decodes to nothing`() = assertNull(Locations.decode("0.0;64.0;0.0;0.0;0.0;nether_of_old"))

    @Test
    fun `effects keep their type, length and strength`() {
        val effects = listOf(PotionEffect(PotionEffectType.SPEED, 200, 1), PotionEffect(PotionEffectType.REGENERATION, -1, 0, true, false, false))
        assertEquals(effects, Effects.decode(Effects.encode(effects)))
        assertEquals(emptyList(), Effects.decode(""))
    }

    @Test
    fun `a stash given back restores the player as they were`() {
        val player = server.addPlayer()
        player.teleport(Location(server.getWorld("world"), 10.0, 70.0, 10.0))
        player.inventory.setItem(0, ItemStack(Material.IRON_SWORD))
        player.health = 13.0
        player.foodLevel = 9
        player.level = 4
        player.exp = 0.25f
        player.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 600, 0))
        val stash = PlayerStates.capture(player)

        val kit = mapOf(1 to ItemStack(Material.BREAD, 8))
        PlayerStates.reset(player, ResolvedStart(Location(server.getWorld("world"), 0.0, 64.0, 0.0), kit, listOf(PotionEffect(PotionEffectType.SLOWNESS, 100, 0))))
        assertNull(player.inventory.getItem(0))
        assertEquals(8, player.inventory.getItem(1)?.amount)
        assertEquals(PlayerStates.START_LEVEL, player.level)
        assertTrue(player.hasPotionEffect(PotionEffectType.SLOWNESS))
        assertFalse(player.hasPotionEffect(PotionEffectType.SPEED))

        PlayerStates.apply(player, stash, Location(server.getWorld("world"), 0.0, 64.0, 0.0))
        assertEquals(10.0, player.location.x)
        assertEquals(Material.IRON_SWORD, player.inventory.getItem(0)?.type)
        assertEquals(13.0, player.health)
        assertEquals(9, player.foodLevel)
        assertEquals(4, player.level)
        assertEquals(0.25f, player.exp)
        assertTrue(player.hasPotionEffect(PotionEffectType.SPEED))
    }

    @Test
    fun `a player lying dead is captured as respawned, so that a rejoin drops nothing twice`() {
        val player = server.addPlayer()
        player.level = 7
        player.foodLevel = 3
        player.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 600, 0))
        player.health = 0.0
        assertTrue(player.isDead)
        val stash = PlayerStates.capture(player, Death(level = 0, totalExperience = 0, keepLevel = false))
        assertEquals(20.0, stash.health)
        assertEquals(20, stash.food)
        assertEquals(0, stash.experienceLevel)
        assertTrue(Effects.decode(stash.effects).isEmpty())
    }
}
