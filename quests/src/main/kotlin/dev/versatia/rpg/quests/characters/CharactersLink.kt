package dev.versatia.rpg.quests.characters

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.quests.store.Progresses
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

/** What Quests needs of VersatiaRpg-Characters: a bean with that plugin on the server, [NoCharacters] without it. */
internal interface CharactersLink {
    /** Whose quests [player] runs now: the character they play, null while they play none. */
    fun ownerOf(player: Player): UUID?
}

/** Without VersatiaRpg-Characters on the server: the quests belong to the player. */
internal object NoCharacters : CharactersLink {
    override fun ownerOf(player: Player): UUID = player.uniqueId
}

@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharactersBridge(private val characters: Characters) : CharactersLink {
    override fun ownerOf(player: Player) = characters[player]?.id
}

/** With VersatiaRpg-Characters, the quests of a deleted character go with it. */
@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharacterWatch(private val progresses: Progresses, private val logger: Logger) : Listener {
    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) {
        val character = event.character
        progresses.transaction(character.account) { update(character.account) { it.without(character.id) } }
            .onFailureSync { logger.log(Level.SEVERE, "Could not delete the quests of the deleted character ${character.id}", it) }
    }
}
