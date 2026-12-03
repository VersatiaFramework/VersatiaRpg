package dev.versatia.rpg.economy.characters

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.economy.store.Purses
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

/** What Economy needs of VersatiaRpg-Characters: a bean with that plugin on the server, [NoCharacters] without it. */
internal interface CharactersLink {
    /** Whose money [player] uses now: the character they play, null while they play none. */
    fun ownerOf(player: Player): UUID?
}

/** Without VersatiaRpg-Characters on the server: the money belongs to the player. */
internal object NoCharacters : CharactersLink {
    override fun ownerOf(player: Player): UUID = player.uniqueId
}

@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharactersBridge(private val characters: Characters) : CharactersLink {
    override fun ownerOf(player: Player) = characters[player]?.id
}

/** With VersatiaRpg-Characters, the money of a deleted character goes with it. */
@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharacterWatch(private val purses: Purses, private val logger: Logger) : Listener {
    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) {
        val character = event.character
        purses.transaction(character.account) { update(character.account) { it.without(character.id) } }
            .onFailureSync { logger.log(Level.SEVERE, "Could not delete the money of the deleted character ${character.id}", it) }
    }
}
