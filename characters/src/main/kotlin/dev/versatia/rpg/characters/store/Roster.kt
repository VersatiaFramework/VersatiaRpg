package dev.versatia.rpg.characters.store

import dev.versatia.rpg.characters.Character
import java.time.Instant
import java.util.UUID
import kotlin.time.toKotlinDuration

/**
 * The vanilla state of a character as it was when its player last left it: where they stood and respawn, both
 * inventories (bytes of `ItemStack.serializeItemsAsBytes`), health, food, the experience bar and the effects. Arrays
 * inside make the identity of an instance its equality, which is what the store's diff needs: a new capture is a new
 * value.
 */
internal class Stash(
    val location: String,
    val respawn: String?,
    val inventory: ByteArray,
    val enderChest: ByteArray,
    val health: Double,
    val food: Int,
    val saturation: Float,
    val exhaustion: Float,
    val experienceLevel: Int,
    val experienceProgress: Float,
    val totalExperience: Int,
    val effects: String,
)

/**
 * One character and its state in the database, null for a character whose state was never saved yet. The stash of the
 * character a player plays is saved when they leave, by the database's autosave and at every switch.
 */
internal data class Slot(val character: Character, val stash: Stash?)

/** Every character of the player [account], and the one they play, [active], null while they play none. */
internal data class Roster(val account: UUID, val slots: List<Slot>, val active: UUID? = null) {
    operator fun get(id: UUID) = slots.firstOrNull { it.character.id == id }

    fun ofClass(classId: String) = slots.firstOrNull { it.character.classId == classId }

    fun ofSlot(slot: Int) = slots.firstOrNull { it.character.slot == slot }

    /** The first slot of 1..[count] without a character, null when all are taken. */
    fun freeSlot(count: Int) = (1..count).firstOrNull { ofSlot(it) == null }

    fun with(slot: Slot) = copy(slots = slots.filter { it.character.id != slot.character.id } + slot)

    fun without(id: UUID) = copy(slots = slots.filter { it.character.id != id }, active = active.takeUnless { it == id })

    fun update(id: UUID, change: (Slot) -> Slot) = copy(slots = slots.map { if (it.character.id == id) change(it) else it })

    /** The roster after a session of [session] ended at [end]: its play time grown, its last play at [end]. */
    fun played(session: Session, end: Instant = Instant.now()) = update(session.characterId) { slot ->
        val played = java.time.Duration.between(session.since, end).toKotlinDuration()
        slot.copy(character = slot.character.copy(playTime = slot.character.playTime + played, lastPlayed = end))
    }
}

/** A player playing the character [characterId] since [since]. */
internal data class Session(val characterId: UUID, val since: Instant)
