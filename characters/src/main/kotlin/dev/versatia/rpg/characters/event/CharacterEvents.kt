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

/**
 * Before [player] gets a character in their free [slot], as the first step of playing it. The character has no class,
 * unless a plugin created it by class with [Characters.play][dev.versatia.rpg.characters.Characters.play]: then [classId] is that one.
 */
class CharacterCreateEvent(val player: Player, val slot: Int, val classId: String? = null) : DeniableCharacterEvent() {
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
 * Before [player] takes the skin of [look], a look of the skins folder: the class of [character], `unclassed-look` of
 * config.yml while it has none, or `none` while they play no character (null). A listener may name another look, such as one per season; a look the skins folder lacks leaves the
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
 * Before [player], in the lobby, is shown the mannequin of their [slot]: [character] in it, or null for a free slot. The
 * mannequin wears the skin of [look] (the skins folder `looks`, or `free-slots` for a free slot), the class of the
 * character by default, `unclassed-look` of config.yml when it has none or the slot is free, and [text] floats above it.
 * A listener may name another look, change the text, or cancel the event, which shows no mannequin for that slot.
 */
class CharacterSlotShowEvent(
    val player: Player,
    val slot: Int,
    val character: Character?,
    var look: String,
    var text: Component,
) : Event(), Cancellable {
    /** The class of [character], null for a free slot or a character without one. */
    val classId: String? get() = character?.classId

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

/**
 * Before [character] is given the class [classId]: [player] is its player when they are online, null otherwise, and
 * [admin] tells that an admin changes a class it already has. A plugin may [deny][DeniableCharacterEvent.deny] it,
 * such as a teacher's quest not done. Fired by [Characters.assignClass][dev.versatia.rpg.characters.Characters.assignClass].
 */
class CharacterClassAssignEvent(val player: Player?, val character: Character, val classId: String, val admin: Boolean) : DeniableCharacterEvent() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [character] loses its class, which it has: [player] is its player when they are online, null otherwise. A
 * plugin may [deny][DeniableCharacterEvent.deny] it. Fired by [Characters.clearClass][dev.versatia.rpg.characters.Characters.clearClass].
 */
class CharacterClassClearEvent(val player: Player?, val character: Character) : DeniableCharacterEvent() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * After [character]'s class changed: [previous] is the class it had before, null for a character that had none, and
 * [CharacterClassAssignedEvent.character]'s `classId` is the class it has now, null once the class was taken away. [player]
 * is its player when they are online. The skin of a character played is put on again, and the mannequins of the lobby
 * follow, after this event.
 */
class CharacterClassAssignedEvent(val player: Player?, val character: Character, val previous: String?) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
