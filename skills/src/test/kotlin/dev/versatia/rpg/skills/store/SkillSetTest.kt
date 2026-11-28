package dev.versatia.rpg.skills.store

import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** Where learned and moved skills land on the bar, and what a cooldown leaves. */
class SkillSetTest {
    private val now = Instant.parse("2026-11-26T10:00:00Z")

    private fun learned(vararg ids: String) = ids.fold(SkillSet()) { set, id -> set.learn(id, now, 3) }

    @Test
    fun `a skill learned takes the first free place, and none once the bar is full`() {
        val set = learned("strike", "dash", "roar", "heal")
        assertEquals(listOf(0, 1, 2, null), set.skills.map { it.place })
    }

    @Test
    fun `a forgotten skill frees its place for the next one, and the others stay`() {
        val set = learned("strike", "dash", "roar").forget("strike").learn("heal", now, 3)
        assertEquals(mapOf("dash" to 1, "roar" to 2, "heal" to 0), set.skills.associate { it.id to it.place })
    }

    @Test
    fun `a skill learned without a place takes the place a forgotten skill frees`() {
        val set = learned("strike", "dash", "roar", "heal").forget("dash")
        assertEquals(mapOf("strike" to 0, "roar" to 2, "heal" to 1), set.skills.associate { it.id to it.place })
    }

    @Test
    fun `a skill moved to a taken place swaps places with the skill there`() {
        val set = learned("strike", "dash").place("strike", 1)
        assertEquals(mapOf("strike" to 1, "dash" to 0), set.skills.associate { it.id to it.place })
    }

    @Test
    fun `a skill from off the bar pushes the skill on its new place off it`() {
        val set = learned("strike", "dash", "roar", "heal").place("heal", 0)
        assertEquals(0, set["heal"]?.place)
        assertNull(set["strike"]?.place)
    }

    @Test
    fun `a cooldown is left until it ends, and none after`() {
        val skill = learned("strike").cooled("strike", now.plusSeconds(5))["strike"]!!
        assertEquals(5.seconds, skill.left(now))
        assertNull(skill.left(now.plusSeconds(5)))
    }

    @Test
    fun `a book drops the set of an owner who knows nothing`() {
        val owner = UUID.randomUUID()
        val book = SkillBook(UUID.randomUUID()).with(owner, learned("strike"))
        assertEquals(setOf(owner), book.sets.keys)
        assertEquals(emptySet(), book.with(owner, book[owner].forget("strike")).sets.keys)
    }
}
