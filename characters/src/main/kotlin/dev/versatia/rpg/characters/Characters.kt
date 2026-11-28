package dev.versatia.rpg.characters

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
}
