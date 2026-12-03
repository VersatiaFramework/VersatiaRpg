package dev.versatia.rpg.stealth

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.stealth.config.StealthSettings
import dev.versatia.rpg.stealth.event.StealthCreatureHideEvent
import java.util.UUID
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityTargetEvent
import org.bukkit.event.player.PlayerQuitEvent

/**
 * Creatures and players in stealth, as `hide-from-creatures` of config.yml asks: a creature does not take as its target a
 * player in stealth who is beyond the player's transmit range from it (creatures have no locator bar, so their receive
 * range counts for nothing), and one chasing such a player loses them at the next check. A target a plugin sets stays.
 * The creatures chasing players are remembered from their target events, so a check touches only them. Server thread only.
 */
@LocalBean
internal class CreatureSight(private val concealments: Concealments, private val settings: StealthSettings) : Listener {
    private val chasers = HashMap<UUID, HashSet<Mob>>()

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onTarget(event: EntityTargetEvent) {
        val creature = event.entity as? Mob ?: return
        val player = event.target as? Player ?: return
        if (event.reason == EntityTargetEvent.TargetReason.CUSTOM || !settings.hideFromCreatures) return
        if (isHiddenFrom(player, creature)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onTargetTaken(event: EntityTargetEvent) {
        val creature = event.entity as? Mob ?: return
        val player = event.target as? Player ?: return
        chasers.getOrPut(player.uniqueId) { HashSet() }.add(creature)
    }

    /** Takes every player in stealth from the creatures chasing them beyond their range, and forgets finished chases. */
    fun check() {
        val iterator = chasers.entries.iterator()
        while (iterator.hasNext()) {
            val (id, creatures) = iterator.next()
            creatures.removeIf { !it.isValid || it.target?.uniqueId != id }
            val player = creatures.firstOrNull()?.target as? Player
            if (player != null && settings.hideFromCreatures && concealments.isInStealth(player)) creatures.removeIf { creature ->
                isHiddenFrom(player, creature).also { if (it) creature.target = null }
            }
            if (creatures.isEmpty()) iterator.remove()
        }
    }

    private fun isHiddenFrom(player: Player, creature: Mob): Boolean {
        if (!concealments.isInStealth(player) || player.world != creature.world) return false
        val range = TransmitRange.of(player.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE), settings.crouchModifier)
        if (player.location.distanceSquared(creature.location) < range * range) return false
        return StealthCreatureHideEvent.getHandlerList().registeredListeners.isEmpty() || StealthCreatureHideEvent(player, creature).callEvent()
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        chasers.remove(event.player.uniqueId)
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun forget() = chasers.clear()
}
