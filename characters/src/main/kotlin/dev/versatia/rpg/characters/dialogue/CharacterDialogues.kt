package dev.versatia.rpg.characters.dialogue

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.npcs.dialogue.Dialogues
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.session.CharacterSessions
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

/**
 * With VersatiaNpcs on the server, dialogues remember per character: a player's conversations use the progress of the
 * character they play, and none while they play none, in the lobby; a deleted character's progress goes with it.
 */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class CharacterDialogues(private val dialogues: Dialogues, private val sessions: CharacterSessions) : Listener {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register() = dialogues.owner { sessions.active(it)?.id }

    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) = dialogues.forget(event.character.account, event.character.id)
}
