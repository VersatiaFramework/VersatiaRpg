package dev.versatia.rpg.stats.points

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.ExposeSingleton
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.characters.event.CharacterDeletedEvent
import dev.versatia.rpg.characters.event.CharacterDeselectedEvent
import dev.versatia.rpg.characters.event.CharacterSelectedEvent
import dev.versatia.rpg.stats.Stats
import dev.versatia.rpg.stats.config.PointSettings
import dev.versatia.rpg.stats.icon.StatsIconSlot
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent

/**
 * The [StatPoints] of the server: a character's points are loaded from the database when it is selected, dropped and
 * saved when it is left or its player leaves, and given to the player as the part [SOURCE] of [Stats]. A stat the
 * server's stats.yml lacks gets nothing. Registered only while VersatiaRpg-Characters and VersatiaModule-Database
 * are on the server.
 */
@ExposeSingleton
@ConditionalOnPlugin("VersatiaRpg-Characters", "VersatiaModule-Database")
internal class StatPointsImpl(
    private val points: CharacterPointStore,
    private val characters: Characters,
    private val stats: Stats,
    private val settings: PointSettings,
    private val icon: StatsIconSlot,
    private val logger: Logger,
) : StatPoints, Listener {
    private val loaded = LoadedPoints(points)

    override fun get(player: Player) = characters[player]?.let { loaded[it.id] }

    /** Whether the points of [player] are there, and if not, why; points that failed to load are loaded again. */
    fun check(player: Player): PointsState {
        val character = characters[player] ?: return PointsState.NO_CHARACTER
        return loaded.stateOf(character.id).also { if (it == PointsState.FAILED) select(player) }
    }

    override fun available(player: Player): Int {
        val own = get(player) ?: return 0
        return PointPool.available(player.level, own.total, settings.starting, settings.perLevel)
    }

    override fun set(player: Player, stat: PointStat, amount: Int): Boolean {
        val character = characters[player] ?: return false
        if (!loaded.change(character.id) { it.with(stat, amount.coerceAtLeast(0)) }) return false
        apply(player)
        return true
    }

    override fun save(player: Player, value: CharacterPoints): Boolean {
        val character = characters[player] ?: return false
        val cleaned = value.copy(id = character.id).clamped()
        if (!Allocation.canConfirm(player.level, cleaned, settings.starting, settings.perLevel)) return false
        if (!loaded.change(character.id) { cleaned }) return false
        apply(player)
        return true
    }

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun applyOnline() = VersatiaEngine.onlinePlayers.forEach(::select)

    @EventHandler
    fun onSelected(event: CharacterSelectedEvent) = select(event.player)

    @EventHandler
    fun onDeselected(event: CharacterDeselectedEvent) {
        stats.remove(event.player, SOURCE)
        forget(event.character.id)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        characters[event.player]?.let { forget(it.id) }
    }

    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) {
        loaded.drop(event.character.id)
        points.delete(event.character.id)
        // Deleting the played character fires no deselect: its part and icon must go here, unless another character is played already.
        VersatiaEngine.playerOrNull(event.character.account)?.let { player ->
            val current = characters[player]
            if (current == null || current.id == event.character.id) stats.remove(player, SOURCE)
        }
    }

    private fun forget(id: UUID) {
        loaded.drop(id)
        points.evict(id)
    }

    private fun select(player: Player) {
        val character = characters[player] ?: return
        fun plays() = player.isOnline && characters[player]?.id == character.id
        loaded.loading(character.id)
        points.load(character.id)
            .thenSync {
                if (plays()) {
                    loaded.loaded(character.id, it)
                    apply(player)
                }
            }
            .onFailureSync { error ->
                if (plays()) loaded.failed(character.id)
                logger.log(Level.SEVERE, "The points of character ${character.id} of ${player.name} could not be loaded; they are loaded again once the player opens their stats.", error)
            }
    }

    private fun apply(player: Player) {
        val own = get(player)
        if (own == null) {
            stats.remove(player, SOURCE)
            icon.refresh(player)
            return
        }
        stats.contribute(player, SOURCE) {
            PointStat.entries.forEach { stat ->
                val amount = own[stat]
                val key = settings.statOf(stat)
                if (amount != 0 && key in stats) add(key, amount.toDouble())
            }
        }
        icon.refresh(player)
    }

    private companion object {
        const val SOURCE = "character"
    }
}
