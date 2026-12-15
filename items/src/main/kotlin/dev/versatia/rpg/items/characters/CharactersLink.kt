package dev.versatia.rpg.items.characters

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterClassAssignedEvent
import dev.versatia.rpg.characters.event.CharacterDeselectedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.items.use.ItemUse
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener

/** What Items needs of VersatiaRpg-Characters: a bean with that plugin on the server, [NoCharacters] without it. */
internal interface CharactersLink {
    /** Whether VersatiaRpg-Characters is on the server. */
    val onServer: Boolean

    /** The class ids of config.yml of VersatiaRpg-Characters. */
    val classes: List<String>

    /** The class of the character [player] plays, null while they play none. */
    fun classOf(player: Player): String?

    fun className(classId: String): Component
}

/** Without VersatiaRpg-Characters on the server: no class, and nobody plays one. */
internal object NoCharacters : CharactersLink {
    override val onServer = false

    override val classes = emptyList<String>()

    override fun classOf(player: Player): String? = null

    override fun className(classId: String) = Component.text(classId)
}

@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class CharactersBridge(private val characters: Characters) : CharactersLink {
    override val onServer = true

    override val classes get() = characters.classes

    override fun classOf(player: Player) = characters[player]?.classId

    override fun className(classId: String) = characters.className(classId)
}

/** With VersatiaRpg-Characters, a change of character checks again what the player wears and holds, for the classes items require. */
@ConditionalOnPlugin("VersatiaRpg-Characters")
@LocalBean
internal class ClassWatch(private val use: ItemUse) : Listener {
    @EventHandler
    fun onSelected(event: CharacterSelectedEvent) = use.schedule(event.player, requirements = true)

    @EventHandler
    fun onDeselected(event: CharacterDeselectedEvent) = use.schedule(event.player, requirements = true)

    /** A class given to a character changes what its player may use, when they play it; [CharacterClassAssignedEvent] has no player offline. */
    @EventHandler
    fun onClassAssigned(event: CharacterClassAssignedEvent) {
        event.player?.let { use.schedule(it, requirements = true) }
    }
}
