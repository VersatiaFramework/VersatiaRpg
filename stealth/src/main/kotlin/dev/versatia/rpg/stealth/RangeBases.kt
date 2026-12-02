package dev.versatia.rpg.stealth

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.rpg.stealth.config.StealthSettings
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent

/**
 * Sets the base of every player's `waypoint_transmit_range` and `waypoint_receive_range` to `range.transmit-base` and
 * `range.receive-base`: on joining, and for everyone online at the start and at every reload. Vanilla keeps a base over a
 * respawn, so these are all the moments it can change.
 */
@LocalBean
internal class RangeBases(private val settings: StealthSettings) : Listener {
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun applyToOnline() = VersatiaEngine.onlinePlayers.forEach(::apply)

    @EventHandler(priority = EventPriority.LOWEST)
    fun onJoin(event: PlayerJoinEvent) = apply(event.player)

    private fun apply(player: Player) {
        player.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE)?.baseValue = settings.transmitBase
        player.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE)?.baseValue = settings.receiveBase
    }

    companion object {
        /** Vanilla's base of both ranges for a player, also the attributes' maximum. */
        const val VANILLA = 6.0E7
    }
}
