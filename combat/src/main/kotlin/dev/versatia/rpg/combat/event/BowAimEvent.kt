package dev.versatia.rpg.combat.event

import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/**
 * How [player] aims a bow now, for a plugin to change for them: [drawTime], the seconds a full draw takes (`bow.draw-time`
 * of config.yml, vanilla's is 1; rounded to 0.05 and kept within 0.25 to 3 after the event), and [spread], the standard
 * deviation in degrees of an arrow's stray along each axis (`bow.spread`, 0 for none). Fired on the server thread
 * whenever either is needed: when what the player holds changes, at `Combat.refreshBows`, at every shot and, for the full draw mark, every tick of a
 * draw, so handlers
 * answer quickly and the same for the same state. All events: docs/events.md.
 */
class BowAimEvent(val player: Player, var drawTime: Double, var spread: Double) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
