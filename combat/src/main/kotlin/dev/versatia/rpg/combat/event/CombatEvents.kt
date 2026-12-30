package dev.versatia.rpg.combat.event

import net.kyori.adventure.text.Component
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import org.bukkit.util.Vector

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

/**
 * Before [player] dodges: they pressed sneak while holding a movement key, and leap along [direction] (flat, length 1,
 * where the keys point) at [strength] blocks per tick, lifted by [lift]. A listener may change the three, or [deny] the
 * dodge, with a reason the player reads; one cancelled without a reason shows `dodge-denied` of messages/combat.yml.
 */
class DodgeEvent(val player: Player, direction: Vector, var strength: Double, var lift: Double) : Event(), Cancellable {
    private var cancelled = false

    /** Where the player leaps; only its flat part counts. A copy: set a new one to change it. */
    var direction: Vector = direction.clone()
        get() = field.clone()
        set(value) {
            field = value.clone()
        }

    /** Why it was denied; null while it is not, or when a plugin cancelled it without a reason. */
    var reason: Component? = null
        private set

    /** Denies it for [reason], which the player reads; an empty component tells them nothing, for a plugin that shows it another way. */
    fun deny(reason: Component) {
        this.reason = reason
        cancelled = true
    }

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
        if (!cancel) reason = null
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] dodged, given [velocity] (a copy). */
class DodgedEvent(val player: Player, val velocity: Vector) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
