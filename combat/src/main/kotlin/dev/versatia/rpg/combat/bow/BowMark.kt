package dev.versatia.rpg.combat.bow

import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.onlinePlayers
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every
import kotlin.math.tan
import kotlin.time.Duration.Companion.milliseconds
import org.bukkit.Color
import org.bukkit.FluidCollisionMode
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.entity.Player
import org.bukkit.util.Vector

/** Where the particles of the full draw mark go: four dashes around the aim, above, below, left and right of it. */
internal object BowMarks {
    /**
     * The offsets from the eye of the particles of the mark, [distance] blocks ahead along [forward]: [points] in each of
     * the four dashes, which start [gap] degrees from the aim and are [length] degrees long, as the player sees them
     * whatever the distance. [right] and [up] are of length 1, across the view.
     */
    fun offsets(forward: Vector, right: Vector, up: Vector, distance: Double, gap: Double, length: Double, points: Int): List<Vector> {
        val centre = forward.clone().multiply(distance)
        val sides = listOf(up, up.clone().multiply(-1), right, right.clone().multiply(-1))
        return sides.flatMap { side ->
            (0 until points).map { index ->
                val angle = gap + if (points > 1) length * index / (points - 1) else length / 2
                centre.clone().add(side.clone().multiply(distance * tan(Math.toRadians(angle))))
            }
        }
    }
}

/**
 * With `bow.full-draw-mark.enabled`, a player whose bow is fully drawn sees four small white dashes around their aim,
 * of particles only they are sent. They are sent again every tick and live two, so they are gone with the shot or
 * however else the draw ends.
 */
@LocalBean
internal class BowMark(private val bows: Bows, private val settings: CombatSettings) : BackgroundTask {
    override suspend fun run() {
        every(50.milliseconds) {
            if (!settings.bowMark) return@every
            for (player in VersatiaEngine.onlinePlayers) {
                if (!player.hasActiveItem() || player.activeItem.type != Material.BOW) continue
                val aim = bows.aimOf(player)
                if (player.activeItemUsedTime < BowDraws.variantOf(aim.drawTime) * 20 / 100) continue
                // The dashes start where the arrow may stray to; a player in creative mode shoots straight
                val spread = if (player.gameMode == GameMode.CREATIVE) 0.0 else aim.spread
                show(player, spread * settings.bowMarkGapSpread)
            }
        }
    }

    private fun show(player: Player, gap: Double) {
        val eye = player.eyeLocation
        val forward = eye.direction
        val yaw = Math.toRadians(eye.yaw.toDouble())
        // From the yaw alone, so that looking straight up or down keeps a right hand side
        val right = Vector(-kotlin.math.cos(yaw), 0.0, -kotlin.math.sin(yaw))
        val up = right.clone().crossProduct(forward).normalize()
        // In front of what the player looks at, or the wall would hide the mark
        val hit = player.world.rayTraceBlocks(eye, forward, settings.bowMarkDistance, FluidCollisionMode.NEVER, true)
        val distance = hit?.let { (it.hitPosition.distance(eye.toVector()) * IN_FRONT).coerceAtLeast(NEAREST) } ?: settings.bowMarkDistance
        for (offset in BowMarks.offsets(forward, right, up, distance, gap, settings.bowMarkLength, settings.bowMarkPoints)) {
            val at = eye.clone().add(offset)
            player.spawnParticle(Particle.TRAIL, at, 1, 0.0, 0.0, 0.0, 0.0, Particle.Trail(at, Color.WHITE, LIFETIME), true)
        }
    }

    private companion object {
        /** Ticks a particle lives: one more than the time to the next, so the mark does not flicker. */
        const val LIFETIME = 2
        const val IN_FRONT = 0.9
        const val NEAREST = 0.5
    }
}
