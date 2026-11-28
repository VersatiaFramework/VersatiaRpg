package dev.versatia.rpg.skills.characters

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterSelectEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.skills.bar.SkillBar
import dev.versatia.rpg.skills.store.SkillSets
import java.util.UUID
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

/** What Skills needs of VersatiaRpg-Characters: a bean with that plugin on the server, [NoCharacters] without it. */
internal interface CharactersLink {
    /** Whose skills [player] uses now: the character they play, null while they play none. */
    fun ownerOf(player: Player): UUID?
}

/** Without VersatiaRpg-Characters on the server: the skills belong to the player. */
internal object NoCharacters : CharactersLink {
    override fun ownerOf(player: Player): UUID = player.uniqueId
}

@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharactersBridge(private val characters: Characters) : CharactersLink {
    override fun ownerOf(player: Player) = characters[player]?.id
}

/**
 * With VersatiaRpg-Characters, the icons go before the character a player plays is put away, so that its inventory is
 * saved without them, and the bar shows the skills of the character played next; the skills of a deleted character go
 * with it.
 */
@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharacterWatch(private val bar: SkillBar, private val sets: SkillSets) : Listener {
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onSelect(event: CharacterSelectEvent) = bar.clear(event.player)

    @EventHandler
    fun onSelected(event: CharacterSelectedEvent) = bar.refresh(event.player, full = true)

    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) {
        sets.forget(event.character.account, event.character.id)
    }
}
