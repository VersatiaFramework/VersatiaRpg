package dev.versatia.rpg.skills.bar

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

/**
 * When icons come and go: they are made as a player joins or respawns and when VersatiaRpg-Skills starts or reloads,
 * and taken away as the player leaves and when the plugin stops, before the inventory is saved; a death drops none.
 */
@LocalBean
internal class BarWatch(private val bar: SkillBar) : Listener {
    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) = bar.refresh(event.player, full = true)

    @EventHandler
    fun onRespawn(event: PlayerPostRespawnEvent) = bar.refresh(event.player)

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) = bar.clear(event.player)

    @EventHandler(priority = EventPriority.LOWEST)
    fun onDeath(event: PlayerDeathEvent) {
        bar.strip(event.drops)
        bar.strip(event.itemsToKeep)
    }

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun refreshOnline() = bar.refreshAll(full = true, rebuild = true)

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun clearOnline() = VersatiaEngine.onlinePlayers.forEach(bar::clear)
}
