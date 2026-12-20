package dev.versatia.rpg.combat

import kotlin.time.Duration
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent

/**
 * Combat mode, a bean VersatiaRpg-Combat exposes to the plugins started after it. A player enters it with a hit (dealt
 * or taken, as config.yml says) or from code; every further hit resets its timer to `duration`, and the player leaves
 * it when the timer runs out, at death or on quitting. Server thread only; the events of docs/events.md tell when it
 * starts and ends.
 */
interface Combat {
    /** Whether [player] is in combat mode now. */
    fun isInCombat(player: Player): Boolean

    /** How much longer [player] stays in combat mode, null while they are not in it. */
    fun remaining(player: Player): Duration?

    /**
     * Puts [player] into combat mode for [duration], `duration` of config.yml when null, or resets its timer to that, as a
     * hit does, unless more time is left; false when a plugin cancelled the start (`CombatStartEvent`), true when
     * [player] is in combat mode now.
     */
    fun enter(player: Player, duration: Duration? = null): Boolean

    /** Takes [player] out of combat mode at once; false when they were not in it. */
    fun leave(player: Player): Boolean

    /**
     * How fast the health of [player] comes back now, as a multiple of vanilla's pace: 1.0, vanilla's own pace, outside
     * combat mode; `regeneration.health` of config.yml in it, whose default is 0.3.
     */
    fun healthRegeneration(player: Player): Double

    /**
     * How fast the food of [player] comes back now, as a multiple of vanilla's pace: 1.0, vanilla's own pace, outside
     * combat mode; `regeneration.food` of config.yml in it, whose default is 0.3.
     */
    fun foodRegeneration(player: Player): Double

    /**
     * Tells the damage indicator that [event], a blow a plugin that works out its own critical and piercing blows is
     * dealing, is [critical] and [piercing], so that it shows in the colour of such a blow; the event itself carries
     * neither (`isCritical` is vanilla's alone, and a blow that ignores armour is a damage type). Call it while the
     * event is handled, any priority before MONITOR; it counts for that event only. Flag every blow such a plugin deals:
     * a flagged blow shows as critical by [critical] alone, never by vanilla's (an arrow of a full draw is one).
     */
    fun flagBlow(event: EntityDamageByEntityEvent, critical: Boolean, piercing: Boolean)

    /**
     * Works out again, a tick from now, how [player] aims a bow (`BowAimEvent`) and marks the bows they hold with the
     * draw time: call it when something your handler of that event reads has changed.
     */
    fun refreshBows(player: Player)
}
