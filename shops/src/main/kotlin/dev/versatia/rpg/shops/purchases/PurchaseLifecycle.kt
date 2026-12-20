package dev.versatia.rpg.shops.purchases

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

/** Keeps the purchases in step with the characters: read when one is selected, deleted with the character. */
@LocalBean
internal class PurchaseLifecycle(
    private val characters: Characters,
    private val purchases: Purchases,
) : Listener {
    /** Reads the purchases of the characters already being played, as after a plugin reload. */
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun loadPlayed() {
        VersatiaEngine.onlinePlayers.forEach { player -> characters.get(player)?.let { purchases.load(it.id) } }
    }

    @EventHandler
    fun onSelected(event: CharacterSelectedEvent) = purchases.load(event.character.id)

    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) = purchases.delete(event.character.id)
}
