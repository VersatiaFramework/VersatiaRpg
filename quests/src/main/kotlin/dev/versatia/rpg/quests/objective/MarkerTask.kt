package dev.versatia.rpg.quests.objective

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaEngine
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.rpg.quests.QuestSettings
import dev.versatia.rpg.quests.QuestsImpl
import dev.versatia.task.BackgroundTask
import dev.versatia.task.everyTicks
import dev.versatia.text.arg
import net.citizensnpcs.api.CitizensAPI
import org.bukkit.Location
import org.bukkit.entity.Player

/**
 * Every `objectives.check-interval-ticks`, marks the NPC of each active objective with particles only its player sees,
 * and tells the distance to the nearest one on the action bar; only NPCs in the player's world.
 */
@ConditionalOnPlugin("Citizens")
internal class MarkerTask(private val quests: QuestsImpl, private val settings: QuestSettings, private val messages: Messages) : BackgroundTask {
    private class Target(val location: Location, val distance: Double, val nearDistance: Int) {
        val isNear get() = nearDistance > 0 && distance <= nearDistance
    }

    override suspend fun run() = everyTicks(periodTicks = settings.checkIntervalTicks) {
        if (settings.markerEnabled || settings.actionBarEnabled) for (player in VersatiaEngine.onlinePlayers) show(player)
    }

    private fun show(player: Player) {
        val origin = player.location
        // Several objectives may name one NPC: the widest near-distance of them counts
        val targets = quests.activeObjectives(player).mapNotNull { (_, _, objective) -> objective.npc?.let { it to objective.nearDistance } }
            .groupBy({ it.first }, { it.second })
            .mapNotNull { (npc, near) ->
                val location = CitizensAPI.getNPCRegistry().getById(npc)?.storedLocation?.takeIf { it.world == origin.world } ?: return@mapNotNull null
                Target(location, location.distance(origin), near.max())
            }
        if (targets.isEmpty()) return
        if (settings.markerEnabled) {
            for (target in targets.filter { it.distance <= settings.markerRange }) {
                player.spawnParticle(settings.markerParticle, target.location.clone().add(0.0, MARKER_HEIGHT, 0.0), PARTICLES, SPREAD, SPREAD, SPREAD, 0.0)
            }
        }
        if (settings.actionBarEnabled) {
            val nearest = targets.minBy { it.distance }
            val rounded = Distances.rounded(nearest.distance)
            player.sendActionBar(
                when {
                    nearest.isNear -> messages["bar.near"].get()
                    rounded == null -> messages["bar.far"].get(arg("distance", Distances.MAX))
                    else -> messages["bar.distance"].get(arg("distance", rounded))
                },
            )
        }
    }

    private companion object {
        const val MARKER_HEIGHT = 2.4
        const val PARTICLES = 4
        const val SPREAD = 0.15
    }
}

/** How the action bar tells a distance: to [STEP] blocks, and past [MAX] only that it is further. */
internal object Distances {
    const val STEP = 10
    const val MAX = 1000

    /** [distance] rounded to [STEP] blocks; null past [MAX]. */
    fun rounded(distance: Double) = (Math.round(distance / STEP) * STEP).toInt().takeIf { it <= MAX }
}
