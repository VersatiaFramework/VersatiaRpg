package dev.versatia.rpg.stealth.event

import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/**
 * Before [player] enters stealth, the dark around them reaching `light.hide-at-most`. Cancelled, they stay seen, and the
 * event fires again at the next check while it stays dark. All events: docs/events.md.
 */
class StealthStartEvent(val player: Player) : Event(), Cancellable {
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

/** After [player] entered stealth; from now on they are hidden from everyone beyond the range of their locator bar dot. */
class StealthStartedEvent(val player: Player) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [player], in stealth, is hidden from [viewer], who is beyond the range of their locator bar dot. Cancelled,
 * [viewer] keeps seeing them (one who notices hidden players), and the event fires again after `min-change-interval`.
 */
class StealthHideEvent(val player: Player, val viewer: Player) : Event(), Cancellable {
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

/**
 * Before [creature] is kept from targeting [player], who is in stealth beyond their transmit range from it, or loses them
 * as its target. Cancelled, [creature] sees them (a creature that notices hidden players), and the event fires again at
 * its next try or the next check. Fired only while a plugin listens to it.
 */
class StealthCreatureHideEvent(val player: Player, val creature: Mob) : Event(), Cancellable {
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

/** After stealth hid [player] from [viewer], who no longer sees them; fired only while a plugin listens to it. */
class StealthHiddenEvent(val player: Player, val viewer: Player) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * After stealth stopped hiding [player] from [viewer], who sees them again unless another plugin hides them: [ended] is
 * null when [viewer] came within range, or why stealth ended, before [StealthEndedEvent]. Fired only while a plugin
 * listens to it.
 */
class StealthShownEvent(val player: Player, val viewer: Player, val ended: StealthEndCause?) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] left stealth, for [cause]; everyone who could not see them sees them again. */
class StealthEndedEvent(val player: Player, val cause: StealthEndCause) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** Why stealth ended. */
enum class StealthEndCause {
    /** The light around the player reached `light.show-at-least`. */
    LIGHT,

    /** The player hit a creature. */
    ATTACK,

    /** The player shot with a bow or a crossbow or threw a trident. */
    SHOT,

    /** The player was hit by a creature or its projectile. */
    HIT,

    /** The player stopped sneaking. */
    STAND_UP,

    /** A plugin revealed the player (`Stealth.reveal`). */
    REVEALED,

    /** The player left the server. */
    QUIT,

    /** The player became a spectator, or VersatiaRpg-Stealth stopped. */
    ENDED,
}
