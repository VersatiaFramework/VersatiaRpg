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
    override fun get(player: Player) = characters[player]?.let { points[it.id] }

    override fun available(player: Player): Int {
        val own = get(player) ?: return 0
        return PointPool.available(player.level, own.total, settings.starting, settings.perLevel)
    }

    override fun set(player: Player, stat: PointStat, amount: Int): Boolean {
        val character = characters[player] ?: return false
        if (character.id !in points) return false
        points.update(character.id) { it.with(stat, amount.coerceAtLeast(0)) }
        points.save(character.id)
        apply(player)
        return true
    }

    override fun save(player: Player, value: CharacterPoints): Boolean {
        val character = characters[player] ?: return false
        if (character.id !in points) return false
        val cleaned = value.copy(id = character.id).clamped()
        if (!Allocation.canConfirm(player.level, cleaned, settings.starting, settings.perLevel)) return false
        points.update(character.id) { cleaned }
        points.save(character.id)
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
        points.evict(event.character.id)
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        characters[event.player]?.let { points.evict(it.id) }
    }

    @EventHandler
    fun onDeleted(event: CharacterDeletedEvent) {
        points.delete(event.character.id)
        // Deleting the played character fires no deselect: its part and icon must go here, unless another character is played already.
        VersatiaEngine.playerOrNull(event.character.account)?.let { player ->
            val current = characters[player]
            if (current == null || current.id == event.character.id) stats.remove(player, SOURCE)
        }
    }

    private fun select(player: Player) {
        val character = characters[player] ?: return
        points.load(character.id)
            .thenSync { if (player.isOnline && characters[player]?.id == character.id) apply(player) }
            .onFailureSync { error ->
                logger.warning("The points of character ${character.id} could not be loaded: ${error.message}")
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
