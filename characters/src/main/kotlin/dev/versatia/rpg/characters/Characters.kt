package dev.versatia.rpg.characters

import dev.versatia.rpg.characters.skin.Skin
import java.util.concurrent.CompletableFuture
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player

/**
 * The characters of the players, a bean VersatiaRpg-Characters exposes to the plugins started after it. Server thread
 * only. The events of docs/events.md tell when a character is created, played, left or deleted.
 */
interface Characters {
    /** How many character slots each player has (`slots` in config.yml): the slots 1 to this number. */
    val slots: Int

    /** The class ids of `classes` in config.yml, in order: the classes a character may be given, none of them chosen at its creation. */
    val classes: List<String>

    /** The name of the class [classId] as players read it, from messages/characters.yml; the bare id for a class config.yml does not list. */
    fun className(classId: String): Component

    /** The character [player] plays, null while they play none. */
    operator fun get(player: Player): Character?

    /** The name of the class of [character] as players read it; `class.unassigned` of the messages while it has none. */
    fun className(character: Character): Component

    /** The characters of [player], in the order of their slots. */
    fun all(player: Player): List<Character>

    /**
     * Makes [player] play their character in [slot] (1 to [slots], or any slot already holding a character), creating
     * it first, without a class, when the slot is free, with the checks, events and messages of `/character play`; the
     * change is done a moment later, once it is saved.
     */
    fun play(player: Player, slot: Int)

    /**
     * Makes [player] play their character of [classId]; when they have none of it yet, it is created in their first free
     * slot with that class from the start, firing [CharacterCreateEvent][dev.versatia.rpg.characters.event.CharacterCreateEvent]
     * with its `classId`. Kept for plugins written before characters had slots; the rest of what [play] says holds.
     */
    fun play(player: Player, classId: String)

    /**
     * Gives [character] the class [classId], which `classes` in config.yml lists. A character that has a class keeps it
     * unless [admin] is true, which changes it, so only an admin command or a plugin acting for one passes it.
     * [CharacterClassAssignEvent][dev.versatia.rpg.characters.event.CharacterClassAssignEvent] fires first and may
     * deny it; once it is saved, [CharacterClassAssignedEvent][dev.versatia.rpg.characters.event.CharacterClassAssignedEvent]
     * follows and the skin of the character, if its player plays it, is put on again. The future completes on the
     * server thread with what happened; it works for a player offline too. Nothing of the character's state changes:
     * it keeps the start it had without a class.
     */
    fun assignClass(character: Character, classId: String, admin: Boolean = false): CompletableFuture<AssignResult>

    /**
     * Takes the class away from [character], which then has none: its look is `unclassed-look` again, and the skills it
     * was taught stay. Only an admin command or a plugin acting for one calls it. A plugin may
     * [deny][dev.versatia.rpg.characters.event.CharacterClassClearEvent] it first; once it is saved,
     * [CharacterClassAssignedEvent][dev.versatia.rpg.characters.event.CharacterClassAssignedEvent] follows with a null
     * class. The future completes on the server thread with what happened; it works for a player offline too.
     */
    fun clearClass(character: Character): CompletableFuture<ClearResult>

    /**
     * Puts on [player] the skin of their look again, for their rank now: after their rank changed, or after what a
     * plugin names in [CharacterSkinChangeEvent][dev.versatia.rpg.characters.event.CharacterSkinChangeEvent] did. In the
     * lobby, their mannequins take the skins and texts their slots give now too, firing
     * [CharacterSlotShowEvent][dev.versatia.rpg.characters.event.CharacterSlotShowEvent] again.
     */
    fun refreshSkin(player: Player)

    /**
     * The skin of [look] for [rank], the look's default one when it has none for [rank]; null when no file of the skins
     * folder gives the look a skin. A plugin naming a look of its own, such as one per season, defines it in a file of the
     * folder and reads it here. Server thread only.
     */
    fun skin(look: String, rank: String = "default"): Skin?

    /** Every look of the skins folder with the ranks it has a skin for, the default rank among them. Server thread only. */
    fun skinIds(): Map<String, Set<String>>

    /**
     * Every file of the skins folder that gives a skin, by its name without `.yml` and in the order of the names, with
     * the paths of its skins: `looks/<look>/<rank>` and `free-slots/<look>/<rank>`. For a plugin letting a person
     * choose a skin file by file; read a chosen one with [skinAt]. Server thread only.
     */
    fun skinFiles(): Map<String, List<String>>

    /**
     * The skin at [path] as [skinFiles] names it, whichever file gives it: of exactly the rank of a look or a free slot,
     * unlike [skin], which falls back on the default one. Null when no file gives a skin there. Server thread only.
     */
    fun skinAt(path: String): Skin?
}

/** What [Characters.assignClass] did. */
enum class AssignResult {
    /** The class was given. */
    ASSIGNED,

    /** `classes` of config.yml does not list it. */
    UNKNOWN_CLASS,

    /** The character has a class already and `admin` was not set. */
    HAS_CLASS,

    /** The character is gone: it was deleted. */
    NO_CHARACTER,

    /** A plugin denied [CharacterClassAssignEvent][dev.versatia.rpg.characters.event.CharacterClassAssignEvent]. */
    DENIED,
}

/** What [Characters.clearClass] did. */
enum class ClearResult {
    /** The class was taken away. */
    CLEARED,

    /** The character has no class. */
    NO_CLASS,

    /** The character is gone: it was deleted. */
    NO_CHARACTER,

    /** A plugin denied [CharacterClassClearEvent][dev.versatia.rpg.characters.event.CharacterClassClearEvent]. */
    DENIED,
}
