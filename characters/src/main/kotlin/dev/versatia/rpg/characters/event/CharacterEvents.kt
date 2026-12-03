package dev.versatia.rpg.characters.event

import dev.versatia.rpg.characters.Character
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/**
 * A character event another plugin may [deny]: what it announces does not happen, and the player reads [reason], a
 * whole sentence from the denying plugin's messages, or VersatiaRpg-Characters' own sentence when a plugin cancels the
 * event without one. All events: docs/events.md.
 */
abstract class DeniableCharacterEvent : Event(), Cancellable {
    private var cancelled = false

    /** Why it was denied; null while it is not, or when a plugin cancelled it without a reason. */
    var reason: Component? = null
        private set

    fun deny(reason: Component) {
        this.reason = reason
        cancelled = true
    }

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
        if (!cancel) reason = null
    }
}

/** Before [player] gets a character of [classId] in its free slot, as the first step of playing it. */
class CharacterCreateEvent(val player: Player, val classId: String) : DeniableCharacterEvent() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [player] starts playing [target] instead of [current], null while they play none. A [target] that
 * [CharacterCreateEvent] has just allowed is not saved yet.
 */
class CharacterSelectEvent(val player: Player, val current: Character?, val target: Character) : DeniableCharacterEvent() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [character] was created for [player], who plays it by then; [CharacterSelectedEvent] follows. */
class CharacterCreatedEvent(val player: Player, val character: Character) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [character] became the one [player] plays: they joined the server playing it, or switched to it. */
class CharacterSelectedEvent(val player: Player, val character: Character) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] stopped playing [character] without leaving the server, its state put away; another one follows. */
class CharacterDeselectedEvent(val player: Player, val character: Character) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [player] takes the skin of [look], a look of the skins folder: the class of [character], or `none` while they play
 * no character (null). A listener may name another look, such as one per season; a look the skins folder lacks leaves the
 * player their own skin. Cancelled, the player keeps the skin they have. Characters puts the skin on when a character
 * becomes the one a player plays, a moment after they join, at every reload and when a plugin asks
 * ([Characters.refreshSkin][dev.versatia.rpg.characters.Characters.refreshSkin]).
 */
class CharacterSkinChangeEvent(val player: Player, val character: Character?, var look: String) : Event(), Cancellable {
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
 * After [player] came to play no character: they joined without one, their character was put away as they joined
 * (`resume-last-character: false`) or deleted. They stand in the lobby if lobby.yml has one for them, before the
 * mannequins of the selection screen, if it has those; [CharacterSelectedEvent] is when they leave it.
 */
class LobbyEnteredEvent(val player: Player) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [player], in the lobby, is shown the mannequin of their slot of [classId]: [character] in it, or null for a
 * free slot. The mannequin wears the skin of [look] (the skins folder `looks`, or `free-slots` for a free slot), its class by
 * default, and [text] floats above it. A listener may name another look, change the text, or cancel the event, which
 * shows no mannequin for that slot.
 */
class CharacterSlotShowEvent(
    val player: Player,
    val classId: String,
    val character: Character?,
    var look: String,
    var text: Component,
) : Event(), Cancellable {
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

/** After an admin deleted [character]; its player may be offline. */
class CharacterDeletedEvent(val character: Character) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
