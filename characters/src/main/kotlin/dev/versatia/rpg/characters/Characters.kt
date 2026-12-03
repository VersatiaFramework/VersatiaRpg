package dev.versatia.rpg.characters

import dev.versatia.rpg.characters.skin.Skin
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player

/**
 * The characters of the players, a bean VersatiaRpg-Characters exposes to the plugins started after it. Server thread
 * only. The events of docs/events.md tell when a character is created, played, left or deleted.
 */
interface Characters {
    /** The class ids of `classes` in config.yml, in order: one character slot each. */
    val classes: List<String>

    /** The name of the class [classId] as players read it, from messages/characters.yml; the bare id for a class config.yml does not list. */
    fun className(classId: String): Component

    /** The character [player] plays, null while they play none. */
    operator fun get(player: Player): Character?

    /** The characters of [player], in the order of [classes]; those of a class config.yml no longer lists come last. */
    fun all(player: Player): List<Character>

    /**
     * Makes [player] play their character of [classId], creating it first when its slot is free, with the checks,
     * events and messages of `/character play`; the change is done a moment later, once it is saved.
     */
    fun play(player: Player, classId: String)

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
