package dev.versatia.rpg.characters

import java.time.Instant
import java.util.UUID
import kotlin.time.Duration

/**
 * A character of a player, in the slot of its class: made the first time the player plays the class, kept until an
 * admin deletes it. Each character has its own place, inventories, health, food, effects and experience bar. A value
 * is a snapshot; [Characters] hands out the current one.
 */
data class Character(
    val id: UUID,
    /** The UUID of the player whose character it is. */
    val account: UUID,
    /** The class, as `classes` in config.yml names it. */
    val classId: String,
    val createdAt: Instant,
    /** When the player last stopped playing it; null before that ever happened. */
    val lastPlayed: Instant?,
    /** The time played as this character, up to the end of its last session. */
    val playTime: Duration,
)
