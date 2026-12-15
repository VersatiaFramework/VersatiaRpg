package dev.versatia.rpg.characters

import java.time.Instant
import java.util.UUID
import kotlin.time.Duration

/**
 * A character of a player, in one of their numbered slots: made the first time the player plays the slot, kept until an
 * admin deletes it. It has no class until a plugin gives it one ([Characters.assignClass]). Each character has its own
 * place, inventories, health, food, effects and experience bar. A value is a snapshot; [Characters] hands out the current one.
 */
data class Character(
    val id: UUID,
    /** The UUID of the player whose character it is. */
    val account: UUID,
    /** The slot of the player it lives in, from 1; one character at most per slot. */
    val slot: Int,
    /** The class, as `classes` in config.yml names it; null while it has none. */
    val classId: String?,
    val createdAt: Instant,
    /** When the player last stopped playing it; null before that ever happened. */
    val lastPlayed: Instant?,
    /** The time played as this character, up to the end of its last session. */
    val playTime: Duration,
)
