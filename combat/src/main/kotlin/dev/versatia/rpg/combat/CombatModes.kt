package dev.versatia.rpg.combat

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.rpg.combat.event.CombatEndCause
import dev.versatia.rpg.combat.event.CombatEndedEvent
import dev.versatia.rpg.combat.event.CombatStartEvent
import dev.versatia.rpg.combat.event.CombatStartedEvent
import dev.versatia.task.PluginScope
import dev.versatia.task.keyedJobs
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlin.time.toKotlinDuration
import kotlinx.coroutines.delay
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerQuitEvent

/** Who is in combat mode until when; a job per player ends it when its time is up. Server thread only. */
@LocalBean
internal class CombatModes(scope: PluginScope, private val settings: CombatSettings, private val messages: Messages) : Listener {
    private val ends = ConcurrentHashMap<UUID, Instant>()
    private val timers = scope.keyedJobs<UUID>()

    fun isInCombat(player: Player) = ends.containsKey(player.uniqueId)

    fun remaining(player: Player) = ends[player.uniqueId]?.let { java.time.Duration.between(Instant.now(), it).toKotlinDuration().coerceAtLeast(Duration.ZERO) }

    /** Starts combat mode for [duration], or resets its timer to that unless more time is left; false when a plugin cancelled the start. */
    fun enter(player: Player, opponent: LivingEntity?, duration: Duration = settings.duration): Boolean {
        val current = ends[player.uniqueId]
        if (current == null && !CombatStartEvent(player, opponent).callEvent()) return false
        val end = maxOf(current ?: Instant.MIN, Instant.now().plus(duration.toJavaDuration()))
        ends[player.uniqueId] = end
        timers.launch(player.uniqueId) {
            delay(java.time.Duration.between(Instant.now(), end).toKotlinDuration())
            end(player, CombatEndCause.EXPIRED)
        }
        if (current == null) {
            if (settings.notify) messages["started"].send(player)
            CombatStartedEvent(player, opponent).callEvent()
        }
        return true
    }

    /** Ends combat mode of [player] for [cause]; false when they were not in it. */
    fun leave(player: Player, cause: CombatEndCause): Boolean {
        if (!ends.containsKey(player.uniqueId)) return false
        timers.cancel(player.uniqueId)
        return end(player, cause)
    }

    private fun end(player: Player, cause: CombatEndCause): Boolean {
        ends.remove(player.uniqueId) ?: return false
        if (settings.notify && cause != CombatEndCause.QUIT) messages["ended"].send(player)
        CombatEndedEvent(player, cause).callEvent()
        return true
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        leave(event.player, CombatEndCause.QUIT)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onDeath(event: PlayerDeathEvent) {
        leave(event.player, CombatEndCause.DEATH)
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun endAll() = VersatiaEngine.onlinePlayers.forEach { leave(it, CombatEndCause.ENDED) }
}
