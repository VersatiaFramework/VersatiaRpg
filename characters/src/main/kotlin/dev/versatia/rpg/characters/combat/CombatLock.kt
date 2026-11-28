package dev.versatia.rpg.characters.combat

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.event.CharacterSelectEvent
import dev.versatia.rpg.combat.Combat
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

/** With VersatiaRpg-Combat on the server, a player in combat mode cannot change, nor create, a character. */
@ConditionalOnPlugin("VersatiaRpg-Combat")
@LocalBean
internal class CombatLock(private val combat: Combat, private val texts: CharacterTexts) : Listener {
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    fun onSelect(event: CharacterSelectEvent) {
        val left = combat.remaining(event.player) ?: return
        event.deny(texts.get("play.in-combat", texts.secondsLeft(left)))
    }
}
