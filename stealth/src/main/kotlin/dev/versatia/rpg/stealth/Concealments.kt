package dev.versatia.rpg.stealth

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.stealth.config.StealthSettings
import dev.versatia.rpg.stealth.effect.SightEffects
import dev.versatia.rpg.stealth.event.StealthEndCause
import dev.versatia.rpg.stealth.event.StealthEndedEvent
import dev.versatia.rpg.stealth.event.StealthHiddenEvent
import dev.versatia.rpg.stealth.event.StealthHideEvent
import dev.versatia.rpg.stealth.event.StealthShownEvent
import dev.versatia.rpg.stealth.event.StealthStartEvent
import dev.versatia.rpg.stealth.event.StealthStartedEvent
import java.util.UUID
import kotlin.math.floor
import kotlin.math.min
import kotlin.time.Duration
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.Plugin

/**
 * Who is in stealth and from whom they are hidden. [check] runs every `check-interval`: once per player it reads the light
 * at their feet, and only for a player in stealth it compares squared distances to every player of their world, from
 * values read once per check. Visibility changes go through `hidePlayer`/`showPlayer` with this plugin as the hider, so
 * another plugin's hiding stays. Server thread only.
 */
@LocalBean
internal class Concealments(private val plugin: Plugin, private val settings: StealthSettings, private val effects: SightEffects) : Listener {
    private val states = HashMap<UUID, State>()

    // Reused by every check, grown to the most crowded world
    private var x = DoubleArray(0)
    private var y = DoubleArray(0)
    private var z = DoubleArray(0)
    private var transmit = DoubleArray(0)
    private var receive = DoubleArray(0)
    private var spectator = BooleanArray(0)

    fun isInStealth(player: Player) = states[player.uniqueId]?.inStealth == true

    fun isHidden(player: Player, viewer: Player) = states[player.uniqueId]?.viewers?.get(viewer.uniqueId)?.hidden == true

    /** Ends the stealth of [player] at once, for [cause], and keeps them seen for [duration] unless more time is left. */
    fun reveal(player: Player, cause: StealthEndCause, duration: Duration) {
        val state = states.getOrPut(player.uniqueId) { State(player) }
        val now = System.nanoTime()
        val until = now + duration.inWholeNanoseconds.coerceIn(0, MAX_REVEAL)
        if (state.revealedUntil == NEVER || until - state.revealedUntil > 0) state.revealedUntil = until
        if (state.inStealth) end(state, cause, now)
    }

    fun check() {
        val now = System.nanoTime()
        val minChange = settings.minChangeInterval.inWholeNanoseconds
        val askViewers = StealthHideEvent.getHandlerList().registeredListeners.isNotEmpty()
        for (world in Bukkit.getWorlds()) {
            val players = world.players
            if (players.isEmpty()) continue
            ensureCapacity(players.size)
            for ((i, player) in players.withIndex()) {
                x[i] = player.x
                y[i] = player.y
                z[i] = player.z
                transmit[i] = TransmitRange.of(player.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE), settings.crouchModifier)
                receive[i] = player.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE)?.value ?: 0.0
                spectator[i] = player.gameMode == GameMode.SPECTATOR
            }
            for ((i, player) in players.withIndex()) {
                val state = states.getOrPut(player.uniqueId) { State(player) }
                val light = world.getBlockAt(floor(x[i]).toInt(), floor(y[i]).toInt(), floor(z[i]).toInt()).lightLevel.toInt()
                update(state, light, spectator[i], now, minChange)
                if (!state.inStealth) continue
                for ((j, viewer) in players.withIndex()) {
                    if (i == j) continue
                    val dx = x[i] - x[j]
                    val dy = y[i] - y[j]
                    val dz = z[i] - z[j]
                    val beyond = !spectator[j] && isBeyondRange(dx * dx + dy * dy + dz * dz, transmit[i], receive[j])
                    settle(state, viewer, beyond, now, minChange, askViewers)
                }
            }
        }
    }

    private fun update(state: State, light: Int, spectator: Boolean, now: Long, minChange: Long) {
        state.dark = isDark(light, state.dark, settings.hideAtMost, settings.showAtLeast)
        val wanted = state.dark && !spectator && hasPassed(now, state.revealedUntil, 0)
        when {
            wanted == state.inStealth -> {}
            spectator -> end(state, StealthEndCause.ENDED, now)
            !hasPassed(now, state.changedAt, minChange) -> {}
            wanted -> start(state, now)
            else -> end(state, StealthEndCause.LIGHT, now)
        }
    }

    private fun start(state: State, now: Long) {
        if (!StealthStartEvent(state.player).callEvent()) return
        state.inStealth = true
        state.changedAt = now
        StealthStartedEvent(state.player).callEvent()
    }

    private fun end(state: State, cause: StealthEndCause, now: Long) {
        state.inStealth = false
        state.changedAt = now
        val shown = state.viewers.values.filter { it.hidden }
        state.viewers.clear()
        for (sight in shown) show(state.player, sight.viewer, cause)
        StealthEndedEvent(state.player, cause).callEvent()
    }

    /** Hides or shows the player of [state] to [viewer] as [beyond] asks, at most once per [minChange] for the pair. */
    private fun settle(state: State, viewer: Player, beyond: Boolean, now: Long, minChange: Long, askViewers: Boolean) {
        val sight = state.viewers[viewer.uniqueId]
        if (beyond == (sight?.hidden == true) || sight != null && !hasPassed(now, sight.changedAt, minChange)) return
        // A denied hide counts as a change, so the event is asked again only after minChange
        val hidden = beyond && (!askViewers || StealthHideEvent(state.player, viewer).callEvent())
        val wasHidden = sight?.hidden == true
        if (sight == null) state.viewers[viewer.uniqueId] = Sight(viewer, hidden, now)
        else {
            sight.hidden = hidden
            sight.changedAt = now
        }
        if (hidden) hide(state.player, viewer) else if (wasHidden) show(state.player, viewer, null)
    }

    private fun hide(player: Player, viewer: Player) {
        viewer.hidePlayer(plugin, player)
        effects.vanished(player, viewer)
        if (StealthHiddenEvent.getHandlerList().registeredListeners.isNotEmpty()) StealthHiddenEvent(player, viewer).callEvent()
    }

    private fun show(player: Player, viewer: Player, ended: StealthEndCause?) {
        viewer.showPlayer(plugin, player)
        if (ended != StealthEndCause.QUIT && ended != StealthEndCause.ENDED) effects.appeared(player, viewer)
        if (StealthShownEvent.getHandlerList().registeredListeners.isNotEmpty()) StealthShownEvent(player, viewer, ended).callEvent()
    }

    private fun ensureCapacity(size: Int) {
        if (x.size >= size) return
        val capacity = maxOf(size, x.size * 2)
        x = DoubleArray(capacity)
        y = DoubleArray(capacity)
        z = DoubleArray(capacity)
        transmit = DoubleArray(capacity)
        receive = DoubleArray(capacity)
        spectator = BooleanArray(capacity)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        val id = event.player.uniqueId
        states.remove(id)?.takeIf { it.inStealth }?.let { end(it, StealthEndCause.QUIT, System.nanoTime()) }
        for (state in states.values) state.viewers.remove(id)
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun endAll() {
        val now = System.nanoTime()
        for (state in states.values) if (state.inStealth) end(state, StealthEndCause.ENDED, now)
        states.clear()
    }

    private class State(val player: Player) {
        var dark = false
        var inStealth = false
        var changedAt = NEVER
        var revealedUntil = NEVER
        val viewers = HashMap<UUID, Sight>()
    }

    /** Whether [viewer] cannot see the player, since [changedAt]. */
    private class Sight(val viewer: Player, var hidden: Boolean, var changedAt: Long)

    companion object {
        /** No change yet: every interval has passed since. */
        const val NEVER = Long.MIN_VALUE

        /** Dark at [hideAtMost] or less, light at [showAtLeast] or more, unchanged between the two. */
        fun isDark(light: Int, wasDark: Boolean, hideAtMost: Int, showAtLeast: Int) = when {
            light <= hideAtMost -> true
            light >= showAtLeast -> false
            else -> wasDark
        }

        /**
         * Vanilla's rule for the locator bar, on squared distances: a dot is shown below the smaller of the two ranges. The
         * transmit range holds vanilla's modifiers bringing it to 0 (a carved pumpkin or a mob head worn, invisibility) and
         * the crouch modifier of `range.crouch-modifier`.
         */
        fun isBeyondRange(distanceSquared: Double, transmitRange: Double, receiveRange: Double): Boolean {
            val range = min(transmitRange, receiveRange)
            return distanceSquared >= range * range
        }

        /** The longest reveal, about 146 years, so that adding it to a `System.nanoTime()` never overflows. */
        private const val MAX_REVEAL = Long.MAX_VALUE / 2

        /** Whether [interval] nanoseconds have passed from [since] to [now], [since] being [NEVER] or a `System.nanoTime()`. */
        fun hasPassed(now: Long, since: Long, interval: Long) = since == NEVER || now - since >= interval
    }
}
