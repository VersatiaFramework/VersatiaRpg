package dev.versatia.rpg.combat.event

import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/**
 * Before [player] enters combat mode, by a hit with [opponent] (dealt or taken), or from code when [opponent] is null.
 * Cancelled, the player stays out of combat mode; the hit itself is not affected. A hit that only resets the timer of
 * combat mode fires nothing. All events: docs/events.md.
 */
class CombatStartEvent(val player: Player, val opponent: LivingEntity?) : Event(), Cancellable {
    private var cancelled = false

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] entered combat mode, by a hit with [opponent], or from code when [opponent] is null. */
class CombatStartedEvent(val player: Player, val opponent: LivingEntity?) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] left combat mode, for [cause]. */
class CombatEndedEvent(val player: Player, val cause: CombatEndCause) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** Why combat mode ended. */
enum class CombatEndCause {
    /** Its timer ran out: no hit reset it for `duration`. */
    EXPIRED,

    /** The player died. */
    DEATH,

    /** The player left the server. */
    QUIT,

    /** A plugin ended it (`Combat.leave`), or VersatiaRpg-Combat stopped. */
    ENDED,
}
