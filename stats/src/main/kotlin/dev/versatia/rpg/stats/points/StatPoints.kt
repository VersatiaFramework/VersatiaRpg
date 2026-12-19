package dev.versatia.rpg.stats.points

import org.bukkit.entity.Player

/**
 * The points of the five stats a character holds, saved per character and given to its player as the `character` part
 * of [dev.versatia.rpg.stats.Stats] beside what items and bonuses give. The pool left to give out is derived from the
 * character's experience level (the `points` section of stats.yml), never stored, so setting a level or points is
 * always reflected in it at once. Server thread only; a player's points are loaded while they play the character.
 */
interface StatPoints {
    /** The points of the character [player] plays, null while they play none or their points are not loaded yet. */
    operator fun get(player: Player): CharacterPoints?

    /**
     * The pool left for the character [player] plays to give out: what its level earned minus all its points; negative
     * when it holds more than earned, such as after a lost level. 0 while they play none or their points are not loaded.
     */
    fun available(player: Player): Int

    /**
     * Gives the character [player] plays [amount] points of [stat] (never below 0), saves it and gives it to the
     * player; the pool shrinks or grows by the change at once. False when they play none or their points are not loaded.
     */
    fun set(player: Player, stat: PointStat, amount: Int): Boolean

    /**
     * Saves [value] as the points of the character [player] plays and gives them to the player; false while they play
     * none, their points are not loaded, or [value] gives out more than the character's level earned.
     */
    fun save(player: Player, value: CharacterPoints): Boolean
}
