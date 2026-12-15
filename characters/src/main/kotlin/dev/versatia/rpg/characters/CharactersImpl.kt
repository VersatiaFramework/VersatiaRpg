package dev.versatia.rpg.characters

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.selection.SelectionScreen
import dev.versatia.rpg.characters.session.CharacterSessions
import dev.versatia.rpg.characters.skin.Skin
import dev.versatia.rpg.characters.skin.SkinSettings
import dev.versatia.rpg.characters.skin.Skins
import dev.versatia.rpg.characters.store.Rosters
import org.bukkit.entity.Player

/** The [Characters] of the server. */
@ExposeSingleton
internal class CharactersImpl(
    private val settings: CharacterSettings,
    private val sessions: CharacterSessions,
    private val rosters: Rosters,
    private val skins: Skins,
    private val skinSettings: SkinSettings,
    private val screen: SelectionScreen,
    private val texts: CharacterTexts,
) : Characters {
    override val slots get() = settings.slots

    override val classes get() = settings.classes

    override fun className(classId: String) = texts.className(classId)

    override fun className(character: Character) = texts.className(character.classId)

    override fun get(player: Player) = sessions.active(player)

    override fun all(player: Player) = rosters[player].slots.map { it.character }.sortedBy { it.slot }

    override fun play(player: Player, slot: Int) = sessions.play(player, slot)

    override fun play(player: Player, classId: String) = sessions.play(player, classId)

    override fun assignClass(character: Character, classId: String, admin: Boolean) = sessions.assignClass(character, classId, admin)

    override fun clearClass(character: Character) = sessions.clearClass(character)

    override fun refreshSkin(player: Player) {
        skins.refresh(player)
        screen.refreshLooks(player)
    }

    override fun skin(look: String, rank: String): Skin? = skinSettings.catalog.skin(look, rank)

    override fun skinIds() = skinSettings.catalog.skinIds()

    override fun skinFiles() = skinSettings.catalog.files

    override fun skinAt(path: String): Skin? = skinSettings.catalog.skinAt(path)
}
