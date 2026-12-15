package dev.versatia.rpg.characters.store

import dev.versatia.rpg.characters.Character
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class RosterTest {
    private val account = UUID.randomUUID()
    private val created = Instant.parse("2026-11-24T10:00:00Z")

    private var next = 0

    private fun character(classId: String?, playTime: Duration = Duration.ZERO) =
        Character(UUID.randomUUID(), account, ++next, classId, created, null, playTime)

    @Test
    fun `a session adds its length to the play time and stamps the last play`() {
        val warrior = character("warrior", playTime = 30.minutes)
        val end = Instant.parse("2026-11-24T12:15:00Z")
        val roster = Roster(account, listOf(Slot(warrior, null))).played(Session(warrior.id, Instant.parse("2026-11-24T12:00:00Z")), end)
        assertEquals(45.minutes, roster[warrior.id]?.character?.playTime)
        assertEquals(end, roster[warrior.id]?.character?.lastPlayed)
    }

    @Test
    fun `a slot is found by its class and replaced by its id`() {
        val warrior = character("warrior")
        val mage = character("mage")
        val roster = Roster(account, listOf(Slot(warrior, null))).with(Slot(mage, null))
        assertEquals(mage, roster.ofClass("mage")?.character)
        val renamed = roster.with(Slot(mage.copy(playTime = 5.minutes), null))
        assertEquals(2, renamed.slots.size)
        assertEquals(5.minutes, renamed.ofClass("mage")?.character?.playTime)
        assertNull(renamed.without(mage.id).ofClass("mage"))
    }

    @Test
    fun `a slot is found by its number, and the first free one by the count`() {
        val first = character(null)
        val third = character("mage").copy(slot = 3)
        val roster = Roster(account, listOf(Slot(first, null), Slot(third, null)))
        assertEquals(first, roster.ofSlot(1)?.character)
        assertNull(roster.ofSlot(2))
        assertEquals(2, roster.freeSlot(4))
        assertNull(roster.with(Slot(character(null).copy(slot = 2), null)).freeSlot(3))
        assertEquals(4, roster.with(Slot(character(null).copy(slot = 2), null)).freeSlot(4))
    }

    @Test
    fun `deleting the character played leaves the player playing none`() {
        val warrior = character("warrior")
        val mage = character("mage")
        val roster = Roster(account, listOf(Slot(warrior, null), Slot(mage, null)), active = warrior.id)
        assertEquals(warrior.id, roster.without(mage.id).active)
        assertNull(roster.without(warrior.id).active)
    }
}
