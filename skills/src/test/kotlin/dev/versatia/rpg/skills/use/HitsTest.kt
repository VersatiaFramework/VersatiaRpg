package dev.versatia.rpg.skills.use

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.mockbukkit.mockbukkit.MockBukkit

/**
 * A hit landed when its damage event got past every plugin, which Bukkit hands to the MONITOR listener of [Hits] alone
 * while it is not cancelled; here the events are what the listener saw.
 */
class HitsTest {
    private val hits = Hits()
    private lateinit var player: Player
    private lateinit var zombie: LivingEntity
    private lateinit var other: LivingEntity

    @BeforeTest
    fun mockServer() {
        player = MockBukkit.mock().addPlayer()
        zombie = player.world.spawnEntity(player.location, EntityType.ZOMBIE) as LivingEntity
        other = player.world.spawnEntity(player.location, EntityType.ZOMBIE) as LivingEntity
    }

    @AfterTest
    fun unmockServer() = MockBukkit.unmock()

    @Test
    fun `a hit landed only when its own damage event got through`() {
        assertTrue(hits.landed(player, zombie) { hits.saw(player, zombie) })
        assertFalse(hits.landed(player, zombie) { }, "nothing got through: a plugin cancelled it, or vanilla stopped it")
        assertFalse(hits.landed(player, zombie) { hits.saw(zombie, player) }, "the zombie's own hit back does not count")
        assertFalse(hits.landed(player, zombie) { hits.saw(player, other) })
    }

    @Test
    fun `a hit inside another, of a plugin reacting to the first, is told apart`() {
        var inner = false
        val outer = hits.landed(player, zombie) {
            inner = hits.landed(player, other) { hits.saw(player, other) }
            hits.saw(player, zombie)
        }
        assertTrue(outer)
        assertTrue(inner)
    }

    @Test
    fun `outside a hit nothing is kept`() {
        hits.saw(player, zombie)
        assertFalse(hits.landed(player, zombie) { })
    }
}
