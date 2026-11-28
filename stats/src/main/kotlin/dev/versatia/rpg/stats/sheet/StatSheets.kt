package dev.versatia.rpg.stats.sheet

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent
import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.rpg.stats.Stat
import dev.versatia.rpg.stats.StatsPlugin
import dev.versatia.rpg.stats.config.StatDefinition
import dev.versatia.rpg.stats.config.StatSettings
import dev.versatia.util.scheduler.runTaskLater
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason
import org.bukkit.persistence.PersistentDataType

/**
 * The [Sheets] of the server, and when parts go: a mob's as it leaves the world, a player's as they leave the server.
 * Vanilla drops a player's transient modifiers when they respawn, so they are put on again, at full health after a
 * death. Vanilla also clamps the health a player joins with to the maximum without parts; the health they left with is
 * kept in their file, then given back while the parts come, for a few seconds after the join.
 */
@LocalBean
internal class StatSheets(private val plugin: StatsPlugin, private val settings: StatSettings) : Sheets(plugin, { settings.definitions }), Listener {
    private val health = NamespacedKey(plugin, "health")

    /** The definitions of stats.yml the last start or reload read; null before the start. */
    private var defined: Map<Stat, StatDefinition>? = null

    /** A reload that changed stats.yml fires [StatsChangedEvent] for every player online and every entity with parts whose values it changed. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun announceDefinitions() {
        val before = defined
        defined = settings.definitions
        if (before == null || before == settings.definitions) return
        val entities = VersatiaEngine.onlinePlayers + withParts.mapNotNull { Bukkit.getEntity(it) as? LivingEntity }.filter { it !is Player }
        for (entity in entities) redefined(entity, before)
    }

    @EventHandler
    fun onRemove(event: EntityRemoveFromWorldEvent) {
        val entity = event.entity
        if (entity is LivingEntity && entity !is Player) forget(entity)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        val player = event.player
        player.persistentDataContainer.set(health, PersistentDataType.DOUBLE, player.health)
        forget(player)
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        val saved = player.persistentDataContainer.get(health, PersistentDataType.DOUBLE) ?: return
        player.persistentDataContainer.remove(health)
        if (saved <= player.health) return
        owe(player, saved - player.health)
        plugin.runTaskLater(HEALTH_WINDOW_TICKS) { forgive(player) }
    }

    @EventHandler
    fun onRespawn(event: PlayerPostRespawnEvent) {
        val player = event.player
        reapply(player)
        if (event.respawnReason == RespawnReason.DEATH) player.health = maxHealthOf(player)
    }

    private companion object {
        const val HEALTH_WINDOW_TICKS = 100L
    }
}
