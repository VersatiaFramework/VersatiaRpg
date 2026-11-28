package dev.versatia.rpg.characters.session

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.state.Death
import dev.versatia.rpg.characters.state.PlayerStates
import dev.versatia.rpg.characters.store.Roster
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerJoinEvent

/**
 * The state of the character each player plays, put into their roster for the database: when they leave, every minute
 * and at a switch. Never while a switch is being saved, whose transaction holds the state of the character left; and a
 * player lying dead is captured as vanilla's respawn would leave them.
 */
@LocalBean
internal class LiveStates : Listener {
    /** The players whose switch is being saved. */
    val switching: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val deaths = HashMap<UUID, Death>()

    /** [roster] with the state [player] has now as that of the character they play; the same while they play none or switch. */
    fun into(roster: Roster, player: Player): Roster {
        val active = roster.active ?: return roster
        if (player.uniqueId in switching) return roster
        val stash = PlayerStates.capture(player, deaths[player.uniqueId])
        return roster.update(active) { it.copy(stash = stash) }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onDeath(event: PlayerDeathEvent) {
        deaths[event.player.uniqueId] = Death(event.newLevel, event.newTotalExp, event.keepLevel)
    }

    @EventHandler
    fun onRespawn(event: PlayerPostRespawnEvent) {
        deaths -= event.player.uniqueId
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onJoin(event: PlayerJoinEvent) {
        deaths -= event.player.uniqueId
    }
}
