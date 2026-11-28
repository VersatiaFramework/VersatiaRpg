package dev.versatia.rpg.combat

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.bukkit.Location
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Arrow
import org.bukkit.entity.EntityType
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock

class CombatTriggersTest {
    private lateinit var server: ServerMock

    @BeforeTest
    fun mockServer() {
        server = MockBukkit.mock()
        server.addSimpleWorld("world")
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    @Test
    fun `a hit counts for the creature behind it`() {
        val player = server.addPlayer()
        assertEquals(player, CombatTriggers.sourceOf(player))
        val arrow = player.world.spawnEntity(Location(player.world, 0.0, 64.0, 0.0), EntityType.ARROW) as Arrow
        arrow.shooter = player
        assertEquals(player, CombatTriggers.sourceOf(arrow))
        arrow.shooter = null
        assertNull(CombatTriggers.sourceOf(arrow))
    }

    @Test
    fun `a food gain follows the pace, whole points rounded`() {
        assertEquals(6, CombatTriggers.paced(6, 1.0))
        assertEquals(2, CombatTriggers.paced(6, 0.33))
        assertEquals(0, CombatTriggers.paced(6, 0.0))
    }

    @Test
    fun `the messages hold the lines the plugin sends`() {
        val messages = YamlConfiguration.loadConfiguration(requireNotNull(javaClass.getResourceAsStream("/resources/messages/combat.yml")).reader())
        for (key in listOf("started", "ended")) assertTrue(messages.isString(key), "messages/combat.yml lacks $key")
    }
}
