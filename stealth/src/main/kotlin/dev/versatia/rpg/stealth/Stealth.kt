package dev.versatia.rpg.stealth

import kotlin.time.Duration
import org.bukkit.entity.Player

/**
 * Stealth, a bean VersatiaRpg-Stealth exposes to the plugins started after it. A player in the dark is in stealth and hidden
 * from every player beyond the range of their locator bar dot (the smaller of the hidden player's
 * `waypoint_transmit_range` and the viewer's `waypoint_receive_range`); an attack, a shot, a hit taken or standing up from
 * sneaking shows them to everyone for `reveal.duration`. Server thread only; the events of docs/events.md tell when stealth starts and ends.
 */
interface Stealth {
    /** Whether [player] is in stealth now. */
    fun isInStealth(player: Player): Boolean

    /** Whether [player] is hidden from [viewer] now by stealth; another plugin may hide them as well. */
    fun isHidden(player: Player, viewer: Player): Boolean

    /**
     * Shows [player] to everyone for [duration], `reveal.duration` of config.yml when null, or starts that time again, as
     * an attack does, unless more time is left: a plugin's own weapon or skill calls it.
     */
    fun reveal(player: Player, duration: Duration? = null)
}
