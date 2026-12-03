package dev.versatia.rpg.economy

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterDeselectedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Keeps the wallets in step with the characters: a wallet is loaded when its character is selected, saved and forgotten
 * when the character is left or the player quits, and deleted with the character.
 */
@LocalBean
internal class WalletLifecycle(
    private val characters: Characters,
    private val wallets: Wallets,
    private val logger: Logger,
) : Listener {
    /** Loads the wallets of the characters already being played, as after a plugin reload. */
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun loadPlayed() {
        VersatiaEngine.onlinePlayers.forEach { player -> characters.get(player)?.let { load(it.id) } }
    }

    @EventHandler
    fun onSelected(event: CharacterSelectedEvent) = load(event.character.id)

    @EventHandler
    fun onDeselected(event: CharacterDeselectedEvent) = forget(event.character.id)

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        characters.get(event.player)?.let { forget(it.id) }
    }

    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) {
        val characterId = event.character.id
        wallets.delete(characterId).onFailureSync { failure ->
            logger.log(Level.SEVERE, "Could not delete the wallet of the deleted character $characterId.", failure)
        }
    }

    private fun load(characterId: UUID) {
        wallets.load(characterId).onFailureSync { failure ->
            logger.log(Level.SEVERE, "Could not load the wallet of character $characterId.", failure)
        }
    }

    private fun forget(characterId: UUID) {
        if (characterId !in wallets) return
        wallets.evict(characterId).onFailureSync { failure ->
            logger.log(Level.SEVERE, "Could not save the wallet of character $characterId.", failure)
        }
    }
}
